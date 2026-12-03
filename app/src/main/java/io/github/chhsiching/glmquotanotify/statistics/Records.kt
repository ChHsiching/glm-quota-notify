package io.github.chhsiching.glmquotanotify.statistics

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.reset.ResetFate
import io.github.chhsiching.glmquotanotify.reset.ResetFateKind
import io.github.chhsiching.glmquotanotify.poller.Sample
import java.time.Duration
import java.time.Instant

enum class PeriodKind(val duration: Duration) {
    FIVE_HOUR(Duration.ofHours(5)),
    WEEKLY(Duration.ofDays(7)),
}

data class CurvePoint(val at: Instant, val remaining: Double)

data class PeriodRecord(
    val kind: PeriodKind,
    val start: Instant,
    val end: Instant,
    val capacity: Double,
    val remaining: Double,
    val used: Double,
    val pace: Double?,
    val inProgress: Boolean,
    val curve: List<CurvePoint>,
)

data class WastedCredits(
    val windowRemainder: Double,
    val cycleRemainder: Double,
    val used: Double,
    val granted: Double,
    val expiredResets: Double = 0.0,
    val unknownExpiredResets: Int = 0,
) {
    val total: Double get() = windowRemainder + cycleRemainder + expiredResets
}

/** A point in the retained curve of one allowance. */
data class PeriodReading(
    val kind: PeriodKind,
    val at: Instant,
    val reset: Instant?,
    val capacity: Double,
    val remaining: Double,
)

internal fun Sample.periodReadings(): List<PeriodReading> = buildList {
    fun addReading(kind: PeriodKind, allowance: Allowance?) {
        if (allowance == null) return
        val cap = allowance.usage ?: return
        val left = allowance.remaining ?: allowance.used?.let { cap - it } ?: return
        if (cap <= 0) return
        add(PeriodReading(kind, fetchedAt, allowance.resetTime, cap, left.coerceIn(0.0, cap)))
    }
    addReading(PeriodKind.FIVE_HOUR, allowances?.fiveHour)
    addReading(PeriodKind.WEEKLY, allowances?.weekly)
}

internal fun periodRecords(readings: List<PeriodReading>, now: Instant): List<PeriodRecord> {
    val result = mutableListOf<PeriodRecord>()
    for (kind in PeriodKind.entries) {
        var active = mutableListOf<PeriodReading>()
        fun finish(end: Instant, interrupted: Boolean) {
            if (active.isEmpty()) return
            val first = active.first()
            val last = active.last()
            val anchor = last.reset ?: first.reset ?: return
            var consumed = 0.0
            var seconds = 0.0
            active.zipWithNext().forEach { (a, b) ->
                val decrease = a.remaining - b.remaining
                val elapsed = Duration.between(a.at, b.at).toMillis() / 1000.0
                if (decrease > 0 && elapsed > 0) {
                    consumed += decrease
                    seconds += elapsed
                }
            }
            result += PeriodRecord(kind, anchor.minus(kind.duration), end, last.capacity,
                last.remaining, (last.capacity - last.remaining).coerceAtLeast(0.0),
                if (seconds > 0) consumed * 3600.0 / seconds else null,
                !interrupted && now.isBefore(end), active.map { CurvePoint(it.at, it.remaining) })
            active = mutableListOf()
        }
        readings.asSequence().filter { it.kind == kind && !it.at.isAfter(now) }
            .distinct().sortedBy { it.at }.forEach readingLoop@ { reading ->
                // An expired reset time cannot update the preceding period after its boundary.
                if (reading.reset != null && reading.at.isAfter(reading.reset)) {
                    if (active.lastOrNull()?.reset == reading.reset) finish(reading.reset, interrupted = true)
                    return@readingLoop
                }
                val previous = active.lastOrNull()
                var point = reading
                if (previous != null && reading.reset != previous.reset) {
                    val scheduled = previous.reset!!
                    val naturalEnd = !reading.at.isBefore(scheduled)
                    val refilled = reading.remaining > previous.remaining
                    if (naturalEnd || refilled) {
                        val inferred = reading.reset?.minus(kind.duration)
                        val end = if (naturalEnd) scheduled
                            else if (inferred != null && !inferred.isBefore(previous.at) && !inferred.isAfter(reading.at)) inferred
                            else reading.at
                        finish(end, interrupted = true)
                    } else if (reading.reset == null) {
                        point = reading.copy(reset = scheduled)
                    }
                }
                if (point.reset != null) active.add(point)
            }
        active.lastOrNull()?.reset?.let { finish(it, interrupted = false) }
    }
    return result.sortedByDescending { it.start }
}

internal fun wasteFor(records: List<PeriodRecord>, now: Instant, weeks12: Boolean, fates: List<ResetFate> = emptyList()): WastedCredits {
    val cycles = records.filter { it.kind == PeriodKind.WEEKLY }
    val current = cycles.firstOrNull { it.inProgress }
    val start = if (weeks12) now.minus(Duration.ofDays(84)) else current?.start
    if (start == null) return WastedCredits(0.0, 0.0, 0.0, 0.0)
    val end = if (weeks12) current?.start ?: now else now
    val windows = records.filter {
        it.kind == PeriodKind.FIVE_HOUR && !it.inProgress && !it.end.isAfter(end) && it.end.isAfter(start)
    }
    val includedCycles = cycles.filter {
        if (weeks12) !it.inProgress && it.end.isAfter(start) && !it.end.isAfter(end)
        else it == current
    }
    val expired = fates.filter { it.outcome == ResetFateKind.EXPIRED_UNUSED && it.expiresAt.isAfter(start) && !it.expiresAt.isAfter(end) }
    return WastedCredits(
        windows.sumOf { it.remaining },
        includedCycles.filter { !it.inProgress && !it.end.isAfter(now) }.sumOf { it.remaining },
        includedCycles.sumOf { it.used },
        includedCycles.sumOf { it.capacity },
        expired.sumOf { it.credits ?: 0.0 },
        expired.count { it.credits == null },
    )
}
