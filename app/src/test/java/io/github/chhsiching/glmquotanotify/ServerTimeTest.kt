package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ServerTimeTest {
    @Test
    fun `a phone ninety seconds fast shows the server refresh time`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val phone = graph.clock as FixedClock
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.scriptDate(GlmCall.ALLOWANCES, scenario.now)
        phone.advance(Duration.ofSeconds(90))
        val model = AppModel(graph, backgroundScope)

        model.open()

        assertThat(model.refreshedAt).isEqualTo(scenario.now)
        assertThat(graph.clock.now()).isEqualTo(scenario.now)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the displayed time follows the median of recent Date headers`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        listOf(10L, 30L, 90L).forEach { api.scriptDate(GlmCall.ALLOWANCES, scenario.now.plusSeconds(it)) }
        val model = AppModel(graph, backgroundScope)
        model.open()
        model.refresh()
        runCurrent()
        model.refresh()
        runCurrent()

        assertThat(graph.clock.now()).isEqualTo(scenario.now.plusSeconds(30))
        assertThat(model.refreshedAt).isEqualTo(scenario.now.plusSeconds(30))
    }
    @Test
    fun `the server offset survives reopening with no network response`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val first = GqnGraph.fake(scenario)
        (first.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi).scriptDate(GlmCall.ALLOWANCES, scenario.now)
        (first.clock as FixedClock).advance(Duration.ofSeconds(90))
        val model = AppModel(first, backgroundScope)
        model.open()
        model.close()
        (first.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi).failAlways(
            GlmCall.ALLOWANCES, GlmError.Network("offline"),
        )
        val nextClock = FixedClock(scenario.now.plusSeconds(120))
        val reopened = GqnGraph(
            clock = nextClock, notifier = first.notifier,
            store = first.store, poller = io.github.chhsiching.glmquotanotify.poller.DefaultPoller(nextClock, first.store, first.apiFor), plan = first.plan,
            service = first.service, apiFor = first.apiFor,
        )
        val reopenedModel = AppModel(reopened, backgroundScope)
        reopenedModel.open()

        assertThat(reopened.clock.now()).isEqualTo(scenario.now.plusSeconds(30))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a slow Reset-list request cannot delay an allowance Sample`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.delayNext(GlmCall.RESETS, 120_000)
        val model = AppModel(graph, backgroundScope)
        val opening = backgroundScope.async { model.open() }
        runCurrent()

        assertThat(opening.isCompleted).isTrue()
        assertThat(model.allowances).isNotNull()
        assertThat(model.refreshedAt).isEqualTo(scenario.now)
        assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(1)
    }
}
