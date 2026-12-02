# Research: usage-allowance, reset-countdown and burn-rate UIs (prior art)

Research ran 2026-11-25 and was written up 2026-11-26. Two GLM Coding Plan
five-hour-limit interruptions split the session, so this file is written
incrementally: sections marked **IN PROGRESS** were not finished when the
pass you are reading was saved, and later passes append below the marker.

Confidence tags: high = a primary source states it directly (official doc
page, official screenshot, or first-party source code read as text); medium
= primary source implies it or strong secondary corroboration; low = single
weak source. [community] = user-generated evidence (GitHub issues, forum
posts, third-party READMEs); it is quoted for voice-of-customer only.
Terms follow `GLOSSARY.md` (Usage Credit, Five-Hour Window, Weekly Cycle,
Reset Card, Burn Rate, Wasted Credits, Lead Time, Alert Threshold, Watch
Mode).

## 0. Method and evidence base

- Official docs fetched as raw markdown or HTML: developers.openai.com,
  help.openai.com, code.claude.com, support.claude.com, docs.bigmodel.cn,
  docs.z.ai, zcode.z.ai, cursor.com, docs.github.com, antigravity.google,
  docs.devin.ai, docs.cline.bot, platform.minimaxi.com, kimi.com,
  docs.trae.cn, developer.android.com, mi.com/global/support.
- First-party source code read as text (never executed): `openai/codex` TUI
  (`main` on 2026-11-25), `google-gemini/gemini-cli` UI, `steipete/CodexBar`
  localisation, `hyunnnchoi/CodexBar-android`, AOSP `Settings` string tables
  (`aosp-mirror/platform_packages_apps_settings`, `main`).
- Vendor string tables for MIUI 网络助手 were read from zh-rCN resource dumps
  hosted in third-party repositories (wording is Xiaomi's; versions are the
  MIUI 8 to MIUI 12 era) [medium].
- Behind a sign-in wall, not captured: the bigmodel.cn 用量统计 page (the URL
  redirects to `/login?redirect=%2Fcoding-plan%2Fpersonal%2Fusage`),
  chatgpt.com/settings/usage, claude.ai settings.
- Reference screenshots (20 so far) are saved under
  `C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\prior-art\`
  and indexed in section I. File names say `official` or `community`.

## A. AI coding-plan usage UIs

### A1. OpenAI Codex / ChatGPT

Where it lives. `/status` and `/usage` in the CLI; `/status` in the IDE
extension; Settings > Usage on the ChatGPT web; Settings > Usage & billing in
the desktop app; a usage summary in the account menu.
Sources: https://developers.openai.com/codex/pricing [high];
https://developers.openai.com/codex/cli/slash-commands [high];
https://help.openai.com/en/articles/20001498-how-resets-work-in-codex [high].

What the docs say. "You can find your current limits in the Codex usage
dashboard. If you want to see your remaining limits during an active Codex
CLI session, you can use `/status`." `/usage` is documented as "View account
token usage or use a rate-limit reset." The plan table footnote reads "The
usage limits for local messages and cloud tasks share a five-hour window.
Additional weekly limits may apply." Source: the two developers.openai.com
pages [high]. The help centre says "You will be able to see your combined
remaining usage and reset times in Settings → Usage."
Source: https://help.openai.com/en/articles/20001625-understanding-chatgpt-and-codex-usage-limits [high].

Hero, bar and wording (CLI `/status`, from the official test snapshot):

```
  Context window:  100% left (2.2K used / 272K)
  5h limit:        [███████████░░░░░░░░░] 55% left (resets 09:25)
  Weekly limit:    [██████████████░░░░░░] 70% left (resets 09:55)
  Credits:         Available
