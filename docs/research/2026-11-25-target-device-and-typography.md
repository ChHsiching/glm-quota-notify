# Target device, HyperOS 3 chrome, notification anatomy and typography (2026-11-25)

Research ran 2026-11-25 and 2026-11-26 (written up 2026-11-26). This is fact-finding from
primary sources for the UI design of `glm-quota-notify`: the owner's phone (Redmi K90 Pro
Max, HyperOS China ROM), the system chrome an Apple-style single screen has to live with,
what a notification may look like, and which typefaces the real app may legally use.

Scope limits: this is not a design. Items I had not reached when this version was written
are marked **in progress** under "Could not verify"; they are appended here as they close.

Confidence tags:

- **HIGH** — read directly in an official document or stock firmware file
  (mi.com, dev.mi.com, hyperos.mi.com, developer.android.com, AOSP source, Xiaomi OTA
  metadata).
- **MEDIUM** — one solid secondary source, an official document for an adjacent
  version/device, or several agreeing community sources.
- **LOW** — single anecdote, search-engine summary of a page I could not open, or my own
  extrapolation.
- **[community]** — non-official maintainer or project evidence (GitHub repos/issues).

Measurements quoted as "measured" were taken with fontTools 4.63.0 on font files obtained
from the official source named next to them (digit advances from `hmtx`, outline bounds
with `BoundsPen`, variable fonts instanced in memory). Rendered specimens, once made, are
listed in section 4c.

---

## 1. Redmi K90 Pro Max: hardware, OS, logical viewport

### 1.1 Official specification (mi.com)

Source: https://www.mi.com/prod/redmi-k90-pro-max/specs (JS-rendered; read through a
headless browser on 2026-11-25 — a plain HTTP fetch returns only the page footer).
Verbatim, display section:

> 屏幕显示 — 6.9" 超级像素护眼屏
> 类型：OLED 直屏 分辨率：2608\*1200 超级像素显示 帧率：最高 120Hz 触控采样率：最高 480Hz
> 色域：支持 P3 广色域 最低亮度：1nit 多场景峰值亮度：3500nits 全亮度 DC 调光\* 玻璃盖板：小米龙晶玻璃
> 12bit 色深（687亿色）｜DCI-P3 广色域｜专业原色屏｜多屏同色 HDR10+丨HDR Vivid｜Dolby Vision｜3D 超声波指纹 | 湿手触控 2.0

Other official lines used below (same page): "操作系统：Xiaomi HyperOS 3";
"长度：163.33mm 宽度：77.82mm 厚度：7.9mm 重量：218g"; "第五代骁龙®8至尊版 移动平台 …
第三代高通 Oryon CPU，最高主频 4.6GHz"; "3200 万像素高清人像前摄". The overview page
(https://www.mi.com/prod/redmi-k90-pro-max) adds "超级像素屏采用全 RGB 无损排列，文字与
线条边缘更清晰。子像素数量高达 938万" and "M10 新一代发光主材". [HIGH]

Not stated anywhere on mi.com: pixel density, aspect ratio, cutout type/position, Android
version, LTPO. Those come from cross-checks:

| Fact | Value | Source / tag |
|---|---|---|
| Launch date | 2025-10-23 (China) | ZOL parameter page https://detail.zol.com.cn/2145/2145497/param.shtml; firmware date below [HIGH] |
| Factory OS | Android 16, Xiaomi HyperOS 3 | ZOL page ("出厂系统内核 Android 16"); OTA filename below [HIGH] |
| Cutout | Centered punch-hole, flat panel | ZOL: "全面屏（中置挖孔屏），直面屏"; official front render `mi-k90pm-32430.png` [HIGH] |
| Pixel density | ~416 ppi (computed 415.8) | computed; GSMArena lists ~416 ppi (page not opened directly) [MEDIUM] |
| Aspect ratio | 2608:1200 = 19.56:9 | computed; GSMArena rounds to 19.5:9 [HIGH for the ratio of the numbers] |
| LTPO | not confirmed | only a search summary of GSMArena [LOW] |

Computed: diagonal px = √(2608² + 1200²) = 2870.8; ÷ 6.9" = 415.8 ppi. Subpixels
2608 × 1200 × 3 = 9,388,800, matching the official "938万" and confirming an RGB-stripe
panel (no pentile loss).

### 1.2 Firmware identity and versions (Xiaomi OTA metadata)

Source: https://raw.githubusercontent.com/XiaomiFirmwareUpdater/miui-updates-tracker/master/data/latest.yml
(entries with `codename: myron`, `name: Redmi K90 Pro Max China`) [HIGH]

- Codename `myron` (global twin: "Redmi K90 Pro Max / POCO F8 Ultra").
- Launch build: `OS3.0.4.0.WPMCNXM`, dated 2025-10-23, branch Stable Beta, Android 16.0,
  file `myron-ota_full-OS3.0.4.0.WPMCNXM-user-16.0-52ed874222.zip`.
- **Current China stable: `OS4.0.6.0.XPMCNXM`, dated 2026-11-03, Android 17.0**
  (`…-user-17.0-66564d402b.zip`); fastboot images dated 2026-10-26.

Consequence for the design: the owner's phone is on HyperOS 3 / Android 16 only if it has
not taken the November update. Both generations exist in the field; section 2 states which
facts were read from which.

### 1.3 Default density: 480 dpi → 400 × 869 dp

Evidence, strongest first:

1. **Stock firmware, same-panel sibling.** Xiaomi 17 Pro Max (`nezha`), HyperOS
   `OS3.0.7.0.WPACNXM` China, Android 16 (SDK 36, security patch 2025-12-01, `zh-CN`).
   File `product/etc/build.prop`, lines 139–140:
   ```
   persist.miui.density_v2=480
   ro.sf.lcd_density=480
   ```
   Source: https://dumps.tadiphone.dev/dumps/xiaomi/nezha/plain/product/etc/build.prop?h=missi-user-16-BP2A.250605.031.A3-OS3.0.7.0.WPACNXM-release-keys
   (community-hosted dump of Xiaomi's stock image). [HIGH for that device; MEDIUM as
   evidence for the K90 Pro Max — same 2608 × 1200 panel class, not the same product]
2. **K90 Pro Max port of the official ROM.** `CypressFjord/Build_Myron_Mod_ROM`,
   `files/mi_ext_build.prop`: `ro.sf.lcd_density=480`, `persist.miui.density_v2=480`.
   [community]
   https://raw.githubusercontent.com/CypressFjord/Build_Myron_Mod_ROM/HEAD/files/mi_ext_build.prop
3. **Recovery trees for `myron`** stating "Verified: wm size = 1200x2608 / wm density =
   480": `MissMyTime/twrp_device_sm8850` (`device/xiaomi/myron/BoardConfig.mk`),
   `gaoliguo/android_device_xiaomi_myron` (BoardConfig.mk + `system.prop`
   `ro.sf.lcd_density=480`), `nino088/android_device_xiaomi_myron_f8_ultra`
   (`TARGET_SCREEN_DENSITY := 480`). [community; a recovery's own `wm density` can
   reflect what the recovery configured, so this is weaker than it reads]
4. Contrary values exist only in custom-ROM trees (`K90PM-Development`, `lolipuru`: 420;
   `Evolution-X-Devices`, `yuwenhua653`, `bennyboersma`: 520) — `TARGET_SCREEN_DENSITY`
   there is the ROM author's choice, not stock evidence.

A stock `build.prop` of the K90 Pro Max itself was not obtained (no dump of `myron` in
that archive; the OTA zip is 9.4 GB). Verdict: **480 dpi, MEDIUM-HIGH.**

Resulting default logical viewport (dp = px × 160 / dpi, scale factor 480/160 = 3.0):

| dpi | Scale | Width (dp) | Height (dp) |
|---|---|---|---|
| 420 | 2.625 | 457.14 | 993.52 |
| 440 | 2.75 | 436.36 | 948.36 |
| 450 | 2.8125 | 426.67 | 927.29 |
| **480 (default)** | **3.0** | **400** | **869.33** |
| 520 | 3.25 | 369.23 | 802.46 |
| 560 | 3.5 | 342.86 | 745.14 |

The owner may have changed it: Xiaomi's own doc says 显示大小 (Settings → 更多设置 →
无障碍 → 显示大小) "修改屏幕显示密度DPI，修改DPI后可整体调整显示比例，包括字体大小和
图片大小", and `persist.miui.density_v2` is the property that stores the choice.
Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1632 [HIGH].
The app should read `DensityDpi` at runtime instead of assuming 480.

### 1.4 Status bar height and navigation inset — in progress

- AOSP Android 16 default (`core/res/res/values/dimens.xml`): `status_bar_height_default`
  = 24dp; and `SystemBarUtils.getStatusBarHeight()` = `Math.max(safeInsetTop,
  defaultSize + waterfallInsetTop)` — i.e. at least 24dp, or the camera cutout's safe
  inset if larger. Source: aosp-mirror `platform_frameworks_base`, tag `android-16.0.0_r1`,
  `core/java/com/android/internal/policy/SystemBarUtils.java` and
  `core/res/res/values/dimens.xml`. [HIGH for AOSP]
