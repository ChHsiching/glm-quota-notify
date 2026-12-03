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
class StatisticsPollingTest {
    @Test
    fun `slow statistics never stops the allowance cadence or manual refresh`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        api.delayNext(GlmCall.USAGE_DETAIL_TODAY, 120_000)
        val model = AppModel(graph, backgroundScope)
        backgroundScope.launch { model.open() }
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.USAGE_DETAIL_TODAY }).isEqualTo(1)
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)

        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        val beforeRefresh = api.requests.count { it.call == GlmCall.ALLOWANCES }
        assertThat(beforeRefresh).isAtLeast(2)
        assertThat(api.requests.count { it.call == GlmCall.USAGE_DETAIL_TODAY }).isEqualTo(1)
        model.refresh()
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(beforeRefresh + 1)
        model.close()
    }

    @Test
    fun `switching accounts clears old usage while the new poll is pending`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        assertThat(model.dailyUsage?.today?.summary?.totalCredits?.value).isEqualTo(4560.0)

        model.openAccountPage()
        model.editName("second")
        model.pasteKey("second-fake-key")
        runCurrent()
        assertThat(model.form.verified).isTrue()
        val secondApi = graph.apiFor("second-fake-key") as FakeGlmApi
        secondApi.delayNext(GlmCall.ALLOWANCES, 120_000)
        model.submitAccount()
        runCurrent()

        assertThat(model.account?.key).isEqualTo("second-fake-key")
        assertThat(model.dailyUsage).isNull()
        model.close()
    }

}