```

Source: https://github.com/openai/codex/blob/main/codex-rs/tui/src/status/snapshots/codex_tui__status__tests__status_snapshot_includes_credits_and_limits.snap [high].

- Hero is **remaining percentage**; the 20-segment bar is filled by the
  remaining share. The code comments the contract: "Passing a used
  percentage by mistake will invert the bar and mislead users." Label order
  is the short window first ("5h limit"), then "Weekly limit", then credits.
  Source: https://github.com/openai/codex/blob/main/codex-rs/tui/src/status/rate_limits.rs [high].
- Reset text is an **absolute local clock time**: same day gives "09:25",
  another day gives "07:08 on 7 May".
  Source: https://github.com/openai/codex/blob/main/codex-rs/tui/src/status/helpers.rs (`format_reset_timestamp`) [high].
- Staleness and missing states have explicit copy: a snapshot older than
  15 minutes yields "Warning: limits may be stale - start new turn to
  refresh."; no data yields "Limits: data not available yet" or "Limits: not
  available for this account" [high, same files and snapshots].
- A persistent hint line above the composer appears only near the limit and
  degrades with width: "⚠ 5h limit: 8% left · resets at 1:00 PM · /status",
  then "⚠ 5h limit: 8% left", then "⚠ 5h 8% left". It adds the word "only"
  at 95% used, turns bold at 90% used, shows "<1%" when the server reports
  100% used ("100% alone does not prove a hard stop"), and always picks the
  window with the **lowest remaining capacity**.
  Source: https://github.com/openai/codex/blob/main/codex-rs/tui/src/chatwidget/usage_notice.rs [high].
- One-time warnings fire once each at 50, 75, 90 and 95% used: "Heads up, you
  have less than {n}% of your {5h|weekly|daily|monthly} limit left. Run
  /status for a breakdown." The notice threshold is 50% used for Plus and
  Team on the 5h window, otherwise 75% used. At 90% a picker offers "Approaching
  rate limits / Switch to {model} for lower credit usage?".
  Source: https://github.com/openai/codex/blob/main/codex-rs/tui/src/chatwidget/rate_limits.rs [high].
- Polling densifies near exhaustion, which is the Watch Mode behaviour the
  glossary describes: 60 s normally, 30 s at ≥75% used, 15 s at ≥90%, 5 s at
  ≥99% [high, same file].
- Exhaustion copy: "rate limit exceeded: Please try again in 10s." in the
  transcript [high,
  https://github.com/openai/codex/blob/main/codex-rs/tui/src/chatwidget/snapshots/codex_tui__chatwidget__tests__rate_limit_exceeded_error.snap];
  in the desktop app, users quote "You've hit your usage limit. Upgrade your
  plan or add credits to continue, or try again at Jul 25, 2026, 11:09 AM."
  [community, https://github.com/openai/codex/issues/34360].

Reset Cards (OpenAI calls them resets). This is the closest analogue to the
GLM Reset Card.

- Hint "You have 2 usage limit resets available. Run /usage to use one.";
  picker "Usage limit resets / 2 usage limit resets available. / Full reset
  (Weekly + 5 hr) · Expires 09:39 on 18 Jun 2026 / Does not expire";
  confirm "Use this reset? … Yes, use reset — Reset your weekly and 5-hour
  usage limits. / No, go back — Choose a different reset".
  Source: https://github.com/openai/codex/blob/main/codex-rs/tui/src/chatwidget/snapshots/codex_tui__chatwidget__tests__rate_limit_reset_popup_states.snap [high].
- State copy in the same picker: "You don't have any usage limit resets
  available.", "Your usage does not need a reset right now.", "Usage reset.
  You have 1 usage limit reset left.", "Couldn't load usage limit resets.
  Please try again.", "Resetting your usage..." [high].
- Desktop and web rules: the usage summary shows "1 reset available" or
  "Full reset"; a banked reset is usable only if "at least one allowance it
  covers must have less than 80% remaining", otherwise "Your usage does not
  need a reset right now," and the reset is kept; "each covered allowance
  below 100% is restored to 100%"; "Before a new usage period starts, the
  displayed time may be an estimate and can change."; a History view lists
  "Reset received" and "Reset used" over 30 days, and "Available shows the
  banked resets you can still use and their expiration dates."; "Buy an
  instant reset beside your usage meter". Referral resets are "usable for
  30 days after they're granted."
  Sources: help.openai.com article 20001498 [high];
  https://developers.openai.com/codex/pricing [high].
- An assistant may spend a reset on the user's behalf if "Allow your
  assistant to use resets" is on; it "requires your main 5-hour or weekly
  allowance to have 10% or less remaining." Source: article 20001498 [high].

GUI wording, as reported by users (no official screenshot found).

- Settings → Usage uses relative countdowns with spelled-out units: "5-hour
  limit: 98% remaining, resets in 4 hours 30 minutes." and "Weekly limit:
  84% remaining, resets in 6 days 18 hours." [community,
  https://github.com/openai/codex/issues/56889].
- The account menu used to show absolute times: `Usage remaining` → `5h`,
  `97%`, `6:23 PM`; `Weekly`, `95%`, `Jun 7` [community,
  https://github.com/openai/codex/issues/25471]. An earlier mobile layout
  collapsed both windows to the smaller one in the header: "Rate limits
  remaining 10%" above rows "5h 100% 11:24 PM" and "Weekly 10% Feb 23"
  [community screenshot, image 14].
- Enterprise desktop page: "Monthly usage shows your personal credit limit
  across Work and Codex, credits used, remaining allowance, and available
  reset information"; the card may show percentages or exact amounts
  depending on an admin setting; chat usage "generally refresh about once
  per minute".
  Source: https://help.openai.com/en/articles/20001478-reviewing-work-and-codex-usage-and-using-personal-analytics-in-chatgpt-desktop [high]; images 10 to 12.
- Telemetry is whole-percent only [community,
  https://github.com/openai/codex/issues/49645].

Voice of the customer.

- Long tasks die at the window boundary. "a single task often has to be
  resumed across 3-4 separate 5-hour windows"; the request asks to "Mark the
  conversation as waiting for quota and show the scheduled resume time."
  [community, https://github.com/openai/codex/issues/28931, +86].
- Surprise resets destroy budgeted remainder, i.e. Wasted Credits. "These
  unexpected resets destroy my surplus … If they're meant to be gifts to
  users, then they should be top ups, not resets."
  [community, https://github.com/openai/codex/issues/16423, +43].
- Meter disagrees with the gate. "I checked and it said I had 99% of my usage
  left. So then I wasted one of my weekly resets"; a commenter reports the
  same with "100% Weekly usage remaining"
  [community, issue 34360 and https://github.com/openai/codex/issues/58253].
- Format preferences split. "My brain parses "resets at 14:00" far better
  than it does "resets in 3 hours"." [community, issue 56889].
- Removing the gauge hurt. The usage rows were removed from the avatar menu
  and users asked for them back [community, issue 56889, +5].
- Unlabelled polarity confuses. A user could not tell whether "97%" meant
  remaining or used, nor what "Weekly" covered [community, issue 25471].

### A2. Anthropic Claude (Claude Code, web, desktop)

Where it lives. `/usage` in Claude Code (Settings > Usage tab of the
command); Settings > Usage on claude.ai; a "usage ring" under the prompt box in
the Desktop app; `rate_limits` fields for a custom status line.
Sources: https://code.claude.com/docs/en/costs [high];
https://code.claude.com/docs/en/desktop [high].

What the docs say. "Paid plans have two types of usage limits: a session limit
that resets every five hours, and weekly limits that reset once every week."
"You can see how much you've used and the time remaining under Current session
in Settings > Usage." "You can see your next reset time in Settings > Usage."
Source: https://support.claude.com/en/articles/11647753-how-do-usage-and-length-limits-work [high].

Hero, bar and wording.

- `/usage` is **used-first** with absolute reset times, in the only screenshot
  found (January 2026, community): tab header "Settings: Status Config Usage";
  "Current session" bar "84% used" with "Resets 3:59pm (Asia/Kuala_Lumpur)";
  "Current week (all models)" bar "28% used" with "Resets Jan 27 at 5:59pm
  (Asia/Kuala_Lumpur)"; footer "esc to cancel" [community screenshot, image
  15, https://github.com/anthropics/claude-code/issues/19673].
- Current build: "Subscribers see plan usage bars, activity stats, and a
  usage breakdown on the same screen"; a usage-credits row shows spend against
  a monthly limit, or "Unlimited"; "Press d or w to switch between the last 24
  hours and the last 7 days". Source: code.claude.com/docs/en/costs [high].
- Freshness and failure copy: on a failed fetch "/usage shows the last usage
  bars it loaded on this machine within the past 60 minutes, along with a
  Showing last-known usage note stating how long ago that data was fetched.
  Press r to retry"; and "A message such as rate limited until 3:14am in
  /usage means Claude Code can't fetch your plan limits again until then, not
  that your work with Claude is limited." [high, same page].
- Status-line data model exposes `rate_limits.five_hour.used_percentage` (0 to
  100) and `resets_at`; the sample script prints `[Model] | 5h: 85% 7d: 40%`
  [high, https://code.claude.com/docs/en/statusline].

Warnings and exhaustion.

- Warning: "You've used 85% of your session limit · resets 3:45pm".
  Exhaustion names the window and the return time:
  "You've hit your session limit · resets 3:45pm" /
  "You've hit your weekly limit · resets Mon 12:00am" /
  "You've hit your Opus limit · resets 3:45pm" /
  "You've hit your Sonnet limit · resets 3:45pm".
  "Usage counts against the session and weekly allowances at the same time."
  Source: https://code.claude.com/docs/en/errors [high].
- Waiting state (v2.1.234+), two lines pinned at the bottom:

```
Usage limit reached · limit resets 3:45pm
Continuing automatically at 3:45pm · Esc to cancel
```

  then "Continuing shortly · Esc to cancel", then "Usage limit reset ·
  Continuing automatically". After a long sleep: "Your usage limit has reset"
  / "Press enter to continue". After three continuations: "Automatic continue
  stopped after repeated usage-limit hits". `/rate-limit-options` offers
  "Don't continue automatically" and "Wait here, then continue automatically".
  No automatic wait starts when "A reset more than 24 hours away".
  Source: https://code.claude.com/docs/en/interactive-mode [high].

Reset Cards (Anthropic calls them limit resets).

- "Limit resets are given occasionally to eligible plans."; "Five-hour reset:
  your five-hour session limit goes back to full right away. Weekly reset:
  your weekly usage limit goes back to full right away."; "Your weekly limits
  still reset on their usual day and time."; "You don't have to wait until
  you reach a limit to use it."; "Once you use it, you can't undo it."; "If
  your limit reset has an expiry, the expiry date will be shown in Settings >
  Usage."; flow "Click "Reset for free" in the Limit resets section." then
  "Confirm by clicking "Reset for free.""; "The same "Reset for free" button
  appears on the message you see when you reach a limit."; "An unused reset
  expires on the day and time listed on the offer."; not available in the
  terminal or IDE.
  Source: https://support.claude.com/en/articles/17007452-what-is-a-limit-reset [high].

Voice of the customer.

- Burn feels unpredictable. "My session credit was exhausted in 45 minutes …
  The usage meter looked more like a download meter."
  [community, https://github.com/anthropics/claude-code/issues/16157, issue +697, comment +120].
- Weekly limits "Making Claude Subscriptions Unusable" [community,
  https://github.com/anthropics/claude-code/issues/9424, +115].
- Meter disagrees with the gate: "You've hit your limit" at "84% used";
  "Its hard to plan a project correctly if the limits are not reliable."
  [community, issue 19673, +77].
- The gauge was moved away: "Bring back the usage stats panel on the Desktop
  new session screen" [community,
  https://github.com/anthropics/claude-code/issues/102264, +107].
- Format flip in the VS Code extension: relative ("in one day") was replaced
  by absolute "Resets Tue, Nov 3 at 4:00 PM" / "Resets at 6:40 PM"; the
  requester proposes "Resets in 1d 2h (Tue, Nov 3 at 4:00 PM)" because "the
  question is "how long do I have to make this budget last?"" [community,
  https://github.com/anthropics/claude-code/issues/106446].
- A Reset Card found too late wastes its value: "这周提前3天用完，结果刚刚发现额度重置卡。结果重置后只有不到9小时本周又重置" / "好可惜，提前2天发现就好了" / "20点40重置额度，20点50一个月套餐到期，任务最后10%没做完" [community,
  https://www.nodeseek.com/post-960982-1].

### A3. Z.ai GLM Coding Plan (Z Code, docs.bigmodel.cn, docs.z.ai)

Official vocabulary (zh-CN). The plan "采用 **每 5 小时限额 + 每周限额** 的使用机制，您可以在
[用量统计](https://www.bigmodel.cn/coding-plan/personal/usage) 中查看当前的额度消耗情况与剩余额度。"
The usage page is linked as "用量统计"; usage-notes.md says "查看套餐用量进度".
Source: https://docs.bigmodel.cn/cn/coding-plan/faq [high];
https://docs.bigmodel.cn/cn/coding-plan/usage-notes [high].

- Allowance is counted in 积分: table columns "5 小时积分" and "每周积分" (Lite
  2,000 / 10,000; Pro 12,000 / 60,000; Max 28,000 / 140,000). "5 小时积分：采用动态刷新机制，积分额度在请求消耗 5 小时后刷新重置。"
  "周积分：自套餐下单时起，以 7 天为一个周期刷新。"
  Source: https://docs.bigmodel.cn/cn/coding-plan/overview [high].
- Peak rule as the vendor words it: "非高峰时段内，模型调用按基础积分消耗的 50% 抵扣。" with "高峰时段：每周一至周五的
  14:00～18:00 （UTC+8）。" The vendor frames Peak Hours as an off-peak
  discount, not as a peak multiplier; `GLOSSARY.md` words it as "counts
  double". Both are arithmetically the same, but UI copy should follow the
  vendor's "非高峰 50%" framing because that is what the owner reads on the
  official page. [high for the quote; the copy advice is ours]
- Reset Card rules: "额度重置卡是 GLM Coding Plan 在特定活动期间向用户发放的权益，使用后可将已消耗的套餐额度恢复至满额状态，无需等待下一个自然重置周期。";
  "额度重置卡分为 5 小时限额重置和周限额重置两种。使用周限额重置卡时，5 小时限额会同步回满";
  "使用重置卡后，会同时刷新该额度的重置周期，即从使用时刻起重新计算下一个重置时间点。";
  "每张重置卡均有独立的使用有效期，过期后自动失效。"; "可在您套餐的用量统计页面查看"。
  Source: https://docs.bigmodel.cn/cn/coding-plan/faq [high].
- Exhaustion: "当套餐额度耗尽后，需要等待下一个 5 小时周期恢复额度，系统不会继续消耗您的其他资源包/账户余额。"
  [high, same page].
- English terms on z.ai: "Quota Reset Card", "5-hour quota reset", "weekly
  quota reset", "You can view the progress of your quota consumption in the
  subscription".
  Source: https://docs.z.ai/devpack/faq [high].

First-party client: Z Code (设置 → 使用统计 → 个人套餐). This is the UI the
plan's own vendor ships, so it is the strongest convention for a GLM app.

- "个人套餐 读取 Z.ai / BigModel Coding Plan 的剩余额度与消耗"; the 剩余额度
  block shows "5 小时剩余、每周剩余、工具调用 与 ZCode MCP 的剩余百分比及下次重置时间，只显示当前套餐提供的额度项；有可用重置次数时显示
  重置"; "页面会显示最近刷新时间，可点击旁边的刷新图标手动更新".
  Source: https://zcode.z.ai/cn/docs/usage-stats [high]; English alt text
  "Individual Plan: quota remaining, activity, and token activity" at
  https://zcode.z.ai/en/docs/usage-stats [high].
- Screenshot (official, 2026-10-19 build, images 1 and 2). Title "使用统计"
  with pill tabs "应用用量 | 个人套餐". Section header "剩余额度" plus a green
  pill "🎁 获得8次重置额度"; right-aligned "最近刷新时间：2026/10/19 17:09 ⟳".
  Three cards in a row: "5 小时剩余" with a green "重置" tag, big "99%",
  smaller "10月19日 19:33", thin blue bar; "每周剩余" + "重置", "99%",
  "10月22日 09:59", green bar; "ZCode MCP ⓘ", "100%", "10月20日 00:00",
  orange bar. Below: "活跃度" row "15.2 亿 累计 Token 数 | 1.5 亿 峰值 Token
  数 | 8 天 1 小时 4 分钟 累计使用时长 | 92 天 当前连续天数 | 92 天 最长连续天数",
  then a "Token 活动" heatmap with "每日 | 每周 | 累计".
- Burn Rate as the vendor shows it (image 3): section "用量趋势" with "近 7 日 |
  近 30 日"; stat cards "82.4% Cache 命中率 -15%" (red delta), "5,110 积分总数",
  "730 日均积分"; toggles "积分消耗 | 用量消耗" and "模型 | 工具"; "消耗总量：4,860
  积分"; stacked bars per day "10月13日 … 10月19日". There is no projected
  time-to-exhaustion in the first-party UI.
- Reset Card flow in Z Code: "剩余额度 标题旁会显示累计获得的重置次数（如“获得8次重置额度”）；有可用次数时，对应额度卡片上会出现
  重置。点击后在 可重置额度 面板中确认，该额度随即恢复，并标记为已重置；每次重置会用掉 1 次重置机会，重置后无法撤销。";
  "点击重置会打开 可重置额度 面板，列出每张卡的到期时间；有多张时，优先使用最早获得的一张。"
  (earliest-expiry-first use of the Card Validity Period) [high].
- Off-peak issuance: "ZCode 会在闲时向 Coding Plan 用户发放 5 小时额度重置卡，需同时满足：处于闲时时段、5 小时用量超过阈值、当日发放次数未达上限。…
  发放后，新建任务页输入框右下角会出现重置提示。" [high].
- The web 用量统计 page could not be captured (sign-in wall).

Community notes. Paid users were granted three Reset Cards on 2026-10-22,
"有效期到 12 月 22 日", visible "打开 Coding Plan 套餐的用量统计页" [low,
promo aggregator https://www.aipromonow.com/promos/zhipu-glm-coding-plan-paid-users-3-reset-cards-oct2026].

### A4. Other plans

**Cursor** (now sold under "The X Subscription"). "open **Usage** at
grok.com/dashboard. It shows how much of your weekly pool you've used, the
next reset date, and your prepaid credit. Your editor settings show the same
remaining usage."; on the limit "You'll see a notification in the editor.";
legacy plans show a "Spending" tab with "real-time usage for both pools,
remaining allowance, and any on-demand charges."
Source: https://cursor.com/help/models-and-usage/usage-limits [high].
Hero wording is "remaining usage"; reset is a date, not a time.

**GitHub Copilot**. "Premium requests" became "AI credits" on 2026-06-01.
The settings card reads "Usage" > "Usage this cycle" and shows "450 / 1,000 AI
credits used" or "100 AI credits used"; when exhausted on Business or
Enterprise "you'll see a banner on GitHub.com offering you the option to
request more budget from your administrator"; in VS Code the status-bar icon
shows "your progress towards any limits on your plan, and the date your
allowance resets".
Source: https://docs.github.com/en/copilot/how-tos/manage-and-track-spending/monitor-ai-usage [high].
Budgets alert "when you reach 75%, 90%, or 100% of your budget"; legacy
premium requests "reset on the 1st of each month at 00:00:00 UTC".
Source: https://docs.github.com/en/copilot/reference/copilot-billing/request-based-billing-legacy/monitor-premium-requests [high].

**Google Gemini CLI** (first-party code). Hero is used percent with a relative
reset: "85% used (Limit resets in 1h)"; terse mode prints "85%"; exhausted is
"Limit reached, resets in 1h"; details add "Usage limit: {n}", "Usage limits
span all sessions and reset daily." and "Please /auth to upgrade or switch to
an API key to continue."
Source: https://github.com/google-gemini/gemini-cli/blob/main/packages/cli/src/ui/components/QuotaStatsInfo.tsx and its test snapshot [high].
- Thresholds: `QUOTA_USED_WARNING_THRESHOLD = 80`, `QUOTA_USED_CRITICAL_THRESHOLD
  = 95` (percent used); colour is `theme.status.warning` at 80 and
  `theme.status.error` at 95 [high,
  https://github.com/google-gemini/gemini-cli/blob/main/packages/cli/src/ui/utils/displayUtils.ts].
- The persistent indicator is hidden below the warning threshold
  (`if (!forceShow && usedPercentage < QUOTA_USED_WARNING_THRESHOLD) return
  null`), i.e. quiet while healthy [high, `QuotaDisplay.tsx`].
- Three reset formats exist in code: terse "1h 5m"; column "3:45 PM (1h 5m)";
  full "1 hour 5 minutes at 3:45 PM GMT+8". The countdown rounds **up** to
  whole minutes and never shows seconds.
  Source: https://github.com/google-gemini/gemini-cli/blob/main/packages/cli/src/ui/utils/formatters.ts [high].

**Google Antigravity**. `/usage` (alias `/quota`) opens a "Models & Quota"
panel listing groups ("GEMINI MODELS", "CLAUDE AND GPT MODELS") with
"Weekly Limit Remaining" and "Five Hour Limit Remaining" bars, "100.00%", and
the state line "Quota available" (official screenshot, image 9); weekly is
listed before the five-hour window. "The models in a group share a weekly
limit and a five-hour limit." Source: https://antigravity.google/docs/cli/commands/usage [high].
- Data model for status lines: `quota` maps bucket ids to `remaining_fraction`
  or `remaining_amount`, `reset_time`, `reset_in_seconds` [high,
  https://antigravity.google/docs/cli/statusline]. Remaining-first with both
  absolute and relative reset data.
- Plan copy: Pro has "A high, generous quota, refreshed every five hours until
  the weekly limit is reached"; overage setting "Never: Never use AI credits
  automatically; wait until the baseline quota refreshes".
  Source: https://antigravity.google/docs/plans [high].
- Status line shows "AI Credits: 42" and "When your remaining AI credits drop
  below the warning threshold, the statusline indicator highlights".
  Source: https://antigravity.google/docs/cli/credits [high].

**Windsurf (now "Devin Desktop")**. Since March 2026 "a daily and weekly usage
allowance that refreshes automatically"; "Your quota resets on a daily and
weekly basis, based on the calendar date."; "You can check your remaining quota
and when it resets from the usage meter in Devin Desktop".
Source: https://docs.devin.ai/desktop/accounts/quota [high].

**Cline**. Pay-as-you-go "Cline credits" is the default. The flat plan
"ClinePass measures usage against three limits: **5-hour rolling window** …
**Weekly** … **Monthly**"; "To check your current usage, visit your Cline
dashboard." Source: https://docs.cline.bot/getting-started/clinepass [high].
Dashboard wording not verified.

**Kimi Code**. Console cards (official screenshot, image 7): "本周用量 ⓘ" with
link "加油包购买", big "85%", right-aligned "120 小时后重置", black bar; "频限明细 ⓘ"
with "85%" and "3 小时后重置"; "我的权益" "Allegretto / 会员"; "模型权限" "K2.7 Code /
标准版/高速版（6x 速度 · 3x 消耗）"; section "额度加油包" card "当前余额 $42.23",
"本月消费 15.54%", "$7.77 / 上限 $50.00".
- Rule: "当你的周额度（老会员）或 5 小时额度任意一项消耗超过 80% 时，进度条卡片会出现【加油包购买】按钮";
  "登录 Kimi Code 控制台可随时查看剩余额度与频限状态"; "查询用量 … CLI：在命令行中输入 /usage 直接查询".
  Source: https://www.kimi.com/code/docs/kimi-code/membership [high].
- CLI `/usage` (official screenshot, image 8): "Usage" > "Session usage" >
  "Context window [bar] 0.0% (0 / 262.1k)" > "Plan usage": "Weekly limit [bar]
  0% used  resets in 4h 30m" and "5h limit [bar] 0% used  resets in 2h 30m" >
  "Extra Usage": "Used this month ¥240.99", "Monthly limit ¥3000.00", "Balance
  ¥159.01". Used-first, compact countdown.
- Exhaustion promise: "会保证「最后一次模型调用」即使计费超限也完成，但不保证整个任务一定跑完。"
  [high, same page].

**MiniMax M Plan**. "额度按两个时间窗口自动刷新"; table "5 小时窗口 | 周窗口";
"开始计时 第一次使用时"; "未用完的额度不会累积到下一个窗口，也不会结转到下一个计费周期。";
"在 [套餐用量] 页面，可以查看当前套餐的已用额度和用量分析"; CLI `mmx quota`;
separate FAQ "额度充足，为什么仍然限流？".
Source: https://platform.minimaxi.com/docs/m-plan/usage-rules [high]. Wording
is used-first ("已用额度"). No screenshot in the docs.

**Qwen Code**. Only a test snapshot was found: "Model usage" row "Pro ▬▬▬ 25%
Resets: 1:30 PM (1h 30m)", plus the Gemini-derived "85% used (Limit resets in
1h)" component with 80/95 thresholds. Whether "25%" is used or remaining is
unresolved. Source: https://github.com/QwenLM/qwen-code/blob/main/packages/harness/cli/src/ui/components/__snapshots__/ModelQuotaDisplay.test.tsx.snap [low].

**Trae (ByteDance)**. "TRAE 采用以积分为核心的计费体系"; monthly "积分/月"
2,000 / 4,000 / 12,000 / 40,000; "每 1000 积分 50 元"; add-on credits "有效期为
31 个自然日". No five-hour window is documented on this page; the usage page
was not reached. Source: https://docs.trae.cn/ide_plans-and-billing [high].

## B. Open-source monitors

**steipete/CodexBar** (macOS and Linux, ★23,334, MIT). "keeps AI coding-provider
limits visible and shows when each window resets"; "Per-provider session,
weekly, and monthly windows with countdowns to the next reset — stop guessing
whether to start that long task." 115 providers, including "z.ai — API token
for personal/team quota, MCP, 5-hour, and hourly usage windows" and Kimi
"weekly quota + 5‑hour rate limit".
Source: https://github.com/steipete/CodexBar [community].

- Hierarchy (official README screenshot, image 16): provider tabs "Codex |
  Claude | Cursor | Droid | Gemini | Copilot" each with a status dot; title
  "Claude"; "Updated just now" with plan "Max" on the right; "Session" bar,
  "2% used" left and "Resets in 3h 53m" right; "Weekly" bar, "3% used",
  "Resets in 3d 20h", then a pace line "Pace: Behind (-42%) · Lasts to reset";
  "Sonnet" bar; "Extra usage" "This month: $0.00 / $2000.00" and "0% used";
  "Cost" "Today: $0.04 · 15K tokens"; menu "Add Account…", "Usage Dashboard",
  "Status Page".
- Burn Rate vocabulary in the current source: "Pace: {left} · {right}",
  "On pace", "{n}% in deficit", "{n}% in reserve", "Estimated: {n} session
  quotas left", "≈{n} full 5h windows of weekly left · {n} windows until
  reset", "Projected empty in {t}", "Runs out in {t}", "({n}% risk)", "Lasts
  until reset", "1.5× headroom". Predictions use "local Codex usage history
  (8 weeks)". Source: https://github.com/steipete/CodexBar/blob/main/Sources/CodexBar/UsagePaceText.swift [high].
- Alert copy (en): "Warns when session or weekly quota remaining crosses
  configured thresholds."; "{Provider} {window} quota low"; "{n} left.
  Reached your {n}% {window} warning threshold."; two tiers "Warning" and
  "Critical"; "Warn at" is set in **remaining** percent; "Draw threshold tick
  marks on usage bars when quota warnings are configured."; "Notifies when
  the 5-hour session quota hits 0% and when it becomes available again.";
  "Session quota is available again."; "Show reset time when quota runs out —
  At 0% remaining, show the time until reset instead of the percentage";
  "Warns for Codex and Claude when session or weekly pace may run out before
  reset."; "At the current pace, this quota may run out in {t}, before it
  resets." A pace warning fires once per window per reset cycle when the
  projected run-out probability is at least 0.5.
  Sources: https://github.com/steipete/CodexBar/blob/main/Sources/CodexBar/Resources/en.lproj/Localizable.strings and
  https://github.com/steipete/CodexBar/blob/main/Sources/CodexBar/PredictivePaceWarnings.swift [high].
- Chinese wording of the same strings (the de-facto zh-Hans vocabulary of
  the most-used monitor): "配额耗尽与恢复", "%@ 会话额度已用尽", "剩余 0%。可用时会通知你。",
  "会话额度已重新可用。", "额度重置通知", "%1$@ %2$@额度已重置", "新额度已可用。",
  "%1$@ 的 %2$@ 额度偏低", "剩余 %1$@。已达到 %2$d%% 的 %3$@ 预警阈值。", "警告" / "严重",
  "配额用尽时显示重置时间" / "剩余 0% 时，显示距重置的时间而非百分比", "用量条", "在用量条上绘制阈值刻度标记。",
  "显示剩余/已使用百分比（例如 45%）", "同时显示百分比和进度（例如 45% · +5%）",
  "%@ 剩余", "%@后重置", "节奏：%@", "节奏正常", "预计 %@ 后耗尽", "即将耗尽", "持续到重置",
  "每周额度约剩 %d 个完整 5 小时窗口 · 距重置还有 %d 个窗口", "优先显示已耗尽的配额",
  "根据本地用量历史估算的配额", "使用量低于预期进度时显示绿色（有余量）；高于预期时显示红色（可能提前耗尽配额）。"
  Source: https://github.com/steipete/CodexBar/blob/main/Sources/CodexBar/Resources/zh-Hans.lproj/Localizable.strings [high for the strings; translation quality not judged].

**hyunnnchoi/CodexBar-android** (Kotlin, ★15, last push 2026-03-30, known
issue renewing Claude tokens). "Android port of CodexBar".
Source: https://github.com/hyunnnchoi/CodexBar-android [community].

- Dashboard (README screenshot, image 17): Material 3 dark; one card per
  provider with brand icon and plan chip ("Claude", "Codex [Pro]", "Gemini
  [Paid]"); rows "5-Hour", "7-Day", "Sonnet", "Pro", "Flash"; thick rounded
  bar with a single accent colour; right-aligned "42% left" over "Resets in
  8m", "93% left" over "Resets in 6d 14h", "100% left" over "Resets in 23h
  59m". No colour change is visible at 42% left.
- Surfaces: Quick Settings tile (label "CodexBar", subtitle = provider names
  joined by " | ", subtitle "Tap to set up" before setup), an ongoing
  notification with up to three progress rows, "Updated: just now / N min ago
  / Nh ago" and a "Refresh" action; separate reset alert "{service} quota
  reset — {window} window has been reset. Your quota is fully available."
  Refresh runs through WorkManager ("WorkManager minimum is 15 minutes").
  Error rows: "Network error", "Re-authentication required", "Auth error",
  "Rate limited", "No credentials configured", "Service unavailable".
  Sources: https://github.com/hyunnnchoi/CodexBar-android/blob/main/app/src/main/java/com/codexbar/android/core/notification/QuotaNotificationService.kt,
  .../core/tile/QuotaTileService.kt, .../core/workmanager/WorkManagerInitializer.kt [high].

**Pluto596Polite/ClaudeUsage** (Android, ★1). "Usage dashboard — messages
used / limit, % consumed, time until reset"; "Home screen widget";
"Auto-refresh — background sync every 30 minutes via WorkManager"; "Offline
cache — last-known data shown when offline". No screenshots in the README.
Source: https://github.com/Pluto596Polite/ClaudeUsage [community].

**riteshbonthalakoti/ClaudeWatch** (Flutter, ★4). README is the Flutter starter
boilerplate plus one line: "monitoring AI coding usage across providers
including Claude, Codex, Cursor, Gemini". What it displays could not be
verified. Source: https://github.com/riteshbonthalakoti/ClaudeWatch [community].

Found by search but not yet read (IN PROGRESS): imhcode/glm-prox-monitor (★5,
"always-on-top pill bar + tray"), slkiser/opencode-quota (★1,169),
MaxHaiCom/VibeGauge (★19), guyinwonder168/opencode-glm-quota (★33),
jukanntenn/glm-plan-usage (★14), xifandev/KimiCodeBar and
JYH1878/KimiCodeBar-Windows, fengjiayes/planlens (Android widget for
MiniMax, BigModel and Kimi plans), beecode-rs/usage-pulse ("live countdowns,
and usage-pace warnings"), ssbh163/ZCode-Usage, ChenMengfang/glm-quota-monitor.
One description was read in search results: KimiCodeBar-Windows shows "7 天窗口 +
5 小时窗口的已用百分比、剩余量、重置倒计时", a floating ball whose "中心数字显示最紧张的窗口",
turns the tray icon red "剩余低于阈值（默认 20%，可调）", and polls "每 5 分钟" dropping to
"1 分钟" when a local session is active [community].

## C. Phone OS "data allowance" UIs

### C1. Xiaomi MIUI / HyperOS 网络助手

MIUI 8 to MIUI 10 (standalone `NetworkAssistant2`, zh-rCN strings). The main
screen's headline has three states and the default is remaining:

- `main_traffic_remian_text` = "%s / 剩余"; `main_traffic_used_text` = "%s / 已用";
  `main_traffic_overlimit_text` = "%s / 超出"; `main_traffic_used_only` = "已用流量：%s";
  `main_alert_message_no_mobile_package` = "您尚未设置套餐".
- Controls: "日常" / "闲时", "流量校正", "正在校正...", "手动校正流量", "设置套餐";
  tabs "联网控制 | 流量排行 | 流量购买".
- Plan and threshold: "套餐设置", "日常套餐流量", "警戒值", "套餐起始日期",
  "超过可用日常流量时断网", "闲时流量超限提醒", "定向流量超限提醒".
- Persistent surfaces: "下拉通知栏显示流量信息", "在状态栏显示当前网速",
  "提示锁屏期间（大于5分钟）消耗的数据流量".
- Correction freshness: "今天%s校正", "昨天%s校正", "超过一周未校正", "超过一个月未校正".
- Notifications: "流量使用警告 — 触摸可查看使用情况和设置"; "移动数据已停用 — 触摸可启用";
  "已超出移动数据流量上限"; "您已达到指定的数据流量上限。如果您重新启用数据，运营商可能会收取相应的费用。";
  "锁屏流量提醒 — 从%1$s至%2$s锁屏期间消耗数据流量%3$s".
- Disclaimer: "小米手机会监控手机流量使用情况，展示的结果仅供用户参考使用 … 流量使用值须以运营商实际出帐数据值为准。"
Source: https://github.com/aosp-lb-nozomi/miui-nozomi/blob/master/miui/src/packages/apps/NetworkAssistant2/res/values-zh-rCN/strings.xml [medium: vendor text, old version].

MIUI 12 (网络助手 inside 手机管家).

- Headline states: "流量剩余", "流量警戒", "流量超出" (and "闲时剩余", "闲时警戒",
  "闲时超出"). Blocks: "本月套餐", "今日套餐", "已用流量", "闲时剩余", "流量详情".
- Entry summary: "自动管理流量", "手机流量已超出", "手机剩余流量充足", "手机剩余流量不足";
  compact "流量剩余%s" / "流量超过%s".
- Usage notifications: "今日已耗流量%s", "本周已耗流量%s", "本月已耗流量%s"
  (dual SIM "%1$s本月已耗流量 %2$s"), body "设置套餐后系统为您监控流量".
- Notification-shade content: "今日:%1$s    剩余:%2$s", and when over
  "今日:%1$s    超出:{coloured amount}", plus shortcuts "购买流量 >", "设置套餐 >".
  Setting: "通知栏显示流量信息"; pitch: "开启通知栏显示，可以在通知栏查看每日消耗流量与总剩余流量".
- Lock-screen report: "锁屏数据流量提醒 — 本次锁屏期间消耗流量%s".
- Thresholds: "警戒值"; default warning line "%s(套餐总量的5%)"; daily "达到每日流量限额 — 请节约使用流量".
- Over limit: "流量超出，数据已停用"; "为防止流量扣费过多，系统已为您断开数据";
  "流量已超出套餐"; action setting "超流量后操作".
- Burn Rate, as the system shows it: "在状态栏显示当前网速" (live speed), not a
  projection. One duration string: "剩余可用 %1$d 小时 %2$d 分钟".
Source: https://github.com/Fklearn/XiaomiFramework/blob/master/mi2s_securitycenter_miui12/src/main/res/values-zh-rCN/strings.xml [medium: vendor text, old version].

HyperOS (global ROM, official support screenshots, images 18 to 20).

- "Data usage" screen: blue card "SIM 1"; hero "18.52 KB" with the caption
  "Used this month"; a two-column row "Used today 18.52 KB" and "Data plan No
  data"; pill button "Set data usage limit"; entries "Manage network connection"
  and "Data usage stats". Per-app screen titled "Data usage" with a period row
  "Today: Mobile data usage 0B" and rows "Deleted apps — None", "Mobile hotspots
  — None", one row per app.
- Settings path and copy: "[Settings] > [Mobile networks] > [Carrier plan
  settings] (Control your calls and data usage) > [Set data usage limit]";
  "Monthly data package": "Monthly data limit — Check automatically", "When
  data plan is used up — Warn and turn off mobile data"; "Additional settings":
  "Data usage warning level — 80%", "Usage reset date — 1".
  Sources: https://www.mi.com/global/support/faq/details/KA-497480 [high],
  https://www.mi.com/global/support/faq/details/KA-497445 [high].
- Older global article: "Go to [Security] App. Tap [Data usage]. … [Set data
  usage limit]. Tap [Monthly data limit] and input the value."
  Source: article KA-06430 as returned by the Xiaomi support search API [medium: the article page itself returned a 404 template].
- So the hero flipped between generations: MIUI 8 to 12 lead with "剩余" and
  switch to "警戒" / "超出"; the HyperOS global page leads with "Used this month".
  The China-ROM HyperOS wording on a Redmi K90 Pro Max is IN PROGRESS.

### C2. Stock Android (AOSP `Settings`, `main`)

Strings paired en / zh-rCN [high, https://github.com/aosp-mirror/platform_packages_apps_settings/blob/main/res/values/strings.xml and .../values-zh-rCN/strings.xml]:

| Key | English | zh-rCN |
|---|---|---|
| data_usage_summary_title | Data usage | 流量使用情况 |
| cellular_data_usage | Mobile data usage | 移动数据用量 |
| data_usage_app_summary_title | Mobile data & Wi‑Fi | 移动数据和 WLAN |
| app_usage_cycle | Mobile data usage cycle | 移动数据用量周期 |
| billing_cycle | Data warning & limit | 数据流量警告和上限 |
| data_usage_pick_cycle_day | Day of month to reset data usage cycle: | 每月流量消耗重计日期： |
| data_usage_cycle_editor_title | Usage cycle reset date | 流量消耗重置日期 |
| billing_cycle_days_left | {# day left} / {# days left} | 还剩 # 天 |
| billing_cycle_less_than_one_day_left | Less than 1 day left | 还剩不到 1 天 |
| billing_cycle_none_left | No time remaining | 已没有剩余时间 |
| data_usage_template | {app} used {amount} | {%2$s}期间已使用 {%1$s} |
| data_usage_sweep_warning / _limit | "{n} {unit} warning" / "… limit" | "… 警告" / "… 上限" |
| operator_warning | Carrier data accounting may differ from device accounting | 运营商的流量计算方式可能与您设备的计算方式不同 |
| data_warning_footnote | Data warning and data limit are measured by your device. This may be different from carrier data. | 您的设备会自行衡量数据流量警告和数据流量上限。结果可能与运营商的计算结果不同。 |

- Structure implied by the strings: a usage-over-time graph for the cycle
  ("Graph showing data usage between {start} and {end}.") with "warning" and
  "limit" lines, a cycle countdown in whole days, and a per-app list in
  used-first form. It is used-centric; there is no "remaining GB" hero string.
- Related allowance copy in the same app: "充电剩余时间：{%1$s}", "预计剩余时间",
  "将在电量剩余 {%1$s} 时开启", "剩余电量为大致数据，且可能会因使用情形而变化"
  (battery), i.e. remaining-first with a stated-estimate disclaimer [high].
- An official screenshot of the stock screen is IN PROGRESS.

### C3. Huawei HarmonyOS / EMUI, OPPO ColorOS

IN PROGRESS.

## D. Brief analogues (balance + reset + burn rate)

IN PROGRESS. Collected so far: GitHub budgets alert at 75 / 90 / 100% of
budget [high, docs.github.com legacy monitor page]; OpenAI enterprise
"Usage alerts: In Billing, configure available usage thresholds and recipients
where supported. Alerts notify; they don't stop spending."
[high, https://developers.openai.com/codex/enterprise/chatgpt-work-usage-and-cost].

## E. Android persistent and ongoing status surfaces (official docs)

- **Quick Settings tile**. "A tile in Quick Settings exists as an icon with an
  accompanied label."; `setSubtitle` (API 29) "Will be displayed as the
  secondary label."; `setStateDescription` (API 30); states `STATE_ACTIVE`,
  `STATE_INACTIVE`, `STATE_UNAVAILABLE` ("will have no click action").
  Sources: https://developer.android.com/reference/android/service/quicksettings/Tile [high].
- Official guidance cuts against a purely informational tile: "Avoid using
  tiles that display information, but aren't interactive for users. Use a
  notification or a widget instead."; "We recommend a maximum of two per
  app."; "Avoid using tiles to launch an app." zh-CN: "避免创建仅显示信息但无法与用户互动的卡片。改用通知或提醒。"
  Source: https://developer.android.com/develop/ui/views/quicksettings-tiles [high].
  A tile should therefore combine the number with an action (open Watch Mode,
  use a Reset Card, force a refresh).
- The tile is updated only between `onStartListening()` and `onStopListening()`
  while the panel is showing; a background monitor pushes fresh state with
  `TileService.requestListeningState()` ("active mode") [high, same page].
- **Progress in a notification**. `setProgress(max, progress, indeterminate)`:
  "The platform template will represent this using a ProgressBar."
  Source: https://developer.android.com/reference/android/app/Notification.Builder [high].
- **ProgressStyle (Android 16)**. "new notification template to help users
  seamlessly track user-initiated start-to-end journeys. These notifications
  have upgraded visibility on system surfaces and top ranking in the
  notification drawer." Use cases "rideshare, delivery, and navigation";
  `Notification.ProgressStyle.Segment` and `.Point` mark states and
  milestones. Source: https://developer.android.com/develop/ui/compose/notifications/progress-centric [high].
- **Live Updates (Android 16)**. Promoted ongoing notifications "appear more
  prominently on system surfaces", including "as a status bar chip".
  Requirements: Standard, BigTextStyle, CallStyle, ProgressStyle or
  MetricStyle; permission `android.permission.POST_PROMOTED_NOTIFICATIONS`;
  request with `setRequestPromotedOngoing`; must be ongoing. Scope: "Use Live
  Updates for activities that are ongoing, user-initiated, and time-sensitive."
  "Don't show ambient information". Source: https://developer.android.com/develop/ui/compose/notifications/live-update [high].
  A passive quota monitor is ambient information; a Live Update fits only an
  activity the owner started (Watch Mode during a long agent run).
- **Status chip**. "The chip has a maximum width of 96dp. … If less than 7
  characters, show the whole text. If less than half of the text will display,
  show the icon only."; with `setWhen` in the future "the chip says 5min" (≥2
  minutes ahead); `setUsesChronometer` + `setChronometerCountDown` show a
  running timer in the chip. [high, same page]. Chip text must fit about
  seven characters (for example "42%" or "3h53").
- **Countdown timer in a notification**. `setUsesChronometer` gives "an
  automatically updating display of the minutes and seconds since when";
  `setChronometerCountDown` reverses it. This is the only surface found that
  shows seconds. [high, Notification.Builder reference].
- `setShowWhen(false)` and `setOnlyAlertOnce(true)` are the knobs for a silent
  status entry [high, same reference]. Channel and dismissal rules for a
  monitor's ongoing notification are already covered in
  `docs/research/2026-11-19-android-keep-alive.md` (A.2, A.3, F).

## F. Chinese typography on Android (evidence so far; IN PROGRESS)

Observed in official zh-CN strings and screenshots:

- A space between a numeral and its unit: "5 小时剩余" (Z Code), "8 天 1 小时
  4 分钟" (Z Code), "3 小时后重置" (Kimi), "每 5 小时限额" (bigmodel.cn docs),
  "还剩 # 天" and "还剩不到 1 天" (AOSP), "剩余可用 %1$d 小时 %2$d 分钟" (MIUI),
  "15.2 亿" (Z Code).
- Dates and times: "10月19日 19:33" (no space inside the date, one space
  before the time, year omitted when current, 24-hour "19:33"); full stamp
  "2026/10/19 17:09"; label colon is fullwidth "：" ("最近刷新时间："), while
  compact strings use halfwidth ("今日:%1$s  剩余:%2$s", "消耗总量：4,860 积分"
  uses fullwidth).
- Percent and thousands: "99%", "85%" with no space; "5,110", "4,860".
- Countdown words: 小时 / 分钟 / 秒 in Chinese UIs; "Xh YYm" and "Xd YYh" in
  English monitors ("resets in 4h 30m", "Resets in 6d 14h").
- Exceptions worth knowing: CodexBar zh-Hans writes "%@后重置" (no space).
- CLDR zh patterns, framework duration formatting and the iOS comparison are
  IN PROGRESS.

## G. Answers to the brief's questions

**Hero: remaining or used, percentage or absolute, with countdown?**
Among the verified plan UIs the split is even and follows the vendor:
remaining-first are OpenAI Codex (every surface), Z Code for GLM, Antigravity,
Cursor, Windsurf/Devin Desktop and CodexBar-android; used-first are Anthropic
Claude (every surface), Gemini CLI, Kimi Code, GitHub Copilot, MiniMax (by
its doc wording) and HyperOS global. For a GLM app the first-party answer is
remaining ("5 小时剩余", "每周剩余"). Percentage is the hero everywhere;
absolute values are secondary (Codex "8,000 of 25,000 credits used", GitHub
"450 / 1,000 AI credits used") or, for data plans, the natural unit (GB).
A reset time sits beside the hero in every GUI that was captured.

**Countdown wording and precision.** Three families.
Absolute clock: Codex CLI "(resets 09:25)" / "resets at 1:00 PM"; Claude
"resets 3:45pm", "Resets Jan 27 at 5:59pm (Asia/Kuala_Lumpur)"; Z Code
"10月19日 19:33". Relative: Codex desktop "resets in 4 hours 30 minutes",
"resets in 6 days 18 hours"; CodexBar "Resets in 3h 53m", "Resets in 3d 20h";
CodexBar-android "Resets in 8m"; Kimi "resets in 4h 30m", "3 小时后重置", "120
小时后重置"; Gemini CLI "Limit resets in 1h". Both: Gemini CLI column
"3:45 PM (1h 5m)", Qwen snapshot "Resets: 1:30 PM (1h 30m)".
No plan meter shows seconds; short windows are shown to the minute, multi-day
windows to the hour ("6d 14h", "23h 59m"), monthly cycles as a date.
Products have switched direction (Claude VS Code from relative to absolute;
Codex from absolute in the menu to relative in Settings) and users ask for
both.

**Estimates and exhaustion.** First-party UIs do not project exhaustion;
Z Code offers "日均积分" as the Burn Rate proxy and Claude Code warns at a
fixed share ("You've used 85% of your session limit"). Monitors do project,
always hedged and always relative to the reset: "Lasts until reset",
"Projected empty in {t}", "Runs out in {t}", "At the current pace, this quota
may run out in {t}, before it resets." Exhaustion is a sentence that names
the window, the return time and the next action; at 0% CodexBar replaces the
percentage with the time to reset; Claude Code adds an auto-continue
countdown. Colours: the only numeric rule found is Gemini CLI's 80% used
warning colour and 95% used error colour; CodexBar colours pace green (ahead
of even use) or red (will run out early) and draws threshold ticks on the
bar. In captured GUIs the bar stays in its normal colour well past 80% used
(Kimi 85%, black bar; CodexBar-android 42% left, accent bar); Z Code colours
by bucket (blue, green, orange), not by state.

**Chinese Android typography.** See F.

**Android status surfaces.** See E.

## Table 1: Cross-product comparison

| Product / surface | Hero | Bar fill | Reset text | Warning | Exhausted | Reset-card UI |
|---|---|---|---|---|---|---|
| OpenAI Codex CLI `/status` | "55% left" | remaining | "(resets 09:25)" absolute | one-time notes at 50/75/90/95% used; hint line "8% left" | "Please try again in 10s." | picker with expiry, confirm step |
| OpenAI Codex desktop / web | "98% remaining" | n/v | "resets in 4 hours 30 minutes" relative | n/v | "You've hit your usage limit … try again at {date time}" | "1 reset available", "Reset received / Reset used" history |
| Anthropic Claude Code `/usage` | "84% used" | used | "Resets 3:59pm (timezone)" absolute | "You've used 85% of your session limit · resets 3:45pm" | "You've hit your session limit · resets 3:45pm" + auto-continue line | none in terminal; "Reset for free" on web |
| Z Code (GLM) 个人套餐 | "99%" + "重置" tag | remaining | "10月19日 19:33" absolute | not captured | not captured | count pill, per-card "重置", "可重置额度" panel with expiry |
| Antigravity CLI `/usage` | "100.00%" | remaining | not shown in panel (data has reset time) | n/v | "Quota available" state line | none |
| Gemini CLI | "85% used" | used | "(Limit resets in 1h)" relative | warning colour at 80% used, error at 95% | "Limit reached, resets in 1h" | none |
| Kimi Code console / CLI | "85%" / "0% used" | used | "3 小时后重置" / "resets in 2h 30m" | purchase button above 80% used | n/v | none (加油包 top-up) |
| Cursor / Windsurf | "remaining usage" / "remaining quota" | n/v | next reset date | notification in the editor | n/v | none |
| GitHub Copilot | "450 / 1,000 AI credits used" | n/v | "the date your allowance resets" | budgets at 75/90/100% | banner to request budget | none |
| CodexBar (macOS) | "2% used" (toggle to left) | used | "Resets in 3h 53m" | Warning / Critical ticks on bar | 0% shows time to reset | none |
| CodexBar for Android | "42% left" | remaining | "Resets in 8m" | none visible | n/v | none |
| MIUI 8 to 12 网络助手 | "{amount} / 剩余" then "流量警戒" / "流量超出" | n/v | cycle start date | "警戒值", default 5% of plan | "流量超出，数据已停用" | none |
| HyperOS global Data usage | "18.52 KB Used this month" | n/v | "Usage reset date" | "Data usage warning level 80%" | "Warn and turn off mobile data" | none |
| Stock Android Data usage | cycle graph + "{app} used {amount}" | used | "Day of month to reset data usage cycle", "还剩 # 天" | "Data warning" line | "Data limit" line | none |

n/v = not verified.

## Conventions a new UI should follow

1. Show two meters, Five-Hour Window first, then Weekly Cycle; label them with
   the vendor's words "5 小时剩余" and "每周剩余". Sources: Codex `/status`
   snapshot, Z Code screenshot, Kimi CLI, CodexBar-android. (Antigravity lists
   weekly first; it is the exception.)
2. Hero is remaining percentage, matching the first-party GLM client and the
   majority of plan UIs. Sources: Z Code screenshot, Codex `/status`, Antigravity,
   Cursor.
3. Bar fill follows the polarity of the number: remaining-fill for "left",
   used-fill for "used"; never mix. Sources: `status/rate_limits.rs` comment,
   Claude vs Codex screenshots.
4. Put the reset time on the same row as the percentage, smaller, and give
   both the absolute time and the countdown because products flip and users
   ask for both. Sources: Z Code, Kimi console, CodexBar, Claude issue 106446,
   Gemini CLI column format, Codex issue 56889.
5. Minute precision under a day, hour precision above ("3h 53m", "6d 14h");
   no seconds in the plan meter. Sources: CodexBar, CodexBar-android, Codex
   Settings, Gemini CLI formatter, Kimi.
6. Lead with the binding window: collapsed surfaces show the smaller of the
   two remaining shares. Sources: Codex "Rate limits remaining 10%" screenshot,
   `usage_notice.rs`, CodexBar "优先显示已耗尽的配额", KimiCodeBar description.
7. Warn from about 75 to 80% used, mark critical at 90 to 95% used, and stay
   quiet below that. Sources: Codex 50/75/90/95, Gemini and Qwen 80/95, Kimi
   80, GitHub budgets 75/90/100, HyperOS 80%.
8. Exhaustion is a full sentence: window, return time, next action; swap the
   percentage for the time to reset at 0%. Sources: Codex, Claude errors,
   Gemini "Limit reached, resets in 1h", CodexBar strings.
9. Announce recovery as well as exhaustion. Sources: CodexBar "Session quota is
   available again.", CodexBar-android reset alert, CodexBar zh-Hans "额度重置通知".
10. Reset Cards: a count badge beside the quota header, a "重置" action on the
    covered card, a confirmation step, each card's expiry, earliest-expiry
    first, a no-op guard, and a history. Sources: Z Code docs and screenshot,
    OpenAI help article 20001498, Codex picker snapshot.
11. Phrase a Burn Rate estimate relative to the reset and hedge it: "Lasts
    until reset", "预计 {t} 后耗尽", "按当前节奏…在重置前…耗尽"; base it on local
    history and label it as an estimate. Sources: CodexBar source and strings,
    CodexBar zh-Hans "根据本地用量历史估算的配额".
12. Always show freshness: "最近刷新时间：2026/10/19 17:09", "Updated just now",
    "Showing last-known usage", "limits may be stale" after 15 minutes.
    Sources: Z Code, CodexBar, Claude costs page, Codex `/status` snapshots.
13. Densify polling near the event, which is Watch Mode: 60 s to 5 s in Codex;
    5 min to 1 min in KimiCodeBar. Sources: `chatwidget/rate_limits.rs`,
    KimiCodeBar-Windows description.
14. In Chinese, keep a space between numeral and unit ("5 小时", "8 天 1 小时
    4 分钟", "3 小时后重置"), write dates "10月19日 19:33", and use fullwidth "："
    after labels. Sources: Z Code screenshot, Kimi console, bigmodel.cn docs,
    AOSP zh-rCN strings.
15. On Android, make the Quick Settings tile interactive, keep chip and tile
    text under about seven characters, and reserve Live Updates for an
    owner-started Watch Mode. Sources: developer.android.com tiles guide,
    Live Updates page.

## Anti-patterns observed

- Unlabelled polarity: a bare "97%" that could be remaining or used
  (Codex issue 25471).
- A meter that disagrees with the gate, which leads users to spend a reset on
  a phantom limit (Codex issues 34360 and 58253, Claude issue 19673).
- Window names that hide scope: "Weekly" may be a rolling seven days or a
  calendar week; Claude says "session limit" in errors and "five-hour limit"
  in help.
- Switching between absolute and relative reset text between releases
  (Claude issue 106446, Codex issue 56889).
- Hiding or removing the gauge (Codex issue 56889, Claude issue 102264).
- Surprises that wipe a budgeted remainder, or a Reset Card found too late or
  used next to a natural reset (Codex issue 16423, NodeSeek thread).
- Integer-only percentages near the end: "100%" can still hold sub-one-percent
  capacity, so Codex prints "<1%" (Codex `usage_notice.rs`, issue 49645).
- Quota mixed up with rate limiting: MiniMax and Claude both need a dedicated
  explanation that throttling is not exhaustion (MiniMax usage-rules page,
  Claude costs page).

## Could not verify (so far; items marked IN PROGRESS are still being worked)

1. bigmodel.cn 用量统计 web page: layout, hero, colours, reset-card controls.
2. chatgpt.com/settings/usage consumer page: no official screenshot; only
   community quotes.
3. claude.ai Settings > Usage page and the Desktop "usage ring": no official
   screenshot.
4. Exact warning and critical colours (red / orange values) in any first-party
   GUI; no captured GUI shows a depleted plan meter.
5. What ClaudeWatch and ClaudeUsage actually render; READMEs of the other
   monitors listed at the end of B.
6. HyperOS China-ROM wording for 网络助手 / 流量 on a 2026 Redmi, and the look
   of its notification-shade entry.
7. Huawei HarmonyOS / EMUI and OPPO ColorOS mobile-data pages.
8. Stock Android: an official screenshot; chart colours for the warning and
   limit lines.
9. Analogues D: Stripe usage meters, Vercel usage, GitHub Actions minutes,
   中国电信 / 移动 / 联通 apps, Airalo.
10. Qwen Code: whether the percentage is used or remaining; the Qwen web
    usage page.
11. Trae and Doubao usage pages; Cline dashboard wording.
12. Antigravity IDE quota screen and its exhaustion message; Cursor dashboard
    screenshot; GitHub Copilot in-IDE strings.
13. iOS zh-Hans conventions and CLDR zh patterns (comparison for F).
14. Whether the Zhipu monitoring API reports sub-percent or absolute credit
    values (out of this survey's scope, noted for the data-precision design).

## I. Reference screenshots

Directory: `C:\Users\Administrator\AppData\Local\Temp\gqn-design-refs-2026-11-25\prior-art\`

| # | File | What it shows |
|---|---|---|
| 1 | zcode-zai-official--settings-usage-personal-plan-remaining-quota_zh.webp | Z Code 使用统计 → 个人套餐: 剩余额度 cards with reset times, reset-count pill, last-refreshed stamp |
| 2 | zcode-zai-official--settings-usage-individual-plan-quota-remaining_en.webp | same screen in English ("Quota remaining", "5-hour remaining", "Last refreshed") |
| 3 | zcode-zai-official--plan-usage-trend-by-model-credits-per-day_zh.webp | Z Code 用量趋势: 积分总数, 日均积分, per-day stacked bars |
| 4 | zcode-zai-official--plan-usage-trend-by-tool_zh.webp | Z Code 用量趋势 by tool (not yet inspected; official alt text) |
| 5 | zcode-zai-official--plan-system-health-peak-decode-speed_zh.webp | Z Code 系统健康度 (not yet inspected) |
| 6 | zcode-zai-official--settings-usage-app-usage-tab_en.webp | Z Code App usage tab (not yet inspected) |
| 7 | kimi-code-official--console-extra-usage-entry_zh.png | Kimi Code 控制台: 本周用量 / 频限明细 cards, "X 小时后重置", 额度加油包 |
| 8 | kimi-code-official--cli-usage-command-extra-usage_zh.png | Kimi Code CLI `/usage` panel (image text is English) |
| 9 | google-antigravity-cli--usage-models-and-quota-panel_official.png | Antigravity CLI Models & Quota: Weekly and Five Hour Limit Remaining |
| 10 | openai-chatgpt-desktop--settings-usage-monthly-meter.png | OpenAI help: monthly usage meter (enterprise desktop, 380×145) |
| 11 | openai-chatgpt-desktop--chat-header-usage-details.png | OpenAI help: chat-header usage popover |
| 12 | openai-chatgpt-desktop--credit-history-chart.png | OpenAI help: credit history chart (not yet inspected) |
| 13 | community-openai-codex-app--usage-panel-100pct-weekly-but-limit-reached_issue34360.png | community: Codex app "Usage remaining / Weekly 100% Aug 10 / 1 available reset" beside a limit-reached banner |
| 14 | community-openai-codex-app--usage-remaining-popover-5h-weekly_issue12299.png | community: Codex "Rate limits remaining 10%" with 5h and Weekly rows |
| 15 | community-claude-code--usage-panel-hit-limit-at-84pct_issue19673.png | community: Claude Code `/usage` bars, "84% used", reset times with timezone |
| 16 | oss-codexbar-macos--menu-popover-provider-tiles-usage-bars-reset-countdowns.png | CodexBar popover: provider tabs, Session and Weekly bars, reset countdowns, pace line |
| 17 | oss-codexbar-android--dashboard-gauge-bars-remaining-usage.jpg | CodexBar for Android dashboard: "% left" rows with "Resets in …" |
| 18 | xiaomi-hyperos-global-official--carrier-plan-settings_set-data-usage-limit_1_KA-497480.png | HyperOS global: path Settings > Mobile networks > Carrier plan settings (JPEG content, .png name) |
| 19 | xiaomi-hyperos-global-official--carrier-plan-settings_set-data-usage-limit_2_KA-497480.png | HyperOS global: Data usage card ("Used this month"), "Set data limit" page with 80% warning level (JPEG content, .png name) |
| 20 | xiaomi-hyperos-global-official--settings-data-usage-per-app-list_KA-497445.png | HyperOS global: Data usage per-app list |

<!-- APPEND-MARKER: later passes add new sections and updates below this line -->

## Pass 2 (appended 2026-11-26): stock Android behaviour and chart colours

Google's own help article for Pixel phones, en and zh-Hans
[high, https://support.google.com/pixelphone/answer/2819524]:

- Structure: "Tap Network & internet [and then] SIMs. At the top you'll find
  how much total data you use. To get graphs and details, tap App data
  usage." zh-Hans: "在顶部，您会看到自己使用的总数据流量。如需查看图表和详细信息，请点按应用的流量使用情况。"
  The total at the top is **used** data, not remaining.
- Warning and limit are two separate user-set byte values: "Tap Data warning &
  limit. If needed, first turn on Set data warning." … "When your usage
  reaches the level you picked, you'll get a notification." zh-Hans: "点按数据流量警告和上限。如果需要，请先开启设置数据流量警告。" … "当您的用量达到您所选的值时，您会收到通知。"
- Limit is an action, not just a colour: "Set limit & automatically turn off
  mobile data" … "When you reach your limit and your data automatically turns
  off: You'll get a notification." zh-Hans: "当您达到流量上限时，系统会自动关闭移动数据网络：您将收到通知。"
- Trust disclaimer: "Your phone measures the data usage shown in your phone's
  Settings app. Some carriers measure usage differently."
- Google's zh-Hans typography in the same article: spaces around numerals and
  Latin ("Android 8.0", "Pixel Watch 4.1", "兆字节 (MB) 和千兆字节 (GB)" with
  half-width brackets and a leading space), UI element names in “ ” quotes,
  full-width "：" after labels.

AOSP code for the summary bar and the chart
[high, https://github.com/aosp-mirror/platform_packages_apps_settings/blob/main/src/com/android/settings/datausage/]:

- The summary bar at the top of a SIM page sizes itself to the plan:
  `dataBarSize = max(policy.limitBytes, policy.warningBytes)`, replaced by
  `dataPlanInfo.dataPlanSize` when the carrier reports a plan, and fills with
  `dataPlanUse / dataPlanSize` (used-first progress). Source:
  `DataUsageSummaryPreferenceController.kt`.
- Chart lines: `mLimitColor = android.R.attr.colorError` (the Material error
  colour, red in the default palette); `mWarningColor =
  android.R.attr.textColorSecondary` (neutral secondary-text colour in the
  current branch, i.e. the warning line is not orange any more). Labels are
  "… warning" / "… limit" next to the lines. Source:
  `ChartDataUsagePreference.java`.
- Cycle countdown is whole days only: "还剩 # 天" / "Less than 1 day left" /
  "No time remaining". Source: strings table in C2.
- No official screenshot of the stock screen was found on Google's help
  pages; the layout above is read from code and strings.

## Pass 3 (appended 2026-11-26): Huawei (EMUI / HarmonyOS) 流量管理

Official Huawei support article "在手机管家/平板管家中管理流量"
[high, https://consumer.huawei.com/cn/support/content/zh-cn15921897/]:

- Location and job: "进入手机管家/平板管家，点击流量管理，可查看流量使用情况，设置应用联网权限等。"
- Per-app list: "在流量管理界面的本月数据流量排行中，可查看各应用使用流量的排行情况。点击高耗流量应用，可以限制其使用移动数据，漫游数据，在后台联网等。"
- Plan and alert: "将 SIM 卡套餐添加到手机管家/平板管家，并设置限额提醒，手机管家/平板管家会及时提醒您流量消耗情况。"
  Path: "更多流量设置 > 套餐设置", fields "套餐限额".
- Persistent surface: "在流量管理界面，点击更多流量设置，开启显示流量开关。从屏幕顶部左侧下滑出通知面板，即可随时查看流量消耗情况。"
  Optional "锁屏时后台流量消耗提醒". Data saver shows "手机/平板状态栏上会显示图标".
- The hero flips with the plan type: "如果您开启了无限流量，流量管理页面将显示已用流量。如果您关闭了无限流量，流量管理页面将显示剩余流量。"
- Calibration against the carrier: "设置流量校准时，您可以选择自动校准或手动校准。同时，可以设置校准已用流量或剩余流量。";
  auto mode "发送一条免费的查询短信给运营商"; on completion "流量管理页面将显示校准成功，页面更新为已用流量或剩余流量的最新数据。";
  manual mode "点击页面内剩余流量或已用流量的数额，进行手动输入数额，并选择流量单位MB或GB，点击保存即可完成校准。"
- Same vendor, looser punctuation than Xiaomi's strings: "设置>通知和状态栏>状态栏"
  next to "更多流量设置 > 套餐设置", "SIM 卡" with a space but "MB或GB" without.
- No screenshot in these articles. Wording for the HarmonyOS NEXT (HarmonyOS 5+) data page is not separately verified.

## Pass 4 (appended 2026-11-26): OPPO ColorOS mobile data

Official OPPO support article "How to Check the Mobile Data Usage of Your OPPO
Phone" [high, https://support.oppo.com/en/answer/?aid=neu7656; the page is
rendered by script, read in a browser]:

- "Tracking how much data you use per day or month can help you avoid
  exceeding your mobile data plan. Once you have set a limit in Settings, it
  will automatically turn off once you have reached your cellular data usage
  limit."
- Path: "[Settings] > [SIM Card & Mobile Data] / [Mobile Network] > [Data
  Usage] > [Mobile Data Usage] / [Data Usage Limit]. You can also set a daily
  and monthly mobile data limit. Tap [Mobile Data Limit] and set the daily data
  limit, monthly data limit, monthly data warning, and allowed data between
  warnings."
- Older ColorOS: "view [Data Used This Month]" with "[Daily Data Reminder]"
  (used-first).
- Screenshot (official, global ROM, image 21): "Mobile Data Limit" page with
  "Start Date for Data Usage Stats — Day 21 of every month", "Daily Mobile Data
  Limit — 1 GB", "Set monthly data limit" (on), "Data limit — 1.00 GB", "Set
  monthly data warning" (off) and the disabled row "Data warning", footer "DATA
  AMOUNTS COUNTED BY YOUR CARRIER MAY DIFFER FROM THOSE ON YOUR DEVICE".
  Values are in the green accent colour; toggles gate each threshold.
- A Simplified Chinese version of this article was not found on
  support.oppo.com/cn (the ids resolve to "暂无相关内容"); the Chinese ColorOS
  wording is therefore still unverified.

## Pass 5 (appended 2026-11-26): Xiaomi's Chinese-language support wording

Xiaomi's Traditional Chinese support site (same knowledge base as the global
site, published in Chinese; style reads machine-translated) [medium]:

- KA-20829 "如何設置數據計劃?": "前往[手機管家]。點選[流量使用]。點選[同意]。前往[設定流量限制]。點選[每月流量限制]並輸入數值。"
  Source: https://www.mi.com/tw/support/article/KA-20829
- KA-500282: "[設置] > [移動網络] > [運營商計劃設置] > … [設置數據用量上限]; 您可以在【包月流量包】下方配置每月數據限額和提醒方式; 您還可以在[其他設定]下方設定資料使用警告級別和使用重置日期。"
  Source: https://www.mi.com/tw/support/faq/details/KA-500282
- KA-500346 (hotspot): "一次性數據限制 … 然後您可以在超過限制時收到通知。"
- Community signal about the HyperOS 2 China ROM: a video titled "澎湃2突然看不了剩余流量？一个视频教会你如何重新显示"
  [community, https://www.bilibili.com/video/BV1vMtNz8EoG/], i.e. some users
  lost the remaining-data display after the HyperOS 2 update. The current
  China-ROM screen itself was not captured.
- Putting the sources together, the Xiaomi lineage is: standalone "网络助手"
  (MIUI 8 to 10) → "手机管家 > 流量监控 / 流量剩余" (MIUI 12) → HyperOS
  global "Data usage" with "Used this month". The owner's Redmi K90 Pro Max
  wording should be confirmed on the device before copy is finalised.

## Pass 6 (appended 2026-11-26): open-source monitors, read from source

Method for this pass: every repository below was downloaded as a tarball of
its default branch into a scratch folder outside the repo and read as text
(README, UI strings, colour constants); nothing was built or run. Quoted
strings are what the tool renders, taken from its own source at the commit
given [high for the strings]. Stars are as shown by the GitHub API on
2026-11-26. Screenshots added from this pass on are referenced by file
name; the consolidated index in the last pass numbers them. Community
projects are evidence of what monitor authors chose, not of vendor intent.

### 6.1 beecode-rs/usage-pulse (+ its phone companion usage-pulse-mobile)

Electron desktop app for macOS and Linux, v0.7.0, self-labelled "Proof of
Concept", MIT, ★3, last push 2026-11-20; commit `ad77dc453863`. It tracks
Claude and "Usage limits from your GLM coding plan" side by side, which makes
it the only monitor found that renders z.ai Peak Hours.
Sources: https://github.com/beecode-rs/usage-pulse (README,
resource/docs/features.md, resource/docs/trackers.md),
https://github.com/beecode-rs/usage-pulse-mobile [community].

Hierarchy (README screenshot
`oss-usage-pulse--usage-cards-usage-and-reset-bars-zai-peak-banner.png`):
side navigation "Dashboard | Sessions | Usage | Scheduling | Mobile"; page
title "Usage" with the subtitle "Track usage limits for your coding plans" and
an add button; then **one card per tracked key** ("several for the same
provider (e.g. two Claude accounts with different tokens)"). A card is:
header (provider icon, tracker name, status chip, pause / refresh / gear
buttons), optional peak tab, one box per window, footer.

- Window order and labels: "5-HOUR WINDOW" first, then "WEEKLY" (Claude) or
  "MCP QUOTA" (z.ai). Labels are small caps at 11 px
  (`src/renderer/src/ui-component/usage-dashboard/provider-usage-card.tsx`).
- Each window box holds **two thin bars**, which is the distinctive idea:
  a credit meter "Usage" with a right-aligned used percentage ("2%", "23% ·
  231 / 1000" when the provider reports counts) and a **time meter "Reset"**
  with a right-aligned countdown ("3m", "2d 14h", "14d 8h") whose fill is
  anchored to the right and shrinks with the time left in the window. With no
  open window the row reads "Reset — no active window". The absolute time is
  one hover away: tooltip "Resets at 2026-11-26 16:49:12" (format
  `YYYY-MM-DD HH:MM:SS`). Sources: `usage-window-box.tsx`, `usage-bar.tsx`,
  `util/usage-reset-util.ts`, `util/date-util.ts`.
- Polarity is used-first ("Usage 2%"); there is no remaining percentage
  anywhere in the UI.
- Countdown precision (`formatDuration`): floor to whole minutes; "3m" under
  an hour, "4h 17m" under a day, "2d 14h" above, "under 1m" below one minute,
  "now" at zero. No seconds. (`util/date-util.ts`; a separate
  `formatPreciseDuration` with seconds exists but is not used by the meters.)
- Severity by used share (`constant.usageSeverityThresholds`, shared
  `usage-severity-level-service.ts`): below 70% normal, 70 to 85% "Filling
  up", 85 to 95% "High usage", 95% and above "Limit reached".
- Colours (`usage-dashboard.css`): track `#2c2c2a`, normal `--meter-accent`
  `#3987e5` (blue), `--meter-warning` `#fab219` (amber), `--meter-serious`
  `#ec835a` (orange), `--meter-critical` `#d03b3b` (red), `--meter-good`
  `#0ca30c`. Status chips: "Live" green, "Loading" amber, "Error" red,
  "Paused" grey. So this is a four-step ramp, and it starts at 70% used.
