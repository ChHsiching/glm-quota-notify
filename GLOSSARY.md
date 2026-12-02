# GLM Quota Notify

A monitor for a GLM Coding Plan subscription on Android: it watches the
allowances, tells when each runs out, and says when a Reset in hand is best
used, so heavy agent tasks can be planned instead of being killed mid-run by
exhaustion. The screens are in Chinese; this glossary gives each term with
the word the screens use.

## Language

**Account** (账号):
A GLM Coding Plan identified by its API key. The app monitors any number at
once; none is primary, and an account is never named after its plan.
_Avoid_: key, profile, primary and backup

**Allowance** (额度):
The credits a plan grants for a period: a Five-Hour Window's and a Weekly
Cycle's. A tile shows each as a percentage; what a window can use is the
lesser of the two.
_Avoid_: quota, limit, balance

**Usage Credit**:
The unit a Coding Plan is metered in. Each plan grants a fixed number of credits
per Five-Hour Window and per Weekly Cycle.
_Avoid_: points, gems

**Token**:
What a model reads and writes. A credit's worth of tokens depends on the model
and on the price of the moment; the allowances are never counted in tokens.
_Avoid_: tokens as the unit of an allowance

**Five-Hour Window**:
The usage period that opens at the first metered request after the previous
refresh; five hours later the credits return to full. Before the first request,
and after a Reset until the next prompt, the window may have no reset time.
_Avoid_: session, fixed window, 5h quota (that is the credit amount, not the period)

**Weekly Cycle**:
The 7-day period over which the weekly allowance is measured, anchored at the
order and moved to the moment a Weekly Reset is used.
_Avoid_: monthly quota, calendar week

**Peak Hours**:
Weekdays 14:00–18:00 (UTC+8), when a credit's worth of work costs the standard
rate; outside them half. Holidays are not excepted: the rule is the weekday.
_Avoid_: rush hours, peak pricing

**Reset** (重置额度):
A granted credit that refills an allowance at once and restarts its clock. A
Five-Hour Reset refills the window; a Weekly Reset refills both. Each is used
within its Reset Validity, by name, and cannot be undone.
_Avoid_: card, boost, coupon, 刷新

**Reset Validity** (有效期):
The time range in which a Reset can still be used.
_Avoid_: expiry timer

**Reset Plan** (额度规划):
The algorithm's answer on a Reset in hand: use it now, use it at a stated
moment, or keep it, with three figures (when work can go on, how long it lasts
unbroken, the tokens of the period) and a reason. It rests on the Burn Rate,
the prices ahead and the resets' validity, and it changes only when its way
is clearly worse.
_Avoid_: suggestion, advice, forecast of the reset

**Automatic Reset** (自动重置):
The switch that lets the app execute a Reset Plan's trigger without asking.
Off by default. It never acts on stale data, with a request in flight, or for
a gain of zero.
_Avoid_: auto-boost, smart reset

**Burn Rate**:
The pace at which credits are consumed, in credits an hour at the standard
rate: the last 30 minutes while the owner is working, otherwise the average of
the last seven days at the same price.
_Avoid_: usage speed

**Wasted Credits**:
Credits that were never used: window credits overwritten at a refresh, weekly
credits lost at the cycle's refresh, the remainder a Reset overwrites, a Reset
that expired unused.
_Avoid_: lost quota, unused quota

**Lead Time**:
How far ahead of an event an alert fires. Alerts must lead events, never
coincide with them.
_Avoid_: reminder delay

**Alert Threshold**:
The remaining-credit percentage that triggers a scarcity alert.
_Avoid_: warning level

**Sample** (采样):
One reading of the usage endpoints at a poll: the allowances, the credits left,
the reset times. Samples are kept for 90 days, then folded into one curve per
window and per cycle.
_Avoid_: record, data point, snapshot

**Monitor Page** (监控页):
The first screen: a tile per allowance with the percentage and the reset time,
the pace in clock times, the Reset Plan's sentence, and the actions of the page.
_Avoid_: Watch Mode, dashboard, monitor screen

**Monitoring Mode**:
Whether watching continues when the app is closed: Resident (a foreground
service keeps monitoring) or On-demand (fetching only while the app is open).
_Avoid_: background mode

**Setup** (后台运行设置):
The page that asks for what Resident mode needs on this phone: the notification
permission, battery saving off for the app, autostart. It names only what the
phone lacks.
_Avoid_: permission page, onboarding

**Self-check** (运行自检):
The page that proves the pipeline end to end: one poll, the clock's offset from
the server, a test notification, the service's state.
_Avoid_: diagnostics, debug page
