package io.github.chhsiching.glmquotanotify.statistics

import io.github.chhsiching.glmquotanotify.api.ActivityReport
import java.time.LocalDate

/** A calendar day; null means the response did not establish its usage. */
data class ActivityCell(val date: LocalDate, val tokens: Double?, val calls: Double?)

data class ActivityUsage(
    val end: LocalDate,
    val days: List<ActivityCell>,
    val totalTokens: Double?,
    val peak: ActivityCell?,
    val currentStreak: Int?,
    val longestStreak: Int?,
)

/** Derive the visible twenty-week facts from the daily series, not its year summary. */
fun activityUsage(report: ActivityReport?, end: LocalDate): ActivityUsage {
    val byDate = report?.series.orEmpty().mapNotNull { day ->
        val date = runCatching { LocalDate.parse(day.date) }.getOrNull() ?: return@mapNotNull null
        date to day
    }.toMap()
    val days = (139 downTo 0).map { offset ->
        val date = end.minusDays(offset.toLong())
        val day = byDate[date]
        ActivityCell(date, day?.totalTokens?.takeIf { it >= 0 && it.isFinite() },
            day?.modelCallCount?.takeIf { it >= 0 && it.isFinite() })
    }
    val complete = days.all { it.tokens != null }
    val total = if (complete) days.sumOf { it.tokens!! } else null
    val peak = if (complete) days.maxByOrNull { it.tokens!! }?.takeIf { it.tokens!! > 0 } else null
    var current = 0
    var currentKnown = false
    for (day in days.asReversed()) {
        val tokens = day.tokens ?: break
        if (tokens == 0.0) { currentKnown = true; break }
        current++
    }
    if (current == days.size) currentKnown = true
    var run = 0
    var longest = 0
    for (day in days) {
        run = if (day.tokens != null && day.tokens > 0) run + 1 else 0
        longest = maxOf(longest, run)
    }
    return ActivityUsage(end, days, total, peak, if (currentKnown) current else null,
        if (complete) longest else null)
}
