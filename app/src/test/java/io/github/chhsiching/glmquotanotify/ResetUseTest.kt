package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import java.time.Duration
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetUseTest {
    @Test
    fun `the confirmation sends the earliest available Reset and its grant type`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val list = """{"code":200,"success":true,"data":{"fiveHourResets":[
          {"recordId":9,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true},
          {"recordId":2,"grantType":"DIRECT","expireTime":"2026-12-01 23:59:59","available":true},
          {"recordId":1,"grantType":"GLOBAL","expireTime":"2026-11-27 23:59:59","available":false}],
          "weekResets":[]}}"""
        api.script(GlmCall.RESETS, list)
        api.script(GlmCall.RESETS, list)
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()

        val posted = api.requests.single { it.call == GlmCall.RESET_USE }
        val body = Json.parseToJsonElement(posted.body!!).jsonObject
        assertThat(posted.method).isEqualTo("POST")
        assertThat(body.getValue("targetType").jsonPrimitive.content).isEqualTo("PERSONAL")
        assertThat(body.getValue("resetType").jsonPrimitive.content).isEqualTo("FIVE_HOUR")
        assertThat(body.getValue("recordId").jsonPrimitive.content).isEqualTo("2")
        assertThat(body.getValue("grantType").jsonPrimitive.content).isEqualTo("DIRECT")
        UUID.fromString(body.getValue("requestId").jsonPrimitive.content)
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(2)
    }
    @Test
    fun `a definite refusal refetches and a user retry reuses its request id`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESET_USE,
            """{"code":200,"success":false,"msg":"指定的重置次数不可用，请刷新后重试"}""")
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(3)
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.FAILED)

        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        val posts = api.requests.filter { it.call == GlmCall.RESET_USE }
        assertThat(posts).hasSize(2)
        val first = Json.parseToJsonElement(posts[0].body!!).jsonObject.getValue("requestId").jsonPrimitive.content
        val second = Json.parseToJsonElement(posts[1].body!!).jsonObject.getValue("requestId").jsonPrimitive.content
        assertThat(second).isEqualTo(first)
    }

    @Test
    fun `a timeout stays in flight after recreation until the list shows the spend`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        api.failNext(GlmCall.RESET_USE, GlmError.Network("timeout"))
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        val recreated = ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        recreated.onPoll(account, sample.allowances)
        assertThat(recreated.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        recreated.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)

        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        recreated.onPoll(account, sample.allowances)
        assertThat(recreated.observation(account).value.attempt).isNull()
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `an undecodable answer is unknown and is not retried`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESET_USE, "not json")
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `cancelling an in-flight request does not permit another POST`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        api.delayNext(GlmCall.RESET_USE, 120_000)
        val use = backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        use.cancel()
        runCurrent()
        val recreated = ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        recreated.onPoll(account, sample.allowances)
        recreated.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(recreated.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `success waits two seconds then refetches and posts the recovery alert`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        val notifier = graph.notifier as RecordingNotifier
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(2)
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        assertThat(notifier.recorded.none { it.title == "5 小时额度已重置" }).isTrue()

        (graph.clock as FixedClock).advance(Duration.ofMillis(1999))
        advanceTimeBy(1999)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(2)
        assertThat(notifier.recorded.none { it.title == "5 小时额度已重置" }).isTrue()
        graph.clock.advance(Duration.ofMillis(1))
        advanceTimeBy(1)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(3)
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(notifier.recorded.single { it.title == "5 小时额度已重置" }.channel).isEqualTo("alerts")
        assertThat(graph.resets.observation(account).value.completedMessage).isEqualTo("5 小时额度已重置")
    }

    @Test
    fun `success updates the displayed allowance from the two second refetch`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"currentValue\":4560", "\"currentValue\":0")
            .replace("\"percentage\":38", "\"percentage\":0")
        api.script(GlmCall.ALLOWANCES, body)
        val account = graph.store.accounts().single()
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, model.allowances!!) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        assertThat(model.allowances?.fiveHour?.remaining).isEqualTo(12000.0)
    }

    @Test
    fun `a stale allowance cannot authorize a Reset`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        (graph.clock as FixedClock).advance(Duration.ofSeconds(121))
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a changed allowance needs a new confirmation`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val old = graph.poller.poll(account)
        val changed = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":7000")
        api.script(GlmCall.ALLOWANCES, changed)
        graph.poller.poll(account)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, old.allowances!!) }
        runCurrent()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

}
