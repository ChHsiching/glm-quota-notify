package io.github.chhsiching.glmquotanotify.poller

import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.store.Account
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs the same alert decisions for a manual poll and the polling stream. */
class AlertingPoller(private val delegate: Poller, private val alerts: AllowanceAlerts) : Poller by delegate {
    private val lock = Mutex()
    private suspend fun notify(account: Account, sample: Sample) = lock.withLock { alerts.accept(account, sample) }
    override suspend fun poll(account: Account): Sample = delegate.poll(account).also { notify(account, it) }

    override fun monitor(account: Account, initial: Sample?, restricted: () -> Boolean): Flow<Sample> =
        delegate.monitor(account, initial, restricted).onEach { notify(account, it) }
}
