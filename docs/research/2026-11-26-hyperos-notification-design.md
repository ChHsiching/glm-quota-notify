# HyperOS 3 notification cards: anatomy, heads-up, actions, foreground service (2026-11-26)

Status: sections 1 to 6 were **written incrementally** by the research agent; it was stopped by a
quota outage at 20:36 on 2026-11-26 before it could compile the two closing sections. "Facts a UI
can rely on" and "Could not verify" were then compiled by the orchestrator from the sections above
and add no finding of their own. Everything a section still marks "pending" is listed under "Could
not verify".

Purpose: the facts a designer needs to draw, in an HTML prototype, (1) the alert
notification of `glm-quota-notify` as it appears as a heads-up ("悬浮通知") over another app
and (2) the ongoing notification of the foreground-service monitor, on a Redmi K90 Pro Max
running HyperOS 3 China (Android 16), 1200 × 2608 px, 480 dpi, 3 px = 1 dp, 400 × 869 dp.
It builds on `docs/research/2026-11-25-target-device-and-typography.md` (its sections 3,
A1.3 and A2.2 are not repeated except where corrected) and
`docs/research/2026-11-19-android-keep-alive.md` (special-use foreground service).

Confidence tags:

- **HIGH** — read directly in a stock firmware file of a HyperOS 3 China image, in AOSP
  source, or in an official document (developer.android.com, dev.mi.com, hyperos.mi.com).
- **MEDIUM** — one solid secondary source, an official document for an adjacent
  version/device, several agreeing community sources, or a reading of compiled code that I
  decoded by hand from `dexdump` output.
- **LOW** — single anecdote, search-engine summary of a page that could not be opened, or
  my own extrapolation.
- **[community]** — non-official maintainer or project evidence (GitHub repos/issues).

