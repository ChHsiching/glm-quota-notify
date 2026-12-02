# Reset facts and Peak Hours: what the sources settle

Date: 2026-12-02. Method: read-only desk research, done by a background agent
before the closing round of the grill. Baseline:
`docs/research/2026-11-25-glm-coding-plan-ui-facts.md` and
`docs/design/2026-12-01-reset-decision.md` (sections 2 and 8 as they stood).
No GLM/Z.ai API was called and no credential was used. Official console
JavaScript, GitHub sources and doc pages were read as text; the downloads were
scratch and are deleted, every source being named in its section.
What this settles is summarised in section 8 of the design document.

Confidence tags: **high** = official page, official screenshot or the official
client's own code states it; **medium** = an official source implies it, or at
least two independent community sources agree, or one careful live measurement;
**low** = a single community report or unresolved.

---

## Q1. Does the server refuse a reset while the allowance is full or unused?

**Verdict: not found. The "无需重置" gate is proven to be client-side; no
measured report of a server refusal (or acceptance) at a full allowance exists.**

Evidence:

1. The CN console disables the button in client code, before any request.
   Chunk `https://static.bigmodel.cn/wd-paas-front/js/9161.5884bbc3.js`
   (fetched 2026-12-02), `ResetQuotaDialog` methods:

   ```js
   actionFor(e,t){return t.expired?{...disabled:!0}
     :this.usageByType[e.type]>0?{label:…("use"),tooltip:"",disabled:!1}
     :{label:…("not_needed"),tooltip:…("not_needed_tip"),disabled:!0}}
   ```

   `usageByType` is computed from the quota endpoint's `percentage` (used %):
   same chunk, function `w(e,t)` finds the limit row with `unit` 3 or 6 and
   reads `Number(a?.percentage)`. The i18n strings live in
   `app.e8ac4003.js`: `not_needed:"无需重置"`,
   `not_needed_tip:"当前额度充足，无需重置"`. So at 0 % used the console
   never sends `POST /api/biz/customer-package-reset/use` — the check cannot
   be evidence of a server rule. [high, official console code]

2. The z.ai console is the same: chunk
   `https://static.bigmodel.cn/z-ai-website/_next/static/chunks/045ln1m8nmhom.js`
   (fetched 2026-12-02): `s[e.type]>0?{label:"Use",…,disabled:!1}
   :{label:"Not required",tooltip:"Your current quota is sufficient — no reset
   needed.",disabled:!0}`. [high, official console code]

3. A third-party client gates even harder, again client-side:
   openchamber PR #3846 (2026-10-03):
   "The button stays disabled while 95% or more of the window remains —
   resetting a fresh limit is pointless — and the disabled state says so in its
   tooltip." https://github.com/openchamber/openchamber/pull/3846 [high for
   that client's code]

4. The official ZCode desktop client has **no** usage gate at all: its reset
   button requires only `entry.status === "available"` and an unexpired
   opportunity (`packages/ui/src/hooks/useCodingPlanQuotaResetUi.ts`, `reset()`,
   current `main` fetched 2026-12-02; identical logic in the 2026-09-21 local
   clone). A ZCode user with an unspent opportunity and a full allowance is
   offered a reset — what the server answers in that case is not recorded
   anywhere found. [high for the code]

5. Official text describes the card as restoring *consumed* quota and never
   states a refusal at full: "使用后可将已消耗的套餐额度恢复至满额状态"
   (FAQ, refetched 2026-12-02); BP's contrast "重置卡把当前周期的已用额度
   清零/重置" likewise presumes consumption. Neither states what happens at
   0 % used. [high for the wording; it does not answer Q1]

Searched: GitHub code (`customer-package-reset/use`, 121 hits, read the reset
paths of openchamber, maxpool, ai-taskbar, jackin, cq, crabbro, headroom,
mesa, OmniRoute, GLMeter, GAR, GRC, 9router-go, sub2api, hermes-resetwatch,
evrenesat/zai-reset); GitHub issues (144 quoted hits on "customer-package-reset",
magpie #2568/#2716/#3268/#3384/#5349, openchamber #3846/#5909/#5912/#5904,
OmniRoute #18839/#18840, dsh-quota-watch #1); web (NodeSeek — the only
"quota at 100 % + reset card" thread found,
https://www.nodeseek.com/post-1043542-1, turned out to be about Claude's
"Fable" resets, not GLM; linux.do unreachable, see the gap list).

