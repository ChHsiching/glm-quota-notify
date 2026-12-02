# Android keep-alive research: indefinite background quota monitor on HyperOS China (2026-11-19)

Scope: `glm-quota-notify`, a **sideloaded** (GitHub Releases, not on any store) Android app
that polls the GLM Coding Plan HTTP API and posts **local** notifications. Target device:
Redmi K90 Pro Max, HyperOS China ROM, Android 16-era (2026). Goal: WeChat-like background
survival — monitor keeps running when backgrounded/screen-off, alerts still arrive, and
ideally no mandatory persistent notification-bar entry.

Confidence tags:

- **HIGH** — verified against official docs (developer.android.com, fetched 2026-11-19) or
  AOSP source read directly.
- **MEDIUM** — one solid secondary source (respected community investigation, issue
  tracker, vendor-adjacent docs), or official docs for an adjacent version.
- **LOW** — single anecdote/old blog; directionally useful only.

Primary-source URLs are given inline. Where a quote is load-bearing, it is copied verbatim.

---

## A. Foreground service and its notification (Android 13–16, targetSdk 34/35/36)

### A.1 Is a notification mandatory? What if POST_NOTIFICATIONS is denied?

- A foreground service (FGS) **must** call `startForeground()` with a non-null
  `Notification` (id != 0); the notification is part of the FGS contract. The overview
  states FGS "show a status bar notification to make users aware that your app is
  performing a task in the foreground". [HIGH]
  Source: https://developer.android.com/develop/background-work/services/fgs
- On Android 13+ (API 33), `POST_NOTIFICATIONS` is a runtime permission and FGS
  notifications are **not exempt**: "If the user selects the don't allow option, your app
  can't send notifications unless it qualifies for an exemption. All notification
  channels are blocked". [HIGH]
  Source: https://developer.android.com/develop/ui/views/notifications/notification-permission
- **Key official statement on what denial actually does to an FGS**: "On Android 13
  (API level 33) or higher, if the user denies the notification permission, they still
  see notices related to foreground services in the **Task Manager** but don't see them
  in the **notification drawer**." The service itself is not stopped; denial affects
  display, not the FGS lifecycle. `POST_NOTIFICATIONS` is not required to *launch* the
  FGS. [HIGH]
  Source: https://developer.android.com/develop/ui/views/notifications/notification-permission (section "Exemptions")
- The Task Manager affordance ("N apps running in the background" / **"Active apps"**
  list) exists since Android 13 regardless of target SDK: "This affordance, called the
  *Task Manager*, shows a list of apps that are currently running a foreground service."
  Pressing Stop kills the whole app (not just the service) but alarms and scheduled jobs
  still fire later. [HIGH]
  Source: https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping

Practical consequence for us: a denied POST_NOTIFICATIONS gives a running FGS with **zero
notification-shade footprint**; the app is only listed in the (two-taps-deep) Task
Manager dialog. But our *alert* notifications would also be blocked, so denial is only
viable if alerts go through a different mechanism than local notifications — which for a
no-network-push app they cannot. Keep POST_NOTIFICATIONS granted; hide only the FGS
channel (A.2/A.3).

### A.2 Disabling only the FGS notification channel

- Disabling an app's notification channel hides that channel's notifications, including
  an FGS notification posted on it; the service keeps running. Channel-off is equivalent
  to per-channel "don't allow". [HIGH for channel semantics — channels doc;
  MEDIUM for the exact FGS-channel-off combination, which is the same mechanism the
  official permission page describes for the app-level denial]
  Sources: https://developer.android.com/develop/ui/views/notifications/notification-permission
  (app-level denial behavior); channel docs under
  https://developer.android.com/develop/ui/views/notifications/channels
- Android 14 behavior change (all apps, any targetSdk): non-dismissible notifications
  became dismissible. "This change applies to apps that prevent users from dismissing
  foreground notifications by setting `Notification.FLAG_ONGOING_EVENT` … The behavior of
  `FLAG_ONGOING_EVENT` has changed to make such notifications actually dismissable by the
  user." Exceptions: locked device, "Clear all", CallStyle, DPC/enterprise, media
  notifications, search selector. **The service keeps running after the user swipes the
  notification away.** [HIGH]
  Source: https://developer.android.com/about/versions/14/behavior-changes-all ("Changes
  to how users experience non-dismissible notifications")
- "System fallback notice": the transparency fallback is the **Task Manager / "Active
  apps"** entry (A.1), not a new shade notification. Android 13+ shows FGS notices there
  even when the drawer entry is hidden or dismissed. The service is **not** killed for
  having a hidden/dismissed notification. [HIGH]
  Sources: notification-permission "Exemptions" (above);
  https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping
- Android 15 tightened one adjacent path: the `SYSTEM_ALERT_WINDOW` background-FGS-start
  exemption now additionally requires a *visible* overlay window; and `BOOT_COMPLETED`
  receivers may no longer start `dataSync`/`camera`/`mediaPlayback`/`phoneCall`/
  `mediaProjection`/`microphone` FGS types. Neither affects a `specialUse` monitor
  service started from boot. [HIGH]
  Source: https://developer.android.com/about/versions/15/behavior-changes-15

### A.3 Least-intrusive FGS notification patterns

Officially permitted knobs and their limits:

- **IMPORTANCE_MIN / IMPORTANCE_LOW silent channel**: legal; no sound, no heads-up;
  appears in the collapsed "Silent" section of the shade. Note the official guidance
  that a min-priority FGS notification signals the wrong tool: "If the action is of low
  enough importance that you want to use a minimum-priority notification, you probably
  want to use a different background work option." It is guidance, not enforcement.
  [HIGH]
  Source: https://developer.android.com/develop/background-work/services/fgs
