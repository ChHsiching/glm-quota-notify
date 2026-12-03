# glm-quota-notify

A monitor for a GLM Coding Plan subscription on Android: it watches the
allowances, tells when each runs out, and says when a Reset in hand is best
used, so heavy agent tasks can be planned instead of being killed mid-run by
exhaustion. Local-first (ADR-0001): the app polls the GLM APIs directly,
decides locally, and posts local notifications; no cloud, no push channels.
Every screen is drawn in ZCode's design language (ADR-0004), reproduced from
the HTML prototype on the branch `prototype/ui`.

## Build and test

You need JDK 17 (`JAVA_HOME`, on the owner's machine `C:\jdk17` — the Android
Studio JDK's path contains parentheses and breaks the SDK's batch scripts) and
the Android SDK (platform android-36, build-tools). `local.properties` points
at the SDK and stays out of git.

```bash
./gradlew --no-daemon :app:testDebugUnitTest   # the whole suite
./gradlew --no-daemon :app:assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

On the owner's shared machine every Gradle command and every emulator session
runs under the lock, one at a time:

```bash
bash /c/Users/Administrator/Git/gqn-impl/tools/heavy.sh "#2 build" -- ./gradlew --no-daemon :app:assembleDebug
```

Keep the heap sizes `gradle.properties` sets (the test tasks run with 1536m at
most), and pass `--no-daemon` to every invocation.

CI (`.github/workflows/ci.yml`) runs the suite and builds the debug APK on
every push and pull request, and keeps the APK as an artifact for 14 days.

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
JDKs read and write. Answer the prompts; the two passwords it asks for
become two of the secrets below.

### Set the four secrets once

Settings › Secrets and variables › Actions › New repository secret:

| Secret | Value |
|---|---|
| `RELEASE_KEYSTORE` | the keystore file as base64, with no line breaks: `base64 -w0 glm-quota-notify-release.keystore` (Git Bash), or `[Convert]::ToBase64String([IO.File]::ReadAllBytes('glm-quota-notify-release.keystore'))` in PowerShell |
| `RELEASE_KEYSTORE_PASSWORD` | the store password from `keytool` |
| `RELEASE_KEY_ALIAS` | `glmquotanotify` |
| `RELEASE_KEY_PASSWORD` | the key password from `keytool` |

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
  system and the GLM Coding Plan's UI facts that `notes/api-shapes.md`
  condenses for the implementers.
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

## Screenshots: the AVD and the shoot script

The screenshot emulator is an AVD named `gqn_shot` (not committed; the first
run creates it). It is the prototype's reference device: 400 x 869 dp at three
pixels per dp, portrait, hardware keyboard on.

```bash
export JAVA_HOME=C:/jdk17
echo no | "$LOCALAPPDATA/Android/Sdk/cmdline-tools/latest/bin/avdmanager.bat" \
  create avd -n gqn_shot -k "system-images;android-36;google_apis;x86_64" -d pixel_6
