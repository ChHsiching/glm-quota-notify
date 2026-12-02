# App push channels: FCM on a China-ROM Redmi, MiPush feasibility, app stack, desktop Web Push

Research date: 2026-11-18. Companion report: `2026-11-18-deployment-and-push-channels.md` (deployment-side).

Method: primary sources first (official docs, platform docs, source-code-level technical investigations); community reports (blogs, GitHub issues, V2EX) are used only as delivery-reality evidence and are labeled **[community]**. Every claim carries a confidence tag: **high** (official/primary source), **medium** (reputable secondary or consistent community evidence), **low** (single anecdote or unverified).

Product context recap: Cloudflare Worker polls GLM Coding Plan usage APIs and fans out alerts; phone client is a native Android app on Redmi K90 Pro Max (HyperOS China ROM, mainland network, developer, GMS installable per user); desktops on possibly-mainland networks; GLM API key lives only in the Worker.

---

## A. FCM delivery reality on a China-ROM Xiaomi/HyperOS phone in mainland China (2026)

### A1. Can GMS be properly enabled on a 2025-era Redmi (HyperOS China)?

- HyperOS China ROMs ship a built-in GMS core with a user-facing toggle: Settings → (More settings →) Accounts & sync → "谷歌基础服务" (Google basic services). After enabling it, you sideload/install the Google Play Store; the community-maintained reference is the `sky22333/Google-Play-Store` GitHub repo (Play Store / Play Services / Services Framework packages), plus one-click installer apps (OurPlay, Appark). **[community, medium]** Sources: https://github.com/sky22333/Google-Play-Store ; https://jichangfast.com/blog/anzhuang-anzhuang-google-play ; https://appark.ai/cn/google-play-installer
- On some HyperOS 3.0 devices the toggle is missing and GMS must be activated by manually installing the APKs; on HyperOS 3 the old "MIUI optimization" developer toggle (a classic FCM workaround) has been removed from Developer options. **[community, medium]** Source: https://zhul.in/2026/02/20/xiaomi-china-version-fcm-push-debug (first-hand Xiaomi 15 / HyperOS 3.0.7.0 China, 2026-02)
- Breakage after ROM updates is real and build-dependent: a code-level investigation across three China HyperOS builds (Android 16 / API 36) found identical hardware generations where one build kept FCM alive and two froze Google Play Services after lock — i.e., a ROM update can silently flip FCM from "works" to "broken". **[high]** Source: https://github.com/dingwen07/hyperos-fcm-fix/blob/main/docs/xiaomi-hyperos-gms-fcm-greezer-investigation.md (decompiled PowerKeeper/Greezer code + live ADB tests, 2026-07)
- Bottom line for A1: yes, GMS is installable/enableable (matches the user's assertion), but it is a moving target across HyperOS builds. **[medium]**

### A2. With GMS enabled and NO VPN/proxy on a mainland network: does FCM arrive?

Network layer:

- FCM's device-side long connection uses `mtalk.google.com` on ports 5228 (primary), 5229, 5230; Google does not publish fixed IPs. **[high]** Source: https://firebase.google.com/docs/cloud-messaging/network-configuration
- Since ~May 2025, `mtalk.google.com` is blacklisted in mainland China and connections are RST; the `alt1`–`alt8-mtalk.google.com` backups were initially reachable but their IPs started getting blocked too by late June 2025. **[community, medium→high consistency]** Sources: https://github.com/microg/GmsCore/issues/2913 ; referenced GFW-analysis thread https://github.com/net4people/bbs/issues/476 (June 2025) and a V2EX thread "mtalk.google.com 被阻断" (2025-06-03).
- Microsoft's official docs state plainly: "As Google Play and FCM (Firebase Cloud Messaging) are not available in China, it is necessary to use different app stores and push services." **[high]** Source: https://learn.microsoft.com/en-us/azure/notification-hubs/notification-hubs-baidu-china-notifications (Mar 2025)
- So without a proxy, there is no reliable FCM delivery path on ANY Android device in mainland China, regardless of ROM. The classic "Google Play/services are blocked since 2014" background: **[high]** https://stackoverflow.com/questions/44867403/is-there-any-issue-delivering-notifications-through-gcm-fcm-to-devices-based-in

ROM layer (applies EVEN when the network is fine — see A3):

- On China HyperOS builds with the newer Greezer "GMS limiter", when GMS becomes active while the screen is off, the system waits 10 s, removes `com.google.android.gms` from the Aurogon allowlist, and quick-freezes the GMS UID (`cgroup` freezer), killing the FCM/MCS TCP connection to `mtalk.google.com:5228`. **[high]** Source: https://github.com/dingwen07/hyperos-fcm-fix/blob/main/docs/xiaomi-hyperos-gms-fcm-greezer-investigation.md
- Foreground vs killed vs doze, first-hand measurement (Xiaomi 15 China, GMS on, US-exit Wi-Fi): with the app's "自启动" (autostart) enabled and battery saver set to "No restrictions", FCM delivers normally while the screen is ON even when the receiving app is killed from recents. One minute after screen-off the FCM connection is severed; notifications queue at Google and burst out on unlock. While charging, the connection survives lock. **[community, medium]** Source: https://zhul.in/2026/02/20/xiaomi-china-version-fcm-push-debug
- Fallback cadence: the ROM periodically re-wakes FCM while locked; measured inter-delivery gaps of 28–38 min ("every ~30 minutes, imprecise"). **[community, low-medium]** Source: same zhul.in post (n≈1.5 rounds of testing).
- Android Doze/AOSP whitelists do NOT protect against this (Doze-whitelisted GMS was still frozen; `am unfreeze --sticky` did not override Greezer). **[high]** Source: dingwen07 investigation, "Path 5".

Conclusion A2: without proxy → FCM is effectively dead as a real-time channel (blocked network + ROM freeze). With screen on and app opened, backlog drains immediately. **[medium-high overall]**

### A3. If the user runs an always-on VPN/proxy, does FCM become reliable?

- Network reachability: yes — a proxy restores `mtalk.google.com:5228` reachability; one V2EX user: "我自己是用的 fcm，要看梯质量，只要连上 fcm，推送基本都是实时的" (depends on proxy quality; once FCM connects, push is essentially real-time). **[community, medium]** Source: https://www.v2ex.com/t/1163859 (2025-10)
- BUT the HyperOS Greezer freeze is network-independent: the dingwen07 test LAN reached Google directly (no VPN, fake-IP routing to Google working), a Pixel on the same LAN held FCM indefinitely, while the Xiaomi froze GMS on screen-off. So VPN alone does NOT fix screen-off delivery on affected China builds. **[high]** Source: https://github.com/dingwen07/hyperos-fcm-fix/blob/main/docs/xiaomi-hyperos-gms-fcm-greezer-investigation.md ("Network observations")
- Known no-root mitigations for the freeze:
  - Keep `com.google.android.gms` inside Xiaomi's hidden `Settings.System.MILLET_NO_RESTRICT_APP` set (the package-specific Greezer exemption). Shell/Shizuku can write it, but PowerKeeper regenerates the set on any per-app policy change, so it needs continuous repair; there is also a no-root app that does exactly this via the user-grantable "Modify system settings" permission: FCMGuard-HyperOS (HyperOS 3/4 China). **[high]** Sources: https://github.com/dingwen07/hyperos-fcm-fix ; https://github.com/ReedGAOOO/FCMGuard-HyperOS
  - Setting Google Play Store (com.android.vending) to "No restrictions" disables PowerKeeper's separate GMS network firewall (`gms_wall`) but does NOT stop Greezer freezing. **[high]** Source: dingwen07 investigation, "Path 4".
  - Setting Gboard as the default input method (its persistent IME process keeps GMS alive) — works, first-hand. **[community, low-medium]** Source: zhul.in post, section 5.
  - Charging keeps the connection alive during lock. **[community, low]** Source: zhul.in post.
- IPv6-to-Google from CN as a bypass: no 2025–2026 evidence found either way. **[could not verify]**

Verdict A3: with always-on proxy + FCMGuard (or Shizuku/MILLET repair, or Gboard) + autostart/no-restrictions for the app, FCM is reliable including screen-off on affected builds; without the ROM-level fix, expect ~30-min delays while locked and burst delivery on unlock. **[medium-high]**

### A4. Firebase project setup for a hobby dev + sending from a Cloudflare Worker

- Free tier: FCM is free on the no-cost Spark plan; per the 2026 pricing page a cap of 100,000 messages/day/project applies on Spark from Sept 1, 2026 — irrelevant at quota-alert volumes (a few messages/day). **[high]** Sources: https://firebase.google.com/pricing ; https://stackoverflow.com/questions/78382578/push-notification-limits-on-fcm-http-v1-and-i-am-under-spark-plan
- Creating the project + Android app + google-services.json: all Google web consoles are blocked from mainland China without a proxy (Google services blocked since ~2014; Microsoft and community docs agree Firebase console/APIs are unreachable). Plan on doing setup once over a proxy. **[medium]** Sources: https://learn.microsoft.com/en-us/azure/notification-hubs/notification-hubs-baidu-china-notifications ; https://stackoverflow.com/questions/44867403/... (background). (No direct 2026 reachability measurement of `console.firebase.google.com` found — see "could not verify".)
- FCM HTTP v1 from a Cloudflare Worker: the official `google-auth-library` is Node-crypto based and not edge-compatible; the standard pattern on Workers is to mint the service-account RS256 JWT yourself with WebCrypto (`crypto.subtle.importKey` + `sign`, or the `jose` package), exchange it at `https://oauth2.googleapis.com/token` for a ~1 h access token, cache in KV, then POST to `https://fcm.googleapis.com/v1/projects/{id}/messages:send`. Documented community pattern + a purpose-built package exist. **[high]** Sources: https://firebase.google.com/docs/cloud-messaging/send/v1-api (auth model) ; https://community.cloudflare.com/t/example-google-oauth-2-0-for-service-accounts-using-cf-worker/258220 ; https://ryan-schachte.com/blog/oauth-cf ; npm package `fcm-notifications-from-cloudflare-workers` (Worker-optimized FCM v1 sender). No known Workers runtime limitation blocks this (Workers expose SubtleCrypto incl. RS256/ECDSA: https://developers.cloudflare.com/workers/runtime-apis/web-crypto/).
- Key custody fits the user's constraint: the GLM key AND the Firebase service-account key both live only in Worker secrets; the app holds just its FCM token and calls the Worker. **[high, design]** Source: https://firebase.google.com/docs/cloud-messaging/send/v1-api (token model)

---

## B. MiPush (小米推送) personal-developer feasibility — re-verified against dev.mi.com

### B1. Does 小米开放平台 offer PERSONAL developer registration? — **NO. Confirmed, primary source.**

- Official "开发者账号注册标准" (updated 2024-09-24): "小米应用商店暂不接受个人开发者账号申请" (Xiaomi App Store does not accept personal developer account applications). Account organization types are exactly: 企业 (enterprise), 政府/事业单位 (government/public institution), 港澳台和其他组织 (HK/Macau/TW and other organizations). **[high]** Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1731
- The older account-registration doc (pId=1145) says the same: "开发者账号组织类型分为 企业、政府/事业单位、港澳台和其他组织" and the whole document covers only enterprise certification (business license + legal-person or corporate-bank-payment verification, 1–3 workday review). **[high]** Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1145
- This hard-confirms the earlier research conclusion: there is no 个人 (personal) account type, so an individual cannot register a developer account at all — and therefore cannot create an app, enable MiPush for it, or get AppID/AppKey. The gate is upstream of any push-specific rule. **[high]**
- Contradicting third-party docs exist (JPush/Aliyun aggregate tables claiming "小米: 个人开发者账号即可"): these are outdated relative to the primary source above. Treat them as stale. **[medium]** Source: https://docs.jiguang.cn (vendor-channel application guide)

### B2. MiPush integration requirements (moot given B1, recorded for completeness)

- Prerequisites per the official Android quick-start: open a developer account → after account review, create an app in the console → enable the push service for the app → download SDK/demo. **[high]** Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1543
- The client registers and gets a RegID (also alias/userAccount/topic targeting); server sends via MiPush Server API/SDK. Nothing in the quick-start itself requires store listing, but store upload requires signed packages with a consistent signature. **[high]** Sources: pId=1543 ; https://dev.mi.com/distribute/doc/details?pId=1141
- Third-party aggregates state MiPush 正式环境 (production) additionally requires the app to be listed in the Xiaomi store (test environment limited); 2026 message-classification rules (消息分类/通知栏目 templates) tighten review further. **[medium, third-party]** Source: https://docs.jiguang.cn
- Whether a self-signed, unmaintained sideloaded app would keep push access long-term: no policy statement found. **[could not verify]**

### B3. Other vendors, one-liners (all: does an INDIVIDUAL get vendor system push for a sideloaded app?)

- 华为 Huawei Push Kit: personal developer accounts exist (ID-card verification) and can use Push Kit; but full production pushes are gated on app review/listing, and HarmonyOS-next Push Kit requires listing for full-scope notification messages. **[medium]** Source: https://developer.huawei.com/consumer/cn/doc/harmonyos-guides/push-kit-guide
- 荣耀 Honor: push requires an enterprise developer account (per Aliyun/JPush aggregate docs). **[medium]** Source: https://docs.jiguang.cn
- OPPO: personal registration possible, but 通知栏推送 (notification-bar push) requires the app to be listed in the OPPO store; before listing only a 1000 msgs/day test quota. **[medium]** Source: https://open.oppomobile.com/documentation/page/info?id=10195 (via aggregate summaries)
- vivo: enterprise account required AND app must be listed on the vivo store for the vendor channel. **[medium]** Source: https://dev.vivo.com + https://docs.jiguang.cn
- Architectural note (decisive): vendor push SDKs deliver only through that vendor's own ROM. On a Redmi, Huawei/Honor/OPPO/vivo channels are physically irrelevant; the only vendor channel on the user's phone is MiPush — which is account-gated shut. So "ANY vendor system-push open to individuals for sideloaded apps on THIS phone" = no. **[high, architectural]**

---

## C. Android app stack for a thin push + dashboard app (2026)

### C1. Expo receiving direct FCM data messages (no Expo push servers)

- Yes, possible — but NOT in Expo Go. `@react-native-firebase` uses native code not compiled into Expo Go ("React Native Firebase cannot be used in the precompiled Expo Go app"); it works in a development build (config plugins / prebuild / `npx expo run:android` or EAS dev client). **[high]** Sources: https://rnfirebase.io/ (Expo integration notes) ; https://docs.expo.dev/push-notifications/push-notifications-setup/ ("Expo does not lock you into using Expo Services ... expo-notifications API is push-service agnostic"; direct FCM/APNs supported)
- With `@react-native-firebase/messaging` + notifee you receive FCM data messages directly from YOUR Firebase project and process them in-app (foreground handlers, background handler for data messages) — no exp.host/expo.dev servers in the loop. **[high]** Sources: https://rnfirebase.io/messaging/usage ; https://notifee.app (notifee docs)
- Expo Go only carries Expo's own shared-FCM push service, which is exactly what we must avoid. **[high]** Source: https://docs.expo.dev/push-notifications/overview/

### C2. Build/distribute + OTA

- EAS Build free tier: 15 Android + 15 iOS builds/month, 45 min/build cap, low queue priority. **[high]** Sources: https://expo.dev/pricing ; https://docs.expo.dev/build-reference/limitations ; https://expo.dev/changelog/2023-08-01-eas-free-plan-limits
- Local alternative: `npx expo run:android` / gradle APK works on Windows and sideloads fine via GitHub Releases. Note: `eas build --local` is only supported on macOS/Linux — on Windows it needs WSL and is explicitly untested/unsupported. **[high]** Source: https://docs.expo.dev/build-reference/local-builds/ ("On Windows, you can use WSL for local builds. However, we do not officially test against this platform and do not support Windows for local builds (macOS and Linux are supported).")
- OTA (expo-updates): can be pointed at any server implementing the Expo Updates protocol (self-hostable; Expo ships an example custom server; third-party ready-made servers exist), or disabled entirely (`expo.updates.enabled: false` / omit `updates.url`). EAS Update hosted service obviously depends on expo.dev reachability. **[high]** Sources: https://docs.expo.dev/versions/latest/sdk/updates/ ; https://github.com/expo/custom-expo-updates-server ; npm `expo-updates`
- expo.dev / expo.dev CDN reachability from mainland China without proxy: no direct evidence found. **[could not verify]** (Community blog posts about EAS from China describe slow dependency downloads and map-SDK pod timeouts, which is dependency-CDN, not expo.dev itself — https://juejin.cn/post/7319903480700764169, low.)

### C3. Expo/RN vs bare RN vs Kotlin+Compose for THIS app

| Criterion | Expo (RN, dev build) | RN CLI (bare) | Kotlin + Compose |
|---|---|---|---|
| Direct FCM data messages | yes, @react-native-firebase in dev build | yes, same libs | first-class (Firebase Android SDK) |
| Charts/line graphs | victory-native (Skia), react-native-gifted-charts — mature | same | Vico / MPAndroidChart — mature |
| Build toolchain friction on Windows | low for `expo run:android` (gradle local); EAS `--local` unsupported on Windows | medium (full gradle/native debugging yourself) | lowest friction (Android Studio first-class on Windows) |
| Code sharing with TS monorepo (Worker is TS) | excellent — app, worker, shared types all TS | excellent | none (Kotlin vs TS boundary via generated API types) |
| APK sideload via GitHub Releases | yes (local gradle or 15 free EAS builds/mo) | yes | yes |
| Ecosystem maturity 2026 | very high | high | highest for Android-only |

Sources: https://rnfirebase.io/ ; https://docs.expo.dev/build-reference/local-builds/ ; https://expo.dev/pricing ; (chart libs: https://github.com/FormidableLabs/victory-native-xl , https://github.com/patrykandpatrick/vico). Overall comparison judgment: **[medium]** (synthesis).

For a thin "register FCM token + call our Worker + draw a few lines" app, Expo-with-dev-build or plain Kotlin both fit; Expo wins on TS monorepo sharing, Kotlin wins on zero-RN-native-tooling risk on Windows and smallest dependency surface for push edge cases (HyperOS quirks above are OS-level and hit every stack equally). **[medium]**

### C4. Key-at-rest if the app ever holds a secret (2026 status)

- `EncryptedSharedPreferences`/`androidx.security:security-crypto` was officially deprecated at 1.1.0-alpha07 (April 2025); no further maintenance. Recommended paths: plain app-private storage (Android sandbox) when threat model is weak, or DataStore + Tink with keys in Android Keystore when real encryption is needed. Android Keystore itself remains the standard HW-backed key store. **[high]** Sources: https://developer.android.com/jetpack/androidx/releases/security ; https://developer.android.com/privacy-and-security/cryptography (Keystore)
- Note: in the decided architecture the app holds NO secret (GLM key stays in the Worker; app authenticates with its FCM token / a Worker-issued device token). **[high, design]**

---

## D. Web Push on desktop, esp. from mainland-China networks (2026)

### D1. Support matrix (VAPID Web Push)

- Standards-based Web Push (VAPID, same code across engines) is available in: Chrome 42+ (Chromium), Edge 17+ (Chromium), Firefox 44+ desktop / 48+ Android, Safari macOS 16+ / macOS 13 Ventura (full from 16.4), iOS/iPadOS 16.4+ (installed-to-home-screen web apps). **[high]** Sources: https://developer.mozilla.org/en-US/docs/Web/API/Push_API ; https://caniuse.com/push-api ; https://web.dev/articles/push-notifications-in-all-modern-browsers ; https://developer.apple.com/documentation/usernotifications/sending-web-push-notifications-in-web-apps-and-browsers
- Note: since the legacy `gcm_sender_id` era ended, all Chromium/Firefox/Safari subscriptions are VAPID; no vendor keys needed beyond your own P-256 pair. **[high]** Source: web.dev article above.

### D2. Push-service endpoints per browser + mainland reachability (no proxy)

Endpoint mapping:

- Chromium (Chrome, and Chromium-the-browser) → Google's push service (`fcm.googleapis.com`-family endpoints; historically `fcm.googleapis.com/fcm/connect/...`). **[high]** Sources: https://developer.chrome.com/blog/push-notifications-on-the-open-web ; community client implementations https://github.com/Francesco149/push_receiver , https://github.com/commandus/wpn
- Firefox → Mozilla autopush (`updates.push.services.mozilla.com` / `push.services.mozilla.com`), global US-hosted, no China mirror; Mozilla ended its China partnership (Beijing Mozilla) mid-2025. **[high]** Sources: https://mozilla-push-service.readthedocs.io ; https://support.mozilla.org/en-US/kb/push-notifications-firefox ; https://www.androidpolice.com/mozilla-announces-imminent-end-firefox-account-china/
- Edge (Chromium) → Microsoft WNS (`*.notify.windows.com`, e.g. `wns2-sg2p.notify.windows.com`). **[medium, community mapping]** Source: https://www.v2ex.com/t/1163859
- Safari → Apple's `webpush.push.apple.com`. **[medium, community]** Source: same V2EX thread.

Mainland reachability, no proxy:

- V2EX thread (2025-10-09): OP's Chrome subscribed successfully (logs clean end-to-end) but received nothing; a reply tested the three desktop endpoints and reported: "wns2-sg2p.notify.windows.com, web.push.apple.com, fcm.googleapis.com — 其中只有 fcm.googleapis.com 被墙了" (only fcm.googleapis.com is blocked). Another user: FCM push works and is real-time IF the proxy is good ("要看梯质量"). **[community, medium]** Source: https://www.v2ex.com/t/1163859
- Combined with the `mtalk.google.com` blocking (A2) and Microsoft's "FCM not available in China" statement, the consistent picture: **Chrome/Chromium Web Push from mainland China without proxy = undeliverable**; Edge (WNS) and Safari (Apple webpush) appear reachable; Firefox autopush reachability was NOT explicitly tested in that thread. **[medium]** Sources: V2EX thread + https://learn.microsoft.com/en-us/azure/notification-hubs/notification-hubs-baidu-china-notifications
- With proxy: Chrome Web Push works (community consensus in the same thread; proxy restores fcm.googleapis.com + the browser's GCM connection). **[community, medium]**

### D3. Browser-quit vs background behavior per OS

- Chrome/Edge (Chromium): push is delivered only while a browser process runs. Windows/Linux: closing the last window normally leaves the background process if "Continue running background apps when Google Chrome is closed" is enabled (System setting; enterprise policy `BackgroundModeEnabled` — process starts at OS sign-in and survives window close, enabling push for Gmail/Calendar-style apps). Fully quitting (Cmd+Q / Exit / disabling the setting) = no delivery until relaunch. **[high]** Sources: https://chromeenterprise.google/policies/background-mode-enabled ; https://support.google.com/chrome/thread/11476082/ ; https://support.google.com/chrome/thread/370124055/
- Firefox: push only while Firefox is running (no persistent background mode after quit); Firefox applies a push-message quota per subscription and expires subscriptions that go unused / when storage is cleared. **[high]** Sources: https://support.mozilla.org/en-US/kb/push-notifications-firefox ; https://developer.mozilla.org/en-US/docs/Web/API/Push_API ("Firefox allows a limited quota of push messages")
- Safari macOS: push delivered while Safari is running (macOS 13+); iOS requires the site added to Home Screen. **[high]** Sources: https://developer.apple.com/documentation/usernotifications/sending-web-push-notifications-in-web-apps-and-browsers ; V2EX thread notes (community).
- Linux: desktop notifications require a notification daemon (GNOME/KDE ship one; minimal WMs need e.g. dunst) and the browser running; otherwise the push may be received by the service worker but not displayed (or subscriptions silently decay). **[medium]** Sources: https://developer.mozilla.org/en-US/docs/Web/API/Notifications_API ; community reports of missing-daemon notifications. (MDN states service worker + notification API requirements; daemon specifics are community knowledge.)

### D4. Sending Web Push from a Cloudflare Worker

- The classic Node `web-push` package does not run on Workers (Node crypto). Known-good options: `web-push-neo` (any-JS-runtime: Workers/Deno/Bun/Node), `@block65/webcrypto-web-push` (RFC 8291 + VAPID on WebCrypto), or hand-rolled `crypto.subtle` (ES128GCM payload encryption + ECDSA VAPID JWT) per tutorials. Cloudflare's own Agents documentation covers Web Push from Workers (service-worker subscribe, VAPID key). **[high]** Sources: https://github.com/ryoppippi/web-push-neo ; https://github.com/block65/webcrypto-web-push ; https://developers.cloudflare.com/agents/agent-class/communication-channels/webhooks/push-notifications ; https://developers.cloudflare.com/workers/runtime-apis/web-crypto/ ; tutorial pattern: https://zudo.cloud (Web Push with VAPID on Workers, no web-push package)
- Practical shape for us: Worker stores subscriptions in KV/D1, sends via web-push-neo per endpoint; the GLM key and VAPID private key stay as Worker secrets. **[high, design]**

---

## E. Prior art (GitHub, 2026-11-18 searches)

GLM-specific (none is an Android app with remote push):

- `deluo/glm-quota-line` — CLI: GLM Coding Plan quota in Claude Code statusline. https://github.com/deluo/glm-quota-line
- `Howardzhangdqs/gcpusage` — GLM Coding Plan usage CLI (queries via z.ai/bigmodel Anthropic-compatible endpoint with the user's token; outputs used/total/percent). https://github.com/Howardzhangdqs/gcpusage
- `jeongsk/glm-coding-plan-statusline`, `wangjs-jacky/glm-coding-plan-statusline`, `Darkycl/claude-code-glm-statusline`, `n1majne3/zai-quota-hud`, `wangkezhong12/glmcpTool` — more statusline/CLI quota displays for GLM Coding Plan. (Found via GitHub search "glm coding plan".)
- `melon-hub/zai-usage-tracker` — VS Code extension tracking Z.ai GLM Coding Plan usage. https://github.com/melon-hub/zai-usage-tracker
- `pxvp2008/areYouOk` — GLM Coding Plan billing/usage stats web system (bills, API usage, tokens, spend). https://github.com/pxvp2008/areYouOk
- `imhcode/glm-prox-monitor` — Tauri 2 always-on-top pill/tray for GLM usage (Windows/Linux). https://github.com/imhcode/glm-prox-monitor
- Plus a swarm of GLM plan purchase-sniper scripts (out of scope).

Closest adjacent "usage monitor Android app" prior art:

- `hyunnnchoi/CodexBar-android` — Kotlin port of CodexBar (macOS): dashboard + Quick Settings tile + background refresh + persistent notification + local "push alert when quota resets", encrypted credential storage, APK on GitHub Releases, NO backend and NO remote push (all on-device). https://github.com/hyunnnchoi/CodexBar-android — **closest architectural template for our app minus the Worker/FCM part.**
- `riteshbonthalakoti/ClaudeWatch` — Flutter Android app monitoring Claude/Codex/Cursor/Gemini usage (starter-stage). https://github.com/riteshbonthalakoti/ClaudeWatch
- `U0001F3A2/cc-usage-app` — RN universal app (iOS/Android/Web) with dashboard, thresholds/alerts, sync via Supabase. https://github.com/U0001F3A2/cc-usage-app
- `Pluto596Polite/ClaudeUsage` — native Android app + widget for Claude usage (WebView login, cookie captured, internal API polled via WorkManager every 30 min; all on-device). https://github.com/Pluto596Polite/ClaudeUsage
- `lucsenl/claude-meter` — Android client for Codex usage. `isg32/claude-monitor-android` — Android Claude Code usage monitor. `BabyCatBE/ai-usage` — Windows widget + Android app + widget for ChatGPT/Claude/OpenCode limits with E2E-encrypted phone link. `deviffyy/OpenQuota` — cross-platform open quota tracker. `tddworks/ClaudeBar`, `akitaonrails/ai-usagebar`, `Nanako0129/syrtis`, `QuotaBar/QuotaBar` — macOS menu-bar quota meters. https://github.com/lucsenl/claude-meter etc.
- Gap confirmed: **no existing open-source project combines GLM Coding Plan quota + server-side polling (key off-device) + remote push to an Android app.** Closest gap-fillers are CodexBar-android (app side) and gcpusage/areYouOk (GLM query side). **[high, direct search result]**

---

## Verdict table

Works-without-proxy / works-with-proxy are stated for MAINLAND CHINA networks, for the Redmi K90 Pro Max (phone) or desktops (web push).

| Channel | Works without proxy (CN) | Works with proxy | Effort | Risk |
|---|---|---|---|---|
| FCM → Android app (GMS on Redmi) | **No** — mtalk.google.com RST-blocked since 2025-05; even if reachable, HyperOS Greezer freezes GMS on screen-off | **Mostly** — network OK; screen-off still broken by ROM unless FCMGuard/MILLET-fix/Gboard applied; ~30-min fallback cadence otherwise; foreground/unlock delivery fine | Medium: Firebase project, dev-build app, Worker JWT auth; +1 no-root helper app on the phone | High: GFW variance; HyperOS build updates flip behavior; user-dependent phone tuning |
| MiPush → app | **No** — no personal developer accounts on dev.mi.com at all (org types only) | No (policy, not network) | N/A (blocked) | N/A |
| Other vendor pushes (Honor/OPPO/vivo/Huawei) | **No** for this phone anyway (wrong ROMs); all require listing/enterprise to varying degrees | No | N/A | N/A |
| Web Push → Chrome/Chromium desktop | **No** — fcm.googleapis.com endpoint blocked | **Yes** (community: real-time once proxy connects) | Low: service worker + VAPID + web-push-neo on Worker | Medium: browser must be running; background-mode setting per user; subscription decay |
| Web Push → Edge desktop (WNS) | **Probably yes** (community test: notify.windows.com NOT blocked) | Yes | Low (same code) | Medium: same browser-must-run caveat; single community datapoint |
| Web Push → Firefox desktop (autopush) | **Unknown** — endpoint US-hosted, no China mirror; not explicitly tested in 2025-26 sources | Probably yes | Low | Medium-high: quota/subscription expiry; unverified reachability |
| Web Push → Safari macOS (Apple webpush) | **Probably yes** (community test: webpush.push.apple.com NOT blocked) | Yes | Low | Medium: Safari must run; macOS 13+ only |
| Fallback: app polls Worker on open/unlock (no push) | **Yes** (Worker on Cloudflare is CN-reachable) | Yes | Low | Low — but no proactive alerts |

Practical read: on the phone, FCM with always-on proxy + FCMGuard is the only viable remote-push path; design the app so a manual refresh (or ~30-min-latent FCM wake) always catches up. On desktops, offer Web Push and let Chrome users know it needs their proxy; Edge/Safari users likely work proxy-free.

## Could not verify

- 2025–2026 direct reachability measurement of `console.firebase.google.com` / `firebase.google.com` from mainland China (search tooling refused the query; only background knowledge + Microsoft doc "FCM not available in China"). Assume proxy needed for project setup.
- `expo.dev` / EAS servers / Expo CDN reachability from mainland China without proxy.
- IPv6-to-Google (dual-stack) as an FCM bypass in CN, 2026 status.
- Firefox `push.services.mozilla.com` mainland reachability (no 2025–26 datapoint found; thread only tested WNS/Apple/FCM).
- Whether Xiaomi would revoke MiPush for an unlisted/self-signed app over time (moot: personal accounts don't exist).
- Redmi K90 Pro Max-specific FCM reports (evidence base is Xiaomi 15/Redmi K90-class HyperOS 3/4 China devices; K90 Pro Max not individually documented).
- HyperOS behavior for the K90 Pro Max's exact build (freeze behavior is build-dependent per dingwen07; cannot confirm which family the shipped build falls into).
- OneSignal/Microsoft "web push in China" support pages do not confirm endpoint-level blocking (they are generic troubleshooting pages).
