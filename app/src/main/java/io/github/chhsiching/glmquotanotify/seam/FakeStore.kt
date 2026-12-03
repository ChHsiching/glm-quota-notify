package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.reset.ResetAttempt
import io.github.chhsiching.glmquotanotify.reset.ResetListRead
import io.github.chhsiching.glmquotanotify.reset.ResetFate
import io.github.chhsiching.glmquotanotify.reset.ResetFateKind
import io.github.chhsiching.glmquotanotify.reset.blocksResetRepeat
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.mayClaimAutomaticReset
import io.github.chhsiching.glmquotanotify.notify.AlertProgress
import io.github.chhsiching.glmquotanotify.notify.AlertSettings
import io.github.chhsiching.glmquotanotify.notify.PollAlertProgress
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.statistics.PeriodReading
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.statistics.periodReadings
import java.time.Instant
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The store of the test seam: accounts in memory, seeded with the accounts
 * the runner or the test names, keys in the clear because nothing here writes
 * to a disk. The real store encrypts at rest; this fake exists so the tests
 * can read what the owner's flow stored.
 */
class FakeStore(initial: List<Account> = emptyList(), initialSamples: List<Sample> = emptyList()) : Store {

    private val survival = io.github.chhsiching.glmquotanotify.service.SurvivalState()
    private val residentRunLog = mutableMapOf<String, io.github.chhsiching.glmquotanotify.service.ResidentRun>()
    override suspend fun saveResidentRun(run: io.github.chhsiching.glmquotanotify.service.ResidentRun) = sampleMutex.withLock {
        if (residentRunLog[run.id]?.cancelled != true) residentRunLog[run.id] = run
    }
    override suspend fun residentRuns(from: Instant): List<io.github.chhsiching.glmquotanotify.service.ResidentRun> = sampleMutex.withLock {
        residentRunLog.values.filter { !it.dueAt.isBefore(from) }.sortedBy { it.dueAt }
    }
    override suspend fun recordResidentPoll(account: Account, at: Instant, nextInterval: java.time.Duration) = sampleMutex.withLock {
        if (mode == MonitoringMode.RESIDENT && accountId(account) !in removedAccounts) survival.recordPoll(at, nextInterval)
    }
    override suspend fun takeLastNightInterruption(now: Instant): java.time.Duration? = sampleMutex.withLock { survival.takeLastNight(now) }
    override suspend fun lastNightInterruption(now: Instant): java.time.Duration? = sampleMutex.withLock { survival.lastNightInterruption(now) }
    override suspend fun recordResidentStart(start: io.github.chhsiching.glmquotanotify.service.ResidentStart) = sampleMutex.withLock { survival.recordStart(start) }
    override suspend fun residentStarts(from: Instant): List<io.github.chhsiching.glmquotanotify.service.ResidentStart> = sampleMutex.withLock { survival.startsSince(from) }

    private var mode = MonitoringMode.RESIDENT
    override suspend fun monitoringMode(): MonitoringMode = sampleMutex.withLock { mode }
    override suspend fun saveMonitoringMode(mode: MonitoringMode) {
        sampleMutex.withLock {
            if (mode == MonitoringMode.ON_DEMAND || this.mode != mode) survival.interruptContinuity()
            this.mode = mode
        }
    }

    private val automaticReset = mutableMapOf<String, Boolean>()
    override suspend fun automaticResetEnabled(account: Account): Boolean = sampleMutex.withLock {
        automaticReset[accountId(account)] == true
    }
    override suspend fun saveAutomaticResetEnabled(account: Account, enabled: Boolean) = sampleMutex.withLock {
        if (accountId(account) !in removedAccounts) automaticReset[accountId(account)] = enabled
    }

    private var settings = AlertSettings()
    override suspend fun alertSettings(): AlertSettings = sampleMutex.withLock { settings }
    override suspend fun saveAlertSettings(settings: AlertSettings) { sampleMutex.withLock { this.settings = settings } }

    private var offsetMillis: Long? = null
    override suspend fun serverOffsetMillis(): Long = sampleMutex.withLock { offsetMillis ?: 0L }
    override suspend fun observedServerOffsetMillis(): Long? = sampleMutex.withLock { offsetMillis }
    override suspend fun saveServerOffsetMillis(offset: Long) { sampleMutex.withLock { offsetMillis = offset } }