- `navigation_bar_height` = 48dp in AOSP (`dimens.xml` line 62); the gesture-navigation
  inset on this device is not documented.
- Xiaomi: the gesture hint line "和虚拟按键在同一个window当中" (shares the navigation-bar
  window) — https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1629 [HIGH, doc
  updated 2024-09-24]. Screen corner radius is readable at runtime from the `android`
  dimens `rounded_corner_radius_top` / `rounded_corner_radius_bottom`
  (https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1631) [HIGH].
- HyperOS 3's own status-bar height on this device: **in progress** (not on dev.mi.com).

---

## 2. HyperOS 3 system chrome

### 2.1 System font (stock firmware)

Source: `system_ext/etc/hyper_fonts.xml` of the same stock image as in 1.3
(https://dumps.tadiphone.dev/dumps/xiaomi/nezha/plain/system_ext/etc/hyper_fonts.xml?h=missi-user-16-BP2A.250605.031.A3-OS3.0.7.0.WPACNXM-release-keys).
[HIGH for HyperOS 3.0 China; a mirror file `system_ext/etc/miui_fonts.xml` has the same head]

- Family #0, `name="sans-serif"` ("first font is default"): postScriptName **`MiSansVF`**
  (`MiSansVF_Overlay.ttf`), one variable file for every weight.
- Family #1 (default fallback list): `MiSansLatinVF.ttf`. Family #2 `lang="zh-Hans"`:
  `MiSansVF.ttf`. `lang="ja"`: `MiSansJapaneseVF`; `lang="zh-Hant,zh-Bopo"`: `MisansTCVF`;
  `lang="zh"`: `MiSans-L3` (rare characters). `NotoSansCJK-Regular.ttc` appears only much
  later (family #136, `lang="zh-Hans"`), after MiSans.
- Named families still point at AOSP files: `sans-serif-condensed` → `Roboto-Regular.ttf`,
  `serif` → `NotoSerif`, `monospace` → `DroidSansMono.ttf`.
- Xiaomi's marketing page agrees: "作为 Xiaomi HyperOS 系统默认字体"
  (https://hyperos.mi.com/font/zh/).

Weight mapping used by the system (Android weight → `wght` axis of MiSansVF) — a pitfall
for CJK weight matching:

| Android weight | 100 | 200 | 300 | 350 | 400 | 500 | 600 | 700 | 800 | 900 | 950 |
|---|---|---|---|---|---|---|---|---|---|---|---|
| `wght` | 150 | 200 | 250 | 305 | 330 | 380 | 450 | **450** | 520 | 630 | 700 |

So with the system font, `FontWeight.Bold` (700) renders at `wght=450`, the same cut as
600; the true Bold cut (630) is only reached at weight 900.

### 2.2 Dark mode (third-party apps)

Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1595 (深色模式适配说明;
page updated 2024-09-24, content written for MIUI 12 — whether HyperOS 3 still force-inverts
is not re-confirmed there) [MEDIUM]. Verbatim:

> 对于适配深色模式的应用来说，我们会优先启用应用的深色模式。未接入的应用，则会通过算法进行反色。如果用户
> 不希望某个应用被反色，用户可以手动关闭该应用的反色功能
> …
> 在MIUI12上用户开启深色模式后将默认开启全局反色。
> …
> 已经适配过的页面要将ForceDarkAllowed()参数值设置为false，若整个主题均已适配深色模式，则需要将这个主题的
> ForceDarkAllowed()参数值设置为false。
> …
> 务必提供跟随系统深色模式的选项。

Users toggle it from 设置-显示-深色模式 or from the Control Center. An app that ships real
dark resources and a DayNight theme must also opt out of force-dark on those screens.

### 2.3 Font size and display size settings

Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1632 [HIGH, doc updated
2024-09-24]. Two independent settings:

- 字体大小 (设置-显示-字体大小): "修改FontScale，仅修改字体大小" — six levels 小号, 标准,
  中号, 大号, 超大, 巨无霸 (UIMode values 12, 1, 13, 14, 15, 11).
- 显示大小: changes the DPI (see 1.3).
- "文本需要使用sp为单位" (text must use sp to follow the font-size setting).

### 2.4 Launcher icon

Source: https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1511 (MIUI 10桌面图标上传规范)
[HIGH for what it says; old]. "小米手机桌面是直接读取应用包内图标的，但是为了保证桌面图标的视觉
统一，系统会对图标作一定的截剪缩放"; "由于 MIUI 10 默认桌面图标的圆角很小，请开发者避免上传大
圆角的图标"; recommended size "xxhdpi：≥ 130px". The HyperOS 3 icon mask shape itself:
**in progress**.

### 2.5 Status bar layout, notification shade, Control Center — in progress

Established so far:

- The 超级岛 ("big island") is laid out around the front camera: "大岛容器以摄像头左右分A、B
  两个区域" (https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2143) [HIGH].
  On HyperOS 2 the live item "存在常驻状态栏，OS3升级为岛状态" (pId=2141) [HIGH].
- The stock image ships status-bar toggle icons under
  `product/media/theme/miui_mod_icons/status_bar_toggle_*.png` (wifi, data, bluetooth,
  flight mode, torch, lock, wifi-ap) [HIGH, file list].
- Clock position, icon set, shade and Control Center structure: **in progress**.

### 2.6 Can a sideloaded hobby app show a live status (status-bar chip, lock-screen card, island)?

**Short answer: not through Xiaomi's mechanism. AOSP Live Updates is the only API a
sideloaded app can call, its rules exclude quota alerts, and whether HyperOS 3 China
renders them is unconfirmed.**

**Xiaomi 超级岛 / 焦点通知 — official requirements** (dev.mi.com, all [HIGH]):

- What it is: "小米超级岛是一个持续服务与重要信息展示空间…其技术架构&产品方案是在焦点通知基础
  上的能力升级"; "可在用户当前应用上层开辟独立展示区域，实现后台服务的持续可视与即时交互";
  it also shows "在息屏、锁屏、通知栏等位置" (pId=2140, updated 2026-01-29).
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2140
- Versions: "OS2：焦点通知（状态栏、通知中心、锁屏、息屏、小折叠外屏）；OS3：小米超级岛通知
  （包含岛摘要态、岛展开态、焦点通知除状态栏外各个位置）" (pId=2141).
- Admission rules (pId=2140): the service must have "明确的开始触发条件和结束条件，且整个进程
  的持续时长不超过12小时"; explicitly refused: "长期常驻类场景：无明确结束时间的服务（如"长期
  天气展示""实时股价"）、需持续展示超过12小时的进程" and "无进度的纯状态展示". A quota
  monitor that stays resident is in the refused class by definition.
- Integration flow (pId=2132, updated 2025-12-05):
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2132
  1. Developer account: "参照开发者账号注册标准和企业开发者账号注册认证操作指南…经过企业管理
     管理员认证、信息采集等环节，提交认证材料，进行人工审核" — enterprise certification.
     Xiaomi offers no personal developer account: "小米应用商店暂不接受个人开发者账号
     申请" (https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1731, already cited in
     `docs/research/2026-11-18-app-push-channels.md`).
  2. An app under review: "完善应用资料并上传包体", 1–3 working-day review.
  3. Service enablement only for an "在架应用" (listed app), with "配置指纹证书…鉴权时会
     验证应用 apk 签名".
  4. "上岛场景预审" → "正式方案审核" (full storyboard of every state) → device whitelist
     testing (by OAID, ≤ 10 devices, 30 days) → "上线验证" with "正式环境apk安装包".
  5. "未经审核的场景上线，会导致应用的小米超级岛服务停用，如果造成严重后果，可能导致应用下架。"
- 焦点通知 (HyperOS 2, and the lock-screen/shade card) is granted by e-mail application to
  `mipush-permission@xiaomi.com` with 【公司主体】 and 【push负责人/对接人】 fields,
  renewed every year (pId=2146, updated 2026-11-19). It is free ("暂不涉及收费") and the
  platform configures the permission: "你们开发完成后，平台会配置权限，权限开通之后，就能正常
  发送焦点通知了".
- Technically the client-side path is only a native notification with an extras JSON
  (`notification.extras.putString("miui.focus.param", …)`, pId=2131), but "若在支持岛通知
  的设备上发送，系统根据携带扩展参数，将通知按照岛通知样式进行显示" — the system decides.

**[community] How the China ROM enforces it** — `D4vidDf/HyperBridge` issue #485 (opened
2026-11-22, Redmi Note 12 Turbo Edition CN, `OS3.0.5.0.VMRCNXM`, Android 15):
"SystemUI checks every focus notification against Xiaomi's XMS auth service
(`com.xiaomi.xmsf:services`, scope 20032). The server returns no scopes for
`com.d4viddf.hyperbridge`, so SystemUI drops the island. When the check can't reach the
network (-400), SystemUI treats it as success, which is why islands sometimes stay."
https://github.com/D4vidDf/HyperBridge/issues/485. Issue #256 documents the only known
workaround (blocking `com.xiaomi.xmsf` network access while posting, published on Coolapk
2026-02-27): it defeats a server-side whitelist check, is tied to a failure mode, and is not
something this project should depend on. https://github.com/D4vidDf/HyperBridge/issues/256

**AOSP Android 16 Live Updates** (developer.android.com, fetched 2026-11-25, page "Last
updated 2026-11-18") [HIGH]. Source: https://developer.android.com/develop/ui/views/notifications/live-update

- Presentation: "Promoted notifications appear more prominently on system surfaces,
  including at the top of the notification drawer and the lock screen, and as a chip in the
  status bar." Cards are "Expanded by default" and "Uncollapsible".
- Requirements: style must be Standard, `BigTextStyle`, `CallStyle`, `ProgressStyle` or
  `MetricStyle`; manifest permission `android.permission.POST_PROMOTED_NOTIFICATIONS`;
  request promotion with `EXTRA_REQUEST_PROMOTED_ONGOING` / `setRequestPromotedOngoing(true)`;
  the notification must be `ongoing`; must have a `contentTitle`; must **not** have a
  `customContentView`, must not be a group summary, must not be colorized; the channel must
  **not** be `IMPORTANCE_MIN`.
- Check APIs: `Notification.FLAG_PROMOTED_ONGOING`, `Notification.hasPromotableCharacteristics()`,
  `NotificationManager.canPostPromotedNotifications()`,
  `Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS`.
- Usage rules: "Use Live Updates for activities that are ongoing, user-initiated, and
  time-sensitive." — "Inappropriate uses: Ads, promotions, chat messages, alerts, upcoming
  calendar events, and quick access to app features." An exemption for monitoring exists but
  is user-initiated and must be pinnable: "If the user explicitly indicates that they want
  to begin monitoring a background event such as a sports game, you can begin posting Live
  Updates for that event. However, you should also include an Unpin action".
- Status chip: "The chip has a maximum width of 96dp. The text will show only if the entire
  text can fit in the chip." — under 7 characters shown whole; if less than half fits, icon
  only; otherwise truncated. Text comes from `setShortCriticalText` or `setWhen`.
- Progress-centric template (`Notification.ProgressStyle`, Android 16) is "to help users
  seamlessly track user-initiated start-to-end journeys … rideshare, delivery, and
  navigation". Source: https://developer.android.com/develop/ui/compose/notifications/progress-centric

**Does HyperOS 3 expose AOSP Live Updates?** — in progress. So far: Xiaomi's own "Android 16
应用适配指南" (pId=2035) restates Google's behavior changes and never mentions Live Updates
(zero hits for "Live"/"实时更新"); a search summary of XimiTime says HyperOS 3.1 added the
Android 16 Live Updates API (global ROM), not opened as a page [LOW].

---

## 3. Notification anatomy (Android 16 base + HyperOS)

### 3.1 Template and limits (developer.android.com, fetched 2026-11-25) [HIGH]

Sources: overview https://developer.android.com/develop/ui/compose/notifications ;
design guide https://developer.android.com/design/ui/mobile/guides/home-screen/notifications ;
build guide https://developer.android.com/develop/ui/views/notifications/build-notification ;
expanded https://developer.android.com/develop/ui/compose/notifications/expanded ;
custom https://developer.android.com/develop/ui/views/notifications/custom-notification

- Collapsed: "A notification in its most basic and compact form—also known as collapsed
  form—displays an icon, a title, and a small amount of text content." Design guide: "When
  collapsed, a notification shows the app icon, header text, timestamp, expand indicator,
  and content text. It can also optionally show a large icon."
- Anatomy (overview): 1 Small icon (required), 2 App name (system), 3 Timestamp (system;
  `setWhen()` / `setShowWhen(false)`), 4 Large icon (optional; "Don't use it for your app
  icon"), 5 Title (optional), 6 Text (optional).
- Icon colour: "Starting in Android 12 (API level 31), the system derives the icon color
  from the notification color you set in the app. If the app doesn't set the color, it uses
  the system theme color." and "For most styles, the system applies this color only if the
  notification is for a foreground service notification."
- Monochrome small icon: the status bar tints every icon through one colour matrix —
  AOSP `StatusBarIconView.updateIconColor()` applies a `ColorMatrixColorFilter`
  (`packages/SystemUI/src/com/android/systemui/statusbar/StatusBarIconView.java`,
  tag `android-16.0.0_r1`). So the small icon must be a single-colour alpha shape; colour
  detail is lost. [HIGH for the mechanism]
- Text limits: "By default, the notification's text content is truncated to fit one line."
  Design guide: "Android truncates content titles to a single line (even when expanded)";
  a good title "Doesn't exceed 30 characters", text "Avoids exceeding the 40-character
  limit". `InboxStyle`: "up to six times … only the first six are visible".
- Actions: "A notification can offer up to three action buttons … these action buttons must
  not duplicate the action performed when the user taps the notification." Expanded: "up to
  three of any of the following kinds of actions: Suggested replies, Emphasized actions
  (pill-shaped buttons), Standard text actions". "Starting with Android 7.0 (API level 24),
  the system shows actions without icons". `MediaStyle`: up to five, three in the compact view.
- Progress: "the progress template is designed for user-initiated activities that take time
  to complete. When expanded … shows a progress bar and also includes a "cancel" action".
- Custom layouts: "On some versions, collapsed view layouts are limited to as little as
  48 dp, heads-up view layouts are limited to as little as 88 dp, and expanded view layouts
  are limited to as little as 252 dp." Custom views are excluded from Live Updates.
- Lock screen: `VISIBILITY_PRIVATE` — "only basic information, such as the notification's
  icon and the content title, shows on the lock screen"; `setPublicVersion()` supplies the
  public redaction.
- Android 16 (all apps): "Notifications are now auto-grouped on the app's behalf" — those
  "without a summary", "without child notifications", "with single or a low number of child
  notifications". Android 15 cooldown: "reduces the appearance, sound volume and vibration
  intensity for repetitive notifications for up to two minutes".

### 3.2 Heads-up, IMPORTANCE_MIN, foreground service, Task Manager

Sources: https://developer.android.com/develop/ui/views/notifications/channels ;
https://developer.android.com/develop/background-work/services/fgs/handle-user-stopping (updated 2026-10-28). [HIGH]

- Heads-up: channel `IMPORTANCE_HIGH` — "Urgent — Makes a sound and appears as a heads-up
  notification." It "only appears if the device is unlocked", "disappears after a moment".
  Once created, "you can't change the importance level. However, the user can change their
  preferences for your app's channels at any time."
- `IMPORTANCE_MIN`: "Low — Makes no sound and doesn't appear in the status bar." (design
  guide: "No sound or visual interruption"). "All notifications, regardless of importance,
  appear in non-interruptive system UI locations, such as in the notification drawer and as
  a badge on the launcher icon" — so a MIN notification is still a normal-looking row in
  the shade, just without a status-bar icon, sound or heads-up.
- Foreground service: "your app must make users aware of them by showing a non-dismissible
  notification. The user can't dismiss the notification, so you must provide an action for
  the user to stop the service." Note: this page's wording predates the Android 14 change
  that makes `FLAG_ONGOING_EVENT` notifications user-dismissible (see
  `docs/research/2026-11-19-android-keep-alive.md` A.2).
- Task Manager: "This affordance, called the Task Manager, shows a list of apps that are
  currently running a foreground service. This list is labeled Active apps. Next to each app
  is a Stop button." Stop removes the whole app from memory; "Scheduled jobs execute at
  their scheduled time. Alarms go off at their scheduled time or time window." The entry
  appears "Starting in Android 13" in the expanded notification view.
- Negative finding: `developer.android.com/develop/background-work/services/fgs/notification`
  and `…/fgs-persist` return HTTP 404 — the page the 11-19 report listed as unverified does
  not exist at that address.

### 3.3 HyperOS restyling and extra gates (dev.mi.com)

- **Small icon is mandatory on HyperOS** (pId=1582, updated 2024-09-23) [HIGH]: "应用前台
  服务未设置SmallIcon。如果未设置SmallIcon，系统就会重新构建前台服务通知内容，提醒用户主动关
  闭该应用，从而防止应用常驻后台，影响性能。" The symptom text is “某应用”正在运行，可能导致系统
  卡顿，降低待机时间，点按关闭。
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1582
- **Background local notifications are denied by default** (pId=1626, updated 2026-03-20)
  [HIGH]: "该权限默认拒绝，即应用位于后台时默认不允许发送本地通知。针对特殊应用会提供白名单，例
  如音乐播放、日程提醒等。白名单应用一旦使用本地通知发送普通消息，或是出现其他有损用户体验等行
  为时，将永久取消白名单。" The page recommends MiPush instead. Whether an app with a running
  foreground service counts as "后台" is not stated — **in progress**.
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1626
- **Notification filtering** (pId=1577, MIUI 9/10 text, updated 2024-10-09) [MEDIUM]:
  "通知过滤是指通过分析用户对通知的操作，来个性化地确定通知的重要与不重要，然后将不重要的通知
  收纳进一个统一的页面"; new apps get “首 x 条保护 … x … 目前默认为3”; the user can switch it
  off under 设置 > 通知和状态栏; "目前仅影响国内版用户". Whether HyperOS 3 still filters is
  **in progress**.
- **China layout differs from AOSP** (pId=1581, MIUI 10 text) [MEDIUM]: “以下图片示例的都是
  MIUI 10 国内版的效果，国际版的布局将会沿用原生 Android 的样式”; “Actions 只能在大视图时显示”;
  “通过长按通知来切换标准视图和大视图”; “未设置large icon时，会默认用应用桌面图标代替”; “除媒体
  通知外，最多可以设置3个 Actions”.
- Never delete the channel bound to a running foreground service: "Not allowed to delete
  channel XXX with a foreground service" crash (pId=1643). [HIGH]

---

## 4. Typography

### 4a. May SF Pro be bundled in a non-Apple app? — No

Source: the license shipped inside Apple's own download (`SF-Pro.dmg` → `SFProFonts.pkg` →
`Resources/en.lproj/License.rtf`; image Last-Modified 2026-11-04; link published at
https://developer.apple.com/fonts/). Title: "APPLE INC. LICENSE AGREEMENT FOR THE APPLE SF
PRO FONT — For iOS, iPadOS, macOS and tvOS application uses only". Verbatim:

> IMPORTANT NOTE: THE APPLE SF PRO FONT IS TO BE USED SOLELY FOR CREATING MOCK-UPS OF USER
> INTERFACES TO BE USED IN SOFTWARE PRODUCTS RUNNING ON APPLE'S iOS, iPadOS, macOS OR tvOS
> OPERATING SYSTEMS, AS APPLICABLE.

> 2.A Limited License. Subject to the terms of this License, you may use the Apple Font
> solely for creating mock-ups of user interfaces to be used in software products running
> on Apple's iOS, iPadOS, macOS or tvOS operating systems, as applicable. … You may use this
> Apple Font only for the purposes described in this License and only if you are a registered
> Apple Developer, or as otherwise expressly permitted by Apple in writing.

> 2.B Other Use Restrictions. The grants set forth in this License do not permit you to, and
> you agree not to, install, use or run the Apple Font for the purpose of creating mock-ups
> of user interfaces to be used in software products running on any non-Apple operating system
> or to enable others to do so. **You may not embed the Apple Font in any software programs or
> other products.** Except as expressly provided for herein, you may not use the Apple Font
> to, create, develop, display or otherwise distribute any documentation, artwork, website
> content or any other work product.

2.C forbids modification and derivative works; 4 terminates the rights when the user is no
longer a registered Apple Developer. Two consequences: the Android APK cannot contain SF Pro,
and **neither can the HTML prototype** (it is a mock-up for a product running on a non-Apple
OS). SF Pro was inspected locally only to obtain the reference measurements in 4c; no SF Pro
file belongs in the repo or the prototype.

Apple's description of its numerals (https://developer.apple.com/fonts/): "Numbers have
proportional widths by default, so they feel harmonious and naturally spaced within the time
and data-centric interfaces people use every day." and "When indicating time, for example,
the colon in San Francisco switches to a vertically centered form." SF Pro "features nine
weights, variable optical sizes for optimal legibility, four widths, and includes a rounded
variant." [HIGH]

### 4b. MiSans — the HyperOS system font

- Official: "MiSans Global 是由小米主导，联合蒙纳字库、汉仪字库共同打造的全球语言字体定制项目 …
  作为 Xiaomi HyperOS 系统默认字体"; "全球免费商用字体"; "无一例外，所有字体都可变"; formats
  "VF/OTF/TTF/WOFF/WOFF2". https://hyperos.mi.com/font/zh/ [HIGH]
- Download page (https://hyperos.mi.com/font/zh/download): "MiSans — 29608 个字符, 10 字重 +
  可变字体"; "MiSans Latin — 1350 个字符, 10 字重 + 可变字体, 311 种语言"; "MiSans L3 —
  60340 个字符, 1 字重". Package: https://hyperos.mi.com/font-download/MiSans_Global_ALL.zip
  (397,995,650 bytes, Last-Modified 2023-10-19; nested zips per script; MiSans Latin holds
  the named weights Thin, ExtraLight, Light, Normal, Regular, Medium, Demibold, Semibold,
  Bold, Heavy in TTF/OTF/WOFF/WOFF2 plus `MiSans Latin VF.ttf`).
- License (《MiSans 字体知识产权许可协议》, shown on the download page) [HIGH], verbatim:

  > 根据本协议的条款和条件，许可方在此授予您一份不可转让的、非独占的、免版税的、可撤销的、全球性
  > 的版权许可，使您依照本协议约定使用 MiSans 字体，前提是符合下列条件：
  > 您应在软件中特别注明使用了 MiSans 字体。
  > 您不得对 MiSans 字体或其任何单独组件进行改编或二次开发。
  > 您不得单独将 MiSans 字体或其组件对外租赁、再许可、给予、出借或进一步分发字体软件或其任何副本
  > 以及重新分发或售卖。此限制不适用于您使用 MiSans 字体创作的任何其他作品。如您使用 MiSans 字体创
  > 作宣传素材、logo、应用 App 等，您有权分发或出售该作品。

  I.e. non-transferable, non-exclusive, royalty-free, **revocable**, worldwide; attribution
  in the software is mandatory; no derivative fonts; the font itself may not be
  redistributed — but an app made with it may be distributed.
- Official FAQ (https://hyperos.mi.com/font/zh/faq) [HIGH]: "不需要。MiSans Global 所有的
  字体都是供全球免费商用，您可以在任何平台、任何商业项目中使用所有字体。"; "是否可以用作嵌入式
  字体？可以。但您应在软件中特别注明使用了 MiSans 字体。"; "您可以自由调节字体的粗细、间距等。
  但您不得单独将 MiSans 字体或其组件进行外观上的更改。"
- Practical reading for a GitHub-Releases APK: embedding is allowed with an in-app credit.
  Committing the font binaries to a public repository would be redistributing them on their
  own, which the third clause forbids — fetch them at build time instead.
- Xiaomi also serves MiSans as a web font: CSS at
  `https://cdn-font.hyperos.mi.com/font/css?family=MiSans:100,200,300,400,450,500,600,650,700,900:Chinese_Simplify,Latin&display=swap`
  (560 `@font-face` rules, family `MiSans`, 56 unicode-range subsets per weight) and a
  variable set at `…?family=MiSans_VF:VF:Chinese_Simplify,Latin&display=swap` (family
  `MiSans VF`, `font-weight: 1 999`). [HIGH, fetched 2026-11-25]

Measured (fontTools):

| File | Version | Axes | CJK Unified coverage | Default digits | `tnum` |
|---|---|---|---|---|---|
| `product/fonts/MiSansVF.ttf` (on-device, HyperOS 3 stock image) | 4.009 | `wght` 150–700, default 330 | 20,976 / 20,992 | proportional, 0.403–0.634 em | yes → 0.594 em |
| Official package `MiSans Latin VF.ttf` | 4.002 | same | none | same advances | yes → 0.594 em |
| Xiaomi web-font Latin subsets | 4.003 | same | none | same | **features stripped** (no `tnum`) |

Vertical metrics (unitsPerEm 1000): cap 0.740, x-height 0.530 at `wght` 330; typoAscender
0.890, typoDescender −0.110, lineGap 0.326 (line box 1.326 em); winAscent 1.044,
winDescent 0.282. At `wght` 630: cap 0.764, x-height 0.575. Other GSUB features: `pnum`,
`frac`, `sinf`, `sups`, `ss01–ss03`, `fwid`, `hwid`. So the device's own font can produce
stable countdown digits — through the `tnum` feature, not by default.

### 4c. Free alternatives — measured comparison

All rows measured by me unless marked. SF Pro values are from Apple's package (v22.2d2e1:
`SF-Pro.ttf` axes `wght` 1–1000, `opsz` 17–28, `wdth` 30–150). Values are fractions of the
em at the stated instance.

| Font (file, version) | License | Instance | Cap | x-height | Digit 0 / 1 (default) | Tabular width | Notes |
|---|---|---|---|---|---|---|---|
| SF Pro (Apple) | proprietary, see 4a | 400, opsz 17 (Text) | 0.705 | 0.526 | 0.630 / 0.464 | `tnum` 0.630 | reference |
| SF Pro | — | 400, opsz 28 (Display) | 0.705 | 0.508 | 0.606 / 0.443 | `tnum` 0.604 | reference for large numerals |
| SF Pro | — | 600, opsz 28 | 0.705 | 0.518 | 0.639 / 0.468 | `tnum` 0.633 | |
| Inter 4.001 (Google Fonts `Inter[opsz,wght].ttf`) | SIL OFL 1.1 (name table) | 400, opsz 14 | 0.728 | 0.546 | 0.631 / 0.407 | `tnum` 0.648 | axes `opsz` 14–32, `wght` 100–900; `cv01`, `cv11`, `ss01–03`; no CJK |
| Inter | — | 400, opsz 28 | 0.728 | 0.522 | 0.617 / 0.372 | `tnum` 0.646 | |
| Inter | — | 400, opsz 32 | 0.728 | 0.516 | 0.613 / 0.362 | `tnum` 0.645 | |
| Inter | — | 600, opsz 32 | 0.728 | 0.516 | 0.638 / 0.380 | `tnum` 0.645 | |
| Geist 1.800 (`Geist[wght].ttf`) | SIL OFL 1.1 | 400 | 0.710 | 0.530 | 0.663 / 0.384 | `tnum` 0.600 | axis `wght` 100–900; `pnum`, `ss01–03`; no CJK |
| Geist | — | 600 | 0.710 | 0.534 | 0.683 / 0.427 | `tnum` 0.624 | |
| Geist Mono 1.701 | SIL OFL 1.1 | 400 | 0.710 | 0.530 | 0.600 / 0.600 | tabular by default | every glyph 0.600 |
| MiSans VF 4.009 (on-device) | Xiaomi license, see 4b | 330 (= weight 400) | 0.740 | 0.530 | 0.634 / 0.403 | `tnum` 0.594 | Latin + CJK in one file |
| MiSans VF | — | 450 (= weight 600/700) | 0.750 | 0.548 | 0.651 / 0.444 | `tnum` 0.617 | |
| MiSans VF | — | 630 (= weight 900) | 0.764 | 0.575 | 0.676 / 0.504 | `tnum` 0.652 | |
| Roboto Flex 3.200 (`RobotoFlex[…].ttf`) | SIL OFL 1.1 | 400, opsz 14 | 0.711 | 0.514 | 0.564 / 0.564 | tabular by default (`pnum` exists, no `tnum`) | 13 axes incl. `opsz` 8–144, `wdth` 25–151, `GRAD`; no CJK |
| Roboto Flex | — | 400, opsz 28 | 0.711 | 0.493 | 0.525 / 0.525 | tabular by default | |
| Roboto 3.015 (2026) | SIL OFL 1.1 | 400 | 0.711 | 0.528 | 0.562 / 0.562 | tabular by default; `tnum`/`pnum` present | axes `wght` 100–900, `wdth` 75–100 |
| Noto Sans SC 2.004 (`NotoSansSC[wght].ttf`) | SIL OFL 1.1 | 400 | 0.733 | 0.543 | 0.555 / 0.555 | tabular by default (no `tnum`) | CJK 20,976 + Ext-A; **file default instance is Thin (wght 100)** |
| HarmonyOS Sans | — | — | — | — | — | — | **in progress** |

Punctuation at 400 (em): colon / period / percent — SF Pro Text 0.297 / 0.297 / 0.925; SF
Pro Display 0.215 / 0.215 / 0.808; Inter opsz 28 0.235 / 0.235 / 0.875; Geist 0.297 / 0.201
/ 0.802; MiSans 330 0.244 / 0.244 / 0.820; Roboto 0.242 / 0.264 / 0.732.

Still to add here: **in progress** — HarmonyOS Sans (license, source, metrics), further
Latin candidates commonly used in 2026, npm `@fontsource` package names, rendered digit and
CJK specimens, and the stock-AOSP CJK fallback chain.

### 4d. Evidence-based recommendation (first version; to be confirmed with specimens)

Latin and digits — **Inter** (SIL OFL 1.1), variable, with `tnum` on:

- Closest vertical proportions: x-height 0.516–0.522 em between opsz 28 and 32 against SF
  Pro's 0.508 (Display) to 0.526 (Text); cap height 0.728 against 0.705 (+3.3%), so the same
  sp size reads about 3–4 % "larger" than SF Pro.
- Tabular digits 0.645 em against SF Pro's 0.604–0.630 (+3 to +7 %); default digits are
  proportional like SF's, so `tnum` must be requested explicitly (Apple's page: "Numbers
  have proportional widths by default").
- Has an optical-size axis like SF Pro (Inter 14–32, SF 17–28), so large countdown numerals
  can be tightened the way iOS does.
- Xiaomi itself ships an Inter-derived static font ("Inter scaled", v4.000) inside HyperOS 3
  (`product/fonts/Interscaled-Regular.otf`) — evidence that Inter's proportions sit
  comfortably beside MiSans, not a licensing point. [HIGH, file present in stock image]

Runner-up — **Geist**: cap height 0.710 is the closest of all to SF Pro (0.705) and its
tabular digits (0.600) match SF Pro Display (0.604) almost exactly, but it has no optical
size axis, x-height is fixed at 0.530, its period (0.201) is much narrower than its colon
(0.297), and its line box is 1.30 em (typoAscender 1.005, typoDescender −0.295).

Not recommended for the numerals: **Roboto Flex** and **Roboto** (tabular digits are narrow,
0.525–0.564 em, with a distinctly different skeleton — `double-storey` shapes are fine but
spacing reads tighter than SF); **Noto Sans SC's Latin** (usable, tabular by default, but its
variable file defaults to Thin, so every use must pin `wght`).

Chinese — **MiSans**, in one of two legal ways:

1. Do not bundle it: set Inter first in the `FontFamily` and let the system fall back. On
   HyperOS 3 the zh-Hans fallback is MiSans itself (section 2.1), so Chinese labels render
   in the phone's native UI font with zero APK cost. Pitfalls: the fallback's weight comes
   from the system mapping (700 → `wght` 450), so a bold Latin run next to Chinese text is
   visibly bolder than the CJK glyphs; and the prototype cannot assume this on any other
   device (stock Android falls back to Noto Sans CJK — AOSP chain **in progress**).
2. Bundle `MiSansVF.ttf` explicitly with attribution in the app, placed after Inter in the
   family, with the `wght` axis set per weight (e.g. 400 → 330, 600 → 450, 700 → 630). This
   gives control of CJK weight and of `tnum` for any digits that fall through to MiSans. The
   binaries must stay out of the public repository (4b).

Pitfalls recorded so far (Compose specifics **in progress**): (a) never leave MiSans's
digits in proportional mode next to Inter `tnum` digits — widths differ (0.594 vs 0.645);
(b) MiSans line metrics are 1.326 em versus Inter's 1.21 em (typo 0.969 / −0.241), so a
line that mixes them is sized by the tallest ascent; (c) with the system font, weight 700 is
the 450 cut (2.1); (d) `NotoSansSC[wght].ttf` loads as Thin unless the axis is set.

### 4e. Text units and scaling

- Xiaomi: font size is a `FontScale` with six levels and text "需要使用sp为单位" (pId=1632)
  [HIGH]. The display-size setting is a DPI change and re-lays out everything.
- AOSP/developer.android.com guidance (sp vs dp, Android 14 non-linear font scaling,
  `FontScaleConverter`): **in progress**.

---

## 5. Compose realities (brief)

- Edge-to-edge is enforced and the opt-out is gone: "For apps targeting Android 16 (API
  level 36), `R.attr#windowOptOutEdgeToEdgeEnforcement` is deprecated and disabled, and
  your app can't opt-out of going edge-to-edge." Source:
  https://developer.android.com/about/versions/16/behavior-changes-16 [HIGH]. Xiaomi's
  guide repeats it and notes Material 3 components "TopAppBar、BottomAppBar 和 NavigationBar
  … 可以自动处理 insets" (dev.mi.com pId=2035) [HIGH].
- Predictive back is on by default for targetSdk 36: "the predictive back system animations
  (back-to-home, cross-task, and cross-activity) are enabled by default. Additionally,
  `onBackPressed` is not called and `KeyEvent.KEYCODE_BACK` is not dispatched anymore."
  (same page). Android 16 also brings predictive back to 3-button navigation via long-press
  (https://developer.android.com/about/versions/16/behavior-changes-all) [HIGH].
- The stock image declares `ro.surface_flinger.supports_background_blur=1` in
  `vendor/build.prop` and `system_ext/etc/build.prop` — the SurfaceFlinger capability flag
  for window blurs is set on this platform [HIGH, file content].
- Blur (`Modifier.blur` / `RenderEffect`, backdrop blur practicality on Snapdragon 8 Elite
  Gen 5), shape APIs, inset consumption in Compose: **in progress**.

---

## Reference images (official mi.com renders of the phone)

Directory: `C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\device\`
(16 files, downloaded 2026-11-25 from
`https://cdn.cnbj1.fds.api.mi-img.com/product-images/new-product-images/redmi-k90-pro-max_90396/images/<id>.png`,
linked from https://www.mi.com/prod/redmi-k90-pro-max). Untrusted downloads: view only.

| File | Size (px) | Content | Inspected |
|---|---|---|---|
| `mi-k90pm-32430.png` | 2560×1017 | **Front render** (landscape): flat panel, centred circular punch-hole, even slim bezels, wallpaper only — no status bar drawn | yes |
| `mi-k90pm-32437.png` | 1452×1418 | Official spec-summary graphic (chip, D2, display "全 RGB 像素排列 / 全新 M10 发光材料 / 3500nits", battery, speaker, frame) | yes |
| `mi-k90pm-32427.png` | 1180×1017 | Rear camera module close-up | yes |
| `mi-k90pm-25443.png` | 1600×1148 | Frame and craft details (four tiles) | yes |
| `mi-k90pm-25572.png` | 1196×1134 | Camera-sample tile | yes |
| `mi-k90pm-32456.png` | 2560×2029 | Plain dark section background | yes |
| `mi-k90pm-25267.png` | 1450×1379 | Marketing copy as image | yes |
| `mi-k90pm-30363.png`, `-25566.png`, `-25560.png`, `-25554.png`, `-25893.png`, `-25885.png`, `-25877.png`, `-32439.png`, `-25457.png` | various | downloaded, not yet inspected | **in progress** |

No official image showing the status bar or notification shade of this phone has been found
yet (**in progress**). mi.com's own disclaimer: "本网站提供的屏幕图和产品说明展示图， 均为参考示意图，
实际情况以实物为准".

---

## (a) Prototype frame numbers (first version)

| Item | Value | Basis |
|---|---|---|
| Logical viewport | **400 × 869 dp** (869.33) | 1200 × 2608 px at 480 dpi, scale 3.0 — section 1.3, MEDIUM-HIGH |
| Pixel canvas | 1200 × 2608 px | official spec |
| Device pixel ratio for crisp screenshots | **3** | 480 / 160 |
| Aspect | 19.56:9 | computed |
| Status bar height | not confirmed; AOSP floor 24dp, larger if the cutout inset is larger | section 1.4 — **in progress** |
| Navigation inset | not confirmed (AOSP 3-button bar 48dp) | **in progress** |
| Safe content box | read `WindowInsets.systemBars` / `safeDrawing` at runtime; never hard-code | Android 16 edge-to-edge |

## (b) Font decision facts (first version)

1. SF Pro cannot ship in the APK and must not be used in the HTML prototype either (4a).
2. The phone's system font is MiSans (variable, v4.009 on HyperOS 3): proportional digits by
   default, `tnum` available (0.594 em), full CJK coverage, embeddable with attribution, not
   redistributable on its own (4b).
3. Inter 4.001 is the closest legal match to SF Pro in vertical proportions and has an
   optical-size axis and `tnum`; it needs `tnum` switched on explicitly (4c).
4. Geist 1.800 matches SF Pro's cap height and tabular digit width almost exactly but has no
   optical-size axis and unusual punctuation widths (4c).
5. Roboto Flex / Roboto / Noto Sans SC have tabular digits by default but narrower
   (0.525–0.564 em) than SF Pro (0.604–0.630) (4c).
6. With the system font on HyperOS 3, Android weight 700 renders as MiSans `wght` 450 (2.1).
7. Chinese falls back to MiSans on HyperOS 3 when a Latin-only font is set first (2.1).

## (c) Could not verify / in progress

Could not verify (closed negatives):

1. mi.com publishes no pixel density, aspect ratio, cutout type or Android version for this
   phone; those facts rest on ZOL, GSMArena (summary only) and the OTA metadata.
2. A stock `build.prop` of the K90 Pro Max itself (`myron`) was not obtainable; 480 dpi is
   firmware-proven only for the same-panel sibling.
3. Xiaomi publishes no individual developer account, so no hobbyist path to 超级岛 / 焦点
   通知 exists; the only bypass is a community hack that breaks Xiaomi's server check.
4. `developer.android.com/…/fgs/notification` and `…/fgs-persist` do not exist (404).

In progress (to be appended):

5. HyperOS 3 status-bar height and layout (clock position, icons), shade and Control Center
   structure, launcher icon mask, HyperOS 4 differences.
6. Whether HyperOS 3 China renders AOSP Live Updates for third-party apps.
7. Whether an app with a running foreground service is "后台" for the HyperOS
   后台发送本地通知 gate; whether notification filtering still applies on HyperOS 3.
8. HarmonyOS Sans (license, source, metrics), more Latin candidates, `@fontsource` names,
   rendered specimens, stock-AOSP CJK fallback chain.
9. developer.android.com guidance on sp, non-linear font scaling, Compose font fallback
   ordering, `fontFeatureSettings`, insets APIs, predictive back in Compose, blur.
10. Remaining nine official images; official UI imagery.

---

# Addenda (appended as research progressed, 2026-11-26)

## A1. HyperOS 3 chrome from stock firmware resources (Xiaomi 17 Pro Max image, HyperOS 3.0.7.0 China)

Sources: files of the same stock image as in 1.3, browsable at
`https://dumps.tadiphone.dev/dumps/xiaomi/nezha/tree/?h=missi-user-16-BP2A.250605.031.A3-OS3.0.7.0.WPACNXM-release-keys`.
These are Xiaomi's own assets for a sibling phone, read with the Android SDK's `aapt2`
and Pillow. [HIGH that the files say this; MEDIUM that the K90 Pro Max renders
identically — same HyperOS 3 generation, different cutout hardware]

### A1.1 Status bar layout

- Stock default-theme previews (`product/media/theme/.data/preview/default/
  preview_statusbar_mask_0.png`, `preview_launcher_mask_0.png`,
  `preview_lockscreen_mask_0.png`, all 1080 × 2400): **clock at top-left**, **signal
  bars + Wi-Fi + a battery pill with the percentage inside at top-right**. On the lock
  screen the carrier name replaces the clock at top-left. No notification icons appear in
  any stock preview (clean state).
- Dimensions in stock `MiuiSystemUI.apk` (`system_ext/priv-app/MiuiSystemUI/`):
  `status_bar_clock_size_new` = **14dp** (a dp value, so the clock does not scale with the
  font-size setting), `status_bar_icon_size` 13dp, `status_bar_icon_height` 20dp,
  `status_bar_battery_icon_width/height` 9.5/14.5dp, `status_bar_battery_percent_size`
  12.5dp, `status_bar_icons_padding_end` 4dp, `status_bar_icons_padding_start` 3dp,
  `status_bar_island_padding` 2dp, `status_bar_island_translation` 4dp,
  `dynamic_island_radius` 30dp, `status_bar_header_height_keyguard` 40dp.
- Measured in the launcher preview (scale ≈ 2.75 px/dp — the previews are laid out for a
  1080 × 2400 @ 440 dpi profile: clock digits 29 px tall = 14dp × 0.74 em × 2.75): clock
  starts 30.5dp from the left edge, digits span y 19.6–29.8dp, i.e. **content centred
  ≈ 24.7dp below the top**. On this phone the bar is therefore about twice the AOSP
  24dp — it has to make room for the island around the camera. The framework default is
  unchanged (`framework-res.apk`: `status_bar_height_portrait` 24dp,
  `status_bar_height_default` 24dp; SystemUI's `status_bar_height` is an alias of
  `android:dimen/status_bar_height`), so the real height is the cutout-driven value
  (section 1.4 formula). The cutout rectangle itself is published nowhere in the image
  (`config_mainBuiltInDisplayCutout` is empty; device tree and overlays carry no cutout
  spec; only `ro.miui.notch=1`).
- Other framework values: `status_bar_icon_size` 24dp, `status_bar_system_icon_size`
  15dp, `status_bar_system_icon_intrinsic_size` 17dp, `rounded_corner_radius` 20dp
  (also in `odm/overlay/FrameworksResTarget_Vendor.apk`),
  `vendor.display.enable_rounded_corner=1`.

### A1.2 Navigation inset (gesture navigation) — stock overlay values

| Overlay (package) | `navigation_bar_height` | frame height | gesture height |
|---|---|---|---|
| `NavigationBarModeGesturalOverlay.apk` (`com.android.internal.systemui.navbar.gestural`, AOSP's own gestural mode) | 24dp (also landscape) | 48dp | 32dp |
| `GestureLineOverlay.apk` (`com.android.systemui.gesture.line.overlay`, Xiaomi's 手势提示线 overlay) | **16dp** in every configuration incl. `(440dpi)` and `(xxxhdpi)` | 16dp | 16dp |
| base `framework-res.apk` (3-button) | 47.2dp | — | — |

Reading: with the gesture hint line shown, apps on this build get a bottom navigation-bar
inset of 16dp; with it hidden, the AOSP gestural overlay's 24dp. Which overlay is enabled
is the user's setting (Xiaomi documents the 手势提示线 switch at 设置-更多设置-全面屏,
pId=1629), so the app must read the inset rather than assume either. [MEDIUM]

### A1.3 Notification shade (stock preview `preview_statusbar_mask_1.png`)

- Header: large clock (digits 144 px ≈ 52dp tall in a 1080 px preview) at top-left with
  the date line under it; a settings icon at the right, aligned with the clock's baseline.
- Cards: light, **pill-shaped** cards 1003 px wide on 1080 (≈ 3.5 % side margins, 39 px
  ≈ 14dp) — 288 px tall for a two-line card (≈ 105dp), 152 px (≈ 55dp) for a one-line
  card, stacked with a 6 px (≈ 2dp) gap. Fully rounded ends (radius = half the height).
- Card content: a **large coloured app icon** (~70 px ≈ 25dp, rounded square) with a
  small source badge at its lower-left corner; bold title line (33 px ≈ 12dp of ink ≈
  16–17sp text) and a right-aligned grey relative time ("45分钟前"); a grey text block
  that wraps to **two lines** with an ellipsis; optional square thumbnail at the right.
  No separate app-name header row — the icon carries the identity.
- A round white "×" clear button (154 px ≈ 56dp) floats at the bottom centre.

### A1.4 Control Center (stock preview `preview_statusbar_mask_2.png`)

Separate surface from the shade: date at top-left, carrier name + signal/Wi-Fi/battery
at top-right (no clock). Top row: two small white pill info tiles ("MIOffice 已连接",
"小米移动 剩余3.28GB"). Then a dark 2×2 media tile (cast icon, "暂无播放",
prev / play / next) beside two tall light **vertical sliders** (brightness, volume; icon
at the bottom). Then a full-width dark pill ("融合设备中心"). Then a **4 × 3 grid of
circular toggles**: dark circles when off, white circles with a blue glyph when on
(Bluetooth, 静音, rotation lock shown on). A small "编辑" pill closes the panel.

### A1.5 Launcher icon shape (stock preview `preview_launcher_mask_0.png`)

- 4-column grid; icon tiles 165 px ≈ 60dp, column pitch 253 px ≈ 92dp; a pill-shaped
  search field above a 4-icon dock.
- Corner profile of a system tile (calendar icon, white on black) measured column by
  column: offsets from the edge (dx → dy in px) = (1→37), (3→28), (6→22), (10→16),
  (15→11), (20→7), (25→4), (30→3), (35→1). This fits a **circular arc of radius
  44 ± 1.5 px on a 165 px tile ≈ 27 %** (≈ 16dp on a 60dp tile) — a rounded square, not a
  squircle. Whether third-party adaptive icons receive exactly this mask: **in progress**
  (launcher resources).

### A1.6 The launcher icon mask, exactly (stock `MiuiHome.apk`, HyperOS 3)

- The system-level adaptive-icon mask is a plain square on this build
  (`framework-res.apk`: `config_icon_mask` = "M50,0L100,0 100,100 0,100 0,0z", no overlay
  changes it) — the launcher applies its own mask.
- Stock launcher masks — `drawable/icon_mask` (bitmaps for xhdpi/440dpi/xxhdpi/xxxhdpi),
  `drawable/icon_mask_1x1` (vector, 168 × 168dp, viewport 100), `icon_mask_1x2`, `2x1`,
  `2x2` — all have the same corner profile. The 1×1 vector path, verbatim:

  ```
  M100,63.22C100,73.81 100,79.11 98.2,84.81C95.93,91.03 91.03,95.94 84.81,98.2
  C79.78,99.79 75.07,99.98 66.77,100H50H33.23C24.93,99.98 20.22,99.79 15.19,98.2
  C8.97,95.94 4.07,91.03 1.8,84.81C0,79.11 0,73.81 0,63.22V50V36.78
  C0,26.19 0,20.89 1.8,15.19C4.07,8.97 8.97,4.06 15.19,1.8
  C20.22,0.21 24.93,0.02 33.23,0H50H66.77C75.07,0.02 79.78,0.21 84.81,1.8
  C91.03,4.06 95.93,8.97 98.2,15.19C100,20.89 100,26.19 100,36.78V50V63.22Z
  ```

  It is a **squircle**: the straight part of each edge runs from 33.23 % to 66.77 % of
  the width; the corner is three cubic segments with continuous curvature. Inset from
  the top edge (vector, % of width) at horizontal offsets of 1/3/6/10/15/20/25 %:
  17.6 / 12.2 / 7.9 / 4.4 / 1.8 / 0.7 / 0.2 %. For comparison a circular arc of 27 %
  would inset 11.9 % at 6 % — the mask is visibly flatter near the edge.
- Other launcher values: `icon_default_radius_os3` 17.87dp (os2: 16dp),
  `icon_corner_radius_standard` 13.4dp (dense 11.5dp, fold 12.5dp),
  `folder_icon_1x1_rect_round_radius_default_os3` 16dp.
- The calendar tile I measured in A1.5 (circular, 27 %) is a system icon drawn in its
  own shape; the squircle above is the mask the launcher owns. Which one a given
  third-party adaptive icon receives is decided in launcher code I did not read — but
  the stock preview shows third-party apps (WeChat, Weibo, JD, 头条) with the same
  squircle look, so treat the squircle as the mask.

---

## Addendum 2 (appended 2026-11-26)

Second pass over the open items of (a) and (c). Same confidence tags as above. New
measurement work was done with small Python scripts (Pillow 12.3.0, NumPy 2.4.6) kept
outside the download directory at `C:\Users\Administrator\AppData\Local\Temp\gqn-a2-scripts\`,
run as `python -I <script> <image path>`; the scripts are not part of the repo and the
numbers below are the complete record of what they printed. "render px" always means a
pixel of the source image; "panel px" a pixel of the 1200 × 2608 panel; 3 panel px = 1 dp
at the default 480 dpi.

### A2.1 Punch-hole geometry, measured on the official front render

Source: `mi-k90pm-32430.png` (mi.com CDN, URL in "Reference images"), 2560 × 1017 RGBA,
the phone shown in landscape with the punch-hole at the left, i.e. at the **top** edge in
portrait. It is an official marketing render, covered by mi.com's disclaimer "均为参考示意图，
实际情况以实物为准" — exact as an image, MEDIUM as a statement about the hardware.

**Scale.** The lit panel is not 2560 px long in this file; the canvas is. The panel rectangle
was located as the sub-pixel step between the black bezel and the first lit pixel, on 86
rows (left and right edges) and 120 columns (top and bottom edges):

| Edge | Position (render px, pixel k spans [k, k+1)) | Evidence |
|---|---|---|
| left (portrait: top) | 584.0 — identical on all 86 rows | x = 583 lum 1, x = 584 lum 233 (edge rim), no partial pixel |
| right (portrait: bottom) | 1973.0 — identical on all 86 rows | x = 1972 lum 166, x = 1973 lum 0 |
| top of the image | 52.36 | row 52 is 64 % lit (lum 150 of 235), row 53 is the rim |
| bottom of the image | 693.5 | row 692 is the rim (233), row 693 is 50 % lit (117), row 694 is bezel (29) |

So the panel is **1389.0 × 641.1 render px**, aspect 2.166 against the real 2608 : 1200 =
2.173 (−0.34 %): the render is to scale only within about a third of a percent. Scale
factors: by length 2608 / 1389.0 = 1.8776 panel px per render px, by height 1200 / 641.14 =
1.8716, by diagonal 1.8768. I use the long edge (least sensitive to edge error):
**1 render px = 1.8776 panel px = 0.6259 dp = 0.1147 mm** (415.8 ppi, section 1.1).
Using the height instead changes every dp value below by at most 0.07.

**Hole.** 720 rays were cast from an approximate centre; along each ray the luminance was
sampled every 0.05 px walking inward, and the edge taken at the 50 % crossing between the
wallpaper level (median at r = 26–30 px) and the hole floor. The hole contains a drawn lens
with specular highlights, so the crossing was approached from the outside and the circle
fit was re-weighted (Cauchy weights) to reject rays that hit a highlight.

| Quantity | render px | panel px | **dp** | mm |
|---|---|---|---|---|
| Diameter (fitted radius 16.154 px) | 32.31 | 60.7 | **20.2** | 3.70 |
| Independent check: flood-filled area 815 px → equivalent diameter | 32.21 | 60.5 | 20.2 | 3.69 |
| Centre, distance from the left panel edge (= **top edge in portrait**) | 43.55 | 81.8 | **27.3** | 4.99 |
| Centre, offset from the panel's horizontal centre line (y = 372.94) | −0.35 (above) | −0.7 | −0.2 | — |
| Nearest point of the hole to the top edge | 27.40 | 51.4 | 17.1 | 3.15 |
| Farthest point of the hole from the top edge | 59.70 | 112.1 | **37.4** | 6.85 |

Fit quality: residual sd 0.108 px, largest 0.36 px over 720 rays; the flood-fill
cross-check agrees to 0.1 px.

**Error.** Edge localisation ±0.15 px on the radius (±0.1 dp on the diameter), scale
±0.3 % (±0.06 dp), and an unknown artist error that the −0.34 % aspect deviation bounds
only loosely. Quoted values are good to about **±0.5 dp**; treat the diameter as
20 dp, the centre as 27 dp.

**Consequence for the frame and the safe inset.** The physical cutout ends 37.4 dp below
the top edge and spans x = 200 ± 10.1 dp. A UI must keep at least ~38 dp clear at the top;
AOSP's rule (status bar height = max(24 dp, cutout inset), section 1.4) predicts a bar of
roughly 38–40 dp on this device — more than the ≈ 25 dp that A1.1 read off the sibling's
stock theme preview (that figure turned out to be the content's centre, not a bar height).
The value measured on real screenshots is in A2.2.

Cross-check against an official statement or a measured review: see A2.1b.

### A2.2 Status bar on a centred-punch-hole HyperOS 3 phone: measured on the review unit

**Sources (all untrusted downloads, viewed only).** IT之家评测室, "REDMI K90 Pro Max 手机体验：突破
“守门员”定位的全能旗舰", 2025-10-30, https://www.ithome.com/0/893/471.htm — the same article the
first pass remembered; its images are re-hosted on `img.ithome.com/newsuploadfiles/2025/10/…` and
the site has **downscaled every screenshot** (no 1200 × 2608 original is served). Saved under
`…\gqn-design-refs-2026-11-25\device\`:

| File | Size | What it is |
|---|---|---|
| `a2-ithome-893-471-jpg/ithome-893-471-jpg-05-43569bee.jpg` | 1264 × 1365 | **Two complete Settings screenshots** (“音效设置”, 21:55, light theme, no SIM) side by side; each is a whole 1200 × 2608 screen reduced to 623 × 1356 px inside a ~4 px white frame (frame located by row/column medians: screenshot 1 spans x 3.8–626.5, y 4.2–1359.8) |
| `a2-ithome-893-471-jpg/ithome-893-471-jpg-07-528f76cd.jpg` | 979 × 2128 | Whole screenshot, Geekbench 6 result (16:46, white on blue, 5G + signal bars) — 1200 × 2608 × 0.8158 |
| `a2-ithome-893-471-jpg/ithome-893-471-jpg-14-cb96dbad.jpg` | 979 × 2128 | Whole screenshot, AnTuTu result (16:28, 5G) |
| `a2-ithome-893-471/*.png` (56 files) | 1177–1206 wide | Photos, PerfDog charts and **nine status-bar crops** (22:06–22:51, no SIM). The crops are at 1:1 pixel scale (glyphs and icons have exactly the same pixel sizes as the full screenshots after up-scaling) but **trimmed by a few pixels on every side** by the site's pipeline (proved by comparing them with the anchored screenshots: the leading “2” of the clock starts at 39.2 dp in the anchored image but 36.7 dp from the crop's edge; the battery pill ends ≈ 37 dp before the screen edge but only ≈ 33–34 dp before the crop edge). They are used for **sizes and relative positions only** |

Nothing was found in the stock-image archive for the device itself: the index lists 189 Xiaomi
repositories and none is `myron` (K90 Pro Max / POCO F8 Ultra); `nezha` (Xiaomi 17 Pro Max,
HyperOS 3.0.7.0 China) remains the nearest stock image. No Android device was attached to this
machine, so nothing could be read with `adb`.

All values below are dp at the default 480 dpi (3 panel px = 1 dp), assuming the review unit
used the default font size and display size — its glyphs match the sibling's 14 dp clock
dimension, so that assumption holds.

| Item | Value | How measured / confidence |
|---|---|---|
| **Status bar height** | **≈ 48 dp** (measured range 47–50 dp, ≈ 141–150 px) | Indirect: in the two dark-theme crops the app content starts 44.5 px and 48.5 px below the bottom of the right-hand icons; the anchored screenshots put that icon bottom at 32.1 dp (Settings) and 33.1–33.5 dp (with “5G”). Geekbench's blue band, which begins directly under the icons, ends at 144.6 px = 48.2 dp. No anchored screenshot shows a clean edge between the status bar and a differently coloured header — **MEDIUM** |
| Room left for the camera | bar bottom 47–50 dp; the hole ends at 37.4 dp (A2.1) → ≈ 10–12 dp of bar below the hole | derived |
| Clock font size | **14 dp** (digits ≈ 32–33 px tall) | anchored ink height 10.90–11.03 dp (JPEG blur adds ≈ 1 px); the sibling's `status_bar_clock_size_new` is 14dp and MiSans digits are 0.74 em = 31.1 px at 42 px — **HIGH for the sibling, MEDIUM here**; it is a dp value in the sibling's SystemUI, so it should not follow the font-size setting (not verified on the review unit) |
| Clock ink, left edge | **39.1–39.2 dp** from the left edge (leading “2”; a leading “1” starts at 38.4 dp) | anchored, Settings ×2 and Geekbench — MEDIUM-HIGH |
| Clock ink, vertical centre | **25.9 dp** (Settings, 21:55) / **27.4–27.5 dp** (Geekbench, AnTuTu, 16:46) below the top | anchored; the two states differ by 1.5 dp — see note — MEDIUM |
| Clock ink, vertical extent | 20.5–31.4 dp (Settings); digits 65–97 px (Geekbench) | anchored |
| Clock text width | 34.6–34.7 dp for “21:55”; 37.7 dp (113 px) for “22:06” | anchored / 1:1 crop |
| Colon | **vertically centred dots**: in “22:06” the two dots sit at y 61–68 and 78–84 against digits 57–89 | 1:1 crop — HIGH (as an image fact) |
| Notification icon | rounded square **39 × 39 px = 13 dp**; 19–20 px (≈ 6.5 dp) after the clock, then “…” 20 px (6.7 dp) further; dots 6–7 px (≈ 2 dp) at a 13 px (4.3 dp) pitch | 1:1 crops ×3 — MEDIUM-HIGH |
| SIM-off icon | rounded rectangle with “×”, **46 × 36 px = 15.3 × 12 dp** (anchored 15.4 × 12.2 dp) | 1:1 crops + anchored — HIGH (as an image fact) |
| Wi-Fi icon | fan **31 × 34 px = 10.3 × 11.3 dp**, whole glyph 48–50 px = 16 dp wide including a small mark at its lower right | 1:1 crops + anchored — MEDIUM-HIGH |
| Battery pill | filled rounded rectangle with the percentage inside, **69 × 36 px = 23 × 12 dp** (anchored 21.8 × 12.2 dp), a 2 px nub on the right; colours follow the theme: black pill / white digits in light theme, white pill / black digits in dark theme, blue pill / white digits inside Settings | 1:1 crops + anchored — HIGH (as an image fact) |
| Gaps between right icons | 13 px (4.3 dp) SIM-off → Wi-Fi; 12–13 px (4.0–4.3 dp) Wi-Fi → battery | 1:1 crops — HIGH (as an image fact) |
| Right cluster, extent | x = 300–364 dp; battery pill's right edge **36.4–37.7 dp** from the screen's right edge | anchored, Settings ×2 — MEDIUM-HIGH |
| Right cluster, vertical | 19.9–32.1 dp (no SIM); 19.6–33.5 dp with a “5G” label over the signal bars | anchored — MEDIUM-HIGH |
| With a SIM | “5G” label 9.6 dp wide, 5.7 dp tall at 19.6–25.3 dp; four signal bars 2.5 dp wide at a ≈ 5 dp pitch, 4.1–12.3 dp tall, bottoms at 33.1 dp | anchored, Geekbench ×2 — MEDIUM |

**Note on the two states.** The clock and icons sit 1.5 dp lower in the two benchmark
screenshots (5G, 16:xx) than in the Settings screenshots (no SIM, 21:55). With the “5G” label the
right cluster is 1.7 dp taller, which is consistent with a bar that grows with its tallest icon,
but that mechanism is my inference, not a documented rule. For the mock: content centre ≈ 27 dp
below the top in a bar of ≈ 48 dp, i.e. the clock and icons sit in the upper half and the lower
third stays clear for the island around the camera. The first pass's "about twice the AOSP
24dp" (A1.1, read off the sibling's stock theme preview) is superseded for this device: that
preview's 24.7 dp is the content's **centre**, which agrees with the content position here but
said nothing about the bar height.

**Not verified:** an exact pixel value for the bar height (needs `WindowInsets.systemBars()` read
on the owner's phone, or an untouched screenshot of an app with a coloured header directly under
the bar); whether HyperOS 4 (OS4.0.6.0, Android 17) changed any of this (see A2.5c).
