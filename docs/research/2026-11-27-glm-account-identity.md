# Research: what a GLM Coding Plan API key reveals about its account

Status: complete. Research ran 2026-11-27 and was resumed the same evening
after a quota interruption (error 1308); the first pass had gathered the
material for sections 1 and 2 without writing any of it, so all four sections
were written after the resume. Nothing below was obtained by calling the GLM
API.

Every claim carries a source key (resolved in "Source keys") and a confidence
tag: **high** = read in the owner's own documentation or source code; **medium**
= several independent first-hand reports agree, or an official source implies
it; **low** = a single report or an inference. [community] marks non-official
evidence. "Could not verify" items are listed at the end.

Method: GitHub code, issue and repository search through the authenticated
`gh` CLI; official documentation on docs.bigmodel.cn read as Markdown; the
public JavaScript bundles the bigmodel.cn web console shipped on 2026-11-27,
read as text to recover its key-creation dialog, key table, API paths and
masking helpers ("console bundle" below: official wording and behaviour, but
undocumented); the two official Python SDK wheels on PyPI, listed and searched
as text without being installed or imported. Downloaded files were kept in
separate new directories under `%TEMP%`, the two check scripts lived in another
directory and ran with `python -I`, and every console string quoted below was
checked character by character against the downloaded bundle. No GLM API key
was available, so no authenticated endpoint was called, no account was created
and nothing was signed up for.

## Source keys

- ZC — the official ZCode client source, `https://github.com/zai-org/ZCode`, commit
  `a4b44451…` (pushed 2026-11-23), read 2026-11-27. Paths are cited by short key:
  ZC-QM `packages/services/src/usage-stats/providers/bigmodelUsageQuotaMapper.ts`;
  ZC-QP `…/usage-stats/providers/bigmodelUsageQuotaProvider.ts`;
  ZC-SUB `…/usage-stats/providers/bigmodelSubscriptionProvider.ts`;
  ZC-ENT `packages/services/src/bigmodel/codingPlanEntitlement.ts`;
  ZC-OAUTH-BM `packages/services/src/oauth/providers/bigmodelProviderAdapter.ts`;
  ZC-OAUTH-CFG `…/oauth/providers/bigmodelProviderConfig.ts`;
  ZC-OAUTH-ZAI `…/oauth/providers/zaiProviderAdapter.ts`;
  ZC-OAUTHDOC `docs/oauth/oauth-multi-provider-implementation.md`;
  ZC-EP `packages/shared/src/zcodeEndpoint.ts`;
  ZC-PAT `packages/shared/src/project-access-token-client.ts`;
  ZC-SCENE `packages/shared/src/api-key-usage-scene.ts`;
  ZC-TEAMKEY `packages/services/src/bigmodel/teamPlanApiKey.ts`;
  ZC-AVAIL `packages/services/src/model-provider/codingPlanProviderAvailability.ts`;
  ZC-E2E `packages/desktop/wdio.conf.ts` (end-to-end mock server, i.e. the
  response shapes the official client is tested against);
  ZC-SYM `docs/coding-plan/zai-bigmodel-team-plan-symmetry.md`.
- Official docs on `https://docs.bigmodel.cn/`, read as Markdown 2026-11-27:
  DOC-KEYMGT `cn/coding-plan/notice/api-key-management.md` ("API Key 分类管理说明");
  DOC-QS `cn/guide/start/quick-start.md`; DOC-FAQ `cn/coding-plan/faq.md`;
  DOC-TERMS `cn/terms/subscription-agreement.md`.
