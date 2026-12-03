package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.OkHttpGlmApi
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.api.ResetRecord
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant

/**
 * The real transport, driven against a local mock server: the recorded
 * payload shapes of api-shapes.md, the envelope rules, the bare key, the
 * Date header, and what the request on the wire looks like.
 * No real GLM endpoint is ever called.
 */
class GlmApiMockWebServerTest {

    private lateinit var server: MockWebServer
    private lateinit var api: GlmApi

    // The demo key the prototype pastes in its form (prototype-map.md section 4).
    private val key = "5f2c8e91d4a7b3f0e6c1a9d8b2f4e7c3.aB3xY9kL2mQ5wR7t"

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = OkHttpGlmApi(key = key, host = server.url("/").toString().trimEnd('/'))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun ok(body: String): MockResponse = MockResponse()
        .setResponseCode(200)
        .addHeader("Content-Type", "application/json")
        .addHeader("Date", "Thu, 26 Nov 2026 08:20:09 GMT")
        .setBody(body)

    @Test
    fun `allowances decode the recorded Pro payload`() = runTest {
        // The recorded real response of api-shapes.md, endpoint 1, with the
        // numbers of the prototype's normal state (5h 7,440 left of 12,000;
        // weekly 28,200 left of 60,000).
        server.enqueue(ok(PRO_NORMAL_BODY))
        val result = api.allowances()
        assertThat(result).isInstanceOf(GlmResult.Ok::class.java)
        val allowances = (result as GlmResult.Ok).value
        assertThat(allowances.tier).isEqualTo(PlanTier.PRO)
        assertThat(allowances.fiveHour!!.usage).isEqualTo(12000.0)
        assertThat(allowances.fiveHour!!.remaining).isEqualTo(7440.0)
        assertThat(allowances.fiveHour!!.percentageUsed).isEqualTo(38.0)
        assertThat(allowances.fiveHour!!.resetTime).isEqualTo(Instant.ofEpochMilli(1795686120000))
        assertThat(allowances.weekly!!.remaining).isEqualTo(28200.0)
        assertThat(allowances.weekly!!.resetTime).isEqualTo(Instant.ofEpochMilli(1796045700000))
    }

    @Test
    fun `allowance rows are classified by unit alone`() = runTest {
        // A TOKENS_LIMIT row is a credit row with the same unit semantics; a
        // TIME_LIMIT row of unit 5 (a tool's monthly pool) is not an allowance.
        server.enqueue(
            ok(
                """
                {"code":200,"msg":"操作成功","success":true,"data":{"level":"pro","limits":[
                  {"type":"TIME_LIMIT","unit":5,"number":1,"usage":100,"currentValue":0,"remaining":100,"percentage":0,"nextResetTime":1781345721976,
                   "usageDetails":[{"modelCode":"search-prime","usage":0}]},
                  {"type":"TOKENS_LIMIT","unit":3,"number":5,"percentage":1,"nextResetTime":1778753640304},
                  {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
                ]}}
                """.trimIndent(),
            ),
        )
        val allowances = (api.allowances() as GlmResult.Ok).value
        assertThat(allowances.fiveHour!!.percentageUsed).isEqualTo(1.0)
        assertThat(allowances.fiveHour!!.remaining).isNull() // an old percentage-only row
        assertThat(allowances.weekly!!.remaining).isEqualTo(28200.0)
        assertThat(allowances.others).hasSize(1)
    }

    @Test
    fun `the Date response header lands in the result's metadata`() = runTest {
        server.enqueue(ok(RECORDED_PRO_BODY))
        val meta = (api.allowances() as GlmResult.Ok).meta
        assertThat(meta.serverDate).isEqualTo(Instant.parse("2026-11-26T08:20:09Z"))
        assertThat(meta.httpCode).isEqualTo(200)
    }

    @Test
    fun `the key goes out bare, no Bearer`() = runTest {
        server.enqueue(ok(RECORDED_PRO_BODY))
        api.allowances()
        val recorded = server.takeRequest()
        assertThat(recorded.getHeader("Authorization")).isEqualTo(key)
        assertThat(recorded.getHeader("Accept-Language")).isEqualTo("zh-CN")
        assertThat(recorded.requestUrl!!.encodedPath).isEqualTo("/api/monitor/usage/quota/limit")
    }

    @Test
    fun `the success envelope also reads with code 0 and no success flag`() = runTest {
        // The bigmodel monitor backend answers code = 0 with msg 操作成功.
        server.enqueue(
            ok(
                """
                {"code":0,"msg":"操作成功","data":{"level":"lite","limits":[
                  {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":2000,"currentValue":0,"remaining":2000,"percentage":0}]}}
                """.trimIndent(),
            ),
        )
        val allowances = (api.allowances() as GlmResult.Ok).value
        assertThat(allowances.tier).isEqualTo(PlanTier.LITE)
        assertThat(allowances.fiveHour!!.remaining).isEqualTo(2000.0)
    }