**Still to measure with a real key** (a card would be spent only if the server
accepts): one `POST /use` while the target allowance is at 0 % used, recording
HTTP status, `code`, `msg` — and the quota read before/after. Cheap variant
first: attempt with a deliberately stale `recordId` to learn the exact
rejection envelope without spending anything.

---

## Q2. Which reset record is spent when several are available?

**Verdict: partial. One live measurement shows that omitting `recordId` makes
the server spend "the first card" immediately; no measurement isolates whether
an explicit `recordId` is honored, or what happens if it names an
unavailable record. No report of a different record being consumed than the one
requested was found.**

Evidence:

1. Measured live, single report [medium — one live observation, irreversible
   spend, described by the person who did it]:
   yetone/magpie issue #2716 and Jichao/magpie commit 5879915 (both
   2026-10-17): "A card the list gives no record id for is never spent: a
   request without one is the vendor's 'spend the first card' and does so at
   once (found live on 2026-10-17; one spent by mistake can't be taken back)."
   Commit message: "never one the list gives no record id for (a request
   without one is the vendor's 'spend the first card', seen spending one at
   once on 2026-10-17)". So `recordId` is optional server-side and omission has
   a defined default (first card of the bucket, in list order).

2. Official client selection rules [high for what the code/docs say]:
   - CN console sorts available records by ascending `expireTime` and flags the
     first: chunk 9161.5884bbc3.js `o.sort((e,t)=>h()(e.expireTime).valueOf()-
     h()(t.expireTime).valueOf()), … o.length&&(o[0]={...o[0],priority:!0})`;
     the dialog renders the "优先" badge only when `a.priority &&
     e.usageByType[s.type]>0`. The console's submit always names a record:
     `if(this.submitting||!m[this.selectedType]||null==this.selectedRecordId)return;`
     and `selectRow` requires `null!=t.recordId`.
   - Official ZCode docs (https://zcode.z.ai/cn/docs/usage-stats, fetched
     2026-12-02): "有多张时，优先使用最早获得的一张。" and the flow note
     "在"可重置额度"面板确认，先用最早获得的卡" — *earliest obtained*, which
     differs in wording from the console's *earliest-expiring* (they coincide
     for same-batch campaign grants).
   - z.ai console: rows carry `priority` for the soonest expiry; the click
     handler requires `null==a.recordId` to be false.

3. Community clients all send the chosen `recordId` and assume it is honored:
   openchamber `pickZaiGiftReset` (soonest expiry wins), GAR "多张时选最早
   过期的…与官方'先用快过期的'规则一致", sub2api PR #7713 (earliest-expiring
   default; a given record must be in the current available list — that check
   is sub2api's own, client-side), GLMeter, crabbro, jackin, cq. magpie #5349
   (2026-11-05) spent the *selected* card live (cards 3 → 2) — consistent with
   honoring, but the selected card was also the earliest, so it does not
   discriminate.

4. Failure envelope for an unusable record (measured): XA/ai-usage-tracker ADR
   0014 (2026-09-05, real expired card, curl): "HTTP 400 + `code=400` + `msg`
   「指定的重置次数不可用，请刷新后重试」". OmniRoute #18839 (2026-11-03,
   missing `grantType`) surfaced the same sentence in English: "The specified
   reset attempt is unavailable. Refresh and try again". iasiv5/dsh-quota-watch
   #1 (2026-10-07, live): "上游拒绝（如卡已被用掉）表现为 HTTP 200 +
   success:false，属业务失败而非传输失败". So both envelope shapes exist
   (HTTP 400 with code 400; HTTP 200 with success:false) — which one a given
   refusal takes is not predictable from the data at hand.

**Still to measure**: with two cards of one kind, spend the later-expiring one
by `recordId` and check the list (which record vanished); attempt a used/expired
`recordId` and record status/`code`/`msg`. The first test spends a real card
deliberately — owner's call.

---

## Q3. Right after a WEEKLY reset, what does `GET /api/monitor/usage/quota/limit` return?

