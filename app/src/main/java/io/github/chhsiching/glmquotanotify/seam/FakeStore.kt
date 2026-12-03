package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The store of the test seam: accounts in memory, seeded with the accounts
 * the runner or the test names, keys in the clear because nothing here writes
 * to a disk. The real store encrypts at rest; this fake exists so the tests
 * can read what the owner's flow stored.
 */
class FakeStore(initial: List<Account> = emptyList(), initialSamples: List<Sample> = emptyList()) : Store {

    private var offsetMillis = 0L
    override suspend fun serverOffsetMillis(): Long = offsetMillis
    override suspend fun saveServerOffsetMillis(offset: Long) { offsetMillis = offset }

    private val entries = initial.toMutableList()
    private val samples = initialSamples.toMutableList()
    private val usage = mutableMapOf<String, DailyUsage>()

    override suspend fun accounts(): List<Account> = entries.toList()

    override suspend fun addAccount(name: String, key: String) {
        entries += Account(name = name, key = key)
    }

    override suspend fun dailyUsage(account: Account): DailyUsage? = usage[accountId(account)]

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) {
        this.usage[accountId(account)] = usage
    }

    override suspend fun add(sample: Sample) {
        samples += sample
        val cutoff = samples.maxOf { it.fetchedAt }.minusSeconds(90L * 24 * 60 * 60)
        samples.removeAll { it.fetchedAt.isBefore(cutoff) }
    }

    override fun history(): Flow<List<Sample>> = flowOf(samples.sortedBy { it.fetchedAt })
}