- `setShowWhen(false)`, `setOnlyAlertOnce(true)` (`FLAG_ONLY_ALERT_ONCE`), silent
  channel, custom collapsed `RemoteViews`: all permitted framework APIs. Since Android
  12 custom content views are forced into the standard template (collapsed custom area
  max height 48dp; icon/app name always present) — you cannot make a custom view that
  visually disappears. [HIGH]
  Source: https://developer.android.com/about/versions/12/behavior-changes-12 ("Custom
  notifications")
- `setOngoing(true)` no longer prevents user dismissal on Android 14+ (A.2). [HIGH]
- **Effectively invisible without breaking FGS rules**: yes, via user actions —
  (a) user disables the FGS channel, or (b) user denies POST_NOTIFICATIONS. Both keep
  the service alive; both leave the Task Manager entry. There is no developer API to
  post an FGS with no channel/entry; that is by design. So the realistic "WeChat-like"
  posture is: FGS channel at MIN importance + in-app guidance offering "hide the status
  entry" by turning the channel off (users understand this pattern from music players
  and VPN apps). [HIGH for mechanics; the UX judgement is ours]

### A.4 FGS types, runtime caps, and the right type for an indefinite network monitor

- Android 14+ (targetSdk 34+): every FGS must declare ≥1 `foregroundServiceType` and the
  matching `FOREGROUND_SERVICE_*` permission. [HIGH]
  Source: https://developer.android.com/about/versions/14/behavior-changes-14 ;
  https://developer.android.com/develop/background-work/services/fgs/service-types
- **6-hour caps (targetSdk 35+)**: `dataSync` and `mediaProcessing` each get 6 hours of
  runtime per rolling 24h while the app is backgrounded; on expiry the system calls
  `Service.onTimeout(int,int)` (API 35+) and the app has seconds to `stopSelf()` or it
  crashes with `RemoteServiceException: "A foreground service of type dataSync did not
  stop within its timeout"`. Once exhausted, new starts throw
  `ForegroundServiceStartNotAllowedException` until the user brings the app to the
  foreground (which resets the timer). `shortService` is capped at ~3 minutes (and
  cannot be sticky). `mediaProcessing` was added in Android 15. [HIGH]
  Sources: https://developer.android.com/develop/background-work/services/fgs/timeout ;
  https://developer.android.com/about/versions/15/behavior-changes-15
- **Type-by-type fit for a network quota poller** (all from the service-types doc,
  [HIGH]):
  - `dataSync`: description literally covers "Fetch data … transfer data between a
    device and the cloud", but it is capped at 6h/24h → not viable for 24/7.
  - `mediaProcessing`, `shortService`: capped, wrong use case.
  - `remoteMessaging` ("Transfer text messages from one device to another…"): runtime
    prerequisites none, no timeout listed, but the documented use case is
    cross-device messaging continuity — a poor-faith match for quota polling, and Play
    would question it (irrelevant to us, but poor hygiene).
  - `connectedDevice`, `location`, `camera`, `microphone`, `health`, `mediaPlayback`,
    `mediaProjection`, `phoneCall`: all gated on runtime permissions/use cases we don't
    have.
  - **`specialUse`** — "Covers any valid foreground service use cases that aren't
    covered by the other foreground service types." Requires
    `FOREGROUND_SERVICE_SPECIAL_USE` plus the manifest property:
    ```xml
    <service android:name=".QuotaMonitorService"
        android:foregroundServiceType="specialUse">
      <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
          android:value="Continuous network quota monitor polling a user-configured HTTP API and raising local alerts"/>
    </service>
    ```
    The `<property>` value is "free-form" and is **reviewed by Google Play on
    submission** — for a sideloaded app distributed via GitHub Releases there is no
    review step at all; the declaration is still good practice and costs nothing. **No
    runtime timeout applies to `specialUse`.** [HIGH]
  - **`systemExempted`**: normally reserved for system apps, but the criteria list
    explicitly includes "**Apps holding `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM`
    permission**". An exact-alarm-permission app may therefore legitimately run an
    exempted-type FGS. Worth knowing as a fallback, but `specialUse` is the honest
    primary choice. [HIGH]
  Sources: https://developer.android.com/develop/background-work/services/fgs/service-types
- 2025–2026 changes: Android 15 added the `dataSync` timeout, `mediaProcessing`, the
  `BOOT_COMPLETED` type restrictions above, and narrowed the SAW exemption. Android 16
  added **no new FGS type and no new FGS cap**; the notable Android 16 change is
  JobScheduler quota enforcement — "jobs that are executing concurrently with a
  foreground service will adhere to the job runtime quota" — which matters if the
  keep-alive design mixes WorkManager with the FGS. [HIGH]
  Sources: https://developer.android.com/about/versions/15/behavior-changes-15 ;
  https://developer.android.com/about/versions/16/behavior-changes-all ;
  https://developer.android.com/about/versions/16/behavior-changes-16

---

## B. Starting an FGS from background + restart after kill

### B.1 Background FGS start restrictions (Android 12+) and exemptions

Exact exemption list (official, applies to targetSdk 31+), condensed but complete for
our purposes — an app **may** start an FGS from the background when:

