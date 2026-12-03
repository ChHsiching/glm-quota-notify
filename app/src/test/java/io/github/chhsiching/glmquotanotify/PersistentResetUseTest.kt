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
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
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
    @Test
    fun `reopened store keeps a proven used Reset blocked when the list is stale`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val account = Account("first", "fake-first")
        val dir = File("build/tmp/reset-used-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val notifier = RecordingNotifier()
        val before = (api.allowances() as GlmResult.Ok).value
        val manager = ResetManager(clock, store, { api }, notifier)
        manager.onPoll(account, before).join()
        val afterBody = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":10000")
            .replace("\"currentValue\":4560", "\"currentValue\":2000")
        val use = backgroundScope.launch { manager.use(account, ResetKind.FIVE_HOUR, before) }
        runCurrent()
        api.script(GlmCall.ALLOWANCES, afterBody)
        clock.advance(java.time.Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()
        use.join()
        assertThat(manager.observation(account).value.attempt).isNull()

        val reopened = FileAccountStore(dir, cipher)
        val recreated = ResetManager(clock, reopened, { api }, notifier)
        val after = before.copy(fiveHour = before.fiveHour!!.copy(remaining = 10000.0, used = 2000.0))
        recreated.onPoll(account, after).join()
        recreated.use(account, ResetKind.FIVE_HOUR, after)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `an older attempt without deadline fields remains safely pending after reopening`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val account = Account("first", "fake-first")
        val dir = File("build/tmp/reset-legacy-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val attempt = io.github.chhsiching.glmquotanotify.reset.ResetAttempt(
            io.github.chhsiching.glmquotanotify.api.ResetUseRequest("PERSONAL", "FIVE_HOUR", 1, "legacy-id", "GLOBAL"),
            clock.now(), 1, 7440.0, io.github.chhsiching.glmquotanotify.reset.ResetPhase.IN_FLIGHT,
        )
        assertThat(store.beginReset(account, attempt)).isTrue()
        clock.advance(java.time.Duration.ofMinutes(1))
        val reopened = FileAccountStore(dir, cipher)
        val recreated = ResetManager(clock, reopened, { api }, RecordingNotifier())
        val after = (api.allowances() as GlmResult.Ok).value.let { data ->
            data.copy(fiveHour = data.fiveHour!!.copy(remaining = 12000.0, used = 0.0))
        }
        recreated.onPoll(account, after).join()
        assertThat(reopened.resetAttempt(account)?.request?.requestId).isEqualTo("legacy-id")
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a legacy used marker blocks the same stale Reset after upgrade`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val account = Account("first", "fake-first")
        val dir = File("build/tmp/reset-legacy-used-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val accountId = io.github.chhsiching.glmquotanotify.store.accountId(account)
        store.resetFates(account)
        android.database.sqlite.SQLiteDatabase.openDatabase(File(dir, "samples.db").absolutePath, null,
            android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO reset_fate(account,kind,record_id,expires,outcome,credits) VALUES(?,?,?,?,?,NULL)",
                arrayOf<Any>(accountId, "FIVE_HOUR", "1", clock.now().minusSeconds(60).toEpochMilli(), "BLOCKED"))
        }
        val manager = ResetManager(clock, store, { api }, RecordingNotifier())
        val allowance = (api.allowances() as GlmResult.Ok).value
        manager.onPoll(account, allowance).join()
        manager.use(account, ResetKind.FIVE_HOUR, allowance)
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a legacy ambiguous fate at the record expiry does not block a returned available Reset`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val account = Account("first", "fake-first")
        val dir = File("build/tmp/reset-legacy-ambiguous-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val accountId = io.github.chhsiching.glmquotanotify.store.accountId(account)
        val expiry = java.time.Instant.parse("2026-12-22T15:59:59Z")
        store.resetFates(account)
        android.database.sqlite.SQLiteDatabase.openDatabase(File(dir, "samples.db").absolutePath, null,
            android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("INSERT INTO reset_fate(account,kind,record_id,expires,outcome,credits) VALUES(?,?,?,?,?,NULL)",
                arrayOf<Any>(accountId, "FIVE_HOUR", "1", expiry.toEpochMilli(), "BLOCKED"))
        }
        val manager = ResetManager(clock, store, { api }, RecordingNotifier())
        val allowance = (api.allowances() as GlmResult.Ok).value
        manager.onPoll(account, allowance).join()
        api.failNext(GlmCall.RESET_USE, GlmError.Network("timeout"))
        manager.use(account, ResetKind.FIVE_HOUR, allowance)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `an older pending attempt can resolve from its trusted pre-use target list`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
        val account = Account("first", "fake-first")
        val dir = File("build/tmp/reset-legacy-target-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val allowances = (api.allowances() as GlmResult.Ok).value
        ResetManager(clock, store, { api }, RecordingNotifier()).onPoll(account, allowances).join()
        val attempt = io.github.chhsiching.glmquotanotify.reset.ResetAttempt(
            io.github.chhsiching.glmquotanotify.api.ResetUseRequest("PERSONAL", "FIVE_HOUR", 1, "legacy-id", "GLOBAL"),
            clock.now(), 1, 7440.0, io.github.chhsiching.glmquotanotify.reset.ResetPhase.IN_FLIGHT,
        )
        assertThat(store.beginReset(account, attempt)).isTrue()
        clock.advance(java.time.Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        val reopened = FileAccountStore(dir, cipher)
        val recreated = ResetManager(clock, reopened, { api }, RecordingNotifier())
        recreated.onPoll(account, allowances).join()
        assertThat(reopened.resetAttempt(account)).isNull()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

}
