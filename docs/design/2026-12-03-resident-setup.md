# Resident Setup and Android system state

Setup follows the first successfully stored account and is also available from
Settings. Its `openSetupPage` entry point is available to the Self-check.
Returning from Setup goes back to the page that opened it. Choosing On-demand
persists the existing monitoring mode and stops the service and its watchdog.

The prototype illustrates a phone with five setup rows. Android can read the
app-wide notification state, the battery-optimization exemption, and exact
alarm access. Xiaomi power policy and autostart have no supported read-back
API, so their rows say `未确认` even after a settings screen has been opened.
Those vendor-specific rows are omitted on other manufacturers. Xiaomi deep
links are attempted only on Xiaomi-family devices when resolvable; standard
settings and app details are fallbacks. These device-specific links have not
been verified on the target HyperOS phone.

The prototype's promise of restarting within 15 minutes is replaced with
`监控被结束后尝试重新启动`. Android can delay or suppress background work,
including exact alarms. The battery and power-policy reasons say that they
reduce restrictions rather than promise unrestricted execution or claim the
two controls are identical. The autostart reason likewise says the app tries
to start after a boot or update. The prototype-only note saying that a row tap
simulates a return from Settings is omitted from the real app. If storing the
first account fails, `保存失败` remains on the form instead of advancing.

The Android 16 emulator uses its native system bars, font metrics and
nonlinear font scaling. In the 200% captures its larger text therefore does
not scale linearly like the HTML reference; it remains native and readable.

When Android restricts background execution or refuses a service start, the
app attempts a network-constrained poll on a 15-minute JobScheduler cadence.
This is an attempted minimum interval rather than a delivery guarantee: Android
may defer jobs or prevent background execution in the Restricted state. The
open app retains its ordinary polling cadence, and Self-check reports observed
attempts and completions rather than invented scheduled times.