**Verdict: partial. A weekly reset refills both limits and `quota/limit`
reflects it immediately (one live measurement). The refilled five-hour row is
expected to carry NO `nextResetTime` until the next prompt (official client
comment; no dated capture of the post-reset row itself). Whether the weekly
row's `nextResetTime` becomes use + 7 days immediately, or only after
activity, is not captured; the FAQ guarantees the anchor moves to the moment
of use.**

Evidence:

1. Measured live [medium-high — one careful report with before/after numbers]:
   yetone/magpie #5349 (2026-11-05), weekly card on a personal plan via
   `POST /api/biz/customer-package-reset/use` with
   `{targetType:"PERSONAL", resetType:"WEEK", recordId, grantType:"GLOBAL",
   requestId}` → "`code: 200, success: true`. A separate quota read changed
   five-hour usage **100% → 0%** and weekly usage **69% → 0%**. Available
   weekly cards changed **3 → 2**." The read was taken immediately after the
   POST, so the refill is visible in `quota/limit` right away. The report does
   not quote `nextResetTime`.

2. Official client expectation about `nextResetTime` after any reset [high for
   the comment]: `packages/ui/src/lib/codingPlanQuotaResetUi.ts`
   (`resolveCodingPlanQuotaResetLimit`, current `main` fetched 2026-12-02;
   identical in the 2026-09-21 clone):

   > // 重置后额度池没有活跃窗口（新窗口从下一条 prompt 才开始），刷新回来的真实
   > // 额度可能缺失 nextResetTime。… 完成态期间继续用 completedAt + 周期 兜底展示；
   > // 服务端一旦给出真实窗口（用户已发新消息）则立即让位。

   The same file sets the optimistic fallback period: five-hour → +5 h, week →
   +7 days from `completedAt` (`resolveCodingPlanQuotaResetDurationMs`), i.e.
   the official client assumes the weekly display value after a weekly reset is
   use + 7 days, supplied by itself because the server's row may lack the
   field.

3. Captures backing the "missing until active" pattern for the five-hour row
   (baseline CP18/CP20, plus): tddworks/ClaudeBar (five-hour at 0 % used, no
   `nextResetTime`, weekly row has one) and legiosai/quartermaster (lite, both
   windows at 0 % used; only the weekly row carries `nextResetTime`). In every
   capture in hand a weekly row — active or not — carries `nextResetTime`; no
   capture of a weekly row without it was ever seen, consistent with the weekly
   anchor existing from order time. [medium]

4. Official rule for the anchor [high]: FAQ (refetched 2026-12-02):
   "2. **重置时间**：使用重置卡后，会同时刷新该额度的重置周期，即从使用时刻起
   重新计算下一个重置时间点。" z.ai FAQ (refetched 2026-12-02): "After a reset
   card is used, the corresponding quota reset cycle will also restart. The
   next reset time will be recalculated from the moment the card is used."

5. Community corroboration that a reset leaves the window "inactive" until a
   request: crazykun/GLMeter `src/config.rs` (fetched 2026-12-02):
   "定时激活（auto 模式）：额度窗口未激活（**或重置后**）时，自动发送最小请求
   以触发 5h 窗口统计并获取 nextResetTime" — the tool auto-fires a minimal
   request after a reset precisely to make `nextResetTime` appear. [medium]

6. Official consoles behave as if the refill is queryable at once: after a
   successful use both consoles wait 2 s and then refetch the list *and* the
   quota (`claude-usage.a1ee545c.js` wires `"reset-success":e.fetchQuotaLimits`;
   z.ai chunk bumps a `refreshKey` on `onResetSuccess`). [high for the code]

**Still to measure**: capture the full `quota/limit` response immediately
after a weekly reset (all fields, especially both `nextResetTime` values),
then again after the first prompt — that single pair decides the whole
question.

---

## Q4. Right after a FIVE-HOUR reset: weekly unchanged? five-hour `nextResetTime`?

**Verdict: partial. Nothing found that a five-hour reset moves the weekly
anchor — the official wording implies it does not. For the five-hour row the
two candidate behaviors remain in tension: the FAQ says the cycle restarts at
the moment of use, while the official client's comment says the refreshed row
may lack `nextResetTime` until the next prompt opens a window. No dated
capture of a post-five-hour-reset row was found; the official client resolves
the tension in its UI by displaying use + 5 h optimistically.**