Which firmware: Xiaomi 17 Pro Max (`nezha`), HyperOS `OS3.0.7.0.WPACNXM` China, Android 16,
as hosted at
`https://dumps.tadiphone.dev/dumps/xiaomi/nezha/tree/?h=missi-user-16-BP2A.250605.031.A3-OS3.0.7.0.WPACNXM-release-keys`
(community-hosted copy of Xiaomi's stock image). There is no dump of the K90 Pro Max
(`myron`) in that archive, so every firmware fact below is [HIGH] for that image and
[MEDIUM] as a statement about the K90 Pro Max (same HyperOS 3 generation, same 1200 × 2608
panel class) until a screenshot of a real phone confirms it.

Conventions: dp at the default 480 dpi unless stated. Several HyperOS resources carry
non-round values such as 7.27dp or 53.09dp: Xiaomi authored them in px for a 2.75 px/dp
reference (20 px → 7.27 dp, 146 px → 53.09 dp); Android then scales the dp value, so on the
K90 Pro Max 7.27 dp is 22 px. "px" is always qualified (panel px, preview px).

Method: resources were read with the Android SDK's `aapt2 dump resources` and
`aapt2 dump xmltree`, code with `dexdump -d`; scripts were kept outside the download
directories (`%LOCALAPPDATA%\Temp\gqn-notif-scripts-2026-11-26\`) and run as
`python -I <script> <path>`; downloads live in `%LOCALAPPDATA%\Temp\gqn-notif-dl-2026-11-26\<name>\`.
Firmware files already fetched by the earlier pass (`%LOCALAPPDATA%\Temp\gqn-a2-fw\`,
`…\gqn-dumps\nezha-os3cn-apk\`, `…\gqn-dumps\nezha-os3cn\`) were reused read-only.

---

## Sources

Short keys used in the text.

Firmware (all from the image named above unless stated):

- **FW-SYSUI** — `system_ext/priv-app/MiuiSystemUI/MiuiSystemUI.apk` (package
  `com.android.systemui`, 49,837,746 bytes). Holds the notification-card templates, dimens
  and colours, the heads-up code and the Task Manager strings.
- **FW-PLUGIN** — `product/app/MIUISystemUIPlugin/MIUISystemUIPlugin.apk` (package
  `miui.systemui.plugin`, versionName 17.0.3.2.7, 28,236,457 bytes, downloaded
  2026-11-26). Checked for notification-card dimens: it has none that override FW-SYSUI.
- **FW-FRAME** — `system/system/framework/framework-res.apk`; **FW-FRAME-SRC** —
  `system_ext/etc/hyper_fonts.xml`, `product/etc/build.prop` (earlier pass).
- **FW-JAR** — `system/system/framework/framework.jar` (48,591,572 bytes, downloaded
  2026-11-26): `android.app.AppOpsManager`, `android.widget.DateTimeView`.
- **FW-SVC** — `system/system/framework/services.jar` (earlier pass): `AppOpsService`,
  `NotificationManagerService.enqueueNotificationInternal`.
- **FW-MIUIFW** — `system_ext/framework/miui-framework.jar`;
  **FW-MIUISVC** — `miui-services.jar` (earlier pass): `NotificationManagerServiceImpl`.
- **FW-SEC** — `product/priv-app/MIUISecurityCenter/MIUISecurityCenter.apk` (56,236,023
  bytes, downloaded 2026-11-26): the code that stores the "background local notification"
  app-op mode.
- **FW-SETTINGS** — `system_ext/priv-app/Settings/Settings.apk` (earlier pass's copy,
  124,560,581 bytes): zh-rCN names of the notification switches.
- **FW-ACONFIG** — `system/system/etc/aconfig/flag.val` (downloaded; all flag states are
  read-only, so the compiled values in FW-JAR's `FeatureFlagsImpl` classes are the effective ones).

Screenshots and renders (untrusted images, viewed only):

- **IMG-ITHOME** — image-search copy `…/images-ppt/8b41879327c6.jpg` of an ITHome composite
  (home screen, notification shade, control center), saved as
  `%LOCALAPPDATA%\Temp\gqn-notif-dl-2026-11-26\imgsearch\is-1-8b41879327c6.jpg`.
- **IMG-XIMITIME** — image-search copy `…/images-ppt/ca3c63e6f33f.jpg` of a HyperOS 3 shade
  in dark mode, English language, dated Mon 10 Feb 2026, saved as `…\imgsearch\is-8-ca3c63e6f33f.jpg`.
- **DMI-2140-IMG** — Xiaomi's HyperOS 3 gallery render on DMI-2140:
  `https://cdn.cnbj1.fds.api.mi-img.com/hyperos-developer-public/website/1761012466645-2.PNG`
  (3991 × 2804; tile "通知中心").

Official documents:

- **AOSP16** — tag `android-16.0.0_r1` of `platform/frameworks/base`, read through
  `https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-16.0.0_r1/…`
  (fetched 2026-11-26): `packages/SystemUI/res/values/{dimens,integers,config}.xml`,
  `packages/SystemUI/src/com/android/systemui/statusbar/notification/{headsup/*,stack/NotificationStackScrollLayout.java,interruption/NotificationInterruptStateProviderImpl.java}`,
  `services/core/java/com/android/server/appop/AppOpsUidStateTrackerImpl.java`,
  `services/core/java/com/android/server/am/ActiveServices.java`, `core/res/res/values/dimens.xml`.
- **DMI** — dev.mi.com Xiaomi HyperOS developer documentation, pages named by `pId`
  (all fetched 2026-11-26): DMI-1582, DMI-1626, DMI-1607, DMI-1624, DMI-1625, DMI-1628,
  DMI-1643, DMI-1579, DMI-1581, DMI-1575, DMI-1648, DMI-2035, DMI-2140, DMI-2141,
  DMI-2142, DMI-2143, DMI-2146, DMI-2161.
- **DAD** — developer.android.com (cited per section).
- **D1** — `docs/research/2026-11-25-target-device-and-typography.md` in this repository
  (sections A1.3 and A2.2).

(to be extended as the remaining sections are written)

---

## 1. Q1 — Card anatomy of a third-party BigTextStyle notification

### 1.1 What the system inflates

FW-SYSUI ships Xiaomi's own versions of the framework templates (file list, then
`aapt2 dump xmltree`):

| Template in FW-SYSUI | View tree as compiled (ids resolved) |
|---|---|
| `res/layout/miui_notification_template_material_base.xml` (tag `base`, collapsed) | `FrameLayout#status_bar_latest_event_content` → `LinearLayout#row_icon_and_main` (horizontal, centre vertical, marginTop/Bottom = `miui_notification_content_margin_top/bottom`) → `FrameLayout#icon_slot` (width = `miui_notification_content_margin_start`; contains `notification_template_part_app_icon` and `notification_template_part_app_im_icon`) + `LinearLayout#notification_main_column` (vertical, weight 1, marginEnd = `miui_notification_content_margin_end`; contains `notification_template_part_line1`, `notification_template_text`, `notification_template_progress`); then `include notification_template_right_icon`; then `include notification_material_action` as `#miui_action` (wrap/wrap, gravity bottom\|end, marginEnd 12dp) |
| `…_big_base.xml` (tag `big`) and `…_big_text.xml` (tag `bigText`, expanded) | same left slot and line 1, then `TextView#big_text` (maxLines 8, ellipsize end, marginTop 2dp, marginBottom 1px) and `include notification_material_action_list` |
| `…_one_line.xml` (tag `oneLine`) | `minHeight` = `notification_one_line_height`; icon (32dp, marginStart 14dp) + `#notification_main_column` (marginStart 56dp, marginEnd 12dp) with one row: `#title` + text (marginStart 8dp) |

There is **no app-name header row, no small-icon view and no vertical accent line** in
any of the three templates: the only views beside the text column are the app icon, the
optional IM avatar (`#app_im_icon`, 16dp, shown only for notifications that
`MiuiBaseNotifUtil.getNotificationTypeForIm` classifies as IM), the right icon slot and the
action views. [HIGH for the template files; MEDIUM that no code adds a line at runtime —
`ActivatableNotificationViewInjector.initBackground` only sets a background drawable]

### 1.2 Numbers from the stock resources

All values from `aapt2 dump resources MiuiSystemUI.apk`, default configuration unless a
night variant is given. AOSP 16 values from AOSP16 `packages/SystemUI/res/values/dimens.xml`
and `core/res/res/values/dimens.xml` for comparison. [HIGH that the files say so]

| Element | HyperOS 3 (FW-SYSUI) | AOSP 16 |
|---|---|---|
| Side margin of the card in the shade | `notification_side_paddings` **14dp** | 16dp |
| Collapsed card, **maximum** height | `notification_min_height` **106dp** — AOSP uses this value as `mMaxSmallHeight` (`ExpandableNotificationRow.initDimens`), i.e. the cap for the collapsed state, **not** the card's height; the real height is the content's height (see 1.5) | `@*android:dimen/notification_min_height` (FW-FRAME of the HyperOS image: 88dp; SystemUI overrides to 106dp) |
| One-line template, minimum height | `notification_one_line_height` **53.09dp** (minHeight of `…_one_line.xml`) | — |
| `min_notification_layout_height` | 73.45dp | — |
| `notification_max_height` | 358dp | 358dp |
| Gap between cards | `notification_divider_height` **7.27dp** light / **6.67dp** night (20 px / 18.3 px at 2.75 px/dp) | 2dp |
| Corner radius of the card background drawable | `notification_item_bg_radius` **24dp** | (AOSP draws it in code: `notification_corner_radius` 28dp) |
| `notification_corner_radius` (roundness manager, top/bottom of groups) | 28dp | 28dp |
| Card fill | `notification_bg_color` **#f3fafafa** light / **#e6171717** night (ARGB: #fafafa at 95 % alpha / #171717 at 90 %) | — |
| Card stroke | `notification_heads_up_bg_stroke_width` **0.36dp**, colour `notification_heads_up_bg_stroke_color` **#1a000000** | — |
| App icon | `notification_app_icon_size` **32dp × 32dp**, `notification_app_icon_margin` **14dp** from the card's left edge; slot width 56dp | — |
| Title | `Miui.Notification.Title`: size **15sp**, family `mipro-demibold`, colour `notification_primary_text_color_light` **#e6000000** / night **#e6ffffff** | 14sp |
| Text | `Miui.Notification.Text`: size **15sp**, family `mipro-regular`, colour `notification_secondary_text_color_light` **#a6000000** / night **#a6ffffff**; **maxLines 2** collapsed (template `notification_template_text`, marginTop 2dp), 8 expanded | 14sp |
| Time / subtext | `Miui.Notification.Subtext`: size **13sp**, family `mipro-regular`, colour `notification_time_color` **#4d000000** / night **#4dffffff** | 12sp |
| Content column | starts at 56dp (`miui_notification_content_margin_start`), marginEnd 12dp, top/bottom margins 10dp | — |
| Timestamp placement | in the title row (`notification_template_part_line1`): `#time_line_1` container, marginTop **2.5dp**, marginStart/End **4dp** each, right-aligned after the title | — |
| Title-to-time gap | `#title` has layout_marginEnd 6dp and weight 1 | — |
| Progress bar | height 5dp, marginTop 11.5dp, marginBottom 3.5dp, colour #ff0099ff / night #ff0077ff | — |
| Right icon slot | `notification_right_icon_fix_size` 32dp, marginEnd 16dp, marginTop 10dp | — |
| Expand indicator | `notification_expand_button_size` **10.55dp** (≈ 29 px at 2.75 px/dp); content description `expand_button_title` "Advanced" / zh-CN "高级" | — |
| Shade panel | `notification_panel_margin_horizontal` 0dp (portrait), `notification_margin_top` 20dp (21.2dp on sw411dp+), `notification_scrim_corner_radius` 32dp, `notification_container_blur_radius` 100dp | — |

Derived for the K90 Pro Max (400 dp wide): card width **372dp**, i.e. 42 px from each
screen edge, 1116 px wide; gap 22 px between cards (light mode). [derived, MEDIUM]

Corrections to D1 A1.3 (which measured a stock *theme preview* picture): the cards are not
106 dp / 55 dp tall — the card is only as tall as its content (1.5), and the drawable has a
fixed **24dp** radius (72 px), not radius = half the height. The side margin is confirmed
at 14dp. The "small badge at the icon's lower-left corner" seen in that preview is not
part of the template (1.4).

### 1.3 Colours, fonts, backgrounds — how they are applied

- Background drawable. `com.android/systemui/statusbar/notification/row/ActivatableNotificationViewInjector.initBackground()`
  first sets `notification_material_bg`; `ExpandableNotificationRowInjector.updateBackground`
  then assigns, for an ordinary notification in the shade and for a heads-up that is not
  being dragged away, the drawable **`res/drawable/notification_heads_up_bg.xml`** = shape
  with `radius = @dimen/notification_item_bg_radius` (24dp), `solid = @color/notification_heads_up_bg_color`
  (an alias of `notification_bg_color`), `stroke width = @dimen/notification_heads_up_bg_stroke_width`
  (0.36dp), `stroke color = @color/notification_heads_up_bg_stroke_color` (#1a000000).
  Focus ("焦点"/超级岛) notifications and full-AOD rows get other drawables
  (`notification_focus_item_bg` etc.). [MEDIUM — bytecode read by hand; file contents HIGH]
- Background blur switch. `updateBlurBg(blurRes, normalRes, flag)` uses the transparent
  drawable (`notification_heads_up_transparent_bg`: same 24dp radius, transparent fill, no
  stroke) when `MiuiBaseNotifUtil.isBackgroundBlurOpened(context)` is true, so that the
  window blur behind shows through; otherwise the opaque drawable above. Whether that
  switch is on by default on the K90 Pro Max: **pending**. [MEDIUM]
- Fonts (FW-FRAME-SRC `system_ext/etc/hyper_fonts.xml`, lines 1029–1036):
  `<alias name="mipro-demibold" to="sans-serif" weight="700" />`, and the line for
  `mipro-regular` is commented out (`<!-- <alias name="mipro-regular" … weight="400" /> -->`),
  so `mipro-regular` falls back to the default family. `sans-serif` is MiSansVF (D1 §2.1),
  where Android weight 700 is the `wght` 450 cut (D1 §2.1 table). So: title = MiSans at the
  450 cut, text and time = MiSans at the default cut (330). [HIGH for the files]
- `notification_material_bg.xml` (the initial drawable) is a layer-list: a shape filled
  with `@android:color/materialColorSurfaceContainerHigh` (FW-FRAME: #ffe8e7ef light,
  #ff282a2f night), a pressed/hover overlay (`notification_state_color_default`: 11 % black
  when hovered, transparent otherwise) and a 3dp focus stroke
  (`notification_focus_overlay_color`). It is replaced at `updateBackground` time for normal
  rows, so it is not the resting look of a third-party card. [MEDIUM]
- Dimmed state (lock screen / "over the dimmed shade"): the row layout has a second
  `NotificationBackgroundView#backgroundDimmed`; which drawable HyperOS assigns to it:
  **pending**.

### 1.4 The icon at the left

`NotifImageUtil.applyAppIconAllowCustom(context, sbn, imageView, allowXSpace)` (FW-SYSUI
classes2.dex) picks the drawable in this order: a per-app custom icon
(`getCustomAppIcon`) → **the notification's large icon, if the app set one** (for
non-"hybrid" notifications) → the app's launcher icon (`ExpandedNotification.mAppIcon`,
loaded through `AppIconsManager.getAppIconInner`) → the small icon. `MiuiNotificationViewWrapper.handleViews`
then calls `MiuiBaseNotifUtil.setViewRoundCorner(0f, mAppIcon)` for ordinary
notifications — no extra rounding is applied by SystemUI; the icon's shape is whatever the
launcher icon itself has. For IM-type notifications it applies 8dp and loads an avatar
into `#app_im_icon` (16dp, marginStart 33dp, marginTop 11dp). Dual-app icons get a badge
through `XSpaceUserHandle.getXSpaceIcon`. [MEDIUM — bytecode read by hand]

