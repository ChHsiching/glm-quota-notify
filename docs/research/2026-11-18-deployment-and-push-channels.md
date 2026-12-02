# Research: deployment options, API-key blast radius, and push channels for GLM Coding Plan quota alerts

Date: 2026-11-18. Every claim below carries a source URL and a confidence tag
(high = primary source states it directly; medium = primary source implies it
or strong secondary corroboration; low = weak/unresolved).

Context already verified in earlier research (treated as given): the Coding
Plan monitoring API is
`GET https://open.bigmodel.cn/api/monitor/usage/quota/limit` with the
coding-plan API key in the `Authorization` header (no Bearer); reset-card
endpoints `GET /api/biz/customer-package-reset/list?targetType=PERSONAL` and
`POST /api/biz/customer-package-reset/use` use the same auth.

---

## A. API-key blast radius and management (bigmodel.cn / z.ai)

### A1. Key types and where they live

- Since **2026-10-16**, bigmodel.cn manages **standard API keys**
  (pay-as-you-go / resource packs) and **GLM Coding Plan keys separately**.
  For keys created after that date, *which quota a key consumes is decided by
  the key type, not by the endpoint you call*: a standard key used inside a
  coding tool bills the account balance even if a Coding Plan is subscribed.
  Source: https://docs.bigmodel.cn/cn/coding-plan/notice/api-key-management
  [high]
- Console entry points for the three product types (personal plan, team plan,
  standard API): personal plan key at
  `https://bigmodel.cn/apikey/coding-plan-per` ("个人编程套餐 > 套餐概览"),
  team plan key at `https://bigmodel.cn/apikey/coding-plan-team`, standard
  keys at `https://bigmodel.cn/usercenter/proj-mgmt/apikeys`. The quick-start
  page warns: "个人套餐、团队套餐、模型标准 API 的 API Key 已分开管理，新建的
  三种产品类型的 API Key 互不通用". Sources:
  https://docs.bigmodel.cn/cn/coding-plan/quick-start [high]
