package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.ResetUseResult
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

        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!, retry = true) }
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
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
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

    @Test
    fun `a natural refresh due during confirmation prevents spending`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        clock.set(java.time.Instant.ofEpochMilli(1795686120000).minusSeconds(1))
        val sample = graph.poller.poll(account)
        clock.advance(Duration.ofSeconds(2))
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a Reset from exhaustion sends one recovery alert across later polls`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val normal = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        api.script(GlmCall.ALLOWANCES, normal.replace("\"remaining\":7440", "\"remaining\":0"))
        val sample = graph.poller.poll(account)
        api.script(GlmCall.ALLOWANCES, normal.replace("\"remaining\":7440", "\"remaining\":12000"))
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        graph.poller.poll(account)
        val notifications = (graph.notifier as RecordingNotifier).recorded
        assertThat(notifications.count { it.title == "5 小时额度已重置" }).isEqualTo(1)
    }

    @Test
    fun `a changed allowance cannot release the gate while the first POST is still running`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val firstSample = graph.poller.poll(account)
        api.delayNext(GlmCall.RESET_USE, 120_000)
        val first = backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, firstSample.allowances!!) }
        runCurrent()

        (graph.clock as FixedClock).advance(Duration.ofSeconds(3))
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":8000")
        api.script(GlmCall.ALLOWANCES, body)
        val later = graph.poller.poll(account)
        val recreated = ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        recreated.onPoll(account, later.allowances)
        assertThat(recreated.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        backgroundScope.launch { recreated.use(account, ResetKind.FIVE_HOUR, later.allowances!!) }
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)

        first.cancel()
        runCurrent()
        recreated.onPoll(account, later.allowances)
        assertThat(recreated.observation(account).value.attempt).isNull()
    }

    @Test
    fun `a new action after refusal receives a new request id`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESET_USE, """{"code":200,"success":false,"msg":"指定的重置次数不可用，请刷新后重试"}""")
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        val ids = api.requests.filter { it.call == GlmCall.RESET_USE }.map {
            Json.parseToJsonElement(it.body!!).jsonObject.getValue("requestId").jsonPrimitive.content
        }
        assertThat(ids).hasSize(2)
        assertThat(ids[1]).isNotEqualTo(ids[0])
    }

    @Test
    fun `retry with a different Reset record receives a new request id`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        val changed = """{"code":200,"success":true,"data":{"fiveHourResets":[
          {"recordId":7,"grantType":"DIRECT","expireTime":"2026-12-15 23:59:59","available":true}],"weekResets":[]}}"""
        api.script(GlmCall.RESETS, scenario.account.payloads.getValue(GlmCall.RESETS).toString())
        api.script(GlmCall.RESETS, changed)
        api.script(GlmCall.RESETS, changed)
        api.script(GlmCall.RESET_USE, """{"code":200,"success":false,"msg":"指定的重置次数不可用，请刷新后重试"}""")
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!, retry = true) }
        runCurrent()
        val posts = api.requests.filter { it.call == GlmCall.RESET_USE }.map { Json.parseToJsonElement(it.body!!).jsonObject }
        assertThat(posts).hasSize(2)
        assertThat(posts[1].getValue("recordId").jsonPrimitive.content).isEqualTo("7")
        assertThat(posts[1].getValue("grantType").jsonPrimitive.content).isEqualTo("DIRECT")
        assertThat(posts[1].getValue("requestId").jsonPrimitive.content)
            .isNotEqualTo(posts[0].getValue("requestId").jsonPrimitive.content)
    }

    @Test
    fun `a falling list count cannot release the gate while the POST is still running`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val two = """{"code":200,"success":true,"data":{"fiveHourResets":[
          {"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-15 23:59:59","available":true},
          {"recordId":2,"grantType":"DIRECT","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}"""
        val one = """{"code":200,"success":true,"data":{"fiveHourResets":[
          {"recordId":2,"grantType":"DIRECT","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}"""
        api.script(GlmCall.RESETS, two)
        api.script(GlmCall.RESETS, two)
        val sample = graph.poller.poll(account)
        api.delayNext(GlmCall.RESET_USE, 120_000)
        val first = backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(61))
        api.script(GlmCall.RESETS, one)
        val later = graph.poller.poll(account)
        val recreated = ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        recreated.onPoll(account, later.allowances)
        backgroundScope.launch { recreated.use(account, ResetKind.FIVE_HOUR, later.allowances!!) }
        runCurrent()
        assertThat(recreated.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        first.cancel()
    }

    @Test
    fun `a poll cannot finish an accepted Reset while its reconciliation is running`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        val later = graph.poller.poll(account)
        val recreated = ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        recreated.onPoll(account, later.allowances)
        backgroundScope.launch { recreated.use(account, ResetKind.FIVE_HOUR, later.allowances!!) }
        runCurrent()
        assertThat(recreated.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.ACCEPTED)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `a changed Reset record requires a fresh confirmation before any POST`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[
          {"recordId":7,"grantType":"DIRECT","expireTime":"2026-12-15 23:59:59","available":true}],"weekResets":[]}}""")
        val result = graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(result).isEqualTo(ResetUseResult.CONFIRM_AGAIN)
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `an accepted Reset resumes its two second refetch after recreation`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        val first = backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        first.cancel()
        runCurrent()

        val manager = ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        val poller = io.github.chhsiching.glmquotanotify.poller.AlertingPoller(
            io.github.chhsiching.glmquotanotify.poller.DefaultPoller(graph.clock, graph.store, manager, graph.apiFor),
            io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts(graph.store, graph.notifier),
        )
        val reopened = GqnGraph(graph.clock, graph.notifier, graph.store, poller, graph.plan, graph.service, graph.apiFor, resets = manager)
        val model = AppModel(reopened, backgroundScope)
        model.open()
        runCurrent()
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(3)
        assertThat((graph.notifier as RecordingNotifier).recorded.any { it.title == "5 小时额度已重置" }).isTrue()
        assertThat(manager.observation(account).value.attempt).isNull()
    }


    @Test
    fun `cancellation while saving a completed Reset preserves its feedback`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        val saving = kotlinx.coroutines.CompletableDeferred<Unit>()
        val resumeSaving = kotlinx.coroutines.CompletableDeferred<Unit>()
        val store = object : io.github.chhsiching.glmquotanotify.store.Store by graph.store {
            override suspend fun add(account: io.github.chhsiching.glmquotanotify.store.Account, sample: io.github.chhsiching.glmquotanotify.poller.Sample) {
                saving.complete(Unit)
                resumeSaving.await()
                graph.store.add(account, sample)
            }
        }
        val manager = ResetManager(graph.clock, store, graph.apiFor, graph.notifier)
        manager.onPoll(account, sample.allowances)
        assertThat(manager.observation(account).value.trusted).isTrue()
        val use = backgroundScope.launch { manager.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        assertThat(manager.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.ACCEPTED)
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        assertThat(saving.isCompleted).isTrue()
        use.cancel()
        resumeSaving.complete(Unit)
        runCurrent()
        assertThat(manager.observation(account).value.completedMessage).isEqualTo("5 小时额度已重置")
        assertThat((graph.notifier as RecordingNotifier).recorded.any { it.title == "5 小时额度已重置" }).isTrue()
    }


    @Test
    fun `manual Reset feedback honors disabled and paused alerts`() = runTest {
        for (paused in listOf(false, true)) {
            val scenario = ScenarioReader.readResource("normal")
            val graph = GqnGraph.fake(scenario)
            val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
            val account = graph.store.accounts().single()
            val normal = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            api.script(GlmCall.ALLOWANCES, normal.replace("\"remaining\":7440", "\"remaining\":0"))
            val sample = graph.poller.poll(account)
            val settings = if (paused) io.github.chhsiching.glmquotanotify.notify.AlertSettings(pausedUntil = graph.clock.now().plusSeconds(3600))
                else io.github.chhsiching.glmquotanotify.notify.AlertSettings(enabled = false)
            graph.store.saveAlertSettings(settings)
            api.script(GlmCall.ALLOWANCES, normal.replace("\"remaining\":7440", "\"remaining\":12000"))
            backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
            runCurrent()
            (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
            advanceTimeBy(2_000)
            runCurrent()
            assertThat(graph.resets.observation(account).value.completedMessage).isEqualTo("5 小时额度已重置")
            graph.store.saveAlertSettings(io.github.chhsiching.glmquotanotify.notify.AlertSettings())
            graph.poller.poll(account)
            assertThat((graph.notifier as RecordingNotifier).recorded.none { it.title == "5 小时额度已重置" }).isTrue()
        }
    }


    @Test
    fun `a weekly Reset keeps the independent window recovery alert`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val normal = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        api.script(GlmCall.ALLOWANCES, normal.replace("\"remaining\":7440", "\"remaining\":0")
            .replace("\"remaining\":28200", "\"remaining\":0"))
        val sample = graph.poller.poll(account)
        api.script(GlmCall.ALLOWANCES, normal.replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"remaining\":28200", "\"remaining\":60000"))
        backgroundScope.launch { graph.resets.use(account, ResetKind.WEEK, sample.allowances!!) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        graph.poller.poll(account)
        val notifications = (graph.notifier as RecordingNotifier).recorded
        assertThat(notifications.count { it.title == "每周额度已重置" }).isEqualTo(1)
        assertThat(notifications.count { it.title == "5 小时额度已重置" }).isEqualTo(1)
    }

}
