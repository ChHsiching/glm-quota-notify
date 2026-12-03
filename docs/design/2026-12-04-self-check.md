# Resident Self-check

The Self-check reads its evidence from local observations. The Resident polling
loop records a planned slot when it schedules one, then records an attempt and
completion separately. A completion with an error remains a completion and is
also counted as a failed fetch. A manual or On-demand fetch is not a Resident
slot. Intentional rescheduling or stopping cancels an unstarted slot; a stopped
or zero-account period is never filled with assumed work. The log prunes slots
older than 48 hours when it records a new run, keeping enough for the last 24
hours and the last completed night.

The log stores only the account digest, never its key. A foreground process
that disappears can leave its last known scheduled slot incomplete; slots
that were never actually scheduled remain unknown rather than being inferred.
The last observed night gap is retained independently of the once-only Monitor
Page banner. For multiple missed-slot gaps, time ranges are shown only when
completion records from the same account bound every displayed gap. The
range names those bounding completions; the scheduled-gap length counts the
missed intervals between them. Android's degraded JobScheduler does not expose exact future wake
times: its actual attempts and completions are recorded without inventing a
planned denominator or treating its nominal 15-minute minimum as an observed
interval.

The verdict checks readable permissions, restriction or a stopped service,
the watchdog, the server offset, and fetch failure in that order. Vendor
settings whose values Android cannot read are shown as unconfirmed; opening a
settings page does not confirm them. A missing server Date header is unknown,
not a zero offset. The displayed interval comes from a recorded scheduled
Resident run. The test reminder deliberately bypasses alert preferences but
still checks notification permission and the alerts channel.

The shared fake-only `scenarios/self-check.json` drives both JVM tests and the
on-device runner. Its normal day and night reproduce the prototype counts. Its
night interruption uses one-minute observed slots and an observed gap of 3
hours and 12 minutes. Its planned and completed counts remain internally
consistent across the day and night, unlike the prototype figures for this
scene. Its restricted fixture records the actual 15-minute cadence instead of
pretending that 1,440 minute slots were planned.
The Self-check adds the server offset requested by the issue to the prototype's
settings card. Android's native notification shade differs from the HyperOS
illustration in the prototype; the test reminder is posted on the real alerts
channel in the dedicated emulator.