Consequences for the prototype: for a notification without `setLargeIcon`, draw the app's
launcher icon in a **32 × 32 dp box, 14 dp from the left edge, 10 dp below the top edge**
of the card, with no extra corner treatment and no badge. If the app sets a large icon,
that bitmap replaces the launcher icon in the same box. [derived]

### 1.5 Which template the system really inflates

The image contains **two** template families: Xiaomi's own (`miui_notification_template_*`,
in FW-SYSUI, the ones described in 1.1) and Google's Android 16 redesign
(`notification_2025_template_*`, in FW-FRAME). Which one is used is decided by the
compiled aconfig flags in FW-JAR (`android.app.FeatureFlagsImpl`, values read from the
bytecode): `notificationsRedesignTemplates()` = **false**, `notificationsRedesignAppIcons()`
= false, `notificationsRedesignThemedAppIcons()` = false. So **this build (HyperOS
3.0.7.0 China) draws third-party notifications with Xiaomi's own template**, the one
decompiled in 1.1. [HIGH for the flag values in this image]

Caution — this is not true of every HyperOS 3 build: a screenshot of a HyperOS 3 phone
dated Mon 10 Feb 2026 (XimiTime, China system apps, English language, 864 × 1920 copy of a
1440 × 3200 screen) shows the Google-style card instead: clock-time view replaced by a
relative time printed right after the title ("1 app updated using Wi-Fi · 37m"), a round
chevron button at the right edge, an app-name line on some cards. [MEDIUM for what the
picture shows; the build is unknown] The owner should read the HyperOS build number on
the phone before the prototype is finalised; everything in this report describes the
3.0.7.0 template.

### 1.6 Real card height (derived, and checked against a real screenshot)

The collapsed height is the content's height (`showingLayout.getMinHeight()` in AOSP
`ExpandableNotificationRow.getCollapsedHeight`; FW-SYSUI has the same structure). With the
template paddings and MiSans's line height of 1.326 em (D1 §4b):

| Card content | Height |
|---|---|
| title + 1 line of text | 10 + 20 + 2 + 20 + 10 ≈ **62dp** (186 px) |
| title + 2 lines of text | ≈ **82dp** (246 px) |
| one-line template (title only) | minHeight 53.09dp |

Check: the ITHome composite screenshot described in 1.7 shows cards of ≈ 64–66dp (title +
1 line) and ≈ 90dp (title + 2 lines) at a scale where the screen is 425 px wide; edges are
blurred, so ±4dp. The 32dp icon is vertically centred in the card. [MEDIUM]

### 1.7 The timestamp

Firmware code (FW-JAR `android.widget.DateTimeView`, FW-SYSUI wrappers) [MEDIUM —
bytecode read by hand, cross-checked with AOSP16 `core/java/android/widget/DateTimeView.java`]:

- The MIUI wrappers (`MiuiNotificationTemplateViewWrapper.setDateTimeViewMiuiNotifStyle$1`,
  `…BigTextViewWrapper.setDateTimeViewMiuiNotifStyle`) set a Xiaomi-only field
  `DateTimeView.mShowMiuiRelativeTime = true` by reflection and call `update()`. They do
  **not** switch on AOSP's relative-time mode (`mShowRelativeTime` stays false).
- `update()` therefore prints a **clock time, not a relative time**: for a notification from
  the current calendar day the text is the local time format (zh-CN "HH:mm", 24-hour);
  for anything older it is `DateFormat.getDateInstance(SHORT)`. The only effect of
  `mShowMiuiRelativeTime` is that a notification from *yesterday within the last 12 hours*
  shows the date instead of the time.
- So a fresh notification prints e.g. **"14:21"**, never "现在". `now_string_shortest`
  ("现在") and `duration_minutes_shortest` (zh-rCN **"%d分钟"**), `duration_hours_shortest`
  ("%d小时"), `duration_days_shortest` ("%d天"), `duration_years_shortest` ("%d年") exist in
  FW-FRAME but are only used by AOSP's relative mode, which the MIUI template does not
  enable. (The compiled flag `dateTimeViewRelativeTimeDisplayConfigs()` in FW-JAR
  `android.widget.FeatureFlagsImpl` is false, so even in that mode the strings would be
  the plain ones — "%d分钟" without "前" — matching the "37m", "1h", "7h" seen in the
  Feb-2026 screenshot.)
- **When it is shown.** `MiuiNotificationTemplateViewWrapper.showTimeChronometer()` hides
  the time view when the card has a MIUI inline action, a progress bar, a right icon, **or
  fewer than 2 lines of text**; otherwise it follows `Notification.showsTime()`. I.e. a
  card with a single line of text, or a title only, carries no timestamp on this build.
  [MEDIUM — the same bytecode; one real screenshot (1.8) shows a time on a card that looks
  like a one-line card, which I could not reconcile]
- **Where and how.** `#time_line_1` sits at the end of the title row (`notification_template_part_line1`):
  marginTop 2.5dp, marginStart/End 4dp, after a title that has weight 1 — so it is
  **right-aligned on the title line**, its right edge 12dp (column marginEnd) + 4dp + 14dp
  (card margin) = 30dp from the screen edge; style `Miui.Notification.Subtext`: 13sp,
  colour `notification_time_color` #4d000000 (night #4dffffff). [HIGH for the XML]
