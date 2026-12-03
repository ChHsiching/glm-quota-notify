package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.ActivityReport
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmJson
import io.github.chhsiching.glmquotanotify.api.GlmMeta
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.ModelUsageReport
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.serialization.json.JsonObject

/**
 * The fake GLM API of the test seam: it answers the seven calls from a
 * scenario's payloads, accepts extra scripted answers (a queue, when a call
 * must answer differently over time), stages a one-shot failure with any
 * [GlmError], and records every request it received (call, method, path,
 * query, headers, body). The JVM tests and the debug runner both drive it;
 * the release code references it only through the interfaces.
 */
class FakeGlmApi(
    private val scenario: Scenario,
    /** the key the fake reports as having been sent (never a real one) */
    private val key: String = DEFAULT_KEY,
    private val serverNow: () -> java.time.Instant = { scenario.now },
) : GlmApi {

    data class RecordedRequest(
        val call: GlmCall,
        val method: String,
        val path: String,
        val query: Map<String, String>,
        val headers: Map<String, String>,
        val body: String?,
    )

    private val dates = ConcurrentHashMap<GlmCall, ConcurrentLinkedQueue<java.time.Instant>>()
    private val scripted = ConcurrentHashMap<GlmCall, ConcurrentLinkedQueue<String>>()
    private val delays = ConcurrentHashMap<GlmCall, Long>()
    private val failures = ConcurrentHashMap<GlmCall, GlmError>()
    private val alwaysFailures = ConcurrentHashMap<GlmCall, GlmError>()
    private val _requests = java.util.Collections.synchronizedList(mutableListOf<RecordedRequest>())

    /** Every request this fake received, in order. */
    val requests: List<RecordedRequest> get() = synchronized(_requests) { _requests.toList() }

    /** Adds one raw body to the front of the call's answer queue. */
    fun script(call: GlmCall, body: String) {
        scripted.computeIfAbsent(call) { ConcurrentLinkedQueue() }.add(body)
    }

    /** Delays one response while the test advances its fixed phone clock. */
    fun delayNext(call: GlmCall, milliseconds: Long) { delays[call] = milliseconds }

    /** Queues the HTTP Date header for one response. */
    fun scriptDate(call: GlmCall, date: java.time.Instant) {
        dates.computeIfAbsent(call) { ConcurrentLinkedQueue() }.add(date)
    }

    /** The next call of this kind fails with this error instead of answering. */
    fun failNext(call: GlmCall, error: GlmError) {
        failures[call] = error
    }

    /** Every later call of this kind fails with this error — a dead key
     *  refuses every poll, not just the next. */
    fun failAlways(call: GlmCall, error: GlmError) {
        alwaysFailures[call] = error
    }

    /** Forgets the persistent failure of a call kind (a key that works again). */
    fun clearFailure(call: GlmCall) {
        alwaysFailures.remove(call)
    }

    override suspend fun allowances(): GlmResult<Allowances> =
        answer(GlmCall.ALLOWANCES, strictSuccess = false) { GlmJson.allowances(it) }

    override suspend fun usageDetailToday(startTime: String, endTime: String): GlmResult<UsageDetail> =
        answer(GlmCall.USAGE_DETAIL_TODAY, strictSuccess = false, range = startTime to endTime) { GlmJson.usageDetail(it) }

    override suspend fun usageDetailDays(startTime: String, endTime: String): GlmResult<UsageDetail> =
        answer(GlmCall.USAGE_DETAIL_DAYS, strictSuccess = false, range = startTime to endTime) { GlmJson.usageDetail(it) }

    override suspend fun activity(startTime: String, endTime: String): GlmResult<ActivityReport> =
        answer(GlmCall.ACTIVITY, strictSuccess = false, range = startTime to endTime) { GlmJson.activity(it) }

    override suspend fun modelUsage(startTime: String, endTime: String): GlmResult<ModelUsageReport> =
        answer(GlmCall.MODEL_USAGE, strictSuccess = false, range = startTime to endTime) { GlmJson.modelUsage(it) }

    override suspend fun resets(): GlmResult<ResetList> =
        answer(GlmCall.RESETS, strictSuccess = true) { GlmJson.resetList(it) }

    override suspend fun useReset(request: ResetUseRequest): GlmResult<Unit> =
        answer(GlmCall.RESET_USE, strictSuccess = true, requestBody = GlmJson.useRequestBody(request)) { }

    // -- plumbing ---------------------------------------------------------

    private suspend fun <T> answer(
        call: GlmCall,
        strictSuccess: Boolean,
        range: Pair<String, String>? = null,
        requestBody: String? = null,
        decode: (JsonObject) -> T,
    ): GlmResult<T> {
        _requests.add(
            RecordedRequest(
                call = call,
                method = call.method,
                path = call.path,
                query = queryFor(call, range),
                headers = mapOf(
                    "Authorization" to key, // bare, as the real transport sends it
                    "Accept-Language" to "zh-CN",
                    "Content-Type" to "application/json",
                ),
                body = requestBody,
            ),
        )
        delays.remove(call)?.let { delay(it) }
        val meta = GlmMeta(httpCode = 200, serverDate = dates[call]?.poll() ?: serverNow())
        failures.remove(call)?.let { return GlmResult.Err(it, if (it is GlmError.Network) null else meta) }
        alwaysFailures[call]?.let { return GlmResult.Err(it, if (it is GlmError.Network) null else meta) }
        val body = scripted[call]?.poll() ?: scenarioBody(call, range)
        val envelope = try {
            GlmJson.readEnvelope(body)
        } catch (e: GlmJson.GlmPayloadException) {
            return GlmResult.Err(GlmError.Malformed(e.message ?: "not JSON"), meta)
        }
        val data = GlmJson.envelopeData(envelope, strictSuccess, requireData = call == GlmCall.RESETS)
            ?: return GlmResult.Err(GlmJson.envelopeError(envelope), meta)
        return GlmResult.Ok(decode(data), meta)
    }

    private fun scenarioBody(call: GlmCall, range: Pair<String, String>?): String {
        val previousDate = scenario.now.atZone(DISPLAY_ZONE).toLocalDate().minusDays(1).toString()
        val previous = if (range?.first?.startsWith(previousDate) == true) scenario.account.priorDayPayloads[call] else null
        val ranged = range?.let { scenario.account.rangePayloads[it]?.get(call) }
        if (call == GlmCall.RESETS && scenario.account.payloads[call] == null) {
            return """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}"""
        }
        val payload = ranged ?: previous ?: scenario.account.payloads[call]
            ?: error("scenario ${scenario.id} holds no payload for ${call.jsonKey}; script one or add it")
        // JsonObject's own rendering is compact JSON, the literal body the fake answers
        return payload.toString()
    }

    /** The query the real transport would send for this call. */
    private fun queryFor(call: GlmCall, range: Pair<String, String>?): Map<String, String> {
        val ranged = if (range != null) {
            mapOf("startTime" to range.first, "endTime" to range.second, "usageType" to "MODEL", "type" to "1")
        } else {
            emptyMap()
        }
        return when (call) {
            GlmCall.RESETS -> mapOf("targetType" to "PERSONAL")
            GlmCall.USAGE_DETAIL_TODAY, GlmCall.USAGE_DETAIL_DAYS, GlmCall.ACTIVITY, GlmCall.MODEL_USAGE -> ranged
            else -> emptyMap()
        }
    }

    companion object {
        /** The fake's own key, plainly fake; nothing here is a real credential. */
        const val DEFAULT_KEY = "fake-key"
    }
}
