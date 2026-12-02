# Research: Apple HIG foundations for an iOS 26-style UI

Research ran 2026-11-25 and was written up 2026-11-26 (a quota interruption fell
between the two). Every claim carries a confidence tag: **[high]** an Apple
source states it directly; **[medium]** derived from an Apple source, or stated
by Apple for an adjacent platform/release; **[low]** measured or estimated.
Nothing is taken from memory or from non-Apple sources.

Source keys used in citations:
- `HIG/<page>` = https://developer.apple.com/design/human-interface-guidelines/<page>
- `W<session>` = https://developer.apple.com/videos/play/wwdc2025/<session>/ unless
  the year is shown (219 Meet Liquid Glass, 356 Get to know the new design system,
  284 UIKit app with the new design, 323 SwiftUI app with the new design, 256
  What's new in SwiftUI; 2023/10156 Explore SwiftUI animation, 2023/10158 Animate
  with springs, 2023/10194 Design dynamic Live Activities, 2023/10185 Update Live
  Activities with push, 2024/10145 Enhance your UI animations and transitions)
- `DOC/<path>` = https://developer.apple.com/documentation/<path>
- `ADR18` = Apple Design Resources, "Apple iOS UI.sketch" in the iOS 18 Sketch
  library, https://devimages-cdn.apple.com/design/resources/download/Apple-Sketch-Library-iOS-18.dmg
  (public CDN file, Last-Modified 2025-02-01)
- `WB` = Wayback snapshots of Apple's own HIG data JSON (URLs in section 2)

## Method (what worked)

- The HIG is JS-rendered, but two plain-HTTP routes work without a browser:
  (1) a markdown alternate at `<page>.md` (English only; the HTML advertises it
  as `<link rel="alternate" type="text/markdown">`); (2) the JSON behind the page
  at `https://developer.apple.com/tutorials/data/design/human-interface-guidelines/<page>.json`,
  with the Chinese edition under `.../tutorials/data/cn/design/...`. Figures live
  at `https://developer.apple.com/tutorials/images/com.apple.HIG/<file>`.
- Developer docs: DocC JSON at `https://developer.apple.com/tutorials/data/documentation/<path>.json`.
- WWDC transcripts are embedded in each session's HTML (`<section id="transcript-content">`).
- Apple Design Resources: the iOS 18 and iOS 17 Sketch libraries are direct CDN
  downloads without login. The iOS 26/27 UI kits exist only as Sketch cloud
  documents and Figma community files (both login-gated). https://developer.apple.com/design/resources/ [high]
- Wayback holds Apple's HIG JSON: pre-iOS-26 snapshots of 2025-05-20 (color) and
  2025-05-23 (typography), and post-iOS-26 ones of 2026-02-04 and 2026-11-10. [high]
- Caveat: the live HIG is already revised through WWDC26 (iOS 27). Pages with
  2026 change-log entries are layout (Sep 9), tab-bars, search-fields, searching,
  scroll-views, menus (Jun 8), sheets (Mar 24), live-activities and widgets
  (Oct 13), branding (Sep 9). Their text may contain iOS 27 edits that I could
  not separate out. [high for the dates; low for what changed]

## 1. Typography

Dynamic Type, iOS/iPadOS, content size "Large (default)" (HIG/typography) [high]:

| Style | Size pt | Weight | Leading pt | Line-height | Tracking (1/1000 em) | Tracking pt | Emphasized weight |
|---|---|---|---|---|---|---|---|
| Large Title | 34 | Regular | 41 | 1.206 | +12 | +0.40 | Bold |
| Title 1 | 28 | Regular | 34 | 1.214 | +14 | +0.38 | Bold |
| Title 2 | 22 | Regular | 28 | 1.273 | -12 | -0.26 | Bold |
| Title 3 | 20 | Regular | 25 | 1.250 | -23 | -0.45 | Semibold |
| Headline | 17 | Semibold | 22 | 1.294 | -26 | -0.43 | Semibold |
| Body | 17 | Regular | 22 | 1.294 | -26 | -0.43 | Semibold |
| Callout | 16 | Regular | 21 | 1.313 | -20 | -0.31 | Semibold |
| Subhead | 15 | Regular | 20 | 1.333 | -16 | -0.23 | Semibold |
| Footnote | 13 | Regular | 18 | 1.385 | -6 | -0.08 | Semibold |
| Caption 1 | 12 | Regular | 16 | 1.333 | 0 | 0 | Semibold |
| Caption 2 | 11 | Regular | 13 | 1.182 | +6 | +0.06 | Semibold |

Tracking is the HIG "SF Pro" table looked up at each style's size (HIG/typography "Tracking values") [high].
Line-height is my leading/size division. Apple publishes separate tracking
tables for SF Pro Rounded and New York, and none for any CJK font.

- **iOS default 17 pt, minimum 11 pt** for both custom and system fonts (HIG/typography, HIG/accessibility). [high]
- Other content sizes, same page: Body is 14/15/16/17/19/21/23 pt at xSmall…xxxLarge and 28/33/40/47/53 pt at AX1…AX5. [high]
- **What changed in iOS 26.** The size and leading columns are unchanged: the
  Wayback snapshot of 2025-05-23 and of 2026-11-10 are identical row for row,
  and the SF Pro tracking table is identical too; the only table change is the
  added "Emphasized weight" column (change log: December 16, 2025). ADR18's
  text styles carry the same size/leading (e.g. "Body/1 Default" 17 pt, leading 22). [high]
  What Apple says did change: "Typography has been refined to strengthen clarity
  and structure, now bolder and left-aligned to improve readability in key
  moments like alerts and onboarding." (W356) [high; no numbers given]
- Weights: "prefer Regular, Medium, Semibold, or Bold font weights, and avoid
  Ultralight, Thin, and Light font weights, which can be difficult to see,
  especially when text is small." Emphasized variants "can be medium, semibold,
  bold, or heavy." Hierarchy comes from "font weight, size, and color", with the
  relative hierarchy kept when text size changes. (HIG/typography) [high]
- **Numerals.** Apple's fonts page: "Numbers have proportional widths by default,
  so they feel harmonious and naturally spaced." https://developer.apple.com/fonts/ [high]
  API: `UIFont.monospacedDigitSystemFont(ofSize:weight:)` — "Returns the standard
  system font with all digits of consistent width… When displaying numerical
  data, you can use this method to retrieve a monospace font… each digit occupies
  the same amount of space, which makes it easier to read numbers that are
  stacked vertically." SwiftUI: `Font.monospacedDigit()` ("only affects numeric
  characters"). (DOC/uikit/uifont/monospaceddigitsystemfont(ofsize:weight:),
  DOC/swiftui/font/monospaceddigit()) [high]
- **Uppercase.** The HIG pages contain no uppercase rule. The Apple Style Guide
  defines two styles: sentence-style and title-style (capitalize first and last
  word, nouns, pronouns, verbs, adjectives, adverbs, conjunctions other than
  coordinating ones, prepositions of five letters or more).
  https://support.apple.com/guide/applestyleguide/c-apsgb744e4a3/web [high]
  iOS 26 list change: section headers "no longer render entirely in capital
  letters regardless of the capitalization you provide"; use title-style. (DOC/TechnologyOverviews/adopting-liquid-glass) [high]
- **Truncation.** "Keep text truncation to a minimum as font size increases";
  avoid it "in scrollable regions unless people can open a separate view"; at
  large sizes switch to a stacked layout and fewer columns; keep primary elements
  on top. In narrow tables a middle ellipsis "preserves both the beginning and
  the end of the content". (HIG/typography, HIG/lists-and-tables) [high]
  Leading: use loose leading for long passages, tight only in constrained rows,
  and never tight for three or more lines. [high]
- **Chinese.** The Chinese HIG edition gives the identical table (大标题, 标题 1–3,
  提要, 正文, 标注, 副标题, 脚注, 说明 1–2) and the same three tracking tables; it
  names no CJK font, and neither does the fonts page. [high] I found no
  Apple-published CJK size or tracking guidance. PingFang SC appears in an
  archived Apple Support list of macOS Monterey fonts with six weights
  (Ultralight, Thin, Light, Regular, Medium, Semibold) — macOS, not iOS, so its
  application to iOS is unconfirmed. https://support.apple.com/en-us/103203 [medium]

## 2. Color

Two palettes must be kept apart. The HIG table is now titled "System colors"
and keyed to SwiftUI APIs; ADR18 names the same RGB triples "System Colors/systemRed" etc., i.e. the UIKit values of that release.

Accent colors, current HIG = post-iOS 26 (HIG/color, change log June 9, 2025 "Updated system color values") [high]:

| Color | Light | Dark | Increased contrast light | Increased contrast dark |
|---|---|---|---|---|
| Red | #FF383C | #FF4245 | #E9152D | #FF6165 |
| Orange | #FF8D28 | #FF9230 | #C55300 | #FFA056 |
| Yellow | #FFCC00 | #FFD600 | #A16A00 | #FEDF43 |
| Green | #34C759 | #30D158 | #008932 | #4AD968 |
| Mint | #00C8B3 | #00DAC3 | #008575 | #54DFCB |
| Teal | #00C3D0 | #00D2E0 | #008198 | #3BDDEC |
| Cyan | #00C0E8 | #3CD3FE | #007EAE | #6DD9FF |
| Blue | #0088FF | #0091FF | #1E6EF4 | #5CB8FF |
| Indigo | #6155F5 | #6D7CFF | #564ADE | #A7AAFF |
| Purple | #CB30E0 | #DB34F2 | #B02FC2 | #EA8DFF |
| Pink | #FF2D55 | #FF375F | #E7124D | #FF8AC4 |
| Brown | #AC7F5E | #B78A66 | #956D51 | #DBA679 |

Grays are identical before and after iOS 26 (HIG/color, ADR18) [high]:

| Color | Light | Dark | Increased contrast light | Increased contrast dark |
|---|---|---|---|---|
| systemGray | #8E8E93 | #8E8E93 | #6C6C70 | #AEAEB2 |
| systemGray2 | #AEAEB2 | #636366 | #8E8E93 | #7C7C80 |
| systemGray3 | #C7C7CC | #48484A | #AEAEB2 | #545456 |
| systemGray4 | #D1D1D6 | #3A3A3C | #BCBCC0 | #444446 |
| systemGray5 | #E5E5EA | #2C2C2E | #D8D8DC | #363638 |
| systemGray6 | #F2F2F7 | #1C1C1E | #EBEBF0 | #242426 |

Pre-iOS-26 iOS values (WB 2025-05-20:
https://web.archive.org/web/20250520224213/https://developer.apple.com/tutorials/data/design/human-interface-guidelines/color.json;
identical in ADR18): Red #FF3B30/#FF453A (HC #D70015/#FF6961), Orange #FF9500/#FF9F0A,
Yellow #FFCC00/#FFD60A, Green #34C759/#30D158, Blue #007AFF/#0A84FF (HC #0040DD/#409CFF),
Pink #FF2D55/#FF375F, Teal #30B0C7/#40CBE0, Cyan #32ADE6/#64D2FF, Indigo #5856D6/#5E5CE6,
Purple #AF52DE/#BF5AF2, Brown #A2845E/#AC8E68. [high]

Semantic colors (ADR18; Apple publishes no numbers for these on the HIG) [high for iOS 18, unverified for iOS 26]:

| Role | Light | Dark base | Dark elevated |
|---|---|---|---|
| label | #000000 | #FFFFFF | #FFFFFF |
| secondaryLabel | #3C3C43 @ 60% | #EBEBF5 @ 60% | #EBEBF5 @ 60% |
| tertiaryLabel | #3C3C43 @ 30% | #EBEBF5 @ 30% | #EBEBF5 @ 30% |
| quaternaryLabel | #3C3C43 @ 18% | #EBEBF5 @ 18% (swatch says 16%) | same |
| systemBackground | #FFFFFF | #000000 | #1C1C1E |
| secondarySystemBackground | #F2F2F7 | #1C1C1E | #2C2C2E |
| tertiarySystemBackground | #FFFFFF | #2C2C2E | #3A3A3C |
| systemGroupedBackground | #F2F2F7 | #000000 | #1C1C1E |
| secondarySystemGroupedBackground | #FFFFFF | #1C1C1E | #2C2C2E |
| tertiarySystemGroupedBackground | #F2F2F7 | #2C2C2E | #3A3A3C |
| opaqueSeparator | #C6C6C8 | #38383A | #38383A |
| separator (translucent) | not in ADR18 | not in ADR18 | — |
| systemFill | #787880 @ 20% | #787880 @ 36% | #787880 @ 36% |
| secondarySystemFill | #787880 @ 16% | #787880 @ 32% | #787880 @ 32% |
| tertiarySystemFill | #767680 @ 12% (swatch #747480) | #767680 @ 24% | #767680 @ 24% |
| quaternarySystemFill | #747480 @ 8% | #747480 @ 18% | #747480 @ 18% |

HIG guidance (HIG/color) [high]:
- "Avoid using the same color to mean different things."
- "Avoid relying solely on color to differentiate between objects, indicate
  interactivity, or communicate essential information"; add "text labels or glyph shapes".
- "Consider how the colors you might use could be perceived in other countries and
  cultures. For example, red communicates danger in some cultures, but has positive
  connotations in other cultures." Apple's own figure shows Stocks drawing a
  rising line green in English and red in Chinese.
- "Avoid hard-coding system color values… Documented color values are for your
  reference during the app design process. The actual color values may fluctuate
  from release to release."
- Supply light, dark and increased-contrast variants for custom colors.
- Semantic roles Apple names: destructive button = system red, primary button =
  accent color (HIG/buttons); switch default = green (HIG/toggles); primary
  action "often as a blue checkmark" (W356). Apple gives no further red/orange/green meaning table.
- Liquid Glass color: "Apply color sparingly… reserve it for elements that truly
  benefit from emphasis, such as status indicators or primary actions. To
  emphasize primary actions, apply color to the background rather than to symbols
  or text… Refrain from adding color to the background of multiple controls."
  Prefer monochrome bars over colorful content. [high]
- "Decorate" wording: "Don't mistake delight for decoration" (HIG/design-principles);
  background color "when you have something to communicate, rather than as a solely
  visual flourish" (HIG/color, watchOS). [high]

WCAG 2 contrast, my computation (sRGB alpha compositing, relative luminance), light mode, colors from ADR18:

| Foreground | On white | On systemGroupedBackground #F2F2F7 | On secondarySystemGroupedBackground (= white in light) |
|---|---|---|---|
| label | 21.00 pass | 18.82 pass | 21.00 pass |
| secondaryLabel | 3.44 **fails 4.5:1**, passes 3:1 | 3.30 **fails 4.5:1**, passes 3:1 | 3.44 **fails 4.5:1**, passes 3:1 |
| tertiaryLabel | 1.73 **fails both** | 1.71 **fails both** | 1.73 **fails both** |
| quaternaryLabel | 1.37 **fails both** | 1.36 **fails both** | 1.37 **fails both** |

Apple's own thresholds: text up to 17 pt 4.5:1; 18 pt 3:1; bold 3:1 (HIG/accessibility).
It assigns tertiary labels to "unavailable item or behavior" and quaternary to
"watermark text" (HIG/labels). Accent colors as text on white fail 4.5:1 in both
palettes (iOS 26: red 3.57, blue 3.52, green 2.22, orange 2.31, yellow 1.51);
their increased-contrast variants reach 4.54–4.59 on white but 4.07–4.11 on
#F2F2F7. Dark mode: secondaryLabel passes (4.59–6.36), tertiary and quaternary fail.

## 3. Layout

- Safe area: "the area within a window that isn't covered on the edge by a
  hardware feature or another view within the window, like a toolbar, tab bar, or
  status bar." "Respecting the safe area is essential." (HIG/layout) [high]
- **Content margins: 16 pt at compact width, 20 pt at regular width.** ADR18
  symbols "x/Guides/Layout Guides/iPhone/Compact Width" (16×100 rectangles named
  "Layout Margin: Left/Right") and "…/Regular Width" (20×100). [high for iOS 18]
  No iOS 26 statement found; `systemMinimumLayoutMargins` docs give no number. [unverified]
- Readable width: the readable content guide "never extends beyond the view's
  layout margin guide" and its width "is equal to or less than the readable width
  defined for the current dynamic text size" (DOC/uikit/uiview/readablecontentguide). No pt value. [high]
- Layout by size class, not device or orientation (HIG/layout). [high]
- **Concentricity** (W356): "There's a quiet geometry to how our shapes fit
  together, driven by concentricity. By aligning radii and margins around a
  shared center, shapes can comfortably nest within each other." Three shape
  types: "fixed shapes have a constant corner radius. Capsules use a radius that's
  half the height of the container. And concentric shapes calculate their radius
  by subtracting padding from the parent's." [high]
  Docs: a corner is concentric when it "shares a common center with the containing
  shape's rounded corner radius" (DOC/swiftui/concentricrectangle). Toolbars: "standard
  buttons, text fields, headers, and footers have corner radii that are concentric
  with bar corners" (HIG/toolbars). [high]
- Controls versus content: "Instead of applying a solid or semi-opaque background
  color beneath controls, use a scroll edge effect to visually elevate controls
  above content." Extend full-screen backgrounds "underneath sidebars, toolbars, and tab bars." (HIG/layout) [high]
- **Tap targets**: iOS default control size 44×44 pt, minimum 28×28 pt; "a button
  needs a hit region of at least 44x44 pt"; about 12 pt of padding around bezelled
  elements and about 24 pt around the visible edges of bezel-less ones. (HIG/accessibility, HIG/buttons) [high]
- **Inset-grouped lists.** ADR18 (iOS 18, compact width): card inset 16 pt per
  side (370 pt wide on a 402 pt canvas), corner radius 10, row height 44; section
  top padding 6; header 20 tall with 2 above and 10 below; footer 12 tall with 10
  above and 15 below; header and footer text 13 pt Regular, leading 18, secondaryLabel
  color; a second "Plain" header at 15 pt Semibold. [high for iOS 18]
  iOS 26, Apple's words only: "lists, tables, and forms have a larger row height
  and padding. Sections have an increased corner radius to match the curvature of
  controls across the system"; headers become title-case (DOC/TechnologyOverviews/adopting-liquid-glass). [high; numbers unverified]
  HIG lists guidance is behavioral: succinct text, edit mode before selection,
  disclosure indicator for drill-down (HIG/lists-and-tables). [high]

## 4. Liquid Glass (iOS 26)

- Definition: "a dynamic material that unifies the design language across Apple
  platforms", presented as "rounded, floating forms" that "dynamically bends,
  shapes, and concentrates light in real time" (HIG/materials, W219). [high]
- Layer: "Liquid Glass forms a distinct functional layer for controls and
  navigation elements — like tab bars and sidebars — that floats above the
  content layer." (HIG/materials) [high]
