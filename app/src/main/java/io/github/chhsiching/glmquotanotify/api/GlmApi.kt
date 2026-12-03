package io.github.chhsiching.glmquotanotify.api

/**
 * The GLM Coding Plan endpoints the app calls (api-shapes.md): the five usage
 * calls and the two reset calls, one suspend method each. The interface
 * carries nothing of the transport; every answer is a typed [GlmResult] whose
 * metadata holds the response's `Date` header. Time ranges are the wall-time
 * strings the endpoints take, `YYYY-MM-DD HH:mm:ss` in the caller's time
 * zone; computing them from the Clock is the caller's business.
 */
interface GlmApi {

    /** `GET /api/monitor/usage/quota/limit` — the Allowances and their limits. */
    suspend fun allowances(): GlmResult<Allowances>

    /** `GET /api/monitor/credit-usage/usage-detail` — call A: today, by the hour. */
    suspend fun usageDetailToday(startTime: String, endTime: String): GlmResult<UsageDetail>

    /** `GET /api/monitor/credit-usage/usage-detail` — call B: the last 7 or 30 days, by the day. */
    suspend fun usageDetailDays(startTime: String, endTime: String): GlmResult<UsageDetail>

    /** `GET /api/monitor/credit-usage/activity` — a year of activity, by the day. */
    suspend fun activity(startTime: String, endTime: String): GlmResult<ActivityReport>

    /** `GET /api/monitor/usage/model-usage` — model usage over a range. */
    suspend fun modelUsage(startTime: String, endTime: String): GlmResult<ModelUsageReport>

    /** `GET /api/biz/customer-package-reset/list?targetType=PERSONAL` — the owner's Resets. */
    suspend fun resets(): GlmResult<ResetList>

    /** `POST /api/biz/customer-package-reset/use` — use one Reset. */
    suspend fun useReset(request: ResetUseRequest): GlmResult<Unit>
}
