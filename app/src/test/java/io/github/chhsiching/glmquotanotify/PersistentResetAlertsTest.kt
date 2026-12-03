package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import java.time.Duration
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentResetAlertsTest {
    @Test
    fun `a reopened store remembers delivered events per Reset`() = runTest {
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray): ByteArray = plain
            override fun decrypt(blob: ByteArray): ByteArray = blob
        }
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val notifier = RecordingNotifier()
        val dir = File("build/tmp/reset-alert-${System.nanoTime()}")
        val original = FileAccountStore(dir, cipher)
        original.addAccount("first", "fake-key")
        val account = original.accounts().single()
        val allowances = (api.allowances() as GlmResult.Ok).value
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        val manager = ResetManager(clock, original, { api }, notifier)
        manager.onPoll(account, allowances)
        clock.advance(Duration.ofMinutes(1))
        manager.onPoll(account, allowances)
        assertThat(notifier.recorded.count { it.title == "获得 1 次重置额度" }).isEqualTo(2)

        val reopened = FileAccountStore(dir, cipher)
        val recreated = ResetManager(clock, reopened, { api }, notifier)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        recreated.onPoll(account, allowances)
        clock.advance(Duration.ofMinutes(1))
        recreated.onPoll(account, allowances)
        assertThat(notifier.recorded.count { it.title == "获得 1 次重置额度" }).isEqualTo(2)
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `a successful list survives interruption before its obtained alert is posted`() = runTest {
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray): ByteArray = plain
            override fun decrypt(blob: ByteArray): ByteArray = blob
        }
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val dir = File("build/tmp/reset-alert-interruption-${System.nanoTime()}")
        val original = FileAccountStore(dir, cipher)
        original.addAccount("first", "fake-key")
        val account = original.accounts().single()
        val allowances = (api.allowances() as GlmResult.Ok).value
        val interrupted = object : io.github.chhsiching.glmquotanotify.notify.Notifier {
            override suspend fun post(notification: io.github.chhsiching.glmquotanotify.notify.GqnNotification) {
                if (notification.title == "获得 1 次重置额度") throw kotlinx.coroutines.CancellationException("simulated interruption")
            }
        }
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        val manager = ResetManager(clock, original, { api }, interrupted)
        manager.onPoll(account, allowances)
        clock.advance(Duration.ofMinutes(1))
        manager.onPoll(account, allowances)

        val notifier = RecordingNotifier()
        val reopened = FileAccountStore(dir, cipher)
        val recreated = ResetManager(clock, reopened, { api }, notifier)
        recreated.onPoll(account, allowances)
        assertThat(notifier.recorded.count { it.title == "获得 1 次重置额度" }).isEqualTo(2)
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

}