- First-hand captures and client code on GitHub, fetched 2026-11-27: CB
  getagentseal/codeburn comment
  `https://github.com/getagentseal/codeburn/pull/1347#issuecomment-5688939135`;
  AIT justoeu/ai-taskbar `docs/SDD-zai-quota-reset.md`; MAG yetone/magpie
  `internal/provider/zhipu_resets_test.go` (the capture of its issue #1191);
  OUCN cogine-ai/OpenUsageCN `docs/providers/zai.md`; ZAU LogicIncZo/zai-usage
  `zai-usage.ts`; CCL-ZAI caidaoli/ccLoad `internal/zaiauth/service.go`.
- Console bundles (official wording and behaviour, undocumented), prefix
  `https://static.bigmodel.cn/wd-paas-front/js/`, read 2026-11-27 — the build
  served that day; it differs from the build the 2026-11-25 report read
  (`app.e8ac4003.js`): CON-APP `app.d75ef65b.js` (routes, the key API module,
  zh-CN strings, `USAGE_SCENE`, `sliceString`); CON-RT `runtime.62b10cd7.js`
  (chunk map); CON-PER `apikey-coding-plan-personal.d40978ea.js`; CON-TEAM
  `apikey-coding-plan-enterprise.34637406.js`; CON-STD `apikey-platform.1be8f7b4.js`;
  CON-SHARED `9474.683f2ad8.js` (`CreateApiKeyDialog`, `ApiKeyCreatedSuccess`,
  `ApiKeyCompatTag`).
- Key format as detected by third-party secret scanners [community], read
  2026-11-27 through GitHub code search: volcengine/OpenViking
  `crates/ragfs/src/privacy_extractor_rules.json`; praetorian-inc/titus
  `pkg/rule/rules/zhipu.yml`; evenfire-ai/evenfire `mcp-host/src/workflow/workflowService.ts`;
  kravchenski/switchyard `src/providers/key-adapters.ts`; chu0119/DarkForest-Hunter
  `providers.py`.
- Tools read for section 3 (source code, fetched 2026-11-27). CBAR steipete/CodexBar
  commit `a26ca57b…`: `Sources/CodexBar/Settings/SettingsStore+TokenAccounts.swift`
  (CBAR-ADD), `Sources/CodexBarCore/TokenAccounts.swift` (CBAR-MODEL),
  `Sources/CodexBarCore/Providers/Zai/ZaiProviderDescriptor.swift` (CBAR-DESC),
  `Sources/CodexBar/StatusItem/StatusItemController+SwitcherViews.swift` (CBAR-SWITCH),
  `Sources/CodexBarCore/Resources/Plugins/zai.js` (CBAR-JS), `docs/zai.md` (CBAR-DOC).
  CBA hyunnnchoi/CodexBar-android commit `1811d1fe…`: `AiService.kt`, `ServiceCard.kt`.
  CCS farion1231/cc-switch commit `078ea4a8…`: `docs/user-manual/zh/2-providers/2.5-usage-query.md`
  (CCS-MAN), `src/components/SubscriptionQuotaFooter.tsx` (CCS-FOOT),
  `src/config/piProviderPresets.ts` (CCS-PRESET). QT nguyenphutrong/quotio commit
  `3b797f02…`: `GLMAPIKeySheet.swift`, `CustomProviderModels.swift`, `AccountModels.swift`,
  `SensitiveAccountText.swift`. OMS vbgate/opencode-mystatus commit `196eed38…`:
  `plugin/lib/zhipu.ts`, `plugin/lib/utils.ts`, `plugin/lib/i18n.ts`. ZPX
  genevatrkassulkusc82-collab/zcode-proxy `oauth.go`. CCL caidaoli/ccLoad
  `internal/util/apikeys.go`.
- Examples for section 4: TCCLI TencentCloud/tencentcloud-cli commit `64ffcd5c…`,
  `tccli/examples/ess/v20201111/DescribeSingleSignOnEmployees.md` (the example
  output of Tencent Cloud's own CLI documentation); CCS-DSH farion1231/cc-switch
  `src-tauri/src/services/dsh_account.rs`; plus CON-APP (above).
- FB1608 `https://github.com/zai-org/feedback/issues/1608` — a user report on
  the vendor's official feedback tracker (2026-11-21, open when read), with one
  further user's comment (2026-11-23). [community], but filed with the vendor.
- SDK-PY — the vendor's own Python packages on PyPI, read 2026-11-27 as text
  inside the downloaded wheels (never installed or imported): `zai_sdk` 0.2.3
  (`zai/core/_jwt_token.py`, 140 Python files) and `zhipuai` 2.1.5.20250825
  (138 Python files).

## 1. Identity in API responses

### 1.1 `GET /api/monitor/usage/quota/limit`: the complete body has no identity

Recorded real response (z.ai, Pro account, posted 2026-09-15), verbatim [CB]
[community][high — the author's own recording, and it agrees with the official
type in ZC-QM]:

```json
{
  "code": 200,
  "msg": "Operation successful",
  "data": {
    "limits": [
      {
        "type": "CREDIT_LIMIT",
        "unit": 3,
        "number": 5,
        "usage": 12000,
        "currentValue": 657,
        "remaining": 11342,
        "percentage": 5,
        "nextResetTime": 1789523594808
      },
      {
        "type": "CREDIT_LIMIT",
        "unit": 6,
        "number": 1,
        "usage": 60000,
        "currentValue": 27288,
        "remaining": 32711,
        "percentage": 45,
        "nextResetTime": 1789899227973
      }
    ],
    "level": "pro"
  },
  "success": true
}
```

- The same comment states the consequence in the author's words: "the response
  carries no account identity (`data` is only `limits` + `level`), so
  same-account duplication can't be detected — two credentials for one z.ai
  account would render the same numbers twice." [CB][community][high for the
  report]
- The official client's type has the same shape and nothing else:
  `BigModelUsageQuotaPayload { level?: string; limits?: BigModelUsageQuotaLimitPayload[] }`,
  where a limit is `{ type, unit, number, usage, currentValue, remaining,
  percentage, nextResetTime, usageDetails?: Array<{ modelCode?, displayName?,
  usage? }> }` [ZC-QM][high].
- Complete field list of a success body: `code`, `msg`, `success`, `data.level`,
  `data.limits[]` with `type`, `unit`, `number`, `usage`, `currentValue`,
  `remaining`, `percentage`, `nextResetTime`, `usageDetails[]`. The bigmodel.cn
  backend also answers with `code: 0` and the message "操作成功" — official
  comment: "BigModel monitor/quota 后端存在 code=0 且 msg=“操作成功”的成功响应"
  [ZC-QP][high].
- Identity fields in it: none. The only account-level value is `data.level`
  (`lite` / `pro` / `max`), a plan tier code — not a nickname, phone, user id,
  plan name or key name [CB][ZC-QM][high].
- So two keys of one account return the same numbers in the same shape: the
  bodies are identical, and this endpoint cannot tell the account's keys apart
  [CB][inference from the recording, medium].

### 1.2 Sibling endpoints that accept the API key

| Endpoint (GET, `Authorization: <API key>`) | Account-level fields it returns | Label usable? | Source |
|---|---|---|---|
| `/api/biz/subscription/list` | `customerId`, `id`, `productId`, `productName`, `description`, `status`, `purchaseTime`, `valid`, `autoRenew`, `initialPrice`, `actualPrice`, `currentPeriod`, `currentRenewTime`, `nextRenewTime`, `billingCycle`, `inCurrentPeriod`, `paymentChannel` | plan/package name (`productName`), account id (`customerId`) | ZC-ENT, ZC-QM [high for the fields the official code reads]; OUCN [community][medium] |
| `/api/biz/customer-package-reset/list?targetType=PERSONAL` | `customerId`, `targetType`, `organizationId`, `projectId`, `lastFiveHourResetTime`, `lastWeekResetTime`, `fiveHourResets[]`, `weekResets[]` | account id (`customerId`) only | AIT (z.ai, measured 2026-11-21), MAG (bigmodel.cn capture) [community][medium] |
| `/api/monitor/usage/model-usage`, `/tool-usage`, `/model-performance-day`, `/api/monitor/credit-usage/activity`, `/usage-detail` | none (usage series, model and tool names) | no | official mapper types, recorded in the earlier report `2026-11-25-glm-coding-plan-ui-facts.md` (CP2) [high] |
| `/api/platform-charge-zai/bill/day?customerId=…` (z.ai) | billing rows (`billingNo`, `apiKey`, `packageName`, model and cost fields) | no | ZAU [community][low] |
| `/api/biz/account/query-customer-account-report` (`www.bigmodel.cn`) | `availableBalance` (fallback `balance`), `rechargeAmount`, `giveAmount`, `totalSpendAmount` — money only | no | CBAR-JS [community][medium]; field list also in `steipete/CodexBar#4796` |

Recorded subscription list (z.ai, `Bearer <api_key>`) [OUCN][community][medium —
one pasted sample; field names agree with the official type in ZC-QM, which
reads `productId`, `productName`, `status`, `inCurrentPeriod`, `purchaseTime`,
`valid`, `autoRenew`, `currentRenewTime`, `nextRenewTime`, `billingCycle`]:

```json
{
  "code": 200,
  "data": [
    {
      "id": "169359",
      "customerId": "71321768207710758",
      "productName": "GLM Coding Max",
      "description": "-All Pro plan benefits\n-4× Pro plan usage...",
      "status": "VALID",
      "purchaseTime": "2026-01-12 16:55:13",
      "valid": "2026-02-12 16:55:13-2026-03-12 16:55:13",
      "autoRenew": 1,
      "initialPrice": 30.0,
      "actualPrice": 30.0,
      "currentPeriod": 2,
      "currentRenewTime": "2026-01-12",
      "nextRenewTime": "2026-02-12",
      "billingCycle": "monthly",
      "inCurrentPeriod": true,
      "paymentChannel": "STRIPE"
    }
  ],
  "success": true
}
```

- "订阅列表包含异构商品" (the subscription list contains heterogeneous
  products) — a client must pick the row whose `productId` or `productName`
  contains "coding" and whose `status === "VALID" && inCurrentPeriod === true`
  [ZC-ENT][high]. So `productName` is the name of a product, e.g. "GLM Coding
  Max"; it is the plan, not the account, and every account on the same tier
  shows the same string.
- Team plans use `/api/biz/team/subscribe/product/querySubscribeDetail`
  instead, with `hasSubscription`, `status`, `memberGrantStatus`, `productId`,
  `productName`, `subscribeEndTime`, `subscribePeriod` [ZC-ENT][high].

Recorded reset-card list, z.ai, called with the app's API key on 2026-11-21
[AIT][community][high for the report — the author's own measurement]:

```json
{"code":200,"msg":"Operation successful","success":true,
 "data":{"customerId":…,"targetType":"PERSONAL","organizationId":null,"projectId":null,
         "lastFiveHourResetTime":null,"lastWeekResetTime":null,
         "fiveHourResets":[],
         "weekResets":[{"recordId":9,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}, …]}}
```

The same call on bigmodel.cn, as captured by a user and redacted by the
maintainer ("the account and record ids and times redacted there") [MAG]
[community][medium]:

```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "customerId": 0,
    "targetType": "PERSONAL",
    "organizationId": null,
    "projectId": null,
    "lastFiveHourResetTime": "2026-10-06 21:14:03",
    "lastWeekResetTime": null,
    "fiveHourResets": [
      { "recordId": 0, "grantType": "DIRECT", "expireTime": "2026-11-02 23:59:59", "available": true }
    ],
    "weekResets": [
      { "recordId": 0, "grantType": "DIRECT", "expireTime": "2026-10-30 23:59:59", "available": true }
    ]
  },
  "success": true
}
```

- `customerId` is the only account identifier any API-key endpoint was found to
  return. It is a 17-digit number (the sample above prints `71321768207710758`),
  which is not a phone number and nothing an owner recognises [OUCN][ZAU]
  [community][medium].
- It must be parsed as text or a 64-bit integer: "customerId exceeds
  Number.MAX_SAFE_INTEGER, so it must be lifted from the raw response text —
  JSON.parse would silently round it to a different account." [ZAU]
  [community][high for the quote].
- One community tool uses it as an account handle: it reads `customerId` from
  the reset list and passes it to `GET /api/platform-charge-zai/bill/day?
  customerId=…&billingPeriod=…` (z.ai) [ZAU][community][low — one tool, z.ai
  only].
- ai-taskbar deliberately drops it: "Allow-listed fields only: the list's
  `customerId`, organization and project ids are never decoded." [AIT]
  [community][high for the quote].
- Not verified: that two keys of one account return the same `customerId`. It
  follows from the field name and is what one tool assumes [ZAU], but no source
  shows two keys compared [inference, low].

### 1.3 Endpoints that do return a name, but take the login token, not an API key

`GET https://bigmodel.cn/api/biz/customer/getCustomerInfo` — official client
code [ZC-OAUTH-BM][ZC-OAUTH-CFG][ZC-EP][high]:

- Request: `Authorization: <token>` with the OAuth login token
  (`oauth:bigmodel:access_token`), sent bare — "BigModel customer 信息接口要求
  Authorization 直接传 token，不能使用 Bearer 前缀，否则稳定返回鉴权失败". On
  z.ai the same path takes `Bearer <business token>` [ZC-SYM][high].
- Response, as the official client reads it: `data.customerNumber`,
  `data.customerName`, `data.nickName`, `data.avatar`, and
  `data.organizations[].{ organizationId, organizationName, projects[].
  { projectId, projectName, projectType } }` [ZC-OAUTH-BM][ZC-PAT][high].
- The official comment on the two name fields: "BigModel customerName 是账号真实
  展示名，nickName 只是昵称兜底；空字符串在 API 语义上等同缺失，必须 trim 后再
  选择，避免账号展示为空白。" Display order: `customerName -> nickName ->
  "user"` [ZC-OAUTH-BM][ZC-OAUTHDOC][high].
- The official test fixture for it: `{ code: 200, data: { avatar: "",
  customerName: "Subagent Login E2E", customerNumber: "subagent-login-e2e-user",
  nickName: "Subagent Login E2E", organizations: [...] } }` [ZC-E2E][high for the
  field names; the values are fixtures].
- The web console stores the whole `data` of this call as its user info
  (`T={...i.data,organizations:u,…}` in the store action `GetInfo`, after
  `GET /biz/customer/getCustomerInfo`) and reads more fields from it than the
  ZCode client does: `userType`, `securityEncryptFlag`, `isUniversity`,
  `organizations`, and — from components that use it — `id`, `customerNumber`,
  `customerName`, `avatar` and `phoneNumber` [CON-APP][high for the code]. The
  console treats `phoneNumber` as the full 11-digit number: a booking form posts
  it unchanged (`phone:this.userInfo.phoneNumber,name:this.userInfo.customerName`)
  and the header masks it with a pattern that matches eleven digits in a row
  (section 4.3) [inference from CON-APP, medium].
- So the name-and-phone record exists, behind the login. Its auth is the console
  session (cookie or OAuth token).
- What the name means in practice, from two user reports on the vendor's
  feedback tracker [FB1608][community][medium]: bigmodel.cn's 个人中心 lets the
  owner set a custom avatar and user name, and on the web
  `GET /api/biz/customer/getCustomerInfo` "返回 `customerName` 为用户自定义名称、
  `avatar` 为 `cdn.bigmodel.cn` 的地址"; the second reporter writes "原先通过旧的
  BigModel 登录时，侧栏头像和昵称显示正常". So an account nickname exists and is
  editable by the owner on bigmodel.cn. The same report shows that the unified
  account on the vendor's chat side (zchat.z.ai) has a generated default
  instead — "注册时的默认昵称（形如「旅行者XXXX」）" [low — one report] — which is
  a different record from the bigmodel.cn one.
- What `customerName` holds for a phone-registered account is therefore settled
  only partly: it is the nickname when the owner set one; the console code shows
  it can also equal the phone number (`e.customerName!==e.phoneNumber`) — see
  "Could not verify".
- z.ai's counterpart returns `userId` and `email` beside `organizations`, as one
  tool decodes it [CCL-ZAI][community][low — a single tool's type].
- This endpoint is called with a login token by every client found (official
  and community). Whether it also accepts a Coding Plan API key was not shown
  by any source and could not be tested here — see "Could not verify".

`GET /api/biz/v1/organization/{orgId}/projects/{projectId}/api_keys` — the key
list, which carries key names (section 2). Also called with the login token
only [ZC-PAT][ZC-TEAMKEY][high].

### 1.4 Answer

With an API key alone the app can obtain, by itself: the plan tier
(`data.level`) and the product name (`productName`, e.g. "GLM Coding Max"), and
one opaque account id (`customerId`). It cannot obtain a nickname, a user name,
a phone number, or the key's own name or id from any endpoint that is known to
accept the API key. Those exist only behind the login token
(`getCustomerInfo`, the key list).

## 2. API key names

### 2.1 Keys carry a name

- A key record has `apiKey`, `name` and `keyType` — the fields the official
  client reads from the key list [ZC-PAT][ZC-TEAMKEY][high].
- The console's key table puts the name in its first column: `name:"名称"`,
  and its own explanation of the field: `tip:"API key名称，用来区分API key"`
  [CON-APP][high for the strings].
- Official clients create keys with fixed names: `zcode-api-key` for a personal
  plan and `zcode-team-api-key` for a team plan ("zcode 客户端注入流程的统一命名
  契约") [ZC-PAT][ZC-SYM][high]. The z.ai backend was seen returning a team key
  named `member-{userId}` with `keyType: 2` [ZC-SYM][high for the report].
- So a key created by a person carries whatever that person typed, and a key
  created by a tool carries the tool's fixed name.

### 2.2 How a key is named in the console

Current console build (read 2026-11-27), component `CreateApiKeyDialog`
[CON-SHARED][high for the code]:

- Dialog title "新建API Key". One field, `name`. Input placeholder "请输入 API
  Key 名称", `maxlength:"20"`.
- The form starts empty and is cleared every time the dialog opens:
  `form:{name:""}` and, on `visible`, `this.form.name=""`.
- The name is required: rule "请输入 API Key 名称"; length rule "长度在 1 到 20
  个字符". The confirm button stays disabled while it is empty:
  `isConfirmDisabled(){return this.loading||!this.form.name}`.
- Therefore there is no default name on the current console: nothing is
  pre-filled and no key can be created without a typed name. (What older
  console versions pre-filled could not be verified — see the final list.)
- Create request: `POST /biz/v1/organization/{orgId}/projects/{projectId}/api_keys`
  with `{ name, keyType, usageScene }`; the answer's `data.apiKey` and
  `data.secretKey` are joined into the full key [CON-SHARED][CON-APP][high].
- The next dialog, "保存您的 API Key", shows the full key once: "请妥善保存您的
  API Key。出于安全考虑，该 Key 仅在此处明文展示一次，后续无法查看。如丢失，
  请重新生成。" Buttons "复制" and "我已妥善保存" [CON-SHARED][high].
- Entry points [CON-APP][high]: `/apikey/platform` (route title "标准 API
  key"), `/apikey/coding-plan-per` ("个人版 Coding Plan"), `/apikey/coding-plan-team`
  ("团队版 Coding Plan"). The older URL `/usercenter/proj-mgmt/apikeys`
  redirects to `/apikey/platform`. The docs link the same places: standard
  keys at `https://bigmodel.cn/usercenter/proj-mgmt/apikeys`, personal plan
  keys at the plan overview page [DOC-KEYMGT][DOC-QS][high]; the FAQ names the
  plan pages by their routes, `https://bigmodel.cn/apikey/coding-plan-per` and
  `https://bigmodel.cn/apikey/coding-plan-team` [DOC-FAQ][high].
- Table columns on each page: 名称 · API Key ID · API key · 创建时间 · 上次使用
  时间 · 所属人 (`useApiKeyUserId`); rows are read as `{ name, apiKey,
  secretKey, createTime, lastUseTime, useApiKeyUserId, usageScene, isHidden }`
  [CON-PER][CON-APP][high for the code].
- Page text on the personal plan page: "自 10 月 16 日起，在本页面新建的 API Key
  仅可用于 Coding Plan 个人套餐。" [CON-PER][high for the string].

### 2.3 Is there an API that lists an account's keys with their names?

- Yes, but every caller found uses the console login, not an API key [high for
  the code]: `GET /biz/v1/organization/{orgId}/projects/{projectId}/api_keys?
  keyType=&usageScene=&pageNum=&pageSize=` returns `data[]` plus `total`;
  siblings `GET …/api_keys/copy/{id}` (secret), `DELETE …/api_keys/{id}`,
  `POST …/api_keys/{id}/access_tokens` [CON-APP][CON-PER]. The official client
  calls the same list with the OAuth login token, bare on bigmodel.cn and as
  `Bearer` on z.ai [ZC-PAT][ZC-SYM].
- The official SDKs have no key management: the `zai_sdk` 0.2.3 and `zhipuai`
  2.1.5.20250825 wheels on PyPI contain no key module and no key-management URL;
  the only key-related code is the token generator that splits `<id>.<secret>`
  [SDK-PY][high — the owner's own packages, read as text].
  `https://docs.bigmodel.cn/llms.txt` lists no key-management API, only the
  notice page DOC-KEYMGT [high].
- No endpoint that lists keys and accepts an API key was found; none could be
  tested — see the final list.

### 2.4 What a key looks like

- Shape `{API Key ID}.{secret}` — console text "平台颁发的 API Key 由 API Key
  ID 与 Secret 组成，完整格式为：{API Key ID}.{secret}。如密钥丢失，请重新生成
  新的 API Key。" [CON-PER][high]; the official client builds `${apiKey}.${secretKey}`
  [ZC-OAUTHDOC][ZC-E2E][high]. The official Python SDK splits a key the same
  way and nothing else [SDK-PY][high]:

  ```python
  api_key, secret = apikey.split('.')
  ```
  followed by `raise Exception('Invalid API key', e)` when the split fails, so
  a key with two dots is not a key this SDK accepts.
- ID = 32 lowercase hex characters, secret = 16–17 alphanumerics: scanner
  patterns `[a-f0-9]{32}\.[A-Za-z0-9]{16,17}`, `(?i)\b([A-F0-9]{32}\.[A-Z0-9]{16})\b`
  and `^[a-f0-9]{32}(?:\.[A-Za-z0-9_-]{8,})?$` [community][medium — several
  independent scanners agree; no official source states the lengths].
- How the console displays a stored key — first four characters, three dots,
  last four [CON-APP][high for the code]:

  ```js
  sliceString(e){if(!e||e.length<8)return e;const t=e.slice(0,4),n=e.slice(-4);return`${t}...${n}`}
  ```
- Lifetime, console wording: "API Key 是访问 Bigmodel 大模型服务的重要凭证，
  长期有效。请妥善保管，以防安全风险和资金损失。" [CON-APP][high for the string].
- A second form exists: ZCode's logged-in accounts use a "三段 PAT" ("账号凭据
  已是三段 PAT；旧手工 Key 归一化会按 id.secret 截掉签名") [ZC-AVAIL], issued
  per key by `POST …/api_keys/{id}/access_tokens` and short-lived ("项目鉴权
  已改为短期 Token") [ZC-E2E][high]. A string copied out of ZCode may be such a
  token rather than a console key. Whether `quota/limit` accepts it was not
  shown.

### 2.5 Telling a Coding Plan key from a standard key

- Since 2026-10-16 keys come in three kinds — 标准 API Key, 个人套餐 API Key,
  团队套餐 API Key — and "新建的三种产品类型的 API Key 互不通用"; "对于即日起新建
  的标准 Key 和套餐 Key，使用哪类额度由 Key 类型决定…切换调用地址不会改变 Key
  的计费用途" [DOC-QS][DOC-KEYMGT][high]. FAQ: "套餐 API Key 与模型标准 API 的
  API Key 已分开管理、互不通用" [DOC-FAQ][high].
- Keys created before that date were classified by the system: 团队套餐 Key,
  兼容 Key (shown with the tag "兼容"; which quota it uses depends on the
  endpoint called) or 标准 Key [DOC-KEYMGT][high]. Console tooltip for the tag:
  "兼容（历史）API Key：Coding 和 Anthropic 端点走套餐额度、通用端点走按量计费。
  建议按需尽快切换为「套餐」或「标准」Key。" [CON-SHARED][high for the string].
- The kind is a stored attribute, `usageScene`: console `USAGE_SCENE =
  {CODING_PLAN:1, STANDARD:2, COMPATIBLE:3, COMPATIBLE_ALIAS:-1}` with
  `COMPATIBLE_SCENES = [3, -1]` [CON-APP]; official client `API_KEY_USAGE_SCENE =
  { CODING_PLAN: 1, STANDARD: 2 }` — "Key 的创建用途；独立于 keyType"
  [ZC-SCENE][high]. `keyType` is 1 for a personal key and 2 for a team key
  ("keyType 描述团队 Key 类型，usageScene 描述编程套餐用途，两者不能互相替代")
  [ZC-TEAMKEY][ZC-E2E][high].
- These attributes are visible only in the key list, which needs the login
  token. They are not encoded in the key text: "Coding Plan key 与按量 key 同格式
  (hex.secret),靠上下文区分。" [DarkForest-Hunter][community][low].
- With the key alone the test is behavioural: `quota/limit` answers a plan for a
  Coding Plan key and the message "当前用户不存在 coding plan" when there is no
  plan (the official client's no-plan test) [ZC-QM][high]. Whether a 标准 Key of
  an account that owns a plan gets that same answer was not shown by any source.
  CodexBar matches that no-plan answer as `success === false`, `code === 500`,
  `msg === "当前用户不存在coding plan"` inside HTTP 200, for a BigModel CN
  personal key [CBAR-JS][community][medium].

## 3. How existing tools label a key or account

All sources in this section are third-party code [community]; confidence **high**
means the quoted code was read in that tool's repository at the commit listed in
the source keys, not that the vendor documents it.

| Tool | Where the label comes from | Default when the user typed nothing | How it masks a key | Source |
|---|---|---|---|---|
| CodexBar (macOS menu bar) | a label the user types per token account | `"Account \(accounts.count + 1)"` | not found in the files read; accounts live in the config file, the single-key field is a secure field | CBAR-ADD, CBAR-DESC [high] |
| CodexBar-android | none: one card per service, named after the service | service name ("Claude", "Codex", "Gemini") | none | CBA [high] |
| cc-switch | the provider entry's name | the preset name, e.g. "Zhipu GLM" | none; the quota footer shows windows only | CCS-MAN, CCS-FOOT, CCS-PRESET [high] |
| Quotio (macOS menu bar) | the custom provider's name | fixed `"Z.ai"` when added through the GLM sheet | `prefix(8)…suffix(4)` | QT [high] |
| opencode-mystatus (OpenCode plugin) | the key itself, masked, plus a platform name | — | first 4 + `****` + last 4 | OMS [high] |
| zcode-proxy (multi-account gateway, OAuth login) | user info of the login: nickname, else e-mail local part, else phone | empty string | none found | ZPX [high] |
| ccLoad (key-pool proxy) | a `Note` field on each key row | — | first 3 + `.` + last 3 | CCL [high] |

### 3.1 CodexBar

- Provider `displayName: "z.ai / GLM"`; token accounts are managed under the
  title "API tokens", subtitle "Stored in the CodexBar config file.", placeholder
  "Paste token…" [CBAR-DESC][high].
- A token account is `{ id, label, token, addedAt, lastUsed, externalIdentifier,
  usageScope, organizationId, workspaceId, … }` and `displayName` is simply
  `self.label` [CBAR-MODEL][high].
- Adding an account [CBAR-ADD][high]:

  ```swift
  let trimmedLabel = label.trimmingCharacters(in: .whitespacesAndNewlines)
  let existing = self.tokenAccountsData(for: provider)
  let accounts = existing?.accounts ?? []
  let fallbackLabel = trimmedLabel.isEmpty ? "Account \(accounts.count + 1)" : trimmedLabel
  ```

- So the default is "Account 1", "Account 2", … by position, typed label wins.
  Nothing is derived from the key, the plan or the account.
- The account switcher titles each account with `account.displayName`, uses the
  same text as tooltip, and truncates in the middle only when the label contains
  "@" (`lineBreakMode = account.displayName.contains("@") ? .byTruncatingMiddle : .byTruncatingTail`)
  [CBAR-SWITCH][high].
- The provider reads no identity field from the API. The plan string is taken
  from `[quota.planName, quota.plan, quota.plan_type, quota.packageName,
  quota.level]` and stored in `result.identity.loginMethod` — in the real
  captures only `level` exists, so that slot holds `pro`, `max` or `lite`
  [CBAR-JS][high for the code; medium for which field is really present].
- Menu card rows for this provider are windows only: "Token quota", "Session
  token quota", "MCP quota" (zh-CN "Token 配额", "会话 Token 配额", "MCP 配额")
  [CBAR-JS, `Tests/CodexBarTests/ZaiMenuCardTests.swift`][high].
- The settings detail line, where other providers print a CLI version, is the
  constant `"api"` (`ProviderPresentation { _ in "api" }`,
  `Sources/CodexBar/Providers/Zai/ZaiProviderImplementation.swift`) [high].
- Team usage needs a second and third typed value per account: Organization ID
  and Project ID ("z.ai Team mode requires both organizationID and workspaceID")
  [CBAR-DESC][high]; the manual's example labels that account "Team" [CBAR-DOC].

### 3.2 CodexBar-android

- `hyunnnchoi/CodexBar-android` (last push 2026-03-30) is a port with three
  services, `CLAUDE`, `CODEX`, `GEMINI`, each with a fixed `displayName`; the
  card header prints `cardData.service.displayName` [CBA][high].
- It has no GLM / Zhipu provider, no account label field and one credential per
  service, so it offers no labelling rule to copy.

### 3.3 cc-switch

- GLM quota is a built-in "Token Plan" template ("Kimi / Zhipu GLM / MiniMax /
  火山方舟 / OpenCode Go / Command Code", "套餐配额（带使用进度）") shown at the
  bottom of the provider card after the user turns on "启用用量查询"; the key
  "留空则使用供应商本身的凭据" [CCS-MAN][high].
- The card is the provider entry, so the label is the name the user gave that
  entry; the shipped preset calls it "Zhipu GLM" [CCS-PRESET][high].
- The footer component renders tiers (`five_hour`, `weekly_limit`, …) and reset
  text; it has no account or key field [CCS-FOOT][high].

### 3.4 Quotio

- The GLM sheet (zh-Hans title "添加 GLM 提供商", hint "添加您的 GLM API 密钥以跟踪
  配额使用情况") has two inputs only, the API key (a `SecureField`) and the
  endpoint ("Z.ai 全球" or "bigmodel.cn"); a new provider is created with the
  fixed name `name: "Z.ai"` even when the endpoint is bigmodel.cn
  (`GLMAPIKeySheet.swift`, strings from `apps/macos/Quotio/Localizable.xcstrings`)
  [QT][high].
- A key entry has no name; its display form is [QT][high]:

  ```swift
  public var maskedKey: String {
      guard apiKey.count > 12 else { return String(repeating: "•", count: apiKey.count) }
      return "\(apiKey.prefix(8))...\(apiKey.suffix(4))"
  }
  ```

- General account rule: `displayName` falls back to the account key when no
  display name is set, and the account id is `"monitor-" +` the first 20 hex
  characters of `SHA256(providerID|accountKey)` (`AccountModels.swift`) [high].
- Privacy: an account name is blurred (`blur(radius: 4)`, `.privacySensitive()`)
  until tapped; the accessibility label while hidden is `privacy.accountHidden`
  (`SensitiveAccountText.swift`) [high].

### 3.5 opencode-mystatus

- Title line of the usage popup [OMS][high]:

  ```ts
  // 标题行：Account: API Key (Plan) - 显示脱敏后的 key
  const maskedKey = maskString(apiKey);
  lines.push(`${t.account}        ${maskedKey} (${accountLabel})`);
  ```

  with `accountLabel` = `t.zhipuAccountName` ("Coding Plan") or `t.zaiAccountName`
  ("Z.ai"), and

  ```ts
  export function maskString(str: string, showChars: number = 4): string {
    if (str.length <= showChars * 2) {
      return str;
    }
    return `${str.slice(0, showChars)}****${str.slice(-showChars)}`;
  }
  ```

- So this is the one tool read that uses the key itself as the account label:
  four characters of the key id, four of the secret.

### 3.6 zcode-proxy

- Its accounts come from an OAuth login, so it has user info that an API key
  does not provide. The order it tries is the useful part [ZPX][high]:

  ```go
  // oauthDisplayName 昵称 → 邮箱前缀 → 手机号（oauth.py display_name 移植）
  func oauthDisplayName(user map[string]interface{}) string {
      …
      if name := pick("name", "username", "nickName", "nickname", "displayName"); name != "" {
          return name
      }
      if email := pick("email", "mail"); strings.Contains(email, "@") {
          return strings.SplitN(email, "@", 2)[0]
      }
      if phone := pick("phone", "phone_number", "phoneNumber", "mobile"); phone != "" {
          return "账号" + phone
      }
      return ""
  }
  ```

- It does not mask the phone: the label is "账号" followed by the whole number.

### 3.7 ccLoad

- A key row carries a `Note`, and the stored or logged key is shown through
  `MaskAPIKey` [CCL][high for the code]:

  ```go
  // MaskAPIKey 将API Key脱敏为 "abc.xyz" 格式（前3位 + . + 后3位）
  func MaskAPIKey(key string) string {
      if len(key) <= 6 {
          return "****"
      }
      return key[:3] + "." + key[len(key)-3:]
  }
  ```

  The same file has `HashAPIKey` — "用于日志中稳定标识 key，不存储明文" (a SHA-256
  hex digest that identifies a key in logs without storing it).

### 3.8 Quotio's iPhone companion

- The iOS app holds no provider credentials ("Provider credentials stay on the
  computer. The phone receives a revocable read-only credential") [QT,
  `apps/ios/README.md`][high]. Its account card has a `blurAccountName` flag: the
  title becomes "Account hidden" while blurred, the toggle reads "Show account
  name" / "Hide account name", and the blurred text is `.privacySensitive()` and
  hidden from accessibility [QT, `apps/ios/QuotioIOS/DesignSystem/AccountCard.swift`]
  [high]. So on a phone lock-screen-sized surface this tool treats the account
  name itself as sensitive, whatever the name is.

### 3.9 What none of them does

No tool read obtains a name, phone number or key name from the GLM API with an
API key. Every tool either asks the user to type a label and falls back to a
position number ("Account N"), shows a masked key, or labels by the provider
name. The only phone-number label found comes from an OAuth user-info response.

## 4. Convention: a phone number shown as an account identity

### 4.1 The format

Mainland mobile numbers have 11 digits (`1[3-9]` plus nine). The common masked
form keeps the first three and the last four and replaces the four middle digits
with four stars, so the string stays 11 characters long: `138****8000`. A
tool that shows a phone as an account label writes it in that form; the label is
the number itself, sometimes behind a word (bigmodel.cn's own wording for the
settings section is "手机绑定", its login field is "请输入用户名/邮箱/手机号")
[CON-APP][high for the strings].

### 4.2 Verifiable examples

1. bigmodel.cn's own console, build of 2026-11-27 [CON-APP][high for the code]:

   ```js
   this.$message.success(o.A.t("login_page.send_code_phone_success",[this.phoneNumber?.replace(/(\d{3})\d*(\d{4})/,"$1****$2")]))
   ```

   (login page, after the SMS code is requested) String: "验证码已成功发送到
   手机号{0}，请注意查收", so the toast reads "…手机号 138****8000，请注意查收".
   The same bundle treats that shape as the canonical desensitised number — a
   validator accepts `1[3-9]\d\*{4}\d{4}` only when its `desensitize` flag is set,
   and the full `1[3-9]\d{9}` otherwise:

   ```js
   function d({phoneNum:e,countryCode:t,desensitize:n}){let i=null;return i="86"===t?n?/^(1[3-9]\d\*{4}\d{4}$|^1[3-9]\d{9})$/:/^1[3-9]\d{9}$/:/^\d+$/,i.test(e)}
   ```

   Its generic mask keeps three and four and fills the middle with one star per
   hidden character:

   ```js
   function m(e){if(!e)return"";const t=String(e).trim(),n=t.length;return n>=8?t.replace(/^(.{3})(.*)(.{4})$/,(e,t,n,i)=>t+"*".repeat(n.length)+i):n>4?t.replace(/^(.{2})(.*)(.{2})$/,(e,t,n,i)=>t+"*".repeat(n.length)+i):t.length>0?t[0]+"*".repeat(t.length-1):""}
   ```

2. Tencent Cloud's documentation for 腾讯电子签 (e-signature): the sample
   output of `DescribeSingleSignOnEmployees` in the official CLI docs has the
   server return the number already masked, and a person's name masked with one
   star [TCCLI][high for the sample]:

   ```json
   "Mobile": "138****8888",
   "Name": "典*谦",
   ```

3. cc-switch, for DeepSeek Harness accounts, shows a contact that the platform
   delivers masked, and prefers the phone over the e-mail [CCS-DSH][high for
   the code; the fixture values are synthetic]:

   ```rust
   /// Masked mobile number or email, as Platform returns it.
   pub contact: Option<String>,
   …
   contact: text(&value["mobile"])
       .or_else(|| text(&value["mobile_number"]))
       .or_else(|| text(&value["email"])),
   ```

   Its test uses `"mobile_number": "138****0000"` and `"email": "a***@example.com"`.

### 4.3 Variants worth knowing

- The bigmodel.cn header does not use the 3+4+4 form. It shows `customerName`
  when that exists and differs from the phone, otherwise the phone with its
  first four digits starred and the last seven shown [CON-APP][high for the
  code]:

  ```js
  userInfo:{handler(e){e.customerName&&e.customerName!==e.phoneNumber?this.userName=e.customerName:e.phoneNumber&&(this.userName=e.phoneNumber.replace(/(\d{4})(\d{7})/,"****$2")),this.avatar=e.avatar||this.defaultUserAvatar},immediate:!0}
  ```

  The test `customerName !== e.phoneNumber` guards against `customerName` being
  the phone number itself. The mobile "more" sheet of the same console shows
  `customerName` or "--" with no mask at all
  (`userName(){const e=this.userInfo;return(e.customerName||"").trim()||"--"}`).
- bigmodel.cn masks an e-mail address as first character + `****` + `@domain`
  (`e.substring(0,1)+"****"+e.substring(t)`), or first + `****` + last character
  of the local part in a second helper [CON-APP][high for the code].
- Key masking by the same console is 4 + `...` + 4 (section 2.4); the tools in
  section 3 use 4 + `****` + 4, 8 + `...` + 4 and 3 + `.` + 3. So the "first
  few, stars, last few" shape is shared, the counts are not.

## Facts a UI can rely on

| Fact | Detail | Source and confidence |
|---|---|---|
| Nickname, phone number and key name are not reachable with an API key | No endpoint known to accept a Coding Plan API key returns them; they exist only behind the console login | ZC-QM, CB, AIT, MAG, OUCN, ZC-PAT [high for what the endpoints return; the negative is "none found", not "none exists"] |
| What the API key does give | `quota/limit`: `data.level` = `lite` / `pro` / `max`; `subscription/list`: `productName`; reset list and subscription list: `customerId` | ZC-QM, ZC-ENT [high]; CB, AIT, MAG, OUCN [community][medium for the captures] |
| `customerId` is not a label | a 17-digit number larger than 2^53; parse as text or `Long`, never as a double | ZAU, OUCN [community][medium] |
| One account, several keys | `quota/limit` bodies carry no account identity, so keys of one account cannot be told apart or deduplicated from it; `customerId` is the only candidate handle | CB [high for the statement]; dedupe by `customerId` is an inference |
| Where the owner's name and phone live | `GET /biz/customer/getCustomerInfo` → `customerNumber`, `customerName`, `nickName`, `avatar`, `phoneNumber`, `organizations[]`; login token only | ZC-OAUTH-BM, ZC-PAT, CON-APP [high for the code] |
| Display order the official client uses | `customerName` → `nickName` → `"user"`; `customerName` "是账号真实展示名，nickName 只是昵称兜底" | ZC-OAUTH-BM, ZC-OAUTHDOC [high] |
| The account nickname is the owner's to set | bigmodel.cn 个人中心 holds a custom user name and avatar; on the web `getCustomerInfo` returns them as `customerName` and `avatar` | FB1608 [community][medium — two user reports on the vendor's tracker] |
| Keys carry a name | field `name` on every key; the console's own words: "API key名称，用来区分API key" | ZC-PAT, CON-APP [high] |
| The console has no default key name | the create dialog starts empty, requires 1–20 characters, confirm stays disabled until typed | CON-SHARED [high for the code] |
| Key names of official clients | `zcode-api-key`, `zcode-team-api-key`; the z.ai backend was seen with `member-{userId}` | ZC-PAT, ZC-TEAMKEY, ZC-SYM [high] |
| Key names via API | only in `GET /api/biz/v1/organization/{org}/projects/{proj}/api_keys`, which returns `{ apiKey, name, keyType }` and takes the login token | ZC-PAT, ZC-TEAMKEY, CON-APP [high] |
| Key format | `{API Key ID}.{secret}`, split on one dot by the official SDK; ID 32 hex, secret 16–17 alphanumerics; the console shows a stored key as first 4 + `...` + last 4 | CON-PER, CON-APP, SDK-PY [high for the two-part shape and the mask]; scanners [community][medium for the lengths] |
| A second key form exists | ZCode-issued "三段 PAT" with a third segment, short-lived | ZC-AVAIL, ZC-E2E [high] |
| Coding Plan key versus standard key | a stored attribute `usageScene` (1 Coding Plan, 2 Standard, 3 / −1 兼容), not visible in the key; new keys of the three kinds "互不通用"; a historical key may be tagged "兼容" | DOC-KEYMGT, CON-APP, ZC-SCENE, CON-SHARED [high] |
| Plan tiers are per account | "GLM Coding Plan 订阅以单一账号为单位，仅授权与该账号绑定的自然人个人使用", so every key of one account shows the same numbers | DOC-TERMS [high] |
| Labels other tools fall back to | CodexBar: `"Account \(accounts.count + 1)"`; opencode-mystatus: the masked key; cc-switch: the provider name, preset "Zhipu GLM"; Quotio: fixed "Z.ai" | CBAR-ADD, OMS, CCS-PRESET, QT [high for the code] |
| Phone mask | first 3 digits + four stars + last 4: `138****8000`; bigmodel.cn's own login toast and validator, Tencent Cloud's e-signature sample, cc-switch's DeepSeek account | CON-APP [high for the code], TCCLI [high for the sample], CCS-DSH [high for the code] |
| Phone mask, the exception | bigmodel.cn's header shows `customerName`, else `****` + the last 7 digits | CON-APP [high for the code] |
| Account names can be sensitive | Quotio blurs an account name until tapped (macOS and iPhone) | QT [high for the code] |

## Could not verify

1. Whether `GET /api/biz/customer/getCustomerInfo` — or any other endpoint
   that returns a nickname, phone or key name — accepts a Coding Plan API key.
   Every caller found sends a login token; no key was available to test.
2. Whether the key list (`…/api_keys`) accepts an API key. Same situation.
3. What `customerName` holds for an account whose owner never set a name: a
   masked phone, the phone itself, or a generated name. The console code tests
   `customerName !== phoneNumber`, so it can be the phone number; no sample
   response with real values was found. In fact no real response body of
   `getCustomerInfo` was found at all: its field names come from the official
   client's code, the official test fixture and the web console's own code.
4. Whether two keys of one account return the same `customerId` (assumed by one
   tool [ZAU]; not shown by any source).
5. What `quota/limit` answers for a 标准 Key of an account that owns a plan —
   "当前用户不存在 coding plan" or the plan's numbers.
6. Whether `quota/limit` accepts the three-segment ZCode token, and how long
   such a token lives.
7. What older console versions pre-filled as a key name, and whether the server
   assigns a name when a key is created without one (today's console never
   sends an empty name).
8. The `productName` values on bigmodel.cn today: the only pasted sample is a
   z.ai one ("GLM Coding Max").
9. That `/api/monitor/usage/model-usage`, `tool-usage` and `credit-usage/*`
   carry no identity field: stated by the official types, not checked against a
   capture for extra fields.
10. What `apiKey` contains in a `platform-charge-zai/bill/day` row (a key id or
    a key name); read only from one tool's demo fixture [ZAU].
11. The masking convention of mainstream Chinese apps such as WeChat or Alipay
    was not read from a first-party page; the three examples in section 4 are
    bigmodel.cn's console code, a Tencent Cloud documentation sample and
    cc-switch's handling of a platform-delivered mask.
