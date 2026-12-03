package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NightInterruptionTest {
    @Test
    fun `the monitor reports an observed night interruption once`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val clock = graph.clock as FixedClock
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        clock.set(Instant.parse("2026-11-25T17:10:00Z"))
        val first = AppModel(graph, backgroundScope)
        first.open()
        runCurrent()
        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        first.close()
        graph.service.stop()
        clock.advance(Duration.ofHours(3).plusMinutes(11))
        graph.service.start(MonitoringMode.RESIDENT)
        runCurrent()
        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        clock.set(Instant.parse("2026-11-26T01:30:00Z"))
        val recovered = AppModel(graph, backgroundScope)
        recovered.open()
        runCurrent()
        assertThat(recovered.nightInterruption).isEqualTo(Duration.ofHours(3).plusMinutes(12))
        recovered.close()
        val reopened = AppModel(graph, backgroundScope)
        reopened.open()
        runCurrent()
        assertThat(reopened.nightInterruption).isNull()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isAtLeast(3)
        assertThat((graph.notifier as RecordingNotifier).recorded).isEmpty()
        reopened.close()
        graph.service.stop()
    }

    @Test
    fun `removing the last account does not turn time without an account into an interruption`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        clock.set(Instant.parse("2026-11-25T17:10:00Z"))
        val first = AppModel(graph, backgroundScope)
        first.open()
        runCurrent()
        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        first.close()
        graph.poller.removeAccount(account)
        graph.service.stop()
        clock.advance(Duration.ofHours(3).plusMinutes(11))
        graph.store.addAccount(account.name, account.key)
        graph.service.start(MonitoringMode.RESIDENT)
        runCurrent()
        clock.advance(Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        clock.set(Instant.parse("2026-11-26T01:30:00Z"))
        val reopened = AppModel(graph, backgroundScope)
        reopened.open()
        runCurrent()
        assertThat(reopened.nightInterruption).isNull()
        reopened.close()
        graph.service.stop()
    }

    @Test
    fun `a poll completing after On-demand was selected cannot create a false night report`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = backgroundScope)
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val first = Instant.parse("2026-11-25T17:10:00Z")
        graph.store.recordResidentPoll(account, first, Duration.ofMinutes(1))
        graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
        graph.store.recordResidentPoll(account, first.plusSeconds(60), Duration.ofMinutes(1))
        graph.store.saveMonitoringMode(MonitoringMode.RESIDENT)
        graph.store.recordResidentPoll(account, first.plus(Duration.ofHours(3).plusMinutes(12)), Duration.ofMinutes(1))
        clock.set(Instant.parse("2026-11-26T01:30:00Z"))
        val reopened = AppModel(graph, backgroundScope)
        reopened.open()
        runCurrent()
        assertThat(reopened.nightInterruption).isNull()
        assertThat((graph.apiFor(account.key) as FakeGlmApi).requests.count { it.call == GlmCall.ALLOWANCES }).isAtLeast(1)
        assertThat((graph.notifier as RecordingNotifier).recorded).isEmpty()
        reopened.close()
        graph.service.stop()
    }
}
