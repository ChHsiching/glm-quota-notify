---
status: accepted
---

# Kotlin + Jetpack Compose for the Android app

The app's riskiest requirements are all platform-native: specialUse
foreground services, exact alarms, boot receivers, probing Xiaomi-specific
settings deep links, and (later) a home-screen widget. Expo/React Native's
main justification — sharing TypeScript with a cloud worker — died when the
cloud was cut (ADR-0001). We build in Kotlin + Jetpack Compose and
distribute a release APK via GitHub Releases; no app-store involvement.
