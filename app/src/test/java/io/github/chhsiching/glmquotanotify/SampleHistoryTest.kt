package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SampleHistoryTest {
    @Test
    fun `an answered poll keeps its allowances and server time`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val model = AppModel(graph, backgroundScope)
        model.open()

        val samples = graph.store.history().first()
        assertThat(samples).hasSize(1)
        assertThat(samples.single().fetchedAt).isEqualTo(scenario.now)
        assertThat(samples.single().allowances?.fiveHour?.remaining).isEqualTo(7440.0)
        assertThat(samples.single().allowances?.weekly?.remaining).isEqualTo(28200.0)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a failed poll keeps its outcome without erasing the last successful Sample`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        model.refresh()
        runCurrent()

        val samples = graph.store.history().first()
        assertThat(samples).hasSize(2)
        assertThat(samples.first().allowances?.fiveHour?.remaining).isEqualTo(7440.0)
        assertThat(samples.last().error).isInstanceOf(GlmError.Network::class.java)
    }
}
