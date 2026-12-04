package io.github.chhsiching.glmquotanotify.api

import kotlinx.serialization.json.JsonObject
import java.time.Instant

/** The plan tier a subscription carries (data.level of the quota call). */
enum class PlanTier(val code: String) {
    LITE("lite"),
    PRO("pro"),
    MAX("max");

    companion object {
        fun from(code: String?): PlanTier? = entries.firstOrNull { it.code == code }
    }
}

/**
 * One row of the quota call's limits, the Allowance shape of GLOSSARY.md:
 * `unit` 3 is the Five-Hour Window, `unit` 6 the Weekly Cycle; every other row
 * (a tool's monthly pool and the unsettled variants) is not an allowance and
 * is kept aside for display only. `percentage` is the share used, not left.
 */
data class Allowance(
    /** the window's credits (the cap the app reads, never a plan table) */
    val usage: Double?,
    /** what is left */
    val remaining: Double?,
    /** what was spent (currentValue) */
    val used: Double?,
    /** the share used, approximate (percentage) */
    val percentageUsed: Double?,
    /** when the allowance refreshes; an idle window has none, never invented */
    val resetTime: Instant?,
)

/** The allowances and their limits: data of the quota call. */
data class Allowances(
    val tier: PlanTier?,
    val fiveHour: Allowance?,
    val weekly: Allowance?,
    /** rows that are not allowances of this app (unit 5 and the unsettled ones) */
    val others: List<Allowance>,
)

/** One Reset in hand (GLOSSARY: Reset, never a card). */
data class ResetRecord(
    val recordId: Long,
    val grantType: String,
    /** the end of its Reset Validity, wall time UTC+8 with no offset, as sent */
    val expireTime: String,
    val available: Boolean,
)

/** The owner's Resets: data of the reset list. */
data class ResetList(
    /** parsed as text: a 17-digit number that no double may touch */
    val customerId: String?,
    val lastFiveHourResetTime: String?,
    val lastWeekResetTime: String?,
    val fiveHourResets: List<ResetRecord>,
    val weekResets: List<ResetRecord>,
)

/** The body of the use request (api-shapes.md, endpoint 7). */
data class ResetUseRequest(
    val targetType: String,
    val resetType: String,
    val recordId: Long,
    /** a UUID, the idempotency key */
    val requestId: String,
    /** echoes the record's own value */
    val grantType: String,
)

/** A `{value, trend}` pair of the usage summaries; the change against the
 *  period before rides only in these three fields. */
data class SummaryValue(val value: Double?, val trend: Double?)

data class UsageSummary(
    val cacheHitRate: SummaryValue?,
    val totalCredits: SummaryValue?,
    val averageDailyCredits: SummaryValue?,
)

/** One model's totals and its series over the asked range. The series keys are
 *  the payload's own names (totalCreditsUsage, cachedInputCreditsUsage, ...).
 *  A missing or invalid series element is null and retains its axis position.
 *  For credit usage, aggregate series may be derived from documented splits. */
data class ModelUsageEntry(
    val modelCode: String?,
    val modelName: String?,
    val totalTokens: Double?,
    val totalCredits: Double?,
    val series: Map<String, List<Double?>>,
)

/** The usage-detail answer (one endpoint, today by the hour and days by the
 *  day). Shapes from the official mapper types; no live sample is recorded. */
data class UsageDetail(
    val summary: UsageSummary?,
    val xTime: List<String>,
    val perModel: List<ModelUsageEntry>,
)

/** One day of the activity report. */
data class ActivityDay(
    val date: String,
    val totalTokens: Double?,
    val modelCallCount: Double?,
    val mcpCalls: Double?,
)

data class ActivitySummary(
    val totalTokens: Double?,
    val peakDailyTokens: Double?,
    val peakDailyTokensDate: String?,
    /** milliseconds, as the payload carries */
    val totalUsageDurationMs: Double?,
    val currentStreakDays: Double?,
    val longestStreakDays: Double?,
)

/** The activity answer: a year of days with its facts. */
data class ActivityReport(
    val summary: ActivitySummary?,
    val series: List<ActivityDay>,
)

/**
 * The model-usage answer: call counts and tokens over a range. The items of
 * `modelSummaryList` are held as received. The recorded mapper documents
 * model names and token totals there, not per-model call counts.
 */
data class ModelUsageReport(
    val xTime: List<String>,
    val granularity: String?,
    val modelCallCount: List<Double>,
    val tokensUsage: List<Double>,
    val totalModelCallCount: Double?,
    val totalTokensUsage: Double?,
    val modelSummary: List<JsonObject>,
    val modelTotals: List<ModelUsageEntry>,
)
