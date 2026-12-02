# Research: how Apple's own software presents quota, countdown, usage and status information

Research ran 2026-11-25 and 2026-11-26. Every claim carries a source URL and a confidence
tag (high = primary source states it directly or the cited Apple image shows it;
medium = inferred from a primary source, or measured by eye from a screenshot;
low = weak or unresolved). Sources are Apple's iPhone User Guide (iOS 26 and iOS 27
editions), Apple Support articles and their screenshots (support.apple.com,
cdsassets.apple.com), apple.com and Apple Newsroom, the Human Interface Guidelines
(HIG), Apple's API documentation (DocC JSON behind developer.apple.com), Apple Design
Resources and the Apple Style Guide. No third-party source is relied on for any claim.

This report is a pattern catalogue. It does not design glm-quota-notify; it only points
at the Apple screens that are the closest reference for each kind of information.
Domain terms follow `GLOSSARY.md` (Usage Credit, Five-Hour Window, Weekly Cycle,
Peak Hours, Reset Card, Card Validity Period, Burn Rate, Wasted Credits, Lead Time,
Alert Threshold, Watch Mode, Monitoring Mode, Monitored Key).

**Scope note the brief did not anticipate.** The brief names iOS 26 as the current
design language. As of 2026-11-25 Apple's live iPhone User Guide and apple.com/os/ios
default to **iOS 27** [high]: every guide link on
https://support.apple.com/guide/iphone/welcome/ios points into `/27/ios/27`, and
https://www.apple.com/os/ios/ is titled "OS - iOS 27". Apple positions iOS 27 as a
refinement, not a new language: "Updates to Liquid Glass ensure exceptional readability
with more uniform refraction and improved contrast. App icons are sharper and more
detailed. And a new slider lets you easily customize how Liquid Glass looks, from
ultraclear to fully tinted." (https://www.apple.com/os/ios/) [high]. Both editions
were captured; file names carry `ios26` / `ios27` and each anatomy says which it shows.
The HIG Live Activities page was last changed "October 13, 2026"
(https://developer.apple.com/design/human-interface-guidelines/live-activities) [high].

Images: `C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\apple-apps\`
(all Apple-hosted originals; none is a browser capture; nothing in the folder was
executed). "viewed" = inspected at full size; "alt text" = described only from Apple's
own alt text and a reduced thumbnail. Appendix A lists every file.

## Coverage map: information to present, closest Apple references

| Information to present | Closest Apple reference (image) | Section |
|---|---|---|
| Remaining percentage of an allowance | Battery charge card `settings-battery-charging-slow-charger.png`; Time Allowances `screentime-child-time-allowances-ios27.png`; Storage `settings-iphone-storage-ios27.png` | A2.2, A1.4, A4.1 |
| Countdown to reset time | Flight Live Activity `newsroom-ios26-live-activities.jpg`; Now Playing bar `newsroom-ios16-lock-screen-now-playing.jpg`; Timer sheet `clock-timers-add-timer.png` | A3.4, A3.1 |
| Consumption speed / will-it-last verdict | Battery "Daily Usage" sentence `settings-battery-usage-main.png`; Weather headline `hig-chart-weather-summary.png`; Screen Time trend badge `screentime-weekly-report-ios18-edition.png` | A2.1, A6.5, A1.2 |
| Peak Hours periods | Screen Time Schedule rows `screentime-schedule-ios27.png` | A1.5 |
| Reset Cards with expiry countdowns | Wallet passes/order tracking `newsroom-ios16-order-tracking-dashboard.jpg`; Upcoming Payments `wallet-apple-cash-card.png` | A5 |
| Daily consumption history | Battery 8-day bars `settings-battery-usage-selected-day.png`; Screen Time 7-day bars `screentime-weekly-report-ios26.png` | A2.4, A1.1 |
| Wasted Credits by cause | iPhone Storage segmented bar `hig-chart-iphone-storage-stacked-bar.png`; Battery per-app breakdown `settings-battery-usage-main.png` | A4.1, A2.1 |
| Several labeled Monitored Keys | Screen Time "Devices" scope `screentime-weekly-report-ios26.png`; Stocks watchlist switcher `stocks-title-menu-watchlists.png`; Passwords "Shared Groups" `passwords-home.png` | A8 |
| Freshness ("last updated", server clock) | "Updated today at 9:21 AM" `screentime-weekly-report-ios26.png` (A1.1); "Updated 30 min ago" (A3.4); "Last Charged to 100%: now" (A2.3) | A1.1, A3.4, A2.3 |
| Monitoring status | Battery status lines `settings-battery-charging-slow-charger.png`; Low Power Mode yellow battery `settings-battery-low-power-mode-on-ios26.png` | A2.2, A2.6, B2 |

---

# Part A — Screen anatomies

Each entry records (a) image, (b) layout top to bottom with relative sizes, (c) number
and unit formatting exactly as printed, (d) label and caption wording, (e) colour use,
(f) bars and charts. Sizes are multiples judged by eye from the screenshot [medium].

## A1. Screen Time

### A1.1 Weekly report, iOS 26 — viewed
Image: `screentime-weekly-report-ios26.png`. Source:
https://support.apple.com/guide/iphone/get-started-with-screen-time-iphbfa595995/26/ios/26
- (b) Glass circular Back button; centred title = device name "Danny's iPhone"; trailing
  glass pill "Devices" (scope switch for devices). Segmented control Week | Day. Section
  header "Screen Time" (gray, outside the card). One white card: gray label "Daily
  Average" → hero duration → 7-day stacked bar chart → three-column category legend →
  hairline divider → row "Total Screen Time … 20h 19m". A gray caption *outside* the
  card: "Updated today at 9:21 AM". Section "Most Used" with a blue text button "Show
  Categories" at its trailing edge. List rows: app icon, bold name, thin proportional
  gray bar with gray duration at its end, chevron.
  Sizes: hero duration ≈ 2.5× label height; chart ≈ 1.3× hero height; legend, rows and
  caption at body size.
- (c) "6h 46m", "19h 12m", "14h 30m", "30m", "20h 19m", "17h 36m", "14h 29m", "1h 36m",
  "1h 4m" — digit + abbreviated unit + space; leading zero dropped; hours and minutes
  only; a bare "30m" when hours are zero.
- (d) "Daily Average", "Total Screen Time", "Most Used", "Show Categories",
  "Updated today at 9:21 AM", "Devices", "Week", "Day".
- (e) Category hues (blue, light blue, orange) appear only in the bars and in the legend
  labels. Values, caption, list bars and durations are gray; the two buttons are blue.
  Non-neutral area is a small fraction of the screen.
- (f) Stacked vertical bars with rounded tops, no track, faint horizontal gridlines, a
  dashed green "avg" line with "avg" label at the right edge, right-hand axis labels
  "12h" (top) and "0" (bottom), weekday letters S M T W T F S under the bars, no value
  labels on bars. List bars: hairline light-gray track, light-gray fill, no axis.
- Guide facts: categories are assigned automatically ("Entertainment", "Creativity");
  "activity that doesn't fit into a category may appear grey"; swipe left/right for
  history; "See All App & Website Activity" then "Devices" selects the device
  (same URL) [high].

### A1.2 Weekly report, iOS 18 edition — viewed (for comparison)
Image: `screentime-weekly-report-ios18-edition.png`. Source:
https://support.apple.com/guide/iphone/get-started-with-screen-time-iphbfa595995/18.0/ios/18.0
- Same skeleton, with differences that show what changed between editions: text Back
  button "< Back" instead of a glass circle; uppercase headers and buttons ("SCREEN
  TIME", "MOST USED", "SHOW THIS WEEK", "SHOW CATEGORIES") where iOS 26 uses title case;
  label "Last Week's Average" with a trend badge at the right: down-arrow icon in a gray
  circle + "19% from last week"; left-aligned axis "6h"/"0".
- Pattern: direction is carried by an icon, magnitude by a bare percent; the sentence
  "from last week" is in gray at body size.

### A1.3 Main screen, iOS 27 — viewed
Images: `screentime-daily-average-ios27.png`, `screentime-settings-ios27.png`. Source:
https://support.apple.com/guide/iphone/set-up-screen-time-for-yourself-iphbfa595995/27/ios/27
- (b) Glass Back circle; glass "person+" circle at the right; no nav title. Hero card:
  app icon, bold "Screen Time", gray description, blue "Learn More..." link. Card
  "Daily Average" with a chevron: gray label, hero "35m", 7-day bars, gray "avg" line.
  Section "Limits & Restrictions": rows with coloured rounded icons, bold name, gray
  status value, chevron.
- (c) "35m"; axis "2h", "1h", "avg", "0s" (note the unit letter on both bounds).
- (d) Status values exactly as printed: "Unrestricted", "Everyone", "On", "Not Set Up",
  "Manage Restrictions" (other capture: "Apps & Websites — Unrestricted",
  "Allowed Contacts — Everyone", "Always Allowed", "Screen Time Schedule — Not Set Up",
  "Time Allowances — Not Set Up").
- (e) Single accent: bars are one blue; days without data are thin pale ticks; the
  category icons carry the only other colour.
- (f) Unstacked bars, rounded tops, gray average line, right-hand axis; guide: "Tap
  Screen Time, then tap Daily Average. Tap Week … or tap Day"; scrolling shows "Pickups
  and Notifications" reports [high].
- Marketing statement: "Screen Time offers an at-a-glance view of their kids' average
  device usage and top apps" (https://www.apple.com/newsroom/2026/09/major-updates-for-apples-software-platforms-are-now-available/) [high].

### A1.4 Allowances (the quota analogue), iOS 27 — viewed
Images: `screentime-child-time-allowances-ios27.png` (adult own-device variant
`screentime-time-allowances-ios27.png`), `ios27-screentime-time-allowances-marketing.jpg`,
zh-CN pair `zhcn-screentime-child-time-allowances-ios27.png`. Sources:
https://support.apple.com/guide/iphone/set-schedules-and-time-allowances-iphb0c7313c9/27/ios/27 ;
https://support.apple.com/en-us/105121 ; https://support.apple.com/en-us/108806
- (b) Hero card (orange hourglass icon, "Time Allowances", gray description, "Learn
  more...", divider, row "Manage Categories" with four category icons and chevron).
  Section "Shared Time Allowance". One card: ⓘ at top right; centred hero value; a
  slider with fine tick dots and the current value printed under the knob; a status row
  with a check icon; hairline divider; one row per category (coloured icon, bold name,
  gray limit line, "− | +" stepper pill at the trailing edge).
  Sizes: hero value ≈ 2× body; slider full card width; status row at body size, gray.
- (c) Hero "Unlimited" or "1 hr" (child capture), "1h 30m" (marketing crop), "35m"-style
  never mixed here. Category lines "Up to 1 hr", "Up to 30 min", "Up to 7 hr", "Up to
  45 min". Slider end label "2 hr".
- (d) "Within General Guidance" (with ✓). Guide: "You can use apps within each category
  until they reach either the category's allowance or the daily total." [high].
- (e) Orange is the feature tint (hero icon); slider fill is blue; steppers gray;
  category icons red, purple, cyan.
- (f) Slider: thin track, blue fill up to the knob, white round knob, small value label
  under the knob.
- Observation: Apple prints the *word* "Unlimited" in the hero when there is no cap, and
  an abbreviated quantity when there is — the same slot holds both.

### A1.5 Schedule with time windows, iOS 27 — viewed
Image: `screentime-schedule-ios27.png` (child "add schedule" capture
`screentime-child-schedule-add-days-ios27.png`, alt text). Source: as A1.4.
- (b) Hero card with a green "Schedule" toggle inside it. Section "Allowed on Weekdays"
  with blue "Edit" at the trailing edge. Card rows: bold window name, gray time range
  beneath, category icons at the trailing edge; last row of the card is a blue text
  action "Add Time Window".
- (c) "6AM – 9AM", "9AM – 5PM", "5PM – 6PM", "6PM – 9PM" (no space before AM/PM,
  spaced en dash).
- (d) "Before work", "During work", "Dinner", "Evening", "Add Time Window", "Edit".
- (e) Neutral; colour only in the category icons and the green toggle.

### A1.6 Per-app usage, iOS 27 — viewed
Image: `screentime-child-app-details-launch-time-ios27.png` (zh-CN
`zhcn-screentime-child-app-details-launch-time-ios27.png`). Source:
https://support.apple.com/en-us/125399
- (b) Nav: Back, app icon centred above the app name as title. Card: gray "Total Usage",
  hero "4m". Section "Time Allowance": card with category icon, bold "Games", gray
  "Up to 45 min", cluster of app icons + ⓘ at the trailing edge, divider, blue text
  "Move to New Category". Gray footnote sentence (outside the card) explaining that the
  allowance is changed per category. Card "App Age Rating — 13+ ⓘ". Card with a single
  blue text action "Block App".
- (c) "4m" (zh-CN capture: "37 秒").
- (e) Blue only for actions and icons; everything else neutral.

### A1.7 "Apps & Websites" list and scope switch, iOS 27 — viewed
Image: `screentime-child-apps-websites-allowed-blocked-ios27.png`. Source:
https://support.apple.com/en-us/105121
- Hero card (icon, title, two-sentence description) → row "Restrictions — Ask to Buy
  On, Approved… ›" (gray status value) → segmented "Allowed | Blocked" → alphabetic
  section letters "A", "B" with one white card per app row.
- This is Apple's list for "which items are restricted": scope via a segmented control,
  status via a gray value line, items sorted alphabetically.

### A1.8 Limit states — text verified, screen not captured (IN PROGRESS)
Verified wording (https://support.apple.com/guide/iphone/set-schedules-with-screen-time-iphb0c7313c9/26/ios/26
and …/respond-to-a-screen-time-request-iph74e434e84/26/ios/26) [high]:
- "By default, Screen Time limits can be ignored once reached."
- With a passcode and "Block at Downtime" on: "restricted apps can't be opened during
  downtime—they appear dimmed with an hourglass icon. When Block at Downtime is off, you
  see a reminder that it's downtime, but you can choose to continue using the apps."
- "When you schedule downtime, a 5-minute reminder is sent before downtime begins."
- Child side: the request is called "Ask for More Time" (section "Ask For More Time
  Requests", image alt). Parent side options: "Approve for 15 minutes", "Approve for an
  hour", "Approve all day", "Approve Request", "Don't Approve".
- Request message as delivered in Messages: `ask-to-buy-message-request-ios27.png` —
  bold "Request from Will", body "Will asked for an exception to get "MARVEL Strike
  Force: Squad RPG" for free from the App Store. It's rated 13+ and restricted on their
  device.", one button row "Review the request ›", timestamp "Today 9:30 AM".
- Marketing card `ios27-screentime-parental-controls-marketing.jpg`: avatar, name
  "Chris ›", gray "Cupertino, CA", three white cards each with a blue glyph and a
  two-line label: "Pause Device Use", "Allow Unlimited Use", "Change Schedule".
- Not yet found on a primary page: the on-device "limit reached" sheet and its exact
  button labels ("Time's Up", "Ignore Limit" appear only on third-party pages).

---

## A2. Battery (Settings > Battery)

### A2.1 Daily Usage, iOS 26 — viewed
Images: `settings-battery-usage-main.png` (guide), `settings-battery-daily-usage-ios26.png`
(support article, full page top), zh-CN `zhcn-settings-battery-usage-main.png`. Sources:
https://support.apple.com/guide/iphone/understand-iphone-battery-usage-health--iphd453d043a/26/ios/26 ;
https://support.apple.com/en-us/102432
- (b) Glass Back, title "Battery". [Optional charge-state card — A2.2.] Section "Daily
  Usage". Card: a bold verdict *sentence* at the top (this is the hero, not a number) →
  hairline divider → two stacked label/value pairs side by side ("Average" gray over
  "40%" gray; "Today" blue over "42%" blue) → 8-day bar chart → legend row of two gray
  dots → sub-header "App and System Activity" → three rows → row "View All Battery
  Usage ›". Separate card "Battery Health — Normal ›".
  Sizes: verdict at body size, semibold; numerals ≈ 1.5× body; chart ≈ 2× numerals.
- (c) "40%", "42%", "10%", "9%", "8%", "On screen: 1h", "On screen: 33m",
  "Background: 16m", "by 9:41 AM".
- (d) "You're using a similar amount of battery today as you usually do by 9:41 AM.",
  "Average", "Today", "All Day", "Daily by 9:41 AM", "App and System Activity",
  "View All Battery Usage", "Battery Health", "Normal".
- (e) Blue = today; grays = history and average; orange = the "higher usage" state.
  Guide: "Similar or lower usage: … (in blue) … iPhone highlights the top three apps";
  "Higher usage: … (in orange) … highlights the top three apps or system activities that
  may explain the increase" [high].
- (f) Bars: light-gray full-day bar with a darker-gray "so far" portion, today solid
  blue; horizontal gray "Average" line with its label at the right; weekday letters
  below; no y-axis on this card; legend "● All Day ● Daily by 9:41 AM".

### A2.2 Charge-state card, iOS 26 — viewed
Images: `settings-battery-charging-slow-charger.png`, `settings-battery-charge-limit-card.png`,
`status-bar-battery-charging-icon.png` (alt text), zh-CN `zhcn-settings-battery-charging-slow-charger.png`,
`zhcn-settings-battery-charge-limit-card.png`. Source:
https://support.apple.com/guide/iphone/charge-the-battery-iph63eecc618/26/ios/26 ;
https://support.apple.com/guide/iphone/set-a-charge-limit-iph0777c60aa/26/ios/26
- (b) First card on the page, no section header: large percentage (≈ 2× body) at the
  leading edge, ⓘ at the trailing edge; status line "bolt glyph + short label" at the
  leading edge and the target "100%" gray at the trailing edge; thin full-width bar;
  time-to-target "52m" in gray, right-aligned under the end of the bar.
- (c) "80%", "100%", "52m", "90%".
- (d) "Slow Charger" (orange), "Charged to 90% Limit" (green), button "Charge to 100%".
- (e) Orange = degraded charging; green = on plan; filled blue pill = the one action;
  status-bar battery glyph green with a bolt while charging.
- (f) Thin rounded track in light gray, fill orange or green.
- Guide: "While charging, iPhone displays estimated times to reach 80% and 100%";
  alt text: "A progress bar estimates it will take 52 minutes to reach 100%" [high].
  Apple's name for the feature: "Estimated Time to Charge — Now see how long it will take
  your phone to reach your desired charge after selecting charge limits."
  (https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf) [high].

### A2.3 Fully charged and "nothing to do" state, iOS 26 — viewed
Image: `settings-battery-suggestion-ios26.png`.
- Card: "100%" (large, light weight); "Last Charged to 100%:" in semibold followed by
  "now" in gray; the bar is **gray**, not green. When the goal is met the card drops its
  accent colour entirely.
- Below it an insight card: blue rounded icon + bold "High Brightness ›"; hairline
  divider; gray body = cause + recommendation: "High display brightness consumes large
  amounts of energy. Consider reducing brightness to improve battery life."
- More verbatim suggestions and Insights (https://support.apple.com/en-us/120745) [high]:
  "Enable auto-brightness: Auto-brightness is off. To improve battery life, enable
  auto-brightness." / "Enable auto-lock: Auto-lock is off, and your device is often idle.
  To improve battery life, enable auto-lock." / "Ongoing iOS Update: A recent software
  update is finishing in the background." / "Connected to Charger: The app was used only
  while your device was charging, so the battery wasn't used."

### A2.4 Selected day and per-app detail, iOS 26 — viewed
Images: `settings-battery-usage-selected-day.png`, `settings-battery-per-app-detail-safari.png`
(`settings-battery-view-all-usage-ios26.png`, alt text). zh-CN
`zhcn-settings-battery-usage-selected-day.png`.
- Selected day: verdict sentence; centred blue "90%" (≈ 3× body) with gray date "Mar 31,
  2025" beneath; 8-day chart with right-hand axis "100%", "50%", "0%"; selected bar blue
  with a thin vertical blue leader line up to the value; date labels "3/25" and "4/1"
  under the first and last bars; legend "● All Day ● Usage by End of Day". Second chart
  (level through the day): gray bars, green where charging with a bolt glyph, axis
  "100%/50%/0%", hour labels "00 06 12 18". Footer pair "Screen Active 9h 12m" /
  "Screen Idle 1h 31m".
- Per-app: title = app name; verdict "Safari had similar battery usage today, compared
  to the last 7 days."; "10%" + "Apr 1, 2025"; axis "50% 25% 0%". Card "Cellular
  Coverage": icon + bold title on one line, gray explanation indented under the title.
  Card "Activity": "On Screen 1h" / "Background 0m".
- Pattern: one selected bar carries all the colour; its value is the only number
  printed above the chart, connected by a hairline leader.

### A2.5 Insufficient-data state, iOS 26 — viewed
Image: `settings-battery-charging-slow-charger.png` (lower card).
- No skeleton, no empty chart: a bold sentence inside the card — "Usage and comparison
  insights will appear here as you use your iPhone. It may take a few days to show full
  insights."

### A2.6 Power modes and Low Power Mode, iOS 26 — viewed
Images: `settings-battery-low-power-mode-on-ios26.png`, zh-CN
`zhcn-settings-battery-low-power-mode-on-ios26.png`. Source:
https://support.apple.com/en-us/101604
- Status-bar battery glyph turns **yellow** while Low Power Mode is on; page "Power
  Mode": card "Adaptive Power" toggle, "Adaptive Power Notifications" (disabled when
  the parent is off); gray footnote; card "Low Power Mode" toggle on (green); gray
  footnote. The state is signalled in the status bar by colour, not by a number.
- Footnote wording: "When your battery usage is higher than usual, iPhone can extend
  your battery life by making performance adjustments, such as lowering display
  brightness, allowing some activities to take longer, or turning on Low Power Mode at
  20%." / "iPhone will temporarily reduce some background activities, processing speed,
  display refresh rate and brightness, and limit certain features such as 5G, iCloud
  syncing, mail fetch, and more." [high]
- "Low Power Mode turns off when you have charged your device to above 80 percent."
  (https://support.apple.com/en-us/120745) [high]

### A2.7 Charging notification and charge-limit slider, iOS 18 — viewed
Images: `lock-screen-optimized-charging-notification.png`,
`settings-battery-charging-limit-slider.png` (zh-CN
`zhcn-lock-screen-optimized-charging-notification.png`). Source:
https://support.apple.com/en-us/108055
- Lock Screen banner: black bolt glyph (no app icon), bold title "Optimized Battery
  Charging", body "Scheduled to finish charging by 4:00 PM." — a projection worded as a
  scheduled clock time, not a duration.
- Support wording: "When Optimized Battery Charging is active, a notification on the Lock
  Screen says when your iPhone will be fully charged. If you need to have your iPhone
  fully charged sooner, touch and hold the notification and then tap Charge Now.";
  recommendation copy "Based on your iPhone habits, a charge limit of 95% is recommended
  to help preserve your battery." [high]
- "Charging" page: uppercase header "CHARGE LIMIT"; white card holding a slider with
  five tick stops labelled "80% 85% 90% 95% 100%" — selected value black and bold,
  others gray.

### A2.8 Battery widget and percentage, iOS 26 — viewed
Images: `widgets-today-view.png` (square widget), `control-center-battery-percent-ios26.png`.
- Widget: a green ring gauge around a phone glyph, above "100%" in a light weight
  (≈ 2× body). No numbers besides the percentage, no text labels.
- Control Center: "100%" beside the battery glyph in the top-right cluster.

---

## A3. Clock, timers and Live Activities

### A3.1 Add-timer sheet, iOS 26 — viewed
Images: `clock-timers-add-timer.png`, zh-CN `zhcn-clock-timers-add-timer.png`. Source:
https://support.apple.com/guide/iphone/set-timers-iph8241d6b2a/26/ios/26
- (b) Dark UI. Glass ✕ circle, title "Timer", green ▶ glass circle. Wheel picker with a
  darker selection capsule ("0 hours | 30 min | 0 sec"). Dark card: rows "Label",
  "When Timer Ends". Section "Presets": dark circles, white numeral with the unit
  "MIN" in small orange caps beneath. Section "Recents": very large thin gray digits
  "4:00" with a caption line, green circular play button at the trailing edge.
- (c) "0 hours", "30 min", "0 sec" in the picker; "1"…"4" with "MIN"; "4:00".
- (e) Clock's tint is orange (units, selected tab); start is green; stop is red.
- Guide: "When a timer ends, you get a notification at the top of your screen … You can
  also tap Repeat or Stop from the Lock Screen"; "From your Lock Screen, you can swipe
  left on a timer, then tap Clear" [high].

### A3.2 Stopwatch, iOS 26 — viewed
Image: `clock-stopwatch.png`. Source:
https://support.apple.com/guide/iphone/use-the-stopwatch-iph96b1e460/26/ios/26
- Ultra-light digits "01:09.44" spanning ≈ 85% of the width (the hero); two circular
  buttons beneath: "Lap" (gray) leading, "Stop" (dark red with red label) trailing; page
  dots between them; lap list "Lap 5 … 00:38.57" with fastest lap in green and slowest in
  red; floating glass tab bar with the selected item in orange.
- Colon digits for a value that is being watched; two-digit hour, period before
  hundredths.

### A3.3 Timer control and Lock Screen slots, iOS 26 — viewed
Images: `control-center-ios26.png` (zh-CN `zhcn-control-center-ios26.png`, alt text
pending inspection), `lock-screen-customize-controls-ios26.png`,
`lock-screen-basic.png`. Source:
https://support.apple.com/guide/iphone/make-your-iphone-your-own-iphefb3daa42/26/ios/26 ;
https://support.apple.com/guide/iphone/create-a-custom-lock-screen-iph4d0e6c351/26/ios/26
- Control Center: "100%" + battery at top right; grouped glass controls; the timer is a
  dark circular button with a stopwatch glyph in the fourth row (flashlight, timer,
  calculator, camera). Guide: "Many iPhone features—like the timer and flashlight—are
  just a swipe away in Control Center."
- Lock Screen: date, very large time, two glass circles at the bottom (flashlight,
  camera); guide: "swap out the controls at the bottom of the screen for other options—
  like Timer or Voice Memo" [high]. Edit mode: "Cancel"/"Add", "+ ADD WIDGETS",
  "Natural", page dots, "−" badges on the two bottom controls.

### A3.4 Live Activity presentations — regions viewed; timer-specific captures IN PROGRESS
Images: `hig-live-activity-compact-regions.png`, `hig-live-activity-minimal-regions.png`,
`hig-live-activity-expanded-region.png`, `hig-live-activity-lock-screen.png`,
`newsroom-ios26-live-activities.jpg`, `newsroom-ios16-live-activity-nike-run-club.jpg`,
`newsroom-ios16-lock-screen-now-playing.jpg`, `dynamic-island-voice-memo.png`
(`hig-live-activity-banner-no-island.png`, `hig-live-activity-standby-2x.png`,
`hig-live-activity-standby-night-mode.png`, `hig-live-activity-text-correct-size.png`,
`hig-live-activity-intro.png`: alt text, inspection pending). Sources:
https://developer.apple.com/design/human-interface-guidelines/live-activities ;
https://www.apple.com/newsroom/2025/06/apple-elevates-the-iphone-experience-with-ios-26/ ;
https://www.apple.com/newsroom/2022/06/apple-unveils-new-ways-to-share-and-communicate-in-ios-16/
- Compact (HIG diagram): two separate elements, one on the leading side and one on the
  trailing side of the camera. Real example (`dynamic-island-voice-memo.png`, older
  iOS capture still used by the iOS 26 guide): red waveform leading, "0:43" trailing.
- Minimal (HIG diagram): "Minimal (attached)" pill touching the island plus
  "Minimal (detached)" circle to its right; up to three activities. HIG: "the Timer
  app's minimal Live Activity presentation displays the remaining time instead of a
  static icon" [high].
- Expanded (HIG diagram): one large rounded area hanging below the camera.
- Lock Screen banner (HIG sample `hig-live-activity-lock-screen.png`): dark rounded
  banner; top row: blue glyph, "Juan C.", five stars with the value in blue; bottom
  row: "3 items" leading, "Arriving in 8 minutes" trailing with "8 minutes" in blue.
- Lock Screen banner (Apple Newsroom, iOS 26, `newsroom-ios26-live-activities.jpg`):
  (b) date, giant time, then a dark translucent banner: row 1 logo + "Southwest" +
  trailing gray pill "✈ 2h 24m"; row 2 "WN 336 / SJC / 7:40 AM" — progress line (blue
  covered part, green current-position dot, dashed remainder, hollow end dot) —
  "Updated 30 min ago" centred under the line — "DAL / 1:05 PM"; row 3 three mini
  columns, each a small uppercase gray label over a bold white value.
  (c) "2h 24m", "7:40 AM", "1:05 PM", "19", "25".
  (d) "Updated 30 min ago", "ARRIVAL TERM", "ARRIVAL GATE", "BAG CLAIM".
  (e) Dark neutral card; blue for progress, green for "you are here", gray for
  metadata; white for values.
  (f) Hairline progress line with a dot at each meaningful point; no numeric axis.
- Workout Live Activity (`newsroom-ios16-live-activity-nike-run-club.jpg`, iOS 16,
  third-party app in Apple press material): light-blue card; "2.94" with label
  "Miles" and "25:38" with label "Time", brand mark at the trailing corner; thin dark
  progress bar along the bottom edge.
- Now Playing bar (`newsroom-ios16-lock-screen-now-playing.jpg`, iOS 16): title,
  artist, thin progress line with elapsed "2:17" at the leading end and remaining
  "-1:10" at the trailing end (minus sign for remaining), transport controls beneath.
- Sizes (HIG, points) [high]: on a 430×932 screen Compact 62.33×36.67 (each side),
  Minimal width 36.67–45 × 36.67, Expanded 408×84–160, Lock Screen 408×84–160,
  limited-width 28×28; on 393×852 Compact 52.33×36.67, Expanded/Lock Screen
  371×84–160. Lock Screen layout margin 14 pt. ActivityKit: "The system may truncate a
  Live Activity if its height exceeds 160 points" (https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities) [high].
- Still missing: Apple images of the Clock *running* timer in compact, minimal and
  expanded Dynamic Island presentations and in StandBy.

---

## A4. Settings lists

### A4.1 iPhone Storage, iOS 27 — viewed
Images: `settings-iphone-storage-ios27.png`, zh-CN `zhcn-settings-iphone-storage-ios27.png`,
older crop `hig-chart-iphone-storage-stacked-bar.png`. Sources:
https://support.apple.com/en-us/108429 ;
https://developer.apple.com/design/human-interface-guidelines/charts
- (b) Title "iPhone Storage". Card: bold device name leading, gray "X of Y used"
  trailing; one thick pill-shaped bar divided into coloured segments; free amount in
  gray right-aligned under the bar's end; legend of coloured dot + label in two rows.
  Section "Recommendations": card with icon, bold title, blue text button "Enable" at
  the trailing edge, divider, gray two-sentence body.
  Sizes: title and amount at body size; bar ≈ ⅓ of a text line in height.
- (c) "150.69 GB of 256 GB used", "105.31 GB", "1.78 GB" (two decimals, space, unit).
- (d) "Recommendations", "Offload Unused Apps", "Enable", "Free up 1.78 GB of storage.
  Automatically offload unused apps when you're low on storage. Your documents & data
  will be saved."
- (e) Segments red (Applications), orange (Photos), yellow (Messages), green (Music),
  two grays (iOS, System Data).
- (f) Segmented bar, fully rounded ends, thin light gaps between segments, no axis,
  values only in the header line. HIG: "adding separators between the marks can help
  people distinguish individual ones" [high]. Support article: alert text "Storage
  Almost Full" [high].

### A4.2 Cellular, iOS 27 — viewed
Images: `settings-cellular-top-ios27.png`, `settings-cellular-data-by-app-ios27.png`
(no zh-CN capture on Apple's CDN). Source: https://support.apple.com/en-us/109323
- Top of page: hero card (green icon, "Cellular", description, "Learn more..."). Card:
  "Cellular Data" toggle, "Cellular Data Options — Roaming Off ›", "Personal Hotspot —
  On ›". Uppercase header "CARRIER"; card with line toggle, "My Number", "Wi-Fi
  Calling — Off ›", "Calls on Other Devices — On ›".
- Usage card under "Cellular Data": rows "Current Period" — "517 GB", "Current Period
  Roaming" — "10.7 GB", "System Services" (gray gear icon) — "159 GB ›"; then one row
  per app: icon, bold name, gray second line with the amount, green toggle at the
  trailing edge; final row "Show All ›". Separately: "iCloud Drive" toggle with a gray
  footnote sentence beneath the card.
- (c) "517 GB", "10.7 GB", "32.5 GB", "31.8 GB", "30.7 GB", "28.2 GB" — one decimal.
- (e) Green only on toggles; amounts gray; no bar, no percentage of plan.
- Sorted by amount, largest first; totals are plain gray values on rows, not a gauge.
- Guide: "The amount of cellular data used appears below each app"; "System Services
  appears above the list of apps"; "Reset Statistics" at the bottom; "To get the most
  accurate cellular data usage from a current period, contact your carrier"
  (https://support.apple.com/guide/iphone/view-or-change-cellular-data-settings-iph3dd5f213/26/ios/26) [high].
- Low Data Mode: "Tap Data Mode, then choose Low Data Mode. This mode pauses automatic
  updates and background tasks when iPhone isn't connected to Wi-Fi." (same URL);
  "If your cellular or internet plan limits your data usage, or if you're in an area
  with slow data speeds, you might want to use Low Data Mode."
  (https://support.apple.com/en-us/102433) [high]. No Apple screenshot of the Data
  Mode screen was found.

### A4.3 Subscriptions, iOS 27 — viewed
Images: `settings-subscriptions-apple-one-plans-ios27.png`, zh-CN
`zhcn-settings-subscriptions-apple-one-plans-ios27.png`, `settings-apple-account-subscriptions-ios27.png`.
Sources: https://support.apple.com/en-us/118448 ; https://support.apple.com/en-us/118428
- (b) Card: small app icon, large bold product name, bold plan name at the leading edge
  with a blue "See All Plans ›" link at the trailing edge; hairline divider; two rows
  each with a small gray glyph: price, renewal date. Second card "Storage": bold label
  leading, gray "X of Y" trailing; thick green progress bar on a gray track; divider;
  row "Manage iCloud Storage ›".
- (c) "$27.95 per month", "Renews September 21", "1.4 TB of 2.2 TB".
- (d) "See All Plans", "Manage iCloud Storage", "Family".
- (e) Green bar only; everything else neutral.
- Support: "Tap See All Plans"; "If there is no Cancel button or you see an expiration
  message in red text, the subscription is already canceled" (red = expired) [high].
- Apple Account page: avatar, large bold name, gray email, list card with gray rounded
  icons ("Personal Information", "Sign-In & Security", "Payment & Shipping — Credit
  Card", "Subscriptions").

### A4.4 iCloud storage — partial (IN PROGRESS)
- Guide (https://support.apple.com/guide/icloud/check-your-icloud-storage-on-any-device-mm039c13d410/icloud):
  "The bar graph at the top shows your overall storage usage … Below the graph, you see
  a list of apps and features and how much iCloud storage they use. The apps and
  features that use the most storage are at the top of the list." Categories: Backups,
  Family, Mail, Messages, Photos and Videos, Documents, Others; "your three largest
  storage categories show their accurate category names and the rest of your
  categories are grouped into Others" [high].
- Only the Storage strip inside the Apple One card (A4.3) and the suggestion sheet
  `settings-icloud-recommended-for-you-ios27.png` / zh-CN
  `zhcn-settings-icloud-recommended-for-you-ios27.png` were captured: sheet with an
  icon, bold "Recommended For You" ("为你推荐"), gray subtitle, section "Settings", card
  with app icon + bold suggestion title + "×", gray explanation, divider, blue action
  "Turn On iCloud Photos" ("开启 iCloud 照片").
- The standalone "Manage Account Storage" screen is not yet captured.

---

## A5. Wallet

### A5.1 Apple Cash, iOS 26 — viewed
Image: `wallet-apple-cash-card.png`. Source:
https://support.apple.com/guide/iphone/use-apple-cash-iph385cf0980/26/ios/26
- (b) Glass ✕; trailing glass pill group (card count "123", search, "···"). Card art.
  Card: gray "Balance", large bold "$226.78", gray "Auto Reload On"; black pill
  "Send or Request" at the trailing edge. "Upcoming Payments" card: bold name + gray
  caption "Sending in 2 Days", amount "$25.00" trailing, chevron. "Latest Transactions":
  rows with icon, bold source, gray detail, gray time, signed amount "+$0.16".
- (c) "$226.78", "$25.00", "+$0.16", "+$108.00".
- (d) "Balance", "Auto Reload On", "Send or Request", "Upcoming Payments", "Sending in
  2 Days", "Latest Transactions", "Just now", "Yesterday", "Added to Balance".
- (e) Neutral; black for the one action and the card strip.
- Wallet stack (`appleapps-wallet-hero.jpg`, apple.com/apps): "Cash $226.78" printed on
  the card strip — balance travels with the card itself.

### A5.2 Transit card, iOS 26 — viewed
Image: `wallet-transit-card.png`. Source:
https://support.apple.com/guide/iphone/pay-for-transit-iph3fedf8b29/26/ios/26
- Card: gray "Cash Value", large bold "$5.00", black pill "Add Money" trailing. Below:
  a dismissable notice card "From Clipper — "Clipper card" is ready for transit use."
  with an "×".
- Balance surfaces in Wallet are label + one number + one action, nothing else.

### A5.3 Order tracking, iOS 16 — viewed
Image: `newsroom-ios16-order-tracking-dashboard.jpg` (iOS 26 boarding pass:
`newsroom-ios26-wallet-boarding-pass.jpg`, alt text).
- Sheet "Orders" ("Done" at the top): merchant, gray "Ordered 6/22", status in green
  bold "Arriving Friday", item name, thumbnail; "Completed" section with gray
  "Delivered 5/21/22".
- Status in colour (green = on the way), dates as compact m/yy numerals.

---

## A6. Other surfaces that show balance, allowance, quota or projection

### A6.1 Apple Intelligence daily usage limits (text only)
https://support.apple.com/en-us/127901 and https://support.apple.com/en-us/148587 [high]
- "Some Apple Intelligence and Siri AI features rely on powerful server-side models and
  have daily usage limits … To increase your limits, you can upgrade your iCloud+ plan."
- "If you reach it, you will be notified"; "advanced requests are paused until your
  limit resets or you upgrade to an eligible iCloud+ plan".
- "All feature categories reset daily at the same time, and limits do not roll over to
  subsequent days. Your limit resets around midnight in your current time zone".
- Plan table uses multipliers: "Standard Device Limit", "Up to 2X Standard Device
  Limit" … "Up to 20X Standard Device Limit".
- Usage terms: "If you reach a limit for a particular Apple Intelligence Feature, that
  feature may become unavailable or the functionality of such feature may be limited
  until the applicable usage limit resets."
- Apple's own vocabulary for the concept: *limit*, *usage limit*, *daily usage limit*,
  *reset*; a plan tier is expressed as a multiple of a baseline.

### A6.2 Apple Sports card (apple.com/apps) — viewed
Image: `appleapps-sports-hero.jpg`.
- Dark translucent card: two team logos with small gray team names at the outer
  corners, big bold scores inward, centre block "MLB" / "▲ 11th • 0–2"; a play-by-play
  sentence beneath with a short blue vertical bar at its leading edge; stacked cards
  behind. One accent (blue), numerals are the hero.

### A6.3 Stocks chart and pills (apple.com/apps) — viewed
Image: `appleapps-stocks-hero.jpg`; full app `stocks-title-menu-watchlists.png`.
- Dark card: white line, thin gray vertical gridlines, green vertical indicator line
  with a green dot at the selected point, green pill "+54.93", red pill "-31.17"; x-axis
  "10 AM", "12 PM", "1 PM".
- App rows: index name bold, gray subtitle, green sparkline, right-aligned value
  "21,112.30" over a green pill "+195.74".

### A6.4 Apple Invites card (apple.com/apps) — viewed
Image: `appleapps-invites-hero.jpg`.
- "Going" pill with a green check at the top-left corner; photo; serif title "Birthday
  Scavenger Hunt"; "Sat, March 22, 2:00 PM" and "Pioneer Park, CA" in two gray lines.

### A6.5 Fitness summary, iOS 26 — viewed
Image: `fitness-summary.png`. Source:
https://support.apple.com/guide/iphone/see-your-activity-summary-iph4c34a8a95/26/ios/26
- (b) Large title "Summary" with gray date "Tuesday, Apr 1" beneath, avatar at the right.
  Card "Activity Rings": rings at the left; three rows at the right — label in white,
  value "used/total UNIT" in the row's colour. Two half-width cards "Step Count" /
  "Step Distance": bold title, gray "Today", coloured hero number, mini bar sparkline,
  axis "12 AM 6 AM 12 PM 6 PM".
- (c) "450/800 CAL", "19/30 MIN", "4/12 HRS", "2,932", "1.38 MI".
- (e) One tint per metric (pink, green, cyan, lavender, cyan).
- Trends (text): arrows up/down per metric, 90 days compared with 365; coaching line
  "Walk an extra quarter mile a day." [high].

### A6.6 Grid Forecast (text only)
https://support.apple.com/guide/iphone/use-grid-forecast-to-plan-your-energy-usage-iph6f57f4435/26/ios/26 [high]
- "Green bars in the widget indicate when cleaner energy is available in your area—from
  4 p.m. until 10 p.m., for example. If there are no bars, cleaner energy isn't
  forecast for the near future."
- A time-of-day availability strip: green bars mark good periods, absence of bars means
  none.

### A6.7 Health trends — IN PROGRESS (not yet captured).

---

## A7. Newest, cleanest Apple utility apps

### A7.1 Passwords, iOS 26 — viewed
Image: `passwords-home.png`. Source:
https://support.apple.com/guide/iphone/use-passwords-iphd18e98624/26/ios/26
- Large title "Passwords"; glass "···" at the top right. A 2 × 3 grid of small white
  cards: coloured circular icon (leading), gray count (trailing, top), label (bottom).
  Section "Shared Groups": one list card with folder icon, name, gray count. Bottom bar:
  glass pill with folder button, a search field pill, and a "+" circle.
- (c) "6", "1", "0", "58", "3", "1" — counts as plain gray numerals; no units, no bars.

### A7.2 Freeform, iOS 26 — viewed
Image: `freeform-board.png`. Source:
https://support.apple.com/guide/iphone/get-started-with-freeform-iphb86e84e2b/26/ios/26
- Top: glass Back circle; one grouped glass pill holding undo, share, collaboration
  count "1" on a blue person glyph, "···". A tinted floating pill with avatar + bold
  "Following Melody" + a "Stop" segment (a live status chip). Bottom toolbar: five
  separate glass circles, icons only, no labels.

### A7.3 Journal, iOS 26 guide image (older UI) — viewed
Image: `journal-suggestions.png`. Source:
https://support.apple.com/guide/iphone/write-in-your-journal-iph9824e83ce/26/ios/26
- Compose sheet: glass Back, undo, "Aa", add-photo, "···", filled round check (done).
  Segmented "Recommended | Recent"; cards with a tinted header line, a photo grid, a
  bold title ("At the Shore"), gray period "2022 – 2023", round check button.
- iOS 26 feature names: "Multiple Journals", "Map View", "Insights"
  (https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf) [high].

### A7.4 Apple Design Resources preview, iOS 27 — viewed
Image: `apple-design-resources-ios27-uikit-preview.png`
(https://developer.apple.com/design/resources/).
- Home Screen with a clear Liquid Glass tab bar and search pill; a test app shows a
  red badge "1". Companion frame: iPhone Duo landscape sheet with ✕, title, share.

---

## A8. The title menu (navigation-bar title with a chevron)

- API (UIKit, primary): `UINavigationItem.titleMenuProvider` — "A closure that
  generates the navigation item's title menu … UIKit calls this closure to create a
  context menu that appears when a person taps the title of the navigation item."
  `UIDocumentProperties` — "display a document header at the top of the title menu …
  displays information about the current document, such as its title, file type, and
  size." Docs link the WWDC22 sessions "Meet desktop-class iPad" (10069) and "Build a
  desktop-class iPad app" (10070), so the pattern predates iOS 26 [high for the API and
  the session links; medium for "introduced 2022"].
  https://developer.apple.com/documentation/uikit/uinavigationitem/titlemenuprovider ;
  https://developer.apple.com/documentation/uikit/uidocumentproperties
- Look, document flavour (`api-uikit-title-menu-document-header.png`): menu with a
  header row (preview, bold "New Document", gray "Text Document · 1 byte", share
  button) above items "Duplicate", "Move", "Rename", "Save", each with a trailing glyph.
- Look, scope-switch flavour (`stocks-title-menu-watchlists.png`): large title "Stocks"
  with gray date "April 1"; the current scope is a gray line "My Symbols" followed by an
  up-down chevron glyph (`gqn-icon-watchlist-menu` shows the glyph: two stacked
  chevrons); tapping the chevron lists the other scopes. Guide: "To switch between
  watchlists, tap [chevron] next to name of the current watchlist you're viewing, then
  tap the name of the watchlist you want to see." and "Tap the name of the watchlist,
  tap Manage Watchlists" (https://support.apple.com/guide/iphone/manage-multiple-watchlists-iph4fff7afb5/26/ios/26) [high].
- Look, conversation flavour (`ask-to-buy-message-request-ios27.png`): a glass pill in
  the title position reading "2 People ›".
- Other Apple apps documented as using it (same guide): Mail — "Rename a mailbox: Tap
  the mailbox, then tap the title." (https://support.apple.com/guide/iphone/organize-email-in-mailboxes-iph376ef8aa3/26/ios/26);
  Voice Memos — "To view your folders, tap [chevron] … To return to the list of
  recordings, tap All Recordings." (https://support.apple.com/guide/iphone/organize-recordings-iph73bfaba07/26/ios/26);
  Journal — "Choose a journal or tap All Entries."
  (https://support.apple.com/guide/iphone/view-and-search-journal-entries-iph6257be047/26/ios/26) [high].
- Freshness slot: Apple's UINavigationItem overview says "To convey additional
  information about the view that a navigation item represents, use the subtitle
  property. For example, in a view controller that displays a list of messages, you
  could use the subtitle to indicate the number of unread messages or the last time the
  app fetched messages." `largeSubtitle` is "String to be rendered below the large
  title" (https://developer.apple.com/documentation/uikit/uinavigationitem) [high].
- The HIG pages "Toolbars", "Menus" and "Pop-up buttons" do not describe this pattern
  (checked); HIG toolbar rules that apply: use the standard circular Back button,
  prefer symbols, keep the title under 15 characters, "Don't title windows with your
  app name" (https://developer.apple.com/design/human-interface-guidelines/toolbars) [high].
- IN PROGRESS: a complete list of Apple apps that use the title menu.

---

# Part B — Cross-cutting answers

## B1. (Q8) Apple's text formatting for durations, countdowns and relative times

### B1.1 What the APIs produce (all quotes from Apple's documentation, en_US) [high]
- `Duration.formatted()` — "Formats the string using a localized hour-minute-second
  time pattern": `1:30:56` for 1 h 30 min 56 s ("In the Finnish locale, this returns
  `1.30.56`").
- `Duration.TimeFormatStyle` — "a compact, numeric, localized form, like "2:03"";
  patterns `hourMinute`, `hourMinuteSecond`, `minuteSecond` with padding and fractional
  seconds; example `01:10:32.40`.
- `Duration.UnitsFormatStyle` — "localized labeled components, like "2 min, 3 sec"";
  unit widths: wide "3 hours", abbreviated "3 hr", narrow "3h"; "The formatted string
  omits any units that aren't needed to accurately represent the value … a duration of
  exactly one minute would format as `1 minute`".
  https://developer.apple.com/documentation/swift/duration/formatted() ;
  https://developer.apple.com/documentation/swift/duration/timeformatstyle ;
  https://developer.apple.com/documentation/swift/duration/unitsformatstyle
- `Date.RelativeFormatStyle` — "Use the strings that the format style produces, such as
  "1 hour ago", "in 2 weeks", "yesterday", and "tomorrow" as standalone strings.
  Embedding them in other strings may not be grammatically correct." Presentation
  `.named` ("yesterday", "last week", "next week"; falls back to numeric when no name
  exists) and `.numeric` ("1 day ago", "in 3 weeks"). UnitsStyle `.wide` ("2 months
  ago"), `.abbreviated` ("2 mo. ago"), `.narrow` ("shortest units"), `.spellOut` ("two
  months ago"). Note: `.named`/`.numeric` are *presentations*; `.timer` is not a
  RelativeFormatStyle style (it is a SwiftUI `Text.DateStyle`).
  https://developer.apple.com/documentation/foundation/date/relativeformatstyle
- `RelativeDateTimeFormatter` (older API): `unitsStyle` `.full`, `.abbreviated`,
  `.short`, `.spellOut`; `dateTimeStyle` `.named`, `.numeric`.
  https://developer.apple.com/documentation/foundation/relativedatetimeformatter/unitsstyle-swift.enum
- SwiftUI `Text.DateStyle`: `.timer` "A style displaying a date as timer counting from
  now." — example output "2:32" and "36:59:01"; `.offset` "offset from now" — "+2
  hours", "-3 months"; `.relative` — "2 hours, 23 minutes", "1 year, 1 month"; `.time` —
  "11:23PM". `Text(timerInterval:pauseTime:countsDown:showsHours:)` counts down by
  default and "include[s] an hours component if there are more than 60 minutes left".
  https://developer.apple.com/documentation/swiftui/text/datestyle ;
  https://developer.apple.com/documentation/swiftui/text/init(timerinterval:pausetime:countsdown:showshours:)
- `Measurement.FormatStyle` — unit width and number format are configurable
  (https://developer.apple.com/documentation/foundation/measurement/formatstyle);
  `ByteCountFormatStyle` — `style`, `allowedUnits`, `spellsOutZero`,
  `includesActualByteCount` (https://developer.apple.com/documentation/foundation/bytecountformatstyle).
  IN PROGRESS: output examples for `DateComponentsFormatter`, percent and byte styles.

### B1.2 When Apple uses colons and when words (observed across the images above)
- Colons (`m:ss`, `mm:ss`, `h:mm:ss`) only for values that tick or are read as a clock:
  timer recents "4:00", Dynamic Island "0:43", stopwatch "01:09.44", Now Playing
  "2:17" / "-1:10", workout "25:38", `Text.DateStyle.timer` "2:32".
- Abbreviated units with a space for durations that are read, not watched: "6h 46m",
  "2h 24m", "52m", "On screen: 33m", "Up to 1 hr", "1h 30m".
- Full words when the value stands alone or is short: "Arriving in 8 minutes",
  "Approve for 15 minutes", "3 items"; `UnitsFormatStyle` wide "3 hours".
- A relative past time is a standalone phrase: "Updated 30 min ago", "Just now",
  "Yesterday"; a future time is "in": "Sending in 2 Days", "in 2 weeks".
- A scheduled end is a clock time with "by": "Scheduled to finish charging by 4:00 PM".
- Apple does not prefix estimates with "about" in any captured screen; it prints the
  bare estimate ("52m") or says "estimated" in prose ("estimated times to reach 80%
  and 100%"). IN PROGRESS: "About N minutes remaining" wording.
- HIG for accessibility labels: "Avoid using subjective terms. Subjective words — like
  rapidly, gradually, and almost …"; "spelling out "60 minutes" or "60 meters" is
  clearer than using the abbreviation "60m."" (https://developer.apple.com/design/human-interface-guidelines/charts) [high].

### B1.3 Apple Style Guide rules for times, dates, numbers (June 2026 edition) [high]
https://support.apple.com/guide/applestyleguide/welcome/web
- Times: "Use numerals for times of day. 2:00, 4:15, 7:30"; "a.m. and p.m.: Include
  a.m. and p.m. (lowercase, with periods, preceded by a space) as needed. 10:45 a.m.,
  6:30 p.m."; "Noon and midnight: Use 12:00 noon and 12:00 midnight or just noon and
  midnight."; ranges use "to" in text, an en dash in agendas.
- Dates: "June 8, 2026"; "on June 8, 2026, at 10:00 a.m."; "in June 2026 at WWDC";
  cardinal numbers when the month is present.
- Numbers: spell out one through nine "However, use a numeral, no matter how small, to
  express numbers as numbers and as units of measure."
- Percent: "Always preceded by a numeral, no matter how small the value. 1 percent";
  the symbol "is OK … in technical appendixes, specification lists, and tables".
- Technical notation: ISO 8601, 24-hour clock, for data (https://support.apple.com/guide/applestyleguide/dates-and-times-apsg1ff687a0/web).
- Caveat: the Style Guide governs documentation. On-screen UI differs: Apple's own UI
  prints uppercase "9:41 AM", "7:40 AM" (A1.1, A3.4) and the bare "%" everywhere.
- `Date.VerbatimFormatStyle` — "A style that formats a date with an explicitly-specified
  style", initialiser `init(format:locale:timeZone:calendar:)`, i.e. the fixed-format
  path Apple provides when a pattern must not adapt to locale
  (https://developer.apple.com/documentation/foundation/date/verbatimformatstyle) [high].

## B2. (Q9) How Apple words a status verdict (verbatim, with where it is printed)

| Verbatim | Where | Source |
|---|---|---|
| "Slow Charger" | battery card, orange | A2.2 |
| "Charged to 90% Limit" | battery card, green | A2.2 |
| "Last Charged to 100%: now" | battery card, neutral | A2.3 |
| "Normal" | Battery Health value | A2.1 |
| "You're using a similar amount of battery today as you usually do by 9:41 AM." | first line of the Daily Usage card | A2.1 |
| "You used a similar amount of battery on Monday as you usually do." | selected-day card | A2.4 |
| "Safari had similar battery usage today, compared to the last 7 days." | per-app card | A2.4 |
| "Similar or lower usage" / "Higher usage" | names of the two states in the guide | A2.1 |
| "Usage and comparison insights will appear here as you use your iPhone. It may take a few days to show full insights." | empty state | A2.5 |
| "Within General Guidance" | allowance card | A1.4 |
| "Unlimited" / "Unrestricted" / "Not Set Up" / "On" / "Everyone" | Screen Time values | A1.3, A1.4 |
| "Updated today at 9:21 AM" / "Updated 30 min ago" / "Sending in 2 Days" / "Just now" | freshness and relative time | A1.1, A3.4, A5.1 |
| "Arriving in 8 minutes" / "Arriving Friday" | delivery status | A3.4, A5.3 |
| "Heavy Rain Forecasted" + "Heavy rain in the next hour." | Weather headline + subtitle | B2 note |
| "Scheduled to finish charging by 4:00 PM." | notification body | A2.7 |
| "High Brightness" + "High display brightness consumes large amounts of energy. Consider reducing brightness to improve battery life." | insight card | A2.3 |
| "Auto Reload On" / "Roaming Off" / "Ask to Buy On" | settings values | A5.1, A4.2, A1.7 |
| "Ongoing iOS Update: A recent software update is finishing in the background." | battery Insight | A2.3 |
| "Unable to Check for Update. An error occurred while checking for a software update." | alert | https://support.apple.com/en-us/108905 |
| "Based on your iPhone habits, a charge limit of 95% is recommended to help preserve your battery." | recommendation | A2.7 |
| "Storage Almost Full" | alert | https://support.apple.com/en-us/108429 |

Shared pattern: (1) the verdict is one to four words, title case, no ending
punctuation, in the row's value slot or as a coloured label next to a glyph; (2) a
comparison is a single complete sentence in the present tense that names the baseline
("as you usually do", "compared to the last 7 days", "from last week"); (3) cause and
recommendation are separate sentences ("X consumes energy. Consider reducing X.");
(4) state is carried by one colour (blue normal/current, orange degraded, green on
plan or done, red error/expired) and the text stays the same weight and size as neutral
values; (5) a projection is a bare quantity or a clock time, never a hedge; (6) alerts
are "Short title sentence. Explanatory sentence." with title-style capital and no
trailing punctuation in the title (HIG: "Use title-style capitalization and no ending
punctuation", https://developer.apple.com/design/human-interface-guidelines/notifications).
Weather image: `hig-chart-weather-summary.png` (HIG Charts page).

## B3. (Q10) Simplified Chinese conventions, from Apple's own zh-CN material

Apple's zh-Hans style guide: **not reachable.** The Apple Style Guide exists only in
English — the `/zh-cn/` path serves the English text
(https://support.apple.com/zh-cn/guide/applestyleguide/welcome/web) — and the
"Localization Glossaries" download redirects to Apple ID sign-in
(https://developer.apple.com/download/all/?q=Glossaries). Everything below is observed
from Apple's own localized screenshots (files `zhcn-*`) and zh-CN guide/support prose.

Consistent across every capture [high unless noted]:
1. A half-width space between Chinese text and Latin letters or digits: "Danny 的
   iPhone", "Safari 浏览器", "App 和系统活动", "截至 09:41，", "已使用 139.8 GB/256
   GB", "电量剩余 20% 时", "设定 Will 可使用不同类别 App 和网站的时长。"
2. Numbers are half-width Arabic digits.
3. Percent is the half-width sign, attached, no space: "40%", "80%", "13+".
4. Durations that are read are number + space + unit word, unit in full, no plural:
   "6 小时 46 分钟", "33 分钟", "1 小时", "最多 1 小时", "37 秒", "20 小时 19 分钟".
5. Values that tick keep colon digits: Clock recents "4:00"; status bar and stamps
   "09:41", "09:21".
6. Chinese sentences use full-width punctuation ，。、（）；“”【】. A label before a
   value uses the full-width colon with no space after it: "屏幕活跃：33 分钟",
   "更新于：今天 09:21", "已充电至 90% 上限".
7. Dates: "2025 年 3 月 31 日" (digit + space + 年/月/日); "11 月 30 日续期".
8. On-screen time of day is 24-hour with a leading zero ("09:41", "今天 09:21");
   guide prose uses "上午 6:00".
9. UI element names are wrapped in “ ” in documentation (“设置” App, “电池”, “时间额度”).
10. Apple's term for an allowance/quota is 额度 ("时间额度" = Time Allowances, "类别
    额度", "每日总额度"); a limit is 限额 ("App 限额"); usage is 用量 ("每日用量",
    "电池用量"); "Unlimited" is 不限; "Up to" is 最多; reset is 重设/恢复.
    (https://support.apple.com/zh-cn/guide/iphone/iphb0c7313c9/27/ios/27) [high]

Not consistent (observed):
- a. Slash with no spaces: "已使用 139.8 GB/256 GB" (zh-CN storage) where English uses
  "150.69 GB of 256 GB used"; the zh-CN card also drops the "Free up 1.78 GB of
  storage." sentence that the English card shows.
- b. Price compacted: "¥20.00/每月"; renewal "11 月 30 日续期" (English: "$27.95 per
  month", "Renews September 21").
- c. One axis mixes spacing and unit presence: Battery level chart hour labels "0 时
  06 12时 18" (English "00 06 12 18").
- d. Clock presets use a one-character unit "1 分" while the picker uses "30 分钟".
- e. The value label under the Time Allowances slider knob appears as "1小时" (no
  visible space) while the hero above it reads "1 小时" — zoom check pending [low].
- f. Status bar is 24-hour "09:41" in zh-CN and 12-hour "9:41" in en-US captures.
- g. Weekday axis labels are single characters "日 一 二 三 四 五 六" / "二 三 四 五 六
  日 一 二"; weekday in prose is "星期一".
- h. Two words for one concept sit side by side: "屏幕时间" (Screen Time) vs "屏幕时间
  安排" (Schedule) and "时间额度" vs "App 限额".
IN PROGRESS: more zh-CN captures (Wallet, Fitness, Passwords, Stocks, Control Center
labels), zh-CN marketing copy, formatter output for zh-Hans.

## B4. (Q11) Live Activities and notifications

Regions and sizes: A3.4 (HIG table, points) [high].
Lifecycle (https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities) [high]:
- "A Live Activity can be active for up to eight hours … it remains on the Lock Screen
  until a person removes it or for up to four additional hours … a maximum of 12 hours."
- Payload: "can't exceed a combined size of 4 KB". The Live Activity UI "can't access
  the network"; updates come from the app or ActivityKit push notifications.
- Freshness built into the API: "The `staleDate` tells the system when the Live Activity
  content becomes outdated … `isStale` changes to `true`"; `relevanceScore` orders
  activities ("a score of `100`" for important, "`50`" for less).
- Animations: "Text views animate content changes with blurred content transitions".
HIG guidance (https://developer.apple.com/design/human-interface-guidelines/live-activities) [high]:
- "Live Activities work best for tracking short to medium duration activities that don't
  exceed eight hours."
- "Update a Live Activity only when new content is available. If the underlying content
  or status remains the same, maintain the same display."
- "Alert people only for essential updates that require their attention … avoid
  alerting people too often or with updates that aren't crucial, and don't use push
  notifications alongside Live Activities for the same updates."
- "Use large, heavier-weight text — a medium weight or higher. Use small text sparingly."
- "If you include a logo mark, display it without a container … Don't use the entire app
  icon." Animations "with a maximum duration of two seconds".
- Ended activities: "In most cases, 15 to 30 minutes is adequate" for the dismissal delay.
- StandBy: appears in the minimal presentation; a tap shows the Lock Screen
  presentation "scaled up by 2x"; Night Mode applies a red tint.
- Compact: "use shortened units or less precise data to maintain appropriate width and
  balance"; limited width: "fit inside a 28pt-diameter circle".
Notification copy (https://developer.apple.com/design/human-interface-guidelines/notifications) [high]:
- Title: "Prefer brief titles that people can read at a glance … take advantage of the
  prominent notification title area to provide useful information, like a headline,
  event name, or email subject"; "title-style capitalization and no ending punctuation".
- Body: "Use complete sentences, sentence case, and proper punctuation, and don't
  truncate your message — the system does this automatically when necessary."
- Hidden-preview placeholder: generically descriptive text like "Friend request," "New
  comment," "Reminder," or "Shipment".
- "Avoid including your app name or icon." Actions: up to four buttons, "a short,
  title-case term or phrase".
- Badge: "Use a badge only to show people how many unread notifications they have. Don't
  use a badge to convey numeric information that isn't related to notifications."
- Model from Apple: title "Optimized Battery Charging" / body "Scheduled to finish
  charging by 4:00 PM." (A2.7); alert "Unable to Check for Update. An error occurred
  while checking for a software update."
Interruption levels (https://developer.apple.com/design/human-interface-guidelines/managing-notifications) [high]:
- Passive, Active (default), Time Sensitive ("Information that directly impacts the
  person and requires their immediate attention, like an account security issue or a
  package delivery"), Critical. Time Sensitive overrides scheduled delivery and breaks
  through Focus, but does not override Ring/Silent.
- "make sure the notification is about an event that's happening now or will happen
  within an hour"; "Build trust by accurately representing the urgency of each
  notification."
IN PROGRESS: push update budget wording, numeric title/body length limits (not stated
in the pages read so far).

---

## Rules of thumb Apple consistently follows on these screens

1. **One hero per card.** Exactly one value is large (≈ 2–3× body); everything else is
   body-size gray. (`screentime-weekly-report-ios26.png`, `settings-battery-usage-main.png`,
   `settings-battery-charging-slow-charger.png`, `fitness-summary.png`)
2. **Verdict before numbers.** When a comparison exists, a plain sentence is the first
   line and the chart follows. (`settings-battery-usage-main.png`,
   `settings-battery-per-app-detail-safari.png`, `hig-chart-weather-summary.png`)
3. **Today in colour, history in gray, with a labelled baseline.** The current value
   is the only coloured mark; an average line or pair is always named.
   (`settings-battery-usage-main.png`, `screentime-weekly-report-ios26.png`,
   `screentime-daily-average-ios27.png`)
4. **One colour per state, on one element.** Blue current, orange degraded, green on
   plan/done, red error; text weight does not change with state.
   (`settings-battery-charging-slow-charger.png`, `settings-battery-charge-limit-card.png`,
   `settings-battery-low-power-mode-on-ios26.png`, `appleapps-stocks-hero.jpg`)
5. **Colour disappears when there is nothing to do.** The card turns fully gray at
   100% charge. (`settings-battery-suggestion-ios26.png`)
6. **Freshness is a short gray line beside the data it dates.** "Updated today at
   9:21 AM", "Updated 30 min ago", "Last Charged to 100%: now"; UIKit reserves the nav
   subtitle for "the last time the app fetched messages".
   (`screentime-weekly-report-ios26.png`, `newsroom-ios26-live-activities.jpg`)
7. **Remaining time is a bare quantity at the trailing edge of a bar, next to its
   endpoint.** "52m" under the bar whose right end reads "100%"; "2h 24m" pill on a
   flight whose endpoint reads "DAL 1:05 PM".
   (`settings-battery-charging-slow-charger.png`, `newsroom-ios26-live-activities.jpg`)
8. **Colons only for ticking values; words or short units for everything read.**
   (`clock-timers-add-timer.png`, `clock-stopwatch.png`, `dynamic-island-voice-memo.png`
   vs `screentime-weekly-report-ios26.png`, `settings-battery-usage-main.png`)
9. **Breakdowns are rows: icon, bold name, gray second line, right-aligned gray value,
   chevron; sorted by size; three on the main screen with "View All…".**
   (`settings-battery-usage-main.png`, `settings-cellular-data-by-app-ios27.png`,
   `screentime-weekly-report-ios26.png`)
10. **Whole-versus-parts is one segmented pill bar with a legend and "X of Y used".**
    (`settings-iphone-storage-ios27.png`, `hig-chart-iphone-storage-stacked-bar.png`)
11. **Charts carry the minimum axis: short labels on the trailing side, no value
    labels on marks, one selected mark with a leader line to its value.**
    (`settings-battery-usage-selected-day.png`, `hig-chart-weather-summary.png`,
    `appleapps-stocks-hero.jpg`)
12. **Cards on a grouped gray background; section headers outside the card in small
    gray; actions as blue text at the section header's trailing edge or as the last
    row of the card; a filled pill only for the single primary action.**
    (`screentime-weekly-report-ios26.png`, `screentime-schedule-ios27.png`,
    `screentime-child-app-details-launch-time-ios27.png`, `settings-battery-charge-limit-card.png`)
13. **Empty or insufficient data is a sentence, not a skeleton.**
    (`settings-battery-charging-slow-charger.png`)
14. **"Unlimited" is printed in the same slot as a number.**
    (`screentime-time-allowances-ios27.png`, `zhcn-screentime-child-app-details-launch-time-ios27.png`)

## Could not verify (as of this version; items marked IN PROGRESS above may resolve)

1. The on-device Screen Time "limit reached" sheet: layout and exact button labels.
2. The Clock app's running-timer screen (digit colour, pause/cancel controls).
3. Timer Live Activities in compact/minimal/expanded Dynamic Island and in StandBy.
4. The standalone iCloud "Manage Account Storage" screen.
5. Low Data Mode screen; the Data Mode picker.
6. App-install "About N minutes remaining" wording.
7. Battery "time until empty" wording (only time-to-charge was found).
8. Health "Trends" screen.
9. Apple Sports and Apple Invites full app screens (only Apple's marketing cards).
10. A complete list of Apple apps using the title menu.
11. Apple's zh-Hans style guide (not public at the URLs probed); zh-Hans output of
    Apple's formatters from a primary source.
12. Numeric notification title/body length limits in Apple guidance.
13. ActivityKit push update budget wording.
14. Output examples for `DateComponentsFormatter`, percent and byte-count styles.
15. iOS 27 exact release date (Newsroom page exists under /2026/09/; date not read).
16. Screens shown in files marked "alt text" in Appendix A were not yet inspected.

---

# Part C — Findings added while research continued

Entries are keyed to the sections they extend. Each entry was appended to this file as
soon as it was verified.

## C0. File renames and removals (for readers of the first version)
- `newsroom-ios16-live-activity-uber-pickup.jpg` is now `newsroom-ios16-lock-screen-now-playing.jpg`
  (its content is the Now Playing bar, not a pickup).
- `newsroom-ios16-live-activity-apple-tv.jpg` is now `newsroom-ios16-live-activity-apple-sports.jpg`
  (Apple's own sports Live Activity).
- `hig-live-activity-text-sizes-do-dont.png` is now `hig-live-activity-text-correct-size.png`
  (only the "correct" example is in the file).
- Removed as not useful: three non-UI marketing heroes, a Mac desktop image, and two
  files that turned out to be 404 pages (Apple does not localize the Cellular
  screenshots). The set now has 106 files; all have been seen at least as thumbnails.

## C3.4a. Additional Live Activity samples (extends A3.4) — viewed
- `hig-live-activity-standby-2x.png` (HIG StandBy sample): blue full-width card.
  Small "Airline" over large "SFO" at the leading edge; dotted flight arc between two
  ring dots; "Landing in **8h 9m**" at the trailing edge with the quantity in bold;
  hairline divider; "Departed 2:40 PM" leading and "Terminal 2 **7:20 PM**" trailing.
  So Apple's own sample words a countdown as "Landing in 8h 9m" and prints the
  scheduled arrival as a clock time. `hig-live-activity-standby-night-mode.png` is the
  same card with the red Night Mode tint (thumbnail).
- `hig-live-activity-intro.png` (HIG stylised): compact = "KC 7 [camera] SF 6";
  expanded = same two scores plus "LeMoine / 3.07 ERA", "Bot 9th 3–2, 2 out",
  "Stern / .312 AVG" — the expanded view keeps the compact content in place and adds
  context underneath.
- `newsroom-ios16-live-activity-apple-sports.jpg` (iOS 16 Lock Screen): dark banner,
  top row team abbreviations with logos at the outer corners, scores inward, centre
  block "COL 1 ▼7th ●● 0–0 SF 5"; second line with a player avatar and a play-by-play
  sentence; a short orange vertical bar at the trailing edge as the live marker.
- `newsroom-ios26-wallet-boarding-pass.jpg` (iOS 26 Wallet): blue pass with mini
  columns of small uppercase labels over bold values ("BOARDS 9:15 AM", "TERM 4",
  "GATE B30", "GROUP 3", "SEAT 30C"), "TSA Pre✓", QR code; below the card a white
  pill "Share Flight Tracker" and two small link cards "Go to Terminal 4 — Open in
  Maps", "Track Luggage — Open in Find My".
- `hig-live-activity-banner-no-island.png` (thumbnail): on devices without the Dynamic
  Island an alerted Live Activity appears as the same banner at the top of the Lock
  Screen / over the Home Screen.
- `hig-chart-anatomy.png` (HIG callouts): the vocabulary Apple uses — "Grid line",
  "Plot area", "Marks", "Axis", "Tick", "Axis value label (tick label)"; blue bars
  with the value axis on the right.

## C1.8a. Ask-to-Buy request flow (extends A1.8) — viewed
Images: `ask-to-buy-message-request-ios27.png`, `ask-to-buy-app-store-exception-ios27.png`,
zh-CN `zhcn-ask-to-buy-message-request-ios27.png`.
- App Store sheet: ✕ glass circle; a glass pill naming the requester context ("App
  Store" with a person-check glyph); hero image; a gray rounded info box with a lock
  glyph: "Your request was sent to your parent or guardian for approval. They can also
  approve in person on this device." (the words "approve in person" are an inline blue
  link); product row (icon, bold name, gray "Scopely, Inc.", "In-App Purchases");
  metrics row as mini columns — "306K RATINGS / 4.6", "AWARDS / Editors' Choice",
  "AGE RATING / 13+ Years", "CHARTS / #40".
- Messages: timestamp "Today 9:30 AM" (zh-CN "今天 09:30"); bold lead-in "Request from
  Will" (zh-CN "来自 Will 的请求"); body as one paragraph (zh-CN: "RicoWill 请求破例
  免费从 App Store 获取“BetterSleep: Relax and Sleep”。该 App 评级为 13+，在其设备上
  受限。"); one full-width button row "Review the request ›" ("查看请求 ›").
- Nav title is a glass pill with a chevron: "2 People ›" (zh-CN "2 人 ›").

## C2.1a. Battery list rows and page rows (extends A2.1) — viewed
Images: `settings-battery-view-all-usage-ios26.png`, zh-CN
`zhcn-settings-battery-view-all-usage-ios26.png`. Source: https://support.apple.com/en-us/102432
- English rows: "Maps — On screen: 26m — 11%", "Music — On screen: 1m / Background:
  1h 28m — 9%", "Home & Lock Screen — On screen: 7m — 6%", then the highlighted row
  "View All Battery Usage". Separate card: "Battery Health — Normal", "Charging",
  "Power Mode", "Battery Percentage" (toggle).
- zh-CN rows: "主屏幕与锁定屏幕 / 屏幕活跃：8 分钟 / 1%", "快捷指令 / 屏幕活跃：12 分钟 /
  后台：9 分钟 / 1%", "查看所有电池用量", "电池健康 — 正常", "充电", "电量模式", "电池百分比".
- The English list uses the narrow style "1h 28m" here, where the main card in A2.1
  used "On screen: 33m" and the selected-day card used "9h 12m": all one style
  (digit + h/m), never "1 hr 28 min" inside a row.

## C-B3a. Further zh-Hans evidence (extends B3) — viewed at full size
Images: `zhcn-screentime-child-schedule-add-days-ios27.png`,
`zhcn-lock-screen-optimized-charging-notification.png`, `zhcn-settings-battery-charging-limit-slider.png`,
`zhcn-ask-to-buy-message-request-ios27.png`, `zhcn-settings-battery-view-all-usage-ios26.png`.
- Clock times with a Chinese hour suffix are attached with **no space** and use a
  24-hour clock: "7时 – 8时", "8时 – 15时", "15时 – 20时" (English: "7AM – 8AM" on
  the same screen). Durations keep the space: "1 小时", "12 分钟".
- Lock Screen date is attached: "1月9日 星期二" — while the Battery screen prints
  "2025 年 3 月 31 日" with spaces. Same OS, two conventions for a date.
- A scheduled time in a notification is 24-hour: "计划于 16:00 完成充电。"
  (English "Scheduled to finish charging by 4:00 PM."); title "优化电池充电".
- Message timestamp: "今天 09:30" (English "Today 9:30 AM").
- "Last Charged to 100%: now" is "上次充电至 100%：现在" (thumbnail reading); "Power
  Mode" is "电量模式"; "Battery Percentage" is "电池百分比"; "Charging" is "充电".
- Charging page: header "充电上限" (English "CHARGE LIMIT" — the uppercase header is
  not carried into Chinese); intro "iPhone 会学习你的充电和使用习惯，长远而言可协助
  延长电池寿命。进一步了解..."; footnote "充电上限设为 100% 时，允许 iPhone 暂缓充电至
  80% 以上，直至你需要使用使用。" (the last words appear to contain a duplicated
  "使用" in Apple's own capture [low — read from the screenshot]).
- Screen Time schedule sheet: "工作日允许" / "周末允许" with "编辑"; "添加时间窗口";
  sheet "添加时间安排", bold day list "周日、周一、周二、周三和周四" (enumeration
  comma 、), day circles "日 一 二 三 四 五 六", gray explanation "选择日期创建新时间
  安排。新时间安排将继承现有定时，直至有所更改。"; window names "上学前", "上学", "放学后".
- Net rule observed: a space separates a number from a *unit word* (小时, 分钟, 秒,
  年, 月, 日 in long dates, 瓦) and from Latin words; no space before "%" or the clock
  suffix "时"; time-of-day is 24-hour on screen in zh-CN.

## C-B1b. The "About … remaining" pattern is an API, not a guess (extends B1) [high]
https://developer.apple.com/documentation/foundation/datecomponentsformatter
- Overview: "The listing below shows how to configure a formatter to create the string
  "About 5 minutes remaining"." (code listing reproduced under C-B1c below).
- `includesApproximationPhrase` — "adds phrasing to output strings to reflect that the
  given time value is approximate and not exact. Using this property yields more
  correct phrasing than simply prepending the string "About" to an output string."
  Default `false`.
- `includesTimeRemainingPhrase` — "results in output strings like "30 minutes
  remaining"". Default `false`.
- `maximumUnitCount` — "instead of "1h 10m, 30s", the resulting string would be
  "1h 10m". Use this property when you are constrained for space or want to round up
  values to the nearest large unit."
- `zeroFormattingBehavior`: `.default`, `.dropLeading`, `.dropMiddle`, `.dropTrailing`,
  `.dropAll` (how Apple drops zero units, e.g. why the UI shows "30m" not "0h 30m").
- UnitsStyle outputs for the same quantity (3 y 9 mo 26 d 19 h 17 s, en_US):
  `.abbreviated` "3y 9mo 26d 19h 17s"; `.brief` "3yrs 9mths 26days 19hr 17sec";
  `.short` "3 yrs, 9 mths, 26 days, 19 hr, 17 sec"; `.full` "3 years, 9 months, 26 days,
  19 hours, 17 seconds".
- Apple's tip on that page: in Swift "you can use Date.RelativeFormatStyle rather than
  DateComponentsFormatter".
- Other widths (for completeness): `Measurement.FormatStyle.UnitWidth` wide
  "37.20 Calories", abbreviated "37.20 Cal", narrow "37.20Cal" (narrow "may condense the
  spacing between the value and the unit"); `ByteCountFormatStyle.Style` `.binary`,
  `.decimal`, `.file`, `.memory`; `Date.ComponentsFormatStyle.Style` `.abbreviated`,
  `.condensedAbbreviated`, `.narrow`.
  (https://developer.apple.com/documentation/foundation/measurement/formatstyle/unitwidth ;
  https://developer.apple.com/documentation/foundation/bytecountformatstyle/style-swift.enum ;
  https://developer.apple.com/documentation/foundation/date/componentsformatstyle/style-swift.struct)
- Mapping to the captured UI: Apple's own screens use the brief/abbreviated family with
  dropped zero units and `maximumUnitCount` = 2 ("6h 46m", "30m", "2h 24m") for
  remaining quantities; they do not turn on the approximation or "remaining" phrase on
  the screens captured (the phrase appears only in this API's documentation).

## C-B1c. Apple's own listing for "About 5 minutes remaining" (extends B1) [high]
From https://developer.apple.com/documentation/foundation/datecomponentsformatter:
```
let formatter = DateComponentsFormatter()
formatter.unitsStyle = .full
formatter.includesApproximationPhrase = true
formatter.includesTimeRemainingPhrase = true
formatter.allowedUnits = [.minute]
let outputString = formatter.string(from: 300.0)   // "About 5 minutes remaining"
```
i.e. Apple's canonical "about … remaining" string is produced by: one unit only
(`allowedUnits = [.minute]`), spelled-out units (`.full`), the approximation phrase,
and the time-remaining phrase — all four chosen by the formatter, not concatenated by hand.

## C-B4a. Update frequency, staleness and alert copy (extends B4) [high]
Source for the first block:
https://developer.apple.com/documentation/activitykit/starting-and-updating-live-activities-with-activitykit-push-notifications
- "The system allows for a certain budget of ActivityKit push notifications per
  hour." No number is published on the page.
- Priority 10 (the default) "counts it toward the notification budget that the system
  imposes"; "If you exceed the budget, the system may throttle your ActivityKit push
  notifications." Priority 5 "doesn't count toward the budget"; "Consider this lower
  priority first before using the priority of 10. In many cases, choosing a mix of
  priority 5 and 10 for updates prevents the system from throttling".
- Apple's own example of the split: priority 5 "for updates that don't require a
  person's immediate attention, like when the hero heals by a few points"; priority 10
  only for "the important change".
- Frequent updates need the Info.plist key `NSSupportsLiveActivitiesFrequentUpdates`,
  and "People can deactivate frequent ActivityKit push notifications for your app in
  the Settings app." (https://developer.apple.com/documentation/bundleresources/information-property-list/nssupportsliveactivitiesfrequentupdates)
- Staleness is part of the payload: a `stale-date` that is advanced with every update;
  "When it becomes stale, it displays text to indicate that the displayed information
  is outdated"; the motivating case is "if a person enters an area without network
  connectivity". `staleDate` — "The date when the system considers the Live Activity to
  be out of date." (https://developer.apple.com/documentation/activitykit/activitycontent/staledate)
- `relevanceScore`: "the Live Activity with the highest relevance score appears in the
  Dynamic Island … determines the order of your Live Activities on the Lock Screen."
  A custom `dismissal-date` can end the Lock Screen presence early.
Alert copy for Live Activity updates: `AlertConfiguration(title:body:sound:)`; "On
other devices that support Live Activities, the system doesn't show a regular alert
but instead shows the expanded Live Activity in the Dynamic Island or the Lock Screen
presentation as a banner" (ActivityKit, Displaying live data with Live Activities).
Time Sensitive at API level: "The system presents the notification immediately, lights
up the screen, can play a sound, and breaks through system notification controls … The
user can turn off the ability for time sensitive notification interruptions."
(https://developer.apple.com/documentation/usernotifications/unnotificationinterruptionlevel/timesensitive)

Alert (dialog) copy, HIG (https://developer.apple.com/design/human-interface-guidelines/alerts):
- "alerts display a title, optional informative text, and up to three buttons."
- "Write a title that clearly and succinctly describes the situation … describe what
  happened, the context in which it happened, and why." Not "Error" or "Error 329347
  occurred"; not longer than two lines. A complete-sentence title takes sentence case
  and ending punctuation; a fragment takes title case.
- "Include informative text only if it adds value … complete sentences, sentence-style
  capitalization"; "Avoid explaining alert buttons."
- Buttons: "Aim for a one- or two-word title that describes the result of selecting the
  button"; "OK" only in purely informational alerts; always "Cancel"; the likely
  choice goes trailing/top; use the destructive style only for destruction the person
  did not deliberately choose; a single-button alert uses "Done".
- "Avoid using an alert merely to provide information … when a server connection is
  unavailable, Mail displays an indicator that people can choose to learn more."
  and "show cached or placeholder data and a nonintrusive label that describes the
  problem" — Apple's stated alternative to an alert for a lost connection.
iOS 26 adds "In-place alerts — Alerts now expand from the button that initiates them"
(https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf).
Numeric title/body length limits for notifications: none stated in the HIG pages read;
the system truncates (B4).

## C3.4b. Named regions and the compact/expanded format change (extends A3.4) — viewed
Images: `activitykit-live-activity-three-presentation-screens.png`,
`activitykit-expanded-content-positions.png`, `activitykit-expanded-presentation.png`
(`activitykit-compact-leading-trailing-food-delivery.png`, `activitykit-minimal-presentation.png`,
`activitykit-expanded-section-priority.png`). Source:
https://developer.apple.com/documentation/activitykit/displaying-live-data-with-live-activities
- Three screens of one food-delivery activity (iOS 26-era Home Screen): Lock Screen
  banner; compact Dynamic Island; expanded Dynamic Island.
- Expanded layout has four named slots, in Apple's own diagram: **Leading**, **Center**,
  **Trailing** in the row beneath the camera, and **Bottom** for a full-width element.
- The same content stays in the same slot in every presentation: icon + "3 items"
  leading; "Juan C." + star rating trailing; "Arriving in 8 minutes" in the centre row;
  expanded adds one tinted pill button at the bottom, "Contact Juan C.".
- **Format changes with the region**: compact trailing reads "8min" (no space); the
  expanded and Lock Screen presentations read "8 minutes". HIG says why: "use
  shortened units or less precise data to maintain appropriate width and balance".
- Colour: light-blue tint for icon, the "8 minutes" quantity and the button label;
  everything else white on black.

---

# Part D — Gap closure (appended 2026-11-26)

Purpose: close the items in "Could not verify" and the IN PROGRESS markers of Parts A–C.
Each entry below was appended to this file the moment it was verified; nothing above
this heading was rewritten. Entries keep the (a)–(f) anatomy format of Part A and cite
the image path and the source URL for every claim. A frame taken from an Apple video is
marked **[video capture]** (a capture of Apple-hosted pixels, lower fidelity than a
published screenshot, and it may show an engineering build). New images are saved next
to the existing set, in `C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\apple-apps\`.

Note for readers: the Part A preamble refers to "Appendix A", but no Appendix A exists
in this file (the first version ended at C3.4b). Part D.7 therefore rebuilds the
file-status list for the files that were marked "alt text".

## D2. Timer Live Activities (closes "Could not verify" item 3; extends A3.4)

### D2.1 Apple's own slide of the Clock Timer Live Activity, Lock Screen presentation — viewed [video capture]
Image: `wwdc23-10194-frame-01m39s-lock-screen-timer-live-activity-clock-vs-oven-demo.png`.
Source: https://developer.apple.com/videos/play/wwdc2023/10194/ ("Design dynamic
Live Activities", 1:39). **[video capture]** — grabbed with ffmpeg from Apple's own
stream (`devstreaming-cdn.apple.com/videos/wwdc/2023/10194/…`), so it is a slide in an
Apple design session showing the iOS 17-era Clock Timer Live Activity, not a device
screenshot; the Clock side is a small element of a 1920×1080 frame.
- (b) Left half = the Clock app's Timer Live Activity as it appears on the Lock Screen:
  a light (near-white) fully rounded banner. Leading: a black rounded-square tile with an
  orange ring (the Clock timer mark). To its right two lines: bold "Timer" over gray
  "3:51 remaining". **No buttons** and nothing in the trailing region. Below the banner
  a gray circle with a white "×" — the system dismiss button shown while the banner is
  being swiped away. Sizes: banner height ≈ 4× the title line; the value is a subtitle,
  not a hero.
- (c) "3:51 remaining" — m:ss colon digits followed by the lowercase word "remaining",
  gray, at body size. This is the first Apple screen found that prints the word
  "remaining" (see D4).
- (d) "Timer", "3:51 remaining".
- (e) Orange only in the icon ring; title black; value gray. The banner itself has no
  accent colour.
- Transcript at the same moment [high]: "In addition to showing the name and remaining
  duration, the Timer Live Activity also offers quick controls to pause or cancel the
  timer."
- Right half of the same slide = Apple's comparison design (an oven timer, not the Clock
  app): black banner; leading two round buttons — pause bars orange on a dark-orange disc,
  a white ✕ on a dark-gray disc; trailing "Oven" in small orange beside "3:51" in large,
  light-weight orange digits. Its dismiss button below is a light-gray disc with a white
  check mark. Close-up of the paused state:
  `wwdc23-10194-frame-02m11s-oven-demo-play-cancel-buttons-closeup.png` (2:11) — an
  orange play triangle on the dark-orange disc next to the gray ✕ disc. **[video capture]**.
  Pattern: pause/resume is one button that swaps its glyph; cancel is a separate ✕
  button; both are circles of equal size at the leading edge, the name and the number at
  the trailing edge.

### D2.2 Apple's rule for Live Activity values in small regions, shown (WWDC23) — viewed [video capture]
Images: `wwdc23-10194-frame-12m16s-dynamic-island-compact-shortened-units-1-8-mi.png`
(12:16), `wwdc23-10194-frame-14m06s-dynamic-island-minimal-shows-15m-instead-of-logo.png`
(14:06). Same session.
- Compact Dynamic Island: the same activity is first "🚴 1.82 miles", then squeezed to
  "🚴 1.8 mi". Transcript: "Consider truncating or shrinking things like units, or maybe
  showing a less precise version of your data to avoid it getting too wide or
  unbalanced." [high].
- Minimal Dynamic Island: a delivery activity whose detached circle first shows a truck
  logo, then "15m" (teal, bold, digit + attached narrow unit). Transcript: "Avoid
  reverting to purely just a logo here, and think about how your session can continue to
  convey information even in this tiny state." [high].
- Consequence for a remaining-time value: Apple's minimal slot shows "15m" — narrow unit,
  no space, no colon — where the Lock Screen slot for the same kind of value shows
  "3:51 remaining" (D2.1) and "8 minutes" (C3.4b).

## D1. Clock — the Timers screen with timers running (closes "Could not verify" item 2; extends A3.1/A3.2)

Source found: Apple's own App Store product page for the Clock app
(https://apps.apple.com/us/app/clock/id1584215688). The listing carries three iPhone
screenshots ("iOS_Clock_App_Store_Screenshots_2026.001–003"); the third is the Timers
tab with three running timers and two recents. Listing data (Apple's iTunes Lookup API,
https://itunes.apple.com/lookup?id=1584215688): version 4.12, "currentVersionReleaseDate"
2026-10-19, release notes "Bug Fixes and Feature Enhancements". The same three images
are served in the cn and tw storefronts (not localized; `languageCodesISO2A` = EN).

### D1.1 Timers screen, running state — viewed
Image: `clock-timer-running-timers-list-appstore-2026.jpg` (1290×2796; a device render
with a screen capture in it; the lit display is 960 px wide in the image). Direct URL:
https://is1-ssl.mzstatic.com/image/thumb/PurpleSource221/v4/43/37/d9/4337d91c-3c7c-f3cb-20d8-1709642a8dbf/iOS_Clock_App_Store_Screenshots_2026.003.jpeg/1290x2796bb.jpg
Edition: Liquid Glass tab bar, so iOS 26 or iOS 27 design; the image itself does not say
which build. Sizes below are measured in image pixels with a script (bounding boxes and
line scans) and given as a fraction of the display width, then as approximate points on
the assumption of a 430-pt-wide device (≈ 2.23 px/pt, ±4%) [medium for pt values, high
for the ratios].
- (b) Top to bottom, pure black background, no cards:
  1. Status bar "9:41".
  2. Navigation bar: **centred title "Timers"** (white, semibold, glyph height 28 px ≈
     17 pt). No leading button. Trailing: "Edit" in a neutral-gray glass pill
     (121×95 px ≈ 54×43 pt) and a "+" in a gray glass circle (95 px ≈ 44 pt).
  3. Running timers: **no section header**; a top hairline, then one row per timer,
     **row height 195 px = 20% of the display width (≈ 87 pt)**. Each row: the remaining
     time in large digits at the leading edge; the timer's label on its own line directly
     under the digits; **one circular control at the trailing edge**. Hairline between rows.
  4. Section header "Recents" (white, semibold, ≈ 20 pt, at the left margin), then two
     rows of identical geometry whose digits are gray and whose button is a play button.
  5. Floating glass tab bar: one dark capsule 134 px tall (≈ 60 pt), 85% of the width
     wide; four items, each icon above a white label — "World Clock", "Alarms",
     "Stopwatch", "Timers". The selected item "Timers" sits in a darker, more opaque
     capsule inside the bar, with an orange icon and an orange label.
  Content width: hairlines run 821 px = 85% of the display width, i.e. side margins of
  about 7% each (≈ 30–33 pt) — noticeably wider than a Settings list.
- (c) "00:49", "05:41", "1:06:04" (running) and "20:00", "5:00" (recents).
  - Colon digits `mm:ss` with a **leading zero on the minutes** below one hour; `h:mm:ss`
    with **no leading zero on the hours** once there is an hour. Recents print the preset
    duration without a leading zero ("5:00").
  - Digit height 84 px = **8.8% of the display width (≈ 38 pt)**, which makes the font
    about 119 px ≈ **54 pt**. String widths: "00:49" 288 px (30% of the width),
    "05:41" 253 px, "1:06:04" 359 px (37%).
  - Weight: the vertical stem of the "1" is 10 px wide → 0.084 of the em, which is
    **Light** (Regular is ≈ 0.11, Thin ≈ 0.06). Regular-width SF Pro digits, not the
    rounded design.
  - Colon: two **round dots** (≈ 11–14 px) placed at the top and bottom of the digit
    box — one centred on the cap line, one on the baseline — with ≈ 60 px of black
    between them. They are not rectangles and not vertically centred as a pair.
  - The value is not centred: it starts at the left margin. It is left-aligned with the
    label and the section header below it.
- (d) Labels are the names the person typed, shown under the value in white at ≈ 15 pt,
  regular: "☕ Tea", "Cookies", "Laundry"; recents "😴 Power nap", "Face mask". Header
  "Recents"; title "Timers"; buttons "Edit", "+"; tab labels as in (b).5. There is no
  unit, no "remaining", no end time and no caption on a running row — the name is the
  only text besides the number.
- (e) **Running digits pure white (255,255,255)**; **the same digits in a recents row
  are secondary gray (≈ 145,145,149)** — identical font, size and position, so the
  running/not-running state is carried by colour alone. Orange (255,146,48 ≈ #FF9230)
  appears only on the selected tab and on the three ring controls; green only on the
  play buttons (dark green disc 13,41,19 with a bright green triangle 48,207,81) and on
  nothing else. Hairlines are faint (luminance ≈ 42/255).
- (f) The trailing control is a **ring that doubles as a gauge and as the Pause
  button**: outer diameter 121 px (12.6% of the display width ≈ 54 pt), stroke 7 px
  (≈ 3 pt), an orange arc drawn clockwise from 12 o'clock with round caps on a dark-gray
  track, and an orange pause glyph (two rounded bars, each 13 px ≈ 6 pt wide, 6 px gap)
  in the centre. Measured arc per row:

  | Row | Remaining | Orange arc | Reading |
  |---|---|---|---|
  | Tea | 00:49 | 150° of 360° (42%) | 49 s left of ≈ 2 min |
  | Cookies | 05:41 | 258° (72%) | 5:41 left of ≈ 8 min |
  | Laundry | 1:06:04 | 354° (98%) | 1:06:04 left of ≈ 1:07 |

  The arc length tracks the **remaining** fraction (elapsed is impossible for the third
  row) [medium — inferred from three rows; the set durations are not printed]. So the
  row shows the same quantity twice, as digits for precision and as a ring for
  proportion, and the ring is also the only visible button.

### D1.2 What the buttons do (guide text, both editions) [high]
https://support.apple.com/guide/iphone/set-timers-iph8241d6b2a/27/ios/27 (iOS 27) and
…/26/ios/26 (iOS 26). The guide marks nameless buttons with a glyph image whose alt text
is Apple's own name for the button:
- "Pause a timer: Tap [the Pause button] next to the timer to stop it momentarily. Tap
  [the Resume button] to continue counting down." — iOS 27. The iOS 26 edition ends the
  same sentence "Tap [the Start button] to continue counting down." So iOS 27 renamed the
  resume glyph's name from Start to Resume.
- "Remove a timer: Swipe left, then tap [the Trash button]." / "Remove several timers:
  Tap Edit, tap [the Remove button], then tap [the Trash button]."
- "When a timer ends, you get a notification at the top of your screen, no matter which
  app you're using. Tap [the Cancel button] to clear the notification, or tap [the Reset
  button] if you want the timer to run again. You can also tap Repeat or Stop from the
  Lock Screen." / "From your Lock Screen, you can swipe left on a timer, then tap Clear."
- Adding while others run: "Tap [the Add button] at the top right" (iOS 26 wording; iOS 27
  drops "at the top right").
- Consequence for the running screen: **there is no Cancel button on a running row.**
  The row exposes one control (Pause/Resume); discarding is a swipe action or the Edit
  mode; cancel lives on the end notification and in the Lock Screen swipe.

### D1.3 Same App Store set: Stopwatch and Alarms — viewed
Images: `clock-stopwatch-running-appstore-2026.jpg`,
`clock-alarms-list-appstore-2026.jpg` (URLs differ only in the asset path:
…/PurpleSource211/v4/4c/43/8c/4c438c0a-593e-873a-4673-d0983b227d75/iOS_Clock_App_Store_Screenshots_2026.002.jpeg
and …/PurpleSource211/v4/e4/4f/6d/e44f6d3b-553e-7f8b-81b7-a30599650f29/iOS_Clock_App_Store_Screenshots_2026.001.jpeg).
- Stopwatch: "00:17.75" in a 731×137 px box — 76% of the display width wide, digit height
  14.3% of the width (≈ 61 pt, font ≈ 87 pt), stem 7–8 px = 0.04 em = **Ultralight**.
  Two filled circular buttons under it: "Reset" (gray disc, white label) at the
  leading side, "Start" (dark-green disc, green label) at the trailing side. Lap list
  "Lap 4 … 00:04.55" with the fastest lap in green and the slowest in red.
- Alarms: time "7:00AM" in white for the alarm that is on (green toggle), "5:15AM" and
  "8:30AM" in dim gray for alarms that are off; label under the time ("Tomorrow Only",
  "Leave for Airport"); a small gray "CHANGE" capsule on the Sleep | Wake Up row. Same
  tab bar with "Alarms" selected.
- So Clock uses three digit scales in one app, by how the number is watched: a single
  value being watched now (stopwatch) is the largest and the thinnest; a value in a list
  of several running items (timers) is about two-thirds of that size and one step
  heavier; a value that is a setting (alarm time) is the smallest. In all three, on/off
  or running/stopped is shown by recolouring the same white digits to gray.