    private val entries = initial.toMutableList()
    private val removedAccounts = mutableSetOf<String>()
    private val sampleMutex = Mutex()
    private val samples = initialSamples.toMutableList()
    private val alertStates = mutableMapOf<Pair<String, String>, AlertProgress>()
    private val resetListReads = mutableMapOf<String, ResetListRead>()
    private val fates = mutableMapOf<Triple<String, ResetKind, Long>, ResetFate>()
    override suspend fun resetFates(account: Account): List<ResetFate> = sampleMutex.withLock {
        fates.filterKeys { it.first == accountId(account) }.values.toList()
    }
    override suspend fun resetListRead(account: Account): ResetListRead? = sampleMutex.withLock { resetListReads[accountId(account)] }
    override suspend fun beginResetListRead(account: Account, at: Instant, requestId: String, force: Boolean): Boolean = sampleMutex.withLock {
        val id = accountId(account)
        val old = resetListReads[id]
        if (id in removedAccounts || (old != null && !old.mayStart(at, force))) false
        else {
            resetListReads[id] = ResetListRead(requestId, at, true, old?.list, old?.trusted ?: false, old?.error, old?.lastSuccessAt)
            true
        }
    }
    override suspend fun finishResetListRead(
        account: Account, requestId: String, list: ResetList?, error: GlmError?,
        resetAlertSeeds: Map<String, AlertProgress>, observedAt: Instant?, resetFates: List<ResetFate>,
    ): ResetListRead? = sampleMutex.withLock {
        val id = accountId(account)
        if (id in removedAccounts) return@withLock null
        val old = resetListReads[id]
        if (old?.requestId != requestId) null else old.copy(reading = false, list = list ?: old.list, trusted = list != null, error = error,
            lastSuccessAt = if (list != null) observedAt ?: old.startedAt else old.lastSuccessAt)
            .also { read ->
                resetListReads[id] = read
                if (list != null) {
                    resetAlertSeeds.forEach { (key, progress) -> alertStates.putIfAbsent(id to key, progress) }
                    val attempt = resetAttempts[id]
                    resetFates.forEach { fate ->
                        val pending = attempt?.phase in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED) &&
                            attempt?.request?.resetType == fate.kind.name && attempt.request.recordId == fate.recordId
                        if (!pending) fates.putIfAbsent(Triple(id, fate.kind, fate.recordId), fate)
                    }
                }
            }
    }
    private val automaticCompletions = mutableMapOf<String, io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion>()
    override suspend fun automaticResetCompletion(account: Account) = sampleMutex.withLock { automaticCompletions[accountId(account)] }
    override suspend fun takeAutomaticResetToast(account: Account) = sampleMutex.withLock {
        val id = accountId(account)
        val previous = automaticCompletions[id]?.takeIf { it.toastPending }
        if (previous != null) automaticCompletions[id] = previous.copy(toastPending = false)
        previous
    }
    override suspend fun completeReset(account: Account, requestId: String,
        completion: io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion?): Boolean = sampleMutex.withLock {
        val id = accountId(account)
        val old = resetAttempts[id]
        if (old == null || old.request.requestId != requestId) false else {
            ResetKind.entries.firstOrNull { it.name == old.request.resetType }?.let { kind ->
                fates[Triple(id, kind, old.request.recordId)] = ResetFate(kind, old.request.recordId,
                    old.targetExpiresAt ?: old.submittedAt, ResetFateKind.USED)
            }
            resetAttempts.remove(id)
            if (completion != null) automaticCompletions[id] = completion
            true
        }
    }
    private fun usedReset(id: String, attempt: ResetAttempt): Boolean = fates.any { (key, fate) ->
        key.first == id && key.second.name == attempt.request.resetType && key.third == attempt.request.recordId &&
            blocksResetRepeat(fate.outcome, fate.expiresAt, attempt.targetExpiresAt)
    }
    private val resetAttempts = mutableMapOf<String, ResetAttempt>()
    override suspend fun resetAttempt(account: Account): ResetAttempt? = sampleMutex.withLock { resetAttempts[accountId(account)] }
    override suspend fun beginReset(account: Account, attempt: ResetAttempt): Boolean = sampleMutex.withLock {
        val id = accountId(account)
        val previous = resetAttempts[id]
        if (id in removedAccounts || (previous != null && previous.phase != ResetPhase.FAILED) || usedReset(id, attempt)) false
        else { resetAttempts[id] = attempt; true }
    }
    override suspend fun beginAutomaticReset(account: Account, attempt: ResetAttempt,
        permit: io.github.chhsiching.glmquotanotify.reset.AutomaticResetPermit): Boolean = sampleMutex.withLock {
        synchronized(io.github.chhsiching.glmquotanotify.reset.AutomaticResetGuard.lock) {
            val id = accountId(account)
            val previous = resetAttempts[id]
            if (!mayClaimAutomaticReset(id in removedAccounts, usedReset(id, attempt), automaticReset[id] == true,
                    mode, previous, attempt, permit)) false
            else { resetAttempts[id] = attempt; true }
        }
    }
    override suspend fun updateReset(account: Account, requestId: String, attempt: ResetAttempt?): Boolean = sampleMutex.withLock {
        val id = accountId(account)
        if (resetAttempts[id]?.request?.requestId != requestId) false
        else {
            val old = resetAttempts[id]!!
            if (attempt == null) {
                ResetKind.entries.firstOrNull { it.name == old.request.resetType }?.let { kind ->
                    fates[Triple(id, kind, old.request.recordId)] = ResetFate(kind, old.request.recordId,
                        old.targetExpiresAt ?: old.submittedAt, ResetFateKind.USED)
                }
                resetAttempts.remove(id)
            } else resetAttempts[id] = attempt
            true
        }
    }
    private val folded = mutableMapOf<Triple<String, PeriodKind, Instant>, PeriodReading>()
    override suspend fun alertProgress(account: Account, allowance: String): AlertProgress? =
        sampleMutex.withLock { alertStates[accountId(account) to allowance] }
    override suspend fun saveAlertProgress(account: Account, allowance: String, progress: AlertProgress) {
        sampleMutex.withLock { if (accountId(account) !in removedAccounts) alertStates[accountId(account) to allowance] = progress }
    }
    private val pollAlerts = mutableMapOf<String, PollAlertProgress>()
    override suspend fun pollAlertProgress(account: Account): PollAlertProgress =
        sampleMutex.withLock { pollAlerts[accountId(account)] ?: PollAlertProgress() }
    override suspend fun savePollAlertProgress(account: Account, progress: PollAlertProgress) {
        sampleMutex.withLock { if (accountId(account) !in removedAccounts) pollAlerts[accountId(account)] = progress }
    }
    private val usage = mutableMapOf<String, DailyUsage>()

    override suspend fun accounts(): List<Account> = sampleMutex.withLock { entries.toList() }

    private var selectedId: String? = null
    override suspend fun selectedAccountId(): String? = sampleMutex.withLock { selectedId }
    override suspend fun saveSelectedAccountId(id: String?) { sampleMutex.withLock { selectedId = id } }

    override suspend fun addAccount(name: String, key: String) = sampleMutex.withLock {
        removedAccounts.remove(accountId(Account(name, key)))
        entries += Account(name = name, key = key)
    }

    override suspend fun renameAccount(account: Account, name: String): Boolean = sampleMutex.withLock {
        val index = entries.indexOfFirst { it.key == account.key }
        if (index < 0) false else {
            entries[index] = entries[index].copy(name = name)
            true
        }
    }

    override suspend fun replaceAccount(account: Account, name: String, key: String): Boolean = sampleMutex.withLock {
        val index = entries.indexOfFirst { it.key == account.key }
        if (index < 0 || entries.any { it.key == key && it.key != account.key }) return@withLock false
        val replacement = Account(name, key)
        if (account.key != key) {
            removedAccounts.add(accountId(account))
            automaticReset.remove(accountId(account))
            automaticCompletions.remove(accountId(account))
            pollAlerts.remove(accountId(replacement))
        }
        removedAccounts.remove(accountId(replacement))
        entries[index] = replacement
        if (selectedId == accountId(account)) selectedId = accountId(replacement)
        true
    }

    override suspend fun wasRemoved(account: Account): Boolean = sampleMutex.withLock { accountId(account) in removedAccounts }

    override suspend fun removeAccount(account: Account) = sampleMutex.withLock {
        val id = accountId(account)
        removedAccounts.add(id)
        entries.removeAll { it.key == account.key }
        if (entries.isEmpty()) survival.interruptContinuity()
        if (selectedId == id) selectedId = null
        samples.removeAll { it.accountId == id }
        folded.keys.removeAll { it.first == id }
        alertStates.keys.removeAll { it.first == id }
        pollAlerts.remove(id)
        usage.remove(id)
        automaticReset.remove(id)
        automaticCompletions.remove(id)
        resetListReads.remove(id)
        fates.keys.removeAll { it.first == id }
        if (resetAttempts[id]?.phase !in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED)) resetAttempts.remove(id)
        Unit
    }

    override suspend fun dailyUsage(account: Account): DailyUsage? = sampleMutex.withLock { usage[accountId(account)] }

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) {
        sampleMutex.withLock { if (accountId(account) !in removedAccounts) this.usage[accountId(account)] = usage }
    }

    override suspend fun add(sample: Sample) = sampleMutex.withLock {
        if (sample.accountId in removedAccounts) return@withLock
        samples += sample
        val cutoff = samples.maxOf { it.fetchedAt }.minusSeconds(90L * 24 * 60 * 60)
        samples.filter { it.fetchedAt.isBefore(cutoff) }.forEach { old ->
            old.periodReadings().forEach { point ->
                folded[Triple(old.accountId, point.kind, point.at)] = point
            }
        }
        samples.removeAll { it.fetchedAt.isBefore(cutoff) }
        Unit
    }

    override fun history(): Flow<List<Sample>> = flow { emit(sampleMutex.withLock { samples.sortedBy { it.fetchedAt } }) }

    override suspend fun recordReadings(account: Account): List<PeriodReading> = sampleMutex.withLock {
        val id = accountId(account)
        folded.filterKeys { it.first == id }.values.toList() +
            samples.filter { it.accountId == id }.flatMap { it.periodReadings() }
    }
}
