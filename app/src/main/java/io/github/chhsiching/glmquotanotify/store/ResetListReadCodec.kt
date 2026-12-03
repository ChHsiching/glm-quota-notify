package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.reset.ResetListRead
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject

internal object ResetListReadCodec {
    fun encode(value: ResetListRead): String = JsonObject(mapOf(
        "requestId" to JsonPrimitive(value.requestId),
        "reading" to JsonPrimitive(value.reading),
        "trusted" to JsonPrimitive(value.trusted),
        "lastSuccessAt" to JsonPrimitive(value.lastSuccessAt?.toString()),
        "sample" to JsonPrimitive(SampleCodec.encode(Sample(value.startedAt, null, value.list, error = value.error))),
    )).toString()

    fun decode(raw: String): ResetListRead {
        val fields = Json.parseToJsonElement(raw).jsonObject
        val sample = SampleCodec.decode((fields.getValue("sample") as JsonPrimitive).content)
        return ResetListRead(
            (fields.getValue("requestId") as JsonPrimitive).content,
            sample.fetchedAt,
            (fields.getValue("reading") as JsonPrimitive).boolean,
            sample.resets,
            (fields.getValue("trusted") as JsonPrimitive).boolean,
            sample.error,
            (fields["lastSuccessAt"] as? JsonPrimitive)?.content?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
                ?: sample.fetchedAt.takeIf { (fields.getValue("trusted") as JsonPrimitive).boolean && !(fields.getValue("reading") as JsonPrimitive).boolean },
        )
    }
}
