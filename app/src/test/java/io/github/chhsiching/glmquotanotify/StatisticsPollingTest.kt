package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
        val model = AppModel(graph, backgroundScope, recordDispatcher = StandardTestDispatcher(testScheduler))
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
        val model = AppModel(graph, backgroundScope, recordDispatcher = StandardTestDispatcher(testScheduler))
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

    @Test
    fun `reopening a recent range on a new day requests the new dates`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope, recordDispatcher = StandardTestDispatcher(testScheduler))
        model.open()
        runCurrent()
        model.openStatisticsPage()
        model.selectStatisticsRange(1)
        runCurrent()
        model.closeStatisticsPage()
        clock.advance(Duration.ofDays(1))
        api.script(GlmCall.USAGE_DETAIL_DAYS, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":9999}},
             "modelUsage":{"xTime":["2026-11-27"],"modelDataList":[]}}}
        """.trimIndent())
        model.openStatisticsPage()
        runCurrent()
        assertThat(model.periodUsage?.current?.summary?.totalCredits?.value).isEqualTo(9999.0)
        assertThat(api.requests.filter { it.call == GlmCall.USAGE_DETAIL_DAYS }.takeLast(2).first().query["startTime"])
            .isEqualTo("2026-11-21 00:00:00")
        model.close()
    }

    @Test
    fun `slow history cannot stop allowance polling or leak across accounts`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val firstApi = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope, recordDispatcher = StandardTestDispatcher(testScheduler))
        model.open()
        runCurrent()
        firstApi.delayNext(GlmCall.USAGE_DETAIL_DAYS, 120_000)
        model.openStatisticsPage()
        model.selectStatisticsRange(1)
        runCurrent()
        val before = firstApi.requests.count { it.call == GlmCall.ALLOWANCES }
        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isGreaterThan(before)

        model.openAccountPage()
        model.editName("second")
        model.pasteKey("second-fake-key")
        runCurrent()
        val secondApi = graph.apiFor("second-fake-key") as FakeGlmApi
        secondApi.script(GlmCall.USAGE_DETAIL_DAYS, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":1234}},
             "modelUsage":{"xTime":["2026-11-26"],"modelDataList":[]}}}
        """.trimIndent())
        model.submitAccount()
        runCurrent()
        assertThat(model.account?.key).isEqualTo("second-fake-key")
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
        model.openStatisticsPage()
        runCurrent()
        assertThat(model.periodUsage?.current?.summary?.totalCredits?.value).isEqualTo(1234.0)
        advanceTimeBy(120_000)
        runCurrent()
        assertThat(model.account?.name).isEqualTo("second")
        assertThat(model.periodUsage?.current?.summary?.totalCredits?.value).isEqualTo(1234.0)
        model.close()
    }

    @Test
    fun `resuming with a different account discards the former range`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope, recordDispatcher = StandardTestDispatcher(testScheduler))
        model.open()
        runCurrent()
        model.openAccountPage()
        model.editName("second")
        model.pasteKey("second-fake-key")
        runCurrent()
        val secondApi = graph.apiFor("second-fake-key") as FakeGlmApi
        secondApi.script(GlmCall.USAGE_DETAIL_DAYS, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":1234}},
             "modelUsage":{"xTime":["2026-11-26"],"modelDataList":[]}}}
        """.trimIndent())
        model.submitAccount()
        runCurrent()
        assertThat(model.account?.key).isEqualTo("second-fake-key")
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
        model.openStatisticsPage()
        model.selectStatisticsRange(1)
        runCurrent()
        assertThat(model.periodUsage?.current?.summary?.totalCredits?.value).isEqualTo(1234.0)

        model.close()
        val first = graph.store.accounts().first()
        model.openNotification(accountId(first))
        runCurrent()
        model.open()
        runCurrent()
        model.openStatisticsPage()
        runCurrent()
        assertThat(model.account?.key).isEqualTo(FakeGlmApi.DEFAULT_KEY)
        assertThat(model.periodUsage?.current?.summary?.totalCredits?.value).isEqualTo(28200.0)
        model.close()
    }

}
