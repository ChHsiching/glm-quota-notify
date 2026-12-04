# glm-quota-notify

A monitor for a GLM Coding Plan subscription on Android: it watches the
allowances, tells when each runs out, and says when a Reset in hand is best
used, so heavy agent tasks can be planned instead of being killed mid-run by
exhaustion. Local-first (ADR-0001): the app polls the GLM APIs directly,
decides locally, and posts local notifications; no cloud, no push channels.
Every screen is drawn in ZCode's design language (ADR-0004), reproduced from
the HTML prototype on the branch `prototype/ui`.

## Install and use

The app requires Android 10 (API 29) or newer and a personal GLM Coding Plan.
Install a signed APK from [GitHub Releases](https://github.com/ChHsiching/glm-quota-notify/releases)
when one is available. A debug APK is a separate application and is intended for
local testing.

1. Add an account with a name and its Coding Plan API key. The name is yours to
   choose. The key stays on the phone, encrypted by Android Keystore, and is
   sent only to the official GLM endpoints.
2. For Resident monitoring, follow the app's background setup and allow the
   requested system settings. Use Self-check to see the actual monitoring and
   notification status. On-demand mode updates while the app is open and does
   not send background alerts.
3. The Monitor Page shows the current allowances and forecast. Statistics shows
   usage and observed history. Settings controls alerts, accounts, monitoring
   mode and the Reset Plan.
4. A manual Reset asks for confirmation before it spends an available Reset.
   Automatic Reset is off by default; enable its switch only if the Reset Plan
   may execute its trigger without another confirmation.

Android and device-specific battery restrictions can interrupt background
monitoring even after setup. Self-check reports observed interruptions; the
app does not promise uninterrupted delivery on every phone. App data is not
backed up, so uninstalling removes accounts, settings and local history.

## Build and test

Install JDK 17 and the Android SDK with the Android 36 platform and build tools.
Set `JAVA_HOME` to the JDK. Set `ANDROID_HOME` to the SDK or create a local,
untracked `local.properties` file, for example:

```properties
sdk.dir=C:/Users/you/AppData/Local/Android/Sdk
```

From the repository root, use the Gradle wrapper:

```bash
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:assembleDebug
```

On Windows PowerShell use `./gradlew.bat` in place of `./gradlew`. The debug
APK is `app/build/outputs/apk/debug/app-debug.apk`; its application ID ends in
`.debug`. Tests use scripted fake API responses and do not contact GLM.

CI (`.github/workflows/ci.yml`) runs the suite and builds the debug APK on
every push and pull request, and keeps the APK as an artifact for 14 days.

### Gesture tests on a device

Install this checkout's debug APK on an unlocked, authorized Android device
beforehand. Enable USB debugging and have Python 3 and Android SDK `adb` on the
host. The curve case also needs Pillow (`python -m pip install Pillow`). Pass the
device serial explicitly; the runner never chooses a device automatically:

```bash
python scripts/device_gestures.py --serial DEVICE_SERIAL
python scripts/device_gestures.py --serial DEVICE_SERIAL --case records --case reset
python -m unittest discover -s scripts -p test_device_gestures.py
```

Use `--adb /path/to/adb` if it is not on `PATH`. The cases exercise Settings,
account removal, statistics and record navigation, Reset confirmation, and a
held drag across the allowance curve. They launch only the debug
`SeamActivity` with the synthetic `normal` or `forecast-normal` fixture; no
subscription, real account, key, or GLM request is needed. Account removal and
Reset confirmation affect only the in-memory fake graph. Each case restarts
the debug package with `am start -S`, ending any other debug session.

The runner requires the debug SeamActivity to be both resumed and focused
before reading the screen or sending input. It discards non-app UI nodes and
does not print device activity dumps or notification contents. Each UI dump
uses a unique temporary device path which it removes after reading. The curve
case compares only the chart crop in memory while an ADB swipe is held; it
saves no screenshots. The runner does not install or uninstall apps, change
device settings, clear logs, or clear app data.

## Release

Every pushed tag `vMAJOR.MINOR.PATCH` (each part 0..99) runs
`.github/workflows/release.yml`: it builds the signed release APK on GitHub
Actions and attaches it to a GitHub Release as `glm-quota-notify-<tag>.apk`,
with the tag's message as the notes. The tag also names the version:
`v1.2.3` is versionName `1.2.3` and versionCode `10203` (major, minor and
patch, two digits each). A build off a branch is `0.0.0`, and the workflow
releases tags only. The workflow checks the four signing secrets first and
fails naming each missing one, and verifies with `apksigner` that the APK is
signed and not with a debug key.

Signing needs one keystore the owner keeps, and four repository secrets.
Nothing of it is committed: `*.keystore`, `*.jks` and `signing.properties`
are gitignored.

### Generate the keystore once

Run this once on the owner's machine, outside every repository, and keep the
file and its passwords backed up: with the key lost, no later release
installs over an earlier one.

```bash
keytool -genkeypair -v -keystore glm-quota-notify-release.keystore \
  -alias glmquotanotify -keyalg RSA -keysize 4096 -validity 10950 \
  -storetype PKCS12
```

`-validity 10950` is 30 years and `-storetype PKCS12` is the format current
JDKs read and write. Answer the prompts. For this PKCS12 command, JDK 17
uses the store password as the key password; set both password secrets below
to that same value.

### Set the four secrets once

Settings › Secrets and variables › Actions › New repository secret:

| Secret | Value |
|---|---|
| `RELEASE_KEYSTORE` | the keystore file as base64, with no line breaks: `base64 -w0 glm-quota-notify-release.keystore` (Git Bash), or `[Convert]::ToBase64String([IO.File]::ReadAllBytes('glm-quota-notify-release.keystore'))` in PowerShell |
| `RELEASE_KEYSTORE_PASSWORD` | the store password from `keytool` |
| `RELEASE_KEY_ALIAS` | `glmquotanotify` |
| `RELEASE_KEY_PASSWORD` | the same value as `RELEASE_KEYSTORE_PASSWORD` for this PKCS12 command |

The same four through `gh`:

```bash
base64 -w0 glm-quota-notify-release.keystore | gh secret set RELEASE_KEYSTORE --repo ChHsiching/glm-quota-notify
gh secret set RELEASE_KEYSTORE_PASSWORD --repo ChHsiching/glm-quota-notify   # prompts for the value
gh secret set RELEASE_KEY_ALIAS --repo ChHsiching/glm-quota-notify
gh secret set RELEASE_KEY_PASSWORD --repo ChHsiching/glm-quota-notify
```

### Push a release tag

```bash
git tag -a v0.1.0 -m "GLM 额度监控 0.1.0"
git push origin v0.1.0
```

The workflow builds, verifies and publishes the Release for the tag.

### Verify a downloaded APK

```bash
apksigner verify --print-certs glm-quota-notify-v0.1.0.apk
```

`apksigner` ships in the Android SDK's `build-tools`. The printed certificate
SHA-256 must be the one of the keystore generated above (`keytool -list -v
-keystore glm-quota-notify-release.keystore` prints it); any other
certificate means the APK is not this project's release.

### Install over a previous version

An APK signed with the same key installs over the previous version and keeps
the app's data: open it on the phone, or `adb install -r
glm-quota-notify-v0.1.0.apk`. An APK signed with a different key cannot be
installed over it; uninstall the app first, which deletes its data (accounts,
settings, samples), then install. That is why the keystore is never
regenerated.

### A local signed build

`assembleRelease` signs when the four `RELEASE_*` environment variables are
set, or when a gitignored `signing.properties` sits in the repository root:

```properties
keystore.file=C:/keys/glm-quota-notify-release.keystore
keystore.password=...
key.alias=glmquotanotify
key.password=...
```

With none of the four set it builds `app-release-unsigned.apk` and prints
that it did; with only some set it fails naming the ones missing.

```bash
./gradlew --no-daemon :app:assembleRelease
```

## The design documents

- `GLOSSARY.md` — the vocabulary of the code, the comments and the screens
  (Allowance, Five-Hour Window, Weekly Cycle, Reset, Burn Rate, Sample, ...).
- `docs/adr/` — the architecture decisions (local-first Android-only,
  specialUse foreground service, Kotlin + Compose, ZCode's design language).
- `docs/design/` — the reset decision and its reference model.
- `docs/research/` — the research documents, among them the ZCode design
  system and the GLM Coding Plan API and UI facts.
- The prototype (read-only, branch `prototype/ui`) is the reference every
  screen is compared with; none of its code is promoted into the app.

## The rule of the key

The API key is never committed, never logged, and never sent anywhere but the
official GLM endpoints, bare in the `Authorization` header (no `Bearer`). On
the phone it rests encrypted: `FileAccountStore` keeps the accounts in one JSON
file of the app's private storage and passes the key through `KeystoreCipher` —
an AES-256/GCM key generated inside the Android Keystore, a fresh IV per
encryption — so the file never holds the key in clear (`StoreAccountsTest`).
The backup rules exclude the file and the manifest switches backups off
(`BackupRulesTest`). A test (`GlmApiNeverLogsKeyTest`) drives the real
transport over a local mock server and proves that what is logged holds no
key. No test ever calls the real GLM API: every test drives the seam's fakes.

## Reproduce a screen comparison

The debug build includes `SeamActivity`, which runs the real Compose pages with
scripted fixtures, a fixed clock and a recording notifier. It does not need an
API key. The fixture JSON files are in `scenarios/`; they are shared by the
unit tests and the debug runner.

The reference is the self-contained `prototype/ui-prototype.html` on branch
`prototype/ui`. For a fresh clone, obtain that branch and open the HTML from a
separate checkout:

```bash
git fetch origin prototype/ui:refs/remotes/origin/prototype/ui
git worktree add --detach ../glm-quota-prototype refs/remotes/origin/prototype/ui
```

Its `prototype/README.md` describes its URL parameters. For comparisons use
`skin=zcode&bare=1&freeze=1`, set the theme and text scale, and check that both
sides show the same state, selection and scroll position. Several controls
such as the ledger range and selected chart point require actual clicks in the
prototype. A full-page capture can include underlying pages, so check the
visible pane before using it as evidence.

On Windows, `scripts/shoot.sh` can capture the debug app on a dedicated AVD
named `gqn_shot` at port 5580. Configure that AVD for 1200 x 2607 pixels at
480 dpi (400 x 869 dp), Android 36, and set `ANDROID_SDK_ROOT` or
`LOCALAPPDATA` to locate the SDK. The script starts and stops that AVD and
refuses to reuse an existing emulator on its port. For example, with the SDK's
command-line tools and the Android 36 Google APIs x86_64 image installed:

```bash
echo no | "$LOCALAPPDATA/Android/Sdk/cmdline-tools/latest/bin/avdmanager.bat" \
  create avd -n gqn_shot -k "system-images;android-36;google_apis;x86_64" -d pixel_6
```

Set `hw.lcd.width=1200`, `hw.lcd.height=2607`, `hw.lcd.density=480`,
`hw.ramSize=2048`, `hw.keyboard=yes`, and `showDeviceFrame=no` in the AVD's
`config.ini`. On an isolated machine
where no other build or emulator session needs coordination:

```bash
GQN_LOCK_HELD=1 bash scripts/shoot.sh app/build/outputs/apk/debug/app-debug.apk \
  ./shots head-light=curve-normal,theme=light head-dark=curve-normal,theme=dark \
  head-ts2=curve-normal,theme=light,ts=2
```

`GQN_LOCK_HELD=1` bypasses the script's machine-specific shared lock. On a
shared machine, serialize Gradle and emulator sessions with your own lock
instead. `open=settings,sec=alerts|resets|background|accounts`,
`open=account,acc=empty|new|invalid|edit`, `open=onboard`, `open=health`,
`open=stats`, `open=win,w=0`, `open=cyc,c=0`, and `open=resets` select common
screens. `height=DP` requests a taller capture and `scroll=tail` captures the
bottom of a long page. The script's header and `SeamActivity` list the runner
options. Capture long pages in sections where a tall viewport changes layout.

`notif=fgs|test|low30|low15|pace|out|weeklow|weekout|resetsoon|recovered|resetgot|resetexp|autoreset|peaksoon|peakend|failed|badkey`
posts a fixture-backed notification through Android. The notification surface
and first-tap behavior belong to the device's System UI; an AOSP emulator
capture cannot verify how HyperOS displays or opens an alert.

To test a notification's content or action on a phone against the same in-memory
fixture, explicitly enable the debug runner's notification route:

```bash
adb shell am start -n io.github.chhsiching.glmquotanotify.debug/io.github.chhsiching.glmquotanotify.SeamActivity \
  --es notif resetexp --ez notificationRoute true
```

The real notification and its PendingIntents still open MainActivity. The
fixture and its opaque session token exist only in the debug process; they do
not need a GLM account or reach the GLM API. If that process dies or another
fixture notification replaces the session, the old notification closes the
activity instead of falling back to real account data. Start the runner again
to create a fresh notification. Without the extra, notification clicks use the
normal graph. The Resident foreground-service notification (`notif=fgs`) does
not support this route.

## Architecture

One Gradle module, `app`; the boundaries are packages under
`io.github.chhsiching.glmquotanotify`, each an interface, wired by one object:

- `api` — `GlmApi` (the five usage calls and the two reset calls, one suspend
  method each), the request and response types, the sealed `GlmError`
  (refused key, network failure, throttle 429, malformed payload), and the
  OkHttp implementation: the key bare in `Authorization`, a 15 s timeout,
  every response's `Date` header in the result's metadata, nothing logged.
- `clock` — the phone clock corrected by the median of five recent poll
  response offsets and the display zone UTC+8 (`DISPLAY_ZONE`). The latest
  offset survives a restart.
- `poller` — `Poller` and `Sample`: polls allowances and the Reset list,
  records the result, and decides the next interval from the reading and clock.
- `reset` — `ResetManager` exposes the account-specific list and attempt state,
  confirms the earliest eligible record, and reconciles a use after two seconds.
  An unknown use outcome is persisted and never automatically resent.
- `store` — `Store`: accounts and their Samples. `FileAccountStore` keeps
  encrypted account keys in a JSON file and Samples in private SQLite storage
  for 90 days. Older Samples are folded transactionally into account-scoped
  window and cycle curves before deletion. A SHA-256 digest identifies the
  account in Samples and curves; no key is stored with them.
- `plan` — `Plan` and `ResetPlan`: the algorithm's answer on a Reset in hand.
- `notify` — `Notifier` and `GqnNotification` (channel, title, text, actions).
- `service` — `MonitorService`, `MonitoringMode`, the specialUse foreground
  service, and a single Resident polling owner. Its silent channel is controlled
  through Android's channel settings; hiding the channel does not stop the service.
  On-demand has no service, background job or alerts. When a service start is
  refused or a background restriction is observed, a network-constrained periodic
  job attempts a poll every 15 minutes while the app is closed and the service is
  not running; the open app keeps its normal cadence. Android can delay jobs or
  block all background execution in the fully Restricted state. See [Android's
  background restriction guidance](https://developer.android.com/topic/performance/background-optimization).
  The service accepts sticky null-intent restarts and guarded boot, package
  replacement, and ten-minute exact-alarm watchdog recovery. The watchdog is
  armed only for Resident mode; exact-alarm access and its settings intent are
  exposed to Setup. Android can refuse starts or suppress alarms entirely.
  Observed starts and completed-poll gaps are kept locally for Self-check; a
  completed night's significant interruption is shown once on the monitor.
  Setup and Self-check expose the settings and observed run history.
- `ui` — `App()` owns the screens, `AppModel` and the time and figure formatter; `PageHead`
  (every page's head), the icons copied as `ImageVector` from the prototype,
  and `ui/theme` (`GqnColors`, `GqnType`, `GqnShapes`, `GqnDimens`,
  `GqnTheme`): every value from the design tokens, Material3 underneath, no
  Material default where a token defines a value.
- `graph` — `GqnGraph`: the one object that wires them. Two factories: `real`
  (a process-scoped graph shared by the activity and service, with the
  Keystore-backed store and real transport) and `fake` (the seam's fakes, with the accounts the runner seeds). The
  transport is asked for by key (`apiFor`): the stored account's key for the
  monitor's polls and the typed one for a verification.

The expiry ledger uses successful Reset-list observations around the validity
boundary. A disappearance or unavailable record before expiry, a changed
Reset timestamp, or an unresolved use cannot prove an unused expiry. Across a
longer gap, a valid unchanged server last-use time can establish an unused
expiry. Its value comes from a boundary Sample, or equal readings on both sides
in the same allowance period. If no reading supports a value, it stays unknown.

Older pending requests that lack the target expiry can recover it only from a
still-trusted matching list read no later than submission. Without that evidence
the request stays unresolved and is not replayed. Old `BLOCKED` fate markers
used the submission instant for a completed use and the expiry instant for an
ambiguous fate; a marker earlier than the currently available record's expiry
therefore blocks a repeat. An old marker equal to that expiry is indistinguishable
from an ambiguous fate and remains eligible, while a reused record ID with a later
expiry can be conservatively blocked by an earlier old marker.

The seam (package `seam`) is what every test drives: `FakeGlmApi` (scripted
from a scenario, a queue of answers per call when one must change over time,
scripted Date headers and delays, a one-shot failure and a lasting failure
with any `GlmError`, and a record of every request: call, method, path, query, headers, body), `FixedClock`
(advanced by a span), `RecordingNotifier` (channel, title, text, actions) and
`FakeStore` (accounts in memory, seeded by the runner or the test). A scenario
is a JSON file in `scenarios/` at the repository root — `id`, `now` (+08:00),
`accounts[]` with `name`, `plan` and the payloads per call, optional
`events[]` — wired as both test resources and debug assets, so one file
drives the JVM tests and the on-device runner. `scenarios/normal.json`
reproduces the prototype's `state=normal`; `scenarios/badkey.json` holds the
`state=badkey` numbers (the key's refusal itself is what the runner's `fail`
extra stages). `forecast-normal`, `forecast-low`,
`forecast-crit`, `forecast-pace`, `forecast-out`, and `forecast-idle` carry
the monitor states of ticket #6. A negative event with `windowRemaining` and
optional `weeklyRemaining` seeds an earlier Sample for that scenario's own
account; the current response is still fetched through the fake API. `scenarios/stale.json` supplies the stale-state values and the
debug runner stages twelve minutes without an answer. The debug build
(`applicationId` with the `.debug` suffix)
adds `SeamActivity`: the activity shows the same `App()` on the fake graph,
following the system theme and font scale like the app. Its intent extras,
named after the prototype's own address:
- `scenario` — the scenario id (default `normal`);
- `open=account` with `acc=empty|new|invalid` — the first-run screens: no
  stored account; `new` opens the account page empty, `invalid` opens it in
  the state a refused verification leaves (name 新账号, the demo key, the
  note `Key 无效`);
- `open=resets` — opens the Reset list on the monitor;
- `open=settings,sec=background`, `mode=ondemand`, and `state=degraded` —
  monitoring settings, On-demand and the restricted-state notice;
- `notif=fgs` — the native Resident notification on the fake graph;
- `open=stats`, `ztab=record`, `zwaste=cycle|w12` — the records page
  and waste ledger, seeded by the shared `records` scenario.
  `records-expired` replays historical fake Reset-list and allowance responses
  and adds an evidenced expiry to the twelve-week range.
- `open=stats` with `zrange=today|7d|30d`, `zstep=1`, `zm=credits|tokens` and
  `zby=model|type` — opens the corresponding usage trend. The `statistics_ranges`
  scenario supplies the prototype's fixed figures for the recent ranges and an
  earlier week. `statistics_activity` adds its twenty-week activity series and
  the hourly series used to compare the 30-day view;
- `fail=allowances:key` — stages the key's refusal on the quota call and
  drives one refresh after the open poll, so the screen reaches the monitor's
  dead-key state with the scenario's last numbers (the state the prototype's
  `state=badkey` shows).

It is not a launcher entry.

## Tests

JUnit 4 + Truth, `kotlinx-coroutines-test`, Robolectric for the Compose UI
tests. The theme's values are asserted against the research document
(`docs/research/2026-11-27-zcode-design-system.md`, parsed at test time) and
against a verbatim copy of the design notes' Compose tables. The seam tests
script the seven calls, the queue, the four errors, the clock, the notifier,
and one test drives all three. A mock-server test drives the real transport,
and `GlmApiNeverLogsKeyTest` proves a key never reaches the log.

## License

Copyright (c) 2026 ChHsiching. This project's own source code and assets are
licensed under the GNU Affero General Public License v3.0 only
(AGPL-3.0-only); see [LICENSE](LICENSE). Commercial use is permitted subject
to its terms. Earlier versions offered under the Apache License 2.0 remain
available under the terms granted for those versions.

Third-party components retain their own copyright notices and license terms.
The Gradle wrapper (`gradlew`, `gradlew.bat`, and
`gradle/wrapper/gradle-wrapper.jar`) is distributed under the Apache License
2.0; its license text is in [LICENSES/Apache-2.0.txt](LICENSES/Apache-2.0.txt).
Dependencies declared in `gradle/libs.versions.toml` also retain their
respective licenses.

This project is independent and is not affiliated with ZCode.
