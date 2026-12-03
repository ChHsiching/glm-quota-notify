package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.reset.ResetAttempt
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.ResetOrigin
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/** No account key is written with a Reset attempt. */
internal object ResetAttemptCodec {
    fun encode(value: ResetAttempt): String = JsonObject(buildMap {
        put("targetType", JsonPrimitive(value.request.targetType))
        put("resetType", JsonPrimitive(value.request.resetType))
        put("recordId", JsonPrimitive(value.request.recordId))
        put("requestId", JsonPrimitive(value.request.requestId))
        put("grantType", JsonPrimitive(value.request.grantType))
        put("submittedAt", JsonPrimitive(value.submittedAt.toEpochMilli()))
        put("availableCount", JsonPrimitive(value.availableCount))
        value.remainingBefore?.let { put("remainingBefore", JsonPrimitive(it)) }
        put("phase", JsonPrimitive(value.phase.name))
        put("origin", JsonPrimitive(value.origin.name))
        value.naturalRefreshAt?.let { put("naturalRefreshAt", JsonPrimitive(it.toEpochMilli())) }
        value.targetExpiresAt?.let { put("targetExpiresAt", JsonPrimitive(it.toEpochMilli())) }
        value.capacityBefore?.let { put("capacityBefore", JsonPrimitive(it)) }
        value.acceptedAt?.let { put("acceptedAt", JsonPrimitive(it.toEpochMilli())) }
        value.failure?.let { put("failure", JsonPrimitive(it)) }
    }).toString()

    fun decode(raw: String): ResetAttempt {
        val json = Json.parseToJsonElement(raw).jsonObject
        fun text(name: String) = (json[name] as JsonPrimitive).content
        fun long(name: String) = (json[name] as JsonPrimitive).longOrNull ?: error("Invalid $name")
        return ResetAttempt(
            ResetUseRequest(text("targetType"), text("resetType"), long("recordId"), text("requestId"), text("grantType")),
            Instant.ofEpochMilli(long("submittedAt")), long("availableCount").toInt(),
            (json["remainingBefore"] as? JsonPrimitive)?.doubleOrNull,
            ResetPhase.valueOf(text("phase")),
            (json["acceptedAt"] as? JsonPrimitive)?.longOrNull?.let(Instant::ofEpochMilli),
            (json["failure"] as? JsonPrimitive)?.content,
            (json["origin"] as? JsonPrimitive)?.content?.let { runCatching { ResetOrigin.valueOf(it) }.getOrNull() } ?: ResetOrigin.MANUAL,
            (json["naturalRefreshAt"] as? JsonPrimitive)?.longOrNull?.let(Instant::ofEpochMilli),
            (json["targetExpiresAt"] as? JsonPrimitive)?.longOrNull?.let(Instant::ofEpochMilli),
            (json["capacityBefore"] as? JsonPrimitive)?.doubleOrNull,
        )
    }
}