- Marketing pictures disagree with the code: Xiaomi's official HyperOS 3 render of the
  notification center (DMI-2140, image "通知中心 / 常驻置顶展示", URL
  `https://cdn.cnbj1.fds.api.mi-img.com/hyperos-developer-public/website/1761012466645-2.PNG`)
  and the stock theme preview in D1 A1.3 both print "3分钟前" / "45分钟前". Neither is a
  screenshot of the running system; trust the code and the screenshot in 1.8, which show
  "14:21"-style clock times.

### 1.8 Real screenshots looked at

Untrusted images, viewed only. Directory `%LOCALAPPDATA%\Temp\gqn-notif-dl-2026-11-26\imgsearch\`.

- `is-1-8b41879327c6.jpg` (1268 × 920, ITHome watermark; three panels: home screen, notification
  shade, control center; date 8月17日 周一, clock 15:00). Each panel is a whole screen at
  ≈ 425 px per 1200 px (0.354; 1 image px ≈ 0.94 dp). Measured on a 5× grid: card left
  edge 15 px ≈ 14dp from the screen edge ✓; app icon 38–40 px wide (blurry halo) starting
  29 px ≈ 27dp from the screen edge (template: 14 + 14 = 28dp) ✓; text starts 77 px ≈ 72dp
  from the screen edge (template: 14 + 56 = 70dp) ✓; clock time right-aligned with its
  right edge 32 px ≈ 30dp from the screen edge (template: 30dp) ✓; title + 1 line cards
  ≈ 67dp, title + 2 lines ≈ 90dp; cards glassy (background blur on); corner radius read
  as 19–33dp depending on the corner — too blurred to separate 24dp from a pill. OS version
  not stated. [MEDIUM as a cross-check of horizontal geometry only]
- `is-8-ca3c63e6f33f.jpg` (864 × 1920, XimiTime watermark): the Feb-2026 HyperOS 3 card
  described in 1.5. Not usable as a check of the 3.0.7.0 template.

### 1.9 Still open in this section

- A sharp (1200 × 2608) screenshot of a 3.0.7.0-era HyperOS 3 shade to confirm the 24dp
  radius and the colours on a real panel.
- Whether `MiuiBaseNotifUtil.isBackgroundBlurOpened` is on by default (decides between the
  opaque card and the blurred-glass card).
- The drawable used for the dimmed (lock-screen) state.

---

## 2. Q2 — Heads-up notification ("悬浮通知")

Applies to the 3.0.7.0 template (1.5). Confidence: [HIGH] where a stock file or AOSP
source is quoted, [MEDIUM] where the statement rests on AOSP code that I did not find
re-implemented in the Xiaomi code, or on hand-decoded bytecode.

### 2.1 Where it sits and what it looks like

| Item | Value | Basis |
|---|---|---|
| Same card as in the shade? | **Yes.** A heads-up is the same `ExpandableNotificationRow`, "pinned", inside the same `NotificationStackScrollLayout`; there is no separate narrower heads-up layout for ordinary apps. The background drawable assigned to an ordinary notification in `ExpandableNotificationRowInjector.updateBackground` is literally `res/drawable/notification_heads_up_bg.xml`. | FW-SYSUI bytecode [MEDIUM] |
| Top edge | **status bar height + `heads_up_status_bar_padding` 7.27dp** — `HeadsUpManagerInjectorImplKt.miuiHeadsUpInset(context)` = that dimen + `SystemBarUtils.getStatusBarHeight(context)` in portrait (cutout safe inset in landscape). AOSP16 is identical with 8dp. On the K90 Pro Max with its ≈ 48dp bar (D1 A2.2): top ≈ **55dp = 166 px** below the top of the screen. | FW-SYSUI resource + bytecode [HIGH]; AOSP16 `NotificationStackScrollLayout.java` line 963; device bar height [MEDIUM] |
| Side margins, width | **14dp each side, 372dp wide** (1116 px). AOSP measures every child of the stack with `width - mSidePaddings * 2` (line 1093) and positions a pinned heads-up at `mHeadsUpInset` when the shade is closed (line 2076); HyperOS sets `notification_side_paddings` to 14dp. No HyperOS resource widens or narrows the heads-up card (`notification_panel_min_side_margin` 48dp and `fake_focused_notif_view_margin_*` belong to the 超级岛/focus layout). | [MEDIUM] |
| Corner radius | **24dp** (`notification_item_bg_radius`, used by the heads-up drawable) | FW-SYSUI [HIGH] |
| Fill | `#f3fafafa` light / `#e6171717` night (95 % #fafafa / 90 % #171717); hairline stroke 0.36dp `#1a000000`; with background blur on: transparent drawable over the blurred window | FW-SYSUI [HIGH for the files] |
| Shadow | `notification_shadow_radius` = 24dp; `notification_heads_up_shadow_radius` 60dp, offset y 20dp; `heads_up_pinned_elevation` 16dp. Exact blur/alpha of the shadow: **could not establish** (AOSP draws a fake shadow from the outline). | FW-SYSUI [HIGH for the values] |
| Content | exactly the collapsed template of 1.1: 32dp icon at 14dp/10dp, title 15sp, text 15sp up to 2 lines, clock time at the right of the title line (hidden when the text has < 2 lines) | [MEDIUM] |

### 2.2 How long it stays

Integers in FW-SYSUI are identical to AOSP16 `packages/SystemUI/res/values/config.xml`:
`heads_up_notification_decay` 5000, `heads_up_notification_minimum_time` 2000,
`heads_up_notification_minimum_time_for_user_initiated` 3000,
`sticky_heads_up_notification_time` 60000, `ambient_notification_extension_time` 10000,
`heads_up_default_snooze_length_ms` 60000. FW-SYSUI `HeadsUpManagerImpl.<init>` reads them
into `mAutoDismissTime`, `mMinimumDisplayTimeDefault`, `mStickyForSomeTimeAutoDismissTime`,
`mExtensionTime`. [HIGH]

AOSP16 `HeadsUpManagerImpl.updateEntry()` then computes: removal at
`postTime + recommended(mAutoDismissTime)` (+ `mExtensionTime` if the pulse was extended),
never before `mMinimumDisplayTimeDefault`; **60 s** instead of 5 s for a "sticky for some
time" notification (`FLAG_INSISTENT` / ongoing); **no timer at all** while the user has the
heads-up expanded, while remote input is active, for a full-screen intent or while its
menu (guts) is open. `recommended()` is the accessibility "timeout" preference, i.e. 5000
ms unless the user changed it. After a swipe-up the package is snoozed for 60 s
(new heads-ups of that package are suppressed). [HIGH for AOSP16 code; **could not
establish** whether Xiaomi's `HeadsUpManagerInjectorImpl`/`com.miui.systemui.shade.HeadsUpManagerDelegate`
change these numbers — the delegate's code is a thin subclass and I found no other timing
constants, but I did not decode it fully]

So for the prototype: an ordinary alert stays **5 seconds**, then slides back into the
shade. [MEDIUM]

### 2.3 Actions and expansion

- **Action buttons are not shown on the heads-up card** of an ordinary app. The heads-up
  is the collapsed layout; standard `Notification.Action`s live only in the expanded view
  (section 3). The collapsed Xiaomi template has one slot, `#miui_action`, but
  `MiuiNotificationTemplateViewWrapper.showMiuiAction()` only fills it when the notification
  carries a MIUI-specific action (`MiuiNotificationCompat.getMiuiAction(notification)`),
  which a normal `addAction()` does not create. [MEDIUM — bytecode read by hand]
