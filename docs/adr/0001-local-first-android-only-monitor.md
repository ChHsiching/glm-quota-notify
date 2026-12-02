---
status: accepted
---

# Local-first, Android-only monitor — no cloud, no push infrastructure

The owner's phone cannot rely on FCM (Google's push connection is blocked on
mainland networks without an always-on proxy) and MiPush is closed to
personal developers, so a cloud worker's push would be undeliverable where it
matters; the owner also rejected any cloud custody of the API key. We decided
the Android app itself is the complete monitor: it polls the GLM APIs
directly, decides locally, posts local notifications, and keeps everything
on-device. Desktop clients, a cloud component, and all push channels
(FCM/MiPush/ntfy/WeCom) are explicitly out of scope — see
`docs/research/2026-11-18-app-push-channels.md` before reopening any of them.

## Considered Options

- Cloud worker + FCM/Web Push — rejected: undeliverable without proxy; key
  custody concerns; owner cut desktop entirely.
- App keep-alive + local notifications — chosen.
- Periodic WorkManager — rejected: Doze and the vendor's freezer delay it by
  hours; the watchdog inside ADR-0002 is a condition-triggered exact alarm.

## Consequences

- Wasted-credits accounting must tolerate gaps (reconstructed from the last
  snapshot + new-window detection).
- Multi-device sync is absent by design.
