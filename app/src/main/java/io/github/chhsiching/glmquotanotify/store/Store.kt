package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import kotlinx.coroutines.flow.Flow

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

/**
 * The boundary that keeps the app's data on the device (issue #1): accounts,
 * settings, samples, records. The accounts arrive with ticket #4 (a small
 * file, the key through the Keystore cipher); the samples' Room store is a
 * later ticket's.
 */
interface Store {
    /** The owner's accounts, oldest first. */
    suspend fun accounts(): List<Account>

    /** Adds one account; the key goes to rest through the cipher. */
    suspend fun addAccount(name: String, key: String)

    /** The last usage data belonging to this account. */
    suspend fun dailyUsage(account: Account): DailyUsage?

    /** Keeps usage data under its account, never under a different account. */
    suspend fun saveDailyUsage(account: Account, usage: DailyUsage)

    /** Keeps one Sample (GLOSSARY: Sample); the Room implementation is a later ticket's. */
    suspend fun add(sample: Sample)

    /** The kept samples of the recent range, oldest first. */
    fun history(): Flow<List<Sample>>
}
