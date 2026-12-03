package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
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
}
