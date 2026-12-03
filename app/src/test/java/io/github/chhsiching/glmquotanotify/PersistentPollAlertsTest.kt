package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentPollAlertsTest {
    @Test
    fun `peak and failure delivery survive a recreated store`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(Instant.parse("2026-11-26T05:50:00Z"))
        val dir = File("build/tmp/poll-alerts-${System.nanoTime()}")
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        fun store() = FileAccountStore(dir, cipher)
        fun poller(store: FileAccountStore, recorder: RecordingNotifier) =
            AlertingPoller(DefaultPoller(clock, store) { api }, AllowanceAlerts(store, recorder))
        val first = store()
        first.addAccount("小明", "fake-key")
        val account = first.accounts().single()
        val initial = RecordingNotifier()
        val firstPoller = poller(first, initial)
        firstPoller.poll(account)
        assertThat(initial.recorded.count { it.title == "10 分钟后进入高峰时段" }).isEqualTo(1)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        firstPoller.poll(account)
        val reopened = store()
        val second = RecordingNotifier()
        val secondPoller = poller(reopened, second)
        secondPoller.poll(account)
        secondPoller.poll(account)
        assertThat(second.recorded.count { it.title == "无法更新额度" }).isEqualTo(1)
        assertThat(second.recorded.count { it.title == "10 分钟后进入高峰时段" }).isEqualTo(0)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        secondPoller.poll(account)
        assertThat(second.recorded.count { it.title == "Key 已失效" }).isEqualTo(1)
        val afterRestart = RecordingNotifier()
        poller(store(), afterRestart).poll(account)
        assertThat(afterRestart.recorded).isEmpty()
    }
}
