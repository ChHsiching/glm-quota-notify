package io.github.chhsiching.glmquotanotify.poller

import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.accountId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs the same alert decisions for a manual poll and the polling stream. */
class AlertingPoller(private val delegate: Poller, private val alerts: AllowanceAlerts) : Poller by delegate {
    private val accountLocks = ConcurrentHashMap<String, Mutex>()
    private fun lock(account: Account): Mutex = accountLocks.computeIfAbsent(accountId(account)) { Mutex() }
    private suspend fun notify(account: Account, sample: Sample) = lock(account).withLock { alerts.accept(account, sample) }
    override suspend fun poll(account: Account): Sample = delegate.poll(account).also { notify(account, it) }
    override suspend fun removeAccount(account: Account) = lock(account).withLock { delegate.removeAccount(account) }
    override suspend fun replaceAccount(account: Account, name: String, key: String): Boolean =
        lock(account).withLock { delegate.replaceAccount(account, name, key) }

    override fun monitor(account: Account, initial: Sample?, restricted: () -> Boolean): Flow<Sample> =
        delegate.monitor(account, initial, restricted).onEach { notify(account, it) }
    override fun monitorResident(account: Account, initial: Sample?, observer: PollScheduleObserver, restricted: () -> Boolean): Flow<Sample> =
        delegate.monitorResident(account, initial, observer, restricted).onEach { notify(account, it) }
}
