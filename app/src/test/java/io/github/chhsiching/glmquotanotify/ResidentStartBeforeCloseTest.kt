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
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResidentStartBeforeCloseTest {
    @Test
    fun `Resident starts before a slow first request can be interrupted by closing the app`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.delayNext(GlmCall.ALLOWANCES, 120_000)
        val model = AppModel(graph, backgroundScope)
        val opening = backgroundScope.launch { model.open() }
        runCurrent()
        model.close()
        opening.cancel()
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        graph.service.stop()
    }
}