- **Not for content**: "Don't use Liquid Glass in the content layer… including it
  in the content layer can result in unnecessary complexity and a confusing visual
  hierarchy. Instead, use standard materials for elements in the content layer,
  such as app backgrounds." Exception: sliders and toggles take glass while being
  manipulated. (HIG/materials) [high] W219: "making it [a table view] Liquid Glass
  would make it compete with other elements and muddy the hierarchy… always avoid
  glass on glass." Content already inside glass should use "fills, transparency,
  and vibrancy". [high]
- **Regular**: "blurs and adjusts the luminosity of background content to maintain
  legibility… Most system components use this variant." Use it when legibility
  could suffer or when there is "a significant amount of text, such as alerts,
  sidebars, or popovers". [high]
- **Clear**: "highly translucent… Use this variant for components that float
  above media backgrounds — such as photos and videos". "If the underlying content
  is bright, consider adding a dark dimming layer of 35% opacity" (the API doc's
  example uses `.black.opacity(0.3)`). "Only use clear Liquid Glass for components
  that appear over visually rich backgrounds." W219 adds a third condition, the
  content above must be "bold and bright", and "They should never be mixed." (HIG/materials, DOC/swiftui/glass/clear, W219) [high]
- "Use Liquid Glass effects sparingly… Limit these effects to the most important
  functional elements in your app." (HIG/materials) [high]
- **Scroll edge effects**: "work in concert with Liquid Glass… gently dissolves
  the content into the background"; styles soft (default on iOS) and hard ("pinned
  table headers"); "aren't decorative"; "Apply one scroll edge effect per view". (HIG/scroll-views, W219, W356) [high]
- Tinting: see section 2. Glass also adapts: small elements flip light/dark with
  the content behind them, larger ones (menus, sidebars) do not; larger glass is
  more opaque (W219, W284). [high]
- iOS 26 defaults: bars are "transparent by default" and custom bar backgrounds
  "interferes with the glass appearance"; bordered buttons are "capsule shape by
  default"; glass itself "is in a capsule shape" unless configured. (W284, W323) [high]
- Apple publishes no blur, opacity, highlight or shadow values for the material.

## 5. Components

**Tab bar (iOS 26).** "A tab bar floats above content at the bottom of the
screen" on a Liquid Glass background; "Use a tab bar to support navigation, not
to provide actions"; keep it visible; "Avoid overflow tabs" (a trailing More tab
appears when items do not fit); never disable or hide tabs; labels "single words
whenever possible"; "Prefer filled symbols or icons"; badge = "a red oval
containing white text and either a number or an exclamation point", reserved for
critical information. (HIG/tab-bars) [high] No numeric item limit for iOS is
stated on the HIG page or in the `UITabBar` docs; iPadOS custom tabs: "a default
list of five or fewer". [high for absence]
Minimize: opt-in, `.onScrollDown`; "The tab bar re-expands when scrolling in the
opposite direction"; a tap on a tab or scrolling to the top exits the minimized
state. An accessory (mini player) sits above the bar and "animates down to
display inline with the tab bar" when minimized. (W284, W323, HIG/tab-bars) [high]
Search: "A tab bar can include a dedicated search tab at the trailing end"; the
system "automatically separates the search tab from other tabs and places it at
the trailing end"; two styles, a standard tab (landing page) and a button
appearance (keyboard immediately); selecting it makes "a search field takes the
place of the tab bar". (HIG/tab-bars, HIG/search-fields, W323, DOC/TechnologyOverviews/adopting-liquid-glass) [high]
Bar buttons "use labelColor by default" in iOS 26; tint only "to communicate
information about the action". (W284) [high]
Measured from Apple's figure (536×580 px, the bottom half of the phone in the
companion 536×1162 figures, whose aspect ratio matches a 393×852 pt iPhone; 1.364 px per pt) [low, about ±3 pt]:

| Element | px | pt (approx.) |
|---|---|---|
| Tab bar capsule | 463 × 83 | 339 wide × 61 tall; 27 side and bottom margins |
| Accessory capsule | 463 × 65 | 339 × 48; 9.5 gap above the bar |
| Selected-tab pill | about 118 wide | about 86 wide |
| Icon + label block, unselected tab | 36–46 × 45–48 | 26–34 × 33–35 |
| Tab pitch (4 tabs) | 106–118 | 78–87 |
| Minimized: selected tab and search circles | 66 diameter | 48 diameter; 20.5 margins; 7–9 gaps |
| Minimized: inline accessory width | 326 | 239 |

iOS 18 baseline (ADR18): tab button 48×49, symbol 18 pt Medium, label 10 pt Medium. [high for iOS 18]

**Navigation bar / toolbar.** Large title "transitions to a standard title as
people begin scrolling the content, and transitions back to large when they
scroll to the top" (HIG/toolbars). iOS 26: "Large titles are now placed at the top
of the content scroll view, and scroll with the content underneath the bar"; new
subtitle APIs (W284). Title "under 15 characters"; "Don't title windows with
your app name" (HIG/toolbars). [high] Title menu: `titleMenuProvider` creates "a
context menu that appears when a person taps the title of the navigation item"
(DOC/uikit/uinavigationitem/titlemenuprovider, iOS 16+). [high] No source I read
describes a chevron or gives large-title metrics. Toolbar: image items share one
glass background, while text buttons, Done/Close and prominent buttons get their
own (W284); "aim for a maximum of three" groups; keep text-labelled actions
separate; one `.prominent` primary action on the trailing side (HIG/toolbars). [high]

**Lists.** See section 3. "In iOS and iPadOS, people must enter an edit mode
before they can select table items." (HIG/lists-and-tables) [high]

**Buttons.** Roles normal, primary, cancel, destructive; "Keep the number of
prominent buttons to one or two per view"; "Use style — not size — to visually
distinguish the preferred choice"; never make a destructive button primary
(HIG/buttons). iOS 26 styles `.glass` and `.glassProminent` beside bordered and
plain; "Control heights are updated for the new design" (W284, W323). [high] No default heights are published. [unverified]

**Toggles.** "Use the switch toggle style only in a list row"; "Outside of a list,
use a button that behaves like a toggle, not a switch"; default green, change
"only if necessary"; "Avoid relying solely on different colors to communicate
state." (HIG/toggles) [high] iOS 26: switch "Sizes are updated slightly" and the
thumb becomes glass while touched (W284). iOS 18: 51×31, thumb 31 (ADR18). [high]

**Segmented controls and pickers.** "Aim for no more than about five to seven
segments in a wide interface and no more than about five segments on iPhone";
text or images, not both; nouns with title-style capitalization; for switching
"completely separate sections of an app, use a tab bar instead." (HIG/segmented-controls) [high]
Pickers suit "medium-to-long lists"; compact date picker "when space is constrained" (HIG/pickers). [high]

**Progress indicators.** "All progress indicators are transient, appearing only
while an operation is ongoing"; prefer determinate; "Don't switch from the
circular style to the bar style"; keep them moving. (HIG/progress-indicators) [high]
Bar heights and colors are not published. iOS 18 library: spinner 30 and 22 pt. [unverified for iOS 26]

**Gauge.** SwiftUI: "A view that shows a value within a range", default style "a
linear, continuous bar with an indicator showing the current value"; styles
automatic, linear, linearCapacity, circular, accessoryLinear,
accessoryLinearCapacity, accessoryCircular, accessoryCircularCapacity.
(DOC/swiftui/gauge, DOC/swiftui/gaugestyle) [high] HIG: "a gauge can provide more
context about the range itself"; label the current value and both endpoints;
a gradient fill may express meaning (HIG/gauges). [high] Apple publishes no explicit
"when to prefer a gauge" sentence; the distinction in its wording is that a gauge
shows a standing value in a range, a progress indicator a transient operation. [medium]

**Sheets.** Detents: "large is the height of a fully expanded sheet and medium is
about half of the fully expanded height"; support medium "to allow progressive
disclosure"; "Include a grabber in a resizable sheet" (tap it to cycle detents);
support swipe to dismiss; "Display only one sheet at a time"; Cancel on the
leading edge, Done on the trailing; always pair Done with Cancel or Back. (HIG/sheets) [high]
iOS 26: "partial height sheets are inset by default with a Liquid Glass
background… the bottom edges pull in"; at full height the glass "becoming opaque
and anchoring to the edge of the screen" (W323); "Sheets feature an increased
corner radius, and half sheets are inset from the edge of the display" (DOC/TechnologyOverviews/adopting-liquid-glass). [high]
Measured in the HIG medium-detent figure: side and bottom inset 8 px (about 6 pt), top corner radius about 33 px (about 24 pt), sheet height 52% of the screen. [low]

**Menus.** iOS layouts: small (a row of four icon-only items above the list),
medium (a row of three icon-and-label items), large (plain list, the default).
"One level" of submenus, "more than about five items" in a submenu means a new
menu; icons "sparingly and with purpose", all or none in a group; ellipsis when
more input is needed. (HIG/menus) [high] iOS 26: a menu from a glass button
morphs out of the button; action sheets originate at the tapped item. (W284, W356) [high]

**Settings pattern.** The HIG page has no layout spec. Its rules: "Minimize the
number of settings you offer"; "Put general, infrequently-changed settings in your
custom settings area"; "prefer letting people modify task-specific options without
going to your settings area"; "Respect people's systemwide settings and avoid
including redundant versions"; aim for defaults that suit most people. (HIG/settings) [high]
The grouped-list look is implied by "Adopt forms to take advantage of layout metrics" (DOC/TechnologyOverviews/adopting-liquid-glass). [medium]

**Charting data.** "In general, prefer using common chart types"; "Keep a chart
simple, letting people choose when they want additional details"; "Aid
comprehension by adding descriptive text to the chart"; a fixed axis range when
the bounds are meaningful ("a battery's current charge… 0%… 100%"); "Prefer
familiar sequences of values in the tick and grid-line labels"; "Avoid relying
solely on color to differentiate"; separate contiguous color areas; "don't
require interaction to reveal critical information"; align the chart with
surrounding views; keep "the data itself… most prominent"; provide accessibility
labels and Audio Graphs. (HIG/charting-data, HIG/charts) [high]

**Live Activities.** Required presentations: compact, minimal, expanded, Lock
Screen; for activities "that don't exceed eight hours"; "Use large, heavier-weight
text — a medium weight or higher"; Lock Screen margin 14 pt; animations have "a
maximum duration of two seconds"; "Update a Live Activity only when new content is
available"; "Alert people only for essential updates"; ended activities stay "up
to four hours", "15 to 30 minutes is adequate" as a custom dismissal time.
(HIG/live-activities) [high] Compact = leading and trailing elements either side
of the camera that should read as one piece; minimal = up to three tiny views;
expanded and Lock Screen keep the same relative placement. [high]
Sizes (HIG/live-activities): 393×852 phones: compact 52.33×36.67, minimal
36.67–45×36.67, expanded and Lock Screen 371×84–160; 430×932 phones: compact
62.33×36.67, expanded 408×84–160. [high] The 28×28 "limited width" column was
added October 13, 2026, after iOS 26. [high] Push budget for high-priority updates
is "depending on the device condition" with no number given (2023/10185). [high]

**Notifications.** Interruption levels for non-communication notifications:
passive, active (default), time sensitive, critical. Only time sensitive and
critical override scheduled delivery and break through Focus; only critical also
overrides the Ring/Silent switch and needs an entitlement. Time sensitive is for
events "happening now or will happen within an hour". "Build trust by accurately
representing the urgency". (HIG/managing-notifications) [high]
Title in title-style capitalization with no ending punctuation; body "complete
sentences, sentence case"; up to four action buttons; "Avoid sending multiple
notifications for the same thing"; "Use an alert — not a notification — to display
an error message"; "Don't use a badge to convey numeric information that isn't
related to notifications". (HIG/notifications) [high] Alert = title, optional text,
"up to three buttons"; use an action sheet, not an alert, for choices tied to an
intentional action (HIG/alerts). [high]

## 6. Motion

- HIG: "Add motion purposefully"; "Make motion optional"; "Strive for realistic
  feedback motion that follows people's gestures"; "Aim for brevity and precision
  in feedback animations"; "In apps, generally avoid adding motion to UI
  interactions that occur frequently"; "Let people cancel motion." (HIG/motion) [high]
- Spring presets, Apple-published (DOC/swiftui/animation/…) [high]:

| Preset | Parameters |
|---|---|
| `default` (bare `withAnimation`, iOS 17+) | response 0.55, dampingFraction 1.0, blendDuration 0 |
| `.smooth` | duration 0.5, bounce 0 |
| `.snappy` | duration 0.5, base bounce 0.15 |
| `.bouncy` | duration 0.5, base bounce 0.3 |
| `.spring(response:dampingFraction:)` defaults | response 0.5, dampingFraction 0.825 |
| `.interactiveSpring` | duration 0.15, extraBounce 0, blendDuration 0.25 |

  Bounce range -1.0 to 1.0; 0 is "a critically damped spring", 1.0 "undamped
  oscillation". Guidance: bounce 0 "when you're not sure"; about 15% "doesn't feel
  very bouncy"; 30% is noticeable; avoid "higher than around 0.4". Springs preserve
  velocity across interruptions. (2023/10158) [high]
- Tabs and pages: iOS 26 makes "the standard navigation slide transition"
  interruptible, with back-swipe anywhere in the content (W284). Controls morph:
  "the controls continually shape shift" between sections and "the bubble simply
  pops open" for menus; glass "materialize[s] in and out by gradually modulating
  the light bending and lensing" instead of fading (W219). [high]
- Sheets: a sheet can morph out of the toolbar button that presents it via the
  zoom transition (W284, W323); a modal sheet is paired with a dimming layer (W356). [high]
- Changing values: "Use the numeric content transition to count up or down
  important numbers" and the content-replace transition for text (2023/10194). [high]
- Reduce Motion behavior: see section 7.

## 7. Accessibility (numbers Apple states)

- Contrast: 4.5:1 up to 17 pt (all weights), 3:1 at 18 pt, 3:1 bold (HIG/accessibility). [high]
- Control size 44×44 pt default, 28×28 pt minimum; padding about 12 pt and 24 pt (HIG/accessibility). [high]
- Text: let people enlarge text "by at least 200 percent"; layout must adapt to
  every Dynamic Type size (HIG/accessibility). [high]
- "Convey information with more than color alone"; color-blind users struggle
  "with pairings such as red-green and blue-orange" (HIG/accessibility). [high] The
  HIG never names the setting "Differentiate Without Color"; its API doc says UI
  "should not convey information using color alone and instead should use shapes
  or glyphs" (DOC/swiftui/environmentvalues/accessibilitydifferentiatewithoutcolor). [high]
- Increase Contrast: provide "a higher contrast color scheme when the system
  setting Increase Contrast is turned on" if defaults fall short (HIG/accessibility);
  on Liquid Glass it "makes elements predominantly black or white and highlights
  them with a contrasting border" (W219). [high]
- Reduce Transparency: backgrounds "should not be semi-transparent; they should be
  opaque" (DOC/swiftui/environmentvalues/accessibilityreducetransparency); on
  Liquid Glass it "makes Liquid Glass frostier and obscures more of the content
  behind it" (W219). [high]
- Reduce Motion: "UI should avoid large animations, especially those that simulate
  the third dimension" (DOC/swiftui/environmentvalues/accessibilityreducemotion);
  on Liquid Glass it "decreases the intensity of some effects and disables any
  elastic properties" (W219). App-side: tighten springs, track gestures, replace
  x/y/z transitions with fades, avoid animating depth and blur (HIG/accessibility). [high]
- Liquid Glass: these adaptations arrive "automatically whenever you use the new
  material" (W219). [high]

## 8. Dark mode

- "Avoid offering an app-specific appearance setting"; test both modes plus
  Increase Contrast and Reduce Transparency, separately and together (HIG/dark-mode). [high]
- "The color palette in Dark Mode includes dimmer background colors and brighter
  foreground colors… they aren't necessarily inversions of their light counterparts." [high]
- "Aim for sufficient color contrast in all appearances… At a minimum… no lower
  than 4.5:1. For custom foreground and background colors, strive for… 7:1." [high]
- "Prefer the system background colors… the background color automatically changes
  from base to elevated when an interface is in the foreground, such as a popover
  or modal sheet." [high]
