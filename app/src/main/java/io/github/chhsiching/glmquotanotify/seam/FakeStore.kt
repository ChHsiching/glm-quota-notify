package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.notify.AlertProgress
import io.github.chhsiching.glmquotanotify.notify.AlertSettings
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

    private var mode = MonitoringMode.RESIDENT
    override suspend fun monitoringMode(): MonitoringMode = sampleMutex.withLock { mode }
    override suspend fun saveMonitoringMode(mode: MonitoringMode) { sampleMutex.withLock { this.mode = mode } }

    private var settings = AlertSettings()
    override suspend fun alertSettings(): AlertSettings = sampleMutex.withLock { settings }
    override suspend fun saveAlertSettings(settings: AlertSettings) { sampleMutex.withLock { this.settings = settings } }

    private var offsetMillis = 0L
    override suspend fun serverOffsetMillis(): Long = offsetMillis
    override suspend fun saveServerOffsetMillis(offset: Long) { offsetMillis = offset }

    private val entries = initial.toMutableList()
    private val sampleMutex = Mutex()
    private val samples = initialSamples.toMutableList()
    private val folded = mutableMapOf<Triple<String, PeriodKind, Instant>, PeriodReading>()
    private val alertStates = mutableMapOf<Pair<String, String>, AlertProgress>()
    override suspend fun alertProgress(account: Account, allowance: String): AlertProgress? =
        sampleMutex.withLock { alertStates[accountId(account) to allowance] }
    override suspend fun saveAlertProgress(account: Account, allowance: String, progress: AlertProgress) {
        sampleMutex.withLock { alertStates[accountId(account) to allowance] = progress }
    }
    private val usage = mutableMapOf<String, DailyUsage>()

    override suspend fun accounts(): List<Account> = entries.toList()

    override suspend fun addAccount(name: String, key: String) {
        entries += Account(name = name, key = key)
    }

    override suspend fun dailyUsage(account: Account): DailyUsage? = usage[accountId(account)]

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) {
        this.usage[accountId(account)] = usage
    }

    override suspend fun add(sample: Sample) = sampleMutex.withLock {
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
