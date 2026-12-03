package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentRecordsTest {
    @Test
    fun `one hundred days fold into account curves and survive retries and reopen`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(Instant.parse("2026-01-01T00:00:00Z"))
        val fake = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val dir = File("build/tmp/records-${System.nanoTime()}")
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        var store = FileAccountStore(dir, cipher)
        var poller = DefaultPoller(clock, store) { fake }
        val first = Account("first", "fake-first")
        val second = Account("second", "fake-second")
        val start = clock.now()

        suspend fun poll(account: Account, day: Int, hour: Int, left: Int) {
            val at = start.plusSeconds(day * 86400L + hour * 3600L)
            val end = start.plusSeconds(day * 86400L + 5 * 3600L)
            val week = start.plusSeconds((day / 7 + 1) * 7L * 86400L)
            clock.set(at)
            fake.script(GlmCall.ALLOWANCES, payload(end, left, week, 5000 - day % 7 * 300))
            poller.poll(account)
        }
        for (day in 0 until 100) {
            poll(first, day, 0, 800)
            poll(first, day, 1, 400)
            if (day == 0) poll(second, day, 1, 123)
            if (day == 50) {
                store = FileAccountStore(dir, cipher)
                poller = DefaultPoller(clock, store) { fake }
            }
        }
        poll(first, 99, 1, 400)
        poll(first, 0, 1, 400)
        clock.set(start.plusSeconds(99L * 86400 + 3600))
        val reopened = FileAccountStore(dir, cipher)
        val records = reopened.records(first, clock.now())
        val windows = records.filter { it.kind == PeriodKind.FIVE_HOUR }
        assertThat(windows).hasSize(100)
        val oldest = windows.minBy { it.start }
        assertThat(oldest.remaining).isEqualTo(400.0)
        assertThat(oldest.curve.map { it.remaining }).containsExactly(800.0, 400.0).inOrder()
        val cycles = records.filter { it.kind == PeriodKind.WEEKLY }
        assertThat(cycles).hasSize(15)
        val oldestCycle = cycles.minBy { it.start }
        assertThat(oldestCycle.end).isEqualTo(start.plusSeconds(7L * 86400))
        assertThat(oldestCycle.remaining).isEqualTo(3200.0)
        assertThat(oldestCycle.curve).hasSize(14)
        assertThat(reopened.history(first).first().all { !it.fetchedAt.isBefore(clock.now().minusSeconds(90L * 86400)) }).isTrue()
        assertThat(reopened.records(second, clock.now()).filter { it.kind == PeriodKind.FIVE_HOUR }.single().remaining).isEqualTo(123.0)
    }

    private fun payload(windowEnd: Instant, windowLeft: Int, weekEnd: Instant, weekLeft: Int) =
        """{"code":200,"data":{"level":"pro","limits":[
          {"unit":3,"usage":1000,"remaining":$windowLeft,"currentValue":${1000-windowLeft},"nextResetTime":${windowEnd.toEpochMilli()}},
          {"unit":6,"usage":6000,"remaining":$weekLeft,"currentValue":${6000-weekLeft},"nextResetTime":${weekEnd.toEpochMilli()}}
        ]}}"""
}