    @Test
    fun `a refused key inside HTTP 200 is KeyRefused`() = runTest {
        server.enqueue(ok("""{"code":401,"msg":"令牌已过期或验证不正确","success":false}"""))
        val result = api.allowances()
        val error = (result as GlmResult.Err).error
        assertThat(error).isInstanceOf(GlmError.KeyRefused::class.java)
        assertThat((error as GlmError.KeyRefused).message).isEqualTo("令牌已过期或验证不正确")
    }

    @Test
    fun `an HTTP 429 is Throttled with its Retry-After`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).addHeader("Retry-After", "30"))
        val result = api.allowances()
        val error = (result as GlmResult.Err).error
        assertThat(error).isEqualTo(GlmError.Throttled(retryAfterSeconds = 30))
    }

    @Test
    fun `a body that is no JSON is Malformed`() = runTest {
        server.enqueue(ok("not json at all"))
        val result = api.allowances()
        assertThat((result as GlmResult.Err).error).isInstanceOf(GlmError.Malformed::class.java)
    }

    @Test
    fun `usage detail sends the range and reads the mapper shapes`() = runTest {
        server.enqueue(ok(USAGE_DETAIL_BODY))
        val result = api.usageDetailDays(startTime = "2026-11-20 00:00:00", endTime = "2026-11-26 16:20:07")
        val detail = (result as GlmResult.Ok).value
        assertThat(detail.summary!!.totalCredits!!.value).isEqualTo(28200.0)
        assertThat(detail.summary!!.totalCredits!!.trend).isEqualTo(-5.0)
        assertThat(detail.xTime).containsExactly("11-20", "11-21").inOrder()
        assertThat(detail.perModel).hasSize(3)
        assertThat(detail.perModel[0].modelCode).isEqualTo("GLM-5.4")
        assertThat(detail.perModel[0].totalCredits).isEqualTo(15480.0)
        assertThat(detail.perModel[0].series["totalCreditsUsage"]!!.first()).isEqualTo(2400.0)
        val recorded = server.takeRequest()
        assertThat(recorded.requestUrl!!.encodedPath).isEqualTo("/api/monitor/credit-usage/usage-detail")
        assertThat(recorded.requestUrl!!.queryParameter("startTime")).isEqualTo("2026-11-20 00:00:00")
        assertThat(recorded.requestUrl!!.queryParameter("endTime")).isEqualTo("2026-11-26 16:20:07")
        assertThat(recorded.requestUrl!!.queryParameter("usageType")).isEqualTo("MODEL")
        assertThat(recorded.requestUrl!!.queryParameter("type")).isEqualTo("1")
    }

    @Test
    fun `model usage reads x_time with the underscore spelling`() = runTest {
        server.enqueue(ok(MODEL_USAGE_BODY))
        val report = (api.modelUsage(startTime = "2026-11-20 00:00:00", endTime = "2026-11-26 16:20:07") as GlmResult.Ok).value
        assertThat(report.xTime).containsExactly("11-20", "11-21").inOrder()
        assertThat(report.totalModelCallCount).isEqualTo(2110.0)
        assertThat(report.modelSummary).hasSize(1) // items not itemised by the research; held as given
    }

    @Test
    fun `activity reads the year's summary and series`() = runTest {
        server.enqueue(ok(ACTIVITY_BODY))
        val report = (api.activity(startTime = "2025-11-27 00:00:00", endTime = "2026-11-26 23:59:59") as GlmResult.Ok).value
        assertThat(report.summary!!.currentStreakDays).isEqualTo(14.0)
        assertThat(report.summary!!.peakDailyTokensDate).isEqualTo("2026-11-26")
        assertThat(report.series.first().date).isEqualTo("2026-11-26")
        assertThat(report.series.first().modelCallCount).isEqualTo(120.0)
    }

    @Test
    fun `resets read the list with the big customerId kept as text`() = runTest {
        server.enqueue(ok(RESET_LIST_BODY))
        val resets = (api.resets() as GlmResult.Ok).value
        assertThat(resets.customerId).isEqualTo("12345678901234567")
        assertThat(resets.fiveHourResets).hasSize(1)
        assertThat(resets.fiveHourResets[0]).isEqualTo(
            ResetRecord(recordId = 1, grantType = "GLOBAL", expireTime = "2026-12-22 23:59:59", available = true),
        )
        assertThat(resets.weekResets).hasSize(1)
    }

    @Test
    fun `useReset posts the request body the consoles send`() = runTest {
        server.enqueue(ok("""{"code":200,"msg":"操作成功","success":true,"data":null}"""))
        val result = api.useReset(
            ResetUseRequest(
                targetType = "PERSONAL",
                resetType = "FIVE_HOUR",
                recordId = 10,
                requestId = "0e5d3d1e-6c1a-4a2e-9b1f-2c3d4e5f6a7b",
                grantType = "GLOBAL",
            ),
        )
        assertThat(result).isInstanceOf(GlmResult.Ok::class.java)
        val recorded = server.takeRequest()
        assertThat(recorded.method).isEqualTo("POST")
        assertThat(recorded.requestUrl!!.encodedPath).isEqualTo("/api/biz/customer-package-reset/use")
        assertThat(recorded.getHeader("Authorization")).isEqualTo(key)
        assertThat(recorded.body!!.readUtf8()).isEqualTo(
            """{"targetType":"PERSONAL","resetType":"FIVE_HOUR","recordId":10,""" +
                """"requestId":"0e5d3d1e-6c1a-4a2e-9b1f-2c3d4e5f6a7b","grantType":"GLOBAL"}""",
        )
    }

    @Test
    fun `a reset refusal inside HTTP 200 with success false is Malformed with the message`() = runTest {
        server.enqueue(ok("""{"code":200,"msg":"操作成功","success":false}"""))
        val result = api.useReset(ResetUseRequest("PERSONAL", "FIVE_HOUR", 10, "u", "GLOBAL"))
        val error = (result as GlmResult.Err).error
        assertThat(error).isInstanceOf(GlmError.Malformed::class.java)
    }

    @Test
    fun `a reset use is never repeated by the HTTP transport`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503).addHeader("Retry-After", "0"))
        server.enqueue(ok("""{"code":200,"success":true}"""))
        api.useReset(ResetUseRequest("PERSONAL", "FIVE_HOUR", 10, "one-action", "GLOBAL"))
        assertThat(server.requestCount).isEqualTo(1)
    }

    @Test
    fun `a non-success HTTP status cannot prove a Reset succeeded`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"code":200,"success":true}"""))
        val result = api.useReset(ResetUseRequest("PERSONAL", "FIVE_HOUR", 10, "u", "GLOBAL"))
        assertThat(result).isInstanceOf(GlmResult.Err::class.java)
        assertThat(server.requestCount).isEqualTo(1)
    }

    @Test
    fun `a reset unavailable response is a definite refusal`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody(
            """{"code":400,"msg":"指定的重置次数不可用，请刷新后重试","success":false}""",
        ))
        val result = api.useReset(ResetUseRequest("PERSONAL", "FIVE_HOUR", 10, "u", "GLOBAL"))
        val error = (result as GlmResult.Err).error as GlmError.Malformed
        assertThat(error.definiteRefusal).isTrue()
        assertThat(error.message).isEqualTo("指定的重置次数不可用，请刷新后重试")
        assertThat(server.requestCount).isEqualTo(1)
    }

    companion object {
        val RECORDED_PRO_BODY = """
            {"code":200,"msg":"操作成功","data":{"limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":4560,"remaining":7440,"percentage":38,"nextResetTime":1795686120000},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}],
              "level":"pro"},"success":true}
        """.trimIndent()

        /** Same numbers, kept for the tests that only need a valid body. */
        val PRO_NORMAL_BODY = RECORDED_PRO_BODY

        val USAGE_DETAIL_BODY = """
            {"code":200,"msg":"操作成功","success":true,"data":{
              "summary":{"totalCredits":{"value":28200,"trend":-5},"cacheHitRate":{"value":62,"trend":2},"averageDailyCredits":{"value":4028.6,"trend":0}},
              "modelUsage":{"xTime":["11-20","11-21"],"periodTypes":["day"],"modelDataList":[
                {"modelCode":"GLM-5.4","modelName":"GLM-5.4","totalTokens":100000,"totalCredits":15480,
                 "totalCreditsUsage":[2400,13080],"cachedInputCreditsUsage":[800,4200],"uncachedInputCreditsUsage":[900,6000],"outputCreditsUsage":[700,2880]},
                {"modelCode":"GLM-5.3","modelName":"GLM-5.3","totalTokens":52000,"totalCredits":8040,
                 "totalCreditsUsage":[1200,6840]},
                {"modelCode":"GLM-5.3-Flash","modelName":"GLM-5.3-Flash","totalTokens":30000,"totalCredits":4680,
                 "totalCreditsUsage":[600,4080]}]}}}
        """.trimIndent()

        val MODEL_USAGE_BODY = """
            {"code":200,"msg":"操作成功","success":true,"data":{
              "x_time":["11-20","11-21"],"granularity":"day","modelCallCount":[900,1210],"tokensUsage":[82000,100000],
              "totalUsage":{"totalModelCallCount":2110,"totalTokensUsage":182000,
                            "modelSummaryList":[{"modelCode":"GLM-5.4","callCount":1400}]},
              "modelDataList":[{"modelCode":"GLM-5.4","totalTokens":100000}]}}
        """.trimIndent()

        val ACTIVITY_BODY = """
            {"code":200,"msg":"操作成功","success":true,"data":{
              "summary":{"totalTokens":3850000,"peakDailyTokens":32000,"peakDailyTokensDate":"2026-11-26",
                         "totalUsageDurationMs":987000000,"currentStreakDays":14,"longestStreakDays":14},
              "series":[{"date":"2026-11-26","totalTokens":32000,"modelCallCount":120,"mcpCalls":0}]}}
        """.trimIndent()

        val RESET_LIST_BODY = """
            {"code":200,"msg":"操作成功","success":true,
             "data":{"customerId":12345678901234567,"targetType":"PERSONAL","organizationId":null,"projectId":null,
                     "lastFiveHourResetTime":null,"lastWeekResetTime":null,
                     "fiveHourResets":[{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}],
                     "weekResets":[{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}]}}
        """.trimIndent()
    }
}
