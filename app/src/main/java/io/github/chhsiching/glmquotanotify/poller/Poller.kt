package io.github.chhsiching.glmquotanotify.poller

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.store.Account
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** One poll of an account, including a failure when no allowance was returned. */
data class Sample(
    val fetchedAt: Instant,
    val allowances: Allowances?,
    val resets: ResetList?,
    val accountId: String = "",
    val error: GlmError? = null,
    /** The consumer sets this when the last successful reading has aged out. */
    val stale: Boolean = false,
)

/** Events emitted by the actual Resident scheduling loop, never by manual polls. */
interface PollScheduleObserver {
    suspend fun scheduled(at: Instant, due: Instant)
    suspend fun attempted(at: Instant)
    suspend fun completed(sample: Sample)
}

/** The reusable boundary shared by the open monitor and Resident mode. */
interface Poller {
    fun samples(): Flow<Sample>
    /** Server-adjusted time, when this Poller has a clock. */
    fun observedNow(): Instant? = null
    suspend fun restoreClock()
    suspend fun poll(account: Account): Sample
    /** Waits for any allowance poll before removing its account-local data. */
    suspend fun removeAccount(account: Account)
    suspend fun replaceAccount(account: Account, name: String, key: String): Boolean
    fun interval(allowances: Allowances?, restricted: Boolean): Duration
    fun interval(allowances: Allowances?, restricted: Boolean, resets: ResetList?): Duration = interval(allowances, restricted)
    /** Polls on the adaptive cadence until the collecting coroutine is cancelled. */
    fun monitor(account: Account, initial: Sample?, restricted: () -> Boolean): Flow<Sample>
    fun monitorResident(account: Account, initial: Sample?, observer: PollScheduleObserver, restricted: () -> Boolean): Flow<Sample> =
        monitor(account, initial, restricted)
}