Evidence:

1. FAQ [high]: "额度重置卡分为 5 小时限额重置和周限额重置两种。使用周限额
   重置卡时，5 小时限额会同步回满…" (the converse — a five-hour card touching
   the weekly cycle — is not stated anywhere); "使用重置卡后，会同时刷新**该
   额度**的重置周期" — "该额度" reads as the allowance the card resets, i.e. a
   five-hour card restarts only the five-hour cycle. (FAQ refetched
   2026-12-02; unchanged from the baseline.)

2. Official client comment [high for the expectation], same file as Q3:
   "重置后额度池没有活跃窗口（新窗口从下一条 prompt 才开始），刷新回来的真实
   额度可能缺失 nextResetTime" — written for reset completions generally
   (five-hour and week), with the fallback `completedAt + 5 h` for a five-hour
   reset. So the official client expects: right after a five-hour reset the
   row may come back refilled **without** `nextResetTime`; the client shows
   use + 5 h itself and yields to the server's value once the user sends a
   message.

3. GLMeter config comment [medium]: "额度窗口未激活（或重置后）时，自动发送
   最小请求以触发 5h 窗口统计并获取 nextResetTime" — same reading, encoded as
   a feature.

4. Independent anchor evidence [medium]: cc-switch
   `src-tauri/src/services/coding_plan.rs` (baseline CP19) — near the end of a
   Weekly Cycle the weekly reset can fall *before* the five-hour reset, which
   only makes sense if the two anchors are independent; a five-hour reset
   dragging the weekly anchor would break that observation.

5. The measured post-reset cases in hand (magpie #5349) are weekly resets; no
   live five-hour-reset capture exists in any source found, including every
   repo's fixtures (CodexBar tests, quorb, AgentDeck, yapcap — all synthetic or
   idle-state).

**Still to measure**: full `quota/limit` immediately after a five-hour reset
(weekly `nextResetTime` before/after; five-hour `nextResetTime` present or
absent), then after the next prompt.

---

## Q5. Peak Hours on public holidays and make-up workdays (调休)

**Verdict: not found. The official rule is stated purely as weekdays; no
official sentence mentions statutory holidays or 调休, and no measured report
from such a day was found. Treating a weekday holiday as peak (and a 调休
weekend as off-peak) is the literal reading of the official sentence, but it
is an inference from silence, not a statement.**

Evidence:

1. Official rule, refetched 2026-12-02 and unchanged:
   docs.bigmodel.cn coding-plan overview: "**非高峰时段内，模型调用按基础积分
   消耗的 50% 抵扣。**" and the NOTE "高峰时段：每周一至周五的 14:00～18:00
   （UTC+8）。" — no holiday clause in OV, FAQ, 用量说明 (usage-notes) or REV
   (all four refetched today and searched for 节假日/假日/调休: no hit).
   z.ai overview: "**Peak hours**: Monday to Friday, 14:00–18:00 Singapore
   Standard Time (UTC+8)." — likewise no holiday clause. [high for the
   wording]

2. Console tooltip (baseline CB-QUOTA, unchanged): "高峰期：周一至周五
   14:00～18:00 (UTC+8)" — no holiday clause. [high]

3. ZCode's own official docs describe a *different*, dynamically adjusted
   window set for reset-card granting and idle tasks ("此处的闲时时段与闲时任务
   的闲时范围不同，具体时段与阈值会动态调整，以端内显示为准", fetched
   2026-12-02) — evidence that Zhipu runs several server-side time policies
   side by side, none of which is documented down to holidays. [high for that
   sentence; it does not answer Q5]

4. Community aggregations checked today (cdnping.org quota explainer verified
   2026-10-17; aipromonow promo page; llmhours; ispeaktime; token-plan.cc) all
   repeat the weekday rule with no holiday exception. [low-medium]

5. Explicitly *not* GLM evidence: DeepSeek's official time-of-day API pricing
   excludes Chinese statutory holidays ("北京时间周一至周五（不含中国法定节假日）
   9:00-12:00、14:00-18:00 为高峰时段…法定节假日全天都按空闲时段计费",
   llmabacus.com article, read 2026-12-02). That is a different vendor and
   different hours; it shows the convention exists in the industry and is a
   plausible prior, nothing more.