- **Burn Rate overrides severity** (`util/usage-pace-util.ts`). When the
  window has a reset time the bar colour is always the pace colour, never the
  severity colour. Drift = used share minus elapsed share of the window:
  within ±5 points the bar is the normal blue; ahead of pace (will run out
  before the reset) it steps through `#423bde` (blue-violet), `#863bdb`,
  `#d73ad4`, `#d33a85` to `#d03b3b`; behind pace through `#2aa2c1` (teal),
  `#28b89b`, `#27b079`, `#1fad3b` to `#0ca30c`. One step per 20 points of
  drift beyond the band, five steps at most. Only at 100% used is red forced
  regardless of pace. There is no numeric time-to-exhaustion text.
- Peak Hours, as a tab merged into the top edge of the z.ai card: outside
  peak "⚡ Peak hours 08:00–12:00 your time" (the UTC+8 window converted to
  local time); during peak the tab turns amber and reads "⚡ 3× peak ends in
  {duration}" with a one-pixel line that drains along the seam. Tooltip:
  "Premium models are billed at 3× credits during peak hours and 1×
  off-peak." and "Peak hours are weekdays 14:00–18:00 (UTC+8)." Source:
  `business/service/zai-peak-service.ts`, `resource/docs/peak-hours-tab.md`
  of the mobile repo. [community] Note the multiplier: this tool says 3×,
  the official page A3 quotes says off-peak costs 50% of base, and
  `GLOSSARY.md` says double. See the note in Pass 11.