# then set in %USERPROFILE%\.android\avd\gqn_shot.avd\config.ini:
#   hw.lcd.width=1200   hw.lcd.height=2607   hw.lcd.density=480
#   hw.ramSize=2048     hw.keyboard=yes      showDeviceFrame=no
```

The shoot script starts the AVD headless on port 5580, installs the debug APK
it is given, and for every argument
`name=scenario[,theme=light|dark][,ts=1|2][,open=account|resets|settings][,sec=background][,mode=ondemand][,state=degraded][,acc=empty|new|invalid][,fail=allowances:key][,height=DP]`
sets the night mode and the font scale, starts the on-device runner with the
scenario and the extras, waits for the screen to settle, and captures into
`<outdir>/<name>.png`. At the end it shuts the AVD down, always. It never
touches `emulator-5554` (the owner's emulator). The optional `height=DP`
sets a taller 400 dp-wide display for a full-page, 200% text comparison.
The optional `scroll=tail` captures the bottom when the emulator caps that height.
The `auto-screen-settings`, `auto-screen-exp`, and `auto-screen-completed`
previews reuse the synthetic `curve-normal` history for comparable charts.
`notif=autoreset` drives the fake Reset flow and captures the native shade
notification.
The optional `cur=week` taps the weekly curve selector before capture. The
`curve-normal`, `curve-low`, `curve-pace`, and `curve-out` fake scenarios
seed the prototype curve readings for chart comparisons. `curve-week` adds
prior weekend readings shaped by the prototype for the weekly comparison.
Record details use `open=win,w=0` for the newest window or `open=cyc,c=0`
for the oldest cycle, matching the prototype addresses. The `resetsoon`,
`resetexp`, and `reset-list` scenarios reproduce the Reset scenes; use
`open=resets` to open the Reset list. The reminder settings page uses
`open=settings`. Add `sec=background` for monitoring settings,
`mode=ondemand` for On-demand, or `state=degraded` to simulate a background
restriction. `open=onboard` opens Setup; add `setup=pending` or
`state=degraded` for the corresponding shared fixtures. The Setup differences
from the prototype and the OS limitations are recorded in
`docs/design/2026-12-03-resident-setup.md`. `notif=fgs` starts the real foreground service on the fake graph
and captures the system notification surface. Self-check uses `open=health`; add
`state=night`, `state=degraded`, or `mode=ondemand` for its shared fake scenarios.
`notif=test` exercises its test reminder on the native alerts channel. See
`docs/design/2026-12-04-self-check.md` for the observed-log semantics and
prototype differences.

```bash
bash scripts/shoot.sh app/build/outputs/apk/debug/app-debug.apk \
  /c/Users/Administrator/Git/gqn-impl/shots/t2/app \
  head-light=normal,theme=light head-dark=normal,theme=dark head-ts2=normal,theme=light,ts=2
```

Pair the shots with the prototype's (`gqn-impl/tools/protoshot.py`,
`gqn-impl/tools/pair.py`) and look at every pair.

### Notification examples

The debug runner accepts `notif=low30|low15|pace|out|weeklow|weekout|resetsoon|recovered|fgs`.
It drives the corresponding `alert-*.json` scenario through the fake API,
fixed clock and recording notifier, then posts that recorded content through
the Android notification adapter. The low-allowance, forecast and exhausted examples use a fake available
Reset and show the real `使用重置额度` action. Obtained and expiry examples
show the real `使用` action. Actions open the account's matching confirmation;
they never spend a Reset without a separate confirmation.

The runner also accepts `notif=peaksoon|peakend|failed|badkey`. These use the
shared fake scenarios, fixed clock, and recorded notification content; the
failed example seeds a successful sample 12 minutes earlier and two failed
polls. Retry and refused-key destinations are the same typed routes used by
the app.

The screenshot script expands Android's own notification surface; its layout
and interaction depend on the emulator's System UI and differ from the
HyperOS illustration in the prototype. `GQN_NOTIF_SHADE_HEADS=1` uses the
expanded native shade for high-priority examples when a floating card is not
shown on the emulator. The optional `GQN_NOTIF_DIAG=1` mode checks permission,
channel records and the visible title on the dedicated AVD. The floating
presentation on a HyperOS device remains unverified.
## The packages, for the implementers of the later tickets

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
  Setup and Self-check destinations are staged for their own tickets.
- `ui` — `App()` (takes the graph; owns `AppModel`, the two screens of ticket
  #4 and the formatter of the prototype's time and figure words), `PageHead`
  (every page's head), the icons copied as `ImageVector` from the prototype,
  and `ui/theme` (`GqnColors`, `GqnType`, `GqnShapes`, `GqnDimens`,
  `GqnTheme`): every value from the design tokens, Material3 underneath, no
  Material default where a token defines a value.
- `graph` — `GqnGraph`: the one object that wires them. Two factories: `real`
  (a process-scoped graph shared by the activity and service, with the
  Keystore-backed store and real transport) and `fake` (the seam's fakes, with the accounts the runner seeds). The
  transport is asked for by key (`apiFor`): the stored account's key for the
  monitor's polls, the typed one for a verification. The boundaries whose
  tickets have not landed stand in as `UnbuiltBoundary`, which refuses
  loudly on first use.

The expiry ledger uses successful Reset-list observations around the validity
boundary. A disappearance or unavailable record before expiry, a changed
Reset timestamp, or an unresolved use cannot prove an unused expiry. Its value
comes from a boundary Sample, or equal readings on both sides in the same
allowance period. If no reading supports a value, the ledger keeps it unknown;
when monitoring misses the boundary, it does not invent an expiry.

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
