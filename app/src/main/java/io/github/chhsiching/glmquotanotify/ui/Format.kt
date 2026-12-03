package io.github.chhsiching.glmquotanotify.ui

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The prototype's words for times and figures, copied from its own helpers
 * (`app.js` L44-66, `peakInfo` L297-304): every instant is read in the
 * display zone (UTC+8), figures carry the en-US grouping, the percentage left
 * is the server's remaining share and never an invented reset time.
 */
internal object Format {

    private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(DISPLAY_ZONE)
    private val hms = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT).withZone(DISPLAY_ZONE)

    /** the clock with seconds: the line of the last refresh */
    fun hms(t: Instant): String = hms.format(t)

    /** "17:42" */
    fun hm(t: Instant): String = hm.format(t)

    /** whole credits with thousands separators: 12,000 */
    fun num(value: Double): String = String.format(Locale.US, "%,d", Math.round(value))

    /** The share left: `percentage` is the share used, so the tile shows
     *  100 − used; below one percent the tile reads `<1%` (app.js pctText). */
    fun percentLeft(remaining: Double?, cap: Double?): String {
        if (remaining == null || cap == null || cap <= 0.0) return "<1%"
        val share = remaining / cap
        return if (share > 0 && share < 0.01) "<1%" else "${Math.round(share * 100)}%"
    }

    /** What is left of an allowance: the server's own `remaining`, else the
     *  arithmetic of the payload (never a number the payload does not hold). */
    fun remaining(allowance: Allowance): Double? =
        allowance.remaining ?: if (allowance.usage != null && allowance.used != null) allowance.usage - allowance.used else null

    /** The percentage left of one allowance, computed from the credits when
     *  they are there (the rounding of `percentage` is approximate), else
     *  from the server's share used. */
    fun percentLeft(allowance: Allowance): String {
        val cap = allowance.usage
        val left = remaining(allowance)
        if (cap != null && cap > 0 && left != null) return percentLeft(left, cap)
        allowance.percentageUsed?.let { return "${Math.round(100 - it)}%" }
        return ""
    }

    /** Today "17:42", tomorrow "明天 21:35", this week "周一 21:35", later "12 月 3 日 16:20" (app.js `when`). */
    fun whenText(t: Instant, now: Instant): String {
        val days = dayNumber(t) - dayNumber(now)
        return when {
            days == 0L -> hm(t)
            days == 1L -> "明天 " + hm(t)
            days < 7L -> weekday(t) + " " + hm(t)
            else -> monthDay(t) + " " + hm(t)
        }
    }

    /** Durations at minute precision with the prototype's units: days, then hours, then minutes. */
    fun dur(span: Duration, ceil: Boolean = false): String {
        val ms = span.toMillis()
        if (ms <= 0) return "不到 1 分钟"
        val s = if (ceil) Math.ceil(ms / 1000.0) else Math.floor(ms / 1000.0)
        val d = (s / 86400).toLong()
        val h = (s / 3600).toLong() % 24
        val m = if (ceil) Math.ceil((s % 3600) / 60.0).toLong() else Math.floor((s % 3600) / 60.0).toLong()
        return when {
            d > 0 -> "$d 天" + if (h != 0L) " $h 小时" else ""
            h != 0L -> "$h 小时" + if (m != 0L) " $m 分钟" else ""
            m != 0L -> "$m 分钟"
            else -> "不到 1 分钟"
        }
    }

    /** Peak Hours: weekdays 14:00–18:00 (UTC+8), the literal weekday rule; when the current or next one ends/starts. */
    data class Peak(val on: Boolean, val next: Instant)

    fun peak(t: Instant): Peak {
        val c = t.atZone(DISPLAY_ZONE)
        val weekday = c.dayOfWeek.value // 1 = Monday … 7 = Sunday
        val minutes = c.hour * 60.0 + c.minute + c.second / 60.0
        if (weekday <= 5 && minutes >= 840 && minutes < 1080) {
            return Peak(on = true, next = c.toLocalDate().atTime(18, 0).atZone(DISPLAY_ZONE).toInstant())
        }
        for (i in 0..7) {
            val day = c.toLocalDate().plusDays(i.toLong())
            if (day.dayOfWeek.value > 5) continue
            val at14 = day.atTime(14, 0).atZone(DISPLAY_ZONE).toInstant()
            if (at14 > t) return Peak(on = false, next = at14)
        }
        error("no Peak Hours start in eight days")
    }

    /** The Peak Hours row: its key and its value, the value following the clock (app.js `peakRow` / L794-797). */
    fun peakRow(t: Instant): Pair<String, String> {
        val p = peak(t)
        val left = Duration.between(t, p.next)
        val soon = left <= Duration.ofMinutes(10)
        return if (p.on) {
            "高峰时段" to if (soon) dur(left, ceil = true) + "后结束" else "按标准积分消耗，18:00 结束"
        } else {
            "非高峰时段" to if (soon) {
                dur(left, ceil = true) + "后进入高峰时段"
            } else {
                val days = dayNumber(p.next) - dayNumber(t)
                val day = when {
                    days == 0L -> "今天"
                    days == 1L -> "明天"
                    else -> weekday(p.next)
                }
                "积分消耗 50%，$day 14:00 结束"
            }
        }
    }

    private fun dayNumber(t: Instant): Long = t.atZone(DISPLAY_ZONE).toLocalDate().toEpochDay()

    private fun weekday(t: Instant): String {
        val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        return names[t.atZone(DISPLAY_ZONE).dayOfWeek.value - 1]
    }

    private fun monthDay(t: Instant): String {
        val date: LocalDate = t.atZone(DISPLAY_ZONE).toLocalDate()
        return "${date.monthValue} 月 ${date.dayOfMonth} 日"
    }
}
