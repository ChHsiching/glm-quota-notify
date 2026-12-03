package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.reset.ResetAttempt
import io.github.chhsiching.glmquotanotify.reset.ResetListRead
import io.github.chhsiching.glmquotanotify.reset.ResetFate
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.notify.AlertProgress
import io.github.chhsiching.glmquotanotify.notify.AlertSettings
import io.github.chhsiching.glmquotanotify.notify.PollAlertProgress
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.statistics.PeriodReading
import io.github.chhsiching.glmquotanotify.statistics.PeriodRecord
import io.github.chhsiching.glmquotanotify.statistics.WastedCredits
import io.github.chhsiching.glmquotanotify.statistics.periodReadings
import io.github.chhsiching.glmquotanotify.statistics.periodRecords
import io.github.chhsiching.glmquotanotify.statistics.wasteFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.time.Instant

/**
 * One account of the owner (GLOSSARY: Account): the name he typed — never
 * the plan's name — and the API key. The key rides this model in the clear in
 * memory only, because the transport sends it bare in the authorisation
 * header; at rest the store keeps it through the cipher.
 */
data class Account(
    val name: String,
    val key: String,
)

/** A stable, non-secret account identifier for Samples. */
fun accountId(account: Account): String = MessageDigest.getInstance("SHA-256")
    .digest(account.key.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
/**
 * The boundary that keeps the app's data on the device (issue #1): accounts,
 * settings, Samples and records. Keys are encrypted; Samples are retained
 * for 90 days and are addressed by account.
 */
interface Store {
    /** Records a scheduled Resident slot and its observed attempt and completion. */
    suspend fun saveResidentRun(run: io.github.chhsiching.glmquotanotify.service.ResidentRun) {}
    suspend fun residentRuns(from: Instant): List<io.github.chhsiching.glmquotanotify.service.ResidentRun> = emptyList()

    /** Completed Resident polls and promoted starts are observations, not scheduled work. */
    suspend fun recordResidentPoll(account: Account, at: Instant, nextInterval: java.time.Duration) {}
    suspend fun takeLastNightInterruption(now: Instant): java.time.Duration? = null
    /** Reads the observed gap without consuming the one-time Monitor Page banner. */
    suspend fun lastNightInterruption(now: Instant): java.time.Duration? = null
    suspend fun recordResidentStart(start: io.github.chhsiching.glmquotanotify.service.ResidentStart) {}
    suspend fun residentStarts(from: Instant): List<io.github.chhsiching.glmquotanotify.service.ResidentStart> = emptyList()
    suspend fun monitoringMode(): MonitoringMode = MonitoringMode.RESIDENT
    suspend fun saveMonitoringMode(mode: MonitoringMode) {}
    /** Atomic list-read claims preserve the cadence across recreated readers. */
    suspend fun resetListRead(account: Account): ResetListRead? = null
    suspend fun beginResetListRead(account: Account, at: Instant, requestId: String, force: Boolean): Boolean = false
    /** Persist the winning list and any newly observed Reset alert state atomically. */
    suspend fun finishResetListRead(
        account: Account, requestId: String, list: ResetList?, error: GlmError?,
        resetAlertSeeds: Map<String, AlertProgress> = emptyMap(),
        observedAt: Instant? = null,
        resetFates: List<ResetFate> = emptyList(),
    ): ResetListRead? = null
    suspend fun resetFates(account: Account): List<ResetFate> = emptyList()
    /** Compare-and-set gates for a Reset attempt, scoped by account. */
    suspend fun resetAttempt(account: Account): ResetAttempt? = null
    suspend fun beginReset(account: Account, attempt: ResetAttempt): Boolean = false
    /** Authorization and the durable automatic attempt are claimed atomically. */
    suspend fun beginAutomaticReset(account: Account, attempt: ResetAttempt,
        permit: io.github.chhsiching.glmquotanotify.reset.AutomaticResetPermit): Boolean = false
    suspend fun updateReset(account: Account, requestId: String, attempt: ResetAttempt?): Boolean = false
    /** Completion and its pending feedback are recorded with the attempt's removal. */
    suspend fun completeReset(account: Account, requestId: String,
        completion: io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion?): Boolean = updateReset(account, requestId, null)
    suspend fun automaticResetCompletion(account: Account): io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion? = null
    suspend fun takeAutomaticResetToast(account: Account): io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion? = null
    /** Automatic Reset is an explicit, account-scoped authorization. */
    suspend fun automaticResetEnabled(account: Account): Boolean = false
    suspend fun saveAutomaticResetEnabled(account: Account, enabled: Boolean) {}
    /** Global alert choices and pause, shared by every account. */
    suspend fun alertSettings(): AlertSettings
    suspend fun saveAlertSettings(settings: AlertSettings)
    /** Sent tiers and the last observation of one account and allowance. */
    suspend fun alertProgress(account: Account, allowance: String): AlertProgress? = null
    suspend fun saveAlertProgress(account: Account, allowance: String, progress: AlertProgress) {}
    /** Account-scoped alert events that survive process restarts. */
    suspend fun pollAlertProgress(account: Account): PollAlertProgress = PollAlertProgress()
    suspend fun savePollAlertProgress(account: Account, progress: PollAlertProgress) {}
    /** The most recently computed server offset, in milliseconds. */
    suspend fun serverOffsetMillis(): Long = 0L
    /** Null means no server Date header has ever been observed. */
    suspend fun observedServerOffsetMillis(): Long? = null
    suspend fun saveServerOffsetMillis(offset: Long) {}

    /** The owner's accounts, oldest first. */
    suspend fun accounts(): List<Account>

    /** The owner's last selection; the value is a non-secret account digest. */
    suspend fun selectedAccountId(): String? = null
    suspend fun saveSelectedAccountId(id: String?) {}

    /** Adds one account; the key goes to rest through the cipher. */
    suspend fun addAccount(name: String, key: String)

    /** Changes the owner's label without changing the account's Sample identity. */
    suspend fun renameAccount(account: Account, name: String): Boolean
    /** Replaces a key; old-key history stays isolated under its existing retention. */
    suspend fun replaceAccount(account: Account, name: String, key: String): Boolean

    /** Removes account-local data, keeping unresolved Reset attempts as a safety gate. */
    suspend fun removeAccount(account: Account)
    /** While this store is alive, true after removal until the same key is added again. */
    suspend fun wasRemoved(account: Account): Boolean = false

    /** The last usage data belonging to this account. */
    suspend fun dailyUsage(account: Account): DailyUsage?

    /** Keeps usage data under its account, never under a different account. */
    suspend fun saveDailyUsage(account: Account, usage: DailyUsage)

    /** Keeps one Sample (GLOSSARY: Sample). */
    suspend fun add(sample: Sample)
    suspend fun add(account: Account, sample: Sample) = add(sample.copy(accountId = accountId(account)))

    /** The kept samples of the recent range, oldest first. */
    fun history(): Flow<List<Sample>>
    fun history(account: Account): Flow<List<Sample>> = history().map { samples ->
        samples.filter { it.accountId == accountId(account) }
    }

    /** Samples of this account from the inclusive time boundary, oldest first. */
    fun history(account: Account, from: Instant): Flow<List<Sample>> = history(account).map { samples ->
        samples.filter { !it.fetchedAt.isBefore(from) }
    }

    /** A consistent view of the retained curves and the recent Samples. */
    suspend fun recordReadings(account: Account): List<PeriodReading> =
        history(account).first().flatMap { it.periodReadings() }

    suspend fun records(account: Account, now: Instant): List<PeriodRecord> =
        periodRecords(recordReadings(account), now)

    suspend fun wastedCredits(account: Account, now: Instant, weeks12: Boolean = false): WastedCredits =
        wasteFor(records(account, now), now, weeks12, resetFates(account))

    suspend fun latestSuccessful(account: Account): Sample? =
        history(account).first().lastOrNull { it.allowances != null }
}
