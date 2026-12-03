# Reset alerts

A successful Reset-list read is compared with the previous successful payload
for the same account. The first successful read establishes a baseline: it does
not prove when a Reset was obtained. A failed, throttled or unfinished read
cannot establish an addition or disappearance. Only available, unexpired
records can produce an alert.

Obtained and expiry delivery are recorded separately for each account, Reset
kind and record ID. Evidence of an addition is committed in the same transaction
as the winning successful list read, so an interrupted delivery can resume and
a superseded read cannot invent an event. This state survives a reopened store
and is cleared with the account. A Reset accepted for use, or reconciled as used by the existing
Reset manager, cannot later trigger its expiry alert. The default setting
alerts on acquisition and within one hour of expiry; the fifteen-minute
setting alerts only before expiry. A Reset acquired while either of those
acquisition alerts is disabled is not announced retroactively. A pause, global
alert switch, Resident mode and notification permission are checked before
posting. Pending events remain eligible after a pause while the record is
still available and the corresponding alert choice remains enabled.

The `使用` and `使用重置额度` actions carry the account ID, kind, record ID,
grant type and expiry. They open the existing confirmation only after checking
the current account, trusted list, earliest eligible record and gain. A changed,
expired or no-longer-earliest target returns to the Monitor Page with the
existing update message; it is never silently replaced. Posting or tapping a
notification never submits a Reset request.

The app posts native Android notifications. Android controls the notification
shade, expansion and heads-up presentation, and individual manufacturers may
change first-tap behavior. The AOSP emulator checks the expanded action in the
native shade; HyperOS floating presentation and first-tap behavior remain
unverified. The obtained alert is a heads-up notification as required by #28,
which supersedes the older prototype illustration of a shade-only notice.