- Freshness: stale when older than the tracker's refresh interval; the card
  takes an amber tint and the footer reads "Stale" with the tooltip "Usage
  data is stale — last fetched {date time}, older than the tracker refresh
  interval." Otherwise the footer shows the last fetch as "16:49" (tooltip
  "Last fetched at {date time}") and the interval as "15m" (tooltip
  "Auto-refreshes every 15m"), plus a thin line that fills until the next
  auto-refresh. Source: `business/service/usage-staleness-service.ts`.
- Polling: default 900 s, range 60 s to 3600 s; the meters re-render every
  30 s (every 1 s on the overview page). Source: `shared/util/constant.ts`.
- State copy: "Loading usage…", "Auto-refresh is paused. Refresh to load
  usage.", "Add an access token in this tracker's settings to track usage.",
  "No usage windows returned.", "No trackers yet. Add one to start monitoring
  usage.", "Pause auto-refresh" / "Resume auto-refresh", "Refresh tracker",
  "Tracker settings".
- Menu-bar dot, one colour for four meanings: "red marks an error on any
  screen, purple a session waiting for an answer, orange usage pace
  outpacing the window, stale data, or a provider in z.ai peak hours."
  "Outpacing" means drift of 10 points or more (`constant.usagePace.minDriftPercent`).
