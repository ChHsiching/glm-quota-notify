package io.github.chhsiching.glmquotanotify.api

import java.io.IOException
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.Authenticator
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okhttp3.Response

/**
 * The OkHttp implementation of [GlmApi] against `https://open.bigmodel.cn`,
 * the only host v1 ships. It sends the key bare in the `Authorization`
 * header (no Bearer — the official client's contract), `Accept-Language` and
 * `Content-Type` as the plugin sends, times out after 15 s, reads the `Date`
 * header of every response into the result's metadata, and logs nothing:
 * a key never reaches a log through this class.
 */
class OkHttpGlmApi(
    private val key: String,
    host: String = "https://open.bigmodel.cn",
    private val client: OkHttpClient = defaultClient(),
) : GlmApi {

    private val base = host.toHttpUrl()
    // A Reset spends an irreplaceable resource: no transport follow-up may resend it.
    private val resetClient = client.newBuilder()
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .authenticator(Authenticator.NONE)
        .proxyAuthenticator(Authenticator.NONE)
        .build()

    companion object {
        private const val TIMEOUT_SECONDS = 15L

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    override suspend fun allowances(): GlmResult<Allowances> =
        call(strictSuccess = false, requireData = false, path = "/api/monitor/usage/quota/limit") {
            GlmJson.allowances(it)
        }

    override suspend fun usageDetailToday(startTime: String, endTime: String): GlmResult<UsageDetail> =
        usageDetail(startTime, endTime)

    override suspend fun usageDetailDays(startTime: String, endTime: String): GlmResult<UsageDetail> =
        usageDetail(startTime, endTime)

    override suspend fun activity(startTime: String, endTime: String): GlmResult<ActivityReport> =
        call(
            strictSuccess = false,
            requireData = false,
            path = "/api/monitor/credit-usage/activity",
            query = rangeQuery(startTime, endTime),
        ) {
            GlmJson.activity(it)
        }

    override suspend fun modelUsage(startTime: String, endTime: String): GlmResult<ModelUsageReport> =
        call(
            strictSuccess = false,
            requireData = false,
            path = "/api/monitor/usage/model-usage",
            query = rangeQuery(startTime, endTime),
        ) {
            GlmJson.modelUsage(it)
        }

    override suspend fun resets(): GlmResult<ResetList> =
        call(strictSuccess = true, requireData = true, path = "/api/biz/customer-package-reset/list") {
            GlmJson.resetList(it)
        }

    override suspend fun useReset(request: ResetUseRequest): GlmResult<Unit> =
        call(
            strictSuccess = true,
            requireData = false,
            path = "/api/biz/customer-package-reset/use",
            body = GlmJson.useRequestBody(request),
        ) { }

    // -- plumbing ---------------------------------------------------------

    private suspend fun usageDetail(startTime: String, endTime: String): GlmResult<UsageDetail> =
        call(
            strictSuccess = false,
            requireData = false,
            path = "/api/monitor/credit-usage/usage-detail",
            query = rangeQuery(startTime, endTime),
        ) {
            GlmJson.usageDetail(it)
        }

    /** The time range the usage endpoints take: wall time in the caller's zone. */
    private fun rangeQuery(startTime: String, endTime: String): List<Pair<String, String>> = listOf(
        "startTime" to startTime,
        "endTime" to endTime,
        "usageType" to "MODEL",
        "type" to "1",
    )

    private suspend fun <T> call(
        strictSuccess: Boolean,
        requireData: Boolean,
        path: String,
        query: List<Pair<String, String>> = emptyList(),
        body: String? = null,
        decode: (JsonObject) -> T,
    ): GlmResult<T> = withContext(Dispatchers.IO) {
        val url = base.newBuilder().encodedPath(path)
        if (path.endsWith("/list")) url.addQueryParameter("targetType", "PERSONAL")
        for ((name, value) in query) url.addQueryParameter(name, value)
        val request = Request.Builder()
            .url(url.build())
            .header("Authorization", key)
            .header("Accept-Language", "zh-CN")
            .header("Content-Type", "application/json")
            .apply {
                if (body != null) {
                    val delegate = body.toRequestBody("application/json".toMediaType())
                    post(object : RequestBody() {
                        override fun contentType() = delegate.contentType()
                        override fun contentLength() = delegate.contentLength()
                        override fun writeTo(sink: BufferedSink) = delegate.writeTo(sink)
                        override fun isOneShot() = true
                    })
                }
            }
            .build()
        val requestCall = (if (body == null) client else resetClient).newCall(request)
        coroutineScope {
            val pending = async {
                val response: Response = try {
                    requestCall.execute()
                } catch (e: IOException) {
                    return@async GlmResult.Err(GlmError.fromIo(e), null)
                }
                response.use { r ->
                    val meta = GlmMeta(httpCode = r.code, serverDate = r.headers["Date"]?.let(::parseHttpDate))
                    if (r.code == 429) {
                        val retryAfter = r.headers["Retry-After"]?.trim()?.toLongOrNull()
                        return@use GlmResult.Err(GlmError.Throttled(retryAfter), meta)
                    }
                    val text = try {
                        r.body!!.string()
                    } catch (e: IOException) {
                        return@use GlmResult.Err(GlmError.fromIo(e), meta)
                    }
                    val envelope = try {
                        GlmJson.readEnvelope(text)
                    } catch (e: GlmJson.GlmPayloadException) {
                        return@use GlmResult.Err(
                            if (r.isSuccessful) GlmError.Malformed(e.message ?: "bad payload") else GlmError.Network(text.take(200)),
                            meta,
                        )
                    }
                    if (body != null && r.code != 200) {
                        val error = GlmJson.envelopeError(envelope)
                        val refused = error is GlmError.KeyRefused || (error is GlmError.Malformed && error.definiteRefusal)
                        return@use GlmResult.Err(if (refused) error else GlmError.Network("HTTP ${r.code}"), meta)
                    }
                    val data = GlmJson.envelopeData(envelope, strictSuccess, requireData)
                        ?: return@use GlmResult.Err(GlmJson.envelopeError(envelope), meta)
                    val value = try {
                        decode(data)
                    } catch (e: GlmJson.GlmPayloadException) {
                        return@use GlmResult.Err(GlmError.Malformed(e.message ?: "bad payload"), meta)
                    }
                    GlmResult.Ok(value, meta)
                }
            }
            try {
                pending.await()
            } finally {
                if (!pending.isCompleted) requestCall.cancel()
            }
        }
    }

    /** The `Date` response header, RFC 1123; an odd format leaves null. */
    private fun parseHttpDate(value: String): Instant? = try {
        // OkHttp and the server speak RFC 1123 in English; the formatter is locale-free.
        @Suppress("SpellCheckingInspection")
        DateTimeFormatter.RFC_1123_DATE_TIME.parse(value, java.time.ZonedDateTime::from).toInstant()
    } catch (e: Exception) {
        null
    }
}
