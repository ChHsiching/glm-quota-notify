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
class StatisticsActivityPollingTest {
    @Test
    fun slowActivityDoesNotStopPollingOrLeakIntoAnotherAccount() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val first = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        first.delayNext(GlmCall.ACTIVITY, 120_000)
        first.script(GlmCall.ACTIVITY, activity(11_111))
        model.openStatisticsPage()
        runCurrent()
        assertThat(first.requests.count { it.call == GlmCall.ACTIVITY }).isEqualTo(1)
        val before = first.requests.count { it.call == GlmCall.ALLOWANCES }
        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(first.requests.count { it.call == GlmCall.ALLOWANCES }).isGreaterThan(before)

        model.openAccountPage()
        model.editName("second")
        model.pasteKey("second-fake-key")
        runCurrent()
        val second = graph.apiFor("second-fake-key") as FakeGlmApi
        second.script(GlmCall.ACTIVITY, activity(99_999))
        model.submitAccount()
        runCurrent()
        assertThat(model.activityUsage).isNull()
        model.openStatisticsPage()
        runCurrent()
        assertThat(model.activityUsage?.days?.last()?.tokens).isEqualTo(99_999.0)
        advanceTimeBy(120_000)
        runCurrent()
        assertThat(model.account?.name).isEqualTo("second")
        assertThat(model.activityUsage?.days?.last()?.tokens).isEqualTo(99_999.0)
        model.close()
    }

    private fun activity(tokens: Int) = """
        {"code":200,"data":{"series":[{"date":"2026-11-26","totalTokens":$tokens,"modelCallCount":1}]}}
    """.trimIndent()
}