- Roles that swap (ADR18, confirmed unchanged in KIT26): label black to white;
  secondary/tertiary/quaternary labels switch base from #3C3C43 to #EBEBF5 at the
  same alphas; opaque separator #C6C6C8 to #38383A, translucent separator 12%
  black to 12% white; system backgrounds white/#F2F2F7/white to dark base
  #000000/#1C1C1E/#2C2C2E and dark elevated #1C1C1E/#2C2C2E/#3A3A3C; grouped
  background #F2F2F7 with white cards to #000000 with #1C1C1E cards; systemGray2–6
  invert direction (light #AEAEB2–#F2F2F7, dark #636366–#1C1C1E) while systemGray
  stays #8E8E93; accent colors get brighter; fills keep their hue with higher alpha. [high for iOS 18]
- For a grouped-list screen this means: page = systemGroupedBackground, cards =
  secondarySystemGroupedBackground, and a sheet automatically uses the elevated set. [medium, derived]

## Downloaded reference files

All under `C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\hig\`
(treated as untrusted data; nothing there was executed):
- `images\` (30 HIG figures): `tab-bar-with-accessory-expanded~dark@2x.png`,
  `tab-bar-with-accessory-collapsed~dark@2x.png`, `tab-bar-landscape~dark@2x.png`,
  `tab-bar-badges-iphone@2x.png`, `materials-ios-liquid-glass-over-dark@2x.png`,
  `materials-ios-liquid-glass-over-light@2x.png`, `materials-ios-liquid-glass-clear@2x.png`,
  `color-context-light-mode@2x.png`, `color-context-light-mode-high-contrast@2x.png`,
  `color-context-dark-mode@2x.png`, `color-inclusive-color-charts-chinese@2x.png`,
  `color-inclusive-color-charts-english@2x.png`, `colors-liquid-glass-usage-correct@2x.png`,
  `colors-liquid-glass-usage-incorrect@2x.png`, `sheets-medium-detent~dark@2x.png`,
  `sheets-large-detent~dark@2x.png`, `alert-ios~dark@2x.png`,
  `toggles-ios-default-color~dark@2x.png`, `typography-text-hierarchy-levels@2x.png`,
  `base-with-four-semantic-colors@2x.png`, `elevated-with-four-semantic-colors@2x.png`,
  `light-with-four-semantic-colors@2x.png`, `buttons-roles-alert~dark@2x.png`,
  `small-medium-large-menu-layouts@2x.png`, `charts-fixed-range-axis@2x.png`,
  `layout-background-extention-view~dark@2x.png`, `type-compact~dark@2x.png`,
  `type-minimal@2x.png`, `type-expanded~dark@2x.png`, `live-activity-lock-screen~dark@2x.png`
- `adr\Apple-Sketch-Library-iOS-18.dmg`, `adr\ios18-extract\…\Apple iOS UI.sketch`,
  `adr\ios18-sketch\` (unpacked), `adr\ios18-styles-dump.txt` (all 60 swatches,
  106 layer styles, 816 text styles), `adr\ios18-symbols-index.txt` (2,420 symbols)
- `pages\` (66 HIG pages as markdown), `docc\` (DocC JSON), `wwdc\` (session HTML
  and transcripts), `cjk\` (Chinese HIG JSON), `wayback\` (4 HIG snapshots)

## Design tokens (CSS)

```css
:root {
  /* Semantic colors: ADR18, iOS 18 values (see section 2 table). */
  --label: #000000;
  --label-2: rgba(60, 60, 67, 0.60);      /* secondaryLabel */
  --label-3: rgba(60, 60, 67, 0.30);      /* tertiaryLabel */
  --label-4: rgba(60, 60, 67, 0.18);      /* quaternaryLabel */
  --bg: #FFFFFF;                          /* systemBackground */
  --bg-2: #F2F2F7;                        /* secondarySystemBackground */
  --bg-3: #FFFFFF;                        /* tertiarySystemBackground */
  --bg-grouped: #F2F2F7;                  /* systemGroupedBackground */
  --bg-grouped-2: #FFFFFF;                /* secondarySystemGroupedBackground (card) */
  --bg-grouped-3: #F2F2F7;                /* tertiarySystemGroupedBackground */
  --separator-opaque: #C6C6C8;
  --fill: rgba(120, 120, 128, 0.20);      /* systemFill */
  --fill-2: rgba(120, 120, 128, 0.16);
  --fill-3: rgba(118, 118, 128, 0.12);
  --fill-4: rgba(116, 116, 128, 0.08);
  /* Accents: HIG/color table as revised 2025-06-09 (iOS 26). */
  --tint: #0088FF;   /* "Blue"; pre-iOS-26 UIKit systemBlue was #007AFF */
  --red: #FF383C; --orange: #FF8D28; --yellow: #FFCC00; --green: #34C759;
  --gray: #8E8E93; --gray-2: #AEAEB2; --gray-3: #C7C7CC;
  --gray-4: #D1D1D6; --gray-5: #E5E5EA; --gray-6: #F2F2F7;

  /* Type scale: HIG/typography, "Large (default)" + SF Pro tracking. */
  --fs-large-title: 34px; --lh-large-title: 1.206; --ls-large-title: 0.012em;  /* 400 */
  --fs-title-1: 28px;    --lh-title-1: 1.214;    --ls-title-1: 0.014em;       /* 400 */
  --fs-title-2: 22px;    --lh-title-2: 1.273;    --ls-title-2: -0.012em;      /* 400 */
  --fs-title-3: 20px;    --lh-title-3: 1.250;    --ls-title-3: -0.023em;      /* 400 */
  --fs-headline: 17px;   --lh-headline: 1.294;   --ls-headline: -0.026em;     /* 600 */
  --fs-body: 17px;       --lh-body: 1.294;       --ls-body: -0.026em;         /* 400 */
  --fs-callout: 16px;    --lh-callout: 1.313;    --ls-callout: -0.020em;      /* 400 */
  --fs-subhead: 15px;    --lh-subhead: 1.333;    --ls-subhead: -0.016em;      /* 400 */
  --fs-footnote: 13px;   --lh-footnote: 1.385;   --ls-footnote: -0.006em;     /* 400 */
  --fs-caption-1: 12px;  --lh-caption-1: 1.333;  --ls-caption-1: 0;           /* 400 */
  --fs-caption-2: 11px;  --lh-caption-2: 1.182;  --ls-caption-2: 0.006em;     /* 400 */
  /* Weights named by Apple: Regular, Medium, Semibold, Bold. */

  /* Spacing, radii, targets. */
  --layout-margin: 16px;      /* compact width; 20px at regular width (ADR18) */
  --tap-min: 44px;            /* default control size (HIG/accessibility) */
  --tap-floor: 28px;          /* absolute minimum (HIG/accessibility) */
  --pad-bezel: 12px;          /* around bezelled controls (HIG/accessibility) */
  --pad-plain: 24px;          /* around bezel-less controls (HIG/accessibility) */
  --live-activity-margin: 14px;
  --radius-card: 10px;        /* inset-grouped card, iOS 18 (ADR18); iOS 26 is larger, unnumbered */
  --radius-capsule: 999px;    /* radius = half the height (W356) */
  --sheet-inset: 6px;         /* iOS 26 half sheet, measured, low confidence */
  --tabbar-height: 61px;      /* iOS 26, measured, low confidence */
  --tabbar-margin: 27px;      /* iOS 26, measured, low confidence */
  --tabbar-minimized-dot: 48px;
  --switch: 51px x 31px;      /* iOS 18 (ADR18) */

  /* Motion: SwiftUI spring presets (section 6). */
  --spring-smooth: 0.5s bounce 0;  --spring-snappy: 0.5s bounce 0.15;
  --spring-bouncy: 0.5s bounce 0.3; --spring-interactive: 0.15s;
}

@media (prefers-color-scheme: dark) {
  :root {
    --label: #FFFFFF;
    --label-2: rgba(235, 235, 245, 0.60);
    --label-3: rgba(235, 235, 245, 0.30);
    --label-4: rgba(235, 235, 245, 0.18);
    --bg: #000000; --bg-2: #1C1C1E; --bg-3: #2C2C2E;           /* base */
    --bg-elevated: #1C1C1E; --bg-elevated-2: #2C2C2E; --bg-elevated-3: #3A3A3C;
    --bg-grouped: #000000; --bg-grouped-2: #1C1C1E; --bg-grouped-3: #2C2C2E;
    --separator-opaque: #38383A;
    --fill: rgba(120, 120, 128, 0.36); --fill-2: rgba(120, 120, 128, 0.32);
    --fill-3: rgba(118, 118, 128, 0.24); --fill-4: rgba(116, 116, 128, 0.18);
    --tint: #0091FF; --red: #FF4245; --orange: #FF9230; --yellow: #FFD600; --green: #30D158;
    --gray-2: #636366; --gray-3: #48484A; --gray-4: #3A3A3C; --gray-5: #2C2C2E; --gray-6: #1C1C1E;
  }
}

@media (prefers-contrast: more) {
  :root {
    --tint: #1E6EF4; --red: #E9152D; --orange: #C55300; --yellow: #A16A00; --green: #008932;
    --gray: #6C6C70; --gray-2: #8E8E93; --gray-3: #AEAEB2; --gray-4: #BCBCC0; --gray-5: #D8D8DC; --gray-6: #EBEBF0;
    /* Apple publishes no increased-contrast values for labels, backgrounds or fills. */
  }
  @media (prefers-color-scheme: dark) {
    :root {
      --tint: #5CB8FF; --red: #FF6165; --orange: #FFA056; --yellow: #FEDF43; --green: #4AD968;
      --gray: #AEAEB2; --gray-2: #7C7C80; --gray-3: #545456; --gray-4: #444446; --gray-5: #363638; --gray-6: #242426;
    }
  }
}

.numeral { font-variant-numeric: tabular-nums; }  /* monospacedDigit(): stacked or changing numbers */
```

Not expressible as fixed values from Apple sources: Liquid Glass blur, opacity,
highlight and shadow; iOS 26 card radius, row height and header sizes; bar and
button heights; transition durations.

## Could not verify

1. UIKit accent colors (`systemRed`, `systemOrange`, `systemYellow`, `systemGreen`, `systemBlue`, …) for iOS 26 itself. The iOS 26/27 UI kits are login-gated; only pre-iOS-26 values (ADR18, Wayback) and the HIG's post-iOS-26 table exist.
2. Whether label, background, fill and separator values changed in iOS 26. All are from the iOS 18 library.
3. The translucent `separator` color and `placeholderText` (absent from ADR18 and the HIG).
4. Increased-contrast variants for labels, backgrounds, fills and separators (never published).
5. The app default tint color (UIKit `tintColor` docs state no default).
6. iOS 26 tab bar metrics as published numbers, and any iOS tab-item maximum; my figures are measured from an HIG illustration.
7. Whether iOS 26 changed the 16 pt / 20 pt layout margins, and the readable-width value in points.
8. iOS 26 inset-grouped numbers: row height, padding, card corner radius, header/footer size and padding, separator inset and style.
9. Navigation bar large-title metrics, and the look of the title-menu chevron.
10. iOS 26 default button heights (50/44 pt), switch size, segmented control and picker sizes, progress bar heights and colors.
11. Liquid Glass rendering parameters (blur, opacity, highlights, shadows, scroll-edge gradient) and the "preferred look" setting values.
12. The bounce/duration to mass/stiffness/damping conversion equations (shown only on a slide) and system transition durations in milliseconds.
13. CJK: Apple's iOS documentation naming the Simplified Chinese system font, and any CJK size, leading or tracking guidance.
14. Live Activity update budgets (Apple gives none).
15. How system components render under Differentiate Without Color (only the API definition found).
16. Notification grouping/stacking guidance and alert anatomy metrics (HIG gives images only).
17. A structural spec for the Settings pattern (the HIG page has none).
18. What the post-iOS-26 HIG edits (2026 change-log entries) altered.
19. Pages downloaded but not read in detail: pull-down buttons, pop-up buttons, context menus, widgets, controls, onboarding, loading, going full screen, status bars, SF Symbols, writing, inclusion, privacy, branding.
20. Typography before iOS 18 (the iOS 17 library is downloadable but was not extracted).
21. Whether the Wayback Machine holds an iOS 26 UI kit; the archive went offline before the listing completed.
22. Chinese-edition HIG pages other than typography.

## Checkpoint (written 2026-11-26 after a quota interruption)

This section records results obtained after the draft above was written. Where
it conflicts with the draft, **this section wins**. Source: `KIT26` = Apple's own
Sketch document "Apple iOS 26 UI Kit", public share https://www.sketch.com/s/f63aa308-1f82-498c-8019-530f3b846db9
(public access level VIEW, inspect enabled, created 2025-06-09). Latest version
`YkAz3v`, created 2026-04-03, kit version 26.3.3: 33 pages, 1,477 frames, 1,462
symbols, 111 color variables, 105 text styles, 20 layer styles, 122,587,803 bytes.
The whole file was downloaded without login (document `downloadAvailable: true`)
and its Design-Token export (DTCG 2025.10) pulled through Sketch's public GraphQL
API (`getShareDesignTokenExport`). Local copies are listed under "Downloaded
reference files". [high for everything attributed to KIT26]

### C1. Corrections to the draft

- Section 8 contained a garbled row. Correct statement: system backgrounds go
  light #FFFFFF/#F2F2F7/#FFFFFF to dark base #000000/#1C1C1E/#2C2C2E and dark
  elevated #1C1C1E/#2C2C2E/#3A3A3C.
- The draft says Apple publishes no glass parameters and no iOS 26 numbers for
  labels, separators or materials. KIT26 publishes all of them (C2–C4).
- The draft's tab bar figures measured from an HIG illustration (339 × 61 pt,
  27 pt margins) are superseded by KIT26's real geometry (C5): capsule 62 pt
  tall, inset 21 pt left/right/bottom on a 402 pt wide phone.
- Draft "Could not verify" items 1–4, 6, 8 (tab part), 11 (partly) are now resolved
  by KIT26. The list is re-issued at the end of this report.

### C2. KIT26 color variables (DTCG export)

| Group | Values |
|---|---|
| Accents Light | Red #FF383C, Orange #FF8D28, Yellow #FFCC00, Green #34C759, Mint #00C8B3, Teal #00C3D0, Cyan #00C0E8, Blue #0088FF, Indigo #6155F5, Purple #CB30E0, Pink #FF2D55, Brown #AC7F5E |
| Accents Dark | Red #FF4245, Orange #FF9230, Yellow #FFD600, Green #30D158, Mint #00DAC3, Teal #00D2E0, Cyan #3CD3FE, Blue #0091FF, Indigo #6D7CFF, Purple #DB34F2, Pink #FF375F, Brown #B78A66 |
| Backgrounds Light / Dark base / Dark elevated | Primary #FFFFFF / #000000 / #1C1C1E; Secondary #F2F2F7 / #1C1C1E / #2C2C2E; Tertiary #FFFFFF / #2C2C2E / #3A3A3C |
| Backgrounds Grouped Light / Dark base / Dark elevated | Primary #F2F2F7 / #000000 / #1C1C1E; Secondary #FFFFFF / #1C1C1E / #2C2C2E; Tertiary #F2F2F7 / #2C2C2E / #3A3A3C |
| Fills Light | Primary #787878 @ 0.20; Secondary #787880 @ 0.16; Tertiary #767680 @ 0.12; Quaternary #747480 @ 0.08 |
| Fills Dark | Primary #787880 @ 0.36; Secondary #787880 @ 0.32; Tertiary #767680 @ 0.24; Quaternary #767680 @ 0.18 |
| Fills, vibrant Light | Primary #CCCCCC; Secondary #E0E0E0; Tertiary #EDEDED |
| Fills, vibrant Dark | Primary #333333; Secondary #1F1F1F; Tertiary #121212 |
| Grays | identical to the HIG table in section 2 |
| Labels Light | Primary #000000; Secondary #3C3C43 @ 0.60; Tertiary #3C3C43 @ 0.30; Quaternary #3C3C43 @ 0.18 |
| Labels Dark | Primary #FFFFFF; Secondary #EBEBF5 @ 0.60; Tertiary #EBEBF5 @ 0.30; Quaternary #EBEBF5 @ **0.16** |
| Labels, vibrant Light | Primary #000000; Secondary #999999; Tertiary #BFBFBF; Quaternary #D9D9D9 |
| Labels, vibrant Dark | Primary #FFFFFF; Secondary #999999; Tertiary #404040; Quaternary #262626 |
| Separators | Light non-opaque **#000000 @ 0.12**; Dark non-opaque **#FFFFFF @ 0.12**; opaque #C6C6C8 / #38383A; vibrant #E6E6E6 / #1A1A1A |
| Materials Light | Thick white @ 0.34 (+ white @ 0.84); Regular white @ 0.25 (+ white @ 0.60); Thin white @ 0.05 (+ white @ 0.40); Ultrathin white @ 0.07 (+ white @ 0.03) |
| Materials Dark | Thick black @ 0.60; Regular black @ 0.41; Thin black @ 0.26; Ultrathin black @ 0 |

- Accents match the post-iOS-26 HIG table exactly; labels, backgrounds and grays
  match the iOS 18 library. Changes versus iOS 18 that I can see: dark
  quaternaryLabel 0.18 to 0.16; dark quaternaryFill base #747480 to #767680;
  light primaryFill written #787878 instead of #787880.
- KIT26 has no increased-contrast variants; those exist only in the HIG table.
- The translucent `separator` color, missing from every earlier source, is now
  known: 12% black in light, 12% white in dark.

### C3. KIT26 Liquid Glass styles (design-tool layer styles, Sketch "fills" and "shadows")

These are the static layer styles Apple ships for design tools; the real material
is dynamic. The export does not say which shadows are inner, nor fill blend modes.
A second fill line "#FAFAFA" follows some entries; it is an overlay whose blend
mode the export drops.

| Style | Fill | Shadows (blur, color, offset x/y, spread) |
|---|---|---|
| Light / Regular - Small | white @ 0.40 | (1, #000 @ 0.2, 0/0, +1); (0.25, #4D4D4D, -2/-2, -2); (0.25, #4D4D4D, 2/2, -2); (0.25, #FFF @ 0.7, 2/2, -2) |
| Light / Regular - Medium | white @ 0.70 | (40, #000 @ 0.12, 0/8, 0); (8, #000 @ 0.2, 0/0, +1); (2, #1A1A1A, -1/-1, 0); (2, #1A1A1A, 1/1, 0); (0.25, #FFF @ 0.7, 2/2, -1.5); (2, #000 @ 0.1, 0/0, 0) |
| Light / Regular - Large | white @ 0.70 | same as Medium |
| Light / Dock | white @ 0.20 | (1, #000 @ 0.2, 0/0, +1); (0.25, #4D4D4D, -1/-1, 0); (0.25, #4D4D4D, 1/1, 0); (0.25, #FFF @ 0.7, 2/2, -1.5); (25, #000 @ 0.16, 0/2, 0); (2, #000 @ 0.1, 0/0, 0) |
| Light / Regular - Small - Tinted | white @ 0.40 | (1, #000 @ 0.1, 0/0, +1); (0.25, #4D4D4D, -1/-1, -0.25); (0.25, #262626, -1/-1, -0.25); (0.25, #4D4D4D, 1/1, -0.25); (0.25, #262626, 1/1, -0.25) |
| Dark / Regular - Small | black @ 0.40 | (1, #000 @ 0.1, 0/0, +1); (0.25, #4D4D4D, -2/-2, -2); (0.25, #262626, -1/-1, -0.25); (0.25, #4D4D4D, 2/2, -2); (0.25, #262626, 1/1, -0.25) |
| Dark / Regular - Medium | black @ 0.40 | (40, #000 @ 0.16, 0/8, 0); (2, #000 @ 0.1, 0/0, 0); (8, #000 @ 0.1, 0/0, 0); (0.25, #4D4D4D, -1.5/-1.5, -1.25); (0.25, #1A1A1A, -1.5/-1.5, 0); (0.25, #4D4D4D, 1.5/1.5, -1.25); (0.25, #1A1A1A, 1/1, 0) |
| Dark / Regular - Large | black @ 0.40 | same as Medium |
| Dark / Dock | black @ 0.10 | (25, #000 @ 0.16, 0/2, 0); (2, #000 @ 0.1, 0/0, 0); (1, #000 @ 0.1, 0/0, +1); (0.25, #999999, -1.5/-1.5, -1.25); (0.25, #333333, -1.5/-1.5, 0); (0.25, #999999, 1.5/1.5, -1.25); (0.25, #333333, 1/1, 0) |
| Dark / Regular - Small - Tinted | white @ 0.70 | (1, #000 @ 0.1, 0/0, +1); (0.25, #262626, -1/-1, -0.25); (0.25, #4D4D4D, -1/-1, -0.25); (0.25, #4D4D4D, 1/1, -0.25); (0.25, #262626, 1/1, -0.25) |
| Clear | white @ 0.25 | (1, #000 @ 0.1, 0/0, +1); (0.25, #4D4D4D, -1.5/-1.5, -1); (0.25, #333333, -1.5/-1.5, -1.25); (0.25, #4D4D4D, 1.5/1.5, -1); (0.25, #333333, 1.5/1.5, -1.25) |
| Lock Screen Time | white @ 0.50 | (1, #000 @ 0.2, 0/0, +1); (0.25, #333333, -1/-1, 0); (0.25, #333333, 1/1, 0); (0.25, #FFF @ 0.7, 2/2, -1.5) |

Labels on glass (KIT26 "Liquid Glass/Labels"): Primary #1A1A1A over bright content,
#F5F5F5 over dim; Secondary #727272 / #8A8A8A; Tertiary #BFBFBF / #404040;
Quaternary #D9D9D9 / #262626. "Labels - Controls" has the first three with the
same values.

### C4. KIT26 text styles

Default size, weight and leading equal the HIG "Large (default)" table for all 11
styles. KIT26 adds:

- Loose leading = default + 2 pt; tight leading = default - 2 pt, for every style
  (e.g. Body 20 / 22 / 24 pt). Added in kit 26.1.11; list footers use tight leading since 26.3.0.
- Emphasized weight as drawn: Large Title, Title 1, Title 2 = 700; Title 3,
  Headline, Body, Callout, Subheadline, Footnote, Caption 2 = 600; Caption 1 = 500
  in this export although the version note says it was changed to semibold.
- Letter spacing 0 in every style (the font's own tracking is used; see the HIG
  tracking table in section 1). Font family "SF Pro".

### C5. KIT26 component geometry measured so far (points)

- **Tab bar, iPhone compact** (symbol 402 × 99): capsule 360 × 62 at x = 21, y = 16,
  so inset 21 from left,
  right and bottom (kit 26.1.1 note: "Now inset by 21pt on left, right, and bottom
  edges"). The capsule background is the same "Button Background" glass symbol
  used for toolbar buttons. Inside: a stack at (4, 4) 338 × 54 holding one
  82.5 × 54 item per tab (4-tab master is 346 wide; no gap between items).
- Tab item 72 × 54: label 10 pt SF Pro Semibold, centered, color #1A1A1A; icon
  18 pt SF Pro Semibold, leading 22, at (9, 7) 54 × 28; label at (9, 36) 54 × 12.
  Selected: pill 80 × 54 at x = -4, fill #787880 @ 0.16 (the secondary fill),
  radius 27; icon and label tinted #0088FF (label tracking -0.1). Search tab
  54 × 54, icon 17 pt Semibold. Kit notes: icon 17 to 18 pt and weights to
  semibold on 26.2.4.
- Sizes: iPad floating tab bar 562 × 44; search-selected tab bar 402 × 88.
- Toggle (switch) 64 × 28, with "- AX" variants. Segmented control 370 × 32 for
  2 to 5 segments, item 80 × 28. Spinner 30 × 30 (large) and 22 × 22 (small);
  "Spinner with Label" row 402 × 62; "Table View Row" 402 × 44.
- Alert width 300: Default 300 × 184, Buttons Stacked 300 × 304, one input field
  300 × 251, two 300 × 299; alert buttons 120 × 48 (primary, secondary,
  destructive). Action sheet 260 × 524.
- Sheets (iPhone): Full-height and Half-height symbols 402 × 874, Inspector 402 × 387.
- Stepper 92 × 32 (each half 46 × 32). Slider 402 × 52, knob 38 × 24, track 370 × 22.
- Page control 393 × 44, dots 10 × 10 (a "4pt" dot variant is 6 × 6).
- Lists: "Header/Nested" 370 × 42, "Section Index" 16 × 667, example "Grouped" screen 402 × 874.
- Baseline for comparison, iOS 18 library: tab button 48 × 49 with label 10 pt
  and icon 18 pt; switch 51 × 31; segmented control 361 × 32 with item 80 × 28;
  alert 270 wide with 135 × 44 buttons; inset-grouped card radius 10, 44 pt rows.

### C6. Apple's own change log for the kit (page "Change Log"; every item that carries a value)

- 26.0.0, June 9, 2025: Liquid Glass materials redone with Sketch's glass effect,
  fewer glass styles; scroll edge effect now "a background blur (instead of a
  color) masked by a gradient"; hard scroll edge effect added; "Adjusted width of
  modal sheet grabber from 80pt to 60pt"; "Adjusted height of onboarding buttons
  from 48pt to 52pt"; selected-tab appearance updated; expanded notifications
  re-spaced (corner radius, spacing, menu layout); glass on the Lock Screen clock.
- 26.1.0, August 1, 2025: date and time pickers rounded.
- 26.1.1, August 13, 2025: "Increased width of tab bars and reduced padding along
  the bottom edge. Now inset by 21pt on left, right, and bottom edges".
- 26.1.2, August 18, 2025: toolbar button naming ("preferred" to "selected",
  "primary" to "prominent"); "Increased table row separator thickness from .5pt
  to 1pt and adjusted color".
- 26.1.3, August 29, 2025: default sidebar width 280 to 270 pt; Indigo dark = RGB 109,124,255.
- 26.1.7, September 23, 2025: list item layout settings changed; switch track colors adjusted.
- 26.1.8, October 3, 2025: iPhone dock size and padding; "Adjusted layout and size
  of Prominent and Extra Prominent list headers".
- 26.1.10, November 14, 2025: 34 pt symbol buttons for App Clips.
- 26.1.11, November 21, 2025: tight and loose leading text styles added.
- 26.1.13, December 5, 2025: "Increased menu corner radius from 30pt to 32pt";
  button labels centered; alert title and description resize to fill.
- 26.2.1, January 13, 2026: "Decreased segmented control from 36pt to 32pt";
  "Adjusted segmented control font size from 14pt to 13.33pt"; segment dividers
  removed; padding and item spacing adjusted.
- 26.2.4, January 23, 2026: "Increased tab bar symbol (icon) size from 17pt to
  18pt"; tab icon and label weights to semibold; Liquid Glass label colors updated.
- 26.2.5, February 4, 2026: Liquid Glass shadows and values updated; toolbar
  button leading, trailing and bottom insets updated; toolbar group padding and
  spacing updated; shadow restored for tab bars with a separate search tab.
- 26.3.0, February 20, 2026: tight leading on list footers.
- 26.3.1, March 17, 2026: disabled look of primary buttons updated.
- 26.3.3, April 3, 2026: Caption 1 emphasized weight medium to semibold.

### C7. How Apple distributed the iOS 26 resources (archived resources page, 2025-06-23)

The iOS 26 UI kit was offered only as the Sketch cloud document `f63aa308-…`;
icon templates as `https://devimages-cdn.apple.com/design/resources/download/iOS-26-Icon-Templates-Photoshop-Illustrator.dmg`.
No Figma file and no disk image exist for the iOS 26 UI kit. iOS 18 remained as
`iOS-18-Design-Templates-Sketch.dmg` and Figma community file 1385659531316001292.
Technology templates are direct downloads, for example `Tech-Design-Template-Live-Activities-Sketch.dmg`.

### C8. KIT26 grouped lists (inset grouped style)

- Screen: systemGroupedBackground #F2F2F7 (dark base #000000); content inset 16 pt
  per side on the 402 pt phone, so cards are 370 wide.
- Card ("Grouped Table View"): fill white (dark base #1C1C1E), **corner radius 26**
  (iOS 18 library: 10). Cards in the example screen are 20 pt apart.
- **Row height 52** (iOS 18: 44). "Large" row (title + subtitle) 68.
- Row content: leading accessory starts at x = 16; title 17 pt Regular, leading 22,
  label color, vertically centered (y = 15 in a 52 row); large row: title at
  y = 14, subtitle 15 pt Regular with tight leading 18 in secondaryLabel at y = 36;
  trailing block ends 16 pt from the trailing edge.
- **Separator: 1 pt, #000000 @ 0.12 (dark: #FFFFFF @ 0.12)**, running from the
  text's leading edge to 16 pt short of the trailing edge. Kit 26.1.2 raised it
  from 0.5 to 1 pt.
- Trailing accessories: detail text 17 pt Regular secondaryLabel; disclosure
  chevron 17 pt Semibold tertiaryLabel; info button 17 pt in #007AFF; checkmark
  17 pt Semibold label color; toggle 64 × 28; stepper 92 × 32; reorder grabber
  38 wide with a 17 pt symbol in tertiaryLabel.
- Swipe actions: round buttons 52 × 52 (radius 26, systemGray #8E8E93), 10 pt
  apart, behind a row selection pill filled #E5E5EA (gray5) with radius 26.
- Edit controls: 22 × 22 circles (radius 11) at x = 2: selected #0088FF,
  insert #34C759, delete #FF383C, unselected border #BFBFBF 1.5 pt.
- Section index letters 11 pt Semibold, leading 10.
- Headers (all inset 16 from the leading edge, text starting at y = 10):
  - default ("Nested") 42 tall, title **17 pt Semibold**, leading 22, secondaryLabel color;
  - "Prominent" 45 tall, title 20 pt Semibold, leading 25, label color;
  - "Extra Prominent" 48 tall, title **22 pt Bold**, leading 28, label color,
    trailing action 44 × 20 at x = 310;
  - optional subtitle and supertitle 15 pt Regular, leading 20, secondaryLabel;
    optional 42 × 42 image, radius 10.
- Footer: 30 tall, 13 pt Regular, **tight leading 16**, secondaryLabel, inset 16, y = 8.
- Row action rows: 52 tall, label 17 pt Regular centered, 16 pt side insets;
  default **#007AFF** (dark #0A84FF), destructive **#FF3B30** (dark #FF453A),
  disabled #3C3C43 @ 0.3.
- iOS 18 library baseline: header 13 pt Regular leading 18 in secondaryLabel
  (20 tall), footer 13 pt Regular leading 18 (12 tall), row 44, radius 10.

### C9. KIT26 switch, segmented control, progress indicators, text fields

- **Switch (toggle)**: track 64 × 28 with radius 15 (a capsule). On fill #34C759
  (dark #30D158); off fill #3C3C43 @ 0.30 (dark #EBEBF5 @ 0.30), i.e. the
  tertiaryLabel color. Knob 39 × 24, radius 13, white, at x = 2 (off) and x = 23
  (on). "- AX" variants add a 10 × 10 accessibility glyph (a bar when on, a
  ring when off). iOS 18 library: 51 × 31 with a 31 knob. Kit 26.1.7 adjusted
  the track colors.
- **Segmented control**: 370 × 32, background tertiary fill #767680 @ 0.12 with
  corner radius 22 (reads as a capsule at this height). Items 80 × 28 at (2, 2),
  one per segment with no gap and no dividers. Selected item: white, capsule,
  shadow #000000 @ 0.06, blur 20, offset y 2. Label 13.33 pt (kit 26.2.1 changed
  it from 14 pt, height from 36 pt and removed dividers): selected SF Pro
  Semibold, unselected SF Pro Medium, leading 18, tracking -0.4, label color.
  iOS 18 library: 361 × 32, item 80 × 28, label 13 pt Semibold, mask radius 6.93.
- **Progress bar**: "Table View Row" symbol 402 × 44. Track 370 × 6, fill
  #787878 @ 0.20 (systemFill), corner radius 3. Bar fill 6 tall, radius 3,
  **#007AFF** light / #0A84FF dark. So the bar is 6 pt thick with 16 pt side insets.
- **Activity indicator**: 22 × 22 (small) and 30 × 30 (large); eight blades
  3 × 7 (small) or 4 × 10 (large), radius 2, drawn in secondaryLabel color with
  opacities 1, 0.87, 0.75, 0.63, 0.51, 0.39, 0.27, 0.15 around the circle.
  "Spinner with Label" row is 62 tall: 22 pt spinner, then a 17 pt Regular label
  in secondaryLabel ("Checking for Update…").
- **Text field**: 48 tall; value and placeholder 17 pt SF Pro **Medium**;
  placeholder color = tertiaryLabel (#3C3C43 @ 0.30); cursor 2 × 22, radius 2,
  #007AFF; underline separator 1 pt #E6E6E6 (dark #1A1A1A) inset 16.
- Stepper 92 × 32 (two 46 × 32 halves) filled #747480 @ 0.08 (quaternary fill),
  capsule. Slider: 402 × 52 row, track 370 × 22, knob 38 × 24.
- Page control: 393 × 44; dots 10 × 10 (the "4pt" variant 6 × 6).

### C10. KIT26 buttons

All shapes are capsules (radius = half the height). Text is centered.

- **Liquid Glass button** (content-layer instance, symbol 83 × 48): background =
  the toolbar "Button Background" symbol; label 17 pt SF Pro **Medium**; 20 pt
  side padding (20 + 43 + 20 = 83); label color #000000. "Primary": tinted
  background, white label. Kit 26.0.0 allowed vertical resizing of these.
- **Content-layer buttons, four styles, three sizes** (states shipped: "Idle" and "Disabled" only):

| Size | Height | Text button (sample "Play") | Symbol button | Symbol + Text | Label | Side padding |
|---|---|---|---|---|---|---|
| Large | 50 | 72 × 50 | 50 × 50 | 91 × 50 | 17 pt Regular, leading 18 | 20 |
| Medium | 34 | 56 × 34 | 34 × 34 | 75 × 34 | 17 pt Regular, leading 18 | 12 |
| Small | 28 | 49 × 28 | 28 × 28 | 66 × 28 | 15 pt Regular, leading 18 | 10 |

- Symbol + Text: symbol 15 wide at x = 20, label at x = 39 (4 pt gap).
- Fills and label colors, default role: "Bordered" = tertiary fill #767680 @ 0.12
  with label #0088FF; "Bordered Prominent" = fill #0088FF with white label;
  "Bordered Secondary" = tertiary fill with label #000000; "Borderless" = no
  visible fill, label #0088FF. Destructive: "Bordered" = #FF383C @ 0.14 with
  label #FF383C; "Bordered Prominent" = fill #FF383C with white label.
  Disabled (every style): fill quaternary fill #747480 @ 0.08, label
  #3C3C43 @ 0.30.
- Kit notes: onboarding buttons 48 to 52 pt (26.0.0); button labels centered
  (26.1.13); disabled look of primary buttons updated (26.3.1).
- **Liquid Glass "Button Background" as constructed in the kit** (120 × 120
  master; capsule; this is what tab bars and toolbar buttons share):
  - Light: one group with **background blur radius 6**, fill white @ 0.40 in
    Sketch blend mode 4 and fill #FAFAFA in blend mode 1 (reading: lighten with
    translucent white, then cap so nothing becomes lighter than #FAFAFA);
    drop shadow #000000 @ 0.12, blur 40, offset y 8; inner shadow #000000 @ 0.20,
    blur 1, spread 1; rims: #4C4C4C, blur 0.25, offsets (-2,-2) and (2,2),
    spread -2; highlight #FFFFFF @ 0.7, blur 0.25, offset (2,2), spread -2.
  - Dark: same construction with black @ 0.40 in mode 1 and #1A1A1A in mode 4;
    rims at (-2,-2)/(2,2) spread -2 and (-1,-1)/(1,1) spread -0.25.
  - Tinted (primary): glass at white @ 0.70 (dark 0.78), a "Tint" layer filled
    #0091FF, an "Extra Specular" inner highlight (white, blur 0.25, offset (2,2),
    spread -2, 45%), drop shadow as above (dark: #000000 @ 0.25).
  - Sketch blend-mode numbers are as stored; their names are my reading of
    Sketch's enum order. Kit 26.2.5 "Updated Liquid Glass shadows" and "values".
- Inspector-sheet buttons: 44 × 44 capsules; primary fill #0088FF (dark
  #0091FF) with a 17 pt Medium white symbol; close button fill #787880 @ 0.32
  (dark) with label color #F5F5F5.

### C11. KIT26 alerts, action sheets, sheets

- **Alert** "Default" 300 × 184 (iOS 18: 270 wide). Corner radius **34**. Alert
  background is the Liquid Glass "Regular" construction: white @ 0.70 (blend
  4) plus #FAFAFA (blend 1), background blur radius 10; drop shadow #000000 @
  0.12, blur 40, offset y 8; inner shadow #000000 @ 0.20, blur 8, spread 1;
  rims #1A1A1A blur 2 at (-1,-1) and (1,1); highlight #FFFFFF @ 0.7. Dark:
  black @ 0.40 and #121212, background blur 8, drop shadow @ 0.16.
- Alert text: title 17 pt Semibold, leading 22, label color; message 17 pt
  Regular, leading 22, label color at 68% alpha; text inset 22 from the alert
  edge (14 group padding + 8); title at y = 22, message at y = 54.
- Alert buttons: 48 tall capsules (radius 24), label 17 pt Medium centered,
  16 pt side padding; 14 pt side and bottom margins. Side by side: two buttons
  132 wide with an 8 pt gap. Stacked: 272 wide with 12 pt gaps (total 300 × 304).
  - Primary: tinted glass, fill #FFFFFF @ 0.67 plus #0088FF with a zoom blur
    (radius 65.25) and an outer zoom blur (43.5); label 17 pt **Semibold** white.
  - Secondary: fill tertiary fill #767680 @ 0.12 (dark @ 0.24), label #000000
    (dark #FFFFFF).
  - Destructive: same fill; label drawn #FFFFFF in the kit (it will need the red
    tint an instance supplies).
  - Input field variant: 272 × 48 field with tertiary fill and radius 26;
    19 pt gap to the buttons; total 300 × 251 (one field) or 300 × 299 (two).
  - Alert overlay: #29293A @ 0.23. Example placement: x = 51, y = 372 on 402 × 874.
- **Action sheet** 260 × 524: radius 34, same glass background; title 17 pt
  Semibold; message 15 pt Regular at 68% label; seven actions 232 × 48 stacked
  with 10 pt gaps (58 pitch), first one destructive, starting at y = 114.
- **Sheets, iPhone (402 × 874)**:
  - Half-height: 390 × 380 at (6, 488), i.e. **inset 6 pt from left, right and
    bottom**; radius 34; the same Liquid Glass construction as alerts (blur 10).
  - Full-height: 402 × 812 at y = 62 (below the status bar area), top corner
    radius **38**, opaque fill #FFFFFF (dark: #1C1C1E, the elevated primary),
    shadow #000000 @ 0.18, blur 50, offset y 15.
  - Inspector sheet: 390 × 380 at (6, 0), radius 34, glass.
  - Dimming layer behind a sheet: black @ 0.20 light, black @ 0.48 dark.
  - Sheet bar ("Sheet - Title", 402 × 70): close button 44 × 44 at x = 16, y = 16
    (fill #787880 @ 0.16); primary button 44 × 44 at x = 343; title 17 pt
    Semibold, Liquid Glass label color (#1A1A1A light, #F5F5F5 dark), at y = 27.
  - Grabber: drawn as a 36 × 4 bar, radius 2 to 2.5, centered, at y = 5, with a
    zoom blur (radius 6); Apple's changelog for 26.0.0 says the modal sheet
    grabber width went "from 80pt to 60pt".

### C12. KIT26 navigation bars, toolbars, scroll edge effects

- **Navigation bar, iPhone ("Top (44pt)")**, transparent background, buttons on glass:
  - "Standard - Title": 402 × 54. Back button 44 × 44 at x = 16; further leading
    buttons at a 56 pitch (12 pt apart); trailing group flush to 16 pt from the
    trailing edge (x = 342). Title centered at y = 13.
  - "Standard - Large": 402 × 54 + **large title at (16, 54), 69 × 41**, total 105.
  - "Standard - Compact Large": 402 × 54 with the large title at (16, 1) beside the buttons.
  - "Title 2 Line": 402 × 54; "Title 2 Line Large": 402 × 125.
  - Sheet variants are 70 tall ("Sheet - Title", grabber row included), "Sheet - Large" 121.
- Title type: **large title 34 pt SF Pro Bold**, leading 41 (iOS 18 library: 34 Regular);
  standard title 17 pt Semibold centered; two-line title 15 pt Semibold with a
  12 pt Medium subtitle; large-title subtitle 15 pt Medium. Colors: Liquid Glass
  labels, #1A1A1A light / #F5F5F5 dark; subtitles #727272.
- **Bar buttons**: 44 × 44 capsules of the "Button Background" glass with a
  36 × 36 content area (4 pt inset); symbol 17 pt SF Pro **Medium**; text label
  17 pt Medium with 12 pt side padding; color #4C4C4C for text (dark #C2C2C2),
  #1A1A1A for symbols (dark #F5F5F5). "Back with Title": chevron 17 pt Semibold
  at x = 14 plus "Back" at x = 30, 80 wide. "Prominent": tinted glass, symbol
  #F5F5F5. A grouped pair is 104 wide and a triple 160 (8 pt inner padding,
  8 pt gap); a 34 pt close-button variant exists (symbol 20 pt).
  - Symbol states: tinted #0088FF; "selected" = 36 × 36 circle filled #0088FF with a white symbol; disabled #BFBFBF.
- **Bottom toolbar ("Bottom (48pt)")**: bar 402 × 56 placed at y = 786 on an
  874 screen (32 pt from the bottom); buttons 48 × 48 at y = 4; leading group
  starts at x = 28, trailing group ends 28 from the edge; 60 pitch (12 pt gaps).
- **Bottom search field**: glass capsule 180 × 48 (or 181 × 44): search icon
  17 pt Medium at x = 11, text 17 pt Regular, clear button at the trailing end.
- **Scroll edge effects** (kit construction): "Soft/Toolbar - Top" is 100 × 184
  (stretched to 402 × 167 under the large-title bar) and "Soft/Toolbar - Bottom"
  100 × 132 (402 × 105 above a bottom toolbar). The source stack is a zoom blur
  (radius 90) masked by a gradient mask (fill #D8D8D8 at 90% opacity) plus a
  progressive blur (radius 4.5). "Hard" is a zoom blur (radius 45) with a
  1 pt separator shadow (#000000 @ 0.12) at its bottom edge. Kit 26.0.0: scroll
  edge effect changed to "a background blur (instead of a color) masked by a gradient".
- Kit 26.2.5 updated toolbar button insets and group padding; 26.1.10 added 34 pt symbol buttons for App Clips.

### C13. KIT26 menus (iPhone)

- Menu panel 250 wide (example 250 × 573), **corner radius 32** (kit 26.1.13:
  raised from 30), Liquid Glass "Regular" construction (background blur 10).
  Padding 10 on every side. Dimming layer behind a menu: #29293A @ 0.23.
- Quick-action row at the top: tiles 68 × 57 (three across 230 with 4 pt gaps),
  symbol 17 pt, label 12 pt Medium, leading 14; destructive tile in #FF383C.
- Menu item, title only: 210 wide in the panel (198 content + 6 each side), **42
  tall**; label 17 pt Regular, leading 20, label color; optional symbol 17 pt in
  a 28 pt column at x = 6; text starts 40 from the item's leading edge; submenu
  arrow 15 pt Bold #BFBFBF at the trailing edge. Destructive label #FF383C;
  disabled label and symbol #BFBFBF. Selectable items add a 15 pt Semibold
  checkmark column and start the text 60 from the edge.
- Menu item with subtitle: 60 tall; subtitle 13 pt Regular, leading 16, #999999.
- Section title: 29 tall, 13 pt Medium, leading 15, #BFBFBF, inset 8.
- Separator: 21 tall (10 above and below a 1 pt line), line #E6E6E6, inset 8.
- Menu with a content view ("Content View"): 370 × 370, radius 32, opaque white,
  shadow #000000 @ 0.16, blur 25. iPad menus: 238 × 471 and 238 × 501; iPad
  items 38 tall (title + subtitle 54).
- Edit menu (text selection): 504 × 44 with 64 × 18 actions.

### C14. KIT26 system chrome: status bar, home indicator, dock, notifications, quick actions

- **Status bar, iPhone** (402 × 62): Dynamic Island 125 × 37 at (138.5, 14); leading
  content (time) starts at x = 18, y = 19, 26 tall; trailing content ends about
  24 pt from the right edge. iPad status bar 1210 × 32.
- **Home indicator** (portrait): 144 × 5, fully rounded (radius 100), black; the
  master is 20 tall with the bar at y = 7.
- **Home Screen dock, iPhone**: 368 × 103 at (16, 764) on a 402 × 874 screen
  (16 pt side inset, 7 pt from the bottom); Liquid Glass "Dock" style (white @
  0.20, drop shadow blur 25).
- **Notification banner** (Lock Screen): 370 wide at x = 16; corner radius 22;
  **Clear** Liquid Glass (white @ 0.25 in blend 8, background blur 2, rims
  #4C4C4C/#333333). Padding 12; app icon 38.33 × 38.33 at (14, 12); title 15 pt
  Semibold, leading 17, white; time 15 pt Regular #999999 right-aligned;
  description 15 pt Regular, leading 18, white.
  - Heights: single line 62.33; with image 78; two lines 70.33; three lines 80;
    banners stack 8 pt apart; a Lock Screen stack of four spans 427 pt.
  - Kit 26.0.0 re-spaced expanded notifications (corner radius, spacing, menu
    layout) and centered app icons vertically.
  - Lock Screen overlay behind notifications: black @ 0.25 plus black @ 0.05.
- **Home Screen quick-action menu** (the long-press menu): 250 wide (221 without
  a widget row), radius 30, Liquid Glass Regular (blur 10 light, 8 dark); rows
  22 tall, 16 pt padding; dimming overlay #212129 @ 0.28. Kit 26.1.13 made
  quick-action symbols outlined.

## C15. KIT26 text styles and the kit's own "Dynamic Type Table"

Sources: KIT26 page "Text Styles and Dynamic Type" (`sketch26\ios26-textstyles-page.txt`,
440 text layers; re-read from `sketch26\unpacked\pages\7B3D1520-….json`), the 105
shared text styles (`sketch26\ios26-styles-dump.txt`, "TEXT STYLES (105)") and
the DTCG export (`sketch26\tokens-flat.txt`). `dumps\textstyles.txt` is empty
("# hits: 0") because that page holds no symbols, only loose layers. [high]

**What the page holds.** Three things and nothing else: eight sample columns, a
"Dynamic Type Table" for the seven standard content sizes, and a "Dynamic Type
Table (Accessibility Sizes)" for AX1–AX5. The kit gives **no per-style usage
notes** anywhere: not on this page, not in the shared styles, and the DTCG
export has no description fields.

**Dynamic Type table, all twelve content sizes, as printed in the kit.** Each
cell reads `weight, sizeL leading`, so `R34, 41L` is Regular, 34 pt, leading 41.
Row names are the kit's own.

| Row | xSmall | Small | Medium | Large (Default) | xLarge | xxLarge | xxxLarge | AX1 | AX2 | AX3 | AX4 | AX5 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Large Title | R31, 38L | R32, 39L | R33, 40L | R34, 41L | R36, 43L | R38, 46L | R40, 48L | R44, 52L | R48, 57L | R52, 61L | R56, 66L | R60, 70L |
| Title 1 | R25, 31L | R26, 32L | R27, 33L | R28, 34L | R30, 37L | R32, 39L | R34, 41L | R38, 46L | R43, 51L | R48, 57L | R53, 62L | R58, 68L |
| Title 2 | R19, 24L | R20, 25L | R21, 26L | R22, 28L | R24, 30L | R26, 32L | R28, 34L | R34, 41L | R39, 47L | R44, 52L | R50, 59L | R56, 66L |
| Title 3 | R17, 22L | R18, 23L | R19, 24L | R20, 25L | R22, 28L | R24, 30L | R26, 32L | R31, 38L | R37, 44L | R43, 51L | R49, 58L | R55, 65L |
| Headline | SB14, 19L | SB15, 20L | SB16, 21L | SB17, 22L | SB19, 24L | SB21, 26L | SB23, 29L | SB28, 34L | SB33, 40L | SB40, 48L | SB47, 56L | SB53, 62L |
| Body | R14, 19L | R15, 20L | R16, 21L | R17, 22L | R19, 24L | R21, 26L | R23, 29L | R28, 34L | R33, 40L | R40, 48L | R47, 56L | R53, 62L |
| Callout | R13, 18L | R14, 19L | R15, 20L | R16, 21L | R18, 23L | R20, 25L | R22, 28L | R26, 32L | R32, 39L | R38, 46L | R44, 52L | R51, 60L |
| Subhead | R12, 16L | R13, 18L | R14, 19L | R15, 20L | R17, 22L | R19, 24L | R21, 28L | R25, 31L | R30, 37L | R36, 43L | R42, 50L | R49, 58L |
| Footnote | R12, 16L | R12, 16L | R12, 16L | R13, 18L | R15, 20L | R17, 22L | R19, 24L | R23, 29L | R27, 33L | R33, 40L | R38, 46L | R44, 52L |
| Caption 1 | R11, 13L | R11, 13L | R11, 13L | R12, 16L | R14, 19L | R16, 21L | R18, 23L | R22, 28L | R26, 32L | R32, 39L | R37, 44L | R43, 51L |
| Caption 2 | R11, 13L | R11, 13L | R11, 13L | R11, 13L | R13, 18L | R15, 20L | R17, 22L | R20, 25L | R24, 30L | R29, 35L | R34, 41L | R40, 48L |

- Legend printed above both tables, quoted: "Fonts sizes are in points. \nL=Light,
  R=Regular, SB=Semibold" (the spelling "Fonts sizes" is Apple's).
- Subtitle of the standard table: "L=Leading (Tight leading subtracts 2 pt, loose
  leading adds 2 pt)". Subtitle of the accessibility table: "L=Leading, B=Suggested
  Baseline | Short subtracts 2 pts of leading, tall adds 2 pts of leading."
- Only Headline is SB; every other row is R. "L=Light" is defined but no cell
  uses it. "B=Suggested Baseline" is defined but no cell carries a baseline value.
- The "Large (Default)" column equals the HIG table in section 1 row for row,
  and the Body row equals the HIG series quoted in section 1 (14/15/16/17/19/21/23
  and 28/33/40/47/53). So the kit adds the other ten columns; nothing conflicts.
- The row labels drawn in the table are not a leading source: outside the
  "Large (Default)" column they are given fixed line heights that differ from the
  printed leading (AX1 Large Title label: 52 pt in a 44 pt line). Read the cells.
- "Short" and "tall" occur only in that subtitle sentence. The shared styles are
  named "Tight Leading" and "Loose Leading".
- Dump caveat: inside the seven standard cells and the AX4 cell, entries are
  separated by a bare carriage return, which `ios26-textstyles-page.txt` prints
  without a separator. The table above was split on that character.

**The 105 shared text styles.** Three families of 35: the default family,
"Tight Leading/…" and "Loose Leading/…". Every style comes in "1 Default",
"3 Italic" and "4 Bold Italic", plus "2 Bold" (the emphasized variant); Headline
has only "1 Default" and "4 Bold Italic"; LargeTitle, Title1, Title2 and Title3
have only "1 Default" and "2 Bold"; Body carries a fifth, duplicate entry
"06 Body/Default". Leading in pt:

| Style (kit name) | Size | "1 Default" font | Tight | Default | Loose | "2 Bold" font |
|---|---|---|---|---|---|---|
| 01 LargeTitle | 34 | SFPro-Regular | 39 | 41 | 43 | SFPro-Bold |
| 02 Title1 | 28 | SFPro-Regular | 32 | 34 | 36 | SFPro-Bold |
| 03 Title2 | 22 | SFPro-Regular | 26 | 28 | 30 | SFPro-Bold |
| 04 Title3 | 20 | SFPro-Regular | 23 | 25 | 27 | SFPro-Semibold |
| 05 Headline | 17 | SFPro-Semibold | 20 | 22 | 24 | — (4 is SFPro-SemiboldItalic) |
| 06 Body | 17 | SFPro-Regular | 20 | 22 | 24 | SFPro-Semibold |
| 07 Callout | 16 | SFPro-Regular | 19 | 21 | 23 | SFPro-Semibold |
| 08 Subheadline | 15 | SFPro-Regular | 18 | 20 | 22 | SFPro-Semibold |
| 09 Footnote | 13 | SFPro-Regular | 16 | 18 | 20 | SFPro-Semibold |
| 10 Caption1 | 12 | SFPro-Regular | 14 | 16 | 18 | SFPro-Medium (see below) |
| 11 Caption2 | 11 | SFPro-Regular | 11 | 13 | 15 | SFPro-Semibold |

- Tight = default − 2 and loose = default + 2 for all eleven styles, which is
  what the two subtitles say. Minimum line height equals maximum in all 105.
- Tight Caption 2 has leading 11 for an 11 pt font, i.e. line height 1.0.
- **Caption 1 discrepancy.** "10 Caption1/2 Bold" and "/4 Bold Italic" are
  SFPro-Medium (DTCG fontWeight 500), while the page samples draw Caption1's
  emphasized sample in SFPro-Semibold. The change log entry "Changed Caption 1
  emphasized text styles from medium to semibold" sits under **26.3.2 (March 27,
  2026)**, not 26.3.3 as C6 says; 26.3.3 (April 3, 2026) has no entry.
  (`sketch26\ios26-changelog.txt`)
- Naming: the table's row is "Subhead", the shared style "08 Subheadline".
- DTCG stores the same values as ratios (LargeTitle 1.20588, Body 1.29412,
  Loose Body 1.41176, Loose Footnote 1.53846) with fontFamily "SF Pro" and
  fontWeight 400/500/600/700.

**Sample columns.** Eight, each headed in 12 pt SF Pro Medium. Light: "Label
Color", "Secondary Label Color", "Tertiary Label Color", "Quaternary Label Color"
over #000000, #3C3C43 @ 0.6, #3C3C43 @ 0.3, #3C3C43 @ 0.18. Dark: the same four
heads over #FFFFFF, #EBEBF5 @ 0.6, #EBEBF5 @ 0.3, #EBEBF5 @ 0.16. Each column
shows every style in each of its variants.

**Tracking as stored: none.** `kern=None` in all 105 shared styles and in all
440 page layers; `letterSpacing={unit=px, value=0}` in the DTCG export. The kit
sets explicit letter spacing only on a few component labels: tab bar label
(10 pt Semibold) −0.1 on the selected tab, segmented control label (13.333 pt)
−0.4, Home Screen "Search" label (12 pt Semibold) −0.1, iPad menu
keyboard-shortcut glyphs (15 pt Medium) −0.2307692307692308. The remaining
values (−0.5161289584906869, 0.28, 0.2177777777777778, −0.5230632768273353,
−0.451612838679351) all belong to keyboard key glyphs on the page "Keyboards".
So Apple ships no size-dependent tracking in the kit; the HIG SF Pro table in
section 1 is still the only Apple source for it.

**CJK: nothing.** The page, the shared styles and the export name one family,
"SF Pro". The document's font list (`sketch26\unpacked\document.json`,
fontReferences) holds SF Pro Text, SF Pro, SF Pro Rounded, SF Compact, SF
Compact Rounded, SF Compact Display, SF Compact Rounded Numeric, SF Adaptive
Soft Numeric, SF Mono and SF Hello, and no CJK font. No page file contains
"PingFang", "Hiragino", "Heiti", "CJK" or "Chinese".

**Numeric and display styles: none.** No text style exceeds 34 pt, and none is
monospaced or rounded. The document lists numeric-capable families (SF Mono
SFMono-Semibold, SF Pro Rounded in eight weights, SF Compact Rounded Numeric
and SF Adaptive Soft Numeric with Condensed cuts), but no text style uses them.
Of the kit's 2,134 text layers, all outside the page "Keyboards" use SF Pro
Regular, Medium, Semibold, Bold, RegularItalic and SemiboldItalic, with two
exceptions: SF Compact Rounded Bold 19 pt (the twelve numerals of the iPad
"Clock Big" Lock Screen widget, page "System") and SF Pro Heavy (the 24
version headings of the Change Log page at 32 pt, and one Lock Screen widget
header "HEADER" at 13 pt). The
"Keyboards" page adds SF Compact and SF Compact Rounded key labels, two runs of
SFProRounded-Medium and emoji. No layer uses SF Mono or either Numeric family.
Every text layer larger than 35 pt is one of: a page title (60 pt Bold),
the preview cover ("iOS", "26"), a colour sample ("A", 84 pt), a label of the
Dynamic Type table itself, or the Lock Screen widget line "Tall Body with Icon"
(43 pt Regular). The kit has no watch styles (it is the iOS kit).

**OpenType features as stored** (read from `unpacked\pages\*.json`,
`featureSettings` inside each font descriptor):
- 310 text runs carry a CoreText feature setting, in only six forms:
  type 35 selector 32 (172 runs), 35/30 (84), 33/0 (50), 35/28 (1), 38/1 (1),
  and 33/0 together with 38/1 (2). The kit does not name them, and the four
  CoreText constant pages I opened (kNumberSpacingType,
  kCaseSensitiveLayoutType, kUpperCaseType, kMonospacedNumbersSelector) give
  declarations without numbers, so I do not say what they are.
  They sit on SF Symbol glyphs and on text beside symbols (keyboard keys,
  bar-button labels, "Search", "Edit", "Done", Control Center labels).
- **No numeral-bearing text carries any feature setting**: not the badge
  '247', the times '8:00 AM' and '8:26', '100%', the gauge values '35' and
  '72', nor the days of the date picker. So the kit sets no numeral in
  tabular digits; its numerals are SF Pro's default ones. (The API for
  monospaced digits stays as in section 1.)
- The SF Pro font bundled with the kit (Version 20.0d10e1, `unpacked\fonts\`)
  names its own stylistic sets, which are the alternates Apple's font offers
  for numerals: "Straight-sided six and nine", "Open four", "Vertically
  centered colon", "Open currencies", "High legibility", "One storey a",
  "Calculator", "16:9", "Seriffed Capital J", "9:41", "Seriffed Capital I",
  "Tailed lowercase l", "Slashed zero", "Small dollar sign", "Serifed digit
  one"; symbol sets "Circle Symbols", "Square Symbols", "Filled Symbols",
  "Small Symbols", "Large Symbols"; and "Lowercase Alignment" with "Tight",
  "Normal", "Loose". Its axes are Width, Optical Size and Weight, with named
  instances from Compressed Ultralight to Expanded Black. No layer in the kit
  switches any of these on.

## C16. KIT26 component details that C5–C14 do not yet hold

Sources: the per-component dumps in `sketch26\dumps\` (file named in each
heading); every value is as stored in the kit's symbol of the name given.
Light appearance unless a dark value is given in brackets. [high for the
stored values] Only additions and corrections are listed; nothing here
repeats C5–C14 unless a number in them was wrong.

**Tab bar** (`tabbars.txt`, page "Tab Bars")
- Width depends on the number of tabs. Without a search tab
  ("Tabs - No Search/N Tabs"): 5 tabs, capsule 346 wide and tabs 66 wide;
  4 tabs, 346 and 82.5; 3 tabs, capsule 276 wide centred (35 pt inside each
  end of the 346 frame) and tabs 86.667; 2 tabs, capsule 202 wide centred
  (72 inside) and tabs 93. The tab stack is inset 4 pt and the selected tab's
  pill overhangs 4 pt, so the selected tab's content starts 4 pt further in.
- With a separate search tab ("Tabs - Search/N Tabs", N counting the search):
  two glass capsules, the tab capsule and a round 62 × 62 search button at
  the trailing end, 8 pt apart; stack inset 8. 5 tabs (4 + search): tab
  capsule 276 wide, tabs 65; 4 tabs (3 + search): 276 and 86.667; 3 tabs
  (2 + search): 202 and 93; 2 tabs (1 + search): capsule 120 wide [dark 118],
  tab 102. Search button: 54 × 54 symbol, icon 17 pt Semibold, #1A1A1A
  [dark #F5F5F5]. Kit 26.2.5 "Restored shadow for tab bars with separate
  search tab".
- Tab item ("Tab - Default"): 72 × 54. Unselected label 10 pt, drawn
  SFPro-Semibold with kerning 0 in light and SFPro-Medium in dark (a kit
  inconsistency; the 26.2.4 note says semibold), #1A1A1A [dark #F5F5F5].
  Selected: label 10 pt Semibold, kerning −0.1; the tint is stored as a
  group fill #0088FF in light and as the text colour #0091FF in dark; pill
  at (−4, 0) 80 × 54, radius 27, #787880 @ 0.16 [dark @ 0.32].
- Placement in the example screens ("Examples/Tab Bar/Light/Tabs",
  "…/Tabs with Search", "…/iPad"): the 402 × 99 symbol sits at y = 772 on the
  874 screen, so the capsule's bottom edge is **24 pt** above the screen
  bottom. (21 pt is its distance from the symbol's own bottom edge; the
  symbol ends 3 pt above the screen edge.) A soft bottom scroll edge effect
  (stored 100 × 132 at y = 742) is drawn behind it.
- Search selected ("Search Selected - Placeholder" and "- Value"): 402 × 88,
  a bottom toolbar of 402 × 56 at y = 15 ("Search + Leading Item").
  "Search Selected - Typing": 402 × 423, a glass field **386 × 48 at (8, 23)**
  and the keyboard from y = 85. Inside the field: search icon 17 pt Medium at
  x = 11 in the secondary glass label colour (#3C3C43 @ 0.6 [dark #EBEBF5 @
  0.6]), text 17 pt Medium at x = 41, microphone symbol at x = 301, clear
  button as a 48 circle at x = 338.
- iPad floating tab bar ("iPad (Regular)/iPad (Floating)", 562 × 44):
  sidebar button 52 × 36 at x = 4; six text tabs about 75 wide, 17 pt Medium
  #1A1A1A [dark #8A8A8A], selected 17 pt Semibold #0088FF [dark #0091FF] on a
  pill of #787880 @ 0.16 [dark @ 0.32]; search 52 × 36 at x = 506. In the
  iPad example it is at (324, 29), top-centred.

**Navigation bar and sheet bar frames** (`toolbars.txt`, "Top (44pt)"),
"iPhone" variants:
- Standard bar: 44 × 44 buttons at y = 0 in a 54-tall bar; leading group at
  x = 16; trailing group's right edge at x = 386.
- "Standard - Title" 54 tall, title at (184, 13).
- "Standard - Large" **105 = 44 + 10 + 41 + 10**, large title at (16, 54).
- "Standard - Title 2 Line Large" 125 (title 41 + subtitle 20 from y = 54).
- "Standard - Compact Large" 54, large title at (16, 1).
- "Standard - Title 2 Line" 54, a 46 × 37 block at x = 178 (centred on
  x = 201), y = 3.
- Sheet bars are 70 tall with the buttons at y = 16 and the grabber at
  (183, 5) 36 × 4, fill #CFCFCF: "Sheet - Title" has the title at (68, 27)
  in a 267-wide centred frame; "Sheet - Large" is 121 with the large title at
  y = 70; "Sheet - Title 2 Line Large" 141; "Sheet - Compact Large" 70 with
  the large title at (16, 16); "Sheet - Title 2 Line": 46 × 37 at (178, 19).
- **Correction to C12 on grouped bar buttons.** The 36 × 36 contents of a
  pair sit at x = 6 and 62: 6 pt inside each end and 20 pt apart ("Symbol 2"
  is 104 wide, "Symbol 3" 160 with contents at 6, 62, 118). C12's "8 pt inner
  padding, 8 pt gap" also sums to 104, but it is not what the kit stores.
- Other bar buttons: text button 67 × 44 (label at x = 12, y = 11); prominent
  button 44 × 44 on the tinted glass, symbol 17 pt Medium #F5F5F5; states:
  symbol tinted #0088FF, disabled #BFBFBF [dark #404040]; text disabled
  #3C3C43 @ 0.3 [dark #EBEBF5 @ 0.3]. "Top (34pt)/Close Button" 34 × 34 with
  a 20 pt Medium symbol.
- Title blocks ("Titles - iPhone"): large title and subtitle = 69 × 61
  (subtitle 15 pt Medium, leading 20, at y = 41, #727272 [dark #8A8A8A]);
  standard title and subtitle = 46 × 39 (15 pt Semibold over 12 pt Medium).

**Bottom toolbar** (`toolbars.txt`, "Bottom (48pt)/…/Composed")
- "Default" 402 × 56 with no background of its own; groups of three 48 × 48
  buttons at 60 pitch, y = 4, leading group at x = 28 and trailing group
  ending at x = 374.
- "Search": field 346 × 48 at (28, 4). "Search + Leading Item": button at
  x = 28, field 286 wide at x = 88 (12 pt gap). "Search + Trailing Item":
  field 286 wide at x = 28, button at x = 326. "Search with Focus":
  field 286 wide and a clear button at x = 326.
- Search field ("Search - Bottom"): 180 × 48; icon 17 pt Medium at (11, 13);
  text at x = 41; placeholder 17 pt Regular #727272 [dark #8A8A8A], value 17 pt
  Regular #1A1A1A [dark #F5F5F5]. The 44-tall variant (180 or 181 × 44) uses
  17 pt Medium and #999999 for icon and placeholder, #000000 [dark #FFFFFF]
  for the value.
- iPad bottom toolbar ("Bottom (44pt)/Left and Right", 1190 × 44): 44 × 44
  buttons at 56 pitch, 10 pt from the window edges; an optional centre group
  of up to six.
- Segmented control inside a bar ("Top (44pt)/…/Segmented Control",
  472 × 44): one glass capsule (radius 22) holding 36-tall items with 8 pt
  padding (two items of 228); selected pill radius 20, overhanging 4 pt on
  each side of its item (82 wide in the 74-wide item master), #E0E0E0
  [dark #1F1F1F]; label 14 pt, Medium unselected and Semibold selected,
  leading 18. So the bar-level control keeps 36 pt items and 14 pt text,
  while the content-level control went to 32 pt and 13.333 pt (C9).

**Segmented control, correction to C9** (`segmented.txt`): items are not
flush. The 370-wide control has 2 pt padding all round and a **4 pt gap**
between items: 2 segments 181 wide; 3, 119.333; 4, 88.5; 5, 70 at x = 2, 76,
150, 224, 298. Dark selected item #FFFFFF @ 0.27. Label frame 72 × 18 at
(4, 5), leading 18.

**Lists** (`lists.txt`, page "Lists")
- The kit's only grouped-list example screen ("Examples/Lists/Light/Grouped",
  402 × 874): content starts at y = 62, directly under the status bar, with
  no navigation bar and 16 pt side margins. Section 1: header "Extra
  Prominent" (48 tall) directly on a one-row card (52), footer from y = 100.
  Section 2 starts 20 pt later (y = 170): header "Nested" (42), a card of
  seven 52 pt rows (365 tall: five default rows, a slider row, a destructive
  action row), footer. Section 3 at y = 629: one destructive row in a card of
  its own. Header sits on the card, footer directly under it, sections 20 pt
  apart.
- Row master "Rows/Default" is 402 × 52: the separator is drawn as a 1 pt
  #000000 @ 0.12 line under the content stack only, which starts at the
  title's leading edge and ends 16 pt short of the trailing edge.
- Trailing accessories: "Pop-up Button" (value 17 pt Regular secondaryLabel,
  then a 12 pt up-down chevron in 17 pt Regular tertiaryLabel); "Date and Time
  Picker" (the 200 × 34 capsule pair at y = 9); "Info" and "Symbol" (detail
  text, a 17 pt symbol #007AFF in a 22 × 44 box, chevron); every one of these
  ends with a 38-wide reorder grabber behind a 1 pt #C6C6C8 hairline.
  "Disclosure - Expanded/Collapsed": 17 pt Semibold chevron in #0088FF.
- Leading accessories: "With Symbol" 22 pt Regular #0088FF; "With Image"
  52 × 52.
- Slide action "Large" is 50 × 68: a 50 circle plus a 13 pt Semibold label in
  secondaryLabel underneath.
- Header variants: with an image, the 42 × 42 image (radius 10) is at x = 0
  and the text at x = 52. Extra Prominent: title 22 pt Bold leading 28,
  subtitle at y = 30; with a supertitle the block is 70 tall (20 + 28 + 20).
  Trailing "Button" 44 × 44: circle filled #0088FF at about 5% (stored
  opacity 0.050842) with a 17 pt Regular symbol. "Detail + Disclosure" 60 ×
  22: "Detail" 17 pt Regular secondaryLabel and a 19 pt Semibold chevron.
  Prominent with an image: same 42 × 42, title 20 pt Semibold leading 25.

**Toggles** (`toggles.txt`): the stored radius is 15 on the 28-tall track.
The "- AX" glyphs sit on the exposed track, not on the knob: on = white bar
**1 × 10** at x = 12, centred in the 21 pt of track left of the knob; off =
ring 10 × 10 with a 1 pt border #B2B2B2 [dark #A5A5A5] at x = 46.5. (C9
described the bar as 10 × 10.) Change log 26.1.7: "Added optional
accessibility labels for toggle on and off states".

**Sliders** (`sliders.txt`): row 402 × 52 with a bottom hairline (#C6C6C8
[dark #38383A]). Track symbol 370 × 22: bar **370 × 6 at y = 8**, radius 3,
systemFill #787878 @ 0.2 [dark #787880 @ 0.36]; nine 4 × 4 tick dots at
y = 18, 41.75 apart, #3C3C43 @ 0.18 [dark #EBEBF5 @ 0.16]. Fill 6 tall,
radius 3, #0088FF [dark #0091FF]. Knob 38 × 24, radius 12, white, shadows
#000000 @ 0.12 blur 13 offset (0, 6) and #000000 @ 0.12 blur 4 offset
(0, 0.5); travel 332 (x = 0 minimum, 166 mid, 332 maximum). With glyphs:
min and max symbols 17 pt Semibold secondaryLabel in 32-wide columns at the
ends, track 282 wide at x = 44.

**Steppers** (`steppers.txt`): halves #747480 @ 0.08 [dark #767680 @ 0.18];
divider 1 × 24 at x = 45.5, #3C3C43 @ 0.3 as stored in both appearances;
glyphs 17 pt Semibold in the label colour, disabled #3C3C43 @ 0.3 [dark
#EBEBF5 @ 0.3]; pressed adds #000000 @ 0.08 in Sketch blend mode 16. Stored
radius 100 (a capsule).

**Text fields** (`textfields.txt`, page "Text Fields"): master 288 × 48, text
17 pt Medium at (16, 14), separator (16, 48) 256 × 1. Four states: Default,
Placeholder, Empty Typing, Typing (cursor after the value at x = 44). In the
example ("Examples/Text Fields/Light") the fields are 52-tall rows, four in a
radius-26 card at (16, 62), again with no navigation bar. Added in 26.1.3.

**Progress** (`progress.txt`): the bar row is **44** tall (list rows are
52) and carries the same bottom hairline as the slider row; the 6 pt bar is
at y = 19.

**Date and time pickers** (`pickers.txt`, page "Pickers")
- Compact picker: 370 wide, **corner radius 13**, the Liquid Glass Regular
  construction of alerts. Date 370 × 326 (header 40 + month 286); Time 370 ×
  52; Date and Time 370 × 378 (time row at y = 326); content inset 16.
- Header buttons: capsules 34 tall on the tertiary fill; Date 104 wide, Time
  90, 6 pt apart; 17 pt Regular at x = 12; selected label #0088FF [dark
  #0091FF]. Header label 17 pt Semibold with a 13 pt Bold chevron;
  previous and next arrows 20 pt Medium. Kit 26.1.0 "Rounded shape of date
  and time pickers".
- Month grid: weekday labels 13 pt Semibold leading 18 #BFBFBF, written in
  capitals in the kit ("SUN" … "SAT"), at y = 8; five week rows of 44 at 51
  pitch from y = 30; cells 44 × 44 at 49 pitch. Day 20 pt Regular; current day
  #0088FF; selected day 24 pt Medium #0088FF on a 44 circle of #0088FF @ 0.12;
  current and selected together 24 pt Medium white on #0088FF. (The kit's
  light "Default" cell is drawn #FF3B30 and its dark twin #FFFFFF, so the red
  is a sample artefact, not a rule.)
- Inline time row (326 × 52): label "Time" 17 pt Regular at y = 8; at x = 142
  a time capsule 74 × 36 (hour, colon and minutes 17 pt Regular) and an AM/PM
  control 100 × 36 (radius 22) with two 44 × 28 buttons: 14 pt, selected
  Semibold on white with a shadow, unselected Medium. This inner control keeps
  the pre-26.2.1 segmented style.
- Wheel time picker 393 × 215: selection band 297 × 34, #747480 @ 0.08; the
  wheel itself is a bitmap, so the kit gives no type metrics for it.
- Example ("Examples/Date and Time Picker/Light"): a four-row card at
  (16, 82) and the expanded Date and Time picker (370 × 378) at (16, 238).

**Page controls** (`pagecontrols.txt`): 393 × 44; visible dot 8 × 8 inside a
10 × 10 frame (black; unselected black @ 30%), 20 pt pitch, y = 17. "6pt" is
a 6 × 6 dot in the 10 frame and "4pt" a 4 × 4 dot in a 6 frame. With more
than eight pages the outer dots shrink (4pt, 6pt, five normal, 6pt, 4pt; 16 pt
pitch for the small ones). "With Background": a glass capsule 24 tall, radius
12, with 12 pt end padding (2 dots: 54 × 24 at y = 10).

**Badges**: app icon badge ("App Icons/ - Badge/Badge" in `system.txt`) 44 ×
24 capsule, #FF383C, count 16 pt Regular white; Activity View badge
(`activityviews.txt`) 40 × 24, same fill and type.

**Empty states** (`emptystates.txt`, three example screens 402 × 874): title
22 pt Bold, message 22 pt Medium leading 28 in secondaryLabel, 338 wide at
x = 32, centred; a primary Liquid Glass button at (36, 786), 330 to 334 wide,
52 tall, radius 60; either a 40 pt coloured symbol, or a 50 circle
(#D8D8D8 @ 0.15) holding a 21 pt Semibold symbol. (In "Title and Subtitle"
both texts are stored #3C3C43 @ 0.6.)

**Home Screen and Control Center** (`system.txt`): Home Screen search pill
78 × 30, radius 41, label 12 pt Semibold kerning −0.1; Control Center modules
68 × 68, 155 × 69 and 155 × 155, radius 34.

**Popovers, iPad only in the kit** (`popovers.txt`): body 102 × 102, radius
13, arrow 56 × 13; built from the "Thick" material fills (white @ 0.34 and
white @ 0.84), shadow #000000 @ 0.3 blur 100 offset (0, 10).

**Buttons** (`buttons.txt`): symbol 17 pt in Large and Medium, 15 pt in
Small; 4 pt between symbol and label at every size; Liquid Glass default
button radius 24. Dark values, not in C10: "Bordered" fill #EBEBF5 @ 0.30
with label #0091FF; "Bordered Secondary" fill #EBEBF5 @ 0.30 with a white
label; "Bordered Prominent" fill #0091FF; disabled fill #EBEBF5 @ 0.16 and
label #EBEBF5 @ 0.3. Destructive: "Bordered" fill #FF383C @ 0.14 with label
#FF383C [dark #FF4245 @ 0.14 and #FF4245]; its disabled fill is #747480 @
0.08 in light but **#767680 @ 0.18 in dark**, not the #EBEBF5 @ 0.16 of the
other roles.

## C17. Apple-made references for a quota card: what the kit has and lacks

Method: all 1,356 symbols in `sketch26\ios26-index.tsv`, plus a search of
every layer name in the 33 page files for timer, countdown, stopwatch,
battery, chart, graph, gauge, ring, progress, capacity, storage and meter.
Geometry below is from `sketch26\dumps\system.txt` unless named otherwise.
[high for what is present and for the stored values]

**Plainly absent from the kit**
- **No grouped list, card or example screen that pairs a large number with a
  bar.** List rows are 52 or 68 tall and carry nothing larger than 17 pt
  (C8, C16). There is no Settings-, Battery- or Storage-style example. The
  largest type in any list is the 22 pt Bold "Extra Prominent" header.
- **No countdown, timer or stopwatch.** No symbol or layer is named for one.
  The only clocks are the Lock Screen clock, the iPad analog widget below and
  text labels such as '8:26'.
- **No circular progress indicator.** The Progress Indicators page holds only
  the bar row and the spinner.
- **No battery beyond the status-bar glyph**: border 25 × 13 (1 pt at 35%
  opacity, radius 4.3), capacity 21 × 9 (radius 2.5), cap 1.33 × 4
  ("Status Bars/…/Contents - Trailing").

**What exists, with its geometry**

1. **Capacity bar in a Lock Screen widget**: "Lock Screen Widgets/Widgets/…/
   iPhone/Rectangular Text Gauge", widget 162 × 72, drawn in white over a
   wallpaper stand-in (kit swatches #366799 and #5856D6).
   - Bar: **146 × 8 at (8, 49), radius 4** (fully rounded). Track #262626;
     fill white, 73 wide in the sample, exactly half. A blur effect is stored
     on both (radius 45 and 108, type 3); I did not test how it renders.
   - Text: a 15 pt Regular symbol in an 18-wide column, then a 15 pt Semibold
     title (leading 20) at x = 28; a second line 15 pt Regular, leading 16, at
     y = 27; text block at (8, 6) 67 × 37. All white.
   - Derived proportions: bar height 8 (one ninth of the widget), bar width =
     widget width − 16, **6 pt between the text block and the bar** (the block
     ends at y = 43, the bar starts at 49), 15 pt below the bar.
   - On the Lock Screen example the widget row (342 × 72) is at (30, 214) on
     the 402 × 874 screen.
2. **Circular gauges**, 72 × 72 widgets whose circle is 58 × 58 at (7, 7):
   - "Circular Closed Gauge": full ring, outer diameter 58, **thickness 5.52**
     (inner 46.95), track #262626, fill arc white, 19 pt Semibold icon centred.
   - "Circular Open Gauge": an arc open at the bottom (stored bounding box
     58 × 50), thickness 5.52, round ends of 5.52; value '35' 17 pt Regular
     centred at (25, 23); 15 pt Semibold icon at (27.2, 47); a 5.5 white dot
     with a 9.9 halo marks the value.
   - "Circular Open Gauge 2" (arc 58 × 45): value '72' **24.5203 pt Medium**
     centred at (14.5, 12.5) in a 29 × 29 box; minimum and maximum labels
     '52' and '89' **12.2602 pt Medium** at y = 50; a 7 white dot for the
     value; a stretch of track 11.67 × 11.66 stored at 50% opacity. The label
     size is exactly half the value size.
   - "Circular Open Gauge 3": the same with one bottom label, 'AQI'.
3. **One chart**: "…/iPhone/Rectangular with Chart", 162 × 72.
   - Title row at (6, 6) 148 × 20: 12 pt Regular icon 11 wide, title 15 pt
     Bold at x = 13 after the icon, a second value 15 pt Regular right-aligned.
   - Chart area **(8, 28) 146 × 44**: a white line **3 pt** thick spanning
     y = 8 to 31 of the area; a gradient fill under it (white @ 0.34 in blend
     mode 17 plus white @ 0.84 with a blur); a baseline at y = 36 drawn as a
     1 pt white rule over a **2 pt white rule at 30%**. No axes, ticks or
     grid.
4. **Bar in a list row** (C9, C16): progress bar 370 × 6, radius 3, at y = 19
   of a 44-tall row; slider track the same 6 pt.
5. **The kit's only "number beside a bar"**: the colour picker's
   "Opacity Meter" (`colorwells.txt`, 362 × 106). Label 'Opacity' 15 pt
   Semibold at (0, 18); track 276 × 40, radius 20; 36 scrubber; value field
   **75 × 40, white, radius 20, with '100%' 17 pt Semibold** at x = 14.
6. **Large numerals on system surfaces** (the kit has no display text style,
   see C15):
   - Lock Screen clock: outlined shapes, not text. iPhone digits about 85 pt
     tall (stored path heights 84.55 to 87.41) at (196, 37) inside a
     date-and-time group of 402 × 123.41 at y = 79; date 'Tue April 1' 22 pt
     Semibold. iPad lockup 576 × 261: time 239.3 × 102, date 23 pt Medium.
     Kit 26.1.5: "Updated font for 9:41 on lock screen".
   - Widget "Tall Body": 34 pt Regular, leading 40, at (8, 26) in 162 × 72.
   - Widget "Tall Body with Icon": **43 pt Regular with leading 34** at
     (8, 26), above it a 15 pt Semibold title row at y = 6.
   - iPad "Clock Big" widget, 162 × 162: analog face 148 with numerals in
     **SF Compact Rounded Bold 19 pt** at 60% opacity.
7. **Not a gauge**: "Modular with Bar" (162 × 72) is a calendar-style event
   bar, 5 × 54 white at 90%, radius 3, at (0, 8), beside a 16 pt Semibold
   time, a 16 pt Regular title and a 15 pt line in #999999.
8. **Home Screen widget sizes** on the 402 × 874 phone (grey placeholders
   only, no content): Small 164 × 183, Medium 349 × 183, Large 349 × 383;
   icon grid 342 wide at x = 30, four columns at 92 pitch.

**Reading for a quota card** (mine, not Apple's) [medium]: the kit gives no
in-app precedent for a number-over-bar card. Apple's nearest gauge is a Lock
Screen widget: 8 pt fully rounded bar with 16 pt total side margin, 6 pt
between text and bar, all text 15 pt; a ring of thickness 5.52 on a 58 circle
(9.5%); a 3 pt chart line without axes. For a card inside an app the kit's
own building blocks are the radius-26 card, 52 and 68 pt rows, 17 pt row
text and the 6 pt progress bar.

## C18. "Could not verify", re-issued

Status of the 22 items in the draft's list after the checkpoint (C1–C17).
"Resolved" means an Apple source now states the value; "partly" says what is
left. The section named is where the answer is.

| # | Draft item | Status | Where, and what is left |
|---|---|---|---|
| 1 | UIKit accent colours for iOS 26 | Resolved | C2: the kit's swatches equal the post-iOS-26 HIG table. Left: the kit calls them "Accents/Light/8 Blue" and prints no `systemBlue`. |
| 2 | Whether label, background, fill and separator values changed | Resolved | C2: as in iOS 18, except dark quaternaryLabel 0.18 to 0.16, dark quaternaryFill base #747480 to #767680, light primaryFill written #787878. |
| 3 | Translucent separator; placeholder colour | Resolved as drawn | Separator: C2, C8. Placeholder is drawn in the tertiary label colour (C9, C16). Left: whether the runtime `placeholderText` is exactly that. |
| 4 | Increased-contrast variants of labels, backgrounds, fills, separators | Open | The kit has none (C2); the HIG gives them for accents and grays only. |
| 5 | The app default tint | Open | No Apple source states a default; see 23. |
| 6 | Tab bar metrics; tab-item maximum | Resolved / open | Metrics: C5, C16. No stated maximum; the kit ships 2 to 5 tabs. |
| 7 | 16 pt and 20 pt layout margins; readable width | Resolved / open | Margins hold for iOS 26: kit symbols "Layout Margins/iPhone (Compact Size Class)" (16) and "(Regular Size Class)" (20) on page "Kit", `dumps\kit.txt`. Readable width in points is still unpublished. |
| 8 | Inset-grouped numbers | Resolved | C8, C16. |
| 9 | Large-title metrics; title-menu chevron | Resolved / open | Metrics: C12, C16. The kit has no title-menu element. |
| 10 | Button heights, switch, segmented control, pickers, progress bar | Resolved | C9, C10, C16: content buttons 50, 34 and 28 tall; glass button 48; bar buttons 44; switch 64 × 28; segmented control 32; progress bar 6. |
| 11 | Liquid Glass parameters; the "preferred look" setting | Partly | Static design-tool values in C3 and the constructions in C10 to C13. Open: runtime behaviour, the user's setting, and the meaning of Sketch's effect codes (24). |
| 12 | Spring conversion; transition durations in ms | Open | The kit is a static document and holds no animation data. |
| 13 | CJK system font and CJK type guidance | Open | The kit adds nothing (C15). |
| 14 | Live Activity update budgets | Open | The kit has no Live Activity symbols; the Dynamic Island is only a shape in the status bar. |
| 15 | Rendering under Differentiate Without Color | Open | Nearest thing: the toggle's "- AX" variants (C9, C16). |
| 16 | Notification grouping guidance; alert anatomy | Partly | Alert anatomy: C11. Banner metrics: C14. Grouping guidance: still the HIG text only. |
| 17 | A structural spec for Settings | Open | Nearest thing: the kit's grouped-list example screen (C16). |
| 18 | What the 2026 HIG edits changed | Open | |
| 19 | HIG pages downloaded but not read | Open | The kit covers status bars (C14), the pop-up button as a list accessory (C16) and Lock Screen widgets (C17). It has no context menus, tooltips, pull-down buttons, checkboxes or radio buttons. |
| 20 | Typography before iOS 18 | Open | |
| 21 | A Wayback copy of an iOS 26 kit | Closed, moot | The kit itself was obtained (Checkpoint). |
| 22 | Chinese-edition HIG pages beyond typography | Open | |

**New open questions**
23. **Which blue is the content tint.** The kit draws list action rows, the
    info button and the trailing symbol accessory, the progress bar and the
    text cursor in #007AFF [dark #0A84FF], and segmented controls, the
    selected tab, sliders, the date picker, menus, alerts, bar buttons and the
    leading row symbol in #0088FF [dark #0091FF]. No layer is named "tint".
24. **Effect codes.** Sketch blur "type" values (0, 3, 4) and blend-mode values
    (1, 2, 4, 5, 8, 13, 15, 16, 17) are stored as numbers. "Background blur"
    for type 4 is my inference from where it appears. The CoreText feature
    types 33, 35 and 38 are likewise unnamed (C15).
25. **Tab bar bottom inset**: 21 pt in the kit's note and symbol, 24 pt in its
    example screens (C16).
26. **Kit contradictions**, where I cannot tell which value Apple intends:
    tab label weight (Semibold in light, Medium in dark); segmented label
    13.333 against 13.3333; Caption 1 emphasized (Medium in the style,
    Semibold on the page); the stepper divider stored as #3C3C43 @ 0.3 in
    dark too; the one-tab search capsule 120 wide in light and 118 in dark.
27. **Search field inside an iPhone navigation bar**: the kit has bottom
    search fields and the iPad tab-bar search only.
28. **Onboarding button**: the change log gives 48 to 52 pt, but the kit has
    no onboarding symbol. Its only 52-tall button is the stretched primary
    glass button in the Empty State examples (C16).
29. **Home Screen widget content**: the kit holds grey placeholders only
    (C17); only Lock Screen widgets have content.
30. **Kit against device**: the kit is Apple's design source, not the OS. No
    on-device measurement was made, so values such as the 1 pt separator and
    the 52 pt row are confirmed as design values only.

## C19. Design tokens (CSS), second issue

This block supersedes the first "Design tokens" block, which is left above
unchanged. Values come from KIT26 unless a comment says HIG. 1 pt is written
as 1 px. "Not published" marks a value no Apple source gives. Reference phone:
402 × 874 pt.

```css
:root {
  --font: "SF Pro", -apple-system, system-ui, sans-serif;

  /* ---------- Colour: labels (C2) ---------- */
  --label: #000000;
  --label-2: rgba(60, 60, 67, 0.60);
  --label-3: rgba(60, 60, 67, 0.30);
  --label-4: rgba(60, 60, 67, 0.18);
  /* Vibrant labels, for text inside materials: */
  --label-vibrant: #000000;  --label-2-vibrant: #999999;
  --label-3-vibrant: #BFBFBF; --label-4-vibrant: #D9D9D9;

  /* ---------- Colour: backgrounds (C2). -elevated is the set a sheet uses. */
  --bg: #FFFFFF;            --bg-elevated: #FFFFFF;
  --bg-2: #F2F2F7;          --bg-2-elevated: #F2F2F7;
  --bg-3: #FFFFFF;          --bg-3-elevated: #FFFFFF;
  --bg-grouped: #F2F2F7;    --bg-grouped-elevated: #F2F2F7;
  --card: #FFFFFF;          --card-elevated: #FFFFFF;
  --bg-grouped-3: #F2F2F7;  --bg-grouped-3-elevated: #F2F2F7;

  /* ---------- Colour: fills (C2) ---------- */
  --fill: rgba(120, 120, 120, 0.20);   /* the kit writes #787878 here */
  --fill-2: rgba(120, 120, 128, 0.16);
  --fill-3: rgba(118, 118, 128, 0.12);
  --fill-4: rgba(116, 116, 128, 0.08);
  --fill-vibrant: #CCCCCC;  --fill-2-vibrant: #E0E0E0;  --fill-3-vibrant: #EDEDED;

  /* ---------- Colour: separators (C2, C8) ---------- */
  --separator: rgba(0, 0, 0, 0.12);
  --separator-opaque: #C6C6C8;
  --separator-vibrant: #E6E6E6;

  /* ---------- Colour: accents (HIG table; KIT26 swatches are identical) ---------- */
  --red: #FF383C;  --orange: #FF8D28;  --yellow: #FFCC00; --green: #34C759;
  --mint: #00C8B3; --teal: #00C3D0;    --cyan: #00C0E8;   --blue: #0088FF;
  --indigo: #6155F5; --purple: #CB30E0; --pink: #FF2D55;  --brown: #AC7F5E;
  --gray: #8E8E93; --gray-2: #AEAEB2; --gray-3: #C7C7CC;
  --gray-4: #D1D1D6; --gray-5: #E5E5EA; --gray-6: #F2F2F7;
  /* Two blues occur in the kit (C18 item 23). --tint is the HIG "Blue". */
  --tint: #0088FF;
  --tint-rows: #007AFF;   /* list action rows, info button, trailing symbol accessory, progress bar, text cursor */

  /* ---------- Colour: labels on Liquid Glass, over bright / over dim (C3) ---------- */
  --glass-label: #1A1A1A;      --glass-label-dim: #F5F5F5;
  --glass-label-2: #727272;    --glass-label-2-dim: #8A8A8A;
  --glass-label-3: #BFBFBF;    --glass-label-3-dim: #404040;
  --glass-label-4: #D9D9D9;    --glass-label-4-dim: #262626;

  /* ---------- Type, default content size "Large" (HIG sizes and tracking,
     section 1; leading and its tight/loose variants from KIT26, C4, C15).
     Weights: Regular 400, Medium 500, Semibold 600, Bold 700. ---------- */
  --fs-large-title: 34px; --lh-large-title: 41px; --ls-large-title: 0.012em;
  --lh-large-title-tight: 39px; --lh-large-title-loose: 43px;   /* emphasized 700 */
  --fs-title-1: 28px; --lh-title-1: 34px; --ls-title-1: 0.014em;
  --lh-title-1-tight: 32px; --lh-title-1-loose: 36px;           /* emphasized 700 */
  --fs-title-2: 22px; --lh-title-2: 28px; --ls-title-2: -0.012em;
  --lh-title-2-tight: 26px; --lh-title-2-loose: 30px;           /* emphasized 700 */
  --fs-title-3: 20px; --lh-title-3: 25px; --ls-title-3: -0.023em;
  --lh-title-3-tight: 23px; --lh-title-3-loose: 27px;           /* emphasized 600 */
  --fs-headline: 17px; --lh-headline: 22px; --ls-headline: -0.026em;   /* weight 600 */
  --lh-headline-tight: 20px; --lh-headline-loose: 24px;
  --fs-body: 17px; --lh-body: 22px; --ls-body: -0.026em;
  --lh-body-tight: 20px; --lh-body-loose: 24px;                 /* emphasized 600 */
  --fs-callout: 16px; --lh-callout: 21px; --ls-callout: -0.020em;
  --lh-callout-tight: 19px; --lh-callout-loose: 23px;           /* emphasized 600 */
  --fs-subheadline: 15px; --lh-subheadline: 20px; --ls-subheadline: -0.016em;
  --lh-subheadline-tight: 18px; --lh-subheadline-loose: 22px;  /* emphasized 600 */
  --fs-footnote: 13px; --lh-footnote: 18px; --ls-footnote: -0.006em;
  --lh-footnote-tight: 16px; --lh-footnote-loose: 20px;         /* emphasized 600 */
  --fs-caption-1: 12px; --lh-caption-1: 16px; --ls-caption-1: 0;
  --lh-caption-1-tight: 14px; --lh-caption-1-loose: 18px;       /* emphasized 600 (change log 26.3.2) */
  --fs-caption-2: 11px; --lh-caption-2: 13px; --ls-caption-2: 0.006em;
  --lh-caption-2-tight: 11px; --lh-caption-2-loose: 15px;       /* emphasized 600 */
  /* Size/leading for the other content sizes (C15):
     xSmall Small Medium Large xLarge xxLarge xxxLarge | AX1 AX2 AX3 AX4 AX5
     Large Title  31/38 32/39 33/40 34/41 36/43 38/46 40/48 | 44/52 48/57 52/61 56/66 60/70
     Title 1      25/31 26/32 27/33 28/34 30/37 32/39 34/41 | 38/46 43/51 48/57 53/62 58/68
     Title 2      19/24 20/25 21/26 22/28 24/30 26/32 28/34 | 34/41 39/47 44/52 50/59 56/66
     Title 3      17/22 18/23 19/24 20/25 22/28 24/30 26/32 | 31/38 37/44 43/51 49/58 55/65
     Headline     14/19 15/20 16/21 17/22 19/24 21/26 23/29 | 28/34 33/40 40/48 47/56 53/62
     Body         14/19 15/20 16/21 17/22 19/24 21/26 23/29 | 28/34 33/40 40/48 47/56 53/62
     Callout      13/18 14/19 15/20 16/21 18/23 20/25 22/28 | 26/32 32/39 38/46 44/52 51/60
     Subheadline  12/16 13/18 14/19 15/20 17/22 19/24 21/28 | 25/31 30/37 36/43 42/50 49/58
     Footnote     12/16 12/16 12/16 13/18 15/20 17/22 19/24 | 23/29 27/33 33/40 38/46 44/52
     Caption 1    11/13 11/13 11/13 12/16 14/19 16/21 18/23 | 22/28 26/32 32/39 37/44 43/51
     Caption 2    11/13 11/13 11/13 11/13 13/18 15/20 17/22 | 20/25 24/30 29/35 34/41 40/48
     Tracking for sizes other than "Large" is in the HIG SF Pro table, not repeated here. */

  /* ---------- Layout (C18 item 7: KIT26 layout-margin symbols) ---------- */
  --layout-margin: 16px;      /* compact width */
  --layout-margin-regular: 20px;
  --tap-min: 44px;            /* HIG */
  --tap-floor: 28px;          /* HIG */

  /* ---------- Lists, inset grouped (C8, C16) ---------- */
  --card-radius: 26px;
  --card-gap: 20px;
  --row-height: 52px;
  --row-height-large: 68px;
  --row-inset: 16px;                 /* leading accessory in, trailing block out */
  --row-title-y: 15px;               /* 17 px Regular, leading 22 */
  --row-subtitle-y: 36px;            /* 15 px Regular, tight leading 18 */
  --row-leading-symbol-size: 22px;
  --row-leading-image-size: 52px;
  --accessory-size: 17px;            /* detail, chevron, info, checkmark symbols */
  --separator-inset-trailing: 16px;
  --header-height: 42px;             /* 17 px Semibold, secondaryLabel */
  --header-height-prominent: 45px;   /* 20 px Semibold, label */
  --header-height-extra-prominent: 48px;  /* 22 px Bold, label */
  --header-text-y: 10px;
  --header-image-size: 42px; --header-image-radius: 10px;
  --footer-height: 30px;             /* 13 px Regular, tight leading 16, text at y = 8 */
  --swipe-action-size: 52px; --swipe-action-radius: 26px; --swipe-action-gap: 10px;
  --edit-control-size: 22px;
  --progress-row-height: 44px;

  /* ---------- Tab bar, iPhone (C5, C16) ---------- */
  --tabbar-height: 62px;
  --tabbar-inset: 21px;       /* left, right and bottom of its symbol; 24px to the screen edge in the kit's examples */
  --tabbar-item-width: 82.5px; /* 4 tabs; 66 for 5 tabs, 86.667 for 3, 93 for 2 */
  --tabbar-icon-size: 18px;
  --tabbar-label-size: 10px;  /* Semibold */
  --tabbar-label-tracking: -0.1px;
  --tabbar-pill-width: 80px; --tabbar-pill-radius: 27px;
  --tabbar-search-button: 62px; --tabbar-search-gap: 8px;
  --tabbar-search-field-height: 48px; --tabbar-search-field-inset: 8px;

  /* ---------- Controls (C9, C10, C16) ---------- */
  --switch-width: 64px; --switch-height: 28px;
  --switch-knob-width: 39px; --switch-knob-height: 24px; --switch-knob-radius: 13px;
  --switch-knob-x-off: 2px;  --switch-knob-x-on: 23px;
  --switch-on: #34C759; --switch-off: rgba(60, 60, 67, 0.30);
  --segment-height: 32px; --segment-radius: 22px;
  --segment-padding: 2px; --segment-gap: 4px;
  --segment-font-size: 13.333px; --segment-lh: 18px; --segment-tracking: -0.4px;
  --segment-bar-item-height: 36px; --segment-bar-font-size: 14px; --segment-bar-padding: 8px;
  --progress-height: 6px; --progress-radius: 3px;
  --spinner-small: 22px; --spinner-large: 30px;
  --slider-row-height: 52px; --slider-knob-width: 38px; --slider-knob-height: 24px;
  --stepper-width: 92px; --stepper-height: 32px;
  --field-height: 48px;              /* 52px as a row of a grouped list */
  --field-cursor-width: 2px; --field-cursor-height: 22px;
  --pagecontrol-height: 44px; --pagecontrol-dot: 10px; --pagecontrol-pitch: 20px;
  --button-large-height: 50px; --button-large-pad: 20px;
  --button-medium-height: 34px; --button-medium-pad: 12px;
  --button-small-height: 28px; --button-small-pad: 10px;
  --button-symbol-gap: 4px;
  --button-glass-height: 48px; --button-glass-pad: 20px; --button-glass-radius: 24px;
  --bar-button-top: 44px; --bar-button-bottom: 48px; --bar-button-close-small: 34px;
  --bar-button-group-gap-top: 20px; --bar-button-group-gap-bottom: 18px;  /* between 36 px contents */

  /* ---------- Sheets (C11) ---------- */
  --sheet-radius: 34px; --sheet-inset: 6px; --sheet-full-top-radius: 38px;
  --sheet-bar-height: 70px; --sheet-button: 44px;
  --sheet-grabber-width: 36px; --sheet-grabber-height: 4px;  /* the change log says 60 pt wide */

  /* ---------- Alerts and action sheets (C11) ---------- */
  --alert-width: 300px; --alert-radius: 34px;
  --alert-button-height: 48px; --alert-button-radius: 24px;
  --alert-button-pad: 16px; --alert-margin: 14px;
  --alert-button-gap: 8px; --alert-stack-gap: 12px; --alert-text-inset: 22px;
  --action-sheet-width: 260px; --action-sheet-button-height: 48px; --action-sheet-gap: 10px;

  /* ---------- Menus (C13) ---------- */
  --menu-width: 250px; --menu-radius: 32px; --menu-padding: 10px;
  --menu-item-height: 42px; --menu-item-height-subtitle: 60px;
  --menu-section-height: 29px; --menu-separator-height: 21px;

  /* ---------- Navigation bar and bottom toolbar (C12, C16) ---------- */
  --navbar-height: 54px; --navbar-button: 44px; --navbar-side-inset: 16px;
  --navbar-large-height: 105px;      /* 44 + 10 + 41 + 10 */
  --navbar-large-subtitle-height: 125px;
  --toolbar-bottom-height: 56px; --toolbar-bottom-button: 48px; --toolbar-bottom-inset: 28px;
  --toolbar-search-width: 346px;     /* 286px beside a button */

  /* ---------- System chrome (C14) ---------- */
  --statusbar-height: 62px;
  --home-indicator-width: 144px; --home-indicator-height: 5px;
  --notification-width: 370px; --notification-radius: 22px;
  --badge-height: 24px;              /* 44px wide with "247", 40px in the Activity View */

  /* ---------- Component colours, light (C8 to C13, C16) ---------- */
  --selection: #E5E5EA;                         /* swipe selection pill (gray5) */
  --tab-pill: rgba(120, 120, 128, 0.16);
  --segment-track: rgba(118, 118, 128, 0.12);
  --segment-selected: #FFFFFF;
  --segment-bar-selected: #E0E0E0;
  --segment-shadow: 0 2px 20px rgba(0, 0, 0, 0.06);
  --progress-track: rgba(120, 120, 120, 0.20);
  --progress-fill: #007AFF;
  --slider-fill: #0088FF;
  --slider-tick: rgba(60, 60, 67, 0.18);
  --stepper-fill: rgba(116, 116, 128, 0.08);
  --field-placeholder: rgba(60, 60, 67, 0.30);
  --field-underline: #E6E6E6;
  --button-fill: rgba(118, 118, 128, 0.12);
  --button-label: #0088FF;
  --button-prominent: #0088FF;
  --button-secondary-label: #000000;
  --button-destructive-fill: rgba(255, 56, 60, 0.14);
  --button-destructive-label: #FF383C;
  --button-destructive-prominent: #FF383C;
  --button-disabled-fill: rgba(116, 116, 128, 0.08);      /* every style, light */
  --button-disabled-label: rgba(60, 60, 67, 0.30);
  --row-action: #007AFF; --row-action-destructive: #FF3B30;
  --row-action-disabled: rgba(60, 60, 67, 0.30);
  --swipe-action-bg: #8E8E93;
  --bar-text: #4C4C4C; --bar-symbol: #1A1A1A;
  --bar-selected: #0088FF;
  --bar-disabled-symbol: #BFBFBF; --bar-disabled-text: rgba(60, 60, 67, 0.30);
  --overlay-alert-menu: rgba(41, 41, 58, 0.23);  /* #29293A at 23% */
  --sheet-dim: rgba(0, 0, 0, 0.20);
  --sheet-title: #1A1A1A;
  --menu-line: #E6E6E6; --menu-muted: #BFBFBF; --menu-subtitle: #999999;
  --hairline: #C6C6C8;                          /* 1 px under slider and progress rows */

  /* ---------- Liquid Glass as KIT26 constructs it (C3, C10 to C13).
     Static design-tool values; the real material is dynamic. ---------- */
  --glass-blur-small: 6px;        /* buttons, tab bar, segmented control in a bar */
  --glass-blur-medium: 10px;      /* alerts, menus, sheets, compact date pickers */
  --glass-fill: rgba(255, 255, 255, 0.40);
  --glass-cap: #FAFAFA;           /* second fill layer; its blend mode is not exported */
  --glass-fill-medium: rgba(255, 255, 255, 0.70);
  --glass-fill-dock: rgba(255, 255, 255, 0.20);
  --glass-fill-tinted: rgba(255, 255, 255, 0.40);   /* layer style (C3); the tinted button symbol stores 0.70 (C10) */
  --glass-fill-clear: rgba(255, 255, 255, 0.25);
  --glass-fill-lockscreen-time: rgba(255, 255, 255, 0.50);
  --glass-tint: #0091FF;          /* the "Tint" layer of a prominent button */
  --glass-shadow: 0 8px 40px rgba(0, 0, 0, 0.12);
  --glass-inner: inset 0 0 1px 1px rgba(0, 0, 0, 0.20);
  --glass-inner-medium: inset 0 0 8px 1px rgba(0, 0, 0, 0.20);
  /* Rims as stored, given as numbers because the export drops blend modes
     and I did not test a CSS rendering: #4C4C4C, blur 0.25, offsets (-2,-2)
     and (2,2), spread -2; highlight #FFFFFF at 70%, blur 0.25, offset (2,2),
     spread -2. Alerts and menus: rims #1A1A1A, blur 2, offsets (-1,-1) and
     (1,1). */
  --glass-dock-shadow: 0 2px 25px rgba(0, 0, 0, 0.16);
  --scroll-edge-top-height: 167px;   /* soft, under a large-title bar (stored 100 × 184) */
  --scroll-edge-bottom-height: 105px; /* soft, above a bottom toolbar (stored 100 × 132) */
  /* Scroll edge construction: zoom blur radius 90 masked by a gradient (#D8D8D8
     at 90%) plus a progressive blur of 4.5; the hard style is a zoom blur of
     45 with a 1 px rgba(0,0,0,0.12) line at its edge. */
  /* Older materials (C2): fills only, first value is the main layer.
     Thick rgba(255,255,255,0.34) + rgba(255,255,255,0.84); Regular 0.25 + 0.60;
     Thin 0.05 + 0.40; Ultrathin 0.07 + 0.03. Popovers (iPad) use Thick. */

  /* ---------- Motion: SwiftUI spring presets (section 6; KIT26 has no animation data) ---------- */
  --spring-smooth: 0.5s bounce 0;
  --spring-snappy: 0.5s bounce 0.15;
  --spring-bouncy: 0.5s bounce 0.3;
  --spring-interactive: 0.15s;
  /* .spring(response:dampingFraction:) defaults: response 0.5, damping 0.825 */
}

@media (prefers-color-scheme: dark) {
  :root {
    --label: #FFFFFF;
    --label-2: rgba(235, 235, 245, 0.60);
    --label-3: rgba(235, 235, 245, 0.30);
    --label-4: rgba(235, 235, 245, 0.16);   /* 0.18 before iOS 26 */
    --label-vibrant: #FFFFFF;  --label-2-vibrant: #999999;
    --label-3-vibrant: #404040; --label-4-vibrant: #262626;

    --bg: #000000;            --bg-elevated: #1C1C1E;
    --bg-2: #1C1C1E;          --bg-2-elevated: #2C2C2E;
    --bg-3: #2C2C2E;          --bg-3-elevated: #3A3A3C;
    --bg-grouped: #000000;    --bg-grouped-elevated: #1C1C1E;
    --card: #1C1C1E;          --card-elevated: #2C2C2E;
    --bg-grouped-3: #2C2C2E;  --bg-grouped-3-elevated: #3A3A3C;

    --fill: rgba(120, 120, 128, 0.36);
    --fill-2: rgba(120, 120, 128, 0.32);
    --fill-3: rgba(118, 118, 128, 0.24);
    --fill-4: rgba(118, 118, 128, 0.18);    /* base was #747480 before iOS 26 */
    --fill-vibrant: #333333;  --fill-2-vibrant: #1F1F1F;  --fill-3-vibrant: #121212;

    --separator: rgba(255, 255, 255, 0.12);
    --separator-opaque: #38383A;
    --separator-vibrant: #1A1A1A;

    --red: #FF4245;  --orange: #FF9230;  --yellow: #FFD600; --green: #30D158;
    --mint: #00DAC3; --teal: #00D2E0;    --cyan: #3CD3FE;   --blue: #0091FF;
    --indigo: #6D7CFF; --purple: #DB34F2; --pink: #FF375F;  --brown: #B78A66;
    --gray: #8E8E93; --gray-2: #636366; --gray-3: #48484A;
    --gray-4: #3A3A3C; --gray-5: #2C2C2E; --gray-6: #1C1C1E;
    --tint: #0091FF;  --tint-rows: #0A84FF;

    --switch-on: #30D158; --switch-off: rgba(235, 235, 245, 0.30);
    --selection: #2C2C2E;
    --tab-pill: rgba(120, 120, 128, 0.32);
    --segment-track: rgba(118, 118, 128, 0.24);
    --segment-selected: rgba(255, 255, 255, 0.27);
    --segment-bar-selected: #1F1F1F;
    --progress-track: rgba(120, 120, 128, 0.36);
    --progress-fill: #0A84FF;
    --slider-fill: #0091FF;
    --slider-tick: rgba(235, 235, 245, 0.16);
    --stepper-fill: rgba(118, 118, 128, 0.18);
    --field-placeholder: rgba(235, 235, 245, 0.30);
    --field-underline: #1A1A1A;
    --button-fill: rgba(235, 235, 245, 0.30);
    --button-label: #0091FF;
    --button-prominent: #0091FF;
    --button-secondary-label: #FFFFFF;
    --button-destructive-fill: rgba(255, 66, 69, 0.14);
    --button-destructive-label: #FF4245;
    --button-destructive-prominent: #FF4245;
    --button-destructive-disabled-fill: rgba(118, 118, 128, 0.18);
    --button-disabled-fill: rgba(235, 235, 245, 0.16);    /* default role */
    --button-disabled-label: rgba(235, 235, 245, 0.30);
    --row-action: #0A84FF; --row-action-destructive: #FF453A;
    --row-action-disabled: rgba(235, 235, 245, 0.30);
    --bar-text: #C2C2C2; --bar-symbol: #F5F5F5;
    --bar-selected: #0091FF;
    --bar-disabled-symbol: #404040; --bar-disabled-text: rgba(235, 235, 245, 0.30);
    --sheet-dim: rgba(0, 0, 0, 0.48);
    --sheet-title: #F5F5F5;
    --card-full-sheet: #1C1C1E;           /* full-height sheet fill */
    --menu-line: #1A1A1A; --menu-muted: #404040;
    --hairline: #38383A;

    --glass-fill: rgba(0, 0, 0, 0.40);
    --glass-cap: #1A1A1A;
    --glass-fill-medium: rgba(0, 0, 0, 0.40);   /* cap #121212 */
    --glass-blur-medium: 8px;
    --glass-fill-dock: rgba(0, 0, 0, 0.10);
    --glass-fill-tinted: rgba(255, 255, 255, 0.70); /* layer style (C3); the tinted button symbol stores 0.78 (C10) */
    --glass-shadow: 0 8px 40px rgba(0, 0, 0, 0.16);
    /* Dark rims: as light, plus a second pair #1A1A1A at (-1,-1) and (1,1). */
  }
}

/* Increase Contrast: only accents and grays are published (HIG). KIT26 has
   no increased-contrast labels, backgrounds, fills or separators (C18 item 4). */
@media (prefers-contrast: more) {
  :root {
    --red: #E9152D;  --orange: #C55300;  --yellow: #A16A00; --green: #008932;
    --mint: #008575; --teal: #008198;    --cyan: #007EAE;   --blue: #1E6EF4;
    --indigo: #564ADE; --purple: #B02FC2; --pink: #E7124D;  --brown: #956D51;
    --gray: #6C6C70; --gray-2: #8E8E93; --gray-3: #AEAEB2;
    --gray-4: #BCBCC0; --gray-5: #D8D8DC; --gray-6: #EBEBF0;
    --tint: #1E6EF4;
  }
}
@media (prefers-contrast: more) and (prefers-color-scheme: dark) {
  :root {
    --red: #FF6165;  --orange: #FFA056;  --yellow: #FEDF43; --green: #4AD968;
    --mint: #54DFCB; --teal: #3BDDEC;    --cyan: #6DD9FF;   --blue: #5CB8FF;
    --indigo: #A7AAFF; --purple: #EA8DFF; --pink: #FF8AC4;  --brown: #DBA679;
    --gray: #AEAEB2; --gray-2: #7C7C80; --gray-3: #545456;
    --gray-4: #444446; --gray-5: #363638; --gray-6: #242426;
    --tint: #5CB8FF;
  }
}

.numeral { font-variant-numeric: tabular-nums; }  /* monospacedDigit(); KIT26 itself sets no numeral in tabular digits (C15) */
```

Still not published by Apple, after KIT26: increased-contrast values for
labels, backgrounds, fills and separators; the default app tint; the user's
"Liquid Glass" appearance setting and the material's runtime behaviour;
transition durations; readable width in points; an iOS tab-item maximum;
CJK type guidance; Live Activity update budgets. All are in C18.

## Reference files used in C15 to C19

All under
`C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\hig\sketch26\`
(untrusted data; read only, nothing executed from there):
- `Apple-iOS-26-UI-Kit.sketch`; `unpacked\` with `document.json` (font list),
  `pages\` (33 page JSON files), `fonts\` (7 font files bundled with the kit);
  `ios26-index.tsv` (1,356 symbol masters).
- `dumps\` (26 text dumps, one per component page): `activityviews`,
  `alerts`, `buttons`, `colorwells`, `emptystates`, `faceid`, `kit`, `lists`,
  `menus`, `pagecontrols`, `pickers`, `popovers`, `progress`, `segmented`,
  `sheets`, `sidebars`, `sliders`, `steppers`, `system`, `tabbars`,
  `textfields`, `toggles`, `toolbars`. Three are empty ("# hits: 0"):
  `colors`, `materials`, `textstyles`. There is no dump for the Keyboards page.
- `ios26-styles-dump.txt` (swatches, layer styles, 105 text styles);
  `ios26-changelog.txt` (page "Change Log");
  `ios26-textstyles-page.txt` and `ios26-dynamictype-raw.txt` (page "Text
  Styles and Dynamic Type"); `tokens-flat.txt` and
  `tokens-dtcg-2025-10.json` (DTCG export).
- Where C15 to C19 cite a page file directly, a small read-only JSON walker
  was run over `unpacked\pages\*.json` (Python in isolated mode, script fed on
  standard input, data path passed as an argument).
- Four Apple DocC pages were fetched to check the CoreText constant names
  (`kNumberSpacingType`, `kCaseSensitiveLayoutType`, `kUpperCaseType`,
  `kMonospacedNumbersSelector` under
  `https://developer.apple.com/documentation/coretext/`); each gives a
  declaration and no number. The copies were discarded.
