package io.github.chhsiching.glmquotanotify.forecast

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.poller.Sample
import java.time.Duration
import java.time.Instant

enum class RateSource { RECENT, HISTORY }
enum class RecentActivity { ACTIVE, NO_REQUESTS, UNKNOWN }

data class BurnRate(val creditsPerHour: Double, val source: RateSource)
data class ForecastPoint(val at: Instant, val remaining: Double)
data class Forecast(val burnRate: BurnRate?, val recentActivity: RecentActivity, val window: List<ForecastPoint>)

/** The current price, with the weekday rule applied in the server's display zone. */
internal fun creditPrice(at: Instant): Double {
    val time = at.atZone(DISPLAY_ZONE)
    return if (time.dayOfWeek.value <= 5 && time.hour >= 14 && time.hour < 18) 1.0 else 0.5
}

private fun nextPriceChange(at: Instant): Instant {
    val local = at.atZone(DISPLAY_ZONE)
    if (creditPrice(at) == 1.0) return local.toLocalDate().atTime(18, 0).atZone(DISPLAY_ZONE).toInstant()
    for (dayOffset in 0L..7L) {
        val day = local.toLocalDate().plusDays(dayOffset)
        val start = day.atTime(14, 0).atZone(DISPLAY_ZONE).toInstant()
        if (day.dayOfWeek.value <= 5 && start > at) return start
    }
    error("no Peak Hours start in eight days")
}

private data class Interval(val start: Instant, val end: Instant, val spent: Double) {
    val seconds: Double get() = Duration.between(start, end).toMillis() / 1000.0
    fun after(cutoff: Instant): Interval? {
        if (!end.isAfter(cutoff)) return null
        if (!start.isBefore(cutoff)) return this
        val kept = Duration.between(cutoff, end).toMillis() / 1000.0
        return Interval(cutoff, end, spent * kept / seconds)
    }
}

private fun splitPrices(interval: Interval): List<Interval> {
    val pieces = mutableListOf<Interval>()
    var at = interval.start
    while (at < interval.end) {
        val end = minOf(nextPriceChange(at), interval.end)
        val seconds = Duration.between(at, end).toMillis() / 1000.0
        pieces += Interval(at, end, interval.spent * seconds / interval.seconds)
        at = end
    }
    return pieces
}

/** Remaining credits at a constant standard-price rate and the prices ahead. */
fun remainingAt(remaining: Double, rate: Double, from: Instant, until: Instant): Double {
    if (until <= from || rate <= 0) return remaining
    val pricedSeconds = splitPrices(Interval(from, until, 0.0)).sumOf { it.seconds * creditPrice(it.start) }
    return (remaining - rate * pricedSeconds / 3600.0).coerceAtLeast(0.0)
}

/** The exhaustion instant at a standard-price rate, respecting future price changes. */
fun exhaustionAt(remaining: Double, rate: Double, from: Instant, until: Instant): Instant? {
    if (remaining <= 0) return from
    if (rate <= 0 || until <= from) return null
    var at = from
    var left = remaining
    while (at < until) {
        val end = minOf(nextPriceChange(at), until)
        val seconds = Duration.between(at, end).toMillis() / 1000.0
        val perSecond = rate * creditPrice(at) / 3600.0
        val spent = seconds * perSecond
        if (left <= spent) return at.plusMillis(Math.round(left / perSecond * 1000))
        left -= spent
        at = end
    }
    return null
}

private fun Allowance.observedRemaining(): Double? =
    remaining ?: if (usage != null && used != null) usage - used else null

fun estimateForecast(samples: List<Sample>, now: Instant): Forecast {
    val readings = samples.filter { it.allowances?.fiveHour?.observedRemaining() != null && !it.fetchedAt.isAfter(now) }
        .sortedBy { it.fetchedAt }
    val latest = readings.lastOrNull()
    val intervals = readings.zipWithNext().mapNotNull { (a, b) ->
        val before = a.allowances!!.fiveHour!!
        val after = b.allowances!!.fiveHour!!
        val spent = before.observedRemaining()!! - after.observedRemaining()!!
        if (!b.fetchedAt.isAfter(a.fetchedAt) || Duration.between(a.fetchedAt, b.fetchedAt) > Duration.ofMinutes(30) ||
            before.resetTime != after.resetTime || spent < 0) null
        else Interval(a.fetchedAt, b.fetchedAt, spent).after(now.minusSeconds(7 * 24 * 3600))
    }
    val asOf = latest?.fetchedAt ?: now
    val recent = intervals.mapNotNull { it.after(asOf.minusSeconds(1800)) }
    val recentSeconds = recent.sumOf { it.seconds }
    val recentSpent = recent.sumOf { it.spent }
    val activity = when {
        recentSpent > 0 -> RecentActivity.ACTIVE
        recentSeconds >= 1800 -> RecentActivity.NO_REQUESTS
        else -> RecentActivity.UNKNOWN
    }
    val samePrice = intervals.flatMap(::splitPrices).filter { creditPrice(it.start) == creditPrice(asOf) }
    val sourceIntervals = if (activity == RecentActivity.ACTIVE) recent.flatMap(::splitPrices) else samePrice
    val seconds = sourceIntervals.sumOf { it.seconds }
    val rate = if (seconds > 0) BurnRate(
        sourceIntervals.sumOf { it.spent / creditPrice(it.start) } * 3600.0 / seconds,
        if (activity == RecentActivity.ACTIVE) RateSource.RECENT else RateSource.HISTORY,
    ) else null
    val window = mutableListOf<ForecastPoint>()
    val allowance = latest?.allowances?.fiveHour
    val reset = allowance?.resetTime
    val remaining = allowance?.observedRemaining()
    if (activity != RecentActivity.UNKNOWN && reset != null && reset > now && remaining != null) {
        var at = now
        var left: Double = remaining
        val projectedRate = if (activity == RecentActivity.NO_REQUESTS) 0.0 else rate?.creditsPerHour ?: 0.0
        window += ForecastPoint(at, left)
        while (at < reset) {
            val end = minOf(at.plusSeconds(600), reset)
            val pricedHours = splitPrices(Interval(at, end, 0.0)).sumOf { it.seconds * creditPrice(it.start) } / 3600.0
            left = (left - projectedRate * pricedHours).coerceAtLeast(0.0)
            at = end
            window += ForecastPoint(at, left)
        }
    }
    return Forecast(rate, activity, window)
}