6. No measured report found from 2026-10-01…08 (National Day), 2026-01-01, or
   any 调休 weekend. Searched: web (CN + EN, several phrasings of
   高峰/节假日/调休/国庆 + GLM/智谱/coding plan), GitHub issues, NodeSeek
   (reachable), linux.do (challenge-blocked, snippets only).

**Still to measure**: one `quota/limit` pair (or credit-usage delta) spanning
a weekday holiday 14:00–18:00 and one spanning a 调休 weekend workday, against
a known token spend — the credits charged decide it.

---

## Q6. Second reset while the previous one is still applying; propagation delay; double-use error

**Verdict: partial. Official clients serialize their own requests and treat
~2 s as the settle time; one live test shows `quota/limit` already refilled
immediately after the POST; the server's behavior for two `POST /use` within
seconds is unmeasured, and even the requestId idempotency contract is publicly
unproven.**

Evidence:

1. Client-side serialization [high, official code]: CN console `submitReset()`
   — `if(this.submitting||… )return;` plus one `pendingRequestId` generated
   once and reused "until the server answers" (cleared on failure, after the
   settle wait on success); z.ai console identical (`j.current` reused,
   `submitting` guard); ZCode keeps a shared per-scope+type manual-attempt
   record so a second entry cannot re-click: "第二次点击会携带新幂等键重复核销
   …跨窗口并发由服务端按机会核销兜底" (`useCodingPlanQuotaResetUi.ts`,
   current `main`) — the official client's stated assumption is that the
   server cannot spend one opportunity twice under concurrency. [high for the
   code and the comment]

2. Propagation delay [high for the official flow]: on success both consoles
   `await new Promise(e=>setTimeout(e,2e3))` and then refetch the reset list
   and the quota — the official expectation is that ~2 s is enough for the
   change to be visible. ZCode goes further: after `POST /use` succeeds it
   polls `GET …/reset/status` at 0/250/750/1500 ms
   (`USE_STATUS_RETRY_DELAYS_MS`) and only the server's `used_at` counts as
   confirmation; if none of the four polls shows it, it fails with
   `coding_plan_reset_status_not_confirmed`. Its comment adds:
   "手动 use 期间 status 轮询可能仍读到消费前快照" and "自动/运营重置可能在
   used_at 之后最多 60 秒才被轮询发现" and "entitlement 刷新几乎与完成同 tick".
   [high for the code/comments]

3. Measured immediate visibility [medium-high, one live case]: magpie #5349
   (2026-11-05, quoted under Q3) — the quota read taken right after the
   successful POST already showed 100 %→0 % and 69 %→0 %. iasiv5
   (2026-10-07, live): "用后立即重置对应窗口". sub2api PR #7713 forces a fresh
   quota probe immediately after a successful use and un-pauses the account on
   it — a production system betting on immediate propagation. [medium]

