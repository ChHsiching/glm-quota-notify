package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.service.InMemoryMonitorService
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import kotlinx.coroutines.launch
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResidentMonitoringTest {
    @Test
    fun `resident monitoring keeps collecting Samples after the app closes`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.close()
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        graph.service.stop()
    }
    @Test
    fun `restriction slows only background polling to the attempted fifteen minute cadence`() = runTest {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val service = InMemoryMonitorService(backgroundScope, base.store, base.poller) { true }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, isBackgroundRestricted = { true }, resets = base.resets)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        model.close()
        runCurrent()
        graph.clock.advance(Duration.ofMinutes(14).plusSeconds(59))
        advanceTimeBy(899_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        graph.clock.advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(3)
        service.stop()
    }

    @Test
    fun `Resident resumes an accepted Reset confirmation while the app is closed`() = runTest {
        val original = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = original.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = original.store.accounts().single()
        val sample = original.poller.poll(account)
        val use = backgroundScope.launch { original.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        use.cancel()
        runCurrent()
        val resets = ResetManager(original.clock, original.store, original.apiFor, original.notifier)
        val poller = AlertingPoller(DefaultPoller(original.clock, original.store, resets, original.apiFor),
            AllowanceAlerts(original.store, original.notifier))
        val service = InMemoryMonitorService(backgroundScope, original.store, poller) { false }
        val graph = GqnGraph(original.clock, original.notifier, original.store, poller, original.plan, service,
            original.apiFor, resets = resets)
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.close()
        runCurrent()
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(3)
        assertThat(resets.observation(account).value.attempt).isNull()
        service.stop()
    }

    @Test
    fun `the open monitor receives service Samples without a second periodic producer`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val low = ScenarioReader.readResource("alert-low15").account.payloads.getValue(GlmCall.ALLOWANCES)
        api.script(GlmCall.ALLOWANCES, low.toString())
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(model.allowances?.fiveHour?.remaining).isEqualTo(1080.0)
        model.close()
        graph.service.stop()
    }

}
