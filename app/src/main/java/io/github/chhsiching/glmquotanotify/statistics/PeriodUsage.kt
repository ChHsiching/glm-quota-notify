package io.github.chhsiching.glmquotanotify.statistics

import io.github.chhsiching.glmquotanotify.api.ModelUsageReport
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import java.time.LocalDate

/** The selected days and the immediately preceding period. */
data class PeriodUsage(
    val start: LocalDate,
    val end: LocalDate,
    val current: UsageDetail?,
    val currentModels: ModelUsageReport?,
    val previous: UsageDetail?,
    val previousModels: ModelUsageReport?,
)
