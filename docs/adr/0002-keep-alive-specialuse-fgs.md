---
status: accepted
---

# Keep-alive via specialUse foreground service, user-hideable notification, alarm watchdog

Android requires a foreground service to show a notification and caps
`dataSync` services at 6h/24h, while HyperOS may night-freeze non-messaging
apps and the owner refuses a mandatory notification-bar entry. We run the
monitor as a `specialUse` foreground service (no runtime cap) on a
MIN-importance silent channel that the user may disable entirely for a clean
notification bar (the service survives), backed by a restart stack:
START_STICKY with null-intent re-init, BOOT_COMPLETED/MY_PACKAGE_REPLACED
receivers, and a condition-triggered exact-alarm watchdog (5–15 min) that
restarts the service when dead. Degradation is never clock-scheduled;
foreground is never degraded. An On-demand monitoring mode exists for users
who want zero background activity.

## Consequences

- Battery-optimization exemption is a first-class onboarding step: it
  legalizes background service starts and unthrottles the watchdog alarms.
- The survival self-check screen is required, because HyperOS freeze behavior
  varies per build and must be shown from real data.
