package io.github.chhsiching.glmquotanotify.service

import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** An actually promoted Resident service, for the Self-check. */
data class ResidentStart(val at: Instant, val reason: ResidentStartReason)

/** Durable checkpoints are written only after a Resident poll has actually completed. */
internal class SurvivalState {
    private data class Night(var longest: Long, var reported: Boolean)
    private var last: Long? = null
    private var expected: Long = 60_000
    private val nights = mutableMapOf<Long, Night>()
    private val starts = mutableListOf<ResidentStart>()

    fun interruptContinuity() { last = null }

    fun recordPoll(at: Instant, nextInterval: Duration) {
        val current = at.toEpochMilli()
        val before = last
        if (before != null && current <= before) return
        if (before != null && current > before && current - before >= maxOf(10 * 60_000L, expected + 60_000L)) {
            val first = Instant.ofEpochMilli(before).atZone(DISPLAY_ZONE).toLocalDate()
            val lastDate = at.atZone(DISPLAY_ZONE).toLocalDate().plusDays(1)
            var day = maxOf(first, lastDate.minusDays(7))
            while (!day.isAfter(lastDate)) {
                val end = day.atTime(LocalTime.of(8, 0)).atZone(DISPLAY_ZONE).toInstant().toEpochMilli()
                val begin = day.minusDays(1).atTime(LocalTime.of(23, 0)).atZone(DISPLAY_ZONE).toInstant().toEpochMilli()
                val overlap = minOf(current, end) - maxOf(before, begin)
                if (overlap > 0) {
                    val night = nights.getOrPut(day.toEpochDay()) { Night(0, false) }
                    night.longest = maxOf(night.longest, overlap)
                }
                day = day.plusDays(1)
            }
            nights.keys.removeAll { it < lastDate.minusDays(7).toEpochDay() }
        }
        last = current
        expected = nextInterval.toMillis().coerceAtLeast(0)
    }

    private fun lastNight(now: Instant): Night? {
        val local = now.atZone(DISPLAY_ZONE)
        val day = if (local.toLocalTime().isBefore(LocalTime.of(8, 0))) local.toLocalDate().minusDays(1) else local.toLocalDate()
        return nights[day.toEpochDay()]
    }

    fun lastNightInterruption(now: Instant): Duration? =
        lastNight(now)?.longest?.takeIf { it > 0 }?.let(Duration::ofMillis)

    fun takeLastNight(now: Instant): Duration? {
        val night = lastNight(now) ?: return null
        if (night.reported || night.longest <= 0) return null
        night.reported = true
        return Duration.ofMillis(night.longest)
    }

    fun recordStart(start: ResidentStart) {
        starts.add(start)
        if (starts.size > 1000) starts.subList(0, starts.size - 1000).clear()
    }

    fun startsSince(from: Instant): List<ResidentStart> = starts.filter { !it.at.isBefore(from) }.toList()

    fun encode(): String = JsonObject(mapOf(
        "last" to (last?.let(::JsonPrimitive) ?: kotlinx.serialization.json.JsonNull),
        "expected" to JsonPrimitive(expected),
        "nights" to JsonArray(nights.map { (day, night) -> JsonObject(mapOf(
            "day" to JsonPrimitive(day), "longest" to JsonPrimitive(night.longest), "reported" to JsonPrimitive(night.reported),
        )) }),
        "starts" to JsonArray(starts.map { JsonObject(mapOf(
            "at" to JsonPrimitive(it.at.toEpochMilli()), "reason" to JsonPrimitive(it.reason.name),
        )) }),
    )).toString()

    companion object {
        fun decode(raw: String?): SurvivalState {
            val result = SurvivalState()
            if (raw == null) return result
            return runCatching {
                val json = Json.parseToJsonElement(raw).jsonObject
                result.last = json["last"]?.jsonPrimitive?.longOrNull
                result.expected = json["expected"]?.jsonPrimitive?.longOrNull ?: 60_000L
                json["nights"]?.jsonArray?.forEach { entry ->
                    val value = entry.jsonObject
                    val day = value["day"]?.jsonPrimitive?.longOrNull ?: return@forEach
                    val longest = value["longest"]?.jsonPrimitive?.longOrNull ?: return@forEach
                    result.nights[day] = Night(longest, value["reported"]?.jsonPrimitive?.booleanOrNull ?: false)
                }
                json["starts"]?.jsonArray?.forEach { entry ->
                    val value = entry.jsonObject
                    val at = value["at"]?.jsonPrimitive?.longOrNull ?: return@forEach
                    val reason = ResidentStartReason.entries.firstOrNull { it.name == value["reason"]?.jsonPrimitive?.content } ?: return@forEach
                    result.starts.add(ResidentStart(Instant.ofEpochMilli(at), reason))
                }
                result
            }.getOrElse { SurvivalState() }
        }
    }
}
