package io.github.chhsiching.glmquotanotify.clock

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** The literal weekday tariff in the server's display zone. */
object PeakHours {
    val START: LocalTime = LocalTime.of(14, 0)
    val END: LocalTime = LocalTime.of(18, 0)

    fun isWeekday(day: LocalDate): Boolean = day.dayOfWeek.value <= 5
    fun isPeak(at: Instant): Boolean {
        val local = at.atZone(DISPLAY_ZONE)
        return isWeekday(local.toLocalDate()) && !local.toLocalTime().isBefore(START) && local.toLocalTime().isBefore(END)
    }
    fun price(at: Instant): Double = if (isPeak(at)) 1.0 else 0.5

    fun nextBoundary(at: Instant): Instant {
        val local = at.atZone(DISPLAY_ZONE)
        for (offset in 0L..8L) {
            val day = local.toLocalDate().plusDays(offset)
            if (!isWeekday(day)) continue
            for (time in listOf(START, END)) {
                val boundary = day.atTime(time).atZone(DISPLAY_ZONE).toInstant()
                if (boundary > at) return boundary
            }
        }
        error("no Peak Hours boundary in nine days")
    }
}
