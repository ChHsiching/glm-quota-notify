package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import java.time.Duration
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentExpiredResetLedgerTest {
    @Test
    fun `successful list and expiry survive recreation without duplicating account records`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        val dir = File("build/tmp/expired-reset-${System.nanoTime()}")
        val first = FileAccountStore(dir, cipher)
        first.addAccount("first", "fake-first")
        first.addAccount("second", "fake-second")
        val account = Account("first", "fake-first")
        val other = Account("second", "fake-second")
        scenario.seedSamples(first, account)
        scenario.seedSamples(first, other)
        val manager = ResetManager(clock, first, { api }, RecordingNotifier())
        val poller = DefaultPoller(clock, first, manager) { api }
        api.script(GlmCall.RESETS, window)
        poller.poll(account)
        withContext(Dispatchers.Default) { withTimeout(5000) { while (manager.observation(account).value.list?.fiveHourResets?.singleOrNull()?.recordId != 44L) delay(10) } }

        val reopened = FileAccountStore(dir, cipher)
        val manager2 = ResetManager(clock, reopened, { api }, RecordingNotifier())
        val poller2 = DefaultPoller(clock, reopened, manager2) { api }
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, empty)
        poller2.poll(account)
        withContext(Dispatchers.Default) { withTimeout(5000) { while (manager2.observation(account).value.list?.fiveHourResets?.isNotEmpty() != false) delay(10) } }
        assertThat(reopened.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
        assertThat(reopened.wastedCredits(other, clock.now()).expiredResets).isEqualTo(0.0)

        val again = FileAccountStore(dir, cipher)
        assertThat(again.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
        val manager3 = ResetManager(clock, again, { api }, RecordingNotifier())
        val poller3 = DefaultPoller(clock, again, manager3) { api }
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, window)
        poller3.poll(account)
        assertThat(again.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
    }

    @Test
    fun `retained unavailable expiry survives a reopened store`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        val dir = File("build/tmp/retained-expiry-${System.nanoTime()}")
        val first = FileAccountStore(dir, cipher)
        first.addAccount("first", "fake-first")
        val account = Account("first", "fake-first")
        val manager = ResetManager(clock, first, { api }, RecordingNotifier())
        val poller = DefaultPoller(clock, first, manager) { api }
        api.script(GlmCall.RESETS, window)
        poller.poll(account)
        withContext(Dispatchers.Default) { withTimeout(5000) {
            while (manager.observation(account).value.list?.fiveHourResets?.singleOrNull()?.recordId != 44L) delay(10)
        } }
        val reopened = FileAccountStore(dir, cipher)
        val manager2 = ResetManager(clock, reopened, { api }, RecordingNotifier())
        val poller2 = DefaultPoller(clock, reopened, manager2) { api }
        clock.advance(Duration.ofSeconds(65))
        api.script(GlmCall.RESETS, window.replace("\"available\":true", "\"available\":false"))
        poller2.poll(account)
        withContext(Dispatchers.Default) { withTimeout(5000) {
            while (manager2.observation(account).value.list?.fiveHourResets?.singleOrNull()?.available != false) delay(10)
        } }
        val again = FileAccountStore(dir, cipher)
        assertThat(again.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
    }

    private val window = """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":44,"grantType":"GLOBAL","expireTime":"2026-11-26 16:21:07","available":true}],"weekResets":[]}}"""
    private val empty = """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}"""
}
