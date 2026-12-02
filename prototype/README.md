# UI prototype (throwaway)

Throwaway code that answers one question: **what should the monitor page of
glm-quota-notify look like?** The owner chose ZCode's design on 2026-11-29. It
opens by default and is the only one developed further; the first design stays
in the file as a reference. Nothing in this folder is to be promoted into the
app. Once the design is settled, it is rewritten properly for Compose, and this
folder is captured on a throwaway branch, not on `main`.

## Run it

Open `ui-prototype.html` in a browser. It is one self-contained file; there is
nothing to install and no server. It embeds no font: it is set in the system
font of whatever device shows it, as the app will be.

To change it, edit the files under `src/` and rebuild:

```
python -I prototype/build.py
```

The build needs `node`, to check that the script parses. It refuses to
overwrite `ui-prototype.html` if that file was edited by hand since the last
build.

## What is in it

A phone frame of a common proportion (400 × 869 dp, DPR 3) showing two designs
of the same app; it stands for no particular phone. A floating bar under the
phone, clearly not part of either design, switches everything: each of its
choices is a button that opens a menu in the page and names what is chosen (a
list of the browser's does not open in an embedded preview). Every screen is
also addressable by URL, so it can be screenshotted.

| Design | Switch | What it is |
|---|---|---|
| ZCode's (default) | `?skin=zcode`, or nothing | The language of ZCode (zai-org/ZCode), built from what its code mounts: its quota tiles, its Usage page, its Settings page, the account menu of its sidebar. The owner's choice, the one developed further |
| First (reference) | `?skin=flat` with `?variant=A`, `B` (default) or `C` | Apple's near-black-and-white minimalism with the app's own flat parts, in three structurally different layouts. Kept for comparison, no longer developed |

## Held to six rules, as a tool and not a display

1. The verdict first, the numbers as evidence: the state word heads the page,
   and the pace line under the tiles says what the current speed leads to, in
   clock times ("按当前速度，预计 16:56 用完，比重置早 45 分钟" or "按当前速度，
   重置时剩 31%"). It is said once: the tile does not repeat it. The chart
   names the end of its own forecast in its own label ("预计剩 31%"), since a
   chart has to stand by itself: without it the forecast read as "意义不明的
   直虚线" (the owner, 2026-12-01).
2. One action per screen, on the page from the moment the alert of that state
   carries it: an allowance used up, at its low mark, or on a pace that ends
   before the reset; a reset about to run out. The action is a button for each
   kind of reset ("重置 5 小时额度", "重置本周额度"), the one the state is
   about filled and the other on the surface.
3. The fewest steps to it. A reset button opens its confirmation at once, with
   no list between. The green pill is information: how many resets there are
   and when the first runs out. The action of an expanded alert is that
   confirmation too.
4. Every other destination one tap away: the statistics by the icon at the right
   of the state, Settings by the gear, the accounts by the avatar or the name
   when there is more than one.
5. Nothing irreversible without a confirmation that says what is gained and
   what it costs.
6. Nothing on a page without a reason, and nothing that looks like a control and
   is not one: no row over an empty line, no identity with one account; a row
   that leads elsewhere ends in a chevron and goes there, a row of facts has
   none; every control changes something when pressed.

## The ZCode design

The second design shares no container with the first: each of its parts is one
that ZCode itself mounts, read from its code
(`docs/research/2026-11-27-zcode-design-system.md`).

- The head of a page is a quiet row on the colour of the page, never tinted
  and never ruled. ZCode's own workspace header sits on the background of its
  frame; the tinted, ruled bar of its phone remote was taken for its language
  once and reads on a phone as the action bar of an old Android app.
- The monitor page has no row above its verdict: the state word heads the page
  with the statistics icon and the settings gear at its right and the time of
  the last refresh under it. The avatar and the name of the account, which open
  the account menu of ZCode's sidebar footer, stand in a row of their own only
  when there is another account to switch to. There are no tabs: the statistics
  are a page with a back arrow and its name under it, their range a segmented
  control.
- Where content scrolls under the head of a page, the edge of the content fades;
  nothing is drawn under the row.
- The monitor page gives the state word, a tile per allowance, the pace line,
  a reset button per kind of reset while one can still give something back, and
  the allowance curve: what is left at each moment of the period as a line to
  now, and the hours ahead tinted, with where the current speed leads as a dotted
  line from now, named 预计 where it starts, at its end ("剩 31%", "16:56 用完")
  and at the moments it comes into 30 % and 15 %. The axis carries the start,
  the reset and the hours or the days between them; a finger or the pointer reads
  any moment (the time and what is left then). The alert levels are tinted zones
  at the bottom. The period is the Five-Hour Window or the Weekly Cycle; the
  chart opens on the one the state is about. The window's line runs in ten-minute
  steps, its last half hour at the measured speed, so that the forecast continues
  what the owner sees; the week's line is the sample's ledger by the hour, and
  its forecast follows the owner's usual day at the level of the last seven days
  (按近 7 天各时段的用量), since nobody works round the clock. Other accounts follow as
  list entries.
  Peak hours is a row of facts. The rule for the automatic reset is a setting,
  so its row ends in a chevron and leads to Settings
  on 重置额度, with nothing over the page; a dropdown (a select, the account menu) is an
  overlay with a shadow and never greys the page, and only a confirmation dims it; it stays there, reading 关闭, while the rule is off.
  Under the curve a row gives what today has cost so far (credits, tokens, calls) and opens the statistics of the day.
- While a decision about a reset is pending (the window in hand will run out before its refresh, or the Weekly Cycle is the
  limit), a row under the tiles says what to do, in its numbers: the way of using the reset that comes first, when
  credits can be used again and for how long unbroken. The row is information. Every way is a simulation of the hours
  ahead in steps of five minutes on three assumptions (the owner keeps working at the current pace whenever an
  allowance is there; a window refreshes to full five hours after it opened and a reset refills it and restarts those
  five hours, whatever was left being lost; outside Peak Hours a credit counts half), ranked by the tokens of the next
  day (a weekly reset: of the rest of the cycle), ways within two parts in a hundred counting as equal, then a reset
  kept unless a way's first unbroken run is two hours longer, then the way that wastes nothing, waits less, spends it
  later. A reset held while a window runs out is spent only when the natural refresh is farther than the wait that
  resetting would cause, so a chain of resets stops when a refresh is near; two ways that spend the reset within a
  quarter of an hour are one. That comparison is the algorithm's and is never a page for the owner to study
  (2026-12-01: “往里塞了一大堆推演让用户学习”). The owner meets the result twice: in that row, and in the
  confirmation of a reset, whose note says whether now is the best moment or what the way that comes first gives
  more. While that way uses the reset later and the automatic reset is off, 开启自动重置 stands beside the reset
  buttons and turns the rule on. In the owner's example (used up, an hour to the refresh, a reset in hand, a fast
  pace): to wait for the refresh and reset the moment that window runs out gives one unbroken run of nine hours; to
  reset now gives three hours and then a wait.
  Settings › 重置额度 shows the algorithm on the current scene (the heading 额度规划): the
  allowances as they are now in brief, the chart of the hours ahead under the two ways that
  come first, the recommended one marked in the legend, and the sentence of the monitor page.
  A scene without a reset of the kind in hand leaves only the rule card; a scene whose data
  cannot be trusted (stale, confirming, a reset just spent) gives the reason as a notice.
- Statistics is ZCode's Usage page as a narrow screen has it, a page in two
  parts. 用量 takes today, the last 7 or the last 30 days, and steps back
  through earlier weeks and months: four figures with their change against the
  time before (tokens, credits, calls, cache hit rate); a trend stacked by model
  or by the kind of token, in credits or in tokens, its bars touched for a
  readout; the share of each model with its tokens, credits and calls; what
  each hour of the day cost, Peak Hours marked, and the share spent at half
  price; twenty weeks of activity as a heatmap with the streaks and the peak
  day. 记录 lists every Five-Hour Window and every Weekly Cycle with what it
  left at its refresh, keeps the ledger of wasted credits and the speeds. A
  window or a cycle is a page of its own with its curve and its facts; today's
  tokens are known by the hour, so the window in progress shows them and the
  finished ones show credits alone. The figures are what the plan's usage
  endpoints return (today by the hour, 7 and 30 days by the day, a year of
  activity); the sample is built to close with the ledger of the first design.
- Settings is ZCode's Settings page as a narrow screen has it: a strip of
  sections on the page (提醒, 重置额度, 后台运行, 账号), each a page with a heading
  and cards of rows. A choice is a select that opens a dropdown, a toggle a
  switch, the monitoring mode a segmented control, a row that leads elsewhere a
  chevron at its right.
- The self-check (运行自检), the setup step (后台运行) and the account form are
  pages with the same head, made of the same settings rows and form fields.
- Scale, surfaces and gaps follow three rules. A control keeps ZCode's height
  (a select trigger 32, a segmented control 32 with 28 buttons, a switch 32 by
  18, a small button 28, a section button 32) and reaches the 44 px a finger
  needs by its target reaching out of the box, never by growing the box; only
  a field and a full-width action are 44 tall. A box is a surface first: a
  card, a notice, a pill and a button have no outline, a line is drawn only on
  a field, on the trigger of a select, between rows and on an overlay (in the
  light theme a card keeps a faint edge, white on the page grey being unreadable
  without it). The gaps are one rhythm and never two: 16 from a heading to
  what it names, 24 between the blocks of a page, 8 from a group heading to
  its card.
- The words on the screen follow the owner's laws and `better-writing`: no 、,
  no 「」, no bracket, dash, interpunct or colon as glue; no coined word (the
  glossary's term or a plain word); no colloquial sentence or particle; a
  label is a noun phrase of about 12 characters at most, a button starts with
  its verb, a notice states a fact in short sentences; no emoji, no chatty
  evaluation, no hedge. `copysweep.py` in the tools folder checks the signs
  and the known words; a coined word is caught only by reading the list.
- A heads-up alert has its action only once expanded, as HyperOS draws it: a
  tap on it stands for the system's downward swipe.

The full list of URL parameters is in the comment at the top of `src/head.html`
and so is repeated in the built file. The ones used most:

- `state=` one of about twenty situations (normal, low, used up, weekly used up,
  stale, a dead key, the background restricted, a reset about to run out, the
  moment after an automatic reset, ...)
- `accounts=1|2|3`, `key=`, `tab=stats`, `range=cycle|w12` (the first design's
  page), `theme=light|dark`
- `ts=1..2`, the phone's font-size setting
- `auto=off|low|expiring|auto`, the automatic reset: never, when an allowance
  has 1 % left, one minute before a reset runs out, or both rules at once
- `open=resets|auto|account|settings|menu|alert|onboard|health|stats|win|cyc`,
  `notif=<id>` an alert as the system draws it, `&expanded=1` that heads-up
  expanded with its action. `open=stats` takes `ztab=usage|record`,
  `zrange=today|7d|30d`, `zm=credits|tokens`, `zby=model|type` and
  `zhist=w5|wk`; `open=win&w=<n>` and `open=cyc&c=<n>` open the page of one
  window or cycle over the statistics; `open=settings&sec=resets` the section
  with the plan of the current scene. `state=resetq` is the owner's example of
  2026-12-01: used up, an hour to the refresh, a reset in hand
- `bare=1` the screen only, `freeze=1` the clock stopped

## First run and the background

Adding the first account (`open=account&acc=empty`, then 添加账号) is followed
by the setup page of ADR-0002: five settings of the system, each with its
reason, and a way to ask for on-demand monitoring instead. A tap on one of its
rows stands for the return from the screen of the system. The page can be
reached again from the settings page (权限) and from the self-check page
(设置, 后台运行自检, or `open=health`). The self-check shows what the app would
log, here sample logs: polls run against polls planned for the last day and
the last night, how the service came back, the last fetches, and what is left
to set up. Its verdict names the first thing that is wrong. `setup=pending`
starts with nothing set up; `state=night` is a night with interruptions, which
the monitor page says once; `state=degraded` is a phone that restricts the app;
`mode=ondemand` is the mode without background activity, in which the settings
page offers no alerts and no permissions.

The automatic reset only runs while the clock does. Open the page without
`freeze=1`, pick a state where an allowance is used up, and watch the rule spend
a reset: a toast, a line under the heading for ten minutes, and a notification
in the shade.

## Sources

```
src/head.html      the page head: the plan, the URL parameters, what is real and what is fake
src/body.html      the markup of every screen and overlay
src/app.js         the state model, the scenarios, the renderers, the overlays
src/styles.css     the first design
src/skin-zcode.css the second design, appended after the first; every rule in it is scoped to the screen's skin
build.py           assembles the one file
```

Every number is reconciled sample data and every "fetch" is arithmetic: there is
no network, no persistence and no real key. What the numbers and the words are
allowed to be comes from `docs/research/` and `docs/adr/`; `GLOSSARY.md` names
the concepts. The two things this prototype settled so far are in those
documents, not here.