- Planning aid (not a meter): a "Plan 5-hour windows" dialog and the preset
  "+ Max 5h windows" schedule a tiny prompt at "07:00", "12:02" and "17:05"
  so that three Five-Hour Windows "together cover an 8-hour workday".
  Source: README "Window planner", `resource/docs/features.md`. [community]
- How it reads z.ai [community, `src/main/business/service/usage-provider/zai.ts`]:
  `GET https://api.z.ai/api/monitor/usage/quota/limit`, `data.limits[]`
  records with `type`, `number`, `unit`, `percentage`, `nextResetTime`,
  `currentValue`, `usage`; the five-hour pool is `type: TOKENS_LIMIT,
  number: 5, unit: 3`; "MCP quota" is `type: TIME_LIMIT` with counts
  (`currentValue / usage`). This tool does not show the z.ai weekly pool.

Phone companion `beecode-rs/usage-pulse-mobile` (Expo / React Native, Android
and iOS, v0.1.0, commit `5c9bfef58066`) [community]:

- Dashboard (screenshot
  `oss-usage-pulse-mobile-android--dashboard-usage-card-reset-countdown.png`):
  a "● Connected" banner, one card per tracker in a single column, each with
  the same "Usage" and "Reset" pair ("5-hour window — Usage 1% — Reset 4h
  17m" with a right-anchored teal fill) and the line "⚡ Peak hours 08:00–12:00
  your time". No widget, tile or ongoing quota notification.
- Alerts are local notifications fired on an **upward level change only**,
  once per tracker and window (`mobile-derived-events-service-singleton.ts`):
  at 85% used the title is "High usage", at 95% used "Limit reached", plus
  "Provider error". Body: "{tracker} · {window} {used}%". Source:
  `src/business/util/notification-mapping-util.ts` of the mobile repo.
- Android keep-alive: a foreground service of type `connectedDevice`
  (`react-native-background-actions`), ongoing notification "Usage Pulse is
  connected" / "Watching your sessions for finished and waiting updates";
  alert channel "Usage Pulse alerts" (`usage-pulse-alerts`). Stated limit:
  alerts "are **not** delivered when the app has been killed".
  Source: `src/business/service/background-connection-service.ts`,
  `resource/docs/features.md`. The phone mirrors the desktop over a VPN; it
  polls nothing itself.

### 6.2 ssbh163/ZCode-Usage: the richest zh-CN vocabulary for a GLM meter

Plugin for the Z Code desktop app that adds an always-on-top floating
window for the GLM Coding Plan on Windows and macOS; v0.0.7, MIT, ★3, last
push 2026-09-11; commit `d5e4d687989e`. Its source is the best community
source of exact zh-CN wording for the three GLM allowances.
Sources: https://github.com/ssbh163/ZCode-Usage,
`plugins/zcode-usage/skills/zcode-usage/scripts/zcode-usage-widget.ps1`,
`.../scripts/zcode-usage.mjs`, `plugins/zcode-usage/macos/ZCodeUsageHUD.swift`
[community; high for the strings].

Hierarchy (README screenshots
`oss-zcode-usage--windows-floating-widget-5h-weekly-mcp-remaining_zh.png`,
`oss-zcode-usage--macos-hud-floating-panel-5h-weekly-mcp_zh.jpg`): title
"⚡ GLM Coding Plan"; a meta line "PRO 套餐 · 更新于 13:16:20"; three
quota rows in the order 5-hour, weekly, MCP; a separator; a footer with
today's usage. Panel is 372 px wide, 18 px padding, 16 px radius; bars are
6 px capsules; type ramp 14 bold (title), 12.5 semibold (row title), 12 bold
(row value), 10.5 (meta and sub-line), 10 (hint).

- Row labels: "🕐  5 小时 Prompt 池", "📅  每周额度", "🔧  MCP 工具调用（1个月）".
  Fallback label "{n}{unit}额度". (`labelFor`, `UNIT_NAME = { 3: '小时', 5:
  '个月', 6: '周' }`.)
- Hero is **remaining with one decimal**: "剩余 79.0%", "剩余 24.0%",
  "剩余 68.0%"; MCP shows counts instead, "86 / 1,000 次".
- Sub-line under each bar gives both times: "↻ 09/06 16:16 重置 · 1 小时
  30 分钟后", "↻ 09/09 16:04 重置 · 3 天 2 小时 47 分钟后"; MCP "剩余 914 · ↻
  09/22 18:04 重置 · 16 天 2 小时 47 分钟后". Absolute format `MM/dd HH:mm`
  (24-hour); an older macOS build printed "下午 11:48".
- Countdown (`Format-Reset`): whole units joined by spaces plus the suffix
  "后": "5 天 3 小时 13 分钟后"; zero units are dropped; "7 分钟后" under an
  hour; "不到 1 分钟后" below one minute; "即将重置" at zero. No seconds.
- **Polarity mismatch, worth avoiding**: the number is remaining
  (`'剩余 {0:F1}%' -f (100 - $p)`) but the bar's fill width and colour use
  the **used** percentage `$p` (`Set-Row ... $p`). So "剩余 24.0%" is drawn
  with a 76% full orange bar, and a nearly full allowance shows an almost
  empty green bar. Sources: `zcode-usage-widget.ps1` lines 366 to 379 and
  483 to 488.
- Colours by used share (`RateColor`): below 60% green `#33B873`, 60% and
  above orange `#FFA94D`, 85% and above red `#FF5A5A`. README: "进度条颜色随用量变化:绿色(充足)→ 橙色(≥60%)→ 红色(≥85%)". The fill is never
  zero: "极小也画出圆点" (minimum width equals the bar height, 6 px).
- Terminal card of the same tool is used-first and three-step: bar of 18
  cells "▰…▱  已用 12.3%", dim line "剩余 87.7%", "↻ 09/06 16:16 重置(1 小时
  30 分钟后)"; colour "<50% 绿, 50-80% 黄, >=80% 红加粗". Header "⚡ GLM Coding
  Plan 用量", "{LEVEL} 套餐 · {host} · {now}". (`zcode-usage.mjs`, `rateStyle`,
  `bar`.) Two different ramps inside one tool: 50/80 in the terminal,
  60/85 in the window.
- Peak Hours, persistent while active: an orange banner "⚡ 高峰期进行中" with
  "还剩 2 小时 13 分" / "还剩 13 分" / "即将结束" and a bar that **fills up**
  with elapsed time (elapsed share of the four hours). Colour `#FFA94D`.
  Outside peak nothing shows. README: "工作日 14:00–18:00 橙色横幅常驻:剩余时长倒计时 + 时段进度条,结束自动收起".
  Source: `Update-PeakBanner`. This is the only tool found that turns Peak
  Hours into a countdown; Z Code itself only colours the MCP bar orange.
- Today's usage as Burn Rate proxy: "📊  当日　236 次 · 2885.9 万 tokens",
  rows "高峰期(工作日 14–18 时)" and "非高峰期", then "GLM-5.3 2881.0 万 ·
  GLM-5.3-Flash 4.9 万". Numbers scale with 亿 and 万 ("%.2f 亿", "%.1f 万").
- Freshness: "更新于 HH:mm:ss" and a refresh every 10 minutes; states
  "正在读取…", "读取失败"; failure row "⚠️  查询失败" with "API Key 已失效或被更换,点右下按钮更新"
  or "网络错误,点右上角 ↻ 重试"; footer "点 ↻ 重试，或手动配置 Key" and a
  "🔑 配置 API Key" button; empty key state "未找到 Coding Plan API Key。请任选其一: …".
  Screenshot
  `oss-zcode-usage--query-failed-and-manual-api-key-setup-states_zh.png`.
- Per-session one-liner injected into each new conversation
  (`--hook`): "【GLM Coding Plan 用量】5小时池 12% · 3小时后重置 · 每周 40% ·
  …(如需详情运行 node ~/.zcode/scripts/zcode-usage.mjs)". Percentages here
  are **used** and rounded to whole numbers.
- No alerts: the window recolours, nothing is pushed. Lifecycle is tied to
  the host app ("ZCode 完全退出 / 插件卸载 → 悬浮窗随之退出"), toggle "Ctrl+G
  唤出 / 收起 · 拖拽面板可移动位置", context menu "立即刷新 / 配置 API Key… /
  退出".
- Typography inside one tool is inconsistent, which is the lesson: "1 小时
  30 分钟后" but "还剩 2 小时 13 分"; "5 小时 Prompt 池" but "5小时池 12%" in the
  hook line; half-width "高峰期(工作日 14–18 时)" next to full-width "MCP 工具调用（1个月）";
  "剩余 79.0%" with a decimal where the official Z Code screen shows "99%".
- Data it reads (undocumented vendor endpoints, `zcode-usage.mjs`):
  `GET /api/monitor/usage/quota/limit` → `data.level` (plan tier such as PRO
  or MAX) and `data.limits[]` with `type` ("TOKENS_LIMIT" or "TIME_LIMIT"),
  `number`, `unit` (3 = hour, 5 = month, 6 = week), `percentage` (**used**,
  with at least one decimal), `nextResetTime` (epoch milliseconds),
  `currentValue`, `usage` (total), `remaining`, `usageDetails[]`;
  `GET /api/monitor/usage/model-usage?startTime&endTime` → hourly buckets
  `x_time[]` ("YYYY-MM-DD HH:00", Beijing time), `modelCallCount[]`,
  `tokensUsage[]`, `totalUsage.modelSummaryList[]`; `GET
  /api/monitor/usage/tool-usage`. README: "`TOKENS_LIMIT` unit=3 是 5 小时池、unit=6 是每周,`TIME_LIMIT` 是 MCP 每月". The host is
  `open.bigmodel.cn` or `api.z.ai`; the "启动版套餐 (Start Plan)" on
  `zcode.z.ai` "没有用量监控接口". [community]

### 6.3 imhcode/glm-prox-monitor ("glm-overflow"): the smallest GLM meter

