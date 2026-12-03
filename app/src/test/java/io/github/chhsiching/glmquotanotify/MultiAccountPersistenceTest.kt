package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.reset.ResetAttempt
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import io.github.chhsiching.glmquotanotify.store.accountId
import java.io.File
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MultiAccountPersistenceTest {
    private val cipher = object : KeyCipher {
        override fun encrypt(plain: ByteArray): ByteArray = plain.map { (it.toInt() xor 0x31).toByte() }.toByteArray()
        override fun decrypt(blob: ByteArray): ByteArray = encrypt(blob)
    }

    @Test
    fun `removal persists while a pending Reset remains a gate for the same key`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val dir = File("build/tmp/account-removal-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val first = Account("小明", "first-test-key")
        val other = Account("工作机", "second-test-key")
        store.addAccount(first.name, first.key)
        store.addAccount(other.name, other.key)
        store.saveSelectedAccountId(accountId(first))
        val clock = FixedClock(scenario.now.minus(Duration.ofDays(100)))
        val apis = ConcurrentHashMap<String, FakeGlmApi>()
        val apiFor: (String) -> FakeGlmApi = { key -> apis.computeIfAbsent(key) { FakeGlmApi(scenario, key, clock::phoneNow) } }
        val resets = ResetManager(clock, store, apiFor, RecordingNotifier())
        val poller = DefaultPoller(clock, store, resets, apiFor)
        poller.poll(first)
        clock.set(scenario.now)
        poller.poll(first)
        poller.poll(other)
        assertThat(store.recordReadings(first)).isNotEmpty()
        assertThat(store.renameAccount(first, "新的名称")).isTrue()
        val renamed = Account("新的名称", first.key)
        assertThat(FileAccountStore(dir, cipher).selectedAccountId()).isEqualTo(accountId(renamed))
        val attempt = ResetAttempt(ResetUseRequest("PERSONAL", "FIVE_HOUR", 42, "test-request", "GLOBAL"),
            clock.now(), 1, 5.0, ResetPhase.IN_FLIGHT)
        assertThat(store.beginReset(renamed, attempt)).isTrue()

        poller.removeAccount(renamed)
        val reopened = FileAccountStore(dir, cipher)
        assertThat(reopened.accounts()).containsExactly(other)
        assertThat(reopened.history(renamed).first()).isEmpty()
        assertThat(reopened.recordReadings(renamed)).isEmpty()
        assertThat(reopened.latestSuccessful(other)).isNotNull()
        reopened.addAccount(renamed.name, renamed.key)
        assertThat(reopened.resetAttempt(renamed)).isEqualTo(attempt)
        assertThat(reopened.beginReset(renamed, attempt.copy(request = attempt.request.copy(requestId = "another")))).isFalse()
    }
}