- it has a visible activity / is in a user-visible transition;
- it can start an activity from the background;
- it receives a **high-priority FCM message**;
- the user interacts with a UI element (notification, widget, bubble);
- **it invokes an exact alarm** ("Your app invokes an exact alarm to complete an action
  that the user requests");
- it is the current input method;
- geofencing / activity-recognition transition event;
- after reboot: `ACTION_BOOT_COMPLETED`, `ACTION_LOCKED_BOOT_COMPLETED`, or
  `ACTION_MY_PACKAGE_REPLACED` (see the Android 15 type restrictions in A.4);
- `ACTION_TIMEZONE_CHANGED`, `ACTION_TIME_CHANGED`, `ACTION_LOCALE_CHANGED`;
- NFC `ACTION_TRANSACTION_DETECTED`;
- device/profile owner or specific roles;
- Companion Device Manager apps declaring
  `REQUEST_COMPANION_START_FOREGROUND_SERVICES_FROM_BACKGROUND` (or
  `REQUEST_COMPANION_RUN_IN_BACKGROUND`);
- **"The user turns off battery optimizations for your app."** ← explicit official
  exemption;
- `SYSTEM_ALERT_WINDOW` (Android 15+: permission **plus** a currently visible overlay
  window). [HIGH]

Source: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start

So: **yes, battery-optimization exemption alone legally re-enables background FGS
starts on stock Android** [HIGH]. On HyperOS, the user-facing "省电策略: 无限制" toggle
is a *separate Xiaomi layer* from AOSP battery optimization (D.1/D.3); set both.
[MEDIUM]

Also relevant: exact alarms are a start-exemption, and `AlarmManager` documents that
"Alarms scheduled via this API will be allowed to start a foreground service even if the
app is in the background." [HIGH]
Source: https://developer.android.com/reference/android/app/AlarmManager (as mirrored in
https://learn.microsoft.com/en-us/dotnet/api/android.app.alarmmanager.setexactandallowwhileidle
remarks)

### B.2 START_STICKY restart reliability

