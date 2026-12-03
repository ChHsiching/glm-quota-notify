package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The store of the test seam: accounts in memory, seeded with the accounts
 * the runner or the test names, keys in the clear because nothing here writes
 * to a disk. The real store encrypts at rest; this fake exists so the tests
 * can read what the owner's flow stored.
 */
class FakeStore(initial: List<Account> = emptyList()) : Store {

    private val entries = initial.toMutableList()
    private val samples = mutableListOf<Sample>()
    private val usage = mutableMapOf<String, DailyUsage>()

    override suspend fun accounts(): List<Account> = entries.toList()

    override suspend fun addAccount(name: String, key: String) {
        entries += Account(name = name, key = key)
    }

    override suspend fun dailyUsage(account: Account): DailyUsage? = usage[account.key]

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) {
        this.usage[account.key] = usage
    }

    override suspend fun add(sample: Sample) {
        samples += sample
    }

    override fun history(): Flow<List<Sample>> = flowOf(samples.toList())
}
