package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetReviewTest {
    @Test
    fun `timeout remains in flight after the natural refresh raises the allowance`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val sample = graph.poller.poll(account)
        val before = sample.allowances!!.copy(fiveHour = sample.allowances.fiveHour!!.copy(resetTime = clock.now().plusSeconds(30)))
        graph.resets.onPoll(account, before).join()
        api.failNext(GlmCall.RESET_USE, io.github.chhsiching.glmquotanotify.api.GlmError.Network("timeout"))
        graph.resets.use(account, ResetKind.FIVE_HOUR, before)
        clock.advance(Duration.ofMinutes(1))
        val after = before.copy(fiveHour = before.fiveHour!!.copy(remaining = 12000.0, used = 0.0, resetTime = clock.now().plusSeconds(18000)))
        val recreated = io.github.chhsiching.glmquotanotify.reset.ResetManager(clock, graph.store, graph.apiFor, graph.notifier)
        recreated.onPoll(account, after).join()
        recreated.use(account, ResetKind.FIVE_HOUR, after)
        assertThat(recreated.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }
    @Test
    fun `an unrelated Reset disappearing does not resolve the pending target`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val both = """{"code":200,"success":true,"data":{"fiveHourResets":[
            {"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-01 23:59:59","available":true},
            {"recordId":9,"grantType":"DIRECT","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}"""
        val targetOnly = """{"code":200,"success":true,"data":{"fiveHourResets":[
            {"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-01 23:59:59","available":true}],"weekResets":[]}}"""
        api.script(GlmCall.RESETS, both)
        api.script(GlmCall.RESETS, both)
        val sample = graph.poller.poll(account)
        api.failNext(GlmCall.RESET_USE, io.github.chhsiching.glmquotanotify.api.GlmError.Network("timeout"))
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, targetOnly)
        graph.resets.onPoll(account, sample.allowances).join()
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances)
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }
    @Test
    fun `a proven refill cannot resend the same Reset from a stale list`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        val after = sample.allowances!!.copy(fiveHour = sample.allowances.fiveHour!!.copy(remaining = 10000.0, used = 2000.0))
        api.script(GlmCall.ALLOWANCES, """{"code":200,"success":true,"data":{"level":"pro","limits":[
            {"type":"CREDIT_LIMIT","unit":3,"usage":12000,"currentValue":2000,"remaining":10000,"nextResetTime":1795686120000},
            {"type":"CREDIT_LIMIT","unit":6,"usage":60000,"currentValue":31800,"remaining":28200,"nextResetTime":1796045700000}]}}""")
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        assertThat(graph.resets.observation(account).value.attempt).isNull()
        graph.resets.onPoll(account, after).join()
        graph.resets.use(account, ResetKind.FIVE_HOUR, after)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }
    @Test
    fun `a list response arriving after target expiry cannot prove a spend`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        val resume = kotlinx.coroutines.CompletableDeferred<Unit>()
        var waitForList = false
        val delayed = object : io.github.chhsiching.glmquotanotify.api.GlmApi by api {
            override suspend fun resets(): io.github.chhsiching.glmquotanotify.api.GlmResult<io.github.chhsiching.glmquotanotify.api.ResetList> {
                if (waitForList) { started.complete(Unit); resume.await() }
                return api.resets()
            }
        }
        val manager = io.github.chhsiching.glmquotanotify.reset.ResetManager(clock, graph.store, { delayed }, graph.notifier)
        val list = """{"code":200,"success":true,"data":{"fiveHourResets":[
            {"recordId":1,"grantType":"GLOBAL","expireTime":"2026-11-26 16:21:37","available":true}],"weekResets":[]}}"""
        api.script(GlmCall.RESETS, list)
        api.script(GlmCall.RESETS, list)
        val allowances = (api.allowances() as io.github.chhsiching.glmquotanotify.api.GlmResult.Ok).value
        manager.onPoll(account, allowances).join()
        api.failNext(GlmCall.RESET_USE, io.github.chhsiching.glmquotanotify.api.GlmError.Network("timeout"))
        manager.use(account, ResetKind.FIVE_HOUR, allowances)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        waitForList = true
        val poll = manager.onPoll(account, allowances)
        started.await()
        clock.advance(Duration.ofSeconds(31))
        resume.complete(Unit)
        poll.join()
        assertThat(manager.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }
    @Test
    fun `a changed allowance capacity is not proof that the pending Reset was used`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val before = graph.poller.poll(account).allowances!!
        api.failNext(GlmCall.RESET_USE, io.github.chhsiching.glmquotanotify.api.GlmError.Network("timeout"))
        graph.resets.use(account, ResetKind.FIVE_HOUR, before)
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        val changed = before.copy(fiveHour = before.fiveHour!!.copy(usage = 24000.0, remaining = 16000.0, used = 8000.0))
        graph.resets.onPoll(account, changed).join()
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `an unavailable record with a different grant cannot resolve the pending Reset`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val before = graph.poller.poll(account).allowances!!
        api.failNext(GlmCall.RESET_USE, io.github.chhsiching.glmquotanotify.api.GlmError.Network("timeout"))
        graph.resets.use(account, ResetKind.FIVE_HOUR, before)
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[
            {"recordId":1,"grantType":"DIRECT","expireTime":"2026-12-22 23:59:59","available":false}],"weekResets":[]}}""")
        graph.resets.onPoll(account, before).join()
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `a proven target spend remains valid when the allowance response crosses expiry`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        val resume = kotlinx.coroutines.CompletableDeferred<Unit>()
        val delayed = object : io.github.chhsiching.glmquotanotify.api.GlmApi by api {
            override suspend fun allowances(): io.github.chhsiching.glmquotanotify.api.GlmResult<io.github.chhsiching.glmquotanotify.api.Allowances> {
                started.complete(Unit)
                resume.await()
                return api.allowances()
            }
        }
        val manager = io.github.chhsiching.glmquotanotify.reset.ResetManager(clock, graph.store, { delayed }, graph.notifier)
        val list = """{"code":200,"success":true,"data":{"fiveHourResets":[
            {"recordId":1,"grantType":"GLOBAL","expireTime":"2026-11-26 16:20:11","available":true}],"weekResets":[]}}"""
        api.script(GlmCall.RESETS, list)
        api.script(GlmCall.RESETS, list)
        val before = (api.allowances() as io.github.chhsiching.glmquotanotify.api.GlmResult.Ok).value
        manager.onPoll(account, before).join()
        val use = backgroundScope.launch { manager.use(account, ResetKind.FIVE_HOUR, before) }
        runCurrent()
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        clock.advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        started.await()
        clock.advance(Duration.ofSeconds(3))
        resume.complete(Unit)
        use.join()
        assertThat(manager.observation(account).value.attempt).isNull()
        assertThat(manager.observation(account).value.completedMessage).isEqualTo("5 小时额度已重置")
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `accepted Reset with unchanged observations stays pending without success feedback`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()

        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.ACCEPTED)
        assertThat(graph.resets.observation(account).value.completedMessage).isNull()
        assertThat((graph.notifier as RecordingNotifier).recorded.none { it.title == "5 小时额度已重置" }).isTrue()
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)

        graph.clock.advance(Duration.ofMinutes(1))
        graph.resets.onPoll(account, sample.allowances).join()
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.ACCEPTED)
        assertThat(graph.resets.observation(account).value.completedMessage).isNull()
        graph.clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        graph.resets.onPoll(account, sample.allowances).join()
        assertThat(graph.resets.observation(account).value.attempt).isNull()
        assertThat(graph.resets.observation(account).value.completedMessage).isEqualTo("5 小时额度已重置")
        assertThat((graph.notifier as RecordingNotifier).recorded.count { it.title == "5 小时额度已重置" }).isEqualTo(1)
    }
}
