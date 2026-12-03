package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.GlmJson
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.ResetRecord
import io.github.chhsiching.glmquotanotify.poller.Sample
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.long

/** The on-device Sample format; it never contains the account's key. */
internal object SampleCodec {
    fun encode(sample: Sample): String {
        val fields = linkedMapOf<String, kotlinx.serialization.json.JsonElement>(
            "accountId" to JsonPrimitive(sample.accountId),
            "fetchedAt" to JsonPrimitive(sample.fetchedAt.toEpochMilli()),
        )
        sample.allowances?.let { allowances ->
            val rows = buildList {
                allowances.fiveHour?.let { add(row(it, 3)) }
                allowances.weekly?.let { add(row(it, 6)) }
                allowances.others.forEach { add(row(it, 0)) }
            }
            fields["allowances"] = JsonObject(buildMap {
                allowances.tier?.let { put("level", JsonPrimitive(it.code)) }
                put("limits", JsonArray(rows))
            })
        }
        sample.resets?.let { resets ->
            fields["resets"] = JsonObject(buildMap {
                resets.customerId?.let { put("customerId", JsonPrimitive(it)) }
                resets.lastFiveHourResetTime?.let { put("lastFiveHourResetTime", JsonPrimitive(it)) }
                resets.lastWeekResetTime?.let { put("lastWeekResetTime", JsonPrimitive(it)) }
                put("fiveHourResets", JsonArray(resets.fiveHourResets.map(::reset)))
                put("weekResets", JsonArray(resets.weekResets.map(::reset)))
            })
        }
        sample.error?.let { error ->
            val (kind, detail) = when (error) {
                is GlmError.KeyRefused -> "key" to error.message
                is GlmError.Network -> "network" to error.message
                is GlmError.Malformed -> "malformed" to error.message
                is GlmError.Throttled -> "throttled" to (error.retryAfterSeconds?.toString() ?: "")
            }
            fields["errorKind"] = JsonPrimitive(kind)
            fields["errorDetail"] = JsonPrimitive(detail)
        }
        return JsonObject(fields).toString()
    }

    fun decode(raw: String): Sample {
        val json = Json.parseToJsonElement(raw).jsonObject
        return Sample(
            fetchedAt = Instant.ofEpochMilli((json["fetchedAt"] as JsonPrimitive).long),
            allowances = (json["allowances"] as? JsonObject)?.let(GlmJson::allowances),
            resets = (json["resets"] as? JsonObject)?.let(GlmJson::resetList),
            accountId = (json["accountId"] as? JsonPrimitive)?.content.orEmpty(),
            error = when ((json["errorKind"] as? JsonPrimitive)?.content) {
                "key" -> GlmError.KeyRefused((json["errorDetail"] as JsonPrimitive).content)
                "network" -> GlmError.Network((json["errorDetail"] as JsonPrimitive).content)
                "malformed" -> GlmError.Malformed((json["errorDetail"] as JsonPrimitive).content)
                "throttled" -> GlmError.Throttled((json["errorDetail"] as JsonPrimitive).content.toLongOrNull())
                else -> null
            },
        )
    }

    private fun row(value: Allowance, unit: Int): JsonObject = JsonObject(buildMap {
        put("unit", JsonPrimitive(unit))
        value.usage?.let { put("usage", JsonPrimitive(it)) }
        value.remaining?.let { put("remaining", JsonPrimitive(it)) }
        value.used?.let { put("currentValue", JsonPrimitive(it)) }
        value.percentageUsed?.let { put("percentage", JsonPrimitive(it)) }
        value.resetTime?.let { put("nextResetTime", JsonPrimitive(it.toEpochMilli())) }
    })

    private fun reset(value: ResetRecord): JsonObject = JsonObject(mapOf(
        "recordId" to JsonPrimitive(value.recordId),
        "grantType" to JsonPrimitive(value.grantType),
        "expireTime" to JsonPrimitive(value.expireTime),
        "available" to JsonPrimitive(value.available),
    ))
}