- **Expanding:** a downward swipe on the heads-up expands it in place — AOSP16
  `HeadsUpTouchHelper.onInterceptTouchEvent` starts `startExpand(...)` when the finger
  moves more than the touch slop vertically while the shade is closed; an expanded
  heads-up then stays until the user collapses it (2.2). Xiaomi adds a second use for the
  gesture: Settings string `freeform_vedio_description` "收到悬浮通知，由底部操作杆下拉即可小窗打开"
  (drag from the bottom handle to open the app in a floating window). [MEDIUM]
- Tapping the card opens the app (`contentIntent`); swiping it up dismisses the heads-up
  (and snoozes the package for 60 s). [HIGH for AOSP; MEDIUM for HyperOS]

### 2.4 The setting the user must enable — names and defaults

From the stock Settings app of the same image (FW-SETTINGS = `system_ext/priv-app/Settings/Settings.apk`,
zh-rCN strings) [HIGH for the strings]:

| Resource | English | zh-CN |
|---|---|---|
| `block_title` | Show notifications | **允许通知** |
| `status_bar_app_enable_floating` | Floating notifications | **悬浮通知** (per-app switch) |
| `allow_float_title` | Floating notifications | **悬浮通知** (per-category switch) |
| `popup_window` | Restrict floating notifications | **禁止悬浮通知** |
| `status_bar_app_enable_keyguard` / `allow_keyguard_title` | Lock screen notifications | **锁屏通知** |
| `status_bar_app_enable_message` / `badge_title` | Badges | **角标** / 桌面角标 |
| `notification_channel_summary_high` | When device is unlocked, show notifications as a banner across the top of the screen | **设备处于解锁状态时，在屏幕顶端以横幅形式显示通知** |
| `notifi_importance_min` | Show silently and minimize | 无声显示并将重要性级别最小化 |
| `notification_fold_title` / `notification_fold_summary` | Notifications folder / All unimportant notifications will appear in a separate folder | **通知过滤** / 系统自动收纳不重要通知 |
| `title_show_notification_icon` / `title_show_notification_icon_count` | Show notification icons / Number of notification icons shown | 显示通知图标 / 通知图标显示个数 |
| `wakeup_for_keyguard_notification_title` | Wake Lock screen for notifications | **锁屏来通知时亮屏** |
| `screen_projection_characteristics_privacy_protect_summary` | Don't display floating notifications, incoming calls, and other private items on external monitors. | 投屏时，大屏设备上不显示悬浮通知、来电、全局小窗等个人隐私内容 |

Defaults:

