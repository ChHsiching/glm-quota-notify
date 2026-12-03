package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.ResidentStart
import io.github.chhsiching.glmquotanotify.service.ResidentStartReason
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SurvivalPersistenceTest {
    @Test
    fun `observed starts and the once-only night report survive storage reopening`() = runBlocking {
        val dir = File("build/tmp/survival-${System.nanoTime()}")
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        val store = FileAccountStore(dir, cipher)
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val clock = base.clock as FixedClock
        val account = Account("Test account", FakeGlmApi.DEFAULT_KEY)
        store.addAccount(account.name, account.key)
        val resets = ResetManager(clock, store, base.apiFor, base.notifier)
        val poller = AlertingPoller(DefaultPoller(clock, store, resets, base.apiFor), AllowanceAlerts(store, base.notifier))
        val first = Instant.parse("2026-11-25T17:10:00Z")
        clock.set(first)
        store.recordResidentPoll(account, poller.poll(account).fetchedAt, Duration.ofMinutes(1))
        clock.set(first.plus(Duration.ofHours(3).plusMinutes(12)))
        store.recordResidentPoll(account, poller.poll(account).fetchedAt, Duration.ofMinutes(1))
        val start = ResidentStart(clock.now(), ResidentStartReason.WATCHDOG)
        store.recordResidentStart(start)
        val reopened = FileAccountStore(dir, cipher)
        assertThat(reopened.residentStarts(first)).containsExactly(start)
        val morning = Instant.parse("2026-11-26T01:30:00Z")
        assertThat(reopened.takeLastNightInterruption(morning)).isEqualTo(Duration.ofHours(3).plusMinutes(12))
        assertThat(FileAccountStore(dir, cipher).takeLastNightInterruption(morning)).isNull()
        store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
        store.saveMonitoringMode(MonitoringMode.RESIDENT)
        val nextNight = first.plus(Duration.ofDays(1))
        store.recordResidentPoll(account, nextNight, Duration.ofMinutes(1))
        store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
        store.recordResidentPoll(account, nextNight.plusSeconds(60), Duration.ofMinutes(1))
        store.saveMonitoringMode(MonitoringMode.RESIDENT)
        store.recordResidentPoll(account, nextNight.plus(Duration.ofHours(3).plusMinutes(12)), Duration.ofMinutes(1))
        assertThat(FileAccountStore(dir, cipher).takeLastNightInterruption(morning.plus(Duration.ofDays(1)))).isNull()
        assertThat((base.apiFor(account.key) as FakeGlmApi).requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat((base.notifier as RecordingNotifier).recorded).isEmpty()
    }
}