Tauri 2 app for Windows and Linux, v0.4.0, ★5, last push 2026-09-15; commit
`0d5917aaabee`. Indonesian-language UI. A pill that stays on top at the top
right of the screen plus a tray icon; data from a GLM proxy or directly from
Z.ai. The README says the screenshots show dummy data.
Sources: https://github.com/imhcode/glm-prox-monitor (README,
docs/providers/zai.md, `src/main.ts`, `src/styles.css`,
`src-tauri/src/tray.rs`, `src-tauri/src/providers/zai.rs`) [community; high
for the strings].

- Pill (screenshots, already saved by the earlier pass and identical to the
  repository's `docs/screenshot-bar.png` and `screenshot-panel.png`):
  `oss-glm-overflow-glm-prox-monitor--pill-bar-5h-progress-countdown.png`,
  `oss-glm-overflow-glm-prox-monitor--detail-panel-session-weekly.png`).
  Layout left to right: provider chip "GLM" (cyan gradient), an 8 px bar,
  "73% sisa" (remaining), "364K tok", "reset 2j 04m". Height 46 px with a
  23 px radius; a compact mode is 32 px and drops the word "sisa".
- Hierarchy is one number deep: the pill shows only the primary meter, "meter
  sesi jadi indikator pill" (`primaryMeter` returns the first meter, and the
  backend sorts the session meter first). Weekly and the rest are in the
  panel that opens on click.
- Same **polarity mismatch** as 6.2: the text is remaining
  (`${remaining.toFixed(0)}% sisa`) while `pillFill.style.width` is the
  **used** share. At "73% sisa" the bar is about a quarter full.
- Colour steps keyed on remaining (`main.ts` lines 225 to 227): below 5%
  remaining the pill gets class `crit`, below 20% class `warn`. README: "hijau (aman) → amber (<20% sisa) → merah (<5% sisa / kena limit)". Fills are gradients: normal `#22d3ee → #4ade80` (cyan to green), warn `#fbbf24 → #f97316` (amber to orange), limited `#f87171 → #ef4444` (red). This is the only monitor found that keys the ramp on remaining share; the others key on used share.
- Countdown (`fmtCountdown`): "2j 04m" above an hour, but **"14m 05s" below an
  hour, so seconds appear on the pill in the last hour**; "45s"; "sekarang"
  at zero; the slot is prefixed "reset ". Indonesian unit letters j, m, s.
- States: loading "memuat…"; limited (the 429 path) fills the bar to 100%,
  text "0% sisa" and "limit", and counts down from the server's
  `error.window_ends_at`; failed or offline shows "offline" with an empty
  bar and retries every interval; no meter "—".
- Panel "Detail Langganan" is a two-column table: "Nama", "Model", "Status
  langganan" ("aktif" green / "expired" red), "Pakai window" "27.3% (136.500
  / 500.000)", "Sisa token" "363.500", "Window mulai", "Window berakhir",
  "Reset dalam" "2j 04m", "Total request", "Total token", "Terakhir dipakai",
  "Langganan berakhir", "Dibuat". Timestamps are "2026-09-06 05:51:36 WIB":
  the app hard-codes UTC+7 (`timeZone: "Asia/Jakarta"`). For Z.ai the rows
  are "Provider", "Plan", then one row per meter: "{used} / {limit} terpakai
  ({percent}%) · reset {countdown} · {timestamp}".
- Z.ai meter labels (`zai.rs`): the entry type may be "CREDIT_LIMIT" or
  "TOKENS_LIMIT"; the window name is derived from `unit × number`: under a
  day "Sesi (5 jam)", 28 days and above "Bulanan", otherwise "Mingguan"; the
  count meter is "Web Search".
- Error copy (panel): "Kena limit window 5 jam" with "Hitung mundur" and
  "Data akan otomatis diperbarui setelah window reset."; "Gagal mengambil
  data" / "Akan mencoba lagi otomatis. Cek koneksi atau token di Settings.";
  "Belum ada data usage" / "Paket terdaftar tapi kuota belum tersedia. Coba
  refresh nanti."; provider errors "API key Z.ai belum diisi", "API key Z.ai
  ditolak (HTTP 401/403)", "Tidak ada paket GLM Coding aktif", "Respons kuota
  tidak dikenal".
- Tray: tooltip "{chip} {meter}: 73% sisa · 364K tok", limited "{chip} limit
  — reset {countdown}", offline "glm-overflow offline: {message}". Menu
  "Show / Hide Bar", "Refresh Now", "Mode Compact (tanpa garis)", "Provider",
  "Theme" (Dark / Light / Midnight / OLED Black), "Reset Posisi Bar",
  "Settings", "Cek Update", "Quit glm-overflow". Refresh interval 10 to 3600
  seconds, set in seconds.
- No notifications of any kind; the colour change is the whole alert.

### 6.4 jukanntenn/glm-plan-usage: a status line with three segments

Claude Code status-line plugin in Rust, MIT, ★14, last push 2026-06-16;
commit `5b780a9202f2`. One line of text, no window, no alerts.
Sources: https://github.com/jukanntenn/glm-plan-usage (README,
`src/config_template.toml`, `src/core/segments/*.rs`) [community; high for
the strings].

- Format, as the README draws it: `🪙 32% · 3x · ⏱ 14:30 | 🗓️ 24% | 🌐
  20/100`, i.e. Token usage percentage (used), consumption multiplier,
  Token reset time (clock), then weekly percentage (used), then "MCP 使用量（已用/总计）".
  Screenshot
  `oss-glm-plan-usage--claude-code-statusline-token-pct-reset-clock-mcp-count.png`
  shows `🪙 5% · ⏱ 08:20 | 🌐 56/100`. Segment separator " | ", inner
  separator " · ". ASCII fallback icons are "$", "*", "#".
- Colour, by used share, fixed: "Green (0-80%): Normal usage", "Yellow
  (81-90%): Warning zone", "Red (91-100%): Critical usage"; "Internal
  separator (·): white", "Secondary (timer/clock): gray", "Multiplier (e.g.,
  3x): red (only shown when > 1x)"; "This behavior is automatic and cannot
  be customized." README: "颜色警告提示: 绿色 (0-80%)、黄色 (81-90%)、红色 (91%+)".
- Reset time has two user-selectable modes (`timer_mode`): "clock" prints
  the local wall-clock time "⏱ 14:30" ("--:--" when unknown); "countdown"
  prints "⌛️ H:MM" such as "2:30" and "0:00" at zero. Weekly shows a
  percentage only, no reset time.
- Burn Rate appears only as the multiplier: "消耗倍率（仅 premium 模型且 > 1x
  时显示）". Defaults (`[multiplier]`): premium models are "glm-5", "glm-5.1",
  "glm-5.2", "glm-5-turbo"; peak "14:00" to "18:00" in UTC+8, both endpoints
  inclusive; `peak = 3.0`, `off_peak = 2.0`, promotional `off_peak = 1.0`
  until "2026-09-30". The peak test compares time of day only
  (`is_peak_time`), so the multiplier also shows on Saturday and Sunday,
  although the vendor counts weekends as off-peak.
- Caching: "5 分钟缓存减少 API 调用" (`ttl_seconds = 300`), request timeout
  5000 ms, two retries.
- Response shape recorded in its fixture `e2e/fixtures/api_response.json`:
  `TOKENS_LIMIT` with `unit` 3 (five-hour) and 6 (weekly), fields `usage`
  (total), `currentValue` (used), `percentage` (used, integer here),
  `nextResetTime` (epoch milliseconds); `TIME_LIMIT` with `usage` 100,
  `currentValue` 30.

### 6.5 Side finding: the vendor documents two Peak Hours rules

Two community tools above print "3×" for Peak Hours, which contradicted the
page quoted in A3. The official pages were re-read on 2026-11-26 and both
are right, for different plan generations.

- **Current credit plans.** "模型消耗积分数=（输入 Token × Input 抵扣系数 +
  缓存命中 Token × Cached Input 抵扣系数 + 输出 Token × Output 抵扣系数） / 10000";
  "MCP 消耗积分数=调用次数 × Output 抵扣系数". Coefficients: GLM-5.4 "4.6 / 1.1 /
  16", GLM-5.3 "6.9 / 1.7 / 24", "GLM-5.3-Flash（含视觉理解 MCP）" "~~2.3~~
  1.15 / ~~0.56~~ 0.28 / ~~8~~ 4"; MCP tools 联网搜索, 网页读取, 开源仓库
  "1.2". Then in bold: "**非高峰时段内，模型调用按基础积分消耗的 50% 抵扣。**"
  with the note "高峰时段：每周一至周五的 14:00～18:00 （UTC+8）。" and the
  tip "**限时活动**：11 月 24 日至 12 月 24 日，调用 GLM-5.3-Flash 所产生的消耗全部按原抵扣系数的
  50% 结算，即可用额度为原来的 2 倍。" The range note spells it out: "最多 Tokens：全部在非高峰时段，按 0.5 倍积分消耗"
  / "最少 Tokens：全部在高峰时段，按 1 倍积分消耗". So peak costs **twice**
  the off-peak rate, which is what `GLOSSARY.md` says.
  Source: https://docs.bigmodel.cn/cn/coding-plan/overview [high].
- **Legacy plans ("历史版本 V2", team plans).** "GLM-5.4：调用时将按照 “非高峰期 0.67 倍，高峰期 2 倍” 系数消耗额度。",
  "GLM-5.3：… “非高峰期 1 倍，高峰期 3 倍” …", "GLM-5.3-Flash：… “非高峰期 ~~0.4~~ 0.2 倍，高峰期 ~~1.2~~ 0.6 倍” 系数限时消耗额度。",
  "注：“高峰期”为**每周一至周五**的 14:00～18:00 （UTC+8）。" and, in the
  summary, "周末全天将按非高峰时段抵扣额度". There peak costs **three times**
  the off-peak rate; that is where the "3x" of glm-plan-usage and the "3×
  peak" of usage-pulse come from. How to tell: "套餐概览 页面显示“历史版本 V1”" or
  "“历史版本 V2”".
  Source: https://docs.bigmodel.cn/cn/coding-plan/notice/usage-revision
  (published 2026-07-30) [high].
- Consequences for copy: the Peak Hours **window** is stable (weekdays
  14:00 to 18:00, UTC+8; weekends off-peak), the **multiplier** is not
  (2× now, 3× on legacy plans, plus time-limited promotions). A meter
  should state the window and say that off-peak consumption is cheaper,
  not print a ratio; a ratio printed today is wrong for the other plan
  generation, and glm-plan-usage's weekend bug shows how hard-coded rules
  drift. (The copy advice is ours.)
- Vendor wording that can be reused for Burn Rate explanations: "一次 prompt 指一次提问，每次 prompt 预计可调用模型 15-30 次。"
  and "上述次数为预估值，实际可用量会因项目复杂度、代码库大小以及是否启用自动接受等因素而有所不同。"
  (legacy page); "套餐的 Token 用量会因缓存命中率而有所不同" above a table
  "可用额度参考" with ranges per cache hit rate, for example "95% | GLM-5.3 |
  … | 2.90～5.80 | …" 亿 Tokens per week for Pro (overview page). The vendor
  explains Burn Rate by **what** changes it (cache hit rate, peak or
  off-peak, model), never by a time-to-empty projection.
- Concurrency is a separate limit from credits: "速率（并发数）限制与您的套餐等级相关 … 套餐用户在低峰期将享有更高的并发权益（动态提升）".
  Source: https://docs.bigmodel.cn/cn/coding-plan/usage-notes [high]. This
  is the vendor-side reason for the "quota is not rate limiting" anti-pattern.

### 6.6 ChenMengfang/glm-quota-monitor ("GLM额度助手"): ring gauges and a seconds countdown

Python and tkinter desktop widget for Windows, macOS and Linux, v2.0, MIT,
★4, last push 2026-06-23; commit `85b2509bf398`. Source: https://github.com/ChenMengfang/glm-quota-monitor
(README, `app.py`, `quota.py`) [community; high for the strings]. No
screenshot in the repository; the layout below is the README's ASCII sketch
plus the code.

- Hierarchy, expanded bar: title "◈ GLM · 智谱 · MAX"; three rows, each a
  **ring with the percentage in its centre** and text to the right: "TOKEN ·
  5H WINDOW 48%" with "重置于 06-22 00:32"; "TOKEN · WEEKLY 35%" with "重置于
  …"; "MCP · MONTHLY 20%" with "20/100 used · 3天后重置"; then a highlighted
  block "◷ RESET IN 03 : 42 : 18" over "5H 窗口重置倒计时"; then a status
  line "⟳ 14:23 · 10min refresh · drag to move". README: "每个指标用环形仪表展示，环心显示百分比，比横条更直观（参考 Apple HIG）".
- Collapsed capsule (one click anywhere): two small rings "5H" and "周", the
  binding-window idea in miniature; the mini rings keep the same colours.
- Polarity is **used** everywhere ("48%", "20/100 used"); the ring arc is
  the used share. The percentage is rounded to a whole number.
- This is the only GLM tool found with a **seconds** countdown, and it is
  the hero of a dedicated block: "◷ RESET IN" over "HH : MM : SS", "ticking
  every second" (`_tick_reset`, `self.after(1000, …)`), shown only while
  the window is visible. README: "⏱️ 实时倒计时 —— 每秒走表，显示距 5h 窗口重置还剩多久".
- Colour by used share (`_grade`): below 70% `COLOR_OK`, 70% and above
  `COLOR_WARN`, 90% and above `COLOR_DANGER`. README table: "🟢 绿 0% – 69%
  充裕，放心用", "🟡 黄/橙 70% – 89% 注意，开始节省", "🔴 红 90% – 100% 危险，
  闪烁提醒，即将限流". Three themes carry the same roles with different
  values: sci-fi `#00ffa3` / `#ffb020` / `#ff3b6b`; minimal (iOS system
  colours) `#34c759` / `#ff9500` / `#ff3b30`; cozy `#65a30d` / `#d97706` /
  `#dc2626`.
- Alert is motion, not a notification: at 90% used or more on any meter
  "环 + 百分比文字在危险色↔暗色间闪烁，0.6s 一拍" (ring and number blink
  between the danger colour and the track colour every 0.6 s). README: "任一指标 ≥90% 自动闪烁提醒，避免被限流".
- Text formats: clock "重置于 %m-%d %H:%M" (no year, 24-hour); countdowns
  without spaces, "1小时32分后", "3天2小时后", "7分钟后", "即将重置" at zero
  (`ts_to_countdown`); MCP line mixes Chinese and English: "20/100 used ·
  3天后重置". The countdown does not drop a zero hour: "3天0小时后" is
  possible.
- States: "LOADING…" with "⟳ 正在获取额度数据…"; error "ERR" in red, other
  meters "--", block "CONNECTION ERROR", line "✗ 失败 · {HH:MM}", and the
  first 28 characters of the error as the sub-line; "-- : -- : --" when no
  reset time is known. Refresh every 10 minutes by default.
- Surfaces: borderless, always on top, 88% opaque, a Windows tray icon and
  autostart; context menu "隐藏悬浮条 / 显示悬浮条", "立即刷新", "设置…",
  "退出". No toast, no sound, no phone.
- Why its author built it, in the README, is a tidy statement of the problem
  this project solves: "用着用着突然 429 报错，不知道是 5 小时窗口用完了还是月额度超了";
  "想看剩余额度只能登录网页控制台翻菜单".

### 6.7 First-party: the vendor's own usage plugin (zai-org/zai-coding-plugins)