- **Notifications of a newly installed sideloaded app are OFF until the user grants
  `POST_NOTIFICATIONS`.** DMI-1575 ("Android 13 应用适配指南", updated 2025-04-17) restates
  Google's rule for apps targeting Android 13+: "如果用户在搭载 Android 13 的设备上安装您的应用，应用的通知默认处于关闭状态。在您请求新的权限且用户向您的应用授予该权限之前，应用都将无法发送通知。"
  (newly installed apps' notifications are off by default until the permission is granted).
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1575 [HIGH for the document]
- **After the grant, whether "悬浮通知" is already on for a new sideloaded app: could not
  establish from the firmware or documents.** Nothing in DMI-1579, DMI-1581, DMI-1575 or
  DMI-2035 states the default of the per-app switch, and the toggle's stored state lives in
  the security center, which I did not decode for this. Under AOSP rules, which HyperOS
  keeps, a channel created with `IMPORTANCE_HIGH` heads-up unless the user lowers it
  (`notification_channel_summary_high` is AOSP's text for that importance). Treat "the
  owner must open 设置 → 通知与状态栏 → 应用通知 → [app] and check 悬浮通知" as a
  required step in the app's setup, not as an assumption. [LOW for the default]
- DMI-1577 (MIUI 9 text, updated 2024-10-09): notifications judged unimportant are
  "收纳进一个统一的页面"; new apps get "首 x 条保护 … 目前默认为3"; the user can switch
  filtering off under 设置 > 通知和状态栏; "目前仅影响国内版用户". Whether HyperOS 3 still
  filters by default: **could not establish**; the Settings strings for it are still
  present (通知过滤). [MEDIUM for what the document says]

### 2.5 Screen off or locked

- AOSP16 `NotificationInterruptStateProviderImpl.shouldHeadsUpWhenAwake()` returns false
  unless `mPowerManager.isScreenOn() && !isDreaming()`, and requires importance ≥
  `IMPORTANCE_HIGH`, not suppressed by DND, package not snoozed. So a plain notification
  does **not** light a dark screen; with the screen off only a full-screen intent would
  launch (`getFullScreenIntentDecision`: "If the screen is off, then launch the
  FullScreenIntent"), and only at importance ≥ HIGH. [HIGH for AOSP]
- With the display dozing (AOD), `shouldHeadsUpWhenDozing()` "pulses" the ambient view if
  "pulse on notification" is enabled and battery saver is not limiting the AOD;
  importance ≥ DEFAULT suffices there. [HIGH for AOSP]
- HyperOS adds a user switch **"锁屏来通知时亮屏"** (wake the lock screen for
  notifications) and "通知亮屏识别人脸"; their defaults and whether they also apply to a
  non-locked but dark screen: **could not establish**. On the lock screen a HIGH
  notification is shown on the lock screen (if 锁屏通知 is on) rather than as a heads-up;
  `face_unlock_success_show_message_dialog_msg` says "开启锁屏通知后，锁屏上才能显示和展开通知".
  [MEDIUM]
- The compiled flag `android.app.Flags.compactHeadsUpNotification()` is **true** in FW-JAR
  (and `compactHeadsUpNotificationReply()` false): AOSP's "compact heads-up" code paths
  are compiled in. What they change visually on HyperOS: **could not establish**.

---

## 3. Q3 — Action buttons

Stock resources for the action button (FW-SYSUI) [HIGH for the files]:

- `res/layout/notification_material_action.xml`: a `TextView#action0`, gravity centre,
  `textStyle=bold` set in the layout, paddingTop/Bottom = `notification_action_padding`
  8dp, layout_marginEnd 10dp, background `res/drawable/notification_action_bg.xml` =
  rounded rectangle with **radius 20dp**, fill `notification_action_bg_color`
  **#14000000** (8 % black) / night **#1affffff** (10 % white), padding left/right 13dp.
- Style `Miui.Notification.Action`: size `notification_action_text_size` **13sp**, family
  `sans-serif-medium`, colour `notification_action_text_color` **#99000000** (60 % black) /
  night **#b3ffffff** (70 % white), `textStyle` normal. Because the layout sets `textStyle`
  directly, Android's precedence (layout attribute over style) makes it bold; not confirmed
  on a device.
- `res/layout/notification_material_action_list.xml`: `FrameLayout#actions_container`
  (gravity bottom|end) → `LinearLayout#actions_container_layout` (horizontal, gravity
  end, marginBottom 15dp, marginStart 56dp) → `NotificationActionListLayout#actions`
  (weight 1). I.e. the buttons sit at the **bottom of the expanded card, right-aligned,
  starting at the text column (56dp)**.

How many, where, and on which state (FW-SYSUI bytecode, AOSP16) [MEDIUM]:

- **Only in the expanded card.** Actions live in `notification_material_action_list.xml`,
  which is included by `miui_notification_template_material_big_base.xml` / `…_big_text.xml`
  (the expanded views) and not by the collapsed `…_base.xml`. The collapsed view has the
  single `#miui_action` slot (2.3), filled only for MIUI-specific actions.
  `MiuiNotificationBigTextViewWrapper.showActionsContainer()` shows the action row when
  the list contains an `#action0` (the notification has at least one action) and the row's
  mini bar is not showing.
- **Rendering:** text-only pills — a `TextView` per action (no icon; AOSP dropped action
  icons in Android 7), background `notification_action_bg` = rounded rectangle **radius
  20dp**, fill **#14000000** (night #1affffff), padding 13dp left/right, 8dp top/bottom,
  10dp between buttons; text 13sp `sans-serif-medium`, colour **#99000000** (night
  #b3ffffff). The row is **right-aligned at the bottom of the card**, starting at the
  text column (56dp) and 15dp above the card's bottom edge. AOSP's "emphasized" (filled)
  action button style has no HyperOS counterpart in these templates.
  [HIGH for the XML; MEDIUM that layout attributes beat the style for `textStyle`, which
  makes the label bold — not confirmed on a device]
- **How many:** AOSP's `NotificationActionListLayout` lays them out right-to-left in one
  row and wraps; DMI-1581 (MIUI 10 text) says "除媒体通知外，最多可以设置3个 Actions" and
  "Actions 只能在大视图时显示"; developer.android.com allows up to three and shows only
  the first three. So plan for **up to 3**, expect one row. [MEDIUM]
- **Heads-up / collapsed card:** none (2.3).
- **Inline reply:** AOSP's `MessagingStyle` remote-input and "smart replies" exist in this
  build (`config_smart_replies_in_notifications_enabled` true, `…_show_in_heads_up` true,
  `notification_remote_input_bg`, `notification_reply_send_bg*` drawables present), but
  they are part of the conversation template, not BigTextStyle. Xiaomi's own inline slot
  (`#miui_action`) needs MIUI extras. For a BigTextStyle quota alert there is therefore
  no inline-reply affordance to avoid — just do not use `MessagingStyle` or
  `RemoteInput`. [MEDIUM]
- **Still open:** a real screenshot of an expanded card with actions on HyperOS 3; whether
  HyperOS adds a divider above the action row (`notification_divider_height_increased`
  26dp exists but has no code reference).

---

## 4. Q4 — Foreground-service notification

Facts established so far:

- Task Manager strings in FW-SYSUI (zh-CN): dialog title `fgs_manager_dialog_title`
  "运行中的应用" (en "Active apps"); footer `fgs_manager_footer_label` "# 个应用处于运行状态"
  (en "# apps are active"); stop button `fgs_manager_app_item_stop_button_label` "停止",
  after pressing "已停止"; `running_foreground_services_title` "在后台运行的应用"
  ("Apps running in background"); `running_foreground_services_msg`
  "点按即可详细了解电量和流量消耗情况". [HIGH for the strings] Layout
  `res/layout/fgs_manager_app_item.xml`: icon 40dp (marginEnd 12dp), app label 17sp bold
  MiSans, second line 15sp "MI Lan Pro", a red "停止" button 37dp high (text #fff22424,
  padding 20dp), 32dp below each row. [HIGH for the file]
- Xiaomi on a missing small icon (DMI-1582, updated 2024-09-23) [HIGH]:
  > 通知栏提示"某应用"正在运行，可能导致系统卡顿，降低待机时间，点按关闭。
  > 应用前台服务未设置SmallIcon。如果未设置SmallIcon，系统就会重新构建前台服务通知内容，提醒用户主动关闭该应用，从而防止应用常驻后台，影响性能。

  (gloss: the shade shows '"app" is running, may cause lag and reduce standby time, tap to
  close'; if a foreground service sets no small icon the system rebuilds the notification
  to urge the user to close the app.) The page's screenshot is
  `http://f1.market.xiaomi.com/download/MiPass/0f88270d7aeb243e7bd75467680320496e8048b16/…`
  (filename URL-encoded "xx正在允许，可能导致系统卡顿.png"). https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1582
- Xiaomi on deleting the channel of a running service (DMI-1643): crash
  `SecurityException: Not allowed to delete channel XXX with a foreground service`
  ("Google限制了存在前台服务时，不允许应用删除与前台服务绑定的channel"). [HIGH]
- Xiaomi on its process management (DMI-1607, updated 2024-09-25): kills are either
  user-triggered (一键清理, 上滑清理, 锁屏清理 …) or passive ("Power异常查杀 / 应用过度耗电 /
  AutoPowerKill", "Thermal异常查杀 / 应用使手机发热 / AutoThermalKill"); the reason is in
  `adb logcat -b events | grep am_kill`. Nothing in that page about notifications. [HIGH]
- Xiaomi on Powerkeeper (DMI-1628, 2022-12-07): "在没有不良系统健康行为的证据下，小米不会主动对这些应用做出限制"
  (Xiaomi does not restrict an app without evidence of unhealthy behaviour; restrictions
  are released locks and process kills, not notification removal). [HIGH, old]

Established so far for the rest of this question:

- **No extra label on the card that I can find.** FW-SYSUI contains no string for a
  chip or prefix that the system would add to an app's foreground-service notification;
  the only foreground-service strings are the Task Manager ones above and
  `fgs_dot_content_description` "新信息". The Settings strings "正在运行" belong to the
  running-services pages (`app_ops_running`, `runningservices_settings_title`
  "正在运行的服务"), not to notifications. The one documented case where the system writes
  its own text is the rebuilt notification of DMI-1582 (quoted above), shown only when the
  service posts **no small icon**. [MEDIUM — absence of evidence in resources; not
  confirmed on a device]
- **IMPORTANCE_MIN is allowed.** The collapsed/collapsed-state importance comes straight
  from the channel: FW-SVC `NotificationRecord.calculateInitialImportance()` returns
  `channel.getImportance()` for channel-based notifications (the flag-based promotion to
  HIGH applies only to pre-channel notifications, via `FLAG_HIGH_PRIORITY` 0x80); no rule
  bumps a foreground-service notification out of MIN. developer.android.com (D1 §3.2)
  describes MIN as "Makes no sound and doesn't appear in the status bar" while still
  listing it in the drawer. So the monitor's notification can sit on a MIN channel: present
  in the shade, no status-bar icon, no heads-up. [MEDIUM for the firmware code; HIGH for
  the AOSP behaviour]
- **Task Manager row**: "运行中的应用" dialog, one row per app — 40dp icon, app label 17sp
  bold, second line 15sp, red "停止" button; footer "# 个应用处于运行状态". The entry into it
  in the shade uses the AOSP text `running_foreground_services_title` "在后台运行的应用"
  / `running_foreground_services_msg` "点按即可详细了解电量和流量消耗情况". [HIGH for the
  files; MEDIUM that HyperOS 3 wires them exactly like AOSP]
- `com.miui.permcenter` background rules that can affect the monitor: DMI-1624 "手机将默认应用不可自启动"
  (apps cannot auto-start by default), DMI-1625 "该权限默认为拒绝的，即为应用默认不允许在后台弹出页面"
  (background activity starts are denied by default). Neither is about notifications.

Still open in this question: swipe-away on Android 14+ for `specialUse`, the Android 16
requirements for a `specialUse` service's notification (`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`,
stop action), and anything Xiaomi documents about kills for a non-compliant
foreground-service notification.

---

## 5. Q5 — Is an app with a running foreground service "后台" for the background-local-notification gate?

**Answer from the stock code of this image: the gate is not a blanket "background = denied"
rule, and an app that runs a foreground service passes it either way.** Three findings,
each from firmware code [MEDIUM — hand-decoded `dexdump -d` output; the class and method
names are verbatim].

**(a) The check, and its built-in exemptions.** `NotificationManagerService.enqueueNotificationInternal`
(FW-SVC) calls, before anything else:

```java
if (pkg != null && notification != null
        && NotificationManagerServiceStub.getInstance()
               .isDeniedLocalNotification(mAppOps, notification, callingUid, pkg)) {
    return false;
}
```

`NotificationManagerServiceImpl.isDeniedLocalNotification` (FW-MIUISVC) is:

```java
public boolean isDeniedLocalNotification(AppOpsManager appops, Notification notification,
        int callingUid, String callingPkg) {
    if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return false;   // 0x800
    if (!"com.xiaomi.xmsf".equals(callingPkg)
            && (notification.flags & Notification.FLAG_FOREGROUND_SERVICE) == 0) {   // 0x40
        if (appops.noteOpNoThrow(10033, callingUid, callingPkg) != AppOpsManager.MODE_ALLOWED) {
            Slog.i("NotificationManagerServiceImpl",
                   "MIUILOG- Permission Denied to post local notification for " + callingPkg);
            return true;
        }
    }
    return false;
}
```

So the notification that `startForeground()` posts (it carries
`FLAG_FOREGROUND_SERVICE`) is never subject to the gate; only other local notifications of
the same app are. `10033` is `com.miui.internal.os.MiuiHooks.OP_POST_LOCAL_NOTIFICATION`
(FW-MIUIFW).

**(b) What the mode of op 10033 is.** The default is MODE_ALLOWED: `android.app.AppOpsManagerInjector.opToDefaultMode`
(FW-MIUIFW) is a `packed-switch` with a single case, key 10019 → 1 (MODE_IGNORED); every
other MIUI op falls through to `const/4 0` = MODE_ALLOWED. The stored mode is written by the
security center, class `com.miui.permcenter.h` (log tag `"LocalNotificationMgr"`,
FW-SEC classes3.dex), reconstructed:

```java
static { f = Build.VERSION.SDK_INT >= 28 ? 4 : 3; }        // 4 = MODE_FOREGROUND

public void c() {   // "updateLocalNotificationList"
    if (Build.IS_INTERNATIONAL_BUILD) return;               // China ROM only
    list.clear();
    mode = SettingsCloudData.getInt(cr, "local_notification_mode", "mode", 0);
    List<String> data = (mode == 0) ? getCloudList("local_notification_blocks")
                   : (mode == 1) ? getCloudList("local_notification_exceptions") : null;
    if (data == null || data.isEmpty()) { mode = 0; list.clear();
        Log.e(TAG, "No notification cloud data! reset mode to 0 and clear list"); }
    else parse the JSON entries' "list" arrays into `list`;
    for (PackageInfo pi : allInstalledPackages) {
        if (appId(pi.applicationInfo.uid) < 10000) continue;        // system uids untouched
        if ((pi.applicationInfo.flags & FLAG_SYSTEM) != 0) continue; // system apps untouched
        int m = (mode == 0) ? (list.contains(pi.packageName) ? f : 0)
               : (mode == 1) ? (list.contains(pi.packageName) ? 0 : f)
               : 0;
        AppOpsManager.setMode(10033, pi.applicationInfo.uid, pi.packageName, m);
    }
}
// b(pkg) applies the same rule to one package (new install/update).
```

Reading: with the default cloud mode 0 (a **block list**) a third-party package that is
not on Xiaomi's cloud list gets MODE_ALLOWED and the gate never applies to it; listed
packages get MODE_FOREGROUND. Mode 1 would invert this (deny all except an exception
list), but the code resets to mode 0 whenever the cloud provides no data. The actual cloud
value on a given day is server-controlled and **could not be read** from the image.

**(c) What MODE_FOREGROUND means on HyperOS.** `AppOpsUidStateTrackerImpl.evalMode` /
`evalModeInternal` (FW-SVC): for a MODE_FOREGROUND op the result is MODE_ALLOWED when a
widget of the uid is visible, the uid is the pending top uid or is temp-allowlisted;
otherwise, for ops without a location/camera/microphone capability, allowed exactly when
`uidState <= AppOpsManager.resolveFirstUnrestrictedUidState(code)`. In this image that
method is simply `return 500;` (`UID_STATE_FOREGROUND`), with `UID_STATE_FOREGROUND_SERVICE`
= 400 and `UID_STATE_FOREGROUND_SERVICE_LOCATION` = 300 (FW-JAR field values). A uid whose
process is at the foreground-service level therefore evaluates to **MODE_ALLOWED**.
(AOSP16 does the same but with a per-op switch in `resolveFirstUnrestrictedUidState`;
Xiaomi replaced the switch by the constant 500.)

Summary for the design: on HyperOS 3 China as shipped in this image, (1) the FGS
notification itself cannot be blocked by this gate; (2) an ordinary sideloaded package is
not on the cloud block list, so its alert notifications are not gated either; (3) even if
it were listed, a running foreground service makes the uid "foreground" for the op. The
dev.mi.com wording (DMI-1626, updated 2026-03-20) is stricter than the code: "该权限默认拒绝，
即应用位于后台时默认不允许发送本地通知。针对特殊应用会提供白名单，例如音乐播放、日程提醒等。" (the
permission is denied by default, i.e. an app in the background may not post local
notifications by default; a white list exists for special apps such as music players and
calendar reminders). https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1626

Community reports (GitHub issues of FGS apps on HyperOS 2/3) that corroborate or
contradict this: **pending**.

---

## 6. Q6 — Small icon and app icon

### 6.1 The small icon on HyperOS 3 (3.0.7.0 template)

- **In the notification card it is not drawn.** Xiaomi's templates have no small-icon view
  (1.1); the left slot shows the launcher icon, or the large icon if the app set one
  (1.4). The small icon is only the last fallback if no app icon can be loaded, and it is
  still **mandatory** for a foreground-service notification: without it the system
  replaces the notification with the "正在运行…" warning of DMI-1582. [HIGH for the
  template; HIGH for DMI-1582]
- **In the status bar** it is drawn as a monochrome glyph. Stock dimensions (FW-SYSUI):
  `status_bar_icon_size` 13dp (also `status_bar_icon_size_sp` 13sp), `status_bar_icon_height`
  20dp, `status_bar_notification_icon_padding` 2.5dp, `status_bar_icons_padding_start`
  3dp, `status_bar_icons_padding_end` 4dp; framework-res: `status_bar_icon_size` 24dp
  (the view's box). On the K90 Pro Max the notification glyph measured 39 × 39 px = 13dp
  (D1 A2.2, real screenshots), after the clock, followed by "…" once several are pending.
  [HIGH for the resources; MEDIUM for the device]
- **Tint:** as in AOSP — `StatusBarIconView` applies one colour matrix to every icon, so
  the small icon must be a single-colour alpha mask; colours are lost (D1 §3.1). On the
  K90 Pro Max it renders black in the light theme and white in the dark theme (D1 A2.2
  crops). [HIGH for the mechanism]
- **User switches** that can remove it: Settings `title_show_notification_icon`
  "显示通知图标" and `title_show_notification_icon_count` "通知图标显示个数" — HyperOS lets
  the owner hide the notification icons or cap how many are shown. [HIGH for the strings;
  the default values could not be established]

### 6.2 App icon (the one in the card)

- Size in the card: a 32 × 32dp box; SystemUI applies no rounding of its own
  (`MiuiBaseNotifUtil.setViewRoundCorner(0f, …)`), so the shape is the launcher's icon
  shape — the squircle mask documented in D1 A1.6 for `MiuiHome`. [MEDIUM]
- Which asset: the launcher icon of the installed package (`AppIconsManager.getAppIconInner`),
  so an adaptive icon is rendered as the launcher would show it. [MEDIUM]

Still open in this question: the recommended adaptive-icon pixel sizes for this launcher
(Xiaomi's launcher icon specification DMI-1511 says "xxhdpi：≥ 130px", per D1 §2.4) and
whether the card crops or insets non-adaptive icons.

---

## Facts a UI can rely on

Compiled from sections 1 to 6. Every row applies to the HyperOS 3.0.7.0 China template (1.5), which
aconfig flags select on that image; dp on the K90 Pro Max at 480 dpi.

| Element | Value | Source |
|---|---|---|
| Template | Xiaomi's own (`miui_notification_template_*`), not Google's Android 16 redesign; no app-name row, no small-icon view, no accent line | FW-SYSUI, FW-JAR flags; 1.1, 1.5 |
| Card side margin, width | 14 dp each side; 372 dp on a 400 dp screen | FW-SYSUI; 1.2 |
| Card corner radius | 24 dp (not a pill) | FW-SYSUI; 1.2 |
| Card fill, stroke | #fafafa at 95 % (night #171717 at 90 %); stroke 0.36 dp #000 at 10 % | FW-SYSUI; 1.2, 1.3 |
| Card height | content-sized: about 62 dp for a title and one line, about 82 dp for a title and two lines; 106 dp is a maximum; one-line template 53.09 dp | 1.6 |
| Gap between cards | 7.27 dp (night 6.67 dp) | FW-SYSUI; 1.2 |
| App icon | 32 x 32 dp, 14 dp from the left edge, vertically centred; the launcher icon's own shape (squircle); no extra rounding or badge | 1.4, 6.2 |
| Text column | starts at 56 dp, 12 dp end margin, 10 dp top and bottom | FW-SYSUI; 1.1, 1.2 |
| Title | 15 sp, MiSans at the 450 cut, #000 at 90 % (night #fff at 90 %) | FW-SYSUI, FW-FRAME-SRC; 1.2, 1.3 |
| Text | 15 sp, MiSans at the 330 cut, #000 at 65 % (night #fff at 65 %); two lines collapsed, eight expanded | FW-SYSUI; 1.2 |
| Time | the clock time "HH:mm" for today's notifications, never "现在"; 13 sp, #000 at 30 %; at the right of the title line; hidden when the text has fewer than two lines, or with a progress bar, a right icon or a MIUI inline action | FW-JAR, FW-SYSUI; 1.7 |
| Action buttons | only on an expanded card; text pills of radius 20 dp, fill #000 at 8 % (night #fff at 10 %), 13 dp side and 8 dp top padding, 13 sp medium, #000 at 60 %; right-aligned at the bottom, 15 dp above the card edge, 10 dp apart; up to three | FW-SYSUI; 3 |
| Heads-up | the same card; top edge at status-bar height + 7.27 dp (about 55 dp on this phone); 14 dp side margins; radius 24 dp; shadow radius 60 dp offset 20 dp; collapsed content, so no action buttons | FW-SYSUI, AOSP16; 2.1, 2.3 |
| Heads-up lifetime | 5 s for an ordinary notification (60 s if flagged ongoing or insistent; no timer while expanded); swipe up dismisses and snoozes the package for 60 s; a downward swipe expands it in place; a tap opens the app | AOSP16, FW-SYSUI integers; 2.2, 2.3 |
| Heads-up setting | per app and per category "悬浮通知"; channel description "设备处于解锁状态时，在屏幕顶端以横幅形式显示通知"; needs IMPORTANCE_HIGH; only when unlocked and the screen is on | FW-SETTINGS, AOSP16; 2.4, 2.5 |
| New app | notifications are off until POST_NOTIFICATIONS is granted | DMI-1575; 2.4 |
| Small icon | not drawn in the card; 13 dp, monochrome, in the status bar after the clock; mandatory for a foreground service, or the system rebuilds the notification as a warning | FW-SYSUI, DMI-1582; 6.1 |
| Foreground-service notification | no system label added on the card; IMPORTANCE_MIN is allowed (in the shade, no status-bar icon, no heads-up); the Task Manager lists the app under "运行中的应用" with a "停止" button | FW-SVC, FW-SYSUI; 4 |
| Background local-notification gate | the service's own notification is exempt; an ordinary sideloaded package is not on the cloud block list; a process at the foreground-service level passes the gate | FW-SVC, FW-MIUISVC, FW-MIUIFW, FW-SEC; 5 |

## Could not verify

- A sharp screenshot of a real 3.0.7.0-era HyperOS 3 shade, to confirm the 24 dp radius and the colours on a panel (1.9). More important: a HyperOS 3 phone photographed in February 2026 shows Google's redesigned card, not Xiaomi's (1.5). Which template the owner's own phone draws depends on its build number, which was not read.
- Whether background blur is on by default (opaque card or blurred glass), and the drawable used for the dimmed lock-screen state (1.3, 1.9).
- Whether Xiaomi's heads-up delegate changes the 5 s auto-dismiss (2.2), and what AOSP's compiled-in "compact heads-up" changes visually on HyperOS (2.5).
- The default of the per-app "悬浮通知" switch once notifications are allowed, whether HyperOS 3 still filters "unimportant" notifications by default, and the defaults of "锁屏来通知时亮屏" and "通知亮屏识别人脸" (2.4, 2.5).
- A real screenshot of an expanded card with action buttons; whether the action label renders bold, as the layout attribute implies, and whether a divider sits above the action row (3).
- Whether the notification time appears on a card with a single line of text: one real screenshot showed a time where the code hides it (1.7).
- For Android 14 and 16: swipe-away of a `specialUse` foreground-service notification, the required content of such a notification (the special-use property, the stop action), and anything Xiaomi documents about killing an app for a non-compliant one (4).
- Community reports from foreground-service apps on HyperOS 2 and 3 that corroborate or contradict the reading of the background local-notification gate, and the cloud value of `local_notification_mode` on a given day (5).
- Recommended adaptive-icon pixel sizes for this launcher, and whether the card crops or insets a non-adaptive icon (6.2); whether HyperOS 3 wires the Task Manager entry exactly as AOSP does (4).
- Not reached at all: real-device rendering, dark-mode colours of the cards on a panel, lock-screen and always-on-display behaviour, and anything about the 超级岛 beyond what `2026-11-25-target-device-and-typography.md` already records.

## Physical-device follow-up, 2026-12-04

A separate fixture-only run on HyperOS `OS4.0.6.0.XPMCNXM`, Android 17,
observed the final integration build `4d79a5b501e854fd8e530e81c67059a9e8a2242d`.
The low-allowance heads-up arrived with its action already visible. The action
was on the left under the text; the HyperOS 3 prototype depicts it on the
right. Tapping the action opened the fake Reset confirmation. Earlier fixture
runs also opened the Monitor Page from the notification body. No live GLM
request or real Reset was made. The captured image and run details are in the
external implementation evidence at
`gqn-impl/shots/phone-2026-12-04/integrated-notification-headsup.png` and its
adjacent `README.md`; they are not part of this repository.

This observation establishes neither what a tap does to a collapsed
heads-up on this device nor the behaviour of other HyperOS versions. The
prototype's `prototype/ui` branch explicitly describes its tap-to-expand as
a stand-in for a downward swipe. The earlier `shots/t8/pairs/low15-light.png`
compared the prototype heads-up to an AOSP emulator notification shade, so it
is not a like-for-like HyperOS heads-up comparison. The existing phone image
does not supply the complete light, dark and 200% screenshot matrix.

The app uses the system notification template. Android's documented
[`addAction`](https://developer.android.com/reference/androidx/core/app/NotificationCompat.Builder#addAction(int,%20java.lang.CharSequence,%20android.app.PendingIntent))
parameters specify the icon, label and pending intent; no alignment control
for a standard action is documented there. Android describes action buttons
as system-rendered and its
[custom-layout guidance](https://developer.android.com/develop/ui/views/notifications/custom-notification)
retains system decorations for actions and disallows fully custom
notifications for apps targeting Android 12 or later. This app targets API
36. The observed action alignment is therefore a device/system rendering
difference, not evidence that the app can position the standard action.
