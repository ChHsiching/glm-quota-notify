package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MultiAccountTest {
    @Test
    fun `an account failure does not prevent another account from being polled`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        firstApi.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("refused"))

        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        assertThat(secondApi.requests.any { it.call == GlmCall.ALLOWANCES }).isTrue()
        assertThat(model.refused).isEqualTo("refused")
        assertThat(graph.store.latestSuccessful(second)?.allowances).isNotNull()
    }

    @Test
    fun `every account continues polling while the monitor is open`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        (graph.clock as io.github.chhsiching.glmquotanotify.seam.FixedClock).advance(java.time.Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()

        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }

}