- Official semantics: with `START_STICKY`, if the process is killed while started, the
  service is left in the started state and "the system will later **try** to restart the
  service" — restart delivers a **null intent** to `onStartCommand()`, and restart is
  best-effort, not guaranteed ("most of the time your service is running, it may be
  killed by the system if it is under heavy memory pressure. If this happens, the system
  will later try to restart the service."). `START_REDELIVER_INTENT` redelivers the last
  intent. No documented delay bound. [HIGH]
  Source: https://developer.android.com/reference/android/app/Service
- The restarted service must re-call `startForeground()` promptly; a
  `startForegroundService()` start that never promotes leads to an ANR/crash
  ("Context.startForegroundService() did not then call Service.startForeground()").
  Handle `intent == null` in `onStartCommand`. [HIGH — well-documented platform rule;
  see https://developer.android.com/develop/background-work/services/fgs/launch and the
  Services guide]
- Caveat: a **user-initiated** stop (Task Manager Stop, or swiping the app from recents
  on many OEMs) removes the app from memory and stops the sticky restart; only alarms
  and scheduled jobs survive that. [HIGH for Task Manager]
  Source: https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping
- Community reality on restarts: OpenTracks' recording FGS is really killed and really
  restarted (their tracker had a bug because the restarted service got a null intent —
  "the service is completely killed (without calling onDestroy()) … the service gets
  restarted", fixed in v4.27.1 "TrackRecordingService would not restart correctly if
  killed by Android"). So sticky restart works on stock-ish Android; the restarted
  process must rebuild state from disk. [MEDIUM — well-documented project evidence]
  Sources: https://codeberg.org/OpenTracksApp/OpenTracks/issues/2334 ;
  https://fdroid.gitlab.io/jekyll-fdroid/packages/de.dennisguse.opentracks/
- On MIUI/HyperOS: PowerKeeper-initiated kills historically do **not** honor sticky
  restart until the app is whitelisted (autostart + no restrictions); dontkillmyapp
  documents Xiaomi as historically "the most troubled group" for non-standard process
  limits. Specific sticky-restart delay on HyperOS is unverified (see "could not
  verify"). [LOW–MEDIUM]
  Sources: https://dontkillmyapp.com/xiaomi ; https://dev.to/szymonwalczak/surviving-android-battery-killers-in-capacitor-apps-4im7

Design consequence: do not rely on stickiness alone. Pair it with a
`setExactAndAllowWhileIdle` watchdog alarm (C.2) that re-checks and re-starts the
service, and with `BOOT_COMPLETED`/`MY_PACKAGE_REPLACED` receivers.

---

## C. No-FGS survival alternatives (nightly degradation tier)

### C.1 WorkManager

- Periodic work minimum interval is **15 minutes** (with optional flex window ≥5 min);
  periodic work is **inexact** and aligned into maintenance windows; there is no
  sub-15-minute periodic scheduling. [HIGH]
  Sources: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/define-work
  (periodic minimum; also
  https://stackoverflow.com/questions/55135999/how-to-reduce-time-of-periodicworkmanager-in-workmanager )
- Doze: `JobScheduler`/WorkManager jobs do **not** run during deep Doze; they run in
  maintenance windows, which "the system schedules … less frequently" over time.
  [HIGH]
  Source: https://developer.android.com/training/monitoring-device-state/doze-standby
- Expedited work: quota-limited; long-running workers via `setForeground()` run a real
  FGS managed by WorkManager (`androidx.work.impl.foreground.SystemForegroundService`)
  **with a notification you supply** — so "long-running worker" does not avoid the
  notification; on targetSdk 34+ you must also declare/assign an FGS type for the
  worker. [HIGH]
  Source: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
- Android 16 (all apps): job runtime quota is now enforced even for jobs that started
  in the foreground or run concurrently with an FGS. If we build an FGS + WorkManager
  hybrid, expect tighter job budgets. [HIGH]
  Source: https://developer.android.com/about/versions/16/behavior-changes-all

### C.2 AlarmManager exact alarms

- Permission state, Android 12→16:
  - Android 12 introduced `SCHEDULE_EXACT_ALARM` ("Alarms & reminders" special app
    access).
  - **Android 14 change (all apps): "Exact alarms are denied by default" —
    `SCHEDULE_EXACT_ALARM` is no longer pre-granted to most newly installed apps
    targeting 13+.** For a sideloaded fresh install on Android 14–16, expect exact
    alarms to be **off** until the user grants them. Backup-restore to a new device
    denies it; OS upgrade keeps it if previously held. [HIGH]
    Sources: https://developer.android.com/about/versions/14/behavior-changes-all ;
    https://developer.android.com/training/scheduling/alarms
  - `SCHEDULE_EXACT_ALARM`: user-granted, user/OS-revocable; check
    `canScheduleExactAlarms()`; on grant the app receives
    `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` and should reschedule; on
    revoke "your app stops, and all future exact alarms are canceled". Send the user to
    the grant page with `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`
    (API 31+). [HIGH]
    Source: https://developer.android.com/training/scheduling/alarms
  - `USE_EXACT_ALARM` (API 33+): "Granted automatically; Cannot be revoked by the user;
    Subject to an upcoming Google Play policy; Limited use cases." **For a sideloaded
    app there is no Play review**, so declaring `USE_EXACT_ALARM` yields auto-granted
    exact alarms with zero user friction — the documented downside is purely
    Play-policy-shaped. Honest reading: our use case (user-configured quota alerts) is
    arguably not in the "alarm clock/calendar" family the doc blesses, so the
    privacy-respecting choice is `SCHEDULE_EXACT_ALARM` + guided grant, with
    `USE_EXACT_ALARM` as a documented trade-off. [HIGH on mechanics]
    Source: https://developer.android.com/training/scheduling/alarms
- Doze behavior: standard alarms (incl. `setExact()`, `setWindow()`) are deferred to the
  next maintenance window; `setAndAllowWhileIdle()` / `setExactAndAllowWhileIdle()` fire
  in Doze; `setAlarmClock()` always fires and exits Doze. [HIGH]
  Source: https://developer.android.com/training/monitoring-device-state/doze-standby
- **Per-app while-idle throttle (the "9 minutes" rule), verified in AOSP source**
  (`services/core/java/com/android/server/AlarmManagerService.java`):
  ```java
  // Minimum time between ALLOW_WHILE_IDLE alarms when system is not idle.
  public long ALLOW_WHILE_IDLE_SHORT_TIME = DEFAULT_ALLOW_WHILE_IDLE_SHORT_TIME;   // = 5s (MIN_FUTURITY)
  // Minimum time between ALLOW_WHILE_IDLE alarms when system is idling.
  public long ALLOW_WHILE_IDLE_LONG_TIME = DEFAULT_ALLOW_WHILE_IDLE_LONG_TIME;     // = 9*60*1000  (9 minutes)
  // temp app whitelist on delivery
  DEFAULT_ALLOW_WHILE_IDLE_WHITELIST_DURATION = 10*1000;                            // ~10 s
  ```
  So `setExactAndAllowWhileIdle` is throttled to **one delivery per ~9 minutes per app
  while in Doze** (~5 s apart when not idle), and each delivery grants ~10 s of
  temporary whitelist to grab wake locks and do network work. The public javadoc words
  it more loosely ("not more than about every minute … when in low-power idle modes
  this duration may be significantly longer, such as 15 minutes"). [HIGH — source
  verified on the android10-release branch of AOSP; constants still present in later
  releases per the docs' behavior]
  Sources:
  https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/android10-release/services/core/java/com/android/server/AlarmManagerService.java
  (lines ~391–427, 459–467, 2106–2111);
  https://developer.android.com/reference/android/app/AlarmManager
- **Battery-optimization exemption removes the 9-minute throttle**: in
  `AlarmManagerService.set()`, if the calling UID "isUidPowerSaveUserWhitelisted" the
  alarm gets `FLAG_ALLOW_WHILE_IDLE_UNRESTRICTED` (and drops
  `FLAG_ALLOW_WHILE_IDLE`), i.e. unrestricted while-idle delivery. An app the user has
  set to "Unrestricted" battery can therefore run a ~1–5-minute exact-alarm chain all
  night on stock Android. [HIGH — AOSP source, same file, lines ~2106–2111]

### C.3 Realistic all-night cadence without an FGS

- Deep-Doze maintenance windows occur at increasing intervals; periodic WorkManager
  will effectively run once per window (nominally ≥15 min, drifting longer overnight).
  [HIGH]
- An exact-alarm chain (`setExactAndAllowWhileIdle` + reschedule on each fire, boot
  receiver to re-arm) achieves: with exact-alarm permission + battery exemption,
  **~every 5–15 min reliably** (throttle gone with `*_UNRESTRICTED`, ~10 s runtime per
  tick); without battery exemption, **~every 9 minutes minimum** while idling.
  [HIGH for the mechanism, MEDIUM for real-world exactness — OEM layers (D) can add
  delay]
- Battery cost: each idle wake has a fixed modem/CPU ramp cost; a 9–15 min cadence with
  a single small HTTPS call is roughly the pattern Android explicitly tolerates for
  messaging keepalives; expect single-digit percent per night at 9-min cadence, less at
  15 min. No public official number; treat as an estimate. [LOW]
- Alerts latency in this degraded tier equals the polling interval (≤9–15 min late).
  WorkManager-only would additionally drift with maintenance windows. [HIGH]

---

## D. HyperOS/MIUI-specific survival for sideloaded apps

### D.1 Do "autostart + 省电策略无限制" let a third-party FGS survive screen-off?

- Community baseline (2025–2026): Xiaomi remains among the most aggressive OEMs;
  guidance is uniform — enable **自启动 (Autostart)**, set **省电策略 to 无限制 (No
  restrictions)**, disable battery saver, and optionally pin the app in recents.
  [MEDIUM]
  Sources: https://dontkillmyapp.com/xiaomi ;
  https://getcryptoalert.com/guides/delayed-notifications-android/ (Xiaomi section);
  https://dev.to/szymonwalczak/surviving-android-battery-killers-in-capacitor-apps-4im7
- Direct project evidence that HyperOS kills long-running FGS unless the app is set to
  无限制: ScreenTranslation issue #12 — "MIUI / HyperOS 对前台服务的省电策略很激进。
  长时间翻译会话可能被系统直接回收" (HyperOS aggressively reclaims FGS under battery
  policy; long sessions get reclaimed; recommended fix: guide the user to set the app's
  省电策略 to 无限制; verified plan on a Xiaomi 15 Pro). [MEDIUM — single
  maintainer-authored issue, but precise and reproducible]
  Source: https://github.com/Arimacose/ScreenTranslation/issues/12
- MIUI-era measurement: with autostart + 省电无限制 only, an RN app stopped
  communicating ~25 min after screen-off; after additionally granting lock-screen
  display, background pop-up, floating-window and notification permissions, it stayed
  alive 15 h. (Xiaomi Mi 9 / MIUI.) Suggests HyperOS survival improves with more
  granted special permissions, not just the two battery toggles. [LOW]
  Source: https://www.dsx2020.com/android-phone-xiaomi-set-react-native-app-to-keep-alive-in-the-background-after-setting-the-lock-screen-to-avoid-being-killed/
- **Greezer freezing of non-GMS apps — the dingwen07 investigation (Oct 2026)**:
  - HyperOS's hidden no-restrictions list is `Settings.System.MILLET_NO_RESTRICT_APP`
    — ordinary third-party apps the user set to 无限制 live in this list (the fix tool
    appends `com.google.android.gms` to it and manages per-third-party-app controls:
    "Aurogon FCM protection … Auto unstop (Android 16+) … HyperOS Autostart … AOSP
    battery-optimization controls for each enabled app"). So the list is app-generic.
    [MEDIUM — deep reverse-engineering, single investigator, artifacts hashed]
  - **HyperOS 4 nighttime freeze (`nightDoze`)**: on a China HyperOS 4.0.21 build
    (Xiaomi 18 Fold, Android 17/API 37, Oct 2026), a *separate framework policy*
    (`miui-services.jar`: `power.Utils.isNight()` = 23:00–07:59;
    `AurogonImmobulusMode.isNightDeepIdleStationary()`;
    `power.ActionExecute.dealNightFreeze()`) **freezes no-restrictions packages during
    nighttime deep Doze — except "recognized messaging packages"**. Crucially:
    "isNoRestrictFreezeable() allows recognized messaging packages to remain exempt,
    but makes other no-restrictions packages eligible under the nighttime predicate",
    and "**Ordinary Android Doze exemptions also do not control an independent OEM
    freezer**". I.e., on that build, an ordinary quota-monitor app set to 无限制 can
    still be frozen (cgroup freezer → no CPU/network) overnight even with AOSP battery
    exemption. The non-root workaround used there (`com.miui.game.allowlist`
    predownload exemption list + MiPush thaw broadcast) requires ADB/Shizuku and is
    explicitly "an internal OEM workaround, not a documented Xiaomi API". [MEDIUM —
    careful, replicated probe with before/after evidence; single device/build]
  - Related mechanisms named there: **Greezer** (Xiaomi's freezer; `dumpsys greezer IM
    GMS disable`, `dumpsys greezer LM add <pkg>`), **Aurogon** (broadcast-control
    layer, `settings global aurogon_enable`, can silently block
    `com.google.android.c2dm.intent.RECEIVE` to third-party apps — FCM-specific, not
    relevant to our local-only alerts, but proves HyperOS filters broadcasts at OEM
    level), and **PowerKeeper** (`com.miui.powerkeeper`, rewrites
    MILLET_NO_RESTRICT_APP). [MEDIUM]
  Sources: https://github.com/dingwen07/hyperos-fcm-fix (README) ;
  https://github.com/dingwen07/hyperos-fcm-fix/blob/main/docs/xiaomi-hyperos4-nighttime-fcm-investigation.md ;
  https://gist.github.com/ayanamist/7fe3446745edb092d2a078a51a0315a0
- Consequences for glm-quota-notify on a 2026 HyperOS China device:
  1. Must have: Autostart ON, 省电策略 无限制, AOSP battery-optimization "Unrestricted"
     (also unlocks B.1 start exemption + C.2 unrestricted alarms). [MEDIUM]
  2. Even then, overnight (23:00–07:59) freezing of a non-messaging FGS is possible on
     HyperOS 4-class builds; daytime survival should be fine. Mitigations: exact-alarm
     watchdog (alarms fire per AOSP even if OEM freezer then re-freezes between
     windows — unverified on HyperOS), or accept nightly degradation to the alarm-chain
     tier. [LOW–MEDIUM — extrapolated from D.1 evidence]

### D.2 App pinning, 省电策略 options, hibernation features

- App pinning/locking: drag app down in recents (padlock) → app is protected from
  "clear all" and gains extra survival; long-press → padlock on some devices. On
  HyperOS there is also 系统管家 → 优化加速 → 设置 → 锁定任务 (locked tasks survive
  manual clears). [MEDIUM]
  Sources: https://dontkillmyapp.com/xiaomi ;
  https://www.dsx2020.com/android-phone-xiaomi-set-react-native-app-to-keep-alive-in-the-background-after-setting-the-lock-screen-to-avoid-being-killed/
- 省电策略 per-app options: **智能限制后台运行** (default; background work restricted
  after screen-off), **严格限制后台运行** (strict), **无限制** (no restrictions — the
  one we need). Xiaomi does not document the exact thresholds; treat labels as
  directional. [MEDIUM — consistent with PowerKeeper behavior in the investigations
  above and dontkillmyapp]
- HyperOS "深度睡眠"/sleep/night power saving: PowerKeeper exposes a user-visible
  sleep-mode toggle, but per the HyperOS 4 investigation "PowerKeeper's
  PhoneSleepModeController reported isUserOff=true" while the framework `nightDoze`
  policy still froze apps — the user toggle and the framework policy are independent.
  Don't promise users that turning off the visible "夜间省电" prevents overnight
  freezing. [MEDIUM]
- MIUI 14+ moved per-app autostart to *Settings > Apps > [app] > App permissions >
  Background autostart* (dontkillmyapp screenshot); HyperOS keeps both the Security
  app path and the per-app path. [MEDIUM]
  Source: https://dontkillmyapp.com/xiaomi

### D.3 Settings deep links that work on HyperOS China (2026)

Standard AOSP (no special handling needed; both verified present in docs):

- `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with
  `package:com.example` URI — direct "allow ignore?" dialog. Requires declaring
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. (Play policy restricts this permission for
  store apps — **irrelevant for sideload**; the ScreenTranslation issue's warning is
  Play-specific.) Check state with `PowerManager.isIgnoringBatteryOptimizations(pkg)`.
  [HIGH — AOSP; works on MIUI/HyperOS: MEDIUM]
- `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` — the whole "not optimized"
  list page. Acceptable-use table says "task automation app" is an acceptable exemption
  use case; our quota monitor is closest to that row. [HIGH on AOSP semantics]
  Source: https://developer.android.com/training/monitoring-device-state/doze-standby
- `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` (API 31+) — exact-alarms grant page.
  [HIGH]
  Source: https://developer.android.com/training/scheduling/alarms

Xiaomi-specific (unofficial; activities may be renamed between HyperOS versions — always
`resolveActivity()` and fall back):

| Purpose | Intent / ComponentName | Notes |
|---|---|---|
| 省电策略 per-app power config | action `miui.intent.action.POWER_HIDE_MODE_APP_LIST`, extra `package_name` = your package | Used by ScreenTranslation's recommended guidance chain (2025-ish); plain `startActivity`, no special permission if resolvable. [MEDIUM] https://github.com/Arimacose/ScreenTranslation/issues/12 |
| Same, component form | `com.miui.powerkeeper/com.miui.powerkeeper.ui.HiddenAppsConfigActivity`, extras `package_name`, `package_label` | HelloDaemon's XIAOMI_GOD wrapper ("神隐模式" config — predecessor of 省电策略). [MEDIUM] https://github.com/xingda920813/HelloDaemon/blob/master/hellodaemon/src/main/java/com/xdandroid/hellodaemon/IntentWrapper.java |
| Power hide-mode list | `com.miui.powerkeeper/.ui.PowerHideModeActivity` | Observed via ActivityManager START log. [LOW–MEDIUM] https://stackoverflow.com/questions/45138266/how-to-open-miui-system-activity-programmatically-in-android/60001539 |
| Autostart management | `com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity`, or action `miui.intent.action.OP_AUTO_START` | The classic component (works MIUI 6–14 era; HyperOS may redirect); plain startActivity if exported/resolvable. [MEDIUM] https://stackoverflow.com/questions/39366231/how-to-check-miui-autostart-permission-programmatically ; HelloDaemon (above) |
| Per-app permissions editor | action `miui.intent.action.APP_PERM_EDITOR` with `extra_pkgname` | Opens the app's MIUI permission page (where HyperOS hides Background autostart). [MEDIUM] https://github.com/or0fun/common/blob/master/src/main/java/com/fang/common/util/MIUIHelper.java |
| Check autostart state | XomaDev/MIUI-autostart library (reads Xiaomi AppOps) | Reflection-based; no official API. [MEDIUM] https://github.com/XomaDev/MIUI-autostart |

Recommended pattern (from the ScreenTranslation issue, verbatim structure): build a
candidate list — Xiaomi 省电策略 intent → `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`
→ app-details page — and start the first that resolves. `isIgnoringBatteryOptimizations`
only reflects the AOSP whitelist, so UI copy should say "recommended: set to 无限制",
not assert state. [MEDIUM]

---

## E. FOSS precedents for long-running monitors

- **Syncthing-Fork** (`Catfriend1/syncthing-android`, MPL-2.0) — the closest precedent:
  an indefinite background network service. Verified manifest: single
  `SyncthingService` with `android:foregroundServiceType="specialUse"` +
  `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
  android:value="Syncthing is a continuous file sync app. …" />`; permissions
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`,
  `RECEIVE_BOOT_COMPLETED`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; boot receiver fires
  on both `BOOT_COMPLETED` and `MY_PACKAGE_REPLACED`; **no** `SCHEDULE_EXACT_ALARM`. It
  refuses to keep the service running when notification permission is denied ("As the
  notification permission is a prerequisite to run the syncthing service permanently,
  refuse to continue without it") — i.e., it treats notification permission as a
  hard prerequisite rather than hiding the FGS channel. [HIGH — manifest read directly]
  Sources: https://github.com/Catfriend1/syncthing-android/blob/main/app/src/main/AndroidManifest.xml ;
  https://f-droid.org/packages/com.github.catfriend1.syncthingfork/ (permission list)
- **OpenTracks** (Codeberg): recording FGS (`TrackRecordingService`, location-type
  FGS), `START_STICKY`; had a real-world bug where Android killed and sticky-restarted
  the service with a null intent (fixed v4.27.1) — evidence that sticky restarts
  actually occur and must be handled. [MEDIUM]
  Sources: https://codeberg.org/OpenTracksApp/OpenTracks/issues/2334 ;
  https://fdroid.gitlab.io/jekyll-fdroid/packages/de.dennisguse.opentracks/
- **GPSLogger** (`mendhak/gpslogger`): long-running logging FGS with a persistent
  notification (icon + coordinates + quick actions), optional start-on-boot, Tasker
  intent API; battery-frugality by interval tuning, not by hiding the notification.
  [MEDIUM]
  Sources: https://gpslogger.app/ ; https://f-droid.org/packages/com.mendhak.gpslogger/
- **Aegis** (2FA): background work is short scheduled backup/reminder jobs, not an
  indefinite FGS — precedent for the "scheduled job tier", not for keep-alive.
  [LOW — mechanism not verified in this pass; see "could not verify"]
  Source: https://github.com/beemdevelopment/Aegis
- **Termux:Boot**: no FGS at all — just a `BOOT_COMPLETED` receiver that executes user
  scripts; precedent for boot-based re-arm of background state. [MEDIUM]
  Source: https://github.com/termux/termux-boot
- **dontkillmyapp benchmark** (`urbandroid-team/dontkillmy-app`): measurement harness
  that runs FGS + wake lock + `setExactAndAllowWhileIdle` chain and computes
  executed-vs-expected — a useful model for our own survival telemetry on HyperOS.
  [MEDIUM]
  Source: https://github.com/urbandroid-team/dontkillmy-app

Pattern summary: FOSS long-runners use a visible-but-quiet FGS notification
(LOW/MIN importance), `specialUse` (post-14), boot + package-replaced re-arm, and user
education for OEM whitelisting. None hide the notification via channel-off as a
supported path; Syncthing-Fork instead *demands* notification permission.

---

## F. Notification delivery details for the alert UX

- Posting a local HIGH-importance notification from a backgrounded-but-alive process:
  the only gate is `POST_NOTIFICATIONS` (13+). There is no "app must be foreground to
  notify" rule for locally posted notifications; an FGS is not required to post. (FGS
  notifications specifically are "non-exempt" from the permission.) [HIGH]
  Source: https://developer.android.com/develop/ui/views/notifications/notification-permission
- Channel design: use **separate channels** — an `IMPORTANCE_MIN` "Monitor" channel for
  the FGS notification (user may disable it, A.2) and an `IMPORTANCE_HIGH` "Alerts"
  channel for quota alerts (heads-up + sound). Channel importance, once created, is
  user-controlled; you cannot raise it programmatically afterwards. [HIGH]
  Source: https://developer.android.com/develop/ui/views/notifications/notification-permission
  and channels docs
- Heads-up display: requires channel importance ≥ `IMPORTANCE_HIGH` ("Pops on screen"
  per the official template note in the Android 12 changes; channel-based since API
  26). On lock screens, visibility via `lockscreenVisibility`; DND can still suppress.
  Full-screen intents (`setFullScreenIntent`) are Android-14+ restricted to
  calling/alarm apps policy-wise (`canUseFullScreenIntent()`,
  `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`); not appropriate for us. [HIGH]
  Source: https://developer.android.com/about/versions/12/behavior-changes-12 (custom
  notifications note "raise the importance … to 'HIGH' (Pops on screen)");
  https://developer.android.com/about/versions/14/behavior-changes-14 (full-screen intent)
- **Notification trampolines (Android 12+, targetSdk 31+)**: "apps … can't start
  activities from services or broadcast receivers that are used as notification
  trampolines … the system prevents the activity from starting" and logs "Indirect
  notification activity start (trampoline)". Migration: put the destination activity
  directly in the notification's `contentIntent` PendingIntent. So our tap-to-open
  must be a direct activity PendingIntent (extras for screen routing), never via our
  service/receiver. [HIGH]
  Source: https://developer.android.com/about/versions/12/behavior-changes-12
  ("Notification trampoline restrictions")
- PendingIntents must declare mutability (`FLAG_IMMUTABLE` preferred) on 12+. [HIGH]
  Source: same page ("Pending intents mutability")
- App Standby interplay: an app that "generates a notification that users see on the
  lock screen or in the notification tray" is not considered idle — visible
  notifications keep the app out of App Standby restrictions. [HIGH]
  Source: https://developer.android.com/training/monitoring-device-state/doze-standby

---

## Recommended keep-alive recipe

Proposed architecture: **FGS (`specialUse`, honest subtype) on a MIN-importance silent
channel + `START_STICKY` + null-intent re-init + `BOOT_COMPLETED`/`MY_PACKAGE_REPLACED`
re-arm + `setExactAndAllowWhileIdle` watchdog (every 10–15 min) that re-checks and
re-starts the FGS + exact-alarm & battery-exemption guided setup + HyperOS
autostart/无限制 guidance.** Alert notifications on a separate HIGH-importance channel
with direct-activity contentIntent (no trampolines).

| Mechanism | Survival level | Notification-bar footprint | Battery | HyperOS China compatibility |
|---|---|---|---|---|
| FGS `specialUse`, sticky, boot re-arm (recommended primary) | High while process lives; no 6h cap; survives OEM "clear all" only if pinned/whitelisted | 1 entry on MIN-importance silent channel; user may disable channel → 0 entries (Task Manager list only) | Idle process + periodic poll: low; cost dominated by poll frequency | Good *if* Autostart ON + 省电策略 无限制; risk of HyperOS-4-style `nightDoze` freezer overnight (23:00–07:59) for non-messaging apps even with 无限制 [MEDIUM] |
| FGS + `systemExempted` (via exact-alarm permission) | Same as above; type is enforcement-exempt | Same | Same | Same; only legitimate while `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` held |
| Exact-alarm watchdog chain only (`setExactAndAllowWhileIdle`, no FGS) | Medium: guaranteed wakes ≥ every 9 min in Doze (every ~5 min with battery exemption, which removes the throttle); survives user swipe/force-stop of UI | Zero persistent entry (only alert notifications) | One ~10 s temp-whitelist wake per tick; ~9–15 min cadence is battery-cheap; sub-5-min cadence noticeable | Good — alarms are AOSP-level and PowerKeeper does not normally block them, but OEM freezer can delay the follow-up work between wakes [LOW–MEDIUM] |
| WorkManager periodic (15 min) only | Low overnight: runs in Doze maintenance windows that stretch over the night; no guarantees on cadence | Zero (unless long-running worker → becomes FGS w/ notification) | Lowest; batched by design | Fair; Android 16 quota tightening; HyperOS generally honors JobScheduler within its own power budget |
| Mere `START_STICKY` restarts (no alarms, no boot receiver) | Low: best-effort restart, unbounded delay, defeated by user-initiated stops and by PowerKeeper kills | None while dead | None | Poor on HyperOS historically |
| `setAlarmClock()`-style always-fire alarms | High punctuality, but reserved for user-visible alarm-clock semantics; battery/hostile | Zero persistent | Highest (exits Doze) | Works, but semantically wrong for a monitor; avoid |

Setup checklist for the Redmi K90 Pro Max (app should detect and guide, D.3 deep-link
chain): 1) Autostart ON; 2) 省电策略 → 无限制; 3) AOSP battery optimization →
Unrestricted (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is fine for a sideloaded
app); 4) Alarms & reminders → Allow (`ACTION_REQUEST_SCHEDULE_EXACT_ALARM`); 5)
notifications allowed, FGS channel optionally silenced/disabled by the user; 6) optional
pin in recents.

## Could not verify (open questions)

1. Whether the HyperOS build on the **Redmi K90 Pro Max specifically** (likely HyperOS
   3.x/4.x China) ships the `nightDoze` overnight freezer; it was only evidenced on
   HyperOS 4.0.21.0 China (Xiaomi 18 Fold, Android 17). Needs on-device probing
   (`dumpsys greezer`/freeze logs) or a 30-night soak test.
2. Whether PowerKeeper/Greezer kills of an ordinary (non-GMS) app's FGS honor
   `START_STICKY` restart, and with what delay, on current HyperOS. All evidence is
   indirect (dontkillmyapp narratives; OpenTracks is stock Android).
3. Current-as-of-2026 validity of the Xiaomi component names in D.3 on HyperOS 3/4
   (`AutoStartManagementActivity`, `HiddenAppsConfigActivity`,
   `POWER_HIDE_MODE_APP_LIST`, `OP_AUTO_START`): all sources are 2016–2025; Xiaomi
   renames activities between versions. Must be probed at runtime with
   `resolveActivity()` fallbacks on the actual device.
4. Whether exact alarms scheduled via `setExactAndAllowWhileIdle` actually fire on time
   overnight on HyperOS China when the app is in the OEM freezer (AOSP says yes; the
   OEM freezer's interaction with alarm-triggered process starts is unproven).
5. Aegis's exact backup-scheduling mechanism (WorkManager vs AlarmManager vs
   Android-backup hooks) — not read in this pass.
6. GPSLogger's current `foregroundServiceType` in its manifest (not read directly; the
   app's FGS existence is well documented).
7. Quantified battery cost per overnight poll tick on modern hardware — no official
   number exists; the single-digit-percent figure in C.3 is an estimate.
8. A referenced-but-unfetched doc "Persisting FGS notifications on Android 14+"
   (developer.android.com/develop/background-work/services/fgs-persist) surfaced in
   search results; its content was not verified, so it is not cited for any claim.

---

## Appendix: source index (fetched 2026-11-19)

Official: developer.android.com — `/develop/background-work/services/fgs`, `.../fgs/launch`,
`.../fgs/service-types`, `.../fgs/timeout`, `.../fgs/restrictions-bg-start`,
`.../fgs/handle-user-stopping`, `/about/versions/12/behavior-changes-12`,
`/about/versions/14/behavior-changes-14`, `/about/versions/14/behavior-changes-all`,
`/about/versions/15/behavior-changes-15`, `/about/versions/16/behavior-changes-16`,
`/about/versions/16/behavior-changes-all`,
`/develop/ui/views/notifications/notification-permission`,
`/training/scheduling/alarms`, `/training/monitoring-device-state/doze-standby`,
`/develop/background-work/background-tasks/persistent/how-to/long-running`,
`/reference/android/app/Service`, `/reference/android/app/AlarmManager`.

AOSP: `AlarmManagerService.java` (android10-release branch via aosp-mirror) — while-idle
throttle constants and power-save-whitelist `FLAG_ALLOW_WHILE_IDLE_UNRESTRICTED` grant.

Community/vendor: dingwen07/hyperos-fcm-fix (README + HyperOS 4 nighttime investigation
doc), ayanamist gist (HyperOS FCM shell fix), Arimacose/ScreenTranslation#12,
dontkillmyapp.com/xiaomi, HelloDaemon IntentWrapper, XomaDev/MIUI-autostart,
Catfriend1/syncthing-android manifest, OpenTracks Codeberg #2334, mendhak/gpslogger,
termux/termux-boot, urbandroid-team/dontkillmy-app, dsx2020.com keep-alive writeup.
