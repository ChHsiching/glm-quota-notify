package io.github.chhsiching.glmquotanotify.statistics

import io.github.chhsiching.glmquotanotify.api.ModelUsageReport
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import java.time.LocalDate

/** Today's figures and the same elapsed hours of the preceding day. */
data class DailyUsage(
    val today: UsageDetail?,
    val todayModels: ModelUsageReport?,
    val yesterday: UsageDetail?,
    val yesterdayModels: ModelUsageReport?,
    val tier: PlanTier?,
    val date: LocalDate? = null,
) {
    /** Today's credits priced at the plan list price per credit. */
    val planPriceMoney: Double?
        get() {
            val credits = today?.summary?.totalCredits?.value ?: return null
            val (monthlyPrice, weeklyCredits) = when (tier) {
                PlanTier.PRO -> 538.0 to 60_000.0
                PlanTier.LITE -> 118.0 to 10_000.0
                PlanTier.MAX -> 1_078.0 to 140_000.0
                null -> return null
            }
            return credits * monthlyPrice / (weeklyCredits * 30.0 / 7.0)
        }
}
