package io.github.chhsiching.glmquotanotify.statistics

import io.github.chhsiching.glmquotanotify.api.UsageDetail
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

/** One requested day, with its last elapsed hour and the answer, if any. */
data class HourlyDay(val date: LocalDate, val throughHour: Int, val detail: UsageDetail?)

/** A missing bucket is null; a zero is an observed zero. */
data class HourlyDistribution(val credits: List<Double?>, val offPeakPercent: Int?, val complete: Boolean)

fun hourlyDistribution(days: List<HourlyDay>): HourlyDistribution {
    val sums = DoubleArray(24)
    val expected = BooleanArray(24)
    val complete = BooleanArray(24) { true }
    var allComplete = days.isNotEmpty()
    var total = 0.0
    var offPeak = 0.0
    days.forEach { day ->
        val hours = day.detail.hoursFor(day.date)
        for (hour in 0..day.throughHour.coerceIn(0, 23)) {
            expected[hour] = true
            val value = hours[hour]
            if (value == null) {
                complete[hour] = false
                allComplete = false
            } else {
                sums[hour] += value
                total += value
                val peak = day.date.dayOfWeek in DayOfWeek.MONDAY..DayOfWeek.FRIDAY && hour in 14..17
                if (!peak) offPeak += value
            }
        }
    }
    return HourlyDistribution(
        credits = List(24) { hour -> if (expected[hour] && complete[hour]) sums[hour] else null },
        offPeakPercent = if (allComplete && total > 0) (offPeak / total * 100).roundToInt() else null,
        complete = allComplete,
    )
}

private fun UsageDetail?.hoursFor(date: LocalDate): List<Double?> {
    if (this == null) return List(24) { null }
    if (xTime.isEmpty() && perModel.isEmpty() && summary?.totalCredits?.value == 0.0) return List(24) { 0.0 }
    val indexes = mutableMapOf<Int, Int>()
    val duplicates = mutableSetOf<Int>()
    xTime.forEachIndexed { index, raw ->
        val dateText = Regex("""\d{4}-\d{2}-\d{2}""").find(raw)?.value
        if (dateText != null && dateText != date.toString()) return@forEachIndexed
        val match = Regex("""(\d{2}):(\d{2})(?::(\d{2}))?""").find(raw) ?: return@forEachIndexed
        val hour = match.groupValues[1].toIntOrNull() ?: return@forEachIndexed
        if (hour !in 0..23 || match.groupValues[2] != "00" || match.groupValues[3].let { it.isNotEmpty() && it != "00" }) return@forEachIndexed
        if (indexes.put(hour, index) != null) duplicates.add(hour)
    }
    return List(24) { hour ->
        val index = indexes[hour]
        if (index == null || hour in duplicates || perModel.isEmpty()) null else {
            val values = perModel.map { it.series["totalCreditsUsage"]?.getOrNull(index) }
            if (values.any { it == null || !it.isFinite() || it < 0 }) null else values.filterNotNull().sum()
        }
    }
}
