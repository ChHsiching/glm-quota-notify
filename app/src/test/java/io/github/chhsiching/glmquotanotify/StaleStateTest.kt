package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaleStateTest {
    @Test
    fun `two minutes without an answer keeps the reading and marks the plan data stale`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val model = AppModel(graph, backgroundScope)
        model.open()
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        val clock = graph.clock as FixedClock
        runCurrent()
        clock.advance(Duration.ofSeconds(119))
        advanceTimeBy(119_000)
        runCurrent()
        assertThat(model.stale).isFalse()
        clock.advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()

        assertThat(model.stale).isTrue()
        assertThat(model.planSample?.stale).isTrue()
        assertThat(model.allowances?.fiveHour?.remaining).isEqualTo(7440.0)
        assertThat(model.refreshedAt).isEqualTo(scenario.now)
    }

    @Test
    fun `two minutes offline from first open reports stale without inventing a reading`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(2))
        advanceTimeBy(120_000)
        runCurrent()

        assertThat(model.stale).isTrue()
        assertThat(model.allowances).isNull()
        assertThat(model.refreshedAt).isNull()
    }
    @Test
    fun `an unanswered first poll becomes stale while the request is in flight`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.delayNext(GlmCall.ALLOWANCES, 180_000)
        val model = AppModel(graph, backgroundScope)
        val opening = backgroundScope.launch { model.open() }
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(2))
        advanceTimeBy(120_000)
        runCurrent()

        assertThat(model.stale).isTrue()
        assertThat(model.refreshedAt).isNull()
        opening.cancel()
    }
}
