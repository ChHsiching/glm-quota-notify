package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentResetUseTest {
    private val cipher = object : KeyCipher {
        override fun encrypt(plain: ByteArray): ByteArray = plain
        override fun decrypt(blob: ByteArray): ByteArray = blob
    }

    @Test
    fun `a reopened store blocks an unknown request only for its own account`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val notifier = RecordingNotifier()
        val dir = File("build/tmp/reset-attempt-${System.nanoTime()}")
        val first = Account("first", "fake-first")
        val second = Account("second", "fake-second")
        val original = FileAccountStore(dir, cipher)
        val allowances = (api.allowances() as GlmResult.Ok).value
        val manager = ResetManager(clock, original, { api }, notifier)
        manager.onPoll(first, allowances)
        api.failNext(GlmCall.RESET_USE, GlmError.Network("timeout"))
        manager.use(first, ResetKind.FIVE_HOUR, allowances)

        val reopened = FileAccountStore(dir, cipher)
        val recreated = ResetManager(clock, reopened, { api }, notifier)
        recreated.onPoll(first, allowances)
        recreated.use(first, ResetKind.FIVE_HOUR, allowances)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)

        recreated.onPoll(second, allowances)
        api.failNext(GlmCall.RESET_USE, GlmError.Network("timeout"))
        recreated.use(second, ResetKind.FIVE_HOUR, allowances)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(2)
    }
}
