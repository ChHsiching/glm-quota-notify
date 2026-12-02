# Research: GLM Coding Plan quota facts the glm-quota-notify UI can rely on

Date: research ran 2026-11-25 and resumed 2026-11-26 after two quota
interruptions (error 1308). The first draft (sections 1–9) was written
2026-11-25 22:08; what was gathered after it — the checkpoint, CP1–CP21 — was
written up and merged into those sections on 2026-11-26, so that each fact is
stated once, in the section it belongs to. Passages that come from the
checkpoint cite their CP number; its CP10 ("Corrections and additions to the
first draft") is applied in place as "Correction:" notes, which mark where the
checkpoint changed the first draft. Every claim carries a source key
(resolved in "Source keys") and a confidence tag: **high** = an official page,
official screenshot or the console's own code states it directly; **medium** =
an official source implies it, or at least two independent sources agree;
**low** = single community source or unresolved. [community] marks
non-official evidence.

Method: official docs read as markdown from docs.bigmodel.cn and docs.z.ai
(the Coding Plan overview page is stamped last-modified 2026-11-24T14:15Z);
the two public pricing pages rendered in a browser without logging in; the
official ZCode docs and their screenshots; the official plugin source and 25+
open-source clients on GitHub; and the public JavaScript bundles the official
web consoles ship, read to recover exact UI strings ("console bundle" below:
official wording, but undocumented behaviour). No GLM/Z.ai API was called and
no credential was used. Money values in section 7 are my arithmetic over
official inputs, not official figures.

## Source keys

- Official CN docs (prefix `https://docs.bigmodel.cn/cn/`): OV `coding-plan/overview`;
  FAQ `coding-plan/faq`; UN `coding-plan/usage-notes`; TEAM `coding-plan/team`;
  REV `coding-plan/notice/usage-revision`; TRANS `coding-plan/transition`;
  ERR `api/api-code`; PRICE `guide/start/pricing`; TERMS `terms/subscription-agreement`;
  RATE `api/rate-limit`; M54 `guide/models/glm-5.4`; PLUGIN `coding-plan/extension/usage-query-plugin`.
- Official pages, rendered 2026-11-25: PLAN `https://www.bigmodel.cn/glm-coding`;
  PLANTEAM `https://www.bigmodel.cn/glm-coding?plantype=team`; ZSUB `https://z.ai/subscribe`.
- Official z.ai docs (prefix `https://docs.z.ai/`): ZOV `devpack/overview`; ZFAQ
  `devpack/faq`; ZREV `devpack/notice/usage-revision`; ZPRICE `guides/overview/pricing`;
  ZERR `api-reference/api-code`; ZCAMP `devpack/credit-campaign-rules`.
- Official ZCode docs: ZCUSE `https://zcode.z.ai/cn/docs/usage-stats` (EN: `/en/docs/usage-stats`);
  ZCCFG `https://zcode.z.ai/cn/docs/configuration`. Screenshots (prefix
  `https://zcode.z.ai/content/docs/v2/screenshots/20261019-usage/`): SHOT1 `plan-cn.webp`;
  SHOT2 `plan-trend-model-cn.webp`; SHOT3 `plan-health-cn.webp`.
- Console bundles (prefix `https://static.bigmodel.cn/wd-paas-front/js/`): CB-APP
  `app.e8ac4003.js`; CB-QUOTA `3808.05ee8adc.js`; CB-RESET `9161.5884bbc3.js`;
  CB-USAGE `1361.4300d65f.js`; CB-PAGE `claude-usage.a1ee545c.js`. z.ai console:
  CB-ZAI `https://static.bigmodel.cn/z-ai-website/_next/static/chunks/045ln1m8nmhom.js`.
- PLUGIN-SRC `https://github.com/zai-org/zai-coding-plugins/blob/0446d0bb0bc537d97d3ab3664c4b8b9c4a0e1254/plugins/glm-plan-usage/skills/usage-query-skill/scripts/query-usage.mjs`
- GitHub (fetched 2026-11-25; `blob/<commit>/<path>` under `https://github.com/<repo>/`):
  OC openchamber/openchamber `9909e71b…` `packages/web/server/lib/quota/providers/zhipuai-coding-plan.ts`;
  OCU same repo `…/quota/utils/transformers.ts`; OCR same repo `…/providers/zai.ts`;
  OC-DOC same repo `…/quota/DOCUMENTATION.md`. CB getagentseal/codeburn recorded
  response `https://github.com/getagentseal/codeburn/pull/1347#issuecomment-5688939135`.
  ZC1 ZCodium-project/ZCodium `docs/bigmodel-coding-plan-usage-quota.md`; ZC2 same repo
  `docs/coding-plan-quota-remaining-api.md`. DL deluo/glm-quota-line `50e2dc17…`
  `src/core/quota/parse.js`; DLT same `test/integration.test.js`; DLC same `src/shared/constants.js`.
  JK-T jeongsk/glm-coding-plan-statusline `77a483d3…` `src/types.ts`; JK-S same `src/statusline.ts`.
  WJ wangjs-jacky/glm-coding-plan-statusline `97b568c8…` `src/api.js`; WJ-R same
  `reference/project-structure.md`. DK Darkycl/claude-code-glm-statusline `73b3ce06…`
  `src/statusline.mjs`. JU jukanntenn/glm-plan-usage `5b780a92…` `specs/api.md`.
  IH imhcode/glm-prox-monitor `0d5917aa…` `src-tauri/src/providers/zai.rs`. WK
  wangkezhong12/glmcpTool `94249610…` `glm-status.mjs`. GLMETER crazykun/GLMeter `README.md`.
  GRC crazykun/glm-reset-card `774fdbec…` `scripts/glm_reset_card.sh`. GAR
  ZhenyuZhang123/glm-auto-reset-card `fb923fa0…` `glm_auto_reset_card.py`. MP
  2solarmax/maxpool `src/zai-reset-cards.js`. XA XSIJIE975/ai-usage-tracker
  `docs/adr/0014-glm-reset-cards.md`. NM NookMux/NookMux `internal/domain/billing/plan_quota/plan_quota_glm.go`.
  JO justoeu/ai-taskbar `docs/SDD-zai-quota-reset.md`. TB tingly-dev/tingly-box
  `.design/provider-rewards.md`. KG KiwiGaze/glm-for-copilot `src/consts.ts`. QU
  PocketShell-io/quse `quse/zai_quota.py`. OU janekbaraniewski/openusage
  `docs/site/docs/providers/zai.md` (Correction, CP10: the first draft cited
  `https://openusage.sh/docs/providers/zai/`). NL nolynn/glm-codingplan-monitor
  `README.md`. SW sekiwhat/codexpp-glm-coding-quota `README.md`.
- Community pages: WO `https://wokey.ai/glm-coding-plan-limits?lang=zh`; MM
  `https://merchmindai.net/blog/zh/post/ai-coding-zhipu-openai-deepseek-v4-flash-july-2026`;
  AP `https://www.aipromonow.com/promos/zhipu-glm-coding-plan-paid-users-3-reset-cards-oct2026`;
  CR `https://codexreset.today/glm-reset-window/`.
- Keys added by the checkpoint: **ZC** the official ZCode client source,
  `https://github.com/zai-org/ZCode` (public, Apache-2.0, 8,920 stars, pushed
  2026-11-23); paths cited as ZC are under that repo, fetched 2026-11-26. BP
  `https://docs.bigmodel.cn/cn/coding-plan/credits-pack` ("加油包使用说明") and
  BPT `https://docs.bigmodel.cn/cn/terms/credits-pack` ("加油包使用协议", "最新
  版本生效日期：2026 年 11 月 2 日") — official pages absent from `llms.txt` but
  linked from the console code. ZCUSE-EN denotes the EN page of ZCUSE
  (`/en/docs/usage-stats`).
- Console chunks the checkpoint cites by file name (same prefix
  `https://static.bigmodel.cn/wd-paas-front/js/`; the short keys were assigned in
  the 2026-11-26 merge): CB-ENT `glm-coding-ent-usage-stats.020d7435.js` (team
  usage page); CB-BOOST `4234.2982d23b.js` (`BoostPackCard`, `UsageLimitCard`);
  CB-TRIAL `6051.2a14b35a.js` (trial-card wording); CB-SUBOV
  `subscribe-overview.3d7ff357.js` (the "套餐概览 / 我的套餐" page); CB-BUY
  `boost-pack.0e256b3f.js` (top-up dialog, plan states, notices).

---

## 1. Plan lineup and prices

### bigmodel.cn personal plan (credit plan, on sale since 2026-07-30)

| Tier (official name) | Sales-page tagline | List ¥/mo 连续包月 | 连续包季 8折 ¥/mo | 连续包年 7折 ¥/mo | 5-hour credits | Weekly credits |
|---|---|---|---|---|---|---|
| Lite 套餐 | 日常使用 | 118 | 94.4 | 82.6 | 2,000 | 10,000 |
| Pro 套餐 | 最受欢迎 · 高频使用 | 538 | 430.4 | 376.6 | 12,000 | 60,000 |
| Max 套餐 | 深度使用 | 1,078 | 862.4 | 754.6 | 28,000 | 140,000 |

- Credits per tier: "5 小时积分 / 每周积分" table [OV][high]. Prices: rendered
  from PLAN; the page opens on 连续包季 and shows the list price struck through
  [PLAN][high]. Cross-checked by WO ("价格为官网连续包月价（2026-11-14 核对），
  季付八折、年付七折") and MM [community][high].
- The docs print no prices; REV defers: "新版套餐的具体档位、价格、积分额度及
  抵扣规则，请以套餐订阅页及用量说明…为准" [REV][high].
- Tier differences, verbatim from the sales page — Lite: "每周 10,000 积分",
  "逐步开放最新旗舰模型及功能", "支持 ZCode、Claude Code 等 20+ 编程工具"; Pro:
  "6倍 Lite 用量额度", "Lite 全部权益", "优先体验最新旗舰模型及功能", "覆盖多款
  精选 MCP 工具", "更快生成速度"; Max: "14倍 Lite 用量额度", "Pro 全部权益",
  "首发接入最新旗舰模型及功能", "高峰期专属资源优先保障" [PLAN][high].
- No model or MCP difference between tiers: "所有套餐均支持 GLM-5.4、GLM-5.3、
  GLM-5.3-Flash" and "模型与 MCP 共享套餐调用额度" [OV][FAQ][high]. Other
  differences: concurrency "基本原则 Max > Pro > Lite", recommended concurrent
  projects Lite 1 / Pro 1–2 / Max 2+ [UN][RATE][high].
- Legacy V2 (prompt-count plan) for retained users only: Lite 49 / 44.1 / 39.2,
  Pro 149 / 134.1 / 119.2, Max 469 / 422.1 / 375.2 (包月 / 包季 9 折 / 包年 8 折),
  quotas "最多约 80 / 400", "400 / 2000", "1600 / 8000 次 prompts" [REV][high].
- Team, per seat: 标准席位 ¥598/月 ("年付9折 折后价低至 ¥538.2/月"), 15,000 /
  66,000 credits; 高级席位 ¥1,198/月 ("¥1078.2/月"), 35,000 / 155,000 [PLANTEAM][TEAM][high].
- Trial card: "每张体验卡包含 2,000 积分…积分用完后本次体验结束" [FAQ][high].
- Promotions: the period discounts above are standing. Referral "「邀好友，拼好模」，
  最高 20% 赠金，上不封顶！" pays account bonus (赠金), not a price cut [PLAN][high].
  A z.ai "9 折" promo ($16.2 / $64.8 / $144) reported for Aug 2026 is not on
  today's page [community][low].

### Trial-card wording on the CN console (CP15) [high for the strings]

Chunk `https://static.bigmodel.cn/wd-paas-front/js/6051.2a14b35a.js`:
- "领取 7 天免费体验卡"; "您已领取 7 天体验卡"; "控制台 - Coding Plan - 个人套餐
  即可查看使用"; "仅限从未订阅过 GLM Coding Plan 的用户领取，每位用户限领一次";
  "领取后权益立即生效，有效期至领取日后第 7 天，未使用积分到期自动失效";
  "每张体验卡包含 2000 体验积分"; "体验积分仅可用于 GLM Coding Plan 支持的工具和
  模型，不可用于标准 API 调用，也不支持提现、转赠或兑换".
- Referral grants: "好友赠送的体验卡已被领完，您可前往套餐活动页购买"; "好友已达
  当月邀请发放额度上限".
- A paid trial card "优享体验卡": "本体验卡为一次性购买，不支持自动续费及重复
  购买"; "若在免费体验卡有效期内购买，优享体验卡将于免费体验卡失效后自动生效";
  "若在优享体验卡生效期间购买正式套餐，优享体验卡将立即失效".

### z.ai (global)

- Monthly $18 / $80 / $168; "Quarterly · 20% off" = $14.4 / $64 / $134.4 per month;
  "Yearly · 30% off" = $12.6 / $56 / $117.6 per month [ZSUB][high].
- Credits are identical to CN: 2,000 / 10,000; 12,000 / 60,000; 28,000 / 140,000
  [ZOV][high]. Taglines "Daily use", "Popular" + "Frequent use", "Max Usage" +
  "Power use"; Max "Dedicated resources during peak times"; Lite "Default data
  privacy" [ZSUB][high]. Team: Standard Seat $88 per seat/month ("Save 10%
  annually · From $79.2/month"), Premium Seat $188 ("From $169.2/month") [ZSUB][high].
- Invitee: "10% instant discount" on the first subscription order [ZCAMP][high].
- CN list price is 6.4–6.7 CNY per USD of the z.ai price (computed).

### Mainstream tier

Both sales pages badge Pro: "最受欢迎" [PLAN], "Popular" [ZSUB] — vendor
positioning, not sales data [high for the badge]. No public sales-share
evidence was found. Community guidance: "Lite 一个窗口用 GLM-5.3 只有约 610 万
token（高峰），主力用 GLM-5.3 的话至少要 Pro" [WO][community][low].

### Official price data model behind the CN sales page (rendered 2026-11-26) (CP21) [high]

The page `https://www.bigmodel.cn/glm-coding` is a Vue app; its
`PersonalPackageSection` component holds one record per product. Read from the
live page (not logged in):

| Tier | Period (`unit`, `monthStep`) | `productId` | `salePrice` ¥/月 | `originalPrice` ¥/月 | `renewAmount` ¥ per period |
|---|---|---|---|---|---|
| Lite | month, 1 | product-a490e5 | 118 | 118 | 118 |
| Pro | month, 1 | product-92f659 | 538 | 538 | 538 |
| Max | month, 1 | product-5b41f6 | 1078 | 1078 | 1078 |
| Lite | quarter, 3 | product-e90ff2 | 94.4 | 118 | 283.2 |
| Pro | quarter, 3 | product-f176ba | 430.4 | 538 | 1,291.2 |
| Max | quarter, 3 | product-6a48ac | 862.4 | 1078 | 2,587.2 |
| Lite | year, 12 | product-86305b | 82.6 | 118 | 991.2 |
| Pro | year, 12 | product-6b9bb7 | 376.6 | 538 | 4,519.2 |
| Max | year, 12 | product-c51c35 | 754.6 | 1078 | 9,055.2 |

- `renewAmount` equals `salePrice × monthStep` for every product and equals
  `activePrice`. On this page's model the discounted price is also the renewal
  charge, so the 8折 / 7折 are standing prices of the continuous quarterly and
  yearly plans, not first-period-only offers. (CP16's "首季优惠 / 首年优惠" tags are
  labels; the `useInitialPrice` path exists in the console but no evidence shows
  it applying to these products.)
- Each record also carries `version: "V3"`, `type` (`lite` / `pro` / `max`),
  `desc` ("日常使用" / "高频使用" / "深度使用"), `titleByOverview` ("每周 10,000 积分"
  / "6倍 Lite 用量额度 + Lite 全部权益" / "14倍 Lite 用量额度 + Pro 全部权益"),
  `fiveHoursLimit` (2000 / 12000 / 28000), `weeklyLimit` (10000 / 60000 /
  140000), `limitUnit: "积分"`, Pro `badge: "最受欢迎"`. Component flags:
  `personalPlanVersion: "V3"`, `isOldUser`, `hasWaitlisted`, and
  `hasHzSubsidyDiscount` (a regional subsidy flag; see below).
- Tooltips on the same page, verbatim:
  - Lite: "最高可抵扣 GLM-5.4 约 1.45 亿 Tokens GLM-5.3-Flash限时双倍 约 5.84 亿
    Tokens 详情请见 用量说明"; Pro: "…约 8.73 亿 Tokens … 约 35.1 亿 Tokens"; Max:
    "…约 20.37 亿 Tokens … 约 81.9 亿 Tokens" (weekly credits, all off-peak; close
    to the doc table's upper bounds 1.46 / 8.70 / 20.28 and 5.84 / 35.10 / 81.90).
  - Tools: "支持的编程工具：ZCode、Claude Code、OpenCode、CodeBuddy、TRAE、Qoder、
    Cline、Kilo Code、Roo Code、Crush、Cursor 等".
  - Referral: "1、好友通过您的专属链接完成【有效订阅】，您可获得高达20%的奖励。其中
    包括：每单10%的基础赠金，以及每邀请满30人，额外获得此30单实付总额10%的奖励。
    2、【有效订阅】：好友通过邀请链接登录或注册，在72小时内首次完成套餐订阅。 3、
    若同一好友点击了多个邀请链接登录，则奖励将归属于最后一位成功邀请的推广人。"
  - The billing-tab tooltips contain only the tab labels — no renewal fine print.
- Hidden dialogs in the page markup: "套餐权益变更说明", "暂不订阅 / 已知悉，继续
  订阅", "无法订阅升级", "预约开售通知 … 套餐恢复售卖时，我们将通过短信/邮件
  第一时间通知您。" (the plan has been sold out at times).

### Console subscription card: billing cycles, first period, renewal price labels (CP16) [high for the code]

Source: chunk `https://static.bigmodel.cn/wd-paas-front/js/subscribe-overview.3d7ff357.js`
(the "套餐概览 / 我的套餐" page). Subscription record fields read by the card:
`autoRenew` (1 = on), `inCurrentPeriod`, `purchaseTime`, `currentRenewTime`,
`nextRenewTime`, `valid`, `billingCycle`, `useInitialPrice`, `standardPrice`,
`version` ("V2" recognised), `productId`, `paymentChannel`.

```js
inCurrentPeriod(){
  if("boolean"===typeof this.dataSource.inCurrentPeriod)return this.dataSource.inCurrentPeriod;
  const t=S()(this.dataSource.purchaseTime).add(1,"month").format("YYYY-MM-DD HH:mm:ss");
  return!S()().isAfter(S()(t),"second")
}
```

```js
extraInfo(){
  const t=this.dataSource.billingCycle;
  switch(t){
    case"annually":return{tag:"首年优惠",nameSuffix:"包年计划"};
    case"quarterly":return{tag:"首季优惠",nameSuffix:"包季计划"};
    default:return{tag:"首月优惠",nameSuffix:"包月计划"}
  }
},
priceText(){
  if(this.dataSource.useInitialPrice){
    const t=this.dataSource.billingCycle;
    switch(t){
      case"annually":return`第二年开始￥${this.dataSource.standardPrice||this.dataSource.data.originalPrice}/年`;
      case"quarterly":return`第二季度开始￥${this.dataSource.standardPrice||this.dataSource.data.originalPrice}/季`;
      default:return`次月开始￥${this.dataSource.standardPrice||this.dataSource.data.originalPrice}/月`
    }
  }
  return""
}
```

- `billingCycle` values are `monthly` (the default branch), `quarterly`,
  `annually`; the card names the plans "包月计划" / "包季计划" / "包年计划" and tags
  them "首月优惠" / "首季优惠" / "首年优惠" unconditionally.
- The first period ("当前周期") is defined as one month from `purchaseTime`
  unless the server supplies `inCurrentPeriod`. This is the only official
  statement of a month length found: the console treats a billing month as one
  calendar month added to the purchase time (`add(1,"month")`).
- When the server sets `useInitialPrice`, the card also shows "次月开始￥X/月",
  "第二季度开始￥X/季" or "第二年开始￥X/年" at `standardPrice`, i.e. an
  introductory price for the first period and a standard price afterwards. The
  code cannot tell whether today's "连续包季 8折 / 连续包年 7折" offers are such
  introductory prices or standing discounts — recorded as unresolved (see the
  final list).
- Renewal text: in the first period `"{date}自动续费"` or `"有效期至{date}"`;
  later `"{date}开始生效，{date}自动续费"`. Dates print as "MM月DD日" in the
  current year, else "YYYY年MM月DD日". Signing status: "支付宝/微信的签约结果
  信息非实时回传（约需1-5分钟左右）".

The question CP16 left open — introductory prices or standing discounts — is
settled by CP21 above: on the sales page's data model the discounted price is
also the renewal charge.

### Plan purchase model visible in official client code (CP8) [high for the code]

`packages/services/src/coding-plan-subscription/bigmodelCodingPlanSubscriptionProvider.ts`,
`packages/shared/src/coding-plan-subscription.ts`:
- Endpoints: `GET {host}/api/biz/product/info?productId=…`; a batch preview;
  `POST /pay/create-sign` `{ bizId, payType: "ALI", invitationCode, renew,
  isDelay, effectiveTime }`; `GET {host}/api/biz/pay/check?bizId=…`. The preview
  request carries `invitationCode` and `salesChannel`.
- Product enums: `tier` `LITE | PRO | MAX`; `subscribeMode` `CONTINUOUS |
  ONE_TIME`; `subscribePeriod` `MONTHLY | QUARTERLY | YEARLY`; `priceUnit`
  `month | quarter | year`; `priceCurrency === "CNY"`.
- `CodingPlanProductInfo`: `productId, productName, productBigTitle,
  productSmallTitle, productIntroduction, buyLimit, salePrice, productStatus,
  stock, saleCount, userAllowBuyNum, isAllowBuy, productEquityList[]`.
- Payment preview splits the amount into `cashAmount`, `giveAmount`,
  `thirdPartyAmount` (cash, bonus, third-party) with `refundAmount` and
  `residualAmount` — the same deduction order as FAQ. `CodingPlanCampaignDiscountDetail`:
  `campaignName, campaignDiscountAmount, rewardMode, rewardAmount, rewardDetail,
  applyScene`. A `codingPlanBillingDiscount` config can be delivered from
  `/api/v1/client/configs` and shown on the quota banner's upgrade button.
- "连续包月 / 包季 / 包年" are auto-renewal agreements (签约, `agreementNo`,
  `signType`), matching the sales-page wording.

### 加油包: a paid top-up that changes the exhaustion story (CP12) [high]

Official pages, absent from `llms.txt` but linked from the console code: keys
BP and BPT ("Source keys"). Console component: chunk
`https://static.bigmodel.cn/wd-paas-front/js/4234.2982d23b.js` (`BoostPackCard`,
key CB-BOOST).

- Definition: "加油包是 GLM Coding Plan 个人套餐的额外用量补充产品。当套餐的
  5 小时额度或周额度耗尽、但您暂时不需要升级套餐时，可通过购买加油包获得额外
  额度" [BP].
- Use: "**自动抵扣：** 套餐处于生效状态、且 5 小时额度或周额度耗尽后，系统将
  自动使用加油包额度继续提供服务，无需手动开启。" "**扣减顺序：** 套餐内额度优先
  于加油包消耗；同时持有多个加油包时，优先扣减先到期的加油包。" "**额度不足：**
  若某次请求超出当前加油包剩余额度，还有其他有效加油包时自动继续扣减；没有时，
  超出部分自动豁免，不额外扣费。" [BP] So "exhausted" is only terminal when no
  pack is left; the last overrunning request is not cut off.
- Sizes: "10k 积分加油包" 10,000 积分; "30k 积分加油包" 30,000 积分; "70k 积分
  加油包" 70,000 积分 [BP]. Prices: "加油包的规格、额度、消耗比例及价格以购买时
  页面展示为准" [BPT] — not published in docs.
- Validity: "**付费加油包有效期为 2 个月，自购买之日起算，到期后未使用的额度自动
  作废**。套餐有效期与加油包有效期独立计算。" [BPT]
- Purchase: "购买入口：控制台 用量统计页 的「加油包」卡片"; "每个自然月内，每个
  账号最多可购买 3 个加油包（不区分规格），限购次数于每月 1 日 00:00 重置";
  "加油包为一次性购买产品，不支持自动续费。团队套餐暂不支持购买加油包（可使用
  超额按量付费）" [BP]. Payment order "赠金 > 现金 > 第三方支付" [BP].
- Metering: "加油包额度与套餐额度使用相同的 积分抵扣计算方式，非高峰时段同样
  享受 50% 抵扣优惠" [BP]. "使用加油包时，V1/V2 用户与 V3 用户均以积分为消耗
  单位" [BP] — confirms V3 as the credit plan.
- No effect on the cycle: "购买加油包会计入套餐的额度重置吗？…不会。加油包是套餐
  限额外的额外用量，不影响套餐本身的额度上限与重置周期。" [BP]
- Official contrast with the Reset Card, verbatim: "加油包是套餐限额以外的补充用量，
  每次触发限额都会自动使用加油包内额度，限额解除（窗口自然重置或使用重置卡）后
  继续抵扣套餐内的额度。重置卡把当前周期的已用额度清零/重置，相当于"这个周期
  重新来一次"，窗口随之变动。" [BP]
- Plan state: "套餐过期或账号受限期间，加油包予以保留但暂不可用（到期时间不变）" [BP].
- Refund: only "有效期内且完全未使用的加油包", per order; "已使用（含部分使用）
  的加油包，不支持退款" [BP].
- Console card strings (chunk 4234): title "加油包", "{n}个未使用", tooltip "套餐
  额度（5小时/周）耗尽后，将自动使用加油包额度。默认优先使用即将过期的加油包。
  详情查看 加油包使用规则", buttons "已购记录" / "立即购买" (compact "记录" /
  "购买"), figure "{n}% 已使用", counter "积分 {used}/{total}", footer "到期时间：
  {YYYY-MM-DD HH:mm}", empty state "0个 可使用" + "套餐周/5小时额度耗尽后，将自动
  使用加油包积分。"; records mark the pack in use as "正在使用" [BP].
- Console endpoints (relative to the console API base `/api`):
  `GET /biz/boosterPack/products`, `GET /biz/boosterPack/usage/remaining`,
  `GET /biz/boosterPack/orders?tab=`, `POST /biz/boosterPack/preview`,
  `POST /biz/boosterPack/create-order`, `POST /pay/user/boosterPack/refund`.
  Remaining-summary fields read by the card: `unusedPackCount`, `remainingPercent`,
  `totalMagnitude`, `totalBalance`, `nearestExpireTime`. [high for the code]
- The card is offered when the account is subscribed and not on a trial card
  (`canPurchase = !isInMiniProgram && isSubscribed && !isTrial`).
- Consequence for this app: the "exhausted" state must allow for pack credits the
  quota endpoint does not report; a user holding packs keeps working past 100 %.
  Whether `quota/limit` reflects pack usage is not stated (see could-not-verify).

Console strings for the purchase dialog and the records list (CP17, chunk
`boost-pack.0e256b3f.js`, key CB-BUY) [high for the strings]:
- Top-up purchase dialog: "购买加油包", "总额度：", "每次请求消耗的 Token 将按对应
  比例自动折算为积分，具体折算比例及规则请参阅 用量说明", "有效期：", "加油包数量",
  "本月还可购买 {n} 个", "产品名称", "赠金抵扣", "现金抵扣", "实付金额", "确认购买",
  "本月购买数量已达上限", "每月最多可购买 {n} 个加油包，您本月的购买次数已用完，次月
  零点起可再次购买。", "额度生效：支付成功后，加油包点数即时到账并计入账户结余。",
  "退款规则：有效期内，未使用的订单可退款，一经使用概不退款。" Records ("我的加油
  包", "过去 90 天"): "优先使用先过期的加油包", statuses "使用中", "已用尽", "已过期",
  "已退款", "生效中", "已失效".

## 2. Metering semantics in official wording

- Credit unit: 积分 since 2026-07-30 ("新版套餐采用以 Token 消耗为基础的积分制"
  [REV]); z.ai says "Credits" ("Usage Credit Allowance", "5-Hour Credits",
  "Weekly Credits" [ZOV]). Before that the unit was prompts ("一次 prompt 指一次
  提问，每次 prompt 预计可调用模型 15-30 次" [REV]). 额度 is the generic word
  for allowance ("当前的额度消耗情况与剩余额度" [FAQ]). [high]
- Both limits apply together: "套餐同时设有每 5 小时和每周额度上限" [OV]; FAQ
  phrase "每 5 小时限额 + 每周限额" [FAQ][high].
- Five-Hour Window: "5 小时积分：采用动态刷新机制，积分额度在请求消耗 5 小时后
  刷新重置。" [OV][high]; z.ai "Dynamically refreshed; credit quota resets 5
  hours after consumption." [ZOV][high]. Start: official text implies the first
  consumption; community: "新窗口未被使用时 API 不计算 `nextResetTime`" [GLMETER]
  and "5h 窗口起点由每轮首个请求锚定" [NL] [medium]. Fixed vs sliding: the API
  returns one `nextResetTime` per limit and the exhaustion error names one reset
  instant, which fits a fixed window [medium — inference]; the docs do not say
  whether mid-window usage extends it.
- Idle window, settled after the first draft: ZCode's own code confirms that a
  new window opens with the next prompt and that `nextResetTime` can be missing
  (CP7, quoted in section 6); captures of an unused five-hour row without
  `nextResetTime` are in section 5 (CP18, CP20).
- Weekly Cycle: "周积分：自套餐下单时起，以 7 天为一个周期刷新。" [OV][high];
  "This quota starts counting from the time you place your order, and the quota
  is refreshed and reset on a 7-day cycle." [ZFAQ][high]. Not a calendar week.
  "续费不会触发积分额度重置，原有积分刷新周期保持不变" [OV][high]. A reset card
  re-anchors it: "使用重置卡后，会同时刷新该额度的重置周期，即从使用时刻起重新
  计算下一个重置时间点。" [FAQ][high].
- Per account, not per key: "GLM Coding Plan 订阅以单一账号为单位" [TERMS
  七.3]; team "套餐用量是按照席位单独限制的" [TEAM][high].
- Rollover: no sentence covers the subscription. Only single-purchase packs are
  explicit: "未使用额度于套餐有效期届满后自动失效，不结转、不折算、不退还、不折现。"
  [TERMS 5.3][high]. "刷新重置" reads as restore-to-cap, not accumulate [medium].
- Exhaustion never bills the balance: "当套餐额度耗尽后，需要等待下一个 5 小时周期
  恢复额度，系统不会继续消耗您的其他资源包/账户余额。" [OV][high].
- Formula: "模型消耗积分数=（输入 Token × Input 抵扣系数 + 缓存命中 Token × Cached
  Input 抵扣系数 + 输出 Token × Output 抵扣系数） / 10000"; "MCP 消耗积分数=调用
  次数 × Output 抵扣系数" [OV][high]. Coefficients (input / cached / output):
  GLM-5.4 4.6 / 1.1 / 16; GLM-5.3 6.9 / 1.7 / 24; GLM-5.3-Flash（含视觉理解 MCP）
  1.15 / 0.28 / 4 (was 2.3 / 0.56 / 8); 联网搜索, 网页读取, 开源仓库 MCP 1.2 per
  call [OV][high].
- Weekly credits are exactly 5× the five-hour credits on every tier (computed),
  so a Weekly Cycle holds at most five full Five-Hour Windows.
- Plan versions: the console shows "历史版本 V1" / "历史版本 V2" for old plans
  [REV][high]; console code detects the credit plan as `version === "V3"`
  [CB-QUOTA][high].
- V3 as the credit plan is confirmed by a second official page, BP (quoted
  under 加油包, CP12, in section 1).
- History notice embedded in the console: "…月12日，我们发布上线了新版套餐，新版
  套餐下调了套餐 5 小时用量限额、并增加了周限额。老套餐已正式停售。" "老用户定义：
  在 2月12日 前订阅过套餐、且套餐到期时间晚于 2025年12月12日。" "为提示老用户套餐
  版本变更，我们已于 2月16日 增加了弹窗说明提醒。" So the weekly limit arrived on
  2026-02-12 together with a lower five-hour limit.
  (Console chunk `boost-pack.0e256b3f.js`, CB-BUY [high for the strings]; moved
  here from CP17. cc-switch: plans subscribed before 2026-02-12 return a single
  `TOKENS_LIMIT` row — CP19, section 5.)

## 3. Peak Hours

- Official name: 高峰时段 (period); rule: "非高峰时段内，模型调用按基础积分消耗的
  50% 抵扣。" and "高峰时段：每周一至周五的 14:00～18:00 （UTC+8）。" [OV][high].
  Console tooltip: "低峰期福利 / 旗舰模型在非高峰时段，享受0.5倍积分消耗。详见
  用量说明 / 高峰期：周一至周五 14:00～18:00 (UTC+8)" [CB-QUOTA][high]. The
  console calls the benefit 低峰期, the docs 非高峰时段.
- What doubles: the credit deduction of model calls (peak 1×, off-peak 0.5×).
  Token speed is not throttled by this rule; instead "套餐用户在低峰期将享有更高的
  并发权益（动态提升）" [UN][high]. MCP calls off-peak: not stated (see list).
- 加油包 credits are metered like plan credits and get the same off-peak 50 %
  (CP12, section 1).
- z.ai: "Peak hours: Monday to Friday, 14:00–18:00 Singapore Standard Time
  (UTC+8)." [ZOV][high]. Same clock offset as Beijing.
- Weekends are off-peak all day: "周末全天将按非高峰时段抵扣额度" [REV][high].
- Priority, not discount: "现阶段每天下午为用量高峰期，高峰期间优先保障Max、Pro
  用户的Decode速度" [CB-RESET][high].
- History: legacy V2 used per-model multipliers — GLM-5.4 "非高峰期 0.67 倍，高峰期
  2 倍"; GLM-5.3 "非高峰期 1 倍，高峰期 3 倍"; GLM-5.3-Flash "非高峰期 ~~0.4~~ 0.2
  倍，高峰期 ~~1.2~~ 0.6 倍" [REV][high] (a 3× ratio then, 2× now).
- Recent change: "限时活动：11 月 24 日至 12 月 24 日，调用 GLM-5.3-Flash 所产生的
  消耗全部按原抵扣系数的 50% 结算，即可用额度为原来的 2 倍。" [OV][high]; console
  banner strings "限时 2 倍用量", "限时双倍", "11月24日至12月24日" [CB-RESET][high].
- Flash after 2026-12-24 (CP10): WO (checked 2026-11-14) lists 2.3 / 0.56 / 8 as
  the coefficients before the promotion, so the struck-through values are what
  "原抵扣系数" refers to and apply again afterwards [medium].
- GLM-5.4: "有周限额用户使用 GLM-5.4 时，模型可用额度提升至 GLM-5.3 的 1.5 倍"
  [M54] — the same credits buy 1.5× tokens; the caps are unchanged [high].

### ZCode idle-time tasks (闲时任务): an official off-peak benefit (CP9) [high]

`docs/off-peak-task/decisions.md` (official decision record):
- "闲时任务在窗口内执行时使用一个用户不可见的专属 provider（idle plan）" on a
  free pool ("免费池"), "仅限 coding plan 用户使用"; UI name "闲时任务" |
  "Idle-time task"; status text "等待闲时算力执行".
- Server-side low-peak windows: "默认 00:00-08:00 + 12:00-14:00，Asia/Shanghai，
  支持跨午夜" (D26, 2026-07-14). The client "不判断高峰/低峰、不存窗口表" (D21).
  A ticket is `ready` for 5 minutes and `active` for at most 3 hours.
- Error strings: "闲时任务额度已用完，请稍后再试。" | "Free tier limit reached. Try
  again later."; "Free tier limit reached".
- 2026-07-09 note: "现有 coding plan 是配额制（`GET /api/monitor/usage/quota/limit`，
  百分比），客户端没有任何 ¥ 余额 API".
- A toast guiding from a 429 / exhausted quota to idle-time tasks was designed
  and then dropped for v1 (D30-4).

## 4. Official usage pages

- URLs: personal `https://www.bigmodel.cn/coding-plan/personal/usage` ("用量统计");
  plan overview `https://www.bigmodel.cn/coding-plan/personal/overview` ("套餐概览");
  team `https://www.bigmodel.cn/coding-plan/team/usage-stats` [OV][UN][TEAM][high].
  z.ai: `https://z.ai/manage-apikey/subscription` [ZFAQ] and
  `https://z.ai/manage-apikey/coding-plan/personal/usage` [JO][medium]. All need
  login, so the page was not viewed directly; the items below come from official
  screenshots, ZCode docs and the console bundle.
- Header: "最近刷新时间：" + refresh icon (web) [CB-PAGE]; ZCode shows
  "最近刷新时间：2026/10/19 17:09" [SHOT1][high].
- Quota cards, ZCode (official screenshot): "5 小时剩余" "99%  10月19日 19:33"
  (blue bar), "每周剩余" "99%  10月22日 09:59" (green), "ZCode MCP" "100%
  10月20日 00:00" (orange); "只显示当前套餐提供的额度项" [SHOT1][ZCUSE][high].
  Cards show remaining percent plus an absolute reset time "M月D日 HH:mm".
  Correction (CP4): on ZCode's Usage Remaining panel the reset time is adaptive —
  `HH:mm` when the reset is today, otherwise month and day only — and nothing is
  shown when `nextResetTime` is missing; "M月D日 HH:mm" is the format of the
  Usage stats settings page.
- Quota cards, web console: titles "5小时额度" (reset time "HH:mm") and "周额度"
  (reset time "YYYY-MM-DD HH:mm") with `unit_text:"积分"` and `showLimitCount:!0`;
  legacy rows "MCP每月额度" / "网络搜索、网页读取、开源仓库 MCP 每月共享额度",
  unit "次" [CB-QUOTA][high].
- Reset status: ZCode pill "[gift icon] 获得8次重置额度" and a "重置" button on
  each card [SHOT1][high]. Web console card "用量重置卡", "{count}次未使用", chips
  "5小时额度" / "周额度" with "可用{count}次", button "重置管理" [CB-APP][high].
- "活跃度": "累计 Token 数", "峰值 Token 数", "累计使用时长", "当前连续天数",
  "最长连续天数" and the "Token 活动" heatmap (每日 / 每周 / 累计) [ZCUSE][SHOT1][high].
- "用量趋势": range "近 7 日" / "近 30 日"; KPI "Cache 命中率" with a "-15%"
  delta, "积分总数" "5,110", "日均积分" "730"; toggles "积分消耗 / 用量消耗" and
  "模型 / 工具"; legend "消耗总量: 4,860 积分", "GLM-5.4: 3,920 积分"; stacked
  daily bars [SHOT2][ZCUSE][high]. Console summary keys: `totalCredits`,
  `averageDailyCredits`, `cacheHitRate`, `offPeakUsageRate` ("低峰期用量占比")
  [CB-QUOTA][high].
- "系统健康度": "近 7 日高峰期的平均 Decode 速度，分 Max&Pro 与 Lite 两条曲线"
  [ZCUSE][SHOT3][high].
- History depth: activity covers one year; usage detail offers 当日 / 近7天 /
  近30天 / custom ("时间范围不能超过30天") [CB-USAGE][ZC1][high for the strings].
- Expired plan: "您的套餐已过期，当前用量看板仅支持查看历史用量记录，暂无法继续
  使用套餐内服务。请及时续费，续费成功后即可恢复相关服务的使用。" with
  "立即续费" [CB-USAGE][high]. Error strings "用量额度查询失败，请刷新重试",
  "套餐状态查询失败，请刷新重试", "暂无套餐" [CB-PAGE][high]. Team page: "数据
  非实时，约延迟10分钟。" [CB-ENT][high] — team only. Correction (CP10): the
  first draft cited this string as "[CB-USAGE team chunk]"; it lives in the team
  usage page chunk `glm-coding-ent-usage-stats.020d7435.js`, not in CB-USAGE.
- Peak status on the page: only the tooltips in section 3; no peak banner found.

### Official display rules (ZCode UI code) (CP4) [high]

- `packages/ui/src/lib/codingPlanQuotaPresentation.ts` [high]:
  - "quota 接口的 percentage 表示已使用占比，而 Usage Remaining 与使用统计的
    额度卡都表达“还剩多少”。这里统一反转" — `Math.max(0, Math.min(100, 100 -
    limit.percentage))`.
  - Remaining percent is formatted with `maximumFractionDigits:
    remainingPercentage >= 10 ? 0 : 1`, so values below 10 % show one decimal.
  - Reset time, "adaptive": today → `HH:mm` (24 h); any other day → short month
    and day only. Comment: "当日只展示 HH:mm（时刻才可行动），非当日只展示日期".
  - "zai 业务后端 Team Plan 的 quota/limit 用 `CREDIT_LIMIT` 作为 type，bigmodel
    业务后端用 `TOKENS_LIMIT`。两者 unit/number 语义完全一致（unit=3,number=5 →
    5 小时窗口；unit=6 → 每周）" — the `type` name is not a stable contract;
    `unit`/`number` are.
- `CodingPlanUsageRemainingPanel.tsx`: rows for 5-hour (`TOKENS_LIMIT`, unit 3,
  number 5), weekly (unit 6), monthly tools (`TIME_LIMIT`, unit 5, number 1) and
  ZCode MCP; a row is omitted when its limit is absent. Comment: "MCP 额度按自然日
  重置，重置时刻恒为 00:00".
- `docs/usage-stats-app-coding-plan-split.md`: "重置时间（仅 Usage stats 设置页
  统一展示月日+时间，例如“9月16日 23:00”；缺 nextResetTime 时不展示）"; bar
  colours in fixed order — 5 小时额度 `--color-usage-chart-1`, 每周额度
  `--color-usage-chart-2`, 工具调用（月度）`--color-usage-chart-3`, ZCode MCP
  `--color-usage-chart-5`; "`percentage` 是服务端返回的已用比例，前端必须反转为
  剩余额度百分比展示".

### The web console's quota cards show USED percent (CP13) [high]

Component `UsageLimitCard` in the same chunk, built from the card definitions in
`3808.05ee8adc.js`:
- Title (e.g. "5小时额度"), info tooltip, then a large "{percent}%" followed by the
  label "已使用"; next to it "{积分}{currentValue}/{usage}" for credit plans
  (numbers compacted to K / M / B with two decimals); a progress bar whose width
  is the used percent, blue below 80 and warning colour at 80 or more
  (`USAGE_DANGER_THRESHOLD: 80`); footer "重置时间：{time}" only when
  `nextResetTime` is present; "-" when the row has no `percentage`. Up to three
  cards per row. The percent animates over 900 ms.
- So the two official surfaces disagree on direction: web console = used
  ("已使用"), ZCode = remaining ("5 小时剩余"). Community tools split the same way.

## 5. Monitoring API `GET /api/monitor/usage/quota/limit`

Note on the first draft's code quotes (CP10): they were condensed and annotated,
not verbatim source lines. The three blocks concerned — the request below and
the two openchamber quotes, in this section and in section 6 — are kept for what
they show. Code quoted inside the CP blocks is reproduced as the checkpoint gave
it.

Request, as sent by the official plugin [PLUGIN-SRC][high] (condensed and
annotated, not verbatim):

```js
// quotaLimitUrl = `${baseDomain}/api/monitor/usage/quota/limit`  (GET, no query)
headers: {
  'Authorization': authToken,          // bare key, no "Bearer"
  'Accept-Language': 'en-US,en',
  'Content-Type': 'application/json'
}
```

- Hosts: `https://open.bigmodel.cn/api/monitor/usage/quota/limit` (CN) and
  `https://api.z.ai/api/monitor/usage/quota/limit` (z.ai), same path and shape:
  "国内与海外接口路径、请求方式、返回结构一致" [ZC1][high]. Also reached as
  `www.bigmodel.cn` [SW] and bare `bigmodel.cn` [DLC] [community]. The CN console
  itself requests `/monitor/usage/quota/limit` [CB-QUOTA][high].
- Auth: the official code sends the bare key. ZCodium's audit: "不要加 `Bearer`
  前缀；该接口加 `Bearer` 会鉴权失败" [ZC1]. Yet openchamber [OC], GLMeter [GLMETER]
  and glm-auto-reset-card [GAR] send `Bearer <key>` and work, and JO measured
  both forms returning 200 on the reset-list endpoint.
  Key format `<id>.<secret>` [ZC1][high].
  Correction (CP1): the first draft ended this bullet with "Treat both as
  reported working in Oct–Nov 2026; bare is the documented-by-code form
  [medium]". The official client's code settles it — send the bare key
  [ZC][high]; the `Bearer` form is only community-reported as working (CP1
  below, and the measured notes in CP18–CP20).

Recorded real response (z.ai, Pro, posted 2026-09-15) [CB][high]:

```json
{ "code": 200, "msg": "Operation successful", "data": { "limits": [
  { "type": "CREDIT_LIMIT", "unit": 3, "number": 5, "usage": 12000, "currentValue": 657,
    "remaining": 11342, "percentage": 5, "nextResetTime": 1789523594808 },
  { "type": "CREDIT_LIMIT", "unit": 6, "number": 1, "usage": 60000, "currentValue": 27288,
    "remaining": 32711, "percentage": 45, "nextResetTime": 1789899227973 } ],
  "level": "pro" }, "success": true }
```

CN success body uses `"msg": "操作成功"` [DLT][ZC1]; deluo notes "The current quota
endpoint returns code:200 without a success flag" [DL][high for the quote].

Legacy (prompt-plan) rows [ZC1][JU][high]:

```json
{ "type": "TOKENS_LIMIT", "unit": 3, "number": 5, "percentage": 1, "nextResetTime": 1778753640304 },
{ "type": "TIME_LIMIT", "unit": 5, "number": 1, "usage": 100, "currentValue": 0, "remaining": 100,
  "percentage": 0, "nextResetTime": 1781345721976,
  "usageDetails": [ { "modelCode": "search-prime", "usage": 0 }, { "modelCode": "web-reader", "usage": 0 } ] }
```

Field semantics, agreed by every client read [CB][OC][DL][JU][ZC2][high]:

- `type`: `CREDIT_LIMIT` (credit plan) or `TOKENS_LIMIT` (legacy; same meaning)
  or `TIME_LIMIT` (monthly MCP tool-call pool). `unit` 3 = hour, 6 = week,
  5 = month; `number` is the count (3×5 = five hours, 6×1 = weekly, 5×1 = monthly).
  Correction (CP4, CP19): `type` is not a stable contract — the official client's
  comment says the z.ai backend labels Team Plan rows `CREDIT_LIMIT` and the
  bigmodel backend `TOKENS_LIMIT`, with the same `unit` / `number` meaning — and
  `number` is not either (weekly seen as 1 and as 7). Classify a row by `unit`
  alone; see CP4 (section 4) and CP19 below.
- `usage` = window allowance (credits; calls for `TIME_LIMIT`); `currentValue` =
  consumed; `remaining` = allowance minus consumed (server value differs by one:
  12000 − 657 = 11343 vs `11342`).
- `percentage` is USED, not remaining: 657 / 12000 = 5.5 → `5`; 27288 / 60000 =
  45.5 → `45`. The console reads it as usage: `l=Number(s?.percentage);return
  Number.isFinite(l)&&l>0?l:0` [CB-ZAI][high].
- `nextResetTime` is epoch milliseconds; `data.level` is `lite` / `pro` / `max`.
- Both limits carried `nextResetTime` in the recorded response. It is optional
  elsewhere: weekly "may be `null`" [JU]; an unused five-hour window has none
  [GLMETER][community].
  Correction (CP7, CP18, CP20): the idle-window behaviour is no longer
  community-only — official comment in CP7 (section 6), captures in CP18 and
  CP20 below.

Parsing code as the first draft condensed it (not verbatim — CP10):

```ts
// openchamber, zhipuai-coding-plan.ts
for (const limit of limits.filter(isCreditLimit)) {            // TOKENS_LIMIT or CREDIT_LIMIT
  const windowSeconds = resolveWindowSeconds(limit);
  const resetAt = limit?.nextResetTime ? normalizeTimestamp(limit.nextResetTime) : null;
  windows[windowLabel] = toUsageWindow({
    usedPercent: resolveUsedPercent(limit), windowSeconds, resetAt,
    valueLabel: formatCreditValueLabel(limit), credits: creditAmounts(limit) });
```

```ts
// openchamber, utils/transformers.ts
const ZAI_TOKEN_WINDOW_SECONDS: TokenWindowDurations = { 3: 60 * 60, 6: 7 * 24 * 60 * 60 };
```

- deluo: "Legacy token payloads only expose `percentage`; historically this has
  represented used percent for GLM quota responses." and prefers
  `remaining / (remaining + currentValue)` [DL][high].
- ZCodium: "接口返回的 `percentage` 按“已使用百分比”处理。", `remainingPercentage =
  100 - percentage;` [ZC2][high]. Official plugin label: `type: 'Token usage(5
  Hour)', percentage: item.percentage` [PLUGIN-SRC][high].
- Absolute numbers: yes on the credit plan (`usage`, `currentValue`, `remaining`);
  the recorded `usage` values equal the published Pro caps, so read the cap from
  the API. Legacy `TOKENS_LIMIT` rows carry only `percentage`.
- Peak-hour flag: none in any captured payload — compute locally.
- Types: parse numbers as double (console formats credits to 6 decimals; one
  client tolerates `percentage: 41.5`) [CB-QUOTA][IH][medium].
- Envelope errors ride inside HTTP 200: `{code, msg, success: false}`; invalid
  token = code 401, `msg` "令牌已过期或验证不正确"; no plan = `msg` containing
  "当前用户不存在 coding plan" [OC-DOC][ZC1][NL][high].
- Quirks: no trailing-slash or redirect quirk found (one client sets `redirect:
  'error'` so a redirect cannot forward the key [KG]). "API 的 `TIME_LIMIT` 实际
  对应 MCP 配额，`TOKENS_LIMIT` 实际对应 5H 配额" [WJ-R]. Never key off array
  order: "不得用 `limits` 数组下标兜底展示" [ZC1][high]. Team plans reportedly need
  `?type=2` plus `bigmodel-organization` / `bigmodel-project` headers [NL][community][low].
  Correction (CP1): the team request is now confirmed by official code —
  `?type=2` plus both headers [ZC][high]. CP19 below adds the rule to classify a
  window by `unit`, never by `number` and never by reset-time order.
- Polling intervals in the wild: deluo 2 min (≥80% or <30% left), 5 min between,
  180 s after a 429, 5 s timeout [DLC]; jeongsk 60 s ok / 15 s fail [JK-S];
  wangjs-jacky 2 min [WJ-R]; Darkycl 5 min [DK]; GLMeter 60 s minimum, redraw
  every 30 s without a request [GLMETER]; imhcode 60 s default (10–3600 s) [IH];
  glmcpTool 2 min, 30 s when ≤30% [WK]; openusage 30 s [OU]; codeburn honours
  `Retry-After` on 429, default 300 s; openchamber backs off 5 min (cap 1 h) [OC-DOC].
  openchamber's own sentence, verbatim (CP10; OC-DOC, general rate-limiting
  notes): "The last successful usage payload is cached in memory and reserved
  during a cooldown (`Retry-After`, else five minutes, capped one hour)". The
  official client's refresh policy is in CP3 below.
- Sibling endpoints: `/api/monitor/usage/model-usage` and
  `/api/monitor/usage/tool-usage` with `?startTime=yyyy-MM-dd HH:mm:ss&endTime=…`
  (`data.x_time[]`, `tokensUsage[]`, `totalUsage.totalTokensUsage`,
  `totalUsage.totalModelCallCount`) [PLUGIN-SRC][JK-T][high]; newer
  `/api/monitor/credit-usage/activity`, `/api/monitor/credit-usage/usage-detail?usageType=MODEL|MCP`,
  `/api/monitor/usage/model-performance-day` [ZC1][medium]; `/api/biz/subscription/list`
  (`data[0].productName`) [IH][JO][medium].

**A client can honestly display** (straight from `quota/limit`): plan level; for
each of the five-hour and weekly limits the used percent, and on the credit plan
the allowance, consumed and remaining credits; the reset instant of each active
limit; the legacy monthly MCP pool with per-tool breakdown; whether a limit is
present or absent.

**A client must compute locally**: remaining percent (100 − `percentage`);
countdowns and formatted reset times (device clock, Asia/Shanghai); window start
(`nextResetTime` − 5 h or − 7 d); burn rate and time-to-exhaustion; Peak Hours
state and the 1× / 0.5× factor; coefficient tables and promo end dates;
credit-to-token and credit-to-money conversion; the "window not yet activated"
state; leftover credits at refresh; reset-card expiry warnings and which card
expires first; staleness and error states.

### Official client code: monitoring request (CP1) [high]

Source `packages/services/src/usage-stats/providers/bigmodelUsageQuotaProvider.ts`. [high]

```ts
const BIGMODEL_QUOTA_PATH = "/api/monitor/usage/quota/limit";
const CODING_PLAN_RESET_BASE_PATH = "/api/v1/coding-plan/reset";
const REQUEST_TIMEOUT_MS = 15_000;
```

```ts
function createBigModelUsageHeaders(resolved: ResolvedQuotaAuthorization): Record<string, string> {
  const headers: Record<string, string> = {
    // monitor 接口要求 authorization 直接传完整凭据。
    // 普通用量和 Coding Plan 用量都走 API Key，不能额外加 Bearer 前缀。
    authorization: resolved.authorization,
  };
  if (resolved.teamContext) {
    // Team Plan 的 quota / usage 按组织和项目隔离。
    // 只用 provider id 会固定读取默认项目，多个团队时余额会和当前选择不一致。
    headers["bigmodel-organization"] = resolved.teamContext.organizationId;
    headers["bigmodel-project"] = resolved.teamContext.projectId;
  }
  return headers;
}
```

```ts
function buildQuotaLimitUrl(resolved: ResolvedQuotaAuthorization): string {
  if (!resolved.teamContext) {
    return resolved.quotaUrl;
  }
  // BigModel Team Plan 的 quota/limit 后端按 type=2 路由到团队套餐。
  // 只切换团队项目 key/header 仍会走个人 Coding Plan 分支并返回“当前用户不存在 coding plan”。
  const url = new URL(resolved.quotaUrl);
  url.searchParams.set("type", "2");
  return url.toString();
}
```

- Auth: the official client sends the bare key and its comment says a `Bearer`
  prefix must not be added. This settles the disagreement in section 5 in
  favour of the bare key [high]; the `Bearer` form is still reported working by
  openchamber, GLMeter and glm-auto-reset-card [community][medium].
- Team plans: `?type=2` plus `bigmodel-organization` and `bigmodel-project`
  headers, otherwise "当前用户不存在 coding plan". Second, official, source for
  what NL reported alone [high]. The same applies to `model-usage` /
  `tool-usage` (`type=2`).
- Success envelope (official): `payload.success !== false && (code === undefined
  || code === null || code === 0 || code === 200)`; comment "BigModel
  monitor/quota 后端存在 code=0 且 msg=“操作成功”的成功响应". `tool-usage` may
  answer `code=200`, `msg` "操作成功" with `data` omitted when a team project has
  no tool calls.
- No-plan detection: `message.includes("不存在coding plan") ||
  message.includes("没有资格")` — a second no-plan message variant.
- z.ai quota URL is built on the Z.ai business domain:
  `buildRuntimeZaiBusinessUrl(env, "/api/monitor/usage/quota/limit")`.
- Plan label: `` `GLM Coding ${Level}` `` (`formatPlanName`).

Sibling endpoints as called by the official client [high]:

| Endpoint (path replaces `/usage/quota/limit`) | Query | Notes |
|---|---|---|
| `/api/monitor/usage/model-usage` | `startTime`, `endTime`, team `type=2` | model usage series |
| `/api/monitor/usage/tool-usage` | same | tool usage series |
| `/api/monitor/credit-usage/activity` | `startTime`, `endTime`, `type` = `1` personal / `3` team | range = today − 365 days 00:00:00 to today 23:59:59 in the request time zone |
| `/api/monitor/credit-usage/usage-detail` | same plus `usageType=MODEL` or `MCP` | trend data |
| `/api/monitor/usage/model-performance-day` | `startTime`, `endTime` | 7d = −6 days, 30d = −29 days |

Comment on the team `type`: "Team Plan 的 quota/limit 仍用 type=2，但 credit-usage
使用 type=3；继续沿用 type=2 会触发后端“仅企业主账号可查询企业汇总数据”分支。"
Time format is `YYYY-MM-DD HH:mm:ss` computed in the caller's time zone.

### Official payload types (ZCode `bigmodelUsageQuotaMapper.ts`, `bigmodelUsageMonitorMapper.ts`) (CP2) [high]

```ts
interface BigModelUsageQuotaLimitPayload {
  type?: string; unit?: number; number?: number;
  usage?: number; currentValue?: number; remaining?: number; percentage?: number;
  nextResetTime?: number;
  usageDetails?: Array<{ modelCode?: string; displayName?: string; usage?: number }>;
}
interface BigModelUsageQuotaPayload { level?: string; limits?: BigModelUsageQuotaLimitPayload[]; }
```

- `usageDetails` entries can carry `displayName` (not in the community samples).
- `credit-usage/activity` → `data.summary { totalTokens, peakDailyTokens,
  peakDailyTokensDate, totalUsageDurationMs, currentStreakDays, longestStreakDays }`
  and `data.series[] { date, totalTokens, modelCallCount, mcpCalls }`.
- `credit-usage/usage-detail` → `data.summary { cacheHitRate, totalCredits,
  averageDailyCredits }`, each `{ value, trend }`; `data.modelUsage { xTime[],
  periodTypes[], modelDataList[] }` with per-model `modelCode, modelName,
  totalTokens, totalCredits` and series `totalCreditsUsage,
  cachedInputCreditsUsage, uncachedInputCreditsUsage, outputCreditsUsage,
  tokensUsage, totalTokensUsage, cachedInputTokensUsage,
  uncachedInputTokensUsage, outputTokensUsage`; `data.mcpUsage { xTime[],
  periodTypes[], mcpDataList[] }` with `mcpCode, mcpName, toolCode, toolName,
  totalCredits, totalUsageCount, creditsUsage[], mcpCallCount[], usageCount[]`.
- `model-performance-day` → `data { x_time[] | xTime[], proMaxDecodeSpeed[],
  liteDecodeSpeed[] }`.
- `model-usage` → `data { x_time[], granularity, modelCallCount[],
  tokensUsage[], totalUsage { totalModelCallCount, totalTokensUsage,
  modelSummaryList[] }, modelDataList[] }`; `tool-usage` → `data { x_time[],
  granularity, networkSearchCount[], webReadMcpCount[], zreadMcpCount[],
  totalUsage { totalNetworkSearchCount, totalWebReadMcpCount,
  totalZreadMcpCount, totalSearchMcpCount, toolSummaryList[] }, toolDataList[] }`.
- Subscription list (`/api/biz/subscription/list`) item: `productId, productName,
  status, inCurrentPeriod, purchaseTime, valid, autoRenew, currentRenewTime,
  nextRenewTime, billingCycle`. Official comment: with auto-renew on,
  `nextRenewTime` is the next charge, not the final expiry.

### How the official client refreshes and polls (CP3) [high]

- `docs/usage-remaining-refresh-policy.md` (2026-06-13, updated 2026-08-14)
  [high]: "缓存优先 + 用户访问时校正" — quota is fetched when the user opens or
  hovers a usage surface, with a shared 1-minute freshness window; "不再因任务
  开始、完成、失败或停止刷新剩余用量，也不再运行 5 分钟/空闲 30 分钟轮询或
  `nextResetTime` 定时器"; failure backoff "30 秒、60 秒、120 秒、300 秒，成功后
  清零"; "`nextResetTime` 表示额度重置时间，不是数据生成时间"; quota is the
  core data (network failure fails the panel) while activity, usage-detail and
  model-performance are optional.
- Reset status: `packages/ui/src/lib/codingPlanQuotaResetCoordinator.ts` —
  `STATUS_POLL_INTERVAL_MS = 5 * 60_000`, `OPPORTUNITY_MIN_RETRY_MS = 5 * 60_000`,
  `OPPORTUNITY_DEFAULT_COOLDOWN_MS = 10 * 60_000`; `useCodingPlanQuotaResetUi.ts`
  — `STATUS_FRESHNESS_MS = 1_500` and a 1-second local ticker for the countdown.
  [high]

### Payload cross-checks against other repos' fixtures and captures (CP18) [community]

All agree with the recorded response in section 5 on field names, types and unit
codes. Differences and additions:

- Newbluecake/pi-toolkit `docs/dev/quota/quota-requirements.md` ("2026-09 实测",
  bigmodel.cn, Max), values as printed there:

```json
{ "code": 200, "data": { "level": "max", "limits": [
  { "type": "CREDIT_LIMIT", "unit": 3, "number": 5, "usage": 28000, "currentValue": 79,
    "remaining": 27920, "percentage": 1, "nextResetTime": 1790187105217 },
  { "type": "CREDIT_LIMIT", "unit": 6, "number": 1, "usage": 140000, "currentValue": 20486,
    "remaining": 119513, "percentage": 14, "nextResetTime": 1790754528987 } ] } }
```

  `usage` equals the published Max caps. 20486 / 140000 = 14.6 % prints as `14`
  (floor), while 79 / 28000 = 0.28 % prints as `1` — so `percentage` is not a
  plain rounding of the printed integers; treat it as approximate and prefer
  `currentValue / usage` when both exist. Same document: "认证：`Authorization`
  头放**裸 key**（无 `Bearer ` 前缀）"; "团队版需 `?type=2` + `bigmodel-organization` /
  `bigmodel-project` 头"; and "海外，同 key 同数据" for api.z.ai.
- tddworks/ClaudeBar `docs/providers/zai/design.md` (lite account, PR #240,
  values redacted):

```json
{ "type": "CREDIT_LIMIT", "unit": 3, "number": 5, "usage": 2000,
  "currentValue": 0, "remaining": 2000, "percentage": 0 },
{ "type": "CREDIT_LIMIT", "unit": 6, "number": 1, "usage": 10000,
  "currentValue": 2004, "remaining": 7995, "percentage": 20,
  "nextResetTime": 1786112351998 }
```

  The unused five-hour row has no `nextResetTime` — second, independent
  confirmation of the idle-window behaviour. It sends `Authorization: Bearer
  <key>`; HTTP 401/403 = key needed. Its mapping table ("observed … May 2026")
  adds `unit` 7 = "Monthly (plan-dependent, rare)" and a missing `unit` = 5-hour
  on old responses. History: "Before #181 (0.4.61) every `TOKENS_LIMIT` became
  the session quota, so the weekly entry … overwrote or was overwritten by the
  5-hour one."
- puritysb/AgentDeck `shared/zai-quota-vectors.json`, first vector labelled
  "standard schema, Max plan — live capture 2026-09-19": rows `TIME_LIMIT`
  (`usage` 4000, `usageDetails` search-prime 3186 and web-reader 814) and
  `TOKENS_LIMIT` (`percentage` 1), `level` "max", no weekly row — an older plan
  still on percentage-only rows with a 4,000-call MCP pool. Other vectors are
  synthetic: capacity "may ride `usage` instead of `total`"; a response may
  contain both `CREDIT_LIMIT` rows and a `TIME_LIMIT` row; "percentage above
  100 clamps"; "5h window with no nextResetTime — absent is unknown, never a
  fabricated reset".
- TopiCsarno/yapcap `fixtures/zai/credit_limit.json` (synthetic) lists the
  weekly row first and shows an over-drawn row (`currentValue` 100001,
  `usage` 100000, `remaining` 0, `percentage` 100).
- steipete/CodexBar `TestsPlugin/ZaiPluginResetTests.swift` fixtures: legacy
  `TIME_LIMIT` with `usage` 1000 (Pro) and `TOKENS_LIMIT` percentage-only rows.
- Monthly window code: deluo's tests and imhcode use `unit` 4 with `number` 30
  (imhcode also maps 6 = week, 5 = 30 days); ClaudeBar reports `unit` 7. The
  code for a monthly credit window is therefore unsettled; only 3, 5 and 6 are
  confirmed by official code.

### cc-switch's measured notes on classifying the two windows (CP19) [community, code comments]

farion1231/cc-switch `src-tauri/src/services/coding_plan.rs`:

```rust
/// 实测形态（bigmodel.cn 与 z.ai 共用同一后端，字段一致）：
/// - `unit: 3, number: 5` → 5 小时滚动窗口（老/新套餐均有）
/// - `unit: 6, number: 7` 与 `unit: 6, number: 1` → 每周窗口（两种取值都被
///   实测过，故只锚定 `unit`、不绑 `number`）
```

```rust
/// 1. 显式字段：`unit` 标识窗口类型（见 [`classify_zhipu_window`]）。不能按
///    `nextResetTime` 排序代替——周期末尾每周窗口会比 5 小时窗口更早重置
///    （issue #3036），时间排序在该场景必然把两桶标反。
/// 2. 兜底启发式（`unit` 缺失或不识别）：无 `nextResetTime` 的条目优先归
///    five_hour（5 小时桶在 0% 等状态下可能没有 reset），其余按 reset 升序
///    依次填入仍空缺的槽位。
///
/// 老套餐（2026-02-12 前订阅）只回 1 条
/// `TOKENS_LIMIT`，自然降级为仅展示 `five_hour`；新套餐回 2 条。
```

- Decision rule for this app: classify by `unit` (3 = five-hour, 6 = weekly),
  never by `number` (both 1 and 7 were observed) and never by reset-time order,
  because near the end of a Weekly Cycle the weekly reset can fall before the
  five-hour reset. Several first-draft sources (deluo's fallback, glm-auto-reset-
  card) still sort by `nextResetTime`.
- Plans subscribed before 2026-02-12 return a single `TOKENS_LIMIT` row [medium].
- Same file: `.header("Authorization", api_key) // 注意：智谱不加 Bearer 前缀`;
  team request "`?type=2`" plus "bigmodel-organization / bigmodel-project（两者
  + api_key 缺一不可）"; hosts are chosen from the configured base URL with no
  cross-host fallback.

### Further independent captures and measured notes (CP20) [community]

- legiosai/quartermaster `BITACORA.md` (z.ai, lite, HTTP 200 against a real
  account; key sent as `Authorization: Bearer …`):

```json
{"code":200,"data":{"limits":[
  {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":2000,
   "currentValue":0,"remaining":2000,"percentage":0},
  {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":10000,
   "currentValue":0,"remaining":10000,"percentage":0,
   "nextResetTime":1789727724998}],
  "level":"lite"},"success":true}
```

  Third independent confirmation that an unused five-hour row carries no
  `nextResetTime`. Its note: "**`usage` es el techo, no lo gastado** —lo gastado
  es `currentValue`".
- Same log, a measured time-zone fact: a saved 429 read "reset at 2026-09-11
  18:35:24" while the endpoint's `nextResetTime` for that same weekly window was
  `2026-09-18T10:35:24Z`; read as UTC+8 the gap is exactly 7 days to the second —
  "La hora del texto es de Beijing." So the reset time printed inside the 429
  error text (`next_flush_time`) is Beijing wall time without a zone. [medium —
  one careful measurement]
- Calcium-Ion/AstrLink `core/internal/codingplan/usage.go`: "Zhipu's monitor route
  takes the raw key, not a Bearer token."; `reached` is true when either window's
  `UsedPercent >= 100`; sample row `"unit":6,"number":7`.
- yetone/magpie `internal/provider/zcode_team.go` (describing ZCode 3.14.3): team
  seat state from `/api/biz/team/subscribe/product/querySubscribeDetail`
  (`status` EFFECTIVE, `memberGrantStatus` VALID / UNASSIGNED / EXPIRED); team
  project key "of keyType 2"; "BigModel's sign-in token goes bare in
  Authorization, Z.ai's business one as a Bearer"; "The resets a team member may
  spend are listed by /api/biz/customer-package-reset/list?targetType=TEAM, as
  bigmodel.cn's own usage page asks it." → `targetType=TEAM` for team seats.

## 6. Reset Cards

- Names: docs "额度重置卡" [FAQ]; console card "用量重置卡", dialog "重置额度",
  button "重置管理" [CB-APP][high]; z.ai console "Reset Quota" / "Manage" [CB-ZAI][high].
- Definition: "额度重置卡是 GLM Coding Plan 在特定活动期间向用户发放的权益，
  使用后可将已消耗的套餐额度恢复至满额状态，无需等待下一个自然重置周期。" [FAQ][high].
- Kinds: "额度重置卡分为 5 小时限额重置和周限额重置两种。使用周限额重置卡时，
  5 小时限额会同步回满，且不额外消耗 5 小时重置次数。" [FAQ][high]. API:
  `fiveHourResets[]` / `weekResets[]`, `resetType` `FIVE_HOUR` or `WEEK`.
- How obtained, how many: "重置卡并非套餐标准权益，一般在活动期间发放" [FAQ][high].
  Example: 3 cards per paid user granted 2026-10-22, valid to 2026-12-22 [AP]
  [community], matching captured records: `recordId` 9 with
  `"expireTime":"2026-12-22 23:59:59"` is JO (measured 2026-11-21); records 10
  and 11 with the same expiry and `"lastWeekResetTime": "2026-10-25 06:39:58"`
  are the fixture in egdev6/quorb `src-tauri/src/providers/zai.rs`. Three cards
  match AP's "3 cards" [medium]. ZCode also grants five-hour cards off-peak:
  "需同时满足：处于闲时时段、5 小时用量超过阈值、当日发放次数未达上限…以端内显示为准",
  only for users who "登录 ZCode 并连接了 Coding Plan 账号" [ZCUSE][high].
  Correction (CP10): the first draft printed the record as
  `{"recordId":10,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}`
  and cited it as [JO][medium]; recordId 10 is the quorb fixture, not a capture.
- Card Validity Period: "每张重置卡均有独立的使用有效期，过期后自动失效。"
  [FAQ][high]; no official length (the campaign cards lasted two months). Console
  row "有效期至 {time}" [CB-APP][high].
- Irreversible: "将立即恢复你的「{quota}」，本次操作无法撤销" [CB-APP][high];
  "每次重置会用掉 1 次重置机会，重置后无法撤销" [ZCUSE][high].
- Stacking: "使用" is offered only when that quota's usage is above zero
  ("无需重置" / "当前额度充足，无需重置" [CB-APP]; `z()` in [CB-ZAI]), so a second
  card of the same kind waits until consumption resumes [medium]. With several
  cards the soonest-expiring available one is flagged "优先" (`r.sort(…)` by
  `expireTime`, then `r[0]={...r[0],priority:!0}` [CB-ZAI]); ZCode: "有多张时，
  优先使用最早获得的一张" [ZCUSE][high]. Console tip: "仅展示未使用或近 7 天已过期
  的重置次数" [CB-APP][high]. Correction (CP10): the first sentence is JO's
  measurement plus the console strings "无需重置" — confidence medium, not high.

List request and response (reconstructed from JO, XA, OCR, MP, NM):

```http
GET https://open.bigmodel.cn/api/biz/customer-package-reset/list?targetType=PERSONAL
Authorization: <API key>        (also seen on www.bigmodel.cn and api.z.ai; Bearer also accepted per JO)
```

```json
{"code":200,"msg":"Operation successful","success":true,
 "data":{"customerId":…,"targetType":"PERSONAL","organizationId":null,"projectId":null,
         "lastFiveHourResetTime":null,"lastWeekResetTime":null,"fiveHourResets":[],
         "weekResets":[{"recordId":9,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}, …]}}
```

`expireTime` is wall time in UTC+8 with no offset: "z.ai timestamps are BEIJING
time (UTC+8), not UTC. Measured 2026-10-01…" [MP][high]; `available:false` rows
are used or expired [XA][high].

Use request [OCR][MP][JO][NM][high]:

```http
POST https://open.bigmodel.cn/api/biz/customer-package-reset/use
Content-Type: application/json
{"targetType":"PERSONAL","resetType":"FIVE_HOUR","recordId":10,"requestId":"<uuid>","grantType":"GLOBAL"}
```

- `requestId` is an idempotency key: "a retry with the SAME id cannot burn a
  second card" [MP][high]; the console reuses it across retries until the server
  answers [JO][high]. Success = `code == 200 && success == true`.
- `grantType`: z.ai began rejecting calls without it around 2026-10-23; `GLOBAL`
  is the only value observed there [MP][OC-DOC][medium]. Echo the record's own
  value. CN clients GRC and GAR send no `grantType`; no failure is reported but
  success is not independently confirmed [GRC][GAR][low]; one hard-codes
  `DIRECT` [TB][low]. Correction (CP10): the first draft said these CN clients
  "still worked in Oct–Nov 2026". Correction (CP14): the CN console itself sends
  the field, taken from the chosen record (CP14 below).
- Failure text, CN: "指定的重置次数不可用，请刷新后重试" (measured as HTTP 400 +
  `code=400` with an expired card) [XA][CB-RESET][high]. The envelope can be
  HTTP 200 with `success:false` [MP][high].

openchamber's record filter as the first draft condensed it (not verbatim —
CP10):

```ts
// openchamber, providers/zai.ts
const fiveHour = pickZaiGiftReset(data, 'fiveHourResets');
const weekly = pickZaiGiftReset(data, 'weekResets');
// keep records with available === true, a numeric recordId and an unexpired
// expireTime (/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/, parsed as +08:00); soonest expiry wins
```

NookMux sends `Referer: https://bigmodel.cn/` and `Origin: https://bigmodel.cn`
"避免被识别为非浏览器请求导致返回风控页" [NM][community][low].

### Reset cards as the official client handles them (CP7) [high]

- ZCode does not call the console's `customer-package-reset` endpoints. It calls
  ZCode's own API: `GET /api/v1/coding-plan/reset/status`, `POST …/reset/use`
  body `{ idempotency_key (≤ 64 chars), reset_type }` → `{ used: true }`, `POST
  …/reset/opportunity` body `{ idempotency_key }` → `{ granted: true }` or
  business code `3301` `{ granted: false, next_try_at }` (HTTP 429 without the
  envelope = throttled), `POST …/reset/history/read`. Headers: `Authorization:
  Bearer <ZCode JWT>`, `X-Bigmodel-Authorization: <coding-plan token>`,
  `Bigmodel-Target-Type: PERSONAL | TEAM`, plus `Bigmodel-Organization` /
  `Bigmodel-Project` for teams. Success is business `code === 0`.
- Status data: `available_five_hour_resets[] { expire_at }`,
  `available_week_resets[] { expire_at }`, `latest_five_hour_reset_history {
  used_at } | null`, `latest_week_reset_history`, `has_unread_history`.
- `packages/ui/src/lib/codingPlanQuotaResetUi.ts`: after a reset the next reset
  is assumed at `completedAt + 5 h` (five-hour) or `+ 7 days` (weekly); comment
  "重置后额度池没有活跃窗口（新窗口从下一条 prompt 才开始），刷新回来的真实额度
  可能缺失 nextResetTime" — official confirmation that a window opens with the
  next prompt and that `nextResetTime` is absent while idle (resolves item 13).
  Other comments: "自动/运营重置可能在 used_at 之后最多 60 秒才被轮询发现" (resets
  can also be applied automatically by operations), progress bar animates to
  100 % over 500 ms, "已重置" hint stays 2.6 s; badge merges both kinds "一个礼物
  徽标、次数累加，倒计时取可见机会中最早到期的一档".

### The CN console's own reset-card request and rules (CP14) [high for the code]

Source: chunk `https://static.bigmodel.cn/wd-paas-front/js/9161.5884bbc3.js`
(request paths relative to the console API base `/api`).

```js
function n(e){return(0,l.A)({url:"/biz/customer-package-reset/list",method:"get",params:e},{loading:!1})}
function r(e){return(0,l.A)({url:"/biz/customer-package-reset/use",method:"post",data:e},{loading:!1,errorMessageShow:!1,codeMessageShow:!1})}
```

```js
// submitReset(): requestId is generated once and reused until the server answers
this.pendingRequestId||(this.pendingRequestId=(0,c.YJ)());
const s=await r({targetType:this.targetType,resetType:e,recordId:t,grantType:this.selectedGrantType,requestId:this.pendingRequestId});
if(200!==s?.code||!0!==s.success){
  this.pendingRequestId="";
  const e=s&&s.msg||this.$t("claude_code.usage_reset.failure");
  return this.$message.error(e),void(e===g&&await this.fetchResetList())
}
```

- The CN console sends `grantType` too, taken from the chosen record
  (`this.selectedGrantType=e&&e.grantType||""`, so an empty string when the
  record has none). Clients should echo the record's own `grantType`. This
  refines first-draft item 11: the field is part of the official request on
  bigmodel.cn; whether the server rejects an omitted value there is still not
  shown by any source.
- Success test `code === 200 && success === true`; then a 2-second wait, the
  success toast, and a refetch of the list. When `msg` equals
  "指定的重置次数不可用，请刷新后重试" the list is refetched as well.
- List success test: `200===e?.code&&!0===e.success&&e.data`.
- Card normalization mirrors the z.ai console: `quotaUnit: 3` for
  `fiveHourResets`, `6` for `weekResets`; a record becomes `{type, recordId,
  expireTime, grantType: e.grantType||"", available, expired: !available,
  priority:false}`; unavailable records are kept only while
  `t.diff(expireTime,"day",true) <= 7`; available ones sort by ascending
  `expireTime` and the first gets `priority:!0`.
- The reset card is hidden when the plan is expired
  (`shouldDisplay(){return!this.expired&&C(this.groups)}`).

Related facts sit in other sections: BP's official contrast between a pack and
a Reset Card (加油包, CP12, section 1); team seats list their resets with
`targetType=TEAM` (CP20, section 5); ZCode's zh-CN strings for resets and reset
cards (CP5, section 9).

## 7. Money basis (derived from official inputs)

(a) Plan-price-proportional value of one credit. Inputs: list monthly price P,
weekly credits W, and 30 / 7 = 4.2857 Weekly Cycles per 30-day month (the
billing-month length is not published).

An official second basis for the length of a month (CP10): the TERMS refund rule
prorates a monthly plan as 4 natural weeks — "以月度套餐（按 4 个自然周折算）举例：
完整使用 1 整周，扣除套餐总价的 1/4" [TERMS][high]. The console code adds a
third: one calendar month added to the purchase time (CP16, section 1). The
table below keeps the 30-day basis.

| Tier | P ¥ | W | P ÷ W (¥/credit) | ¥ per 1,000 credits, quarterly / yearly | Credits per 30-day month | Prorated ¥/credit, list / quarterly / yearly | One full Five-Hour Window worth, list |
|---|---|---|---|---|---|---|---|
| Lite | 118 | 10,000 | 0.0118 | 9.44 / 8.26 | 42,857 | 0.00275 / 0.00220 / 0.00193 | ¥5.51 |
| Pro | 538 | 60,000 | 0.00897 | 7.17 / 6.28 | 257,143 | 0.00209 / 0.00167 / 0.00147 | ¥25.11 |
| Max | 1,078 | 140,000 | 0.0077 | 6.16 / 5.39 | 600,000 | 0.00180 / 0.00144 / 0.00126 | ¥50.31 |

The full-window figure is P × 7 / 30 / 5 (five windows per Weekly Cycle).

(b) API-price-equivalent. Official prices are "元/百万 Tokens" [PRICE][high]:
GLM-5.3 input 8, cached 2, output 28; GLM-5.3-Flash 0.8 / 0.23 / 2.8. GLM-5.4
is absent: "模型 API 将在完成安全评估后开放" [M54][high]. z.ai: GLM-5.3 $1.4 /
$0.26 / $4.4; Flash $0.15 / $0.03 / $0.50 [ZPRICE][high].

The only official credit-to-token mapping is the formula in section 2 (one
credit = 10,000 ÷ coefficient tokens) plus the "可用额度参考" table (e.g. Lite with
GLM-5.4 at 95% cache: "0.72～1.46" 亿 Tokens/周; GLM-5.3 "0.48～0.97") [OV][high].
No official sentence maps credits to ¥ for the credit plan. For the legacy plan
only: "The monthly available quota is converted based on API pricing, equivalent
to approximately 15–30× the monthly subscription fee" [ZREV][high].

| Model | Coefficients in / cached / out | Tokens per credit | ¥ per credit, peak | ¥ per credit, off-peak |
|---|---|---|---|---|
| GLM-5.3 | 6.9 / 1.7 / 24 | 1,449 / 5,882 / 417 | 0.0116–0.0118 | 0.0058–0.0059 |
| GLM-5.3-Flash (promo to 12-24) | 1.15 / 0.28 / 4 | 8,696 / 35,714 / 2,500 | 0.0070–0.0082 | 0.0035–0.0041 |
| GLM-5.3-Flash (after promo) | 2.3 / 0.56 / 8 | 4,348 / 17,857 / 1,250 | 0.0035–0.0041 | 0.0017–0.0021 |
| GLM-5.4 | 4.6 / 1.1 / 16 | 2,174 / 9,091 / 625 | could not verify | could not verify |

A fully used allowance at GLM-5.3 list rates is worth about ¥497–1,000 (Lite),
¥2,981–6,000 (Pro) and ¥6,957–14,000 (Max) per 30-day month, peak to off-peak —
4.2× to 13× the list price. Coincidence worth knowing: Lite's list price per
weekly credit (¥0.0118) equals GLM-5.3's peak API value per credit.

## 8. Exhaustion

- All are HTTP 429 [ERR][high]:
  - 1308 "已达到 `${number} ${unit}` 的使用上限。您的限额将在 `${next_flush_time}` 重置"
    — the generic windowed limit.
  - 1310 "您已达到每周/每月使用上限，您的限额将在 `${next_flush_time}` 重置" —
    the weekly limit.
  - 1316 / 1317 "已达到 5 小时使用上限。主账号余额不足，无法使用超额按量付费。…"
    / "已达到 7 天使用上限。…" — team seats with overage enabled but no balance;
    1318–1321 are the spend-cap variants.
  - Neighbours: 1309 plan expired; 1302 concurrency limit; 1305 overload; 1113
    "您的账户已欠费，请充值后重试" (wrong key type per FAQ); 1313 fair-use throttling.
- z.ai English: 1308 "Usage limit reached for `{number}` `{unit}`. Your limit
  will reset at `{next_flush_time}`"; 1310 "Weekly/Monthly Limit Exhausted…" [ZERR][high].
- Body shape `{"error":{"code":"…","message":"…"}}` (from the documented 1001
  example) [ERR][high for the shape]; CR lists the same codes [community].
- Official guidance when out of quota: "When you run out of quota, watch for
  reset opportunities in the app" (ZH: "额度用完时可以留意端内的重置机会，见
  额度重置卡") [ZCUSE-EN][ZCCFG][high]. Docs: "需要等待下一个 5 小时周期恢复额度" [OV][high].
- deluo treats an HTTP 429 from the quota endpoint itself as rate limit or
  exhaustion, bridged with a cached value for at most 10 min [DL][low].
- A paid 加油包 changes the story (CP12): once the plan's five-hour or weekly
  credits are used up, pack credits are deducted automatically, so "exhausted"
  is only terminal when no pack is left — see 加油包 in section 1.
- The reset time printed inside the 429 text (`next_flush_time`) is Beijing
  wall time without a zone, on one careful measurement (CP20, section 5).
- Plan-state and risk-control strings of the console (expired, 封禁中) are in
  CP17, section 9.

### What the official client shows when the plan is exhausted (CP6) [high]

- `packages/ui/src/lib/providerBusinessError.ts`:
  `GLM_QUOTA_BANNER_BUSINESS_CODES = ["1308","1309","1310","1311","1313","1314","1315","1316","1317","1318","1319","1320","1321"]`
  with the comment "GLM API 1308/1309/1310/1311/1313-1321 都是额度、套餐或账号使用
  边界，不应被普通错误横幅盖住升级入口". These are the official client's quota
  banner codes; 1311 is "当前订阅套餐暂未开放 `${model_name}` 权限" [ERR].
- `packages/ui/src/v4/sessionQuotaBannerState.ts` + `ConversationQuotaBanner.tsx`:
  banner kind `provider-limited`, dismissible, does not block the composer,
  priority 45. Text = the server's own error message if present, else the generic
  "当前账户额度或套餐已达到使用限制。请升级或调整套餐后继续。". When the message
  contains three or more bracketed parts the second part is shown. Action
  button "升级"; a billing-discount pill can accompany it.
- Start Plan (trial) banners for comparison: very low at ≤ 10 % remaining
  ("{model} 套餐额度剩余 {percent}（{remaining} tokens）。"), exhausted not
  dismissible.

## 9. Other UI-relevant facts and output examples

- Official terms to reuse: 积分 (credit), 额度 (allowance), "5 小时积分",
  "周积分", "每 5 小时限额", "每周限额", "用量统计", "高峰时段", "非高峰时段" /
  "低峰期", "抵扣系数", "额度重置卡" / "用量重置卡", "套餐额度".
- ZCode rule: "计费和额度以套餐页为准" [ZCUSE][high]. Quota cards follow the
  selected plan source and are tagged personal or team [ZCCFG][high].
- Statusline output formats, verbatim (icons replaced by words in brackets):
  - deluo, remaining percent plus reset clock: `GLM Lite | 5h 91% | week 47% 11:10
    | reset 14:47`; bar `GLM Lite █████████░ 91% | W █████▒▒▒░░ 47% 11:10 | 14:47`;
    compact `GLM 5h 91% W 47% 11:10 | 14:47`; errors `GLM | auth expired`,
    `GLM | quota unavailable` [DLT][community].
  - wangjs-jacky, used percent: `GLM-5 │ Sess:160.0K │ Day:42.8M │ Mon:979.2M` /
    `5H ██░░░░░░ 22% │ MCP ███░░░░░ 28% │ Context █████░░░ 68% (200K)` [community].
  - Darkycl, used percent plus countdown: `[hourglass]5h 38% 1h22m | [calendar]7d
    62% 4d3h` [DK][community].
  - jeongsk: `[robot] <model> | Tokens: ███░░░░░░░ 28% (Resets in 1h 22m) | MCP: 3%`
    [JK-S][community].
    Correction (CP10): the numbers shown for Darkycl ("38% … 1h22m") and jeongsk
    ("28% …") were illustrative, not samples; only formats should be quoted for
    those two.
  - GLMeter, zh-CN: `5小时额度 ████████░░░░ 剩余 70%` / `↻ 重置 今天 19:20（17分后）`
    / `MCP 月额度 ██████████░░ 13/100 次` / `↩ 重置卡恢复5小时额度（×6 · 最早 10-01
    23:59 过期）`; alert text `[warning] 5小时额度剩余 1%（低于 5%），将于 今天 11:15
    重置（2小时29分后）`, or "额度未激活" when the window is idle [GLMETER][community].
  - Absolute credits: `5h 482/2,000` and `周 7,944/10,000` (remaining / total) [SW];
    codeburn dock card "Pro, 5-hour 5% (resets 3h 34m), Weekly 45%" [CB PR][community].
- Caution from the wild: glmcpTool colours the number as used but shortens its
  cache when `percentage <= 30` "额度低时缩短刷新间隔" — pin the used/remaining
  meaning with a self-check against `currentValue / usage` [WK][community].
- No official email or webhook about quota was found. Correction (CP6): the
  first draft also said "or banner"; ZCode does show an in-app quota banner
  (section 8).

### Official zh-CN / en-US UI strings (ZCode `packages/ui/src/i18n/locales/`) (CP5) [high]

Format: key — zh | en.

Usage panel (`sidebar.usage.plan.*`, `settings.usage.*`):
- title "剩余额度" | "Usage remaining"; settings title "剩余额度" | "Quota remaining";
  plan "编程套餐" | "Coding Plan"; "个人" | "Individual"; "团队" | "Team".
- "5 小时剩余" | "5-hour remaining"; "每周剩余" | "Weekly remaining"; "工具调用" |
  "Tool calls"; "ZCode MCP" ("ZCode 预置插件 MCP 每日合计额度" | "Daily aggregate
  quota for ZCode built-in plugin MCPs"); "重置 {time}" | "Resets {time}";
  "下次重置" | "Next reset".
- Legacy plan wording: "5 小时 Prompt 池已用 {percent}" | "5-hour prompt pool used
  {percent}"; "5 小时 Prompt 池" "{value} 次" | "{value} prompts"; "MCP / 工具月额度"
  "{value} 次/月" | "Monthly MCP/tool quota" "{value}/month"; "并发优先级" |
  "Concurrency priority".
- "套餐等级" | "Plan level"; "有效套餐" | "Active plan"; "暂无有效编程套餐" | "No
  active Coding Plan"; "{date} 到期" | "Expires {date}"; "套餐：{plan}" | "Plan: {plan}".
- States: "同步中..." | "Syncing..."; "已开通" | "Active"; "未开通" | "Not
  subscribed"; "未配置" | "Not configured"; "需要登录" | "Login required"; "加载中" |
  "Loading"; "异常" | "Error"; "暂无可展示的权益数据。" | "No available entitlement
  data yet."; "暂无可展示的额度明细。" | "Quota details unavailable."; "接口暂未返回
  可展示的额度项。" | "No Coding Plan quota was found. Confirm that the connected
  account has an active Coding Plan."
- Refresh: "刷新额度" | "Refresh quota"; "正在更新额度" | "Updating quota"; "额度已更新"
  | "Quota updated"; "可能网络原因，更新失败" | "Possible network issue"; "最近刷新
  时间：{time}" | "Last refreshed: {time}"; "来自额度接口" | "Synced from quota api".
- Disclaimer: "套餐额度为当前说明口径，平台策略可能调整，最新数值以用量说明页面
  为准。" | "Quota values follow the current usage guide and may change with
  platform policy."
- Errors: "无法读取用量统计。请稍后重试，或检查网络和供应商配置。" | "Unable to load
  usage stats. Try again later or check the network and provider configuration.";
  empty "还没有可展示的数据" | "No usage data yet".
- Page: "使用统计" | "Usage stats"; tabs "应用用量" | "App usage", "个人套餐" |
  "Individual Plan"; ranges "当日" | "Today", "近 7 日" | "Last 7 days", "近 30 日",
  "自定义" | "Custom"; metrics "积分消耗" | "Credits", "用量消耗" | "Usage"; "模型" |
  "Models", "工具" | "Tools"; "消耗总量" | "Total"; "活跃度" | "Activity"; "累计
  Token 数" | "Total tokens"; "峰值 Token 数" | "Peak tokens"; "累计使用时长" |
  "Total usage duration"; "当前连续天数" | "Current streak"; "最长连续天数" |
  "Longest streak"; "Cache 命中率" | "Cache hit rate"; "积分总数" | "Credits
  total"; "日均积分" | "Average daily credits"; "峰值时段" | "Peak hour"; "Token
  活动" | "Token activity" (每日 / 每周 / 累计 | Daily / Weekly / Cumulative);
  heat-map cell "{date}\n{tokens} tokens · {turns} 轮消息" | "… · {turns} messages";
  "系统健康度" | "System health"; "Max&Pro 高峰期平均 Decode 速度" | "Max&Pro peak
  average decode speed"; "Lite 高峰期平均 Decode 速度"; units "积分" | "credits",
  "tokens", durations 天 / 小时 / 分钟 / 秒 | d / h / m / s.
- Chat context panel (`chat.planUsage.*`): "每周额度" | "Weekly quota"; "MCP / 工具
  月用量" | "Monthly MCP / tool usage".

Reset cards (`codingPlan.quotaReset.*`):
- "获得{count}次重置额度" | "Get {count} reset quotas"; "{count} 次重置额度" | "{count}
  reset available"; "剩余 {time}" | "Expires in {time}"; "{time}后过期" | "Expires
  in {time}"; "最快 {time}后过期" | "Soonest expires in {time}"; "{count} 次" | "×{count}".
- Countdown units: "{days} 天 {hours} 小时" | "{days}d {hours}h"; "{hours} 小时
  {minutes} 分" | "{hours}h {minutes}m"; "{minutes} 分 {seconds} 秒" | "{minutes}m
  {seconds}s".
- Dialog "可重置额度" | "Resettable quota"; "剩余用量" | "Remaining quota"; "5 小时
  额度重置" | "5-hour quota reset"; "周额度重置" | "Weekly quota reset"; hint "会用掉
  1 次重置机会（{date}到期），重置后无法撤销。" | "This uses 1 reset (expires {date})
  and can't be undone."
- Button "重置" | "Reset"; confirm "重置 5 小时额度？" | "Reset your 5-hour quota?";
  "重置本周额度？" | "Reset this week's quota?"; "正在重置 5 小时额度…" | "Resetting
  5-hour quota…"; "重置成功" | "Reset successful"; "5 小时额度已重置" | "5-hour quota
  reset"; "周额度已重置" | "Weekly quota reset"; "已重置" | "Reset"; "{time} 已重置"
  | "Reset at {time}"; "重置失败，请重试" | "Reset failed. Please try again.";
  reminder "重置额度过期" | "Reset expires in", "关闭提醒" | "Dismiss reminder".

Exhaustion banner (`chat.quota.*`):
- "当前账户额度或套餐已达到使用限制。请升级或调整套餐后继续。" | "The current
  account quota or plan limit has been reached. Upgrade or adjust the plan to
  continue." Actions: "升级" | "Upgrade", "续期" | "Renew", "切换模型" | "Switch
  model", "切换供应商" | "Switch provider", "刷新额度" | "Refresh quota".

Plan card and purchase (`settings.modelProvider.codingPlan.*`, `…planCard.*`):
- "5h 用量" | "5h usage"; "续费 {date}" | "Renews {date}"; "当前套餐" | "Current";
  "升级套餐" | "Upgrade Plan"; "选择周期" | "Choose billing cycle"; "计费周期" |
  "Billing cycle"; "服务周期" | "Service period"; "本次应付" | "Due today"; "每{period}
  自动续费" | "Auto-renews every {period}"; "按「{price}/月」自动续费。" | "The
  subscription will auto-renew at {price}/month."; "支付前会刷新价格和优惠，最终金额
  以支付页确认为准。" | "Prices and discounts are refreshed before payment. Final
  amount is confirmed in the payment step."; "暂时售罄" | "Temporarily sold out".

### Other official console strings worth knowing (CP17) [high for the strings]

Source: console chunk `https://static.bigmodel.cn/wd-paas-front/js/boost-pack.0e256b3f.js`
(key CB-BUY; the checkpoint's heading called it "same chunk"). The top-up
dialog strings of this chunk are quoted under 加油包 in section 1, and its
history notice in section 2.
- Plan states: "当前生效", "焕新上线，当前套餐为历史版本，详见 套餐改版说明",
  "历史版本", "已过期", "您当前尚未订阅任何套餐", "生效中", "封禁中", "套餐封禁中，
  将于 {date} 解封", "永久封禁", "因违规使用导致套餐永久封禁，不可恢复。"
- Risk-control notices: "检测到账号存在多人使用行为，部分订阅权益已被限制。恢复
  正常使用后，系统限制将在2天后自动解除。" (also a 14-day variant); "…违规使用已
  导致套餐权益冻结（为期30天）。" for non-official use or "短时间内发起大量重复
  请求"; "…当前套餐权益已被封禁，无法恢复使用。"; "您好，当前账号已进入风险观测
  区间…". Account-rules popup: "任务在高峰期资源紧张时更易触发限流，系统将根据实时
  负载对调用频率进行限制。" and "使用非官方工具（包括 SDK 调用）属于违规行为，系统
  将视情况进行限流或封禁处理。"
- Cancellation: "关闭后您的订阅计划将于 {date} 失效，届时将不再自动续费"; survey
  reasons include "额度消耗太快", "生成速度过慢", "套餐性价比不足".
- Referral (CN rules): "好友通过您的专属链接完成有效订阅您可获得高达20%的奖励。
  其中包括：每单10%的基础赠金，以及每邀请满30人，额外获得此30单实付总额10%的
  奖励。" "好友通过邀请链接登录或注册，在72小时内首次完成套餐订阅。"
- Orders: "仅展示最近 100 条购买记录"; amounts split into "赠金：", "现金：",
  "第三方支付（微信/支付宝）：", "信用额度：". API keys: "最多创建 5 个 API key".

## Vocabulary check against GLOSSARY.md

No conflict. Usage Credit = 积分, Five-Hour Window and Weekly Cycle match the
official sentences, and "Peak Hours … consumption counts double" matches 1× vs
0.5×. Two nuances: official text uses 额度 for both the allowance and the card
name ("额度重置卡"), and the reset button is labelled "重置".

## Facts a UI can rely on

Merged state on 2026-11-26. Rows that the checkpoint added or changed name
their CP; the other rows are the first draft's.

| Fact | Value | Source |
|---|---|---|
| Credit unit and official name | 积分 ("Credits" on z.ai) | OV, ZOV [high] |
| Five-Hour / Weekly credits | Lite 2,000 / 10,000; Pro 12,000 / 60,000; Max 28,000 / 140,000 | OV [high] |
| Weekly = 5 × five-hour | every tier | computed [high] |
| List price CN, ¥/mo | 118 / 538 / 1,078; ×0.8 quarterly, ×0.7 yearly | PLAN [high] |
| CN renewal charge (CP21) | `renewAmount` = `salePrice × monthStep`: the 8折 / 7折 are standing prices of the continuous quarterly and yearly plans, not first-period-only offers | PLAN [high] |
| List price z.ai, $/mo | 18 / 80 / 168; −20% quarterly, −30% yearly | ZSUB [high] |
| Paid top-up 加油包 (CP12) | 10k / 30k / 70k 积分; used automatically once the 5-hour or weekly credits are used up; valid 2 months; at most 3 per calendar month per account; personal plans only; leaves the plan's limits and reset cycle unchanged | BP, BPT [high] |
| Trial card (CP15) | "领取 7 天免费体验卡", "每张体验卡包含 2000 体验积分" | CB-TRIAL [high for the strings], FAQ [high] |
| Five-Hour Window | dynamic; resets 5 h after consumption; not wall-clock aligned | OV [high] |
| Idle Five-Hour Window (CP7, CP18, CP20) | an unused window has no `nextResetTime`; a new window opens with the next prompt — never fabricate a reset time | ZC [high]; GLMETER note, ClaudeBar and quartermaster captures [community] |
| Weekly Cycle | 7 days from order time; renewal keeps the anchor | OV, ZFAQ [high] |
| Weekly Cycle re-anchor | a Reset Card restarts that limit's cycle at the moment of use: "使用重置卡后，会同时刷新该额度的重置周期，即从使用时刻起重新计算下一个重置时间点。" | FAQ [high] |
| Window start and reset instant | `nextResetTime` (epoch ms); start = reset − 5 h / − 7 d | CB, OU [high / derived] |
| `percentage` meaning | USED percent; remaining = 100 − percentage | CB, ZC2, DL [high] |
| `percentage` precision (CP18) | approximate, not a plain rounding of the printed integers (14.6 → 14, 0.28 → 1); prefer `currentValue / usage` when both exist | pi-toolkit capture [community] |
| Direction per surface (CP13, CP4) | web console shows used percent ("已使用"); ZCode shows remaining ("5 小时剩余"), with one decimal below 10 % | CB-BOOST, ZC [high] |
| Warning threshold (CP13) | console bar switches to the warning colour at 80 % used (`USAGE_DANGER_THRESHOLD: 80`) | CB-BOOST [high] |
| Reset time display in ZCode (CP4) | today → `HH:mm`; any other day → month and day only; nothing when `nextResetTime` is missing | ZC [high] |
| Official duration strings (CP5) | ZCode countdown: "{days} 天 {hours} 小时", "{hours} 小时 {minutes} 分", "{minutes} 分 {seconds} 秒"; usage-stats units 天 / 小时 / 分钟 / 秒 (EN: d / h / m / s) | ZC [high] |
| Absolute credits | `usage`, `currentValue`, `remaining` on `CREDIT_LIMIT` rows | CB, OC [high] |
| Limit codes | `unit` 3 hour, 6 week, 5 month; `type` CREDIT_LIMIT / TOKENS_LIMIT / TIME_LIMIT | CB, OCU, ZC1 [high] |
| Classify by `unit` (CP4, CP19) | `type` and `number` are not a contract (weekly `number` seen as 1 and 7): 3 = five-hour, 6 = weekly, 5 = month; never classify by array order or by reset-time order | ZC, ZC1, cc-switch [high] |
| Plan level | `data.level` = `lite` / `pro` / `max` | CB [high] |
| Auth header (CP1) | bare API key: official client code and comment; `Bearer` only community-reported as working | PLUGIN-SRC, ZC [high]; OC, GLMETER, GAR [community][medium] |
| Team plan request (CP1) | `?type=2` plus `bigmodel-organization` and `bigmodel-project` headers; `credit-usage/*` take `type=3` for teams | ZC [high] |
| Success test (CP1, CP14) | quota: `success !== false` and `code` absent, 0 or 200; reset use: `code === 200 && success === true` | ZC, CB-RESET [high] |
| Official client refresh (CP3) | no periodic polling; fetched when a usage surface is opened or hovered, 1-minute freshness window; failure backoff 30 / 60 / 120 / 300 s | ZC [high] |
| Peak Hours | Mon–Fri 14:00–18:00 UTC+8; model calls 1× then, 0.5× otherwise | OV [high] |
| Weekends | off-peak all day | REV [high] |
| Flash promo | coefficients halved 2026-11-24 → 2026-12-24 | OV [high] |
| Idle-time task (CP9) | ZCode "闲时任务" runs on a separate free pool in server-side low-peak windows ("默认 00:00-08:00 + 12:00-14:00，Asia/Shanghai") | ZC [high] |
| Exhaustion | HTTP 429, code 1308 (window) or 1310 (weekly); no balance billing | ERR, OV [high] |
| Reset time in the 429 text (CP20) | `next_flush_time` is Beijing wall time without a zone — one careful measurement | quartermaster [community][medium] |
| Exhaustion banner in ZCode (CP6) | business codes 1308–1311 and 1313–1321; text "当前账户额度或套餐已达到使用限制。请升级或调整套餐后继续。"; dismissible, does not block the composer | ZC [high] |
| Reset Card kinds | 5 小时限额重置 and 周限额重置; weekly also refills 5-hour | FAQ [high] |
| Reset Card use | restores to full, restarts that cycle, cannot be undone | FAQ, CB-APP [high] |
| Reset Card validity | per card, `expireTime` in UTC+8; expires automatically | FAQ, MP [high] |
| Reset Card availability | campaign grants only; shown on the usage page | FAQ [high] |
| Reset Card record (CP14) | `{recordId, expireTime, grantType, available}` in `fiveHourResets[]` / `weekResets[]`; echo the record's own `grantType`; `requestId` is the idempotency key | CB-RESET, MP, JO [high] |
| Usage data freshness | team page "约延迟10分钟"; personal refresh time shown | CB-ENT, SHOT1 [high] |
| Max API keys per account (CP17) | "最多创建 5 个 API key" | CB-BUY [high for the string] |

## Could not verify

One consolidated list. Items keep the numbers of the first draft's list, so a
reader of that draft can follow; the numbers of resolved items are missing from
the sequence, and each resolved item is named once further down. Questions
raised by the checkpoint continue from 21.

1. Billing-month length (calendar vs 30 days) — changes the prorated ¥/credit.
   Narrowed, not closed: TERMS prorates a monthly plan as 4 natural weeks for
   refunds (CP10), and the console's fallback adds one calendar month to the
   purchase time (CP16); the arithmetic in section 7 stays on 30 days.

2. GLM-5.4 pay-as-you-go price — not published; its API is not open.

3. Whether MCP tool calls get the off-peak 50%.

4. Whether weekday public holidays count as peak.

5. Whether mid-window usage extends the Five-Hour Window (fixed vs sliding).
   CP7 confirms only that a new window opens with the next prompt, and
   cc-switch's comment says "5 小时滚动窗口" without detail (CP19).

6. Whether a plan upgrade re-anchors the Weekly Cycle.

7. An explicit no-rollover sentence for subscription credits. CP12 quotes one
   for paid 加油包 only ("到期后未使用的额度自动作废").

8. The logged-in web console usage page as rendered (reconstructed from the
   console bundle and ZCode screenshots). CP13 adds the card layout read from
   the console code; the page was still not viewed while logged in.

10. The official rule for Reset Card validity length, and tier-specific cards.

11. `grantType` on bigmodel.cn (required or not; `GLOBAL` vs `DIRECT`).
    Narrowed: the CN console sends the field, taken from the chosen record
    (CP14), but whether the server rejects an omitted value is still not shown
    by any source; GRC and GAR send none — no failure is reported and success is
    not independently confirmed (CP10).

12. `percentage` rounding (floor vs round) and whether `currentValue` is ever
    fractional in real payloads. Narrowed: one capture prints 14.6 % as `14`
    but 0.28 % as `1`, so `percentage` is not a plain rounding of the printed
    integers (CP18); the rule itself is still unknown.

15. Whether one key works on both hosts (ZC1 says yes, OU and NL say no).
    CP18 adds pi-toolkit's "海外，同 key 同数据" for api.z.ai.

16. The "每周三 09:00" weekly reset for seats (one source). The team-plan
    variant that shared this item in the first draft is resolved (CP1, below).

17. Which tier individual developers actually buy (only the "最受欢迎" badge).

18. Past promotions (z.ai 9 折, Hangzhou subsidy) and linux.do threads, which
    were behind a bot challenge. CP21 adds only the sales-page flag
    `hasHzSubsidyDiscount`.

20. Any official quota email, webhook or banner. No email or webhook was
    found; the one official banner recorded is ZCode's in-app quota banner
    (CP6).

Questions raised by the checkpoint:

21. Whether `quota/limit` reflects 加油包 usage — not stated (CP12); a user
    holding packs keeps working past 100 %.

22. 加油包 prices and 消耗比例 — "加油包的规格、额度、消耗比例及价格以购买时页面
    展示为准" [BPT]; not published in the docs (CP12).

23. The `unit` code of a monthly credit window is unsettled (CP18): `unit` 4
    with `number` 30 (deluo, imhcode) and `unit` 7 (ClaudeBar) are also
    reported; only 3, 5 and 6 are confirmed by official code.

24. The verbatim source lines behind the first draft's three condensed code
    quotes (CP10): they are not in this report and were not fetched for the
    merge.

25. Leads found by code search, not yet read (CP11). Some were read afterwards
    and are quoted in CP18–CP20 (section 5):
   Fixtures and implementations that handle `CREDIT_LIMIT` (for cross-checking
   field shapes): TopiCsarno/yapcap `fixtures/zai/credit_limit.json`; puritysb/AgentDeck
   `shared/zai-quota-vectors.json`; steipete/CodexBar `TestsPlugin/ZaiPluginResetTests.swift`;
   opgginc/opencode-bar `CopilotMonitorTests/ZaiCodingPlanProviderTests.swift`; Seaony/CodeEdge
   `CodeEdgeTests/ZaiUsageTests.swift`; burakgon/ai-usage-menubar `AIUsageTests/ZAITests.swift`;
   robinebers/openusage `Sources/OpenUsage/Providers/ZAI/ZAIUsageMapper.swift`;
   janekbaraniewski/openusage `internal/providers/zai/monitor_helpers.go`; farion1231/cc-switch
   `src-tauri/src/services/coding_plan.rs`; Calcium-Ion/AstrLink `core/internal/codingplan/usage.go`;
   Newbluecake/pi-toolkit `docs/dev/quota/quota-requirements.md`; tddworks/ClaudeBar
   `docs/providers/zai/design.md`; M-Nabeegh/NabBar `docs/providers/zai/design.md`;
   durandom/token-burn `docs/PROVIDERS.md`; legiosai/quartermaster `BITACORA.md`;
   Adolanium/hermes-resetwatch `probe.py`; lichong-a/zhipu-codeing-plan-monitor
   `src-tauri/src/parser.rs`; yetone/magpie `internal/provider/zcode_team.go`.

Resolved by the checkpoint and therefore dropped from the list above:

- 9, the exact screen text official clients show when exhausted — CP6: ZCode's
  quota banner, its trigger codes and its texts.
- 13, `nextResetTime` behaviour for an idle window on the credit plan — CP7
  (official client comment: a new window starts with the next prompt), with
  further captures in CP18 and CP20.
- 14, response schemas of `credit-usage/activity`, `credit-usage/usage-detail`
  and `model-performance-day` — CP2, the official mapper types. (CP2's own text
  calls this "item 13".)
- 16, first half — the team-plan variant (`?type=2` plus the organization and
  project headers) — CP1, the official client's request code; CP2 cites the
  same resolution. The "每周三 09:00" half stays open above.
- 19, whether `Bearer` is really rejected on `quota/limit` — CP1 settles what to
  send: the bare key, per the official code and its comment; `Bearer` remains
  only community-reported as working.
- Raised by CP16 itself: whether the 8折 / 7折 are introductory prices — CP21:
  standing prices, because `renewAmount` equals the discounted
  `salePrice × monthStep`.

## Official zh-CN UI strings a designer can reuse

Gathered from the sections above: official wording only, with the surface that
shows it and the source key. Placeholders are the products' own.

| Area | zh-CN string | Shown on | Source |
|---|---|---|---|
| Usage | "剩余额度" · "使用统计" · "最近刷新时间：{time}" · "刷新额度" · "正在更新额度" · "额度已更新" · "可能网络原因，更新失败" · "来自额度接口" | ZCode usage panel and its header | ZC, SHOT1 |
| Usage | "套餐额度为当前说明口径，平台策略可能调整，最新数值以用量说明页面为准。" | ZCode disclaimer | ZC |
| Usage | "5 小时剩余" · "每周剩余" · "工具调用" · "ZCode MCP" · "重置 {time}" · "下次重置" | ZCode quota cards (remaining percent) | ZC, SHOT1 |
| Usage | "5小时额度" · "周额度" · "已使用" · "积分" · "重置时间：{time}" | web console quota cards (used percent) | CB-QUOTA, CB-BOOST |
| Usage | "MCP每月额度" · "网络搜索、网页读取、开源仓库 MCP 每月共享额度" · "次" | legacy rows on the web console | CB-QUOTA |
| Usage | "低峰期福利" · "旗舰模型在非高峰时段，享受0.5倍积分消耗。详见用量说明" · "高峰期：周一至周五 14:00～18:00 (UTC+8)" | console tooltip on Peak Hours | CB-QUOTA |
| Usage | "用量统计" · "套餐概览" · "用量额度查询失败，请刷新重试" · "套餐状态查询失败，请刷新重试" · "暂无套餐" | web console usage page and its errors | OV, CB-PAGE |
| Usage | "积分消耗" · "用量消耗" · "模型" · "工具" · "消耗总量" · "Cache 命中率" · "积分总数" · "日均积分" | usage trend | ZC, SHOT2 |
| Usage | "活跃度" · "累计 Token 数" · "峰值 Token 数" · "累计使用时长" · "当前连续天数" · "最长连续天数" · "峰值时段" · "Token 活动" | activity section | ZC, SHOT1 |
| Usage | "系统健康度" · "Max&Pro 高峰期平均 Decode 速度" · "Lite 高峰期平均 Decode 速度" | system health | ZC, SHOT3 |
| Usage | "当日" · "近 7 日" · "近 30 日" · "自定义" | usage-stats ranges | ZC |
| Plan | "套餐：{plan}" · "套餐等级" · "有效套餐" · "暂无有效编程套餐" · "{date} 到期" · "5h 用量" · "续费 {date}" | ZCode plan card | ZC |
| Plan | "同步中..." · "已开通" · "未开通" · "未配置" · "需要登录" · "加载中" · "异常" | ZCode quota states | ZC |
| Plan | "接口暂未返回可展示的额度项。" · "暂无可展示的额度明细。" · "暂无可展示的权益数据。" | ZCode empty states | ZC |
| Plan | "当前生效" · "生效中" · "历史版本" · "已过期" · "您当前尚未订阅任何套餐" | console plan states | CB-BUY |
| Plan | "封禁中" · "套餐封禁中，将于 {date} 解封" · "永久封禁" · "因违规使用导致套餐永久封禁，不可恢复。" | console plan states | CB-BUY |
| Plan | "您的套餐已过期，当前用量看板仅支持查看历史用量记录，暂无法继续使用套餐内服务。请及时续费，续费成功后即可恢复相关服务的使用。" · "立即续费" | usage page of an expired plan | CB-USAGE |
| Duration | "{days} 天 {hours} 小时" · "{hours} 小时 {minutes} 分" · "{minutes} 分 {seconds} 秒" | reset-card countdown (EN: "{days}d {hours}h" and so on) | ZC |
| Duration | 天 · 小时 · 分钟 · 秒 | usage-duration units (EN: d · h · m · s) | ZC |
| Reset | "额度用完时可以留意端内的重置机会，见额度重置卡" | official guidance when out of quota | ZCUSE-EN |
| Reset card | "获得{count}次重置额度" · "{count} 次重置额度" · "剩余 {time}" · "{time}后过期" · "最快 {time}后过期" · "{count} 次" | ZCode reset badge (screenshot: "获得8次重置额度") | ZC, SHOT1 |
| Reset card | "可重置额度" · "剩余用量" · "5 小时额度重置" · "周额度重置" · "会用掉 1 次重置机会（{date}到期），重置后无法撤销。" | ZCode reset dialog | ZC |
| Reset card | "重置" · "重置 5 小时额度？" · "重置本周额度？" · "正在重置 5 小时额度…" | ZCode reset button and confirmation | ZC |
| Reset card | "重置成功" · "5 小时额度已重置" · "周额度已重置" · "已重置" · "{time} 已重置" · "重置额度过期" · "关闭提醒" | ZCode reset results and reminder | ZC |
| Reset card | "用量重置卡" · "{count}次未使用" · "重置额度" · "重置管理" · "有效期至 {time}" | web console reset card | CB-APP |
| Reset card | "可用{count}次" · "将立即恢复你的「{quota}」，本次操作无法撤销" · "无需重置" · "当前额度充足，无需重置" · "仅展示未使用或近 7 天已过期的重置次数" | web console reset chips and confirmations | CB-APP |
| Reset card | "优先" | soonest-expiring record | CB-ZAI |
| Reset card | "额度重置卡" · "5 小时限额重置" · "周限额重置" | official doc terms | FAQ |
| 加油包 | "加油包" · "{n}个未使用" · "已购记录" · "立即购买" · "{n}% 已使用" · "积分 {used}/{total}" · "到期时间：{YYYY-MM-DD HH:mm}" | console 加油包 card | CB-BOOST |
| 加油包 | "套餐额度（5小时/周）耗尽后，将自动使用加油包额度。默认优先使用即将过期的加油包。详情查看 加油包使用规则" | console card tooltip | CB-BOOST |
| 加油包 | "0个 可使用" · "套餐周/5小时额度耗尽后，将自动使用加油包积分。" | console card, empty state | CB-BOOST |
| 加油包 | "购买加油包" · "本月还可购买 {n} 个" · "本月购买数量已达上限" | purchase dialog | CB-BUY |
| 加油包 | "使用中" · "已用尽" · "已过期" · "已退款" · "生效中" · "已失效" | pack records ("我的加油包") | CB-BUY |
| Exhaustion | "当前账户额度或套餐已达到使用限制。请升级或调整套餐后继续。" | ZCode quota banner (the server's own message is shown when present) | ZC |
| Exhaustion | "升级" · "续期" · "切换模型" · "切换供应商" · "刷新额度" | ZCode banner actions | ZC |
| Exhaustion | "{model} 套餐额度剩余 {percent}（{remaining} tokens）。" | ZCode Start Plan banner at ≤ 10 % remaining | ZC |
| Exhaustion | "已达到 `${number} ${unit}` 的使用上限。您的限额将在 `${next_flush_time}` 重置" | API error 1308 | ERR |
| Exhaustion | "您已达到每周/每月使用上限，您的限额将在 `${next_flush_time}` 重置" | API error 1310 | ERR |
| Exhaustion | "当套餐额度耗尽后，需要等待下一个 5 小时周期恢复额度，系统不会继续消耗您的其他资源包/账户余额。" | usage doc | OV |
| Error | "重置失败，请重试" · "指定的重置次数不可用，请刷新后重试" | reset failures (ZCode · console) | ZC, CB-RESET |
| Error | "无法读取用量统计。请稍后重试，或检查网络和供应商配置。" · "还没有可展示的数据" | ZCode usage-stats error and empty state | ZC |
| Error | "数据非实时，约延迟10分钟。" | team usage page | CB-ENT |
| Error | "令牌已过期或验证不正确" · "当前用户不存在 coding plan" · "没有资格" | quota endpoint (code 401 · no plan) | OC-DOC, ZC1, ZC |
| Error | "当前订阅套餐暂未开放 `${model_name}` 权限" · "您的账户已欠费，请充值后重试" | API errors 1311 · 1113 | ERR |
| Error | "仅企业主账号可查询企业汇总数据" | credit-usage called with the team `type=2` instead of `3` | ZC |
| Error | "闲时任务额度已用完，请稍后再试。" | idle-time task limit | ZC |
| Error | "检测到账号存在多人使用行为，部分订阅权益已被限制。恢复正常使用后，系统限制将在2天后自动解除。" | console risk-control notice (also a 14-day variant) | CB-BUY |
| Error | "任务在高峰期资源紧张时更易触发限流，系统将根据实时负载对调用频率进行限制。" | account-rules popup | CB-BUY |
