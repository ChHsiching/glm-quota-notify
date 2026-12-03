package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Test

/**
 * The fake GLM API of the test seam: the scripted answers of the seven calls,
 * the queue of answers when a call must change over time, a one-shot failure
 * with each GlmError, and the record of every request (path, headers, body).
 */
class FakeGlmApiTest {

    private val scenario = ScenarioReader.readResource("normal")
    private val fake = FakeGlmApi(scenario)

    @Test
    fun `the seven calls answer from the scenario's payloads`() = runTest {
        assertThat(fake.allowances()).isInstanceOf(GlmResult.Ok::class.java)
        assertThat(fake.usageDetailToday("2026-11-26 00:00:00", "2026-11-26 16:20:07"))
            .isInstanceOf(GlmResult.Ok::class.java)
        assertThat(fake.usageDetailDays("2026-11-20 00:00:00", "2026-11-26 16:20:07"))
            .isInstanceOf(GlmResult.Ok::class.java)
        assertThat(fake.activity("2025-11-27 00:00:00", "2026-11-26 23:59:59"))
            .isInstanceOf(GlmResult.Ok::class.java)
        assertThat(fake.modelUsage("2026-11-20 00:00:00", "2026-11-26 16:20:07"))
            .isInstanceOf(GlmResult.Ok::class.java)
        assertThat(fake.resets()).isInstanceOf(GlmResult.Ok::class.java)
        assertThat(
            fake.useReset(ResetUseRequest("PERSONAL", "FIVE_HOUR", 1, "u", "GLOBAL")),
        ).isInstanceOf(GlmResult.Ok::class.java)
    }

    @Test
    fun `every request is recorded with its path, headers and body`() = runTest {
        fake.usageDetailToday("2026-11-26 00:00:00", "2026-11-26 16:20:07")
        fake.resets()
        fake.useReset(ResetUseRequest("PERSONAL", "FIVE_HOUR", 1, "u1", "GLOBAL"))

        val recorded = fake.requests
        assertThat(recorded).hasSize(3)
        assertThat(recorded[0].path).isEqualTo("/api/monitor/credit-usage/usage-detail")
        assertThat(recorded[0].headers["Authorization"]).isEqualTo(FakeGlmApi.DEFAULT_KEY)
        assertThat(recorded[0].headers["Authorization"]!!.startsWith("Bearer")).isFalse()
        assertThat(recorded[0].query["startTime"]).isEqualTo("2026-11-26 00:00:00")
        assertThat(recorded[0].query["usageType"]).isEqualTo("MODEL")
        assertThat(recorded[1].path).isEqualTo("/api/biz/customer-package-reset/list")
        assertThat(recorded[1].query["targetType"]).isEqualTo("PERSONAL")
        assertThat(recorded[2].path).isEqualTo("/api/biz/customer-package-reset/use")
        assertThat(recorded[2].method).isEqualTo("POST")
        assertThat(recorded[2].body).isEqualTo(
            """{"targetType":"PERSONAL","resetType":"FIVE_HOUR","recordId":1,""" +
                """"requestId":"u1","grantType":"GLOBAL"}""",
        )
    }

    @Test
    fun `a scripted queue answers in order and then falls back to the scenario`() = runTest {
        fake.script(
            GlmCall.ALLOWANCES,
            """{"code":401,"msg":"令牌已过期或验证不正确","success":false}""",
        )
        fake.script(
            GlmCall.ALLOWANCES,
            """{"code":200,"msg":"操作成功","success":true,"data":{"level":"lite","limits":[
               {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":2000,"currentValue":0,"remaining":2000,"percentage":0}]}}""",
        )
        // first call: the refused key
        val first = fake.allowances()
        assertThat((first as GlmResult.Err).error).isInstanceOf(GlmError.KeyRefused::class.java)
        // second call: the scripted lite payload
        val second = (fake.allowances() as GlmResult.Ok).value
        assertThat(second.tier.toString()).isEqualTo("LITE")
        // third call: back to the scenario's normal payload
        val third = (fake.allowances() as GlmResult.Ok).value
        assertThat(third.tier.toString()).isEqualTo("PRO")
    }

    @Test
    fun `a scripted answer may also be a full error`() = runTest {
        fake.failNext(GlmCall.MODEL_USAGE, GlmError.Throttled(retryAfterSeconds = 60))
        val throttled = (fake.modelUsage("a", "b") as GlmResult.Err).error
        assertThat(throttled).isEqualTo(GlmError.Throttled(retryAfterSeconds = 60))
        // one-shot: the next call answers again
        assertThat(fake.modelUsage("a", "b")).isInstanceOf(GlmResult.Ok::class.java)
    }

    @Test
    fun `each of the four GlmErrors can be staged`() = runTest {
        val errors = listOf(
            GlmError.KeyRefused("令牌已过期或验证不正确"),
            GlmError.Network("网络连接失败"),
            GlmError.Throttled(null),
            GlmError.Malformed("bad json"),
        )
        for (error in errors) {
            val fresh = FakeGlmApi(scenario)
            fresh.failNext(GlmCall.ALLOWANCES, error)
            val result = fresh.allowances()
            assertThat((result as GlmResult.Err).error).isEqualTo(error)
        }
    }

    @Test
    fun `a scenario payload can also be read from raw json`() = runTest {
        val json = """
            {"id":"x","now":"2026-11-26T16:20:07+08:00","accounts":[
              {"name":"测试","plan":"lite","payloads":{
                "allowances":{"code":200,"success":true,"data":{"level":"lite","limits":[]}}}}]}
        """.trimIndent()
        val scenario = ScenarioReader.read(json)
        assertThat(scenario.account.name).isEqualTo("测试")
        val fake = FakeGlmApi(scenario)
        assertThat((fake.allowances() as GlmResult.Ok).value.tier.toString()).isEqualTo("LITE")
        assertThat(Json.parseToJsonElement(json).jsonObject["id"]!!.toString()).isEqualTo("\"x\"")
    }
}