Found through 6.6. Z.ai's organisation publishes a Claude Code plugin
marketplace, ★130, Apache-2.0, last push 2026-02-22; commit `0446d0bb0bc5`. It
contains `plugins/glm-plan-usage` (v0.0.1, plugin author "gongchao
<chao.gong@z.ai>"), whose `skills/usage-query-skill/scripts/query-usage.mjs`
is the reference implementation every community monitor copies. It is the
only first-party code found for the monitoring endpoint.
Sources: https://github.com/zai-org/zai-coding-plugins,
https://github.com/zai-org/zai-coding-plugins/blob/main/plugins/glm-plan-usage/skills/usage-query-skill/scripts/query-usage.mjs
[high].

- Endpoints, on the host of `ANTHROPIC_BASE_URL` ("https://api.z.ai/api/anthropic"
  or "https://open.bigmodel.cn/api/anthropic"): `GET /api/monitor/usage/model-usage`,
  `GET /api/monitor/usage/tool-usage` (both with `startTime` and `endTime`
  as "yyyy-MM-dd HH:mm:ss"), `GET /api/monitor/usage/quota/limit`. Request
  headers: `Authorization: <token>` with no "Bearer" prefix,
  `Accept-Language: en-US,en`.
- Window used for the usage queries: "from yesterday at the current hour
  (HH:00:00) to today at the current hour end (HH:59:59)", in local time.
- Official names for the two record types, in code: `TOKENS_LIMIT` becomes
  "Token usage(5 Hour)" with `percentage`; `TIME_LIMIT` becomes "MCP
  usage(1 Month)" with `percentage`, `currentUsage: item.currentValue`,
  `totol: item.usage` (the typo is in the source), `usageDetails`. The
  plugin was written before weekly limits and labels every token record as
  the five-hour one; the community tools tell the two apart by `unit`
  (3 = hour, 6 = week) and `number`. A new UI cannot copy this label.
- Polling stance, stated three times as a "Critical constraint": "Run the
  query exactly once — regardless of success or failure, execute a single
  query and immediately return the result. No retries, no loops." and "Do
  not retry automatically after failure". The vendor thus treats the
  endpoint as something not to be hammered; the community tools cache for
  5 to 15 minutes (6.1, 6.4).
- Language rule for output: "If the Platform in the skill output is ZHIPU,
  then output Chinese 中文. If it is ZAI, then output English."
- Nothing here is a meter: the plugin prints JSON ("Model usage data:",
  "Tool usage data:", "Quota limit data:"). It confirms the data model, not
  any presentation.

### 6.8 guyinwonder168/opencode-glm-quota: a Markdown table with both reset formats

OpenCode plugin (TypeScript), MIT, ★33, last push 2026-10-13; commit
`f31d4f250c79`. Prints one Markdown report per invocation; no window, no
alerts. Source: https://github.com/guyinwonder168/opencode-glm-quota
(README, `src/index.ts`, `src/utils/*`) [community; high for the strings].

- Report as shown in the README (the strings are confirmed in code):
  title "📊 Z.ai GLM Coding Plan — Pro"; lines "**Platform**: Z.AI" and
  "**Period**: 2026-01-17 21:00:00 → 2026-01-18 20:59:59"; section "🪙 Quota
  Limits" with the table header "Window | Usage | Progress | Resets In" and
  rows "⏱️ 5h Token | 40.5% | `█████░░░░░░░` | 3h 42m (01:34)", "📅 Weekly |
  52.0% | `██████░░░░░░` | 4d 12h (Sat 13:48)", "🔌 MCP (1 Month) | 12.3% |
  `█░░░░░░░░░░░` | —"; section "📊 Quota Usage" with "💰 **Token Used**"
  "**12,500,000 / 40,000,000**" and "🔌 **MCP Used**" "**123 / 1000**";
  "🔧 MCP Tool Breakdown" ("🔍 Network Searches", "🌐 Web Reads", "📖 ZRead
  Calls"); "🤖 Model Usage (24h)" ("🔢 Total Tokens" "12,500,000 (31% of 5h
  limit)", "⏱️ 5h Window" "40.5% of 40,000,000", "📞 Total Calls").
- Polarity is used, with one decimal ("40.5%"); the bar is 12 cells of "█"
  and "░" filled by the used share; order 5-hour, weekly, MCP.
- **Reset cell gives countdown and clock time together** (`formatResetCell`):
  "3h 42m (01:34)" under a day, "4d 12h (Sat 13:48)" from a day up, "—" when
  no time is known or the time has passed. Local time, 24-hour. A second,
  wordier formatter exists in `utils/reset-timer.ts` ("Resets in 4 days and
  12 hours", "Resets in 3 hours 42 minutes") but the table uses the compact
  one. README: "Reset countdown display - Shows when quota resets with local timezone clock time (hours/days + HH:MM)",
  and the feature is attributed to "Issue #34: show actual clock time", i.e.
  users asked for the clock time next to the countdown.
- Plan tier is title-cased from the API's `level` ("Pro").
- Errors follow one shape: "### ⚠️ {title}", "**How to fix:**", numbered
  steps, for example "### ⚠️ Credentials Not Found" / "Please authenticate
  first." / "1. Run `/connect` command in OpenCode TUI." README: "The
  plugin uses fail-fast error handling. If any API request fails, it will
  display the error and stop (no automatic retries). This gives you full
  control over when to retry."
- Labels in code: `unit 3, number 5` is "Token usage(5 Hour)", `unit 6,
  number 1` is "Token usage(Weekly)", anything else "Token usage(unit={u},
  number={n})"; the weekly pool is a `TOKENS_LIMIT` record with `unit` 6.
- A 24-hour rolling window is used for the usage sections ("Yesterday at
  current hour … Today at current hour end").

### 6.9 JYH1878/KimiCodeBar-Windows: the most complete alert design, including a pre-reset alert

Windows tray tool (Tauri 2, Rust, React), MIT, ★105, last push 2026-11-24;
commit `573f4fea7f84`. Community port of the macOS original in 6.10; tracks
Kimi Code, GLM Coding Plan and DeepSeek accounts, up to ten. README: "常驻托盘不打扰，左键一点看额度，快烧完了变红提醒你。"
Sources: https://github.com/JYH1878/KimiCodeBar-Windows (README,
`src/i18n/zh.json`, `src/i18n/en.json`, `src-tauri/src/i18n.rs`,
`src-tauri/src/polling.rs`, `src-tauri/src/statusline.rs`,
`src-tauri/src/glm/models.rs`, `src/styles.css`) [community; high for the
strings and the logic].

Panel (screenshot
`oss-kimicodebar-windows--panel-7day-5h-monthly-cards-used-pct-remaining-reset_zh.png`):
a stack of rounded cards on a translucent background. Card "7 天用量" with a
large "85%" top right in pink-red over a red-to-orange bar, then a sub-line
"剩余 15/100" on the left and "08-10 12:56 后重置" on the right. Card "5 小时用量
55%" in blue-violet, "剩余 45/100", "08-05 03:56 后重置". Card "月度总量 66.3%",
"Kimi 8.6% · Code 57.7%", "2026-08-20 后重置". Card "用量趋势（近 24 小时）"
with two lines "7天" and "5h". Card "本地 Token 消耗" "昨日 17.5M", "15.8M 今日",
seven daily bars, "k3-256k 89% · DeepSeek-v4-flash 11%". Two half-width cards
"会员等级 Allegretto" and "加油包余额 ¥25.00 / 月度 ¥0.00/¥25.00". Footer
"刷新", "设置", "更新于 01:23:52".

- Hero is **used** percentage, whole numbers; the bar fills with the used
  share; the remaining amount is secondary ("剩余 {{remaining}}/{{limit}}",
  English "{{remaining}}/{{limit}} left"). Order here is **weekly card above
  the five-hour card**, the opposite of Z Code, Codex and Kimi's own console.
- Reset text (zh) "{{time}} 后重置" with the clock as `%m-%d %H:%M` ("08-10
  12:56 后重置"); states "即将重置" and "重置时间未知". English: "Reset: {{time}}",
  "soon", "Reset: unknown". Countdown is relative only; a monthly cycle is a
  date ("2026-08-20 后重置"). Source: `usage.countdown` in `zh.json`,
  `QuotaDetail::reset_time_text` in `quota.rs`.
- Colours (`styles.css`): normal gradient from `--accent` `#7aa2f7` to
  `--accent-2` `#bb9af7`; low state uses `--danger` `#f7768e` and `--danger-2`
  `#ff9e64`; light theme text colours `--danger-text` `#d20f39` and
  `--accent-text` `#2b5fd9`. A comment records the contrast reason for the
  light-theme green: "原色在浅色毛玻璃卡上仅 1.5:1".
- **Alert threshold is on remaining** ("告警阈值（剩余 %，1–99）", default
  20%): "任一账号任一时间窗剩余低于阈值（默认 20%，可调）时托盘图标变红，并推送系统通知（带账号名，可关闭）；拉取失败的账号不误报".
  Tray icons: `oss-kimicodebar-windows--tray-icon-normal.png`,
  `oss-kimicodebar-windows--tray-icon-low-quota-red.png`.
- Low-quota notification: title "KimiCodeBar 额度预警" / "KimiCodeBar Low Quota
  Warning"; body is the quota summary "7天剩余 8% · 5h剩余 36%" (English "7D
  left 8% · 5H left 36%"), prefixed with the account name when several are
  tracked ("{name} · {body}"). It fires **on the transition** into low, once
  per account, not on every poll (`polling.rs`: `account.low_warning &&
  !was_low`).
- **Pre-reset alert, i.e. a Wasted Credits alert with a fixed Lead Time**
  (`notify_reset_reminder`): title "KimiCodeBar 重置提醒" / "KimiCodeBar Reset
  Reminder"; body "5h 剩余 30/100，12 分钟后重置（08-01 14:30），建议把剩余额度用完"
  / "5H left 30/100, resets in 12 min (08-01 14:30) — time to burn the
  remaining quota". Rules, each stated in the code comments:
  - fires inside the last **15 minutes** before the reset
    (`RESET_REMIND_WINDOW_MIN = 15`; "恰好 15 分钟算在内，已过期/恰好到点不算");
  - five-hour window only: "7 天窗口周期太长，“用完”语义弱，不提醒";
  - only while something is left: `remaining <= 0.0` is the state "drained",
    "已烧完没必要提醒";
  - once per reset time, and it is marked as sent even if the system drops
    it: "通知服务异常时不应每个 tick 重试";
  - only after a successful refresh for that account, "避免拿陈旧缓存误报";
  - suppressed while a full-screen app is in front and not back-filled
    ("错过窗口则不补发"); shares the master alert switch, no separate setting;
  - minutes are rounded and never shown as 0: "14.9 分钟 → 15，30 秒 → 1 而非 0".
- Watch Mode by another name: "自适应（活跃时 1 分钟，静默按下方间隔）". A local
  session counts as active when the last usage event is 10 minutes old or
  less (`ACTIVE_WINDOW_MS`); the interval then drops from the user's setting
  (default 5 minutes, 1 to 60) to 60 seconds.
- Other surfaces: an overview page "总览" with one row per account, each "Kimi
  / GLM 账号各显示 5 小时 / 7 天两条迷你进度条（已用百分比 + 剩余量 + 重置倒计时）",
  legend "额度正常" / "额度偏低" / "暂无数据", "剩 {{pct}}%", and a low row
  drawn with a red left bar and red text; an optional desktop ball, "外环 7
  天、内环 5 小时，中心数字显示最紧张的窗口", which hides during full-screen
  apps and sticks to the screen edge as a thin strip; a Kimi Code status line
  "⚠ Kimi 5小时 42% · 7天 18%" (remaining, whole numbers, "⚠ " prefix when any
  window is below the threshold, plus " · {n}分钟前" freshness when the cache is
  old); tray tooltip "7天剩余 87% · 5h剩余 36%"; an "极简模式（面板只显示 7 天 /
  5 小时用量）".
- Staleness and offline: banner "刷新失败，显示上次缓存数据"; README: "最近一次查询结果本地缓存，断网时照常展示，不报错不崩溃".
- Burn Rate shown as facts, not forecasts: "用量趋势（近 24 小时）… 纯事实不预测";
  "（占用周额度 {{pct}}%）" for today's share of the weekly allowance; "近 10
  分钟输出速率 {{rate}} tok/s"; "今日缓存命中率 {{pct}}%".
- Spacing is inconsistent inside one app: "7 天用量" and "5 小时用量" on the
  cards, but "5小时" / "7天" in the overview, "7天剩余 87% · 5h剩余 36%" in the
  tray, "5 小时剩余 {{pct}}%" in the ball tip.
- What it reads for a GLM account [community, `glm/models.rs`, fixture said
  to be "2026-08-21 实机诊断导出（lite 档新套餐）"]: envelope `{"code":200,
  "msg":"操作成功","success":true,"data":{"level":"lite","limits":[…]}}`; rows of
  type **`CREDIT_LIMIT`** on current credit plans (older plans return
  `TOKENS_LIMIT`) with absolute credits, for example the five-hour row
  `{"currentValue":0,"number":5,"percentage":0,"remaining":2000,"type":"CREDIT_LIMIT","unit":3,"usage":2000}`
  and the weekly row `{"currentValue":0,"nextResetTime":1787926865998,"number":1,"percentage":0,"remaining":10000,"type":"CREDIT_LIMIT","unit":6,"usage":10000}`.
  Three facts matter for a meter: (1) absolute Usage Credits are available
  (`usage` total, `currentValue` used, `remaining`), matching the official
  2,000 / 10,000 for Lite; (2) `percentage` is the used share and "可能小数"
  (a legacy fixture shows 42.5); (3) **the five-hour row has no
  `nextResetTime` while no window is open**, so "reset time unknown" is a
  normal idle state, not an error. A team key on the personal endpoint gives
  HTTP 200 with `success:false` and code 500 "当前用户不存在coding plan".

### 6.10 xifandev/KimiCodeBar: the macOS original, display only

SwiftUI menu-bar app, v1.2.0, MIT, ★47, last push 2026-11-22; commit
`ce002cae0109`. It now also tracks Antigravity, DeepSeek, Qoder and WorkBuddy
accounts. Sources: https://github.com/xifandev/KimiCodeBar (README,
`macOS/KimiCodeBar/KimiCodeBarApp.swift`, `KimiCodeBarQuotaService.swift`,
`Localizable.xcstrings`) [community; high for the strings].

- Menu bar (screenshot
  `oss-kimicodebar-macos--menu-bar-two-line-7d-5h-used-percent.png`): two
  stacked lines "7D 84%" and "5H 6%", 48 pt wide; the label is 10 pt medium in
  a 16 pt column, the percentage right-aligned in a 30 pt column with
  monospaced digits; a third line "月" appears when the plan has a monthly
  limit. It is a template image, so the system colours it for light or dark
  menu bars ("模板图只读取 alpha 通道，实际染色由系统按菜单栏明暗外观决定").
  Alternative schemes: a "K" or "Kimi" prefix, or one line. Used percentage,
  weekly line first.
- Panel (screenshots
  `oss-kimicodebar-macos--menu-bar-panel-weekly-5hour-cards-dark_zh.png`,
  `oss-kimicodebar-macos--menu-bar-panel-weekly-5hour-cards-light_zh.png`):
  title "KimiCodeBar" with the pill "社区版"; two half-width cards side by
  side, "本周用量" "84%" over a blue bar and "13小时 3分钟后重置", "5小时用量"
  "6%" over an orange bar and "3小时 3分钟后重置"; card "加油包余额" with the tag
  "未启用", "¥100", "本月消费 ¥0 / ¥100"; four buttons "控制台", "刷新", "设置",
  "退出"; footer "KimiCode CLI 0.23.5" with the badge "发现新版本".
- In the card the percentage sits left and the reset text right on the same
  baseline ("百分比靠左，重置时间靠右"); the number is 24 pt bold rounded with a
  13 pt "%" and monospaced digits; unknown values show "--".
- **Colour names the window, not the state**: weekly `.kimiBlue`, five-hour
  `.orange`, monthly `.green` are fixed per card. The orange bar at "6%" is
  not a warning. No threshold, colour change or notification exists in this
  original; alerts were added in the Windows port (6.9).
- Countdown wording (zh; the format strings contain no space between numeral
  and unit, although the README screenshots appear to show a small gap, which
  I did not trace): "%1$d天%2$d小时后重置", "%1$d小时%2$d分钟后重置", "%d分钟后重置",
  "即将重置" when less than a minute is left or the time has passed, "未知"
  when no reset time is known. English: "Resets in %1$dd %2$dh", "Resets in
  %1$dh %2$dm", "Resets in %dm", "Resetting soon". Labels in English: "Weekly
  Usage", "5-Hour Usage", "Monthly Usage", "Booster Pack Balance", "Spent This
  Month".
- Compact surfaces shorten the words rather than the precision:
  "20小时38分钟后重置" becomes "20时38分", "38分钟后重置" becomes "38分"
  (`compressedReset`: drop "后重置", "小时" to "时", "分钟" to "分").
- A small engineering rule worth copying: before the first fetch the layout
  already reserves the usual card set "避免布局跳动" (to avoid layout jump), and
  the monthly card is only added when the backend sends a monthly limit
  ("后端未返回时不占位").

### 6.11 slkiser/opencode-quota: the most configurable monitor, with an even-use mark

OpenCode plugin (TypeScript), MIT, ★1,169, last push 2026-11-19; commit
`7af4a67ade24`. Surfaces: a `/quota` window (tabs "Usage | Limits | Plugin"
and settings tabs "Layout | Colors | Providers"), a sidebar panel, a status
line, toasts; in OpenCode Desktop a side tab, a titlebar pill, a bottom strip
and toasts. English UI only (the READMEs are translated). It supports "Z.ai
Coding Plan" and "Zhipu Coding Plan".
Sources: https://github.com/slkiser/opencode-quota (README,
docs/readme/configuration.md, docs/readme/i18n/README.zh.md,
`src/core/pace.ts`, `src/view/format.ts`, `src/view/row-facts.ts`,
`src/gui/i18n.ts`, `src/tui/display.ts`, `src/tui/toasts.ts`) [community;
high for the strings and the logic].

Screenshots (the project's own hero image
`https://shawnkiser.com/opencode-quota/opencode-quota-hero.webp` is an
animated WebP; two stills were extracted, the TUI scene and the Desktop
scene): `oss-opencode-quota--tui-limits-window-even-use-mark-sidebar-quota-left.png`,
`oss-opencode-quota--desktop-limits-tab-even-use-mark-legend-clock-times.png`.

- Limits window, TUI: title "OpenCode Quota v6.0.0"; per provider a name and
  plan tag ("Anthropic", "Copilot individual", "OpenAI Plus", "Kimi Code"),
  then one line per window, row name at left ("5h", "Weekly", "Premium
  interactions", "Weekly limit", "5h limit"), a bar, "76% left", "resets in
  3h", and the pace words "plenty to spare". Footer legend "┃ where even use
  would be · c copy · ↑↓ scroll · tab next tab · esc close".
- Limits tab, Desktop: "All providers", "All sessions", "Today | Past 24h |
  7 days | 30 days | 90 days | All time | Between…", "Cost | Tokens |
  Limits"; "This session  Input 18.4K  Cached 0  Output 16"; "Checked just
  now"; cards per provider. Row: "5h", bar, "● 76% left", under it "resets
  in 2h 59m · Mon 08:20 AM", then "plenty to spare". OpenAI's five-hour row
  is orange with "▲ 38% left". A row that "serves the current model" carries
  that badge. Legend: "● plenty   ▲ getting low (below 50% left)   ■ almost
  out (below 20% left)   ┃ where even use would be now".
- So level is encoded **three ways at once**: colour (green, orange, red),
  shape of the marker (dot, triangle, square) and words ("plenty", "getting
  low", "almost out"). zh README wording for the mark: "进度条中的 `┃` 表示到重置前均匀使用的位置".
- Sidebar "▼ Quota left" packs each provider into two lines: "5h [bar] 76%
  3h" and "7d 72% 4.0d"; the status line shows one line per provider
  ("Anthropic · 72% 4.0d"); the pill reads "Quota".
- Hero is **remaining** ("76% left"), and polarity is a setting rather than
  a decision: `words.percent` is `left` (default), `remaining`, `bare` or
  `used`; "Bars and the even-use mark follow it, so `used` fills the bar by
  the share used. … Colors and warning levels stay on the share left."
  (`view/format.ts`: `shownPercent`, `shownEvenLeft`). That is the rule this
  survey's convention 3 asks for, implemented.
- Reset text has six styles (`words.reset`): `smart` (default), `exact`,
  `compact`, `short`, `decimal`, `percent`. From `formatDuration`: zero
  units are dropped in every style and the past is "now"; "smart" rounds to
  the nearest: a day or more in days with one decimal ("4.5d"), from 12
  hours in whole hours ("23h"), below that like "exact" ("11h 35m"). The
  doc comment works the examples: "A reset 2h 14m away and one 5d 3h 20m
  away". `percent` prefixes the window's time share: "58%/91% 4d" (credits
  left, then time left). "the Limits tab always shows exact times".
- Thresholds are named and keyed on remaining (`tui/display.ts`):
  "'Getting low' below" default 50, "'Almost out' below" default 20, choices
  10 to 60 by 5 then 40, 50, 60, and the two are kept ordered ("'Getting
  low' stays at or above 'Almost out'"). `levelOf`: "Plenty left, getting
  low, or almost out; 'almost out' wins where both would."
- **Burn Rate, as a mark and as words** (`core/pace.ts`, `view/row-facts.ts`):
  - The even-use mark is where an evenly used limit would be now:
    `evenLeft` = share of the window still to come. "It is not the bar's
    value." On by default (`layout.evenUse`).
  - Pace kinds: "spare" when more than 5 points are left above even use,
    "on_track" within 5 points, "fast" when below; words "plenty to spare",
    "on track", "faster than it refills", and "runs out in {time}".
  - Run-out time is a straight-line projection at the average pace so far:
    (left / used) × elapsed. It is withheld until a tenth of the window has
    passed ("Before this share of the window has passed, the pace so far
    says too little for a run-out time"), and the row then follows the share
    left.
  - "Runs out in …" is a separate switch per surface, off by default:
    "when a limit, used at your pace so far, runs out before its reset";
    "the Limits tab always shows the pace".
  - Bar colour can follow pace instead of level (`colors.levelBy: "pace"`):
    "good at or under even use (an untouched limit included), warning up to
    5 points faster than even use, low faster than that"; "A row without a
    reset time or a known window length follows the share left"; a toast
    still "goes by the share left".
- Alerts are in-flow toasts, not system notifications: "after compaction,
  when every provider fails, and after a reply once a shown limit is getting
  low"; `toast.afterReply` default "low" ("only while a shown limit is
  below `colors.warningBelow`"), stays 9 seconds. Recovery notice, off by
  default (`toast.resetNotice`: off, "weekly limits", "every limit"): title
  "Quota available", sentence "Weekly quota reset: Claude (work) Weekly is
  available again (100% left)." A notice is recorded once per window reset,
  kept for 60 minutes, shown once per TUI, dropped if the reset was noticed
  more than 24 hours late, and notices that arrive together are merged into
  one toast (`core/store.ts`, `tui/toasts.ts`).
- Freshness: "Checked just now", "not checked yet", and `checkedAgoText`:
  "checked just now", "checked 4 min ago", "checked 2 h ago", "checked 3 d
  ago". Polling: `providers.checking.minIntervalMs` 300000, i.e. 5 minutes.
- Binding window by default: a collapsed line or status line shows the
  window with the "lowest left" unless configured per provider
  (`collapsed.window`, `statusLine.window`).
- Small number rules worth copying (`view/format.ts`): shares with one
  decimal and a floor ("92.5%", "<0.1%" above zero, "0%" for zero); tokens
  "950", "12.3K", "8.00M"; money "<$0.01" for a positive amount that would
  print as "$0.00"; bar shapes "█░", "▓░", "━─", "■□", "●○".
- On a limit error it can hold the agent until the window really turns:
  "On a model limit error, wait until 1 minute after the earliest used-up
  window resets, at most 5 hours" (`providers.checking.waitForQuotaReset`).

### 6.12 Pluto596Polite/ClaudeUsage: an Android home-screen widget for a five-hour limit

Kotlin, Jetpack Compose, Material 3, Glance widget, WorkManager; ★1, no
licence file, last push 2026-08-08; commit `3b40c756709f`. English only,
minimum API 26. Source: https://github.com/Pluto596Polite/ClaudeUsage
(`app/src/main/java/com/adriaan/claudeusage/widget/UsageWidget.kt`,
`ui/component/UsageCard.kt`, `ui/screen/DashboardScreen.kt`,
`worker/UsageRefreshWorker.kt`, `res/values/strings.xml`, `res/xml/widget_info.xml`)
[community; high for the strings]. No screenshot in the repository.

- Widget (`UsageWidget.kt`): 2 by 2 cells, at least 180 by 100 dp,
  resizable, home screen only; background `#1A1917`, 16 dp radius, 14 dp
  padding. Header "Claude" in Claude's orange `#D97757` (13 sp bold) and
  "· Pro" (11 sp grey); a refresh icon of 18 dp at the right that runs a
  callback. Then one block per window, "Session" first and "Weekly" second:
  label 12 sp grey at the left, "NN%" bold 16 sp at the right, an 8 dp
  `LinearProgressIndicator` under them, track `#2E2C2A`. Under the blocks a
  10 sp line "Session resets in 2h 14m", "Session resets in 45m", or
  "Resetting soon". Empty state "Tap refresh to load". Tapping anywhere
  else opens the app.
- Polarity: **used** ("$percent%" filled by `limit.fraction` = percent /
  100); in the app the number is followed by the word "used" (labelMedium
  title, headlineLarge number, smaller "%", bodySmall "used") next to a
  72 dp ring, then a bar and the reset label.
- Colour by used share: 90% and above `#E05252`, 70% and above `#E8A045`,
  otherwise the brand orange `#D97757`. No shape or word changes with the
  level, and no alert of any kind.
- Reset text: the widget shows a countdown only ("{h}h {m}m" or "{m}m"); the
  app shows both, "Resets Jun 18, 11:00 PM · in 2h 5m" (12-hour clock,
  pattern "MMM d, h:mm a"), with "5m", "< 1 minute", "Resetting soon" and
  "Unknown". Row titles: "Current session", "Weekly · all models", "Weekly ·
  Opus".
- Surfaces: widget only. No Quick Settings tile, no notification, no ongoing
  status. Freshness inside the app: "Updated 3:42 PM" ("Updated %1$s"),
  errors "Could not load usage data", "Could not refresh: {message}", a
  debug view "View raw API data".
- Refresh: `android:updatePeriodMillis="1800000"` (the launcher's 30-minute
  period, as the README says "The widget updates every 30 minutes
  automatically") plus a periodic WorkManager job every 15 minutes with the
  comment "Android enforces a 15-minute minimum for PeriodicWork — this is
  the closest to 5 min allowed." The same 15-minute floor is in section B
  for CodexBar-android.
- A limitation to avoid copying: the countdown is 10 sp and the plan tag
  11 sp, below the 12 sp that is usually taken as the floor for readable
  secondary text on a launcher.

### 6.13 riteshbonthalakoti/ClaudeWatch: a scaffold, no meter yet

Flutter project, MIT, ★4, last push 2026-11-17; commit `7f6086c5b483`.
Source: https://github.com/riteshbonthalakoti/ClaudeWatch [community]. The
repository now holds a Clean Architecture skeleton (features "dashboard",
"history", "prompts", "search"; abstract contracts for notifications,
background tasks and persistence) whose only dependency beyond Flutter is
`cupertino_icons`. There is no provider code, no quota model, no widget,
tile or notification implementation. The dashboard's only strings are
"ClaudeWatch Dashboard", "Initializing...", "Retry", "No data available",
"AI Usage Summary", "Recent Activity", "Quick Actions" with buttons "New
Prompt" and "View Logs", and "Prompt 1", "Prompt 2" as list placeholders
(`lib/features/dashboard/presentation/screens/dashboard_screen.dart`).
What the README promises, "monitoring AI coding usage across providers
including Claude, Codex, Cursor, Gemini", is not implemented at this commit.
Nothing to take for presentation.

### 6.14 MaxHaiCom/VibeGauge: the most explicit Burn Rate UI, bilingual

Native macOS menu-bar app (Swift, AppKit and SwiftUI), MIT, ★19, last push
2026-11-10; commit `dad6b5b4875d`. English and 简体中文; tracks Claude,
Codex, Gemini, Grok, Kimi Code and the Chinese coding plans (Volcengine,
Alibaba, GLM, Z.ai, MiniMax). Sources: https://github.com/MaxHaiCom/VibeGauge
(README, `Sources/QuotaForecast.swift`, `Sources/DashboardView.swift`) and
its own screenshots, which "use made-up demo data" [community; high for the
strings and the logic].

Screenshots (the project's own, en and zh):
`oss-vibegauge-macos--plans-tab-cards-forecast-at-reset-lines.png`,
`oss-vibegauge-macos--detail-rings-burn-rate-section-used-first.png`,
`oss-vibegauge-macos--plans-tab-cards-forecast-lines_zh.png`,
`oss-vibegauge-macos--detail-rings-burn-rate-section_zh.png`.

- Plans tab: tabs "Plans | API | Stats | Net | Mac" (zh "订阅 | API | 统计 |
  网络 | 系统"); "AI runtimes & models" with "● 5 platforms active"; one
  card per runtime with a tier tag ("Claude Max 5x", "Codex Pro", "Gemini AI
  Pro"); in each card a line of tiny labelled bars "5H ▬ 34% · W ▬ 58%"
  (used), then **one forecast line**, then reset times "Resets 5H 2h39m · W
  3d5h". zh: "重置 5H 2h39m · W 3d5h".
- Detail view: two rings with "34" and "% used" inside (zh "% 已用"),
  captions "5h window" / "7d window", then a trust word, the countdown and
  the capture time stacked: "Reported / resets 2h39m / recorded just now"
  (zh "官方回报 / 重置 2h39m / 记录于 刚刚"). Ring colour is green at 34%
  and yellow-green at 58% used.
- **Burn Rate is a titled section with its basis printed** ("Burn rate (5h:
  recent pace · weekly: usage pattern)", zh "燃烧速率（5h 看近期节奏 · 周额度按作息）"):
  "5h   9.0%/h last 40m → 58% at reset"; "weekly   15.1%/day pattern · last
  81% → 109% at reset · full in 2d20h" (orange). zh: "5 小时  9.0%/小时
  近 40 分钟 → 重置时 58%"; "周  15.1%/活跃天 作息 · 上周期 81% → 重置时
  109% · 2d20h 后打满". Explanation under it: "Weekly forecast follows your
  last 7 days: usual hours 09–12, 13–19, 21–00, other hours barely count;
  rate per active day" (zh "周额度按近 7 天作息推算：常用 09–12、13–19、21–00
  点，其余钟点几乎不计；速度按每活跃天").
- Forecast phrasing on the cards, three shapes (`DashboardView.swift`):
  "{label} {pace}: {n}% at reset" (zh "{label} {pace}，到重置 {n}%") when it
  lasts; "{label} {pace}: full in {eta} ({n}% at reset)" (zh "{label} {pace}
  {eta} 后打满（重置时 {n}%）") when it runs out first, marked "⚡" and
  orange; pace is "at your usual pace" ("按作息") for weekly windows and "at
  current rate" ("按当前节奏") for five-hour ones. The projected share may
  exceed 100 ("109% at reset"), which is how it says "runs out before the
  reset" without a second number.
- The model behind it (`QuotaForecast.swift`, quoted from its comments):
  - `Burn` carries `pctPerHour`, `projectedAtReset`, `exhaustAt` ("nil = 到重置也用不完")
    and `basis`, because "界面要说清口径" (the UI must say which basis):
    "近 {n} 分钟" / "last {n}m", "本窗口均" / "window average", "作息 · 上周期
    {n}%" / "pattern · last {n}%".
  - Five-hour windows: the recent pace if there are 10 minutes or more of
    samples ("哪怕是 0"), else the window average once 15 minutes have
    passed.
  - Weekly windows: "本周期已用 ÷ 已过的活跃天 = 每活跃天用多少，再乘剩下的活跃天。睡觉的钟点几乎不计，所以夜里不会把白天的速度外推一整晚。"
    An `ActivityProfile` is the share of calls per hour of day over the last
    7 days of local logs, built only with at least 30 calls in at least three
    distinct hours, and smoothed with 10% uniform. The previous cycle's final
    value is the prior right after a reset ("先信上周期，越往后越信本周期").
  - Withheld when it would mislead: unknown window length ("不推算，不瞎猜"),
    rolling windows, stale or awaiting data, a window already at 100%, or
    less than a quarter of an active day elapsed ("一小时的猛用会被外推成几倍").
  - Trust has four words: reported, estimated, stale ("可能过期": older than
    a fifth of the window, i.e. one hour for 5h and about 1.4 days for a
    week), awaiting ("等待新回报": the reset time has passed and the new
    cycle is not reported yet, which "不是 0%").
- Forecast alert (system notification): title "📈 Projected to run out ·
  {platform} {pool}" (zh "📈 预计打满 · {platform} {pool}"); body "{n}% used;
  at the current pace ({basis}) it runs out in about {eta}, with {left} left
  until the reset. This is a projection." (zh "已用 {n}%，照目前节奏（{basis}）约
  {eta} 后打满，离重置还有 {left}。这是预计，不是已经用完。"). Only for
  reported fixed windows, once per cycle (key = platform, pool and reset
  time). Threshold alerts: "Alert once when quota 80/95%, memory 85/93%, or
  disk 90/96% thresholds are crossed" (zh "额度 80/95% … 越线时提醒一次"), i.e.
  80% and 95% used.
- Estimates are labelled as such and never used for alerts: "Estimated:
  locally logged requests ÷ plan limit" (zh "估算：本机记账请求数 ÷ 套餐上限"),
  card line "估算 · 本机:记账 5h 内 186 次 · 每次请求记 1（模型系数未配置）· 真值以厂商控制台为准".
- Vocabulary for the zh UI: "打满" for running out, "作息" for the usage
  pattern, "活跃天" for active day, "官方回报" for a vendor-reported figure,
  "可能过期" for stale, "额度来源" for quota source. Durations stay in compact
  Latin units inside Chinese sentences ("重置 2h39m · W 3d5h", "2d20h 后打满"),
  and numbers scale with 万 ("今日上下文 · Claude Code 8640 万").
- One visible failure: in the narrow Claude card the zh forecast sentence is
  cut to "⚡ 周 按作息 2d20h 后打满（重置时 109…" (the English card wraps the
  same sentence onto a second line). Chinese forecast copy needs a shorter
  form or room for a second line; a truncated percentage reads like an error.

### 6.15 fengjiayes/planlens: an empty repository

The repository exists (created 2026-09-16, default branch `main`, ★0) but
holds no commit: the GitHub API reports size 0, the tarball of `main`
returns 404, and the repository page says "This repository is empty".
https://github.com/fengjiayes/planlens [high for the fact that it is empty].
The only description is the repository's one line, "这是用来查看minimax、bigmodel、kimi家的coding plan用量的安卓小工具"
[community]. Two web searches found no release, mirror, screenshot or store
listing. So the "Android widget for MiniMax / BigModel / Kimi plans" that
section B listed as the closest prior art to an on-device GLM quota display
cannot be read; what it shows, how it is worded and which surfaces it uses
are **not verified**. The only readable Android quota widget remains
ClaudeUsage (6.12) and the CodexBar port in section B.

### 6.16 What the thirteen monitors add up to

- Polarity is split and unstable: remaining is the default in opencode-quota,
  glm-prox-monitor, ZCode-Usage and CodexBar-android; used in usage-pulse,
  glm-plan-usage, glm-quota-monitor, KimiCodeBar (both), VibeGauge, Claude
  Usage and Claude Code itself. Two tools print remaining while filling the
  bar with the used share (ZCode-Usage, glm-prox-monitor), one offers all
  four wordings as a setting (opencode-quota).
- Where a ramp exists it starts between 60% and 90% used, and most tools
  pick two or three steps: 60 / 85 (ZCode-Usage window), 70 / 85 / 95
  (usage-pulse colours), 70 / 90 (glm-quota-monitor), 80 / 90
  (glm-plan-usage status line), 80 / 95 (VibeGauge), 50 / 80
  (glm-plan-usage terminal), 85 / 95 alerts (usage-pulse), and by remaining
  20 / 5 (glm-prox-monitor), 50 / 20 (opencode-quota), 20 alert
  (KimiCodeBar-Windows). No two agree; the first-party data in section A
  (Codex 50/75/90/95, Gemini 80/95, Kimi 80) should decide.
- Every tool shows the reset as a countdown; six also give the clock time
  (opencode-quota, opencode-glm-quota, usage-pulse tooltip, ZCode-Usage, Kimi
  CodeBar, glm-plan-usage clock mode); two show seconds (glm-quota-monitor
  for the five-hour window, glm-prox-monitor under an hour).
- The zh-CN words in use for the same things: five-hour pool "5 小时 Prompt
  池" (ZCode-Usage), "5 小时窗口" (VibeGauge), "5 小时用量" (KimiCodeBar), "5
  小时剩余" (Z Code, official); weekly "每周额度", "周额度", "本周用量", "7 天用
  量"; remaining "剩余 {n}%"; reset "重置于 {time}", "{time} 后重置", "{duration}
  后重置", "重置 {duration}"; exhaustion "耗尽", "打满", "即将限流"; low quota
  "额度偏低", "额度预警", "低额度告警" (all three KimiCodeBar-Windows).
- Android surfaces in the community remain thin: one home-screen widget
  (ClaudeUsage), one mirror app with local alerts (usage-pulse-mobile), no
  Quick Settings tile for a coding-plan quota among the repositories read;
  only CodexBar-android (section B) has a tile and an ongoing notification.