- The **personal Coding Plan key entry only appears** under the default
  organization's default project of an account with an active personal plan.
  Source: https://docs.bigmodel.cn/cn/coding-plan/notice/api-key-management
  (FAQ #4) [high]
- **Legacy keys** created before 2026-10-16 keep their key value; they are
  labeled "兼容" (compatible) and *which quota they consume depends on the
  endpoint plus whether the account ever had a Coding Plan*: calling
  `https://open.bigmodel.cn/api/coding/paas/v4` draws plan quota, calling
  `https://open.bigmodel.cn/api/paas/v4` bills the standard pay-as-you-go
  balance (and after a plan expires, a legacy key on the coding endpoint does
  **not** automatically fall through to billing — you must create a standard
  key). Source:
  https://docs.bigmodel.cn/cn/coding-plan/notice/api-key-management [high]
- Coding-plan endpoints: Anthropic protocol `https://open.bigmodel.cn/api/anthropic`,
  OpenAI chat `https://open.bigmodel.cn/api/coding/paas/v4`, OpenAI responses
  `https://open.bigmodel.cn/api/v1`. Source:
  https://docs.bigmodel.cn/cn/coding-plan/quick-start [high]
- **Error 1113 decoded**: the official Coding Plan FAQ says using the wrong
  key type (or unsupported tools) produces `1113 余额不足` errors or
  deduction from account balance. So 1113 is the "wrong key for this
  endpoint/quota" symptom, consistent with the 2026-10 key split.
  Sources: https://docs.bigmodel.cn/cn/coding-plan/faq [high];
  corroborating lead (non-primary): https://juejin.cn/post/7671106436446109747
- Multiple keys / revocation: the docs say you can "创建或管理密钥" on the
  API Keys page, and the standard-key console is project-scoped
  (`usercenter/proj-mgmt/apikeys`), implying multiple keys can coexist and be
  managed/removed per key. Source:
  https://docs.bigmodel.cn/cn/api/introduction + console URLs above
  [medium — create/manage is documented; an explicit "delete/revoke key"
  button is visible in the console but not described in prose docs]
- z.ai (global platform) mirrors the same model: separate Coding Plan
  (`https://api.z.ai/api/coding/paas/v4`, `https://api.z.ai/api/anthropic`)
  vs general endpoints, plans metered in credits with 5-hour + weekly limits
  (Lite 2,000/10,000; Pro 12,000/60,000; Max 28,000/140,000 credits).
  Sources: https://docs.z.ai/devpack/overview [high];
  https://zcode.z.ai/en/docs/configuration [high]

### A2. What a leaked CODING-PLAN key can and cannot do

Can do (all with the plan key alone):

- Burn plan quota by calling models through the coding endpoints — subject to
  the plan's 5-hour and weekly credit limits. Source:
  https://docs.bigmodel.cn/cn/coding-plan/faq [high]
- Use the plan-bundled MCP tools (vision, web search, web reader, open-source
  repo) — "模型与 MCP 共享套餐调用额度" (model and MCP share the plan
  quota). Source: https://docs.bigmodel.cn/cn/coding-plan/faq [high]
- Read usage (the `/api/monitor/usage/quota/limit` family) and consume reset
  cards (`/api/biz/customer-package-reset/use`) — per earlier verified
  research; reset cards restore consumed quota to full "无需等待下一个自然重置周期".
  Source: https://docs.bigmodel.cn/cn/coding-plan/faq (reset-card semantics)
  [high]

Cannot do (or is materially limited):

- **Spend real money beyond the subscription** with a personal plan key: when
  the plan quota runs out, "the system will not draw from resource packs or
  account balance — you must wait for the next 5-hour cycle". A *new-type*
  plan key cannot switch to billing mode, and an exhausted plan key simply
  stops. Team plans may have admin-configured overage payment ("团队套餐已配置的
  超额付费继续按原规则执行"). Sources:
  https://docs.bigmodel.cn/cn/coding-plan/faq [high];
  https://docs.bigmodel.cn/cn/coding-plan/notice/api-key-management [high]
- Abuse is partially blunted by the "supported tools only" policy: "GLM Coding
  Plan 仅限在官方支持的指定工具与产品环境中使用，用于非支持工具将被限制权益"
  and "在除规定工具外调用 API，不可享用 Coding 套餐的额度" (calls outside
  approved tools cannot use plan quota). Enforcement details are not
  documented. Source: https://docs.bigmodel.cn/cn/coding-plan/usage-notes +
  /faq [high for the rule, low for how it is enforced]
- No documented billing, account-settings, or key-listing APIs are reachable
  with a model key; the docs describe API keys purely as model-invocation
  credentials. There is **no per-key scope/permission system** documented.
  [medium — absence of documentation; cannot prove absence of capability]
- Sharing/resale is banned and risk-controlled: violations bring throttling
  or freezing, "3 次以上违规可能会被封禁账号"; resale/proxying/arbitrage can
  bring permanent bans. Source:
  https://docs.bigmodel.cn/cn/coding-plan/usage-notes [high]

### A3. Audit trail and account security

- A **usage statistics page** exists for plan consumption ("每 5 小时限额 +
  每周限额 — check usage in the usage statistics page") and trial/reset cards
  are viewable there, so abnormal burn would be visible to the owner.
  Source: https://docs.bigmodel.cn/cn/coding-plan/faq [high for the page's
  existence; granularity of per-call logs unverified]
- The bigmodel console exposes finance ("财务") and API-key management
  sections in the docs navbar. Source:
  https://docs.bigmodel.cn/cn/coding-plan/quick-start (navbar) [high]
- **2FA / MFA for bigmodel.cn accounts: could not verify** (no doc found).

### A4. Mitigation implications

- Because keys are free to create and cheap to rotate (create a fresh plan
  key, update the poller, delete/stop using the old one), a **dedicated
  monitoring key** is a sensible pattern — the monitoring endpoints are
  read-only, so a leaked monitor key burns nothing until someone also has the
  coding endpoint. [medium — derived, not documented]
- The cleanest hygiene is endpoint hygiene: never let any tool use the plan
  key against `/api/paas/v4` (for legacy "兼容" keys this is what silently
  drains balance). Source:
  https://docs.bigmodel.cn/cn/coding-plan/notice/api-key-management [high]

---

## B. Always-on deployment options weighed by API-key security

### B1. Cloudflare Workers (recommended baseline)

- **Secret storage**: Worker secrets are "a type of binding that allow you to
  attach encrypted text values to your Worker", and after being set, "secret
  values are not visible within Wrangler or Cloudflare dashboard"; there is no
  read-back API — only re-put/delete. Plaintext `vars` must not hold secrets.
  Source: https://developers.cloudflare.com/workers/configuration/secrets/
  [high]
- **What an attacker needs**: your Cloudflare account (mitigate with 2FA),
  or an API token with Workers read permissions, or a copy of the secret from
  wherever you deployed it. Notably, "The `wrangler login` OAuth flow does not
  currently support granular authorization" — the local OAuth token is broad,
  so for CI use a scoped `CLOUDFLARE_API_TOKEN` instead ("If a token is
  scoped to a specific Worker, Wrangler can only perform actions allowed for
  that Worker"). Sources:
  https://developers.cloudflare.com/workers/authorization/ [high];
  https://developers.cloudflare.com/workers/wrangler/commands/general
  (`wrangler login --scopes`) [high]
- **API-token hardening**: tokens can be scoped by permission *and* resource,
  with optional expiry and client-IP filtering; new tokens use a `cfut_`
  prefix detectable by credential scanners. Source:
  https://developers.cloudflare.com/fundamentals/api/get-started/create-token/
  [high]
- **2FA**: TOTP/security keys recommended for all accounts.
  Source: https://developers.cloudflare.com/fundamentals/user-profiles/2fa
  [high]
- **Audit log**: dashboard "Manage Account > Audit Logs" records account
  actions including logins; v2 adds account analytics.
  Source: https://developers.cloudflare.com/fundamentals/account/account-security/audit-logs
  [high]
- Residual risk: any code you deploy *inside* the Worker can read the secret
  at runtime — keep the Worker tiny, no user-controllable fetch-through that
  could echo env vars. [medium — engineering judgment]

### B2. GitHub Actions scheduled workflows

- Secrets model: repo/environment/org secrets; environment secrets can
  require reviewer approval before a job can use them; secrets are masked in
  logs; "With the exception of `GITHUB_TOKEN`, secrets are not passed to the
  runner when a workflow is triggered from a forked repository."
  Sources:
  https://docs.github.com/en/actions/security-for-github-actions/security-guides/using-secrets-in-github-actions
  [high]
- Exfiltration paths: "a compromise of a single action within a workflow can
  be very significant … that compromised action would have access to all
  secrets configured on your repository"; `pull_request_target` /
  `workflow_run` + checkout of untrusted PR code can take over a repo.
  Mitigations: pin actions to full SHAs or dependency lockfiles, prefer
  `workflow_run`, use environment secrets with required reviewers, OIDC.
  Source:
  https://docs.github.com/en/actions/security-for-github-actions/security-guides/security-hardening-for-github-actions
  [high]
- Scheduling: "The shortest interval you can run scheduled workflows is once
  every 5 minutes"; runs are delayed at high load (avoid the top of the
  hour). Source:
  https://docs.github.com/en/actions/reference/events-that-trigger-workflows
  [high]
- Cost: "Standard GitHub-hosted runners in public repositories" are free;
  private repos on GitHub Free include $12/month of compute (~2,000 standard
  Linux minutes) + 500 MB artifacts. Source:
  https://docs.github.com/en/billing/managing-billing-for-your-products/managing-billing-for-github-actions/about-billing-for-github-actions
  [high]
- Verdict: fine for 5-minute-granularity polling in a private repo where you
  are the only collaborator; the secrets exposure surface is third-party
  actions, so pin SHAs.

### B3. Other serverless schedulers

- **Deno Deploy**: `Deno.cron()` registered at module top level; "On free
  organizations, each revision can register at most 10 cron jobs"; each
  execution is billed as one inbound HTTP request. BUT the official docs
  carry a banner: "Deno Deploy will be sunset in April 2027. Your existing
  applications keep running until then." — not a sane choice for a new 2026
  project. Sources: https://docs.deno.com/deploy/cron [high];
  https://docs.deno.com/deploy/ [high]
- **Val Town**: cron vals use crontab syntax; free plan minimum interval is
  **15 minutes**, 10 crons per val, 1-minute execution timeout; **free plan
  vals are public only** (private vals = 0 on free), so the key must live in
  env/secrets rather than code. Sources: https://www.val.town/limits [high];
  https://docs.val.town/vals/cron [medium-high, verified via search of docs]
- **Fly.io**: "New organizations don't have a free tier or a monthly free
  usage allowance"; personal orgs billed <$5/month are waived; cheapest
  always-on Machine (shared-cpu-1x, 256 MB) ≈ $2.19/30 days; auto-stop
  reduces cost; scheduling exists via machine schedules (not detailed on the
  pricing page). Source: https://docs.fly.io/about/pricing [high]
- **Railway**: Free Trial = $5 one-time credit, 30 days, no card; a **Free
  plan exists in 2026** ($0/month with $1 of monthly usage credits; 1 vCPU /
  0.5 GB, 1 replica, 3-day logs); Hobby = $5/month including $5 usage.
  Source: https://www.railway.com/pricing [high]. Native cron-job support is
  documented in Railway docs (scheduled services), but I did not verify the
  page in this session [low — see could-not-verify].

### B4. Self-hosted always-on without a desktop PC

- **Android + Termux (MIUI/HyperOS reality)**: staying alive requires the
  full checklist — `termux-wake-lock` (or the "Acquire wakelock"
  notification button), disabling battery optimization for Termux, MIUI
  "No restrictions" + autostart + locking in recents, and on Android 12+
  disabling the phantom process killer via ADB
  (`adb shell settings put global settings_enable_monitor_phantom_procs false`);
  a wake lock alone is not enough. Sources:
  https://github.com/termux/termux-app/issues/3810 [medium];
  Termux wiki `termux-wake-lock` tool page
  (https://wiki.termux.com/wiki/Termux-wake-lock) [medium]. Realistic
  reliability on HyperOS is moderate at best; expect occasional silent
  deaths after ROM updates. [medium]
- **OpenWrt router**: cron = BusyBox crond, edited via LuCI "System >
  Scheduled Tasks" or `crontab -e`, applied with `service cron restart`,
  logs via `logread -e cron`. Caveats: most routers have no RTC (time comes
  from sysfixtime/NTP — cron can misfire after reboot), BusyBox quirks (day
  `7` runs daily), `@daily` shortcuts unavailable by default. Source:
  https://openwrt.org/docs/guide-user/base-system/cron [high]. Effort is low
  if a router is already running OpenWrt; flash storage and RAM are tiny but
  sufficient for a curl/python poller. [medium]
- **Raspberry Pi-class SBC**: plain Linux + cron/systemd timer is the most
  reliable of the self-hosted options; costs hardware + SD-card wear/power
  considerations. No single official doc; general platform knowledge.
  [low-medium]

### B5. Key-exposure mitigation patterns for a read-mostly poller

- Use a **dedicated key for the monitor** if rotation is cheap — plan keys
  can be re-created from the plan console (A1); keep the coding tool on a
  different key so a leaked monitor key can be revoked without touching your
  dev setup. [medium — pattern derived from documented key management]
- Prefer platforms where the secret is write-only (Cloudflare Workers
  secrets, GitHub Actions secrets) over platforms where it sits in a file.
  [medium]
- Scope deploy credentials (CI token) narrower than the secret itself;
  enable 2FA + audit logs on the hosting account. [high — per B1/B2 docs]
- Alert on anomalies: monitor the monitor (quota usage page shows burn rate;
  Workers cron logs / GitHub Actions run history show unexpected runs).
  [medium]

---

## C. Push channels that arrive on a China-ROM Android (HyperOS, no Google services)

Target: Redmi K90 Pro Max, HyperOS, no GMS. Constraint: no resident custom
app (system-level push via a vendor channel or an existing first-party app).

### C1. 企业微信群机器人 (WeCom group bot webhook)

- Official webhook: `POST https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=KEY`;
  rate limit "每个消息推送发送的消息不能超过 20 条/分钟" (20 msgs/min);
  message types: text (2048 B), markdown & markdown_v2 (4096 B), image
  (2 MB base64), news, file (20 MB, 3-day media_id), voice, template cards.
  Source: https://developer.work.weixin.qq.com/document/path/91770 [high]
- **Delivery surface**: group-bot messages land in the WeCom *group chat*,
  i.e. the 企业微信 app only. They do **not** appear in personal WeChat;
  personal WeChat can receive WeCom only via the 微信插件 (WeChat plugin)
  path, which carries *application messages* (自建应用), not group-bot
  messages. Sources: WeCom help "注册企业微信" + "企业微信认证介绍" for
  registration facts [high];
  https://pangsuan.com/p/wxqunbot.html and
  https://lingjie.li/archives/1468 for the app-message-vs-group distinction
  [medium]. Note the 自建应用 route got harder: apps created after
  2022-06-20 require a configured trusted IP/domain (固定公网 IP), per the
  official "自建及代开发应用安全性升级" notice quoted in the same posts
  [medium].
- **Individual registration**: officially supported — the help center offers
  "个人组建团队" for 小团队/个人 ("团队形态同样支持企业形态账号的各功能，包括
  登录电脑端、登录管理后台等"). Sources:
  https://open.work.weixin.qq.com/help2/pc/15422 [high]
- **Cost**: "企业微信目前免费使用"; optional enterprise verification costs
  ¥300/year and is not needed for internal groups/bots; unverified orgs are
  limited (directory size, 100-person external groups, some API features).
  Sources: https://open.work.weixin.qq.com/help2/pc/15422 [high];
  https://open.work.weixin.qq.com/help2/pc/19729 [high]
- Verdict: requires installing the 企业微信 app (first-party, allowed), zero
  cost, trivially easy, 20 msgs/min is far above a quota poller's needs.

### C2. Server酱 Turbo (sct.ftqq.net)

- Free tier: **5 messages/day**, title-only display, 1-day retention; paid
  ("订阅会员") lifts to ~unlimited sends with a 1,000/day API cap per
  SendKey, full content display, 3-day retention; both tiers capped at
  50 sends/minute. Source: https://sct.ftqq.com/ (homepage limits table)
  [high]
- Paid price: ¥8/1 month, ¥39/12 months, ¥180/60 months (per the official
  subscription flow surfaced in search; not printed on the public homepage I
  fetched). [medium]
- Delivery surfaces: 企业微信应用消息 ("无需安装企业微信客户端，可在微信中直接收到
  消息"), WeChat 服务号/测试号 template messages, WeCom/DingTalk/Feishu group
  bots, Android test client. The 服务号 channel depends on WeChat template
  messages the operator notes WeChat "may kill someday", so they recommend
  multiple channels. Source: https://sct.ftqq.com/ [high]
- 5 free messages/day is exactly enough for a threshold-crossing alerter,
  not for hourly status spam.

### C3. PushPlus (pushplus.plus)

- Delivery: WeChat 服务号 "pushplus 推送加" as the default channel, plus
  app/QQ/企业微信/钉钉/飞书/邮件/短信 (paid channels metered).
  Source: https://www.pushplus.plus/doc/ [high]
- Free quota ladder (WeChat channel, per day): 0–200 requests normal for
  实名 (identity-verified) users; 200–2,000 → blocked until next midnight;
  2,000–10,000 → throttled for 7 days; 10,000+ → permanent disable. Members
  (¥10/month) get 2,000/day with milder penalties, ad-free detail pages,
  full content display (free shows title only on the WeChat channel).
  Sources: https://www.pushplus.plus/use.html [high];
  https://www.pushplus.plus/doc/function/vip.html [high]
- "请求次数不等于接收到消息的条数" — failed sends still count against the
  quota. Source: same pages [high]

### C4. 小米推送 MiPush — feasibility for an individual

- Xiaomi developer accounts have **no personal/individual type**: "开发者账号
  组织类型分为 企业、 政府/事业单位、港澳台和其他组织" — registration
  requires a business license and 法人 identity or corporate-bank-payment
  verification, reviewed in 1–3 business days. Source:
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1145 [high]
- Push enablement is per-app on the 推送运营平台: enable push → create
  notification categories (channels), max 8 concurrently, reviewed in 3–5
  business days → obtain AppId/AppKey/AppSecret; mainland distribution
  requires integrating the mainland Push SDK. Source:
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=1542 [high]
- 2026 rules: all 私信 (direct/private) messages must carry `channel_id` and
  a reviewed **template id** (official templates available; custom templates
  need approval). Source:
  https://dev.mi.com/xiaomihyperos/documentation/detail?pId=2314 [high]
- Conclusion: "真·系统推送 via MiPush" is **not realistically reachable for a
  hobby individual** — no individual developer account type exists, and even
  with an entity the app + channel + template review chain is multi-week.
  [high]

### C5. Quick comparison: 钉钉 / 飞书 / WxPusher

- **钉钉 custom robot webhook**: free; requires at least one security
  setting (custom keyword / signature / IP allowlist); community-documented
  official limit of 20 msgs/min per robot ("钉钉官方限制单机器人 20 条/分钟").
  Sources: https://open.dingtalk.com/document/orgapp/custom-robots-send-group-messages
  (API page; rate number not visible in my fetch) [medium];
  https://flashcat.cloud/docs/content/flashcat-monitor/nightingale-v8/usage/notify-channel/dingtalk/
  quoting the official limit [medium]. Needs the DingTalk app installed.
- **飞书 custom bot webhook**: free; per-bot-per-tenant limits "100 次/分钟，
  5 次/秒", 20 KB request body; security options: up to 10 keywords, up to
  10 IP rules, or HMAC-SHA256 signature with ±1 h timestamp. Source:
  https://open.feishu.cn/document/client-docs/bot-v3/add-custom-bot [high].
  Needs the Feishu app installed.
- **WxPusher**: free; delivered through a WeChat 公众号 (follow the "wxpusher"
  official account or an app QR; also has first-party apps on all desktop/
  mobile platforms). Limits: per-UID receive cap quoted as 500/day in the
  current official doc (an older copy said 2,000/day), send QPS ≤ 1,
  content ≤ 40,000 chars, messages kept 7 days; appToken can be reset
  (immediately invalidates the old one). Sources:
  https://wxpusher.zjiecode.com/docs/ [high for the model];
  https://github.com/YunAssistant/wxpusher_doc (doc mirror with limits)
  [medium-high — day-cap discrepancy noted]

### C6. ntfy on a China-ROM Android without FCM (confirmed rejected)

- The ntfy Android app works without Google services: F-Droid builds ship
  without FCM and "all subscriptions use instant delivery by default" —
  instant delivery means the app "maintains a constant connection to the
  server and listens for incoming notifications" (WebSocket/JSON stream run
  as a **foreground service**), costing roughly 0–1% battery per 17 h per
  the FAQ and needing to survive OEM battery management.
  Sources: https://docs.ntfy.sh/faq/ [high];
  https://docs.ntfy.sh/subscribe/phone [high — confirmed via docs search;
  the exact page text not fetched]. This matches the user's rejection of
  resident-app approaches for the phone.

---

## D. Cloudflare Workers free-tier facts for this exact load

(Load: a cron poller hitting one GLM endpoint every 1–5 minutes, a few KV or
D1 ops per run, plus an optional tiny static dashboard.)

- **Cron minimum interval**: once per minute (`* * * * *` is a supported
  example). Source:
  https://developers.cloudflare.com/workers/configuration/cron-triggers/ [high]
- **Cron triggers per account on Free**: 5 (Paid: 250). Source:
  https://developers.cloudflare.com/workers/platform/limits/ [high]
- **Daily requests (Free)**: 100,000/day, reset at midnight UTC; exceeding
  returns Error 1027. Source:
  https://developers.cloudflare.com/workers/platform/limits/ [high]
- **Do scheduled invocations count?** The pricing page's worked example
  treats a hourly-cron Worker as generating "720 requests/month", i.e. cron
  runs are counted/billed as requests (on Paid); on Free the docs do not
  state it in one sentence, but community consensus and the paid-plan
  treatment both say yes — a every-minute cron uses ~1,440/day of the
  100,000. Sources:
  https://developers.cloudflare.com/workers/platform/pricing/ [high for the
  paid-plan counting; medium-high for the free-plan application]
- **CPU time per invocation (Free)**: 10 ms (both HTTP and scheduled). Our
  poller does 1–3 outbound fetches + a KV/D1 op; wall-clock waiting on
  fetch does not consume CPU, so 10 ms is enough for JSON parse + compare.
  Source: https://developers.cloudflare.com/workers/platform/limits/ [high]
- **Subrequests**: Free 50 per invocation; simultaneous open connections 6.
  1 GLM fetch + 1 push-webhook POST + a couple of KV ops fit comfortably.
  Source: https://developers.cloudflare.com/workers/platform/limits/ [high]
- **Workers KV (Free)**: 100,000 reads/day; 1,000 writes/day (different
  keys); 1 write/second per key; 1 GB storage; unlimited keys. A poller at
  1-min intervals writing one state key = 1,440 writes/day — fits; at higher
  frequency it would not. Source:
  https://developers.cloudflare.com/kv/platform/limits/ [high]
- **D1 (Free)**: 5 million rows read/day, 100,000 rows written/day, 5 GB
  storage total, 500 MB per database, 10 databases per account, 50 queries
  per Worker invocation (Free). Sources:
  https://developers.cloudflare.com/d1/platform/pricing/ [high];
  https://developers.cloudflare.com/d1/platform/limits/ [high]
- **Static dashboard via Workers Assets**: "Requests to static assets are
  free and unlimited", available on the Free plan — hosting the dashboard
  HTML costs nothing against the 100k/day. Source:
  https://developers.cloudflare.com/workers/platform/pricing/ [high]
- Verdict: the entire quota-alert workload fits the Free plan with two
  orders of magnitude of headroom at a 1-minute cron.

---

## Table 1: Deployment options × key-theft risk × mitigation × effort

| Option | Key-theft risk (baseline) | Main mitigation | Effort / cost | Scheduling floor |
|---|---|---|---|---|
| Cloudflare Workers cron | Low: secret write-only, encrypted, not readable from dashboard/wrangler | 2FA + scoped API token for CI (never the wrangler OAuth token) + audit log; keep worker code tiny | Low; free tier fits (D) | 1 min |
| GitHub Actions schedule | Low-medium: secrets hidden but visible to any compromised action in-repo; no fork-PR access | Pin actions to SHA; environment secret w/ required reviewer; private repo, sole collaborator | Very low; free for public, ~2,000 free min/mo private | 5 min (delays at load) |
| Deno Deploy cron | Low-medium | — | **Do not adopt: platform sunsets April 2027** | 1 min |
| Val Town cron | Medium: free vals are public (code); key must be env secret | Upgrade for private vals; treat code as public | Low; free tier 15-min floor | 15 min (free) |
| Fly.io | Medium: secret settable via CLI, machine-based | Scoped deploy tokens, 2FA | Low-moderate; no free tier, ≈$2.19+/mo if always-on (waived <$5 for personal) | Machine schedule |
| Railway | Medium | Scoped tokens, 2FA | Low-moderate; Free plan $1/mo credit or Hobby $5/mo | Service-level timer (unverified) |
| Old Android + Termux | **High**: key sits in plaintext file on a phone that leaves your LAN | Dedicated revocable monitor key; file perms | Moderate; fragile on MIUI/HyperOS (wakelock + battery + phantom-killer via ADB) | 1 min (cronie) |
| OpenWrt router | High (plaintext file), but device rarely leaves home | Dedicated monitor key; uci config perms | Low if OpenWrt already running; no RTC/NTP caveats | 1 min (busybox crond) |
| Raspberry Pi-class SBC | Medium-high (plaintext file, LAN-only) | Dedicated monitor key; full-disk caution | Moderate; one-time setup then very reliable; hardware cost | 1 min |

## Table 2: Push channels × cost × limits × delivery on China-ROM (HyperOS, no GMS)

| Channel | Cost | Key limits | Arrives via | Works on target phone? |
|---|---|---|---|---|
| 企业微信群机器人 webhook | Free (WeCom free; optional ¥300/yr verification not needed) | 20 msgs/min; text 2048 B / md 4096 B | 企业微信 app (group chat) — NOT personal WeChat | Yes, needs WeCom app installed |
| 企业微信 自建应用 + 微信插件 | Free | Needs trusted IP/domain for post-2022 apps | Personal WeChat (微信插件) + WeCom app | Yes (more setup) |
| Server酱 Turbo | Free 5/day; ¥8/mo or ¥39/yr | 50/min; paid cap 1,000 API/day | WeChat 服务号 or 企业微信应用消息 | Yes — service-account message inside WeChat |
| PushPlus | Free 200/day (identity-verified); ¥10/mo → 2,000/day | Ladder penalties to permanent ban ≥10k/day; requests ≠ delivered | WeChat 服务号 "pushplus" (+many channels) | Yes |
| WxPusher | Free | ~500/UID/day (older docs said 2,000), QPS ≤1, 40k chars | WeChat 公众号 / first-party apps | Yes |
| 钉钉 group robot | Free | ~20 msgs/min per robot; keyword/sign/IP required | DingTalk app | Yes, needs DingTalk app |
| 飞书 group robot | Free | 100/min, 5/s per bot; 20 KB body | Feishu app | Yes, needs Feishu app |
| ntfy (self-host or ntfy.sh, no FCM) | Free | — | ntfy Android app foreground-service websocket | Technically yes; rejected (resident app + battery whitelisting) |
| MiPush (真·系统推送) | Free but gated | No individual developer account type; app + channel (≤8) + template reviews | HyperOS system push channel | Not feasible for an individual in practice |

## Could not verify / unresolved

1. **bigmodel.cn 2FA / MFA** for accounts — no official doc found in this
   session.
2. **bigmodel.cn per-call API logs** — a usage-statistics page is documented,
   but whether the console exposes a per-request invocation log (time,
   endpoint, source IP) could not be confirmed.
3. **Explicit "delete/revoke an API key" doc on bigmodel.cn** — console pages
   imply it; prose docs found do not describe deletion, key-count limits, or
   key expiry.
4. **Whether WeCom group-bot webhooks work identically on orgs created via
   "个人组建团队"** (unverified organizations) — group robots are documented
   without a verification requirement, but there is no explicit official
   sentence tying the two together.
5. **GitHub docs' current encryption wording for Actions secrets** — the
   legacy "encrypted secrets" page (libsodium sealed box) appears to have
   been restructured; the current pages I fetched no longer contain the
   encryption sentence.
6. **Cloudflare free-plan cron invocations counting against 100k/day** — no
   single official sentence states it for the Free plan; inferred from the
   paid-plan pricing example and community consensus.
7. **Railway native cron/scheduled-services page** — pricing verified, the
   cron feature page itself was not fetched.
8. **DingTalk's 20 msgs/min limit** — the number is quoted by integrators
   citing the official doc; my direct fetch of the official page did not
   render the limit text.
9. **WxPusher daily cap (500 vs 2,000/day)** — two versions of the official
   doc disagree; treat 500/day as the conservative current figure.
10. **Termux-on-HyperOS specifics** — Termux wiki + GitHub issues cover
    Android 12+ phantom-process-killer and generic keep-alive; HyperOS
    (2026) specific behavior is only covered by community reports, not
    official Xiaomi docs.
11. **Server酱 paid price (¥8/¥39/¥180)** — surfaced from the official
    subscription flow via search; not printed on the public homepage fetched.
12. **Feishu individual free accounts in 2026** — bot limits verified;
    whether an individual can still register/use Feishu free (non-org)
    was not checked against a Feishu pricing page.
