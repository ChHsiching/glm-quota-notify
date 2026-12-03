package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.service.pollConfiguredOnce
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MultiAccountModesTest {
    @Test
    fun `On-demand polls every account only while the app is open`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second), residentScope = backgroundScope)
        graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.selectAccount(second)
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(model.account).isEqualTo(second)
        model.close()
        graph.clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(graph.service.running).isFalse()
    }

    @Test
    fun `Resident uses one producer for all accounts and keeps running after close`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second), residentScope = backgroundScope)
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.selectAccount(second)
        runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(model.account).isEqualTo(second)
        model.close()
        graph.clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(3)
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(3)
        graph.service.stop()
    }

    @Test
    fun `Resident keeps another accounts ten second cadence while the selected account is slow`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second), residentScope = backgroundScope)
        (graph.apiFor(first.key) as FakeGlmApi).delayNext(GlmCall.ALLOWANCES, 30_000)
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        secondApi.script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"unit":3,"usage":12000,"currentValue":10800,"remaining":1200,"nextResetTime":1795686120000},
              {"unit":6,"usage":60000,"currentValue":31800,"remaining":28200,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        val model = AppModel(graph, backgroundScope)
        val opening = backgroundScope.launch { model.open() }
        runCurrent()
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        (graph.clock as FixedClock).advance(Duration.ofSeconds(10))
        advanceTimeBy(10_000)
        runCurrent()
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(opening.isCompleted).isFalse()
        model.close()
        graph.service.stop()
    }

    @Test
    fun `removing accounts reschedules Resident and stops it after the last removal`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second), residentScope = backgroundScope)
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.editAccount(first)
        model.askToRemoveAccount()
        model.confirmAccountRemoval()
        runCurrent()
        assertThat(graph.store.accounts()).containsExactly(second)
        assertThat(graph.service.running).isTrue()
        val firstCount = firstApi.requests.count { it.call == GlmCall.ALLOWANCES }
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(firstCount)
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        model.editAccount(second)
        model.askToRemoveAccount()
        model.confirmAccountRemoval()
        runCurrent()
        assertThat(graph.store.accounts()).isEmpty()
        assertThat(graph.service.running).isFalse()
    }
    @Test
    fun `a slow recovery poll does not delay another account`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        (graph.apiFor(first.key) as FakeGlmApi).delayNext(GlmCall.ALLOWANCES, 30_000)
        val other = graph.apiFor(second.key) as FakeGlmApi
        val recovery = backgroundScope.launch { pollConfiguredOnce(graph.store, graph.poller) }
        runCurrent()
        assertThat(recovery.isCompleted).isFalse()
        assertThat(other.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        assertThat(graph.store.latestSuccessful(second)?.allowances).isNotNull()
    }

}
