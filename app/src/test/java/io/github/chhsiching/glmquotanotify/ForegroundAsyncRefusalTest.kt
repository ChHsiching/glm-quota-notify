package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ForegroundAsyncRefusalTest {
    @Test
    fun `a later service promotion failure falls back to foreground polling`() = runTest {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val service = object : MonitorService {
            var failed = false
            override val managesPolling = true
            override val startFailed get() = failed
            override fun start(mode: MonitoringMode) {}
            override fun stop() {}
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, resets = base.resets)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        service.failed = true
        (graph.clock as FixedClock).advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()
        graph.clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        model.close()
    }
}