4. Double-use error text/code [not measured]: no source records what two
   `POST /use` within seconds return. The closest measured facts: a request
   naming an already-used/expired card → HTTP 400 `code=400` "指定的重置次数
   不可用，请刷新后重试" (XA, 2026-09-05) or HTTP 200 + `success:false`
   (iasiv5, 2026-10-07; MP); a missing `grantType` → the same "unavailable"
   message (OmniRoute #18839, 2026-11-03). On ZCode's own sibling endpoint
   `POST /api/v1/coding-plan/reset/opportunity`, the official client records
   that the backend answers a bare HTTP 429 (no envelope, no `next_try_at`)
   under "请求过快/发卡锁竞争" — evidence that at least one reset-family
   endpoint throttles collisions with a plain 429 rather than an envelope
   error. [medium — official comment describing observed backend behavior]

5. requestId idempotency is publicly unproven [medium]: JO/ai-taskbar SDD
   (2026-11-21): "não se sabe se a Z.AI responde sucesso a um `requestId`
   repetido — o app não afirma que nada foi gasto" — the most careful
   community client treats a repeated requestId after a lost response as
   *unconfirmed*, precisely because nobody has measured whether the server
   replays success or re-spends. evrenesat/zai-reset likewise: "Server-side
   deduplication of retried `requestId` values is unproven… the CLI therefore
   never retransmits an uncertain POST." GAR: "请求可能已发出但结果未知：绝不
   自动重试（可能烧掉第二张卡）" — community consensus is to fail closed.

**Still to measure**: two `POST /use` for the same record within a second
(second request expected to fail — record status/`code`/`msg`); a deliberate
replay of the *same* `requestId` after a success (does it 200 again, fail, or
re-spend?). The replay test is only safe once a sacrificial card is budgeted.

---

## Q7. Any official server timestamp usable for clock synchronisation?

**Verdict: not in the five endpoints asked. No captured payload of
`quota/limit`, `customer-package-reset/list`, `credit-usage/activity`,
`credit-usage/usage-detail` or `usage/model-usage` contains
`serverTime`/`server_time`/`timestamp`/`currentTime`/`now`, and the official
client's mapper types declare none. Two *other* endpoints in the same official
family do return a server clock, but they require ZCode-session auth, not the
plan API key.**

Evidence:

1. `quota/limit` captures — CB (z.ai Pro, 2026-09-15), pi-toolkit (bigmodel
   Max, "2026-09 实测"), ClaudeBar (2026-05), quartermaster (z.ai lite),
   gizmo #4 resolution (2026-09-09, own probe): every `data` carries only
   `level` and `limits[]{type,unit,number,usage,currentValue,remaining,
   percentage,nextResetTime,usageDetails[]}`. Official mapper types
   (`bigmodelUsageQuotaMapper.ts`, baseline CP2, re-confirmed in the current
   `main` provider fetched 2026-12-02) declare exactly those fields. The CN
   console's quota chunk (3808.05ee8adc.js, fetched 2026-12-02) likewise reads
   only `limits`/`version`/`level`. [high that nothing is *read*; medium for
   absolute absence — the official client's zod schemas strip unknown keys, so
   an undocumented extra field would not surface there]

2. Reset list capture (JO, measured 2026-11-21; XA capture 2026-09-05):
   `customerId, targetType, organizationId, projectId, lastFiveHourResetTime,
   lastWeekResetTime, fiveHourResets[], weekResets[]` — `last*ResetTime` are
   last-use records, not a server clock (both were `null` in JO's capture).

3. Server clocks that DO exist nearby [high for the fields, from official
   client code, current `main` fetched 2026-12-02]:
   - `GET /api/v1/mcp/usage` (ZCode API host, ZCode JWT + X-Bigmodel
     headers): `data.server_time` (Unix **seconds**, required),
     optional `next_refresh_at` — `zcodeMcpQuotaProvider.ts`:
     "该接口的 data 只有 server_time / next_refresh_at / level / total_usage".
   - `billing/balance` (z.ai Start Plan): `data.server_time` (Unix seconds) —
     `zaiStartPlanBilling.ts` / `bigmodelUsageQuotaProvider.ts`, with the
     comment "balance 的服务端时间与本响应的 effective_at 配对，不能用本机时钟
     覆盖".
   Neither accepts the bare Coding Plan API key path used by `quota/limit`;
   they cannot serve as a clock source for this app's monitoring calls.
   ZCode's own reset API returns `expire_at`/`used_at`/`next_try_at` (epoch
   ms) — timestamps of reset objects, not a "now".

4. Practical note: none of the captured error/envelope payloads shows a clock
   field either; the only standard cross-check left for the app is the HTTP
   `Date` response header (not measured in this research).

**Still to measure**: dump one raw `quota/limit` and `customer-package-reset/list`
response in full (no field filtering) and check for undocumented time fields;
read the `Date` header and compare it to `nextResetTime` of an active window
to estimate skew.

---

## Summary table

| Q | Verdict | Confidence |
|---|---|---|
| Q1 server refuses at full | Not found; the gate is client-side in both consoles; ZCode has no gate and no report of the server's answer | client-side gate: high; server behavior: not found |
| Q2 which record is spent | Omitting `recordId` = server spends the first card (1 live obs). Explicit `recordId` honored: assumed by all clients, never isolated. Console: earliest-expiry "优先"; ZCode docs: "最早获得的一张" | omission: medium; honoring: low-medium; selection rules: high |
| Q3 after weekly reset | Both windows refill immediately (1 live obs: 100→0, 69→0, cards 3→2). Five-hour row expected without `nextResetTime` until next prompt (official comment + GLMeter). Weekly anchor = moment of use per FAQ; whether `quota/limit` shows use+7d immediately: not captured | refill: medium-high; missing nextResetTime: medium; weekly anchor rule: high |
| Q4 after five-hour reset | Weekly anchor untouched: implied by "该额度", no contrary evidence, no capture. Five-hour `nextResetTime`: FAQ says cycle restarts at use; official client expects the row to lack it until the next prompt; unresolved by capture | weekly unchanged: medium; five-hour row: tension unresolved, medium |
| Q5 holidays / 调休 | Not found. Official text is weekday-only, no holiday clause anywhere (OV/FAQ/UN/REV/tooltips, all refetched 2026-12-02); no measurement from such a day. DeepSeek's holiday exclusion is a different vendor — analogy only | official wording: high; holiday answer: not found |
| Q6 second reset / delay / double-use | Clients serialize; ~2 s settle built into both consoles; ZCode expects status within ~1.5 s and says collisions on `/opportunity` are a bare HTTP 429. Two `POST /use` in seconds: not measured. requestId replay: publicly unproven, community fails closed | client flow: high; server double-use: not found; immediate visibility: medium-high |
| Q7 server timestamp | None in the five endpoints (all captures + official mappers). `server_time` exists on `/api/v1/mcp/usage` and `billing/balance` but needs ZCode/Start-Plan auth | absence in five endpoints: high (read) / medium (absolute) |

## Settled from ZCode's open-source client

Read in full on 2026-12-02 from `zai-org/ZCode` at `HEAD`: the state machine
`packages/ui/src/lib/codingPlanQuotaResetUi.ts`, the hook
`packages/ui/src/hooks/useCodingPlanQuotaResetUi.ts`, the coordinator
`codingPlanQuotaResetCoordinator.ts`, and the team's own review record
`docs/coding-plan-quota-reset-review.md` (2026-08-12). ZCode reaches the resets
through its own backend (`/api/v1/coding-plan/reset/{status,opportunity,use,history/read}`,
a ZCode login and a MaaS login, never the API key), so none of its endpoints is
this app's. What it settles is the platform's behaviour as the official client
knows it. [high: the official client's code and its team's record] The "still
to measure" notes under Q1 to Q7 stand as written that morning; this section
and the next are their outcome.

1. **A use can be redeemed while its confirmation is still missing.** The
   review record, its finding 2: a use the backend had redeemed, whose status
   was not confirmed 2.5 s later, was shown as 重置失败 by the client, and the
   poll a minute later found it completed ("后端已核销、仅 status 确认超时即走失败分支，
   60s 后轮询又会 completed"). The client confirms a use only by a new use time
   in the data: `applyCodingPlanQuotaResetStatus` keeps waiting while the
   status still reads the snapshot from before the click, and the hook gives up
   after four reads at 0, 250, 750 and 1500 ms
   (`coding_plan_reset_status_not_confirmed`). For this app: the answer of a
   request is not the outcome. The list and the allowance are, read against
   the values from before the request.
2. **The official client never sends a use twice on its own.** Before a manual
   use the hook refreshes the status and returns without using while the
   earlier attempt of that account and kind is unconfirmed. A failed attempt
   keeps its idempotency key on its entry (同一次失败重试必须复用的幂等键；成功对账后清空),
   so the owner's retry of a definite failure carries the same key; a new key
   is made only for a new attempt after a completed one. For `/opportunity`
   the coordinator reuses the key only after 2007, a network error or a
   timeout, and retries after five minutes. The design holds the stricter line
   (problem 8): a new `requestId` per user action, reused only after a definite
   failure, and nothing sent again after an unknown outcome.
3. **The platform spends the Reset that expires first when it chooses.** The
   record's residual-risk row takes it as given (MAAS 最早过期核销: two
   windows using at once with two opportunities, and whether both spend the
   earliest), and the console marks the same one 优先. A request that names
   the earliest asks for what the platform would take anyway. Whether the
   console's backend honors any other name is not shown, and the app never
   gives it another.
4. **A use at the end of a validity is refused, not spent.** The record, item
   10: between the local clock passing the expiry and the next status read, a
   click is refused by MAAS (2007). The algorithm spends no later than fifteen
   minutes before a Reset expires (section 10.13), so the app does not meet
   this refusal by design; a refusal it meets is a definite failure and ends in
   a refetch of the list.
5. **A Reset in hand can leave without the app.** The client names automatic
   and operational resets of the platform (自动/运营重置: completed with no
   local start), and its own backend cannot tell a manual use from an automatic
   one (the record, section 6). The app therefore never infers a use from its
   own intention: a count that falls with no request in flight is a reset by
   another hand, and the ledger records its remainder like any other.
6. **With more than one Reset of a kind in hand, the next use is allowed as
   soon as the previous one is confirmed.** A completed entry keeps the
   remaining opportunities, and the one gate
   (`hasUsableCodingPlanQuotaResetOpportunity`) lets the owner use the next; the
   second use is confirmed only by a use time different from the one before the
   click. For this app: two uses in a row are two user actions, each confirmed
   against the read before it.
7. **The reset endpoints are rate limited.** The record counts eleven bare 429s
   in one day against a 60 s poll with in-flight requests deduplicated per
   account, and the client treats a 429 as a stable error with a cooldown, not
   a transient one. The app reads the list no faster than once a minute and
   never retries a 429 at once.
8. **After a reset the percentage is the server's, and only the reset time is
   filled in by the client** (`resolveCodingPlanQuotaResetLimit`): the pool has
   no active window until the next prompt, and the client shows the moment of
   use plus five hours, or plus seven days, until the server gives a real
   window. This is the evidence of Q3 and Q4 read in its place; the app follows
   the data (rule 2 of the design).

What the source cannot settle, because no client holds it: the server's answer
at a full allowance (Q1), whether a named later-expiring record is honored (Q2),
the rows right after a reset (Q3, Q4), and the replay of a `requestId` (Q6).
Each is one the design never asks. The first and the fourth never send the
request, the second names the record the platform spends anyway, and the third
is read from the data when it happens.

## What remains to be measured, and when

Three readings need no Reset spent for them. They wait only for the next Reset
this account uses, by whatever hand (ticket #19; nothing depends on it):

1. The quota response and the reset list before a use, right after it, and
   after the first request that follows. They confirm the rows of Q3 and Q4
   (both reset times, the refill) and Q7's raw fields in one capture.
2. A credit delta across a weekday holiday from 14:00 to 18:00 (1 January 2027
   is a Friday), and across a make-up workday when the 2027 schedule names one
   (Q5).
3. The `Date` header against the phone's clock, which the self-check page
   reads at the app's first run (Q7).

Closed by design, so never measured: a use at 0 % used (Q1: the algorithm
never asks for a reset whose gain is zero), naming a later-expiring record (Q2:
the app names the one the platform spends anyway), two uses within a second and
the replay of a `requestId` (Q6: one request at a time, none sent again after
an unknown outcome). Each was on the list that morning. The design does not
exercise any of them, so the server's answer could only relax a rule that is
safe as it stands.

## Sources not reached

- **linux.do** — bot challenge on every direct fetch (known from the baseline);
  this run used only search-engine snippets of it and a mirror
  (feedbbs.com), none of which added GLM reset measurements.
- **Logged-in web console pages** (`/coding-plan/personal/usage`,
  `/coding-plan/personal/overview`, `z.ai/manage-apikey/subscription`) — need
  login; read only as public JavaScript bundles.
- **z.ai documentation pages behind docs.z.ai SPA routes** were fetched as
  `.md` where available; `docs.bigmodel.cn` served all four pages as markdown.
- No other planned source was unreachable. NodeSeek, GitHub (code, issues,
  PRs, discussions), raw.githubusercontent and static.bigmodel.cn were all
  reachable; the one transient failure (curl TLS revocation check on Windows
  schannel) was worked around with `--ssl-no-revoke`.

## Research artifacts

- Downloads were kept outside the repository under the user's Temp folder,
  one file per directory, and deleted once this report moved in. The sources
  are the console's JavaScript chunks, the bigmodel and z.ai documents, three
  ZCode sources on GitHub, and the reset implementations of the clients named
  in Q2 and Q6.
- Nothing was written under the repository's code, ZCode's repository, or any
  issue; no API was called; no key was used.
