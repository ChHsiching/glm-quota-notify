package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import kotlinx.coroutines.launch
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnDemandMonitoringTest {
    @Test
    fun `on-demand sends no alerts and stops polling when the app closes`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.chooseMonitoringMode(MonitoringMode.ON_DEMAND)
        runCurrent()
        val low = ScenarioReader.readResource("alert-low15").account.payloads.getValue(GlmCall.ALLOWANCES)
        api.script(GlmCall.ALLOWANCES, low.toString())
        model.refresh()
        runCurrent()
        assertThat(notifier.recorded).isEmpty()
        model.close()
        val requests = api.requests.size
        (graph.clock as FixedClock).advance(Duration.ofMinutes(20))
        advanceTimeBy(Duration.ofMinutes(20).toMillis())
        runCurrent()
        assertThat(api.requests).hasSize(requests)
        assertThat(notifier.recorded).isEmpty()
    }
    @Test
    fun `a manual Reset in On-demand shows feedback without sending an alert`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
        val account = graph.store.accounts().single()
        val sample = graph.poller.poll(account)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        assertThat(graph.resets.observation(account).value.completedMessage).isEqualTo("5 小时额度已重置")
        assertThat((graph.notifier as RecordingNotifier).recorded).isEmpty()
    }

}
