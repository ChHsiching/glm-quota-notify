# Burn Rate estimation from Samples

The quota endpoint does not provide a timestamped request ledger in the
captured payloads. A Sample records the remaining credits and the reset times;
it does not say when, or even whether, a request occurred between two polls.
The app estimates consumption from a fall between comparable Samples of the
same account, using `remaining` or the difference between `usage` and
`currentValue` when the former is absent. A rise, a change of window refresh, or a gap longer than 30
minutes cannot establish that interval's consumption. Intervals across such
gaps are excluded rather than treated as inactivity.

For the last 30 minutes, any observed fall gives a measured standard-price
Burn Rate over the valid observed intervals in that period. A complete
30-minute span of comparable Samples with no fall is treated as no requests.
This is an inference from credits, not a request count: zero-cost requests,
rounding, and changes hidden between polls cannot be ruled out. In that state
the window forecast is flat to its refresh. With incomplete coverage and no
fall, recent activity is unknown, not zero.

When no recent fall is observed, the historical rate uses valid observed
intervals from the last seven days in the current price regime. The denominator
is observed time in that regime, including observed zero-consumption time; it
is not seven assumed days of coverage. Even one valid interval is usable.
Without any valid interval at that price the rate is unavailable. No other
account's Samples substitute for missing history.

For an interval straddling a price boundary, the actual spending times are not
known. The estimate allocates observed credits uniformly over elapsed time,
then divides each part by its price (1 in Peak Hours, 0.5 otherwise). A clipped
interval is apportioned the same way. This is an assumption, not a measured
split. A projection uses the standard-price rate multiplied by the known price
at each future moment.

The spec asks the pace line to disclose a quiet half hour, but the prototype
contains no corresponding string. The owner authorized the one additional
screen string `近 30 分钟无请求`; all existing prototype strings are retained.
The spec's flat *future* forecast on a quiet half hour takes precedence over
the prototype's example of a flat past and an extrapolated future. The Weekly
Cycle's usual-day forecast and its no-history notice belong to ticket #7.

## Prototype comparison notes

The six #6 fixtures cover normal, low, critical, pace warning, used-up and
idle states in light, dark and 200% text. Their screenshot pairs are stored in
the local `gqn-impl/shots/t6/pairs` review directory. The allowance curve is
owned by #7; the Reset pill and controls, advice and automatic-reset row are
owned by #20, #21 and #23 respectively and are absent in this slice.

Android draws its own status and navigation bars and uses system font metrics
and nonlinear font scaling. At 200%, the existing Peak Hours and daily-usage
rows can wrap differently from the browser prototype. These native and
previous-ticket differences are visible in the comparisons; they are not a
claim of pixel-identical rendering.
