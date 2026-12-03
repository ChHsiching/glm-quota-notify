package io.github.chhsiching.glmquotanotify.graph

import io.github.chhsiching.glmquotanotify.plan.Plan
import io.github.chhsiching.glmquotanotify.plan.PlanScene
import io.github.chhsiching.glmquotanotify.plan.PlanKey
import io.github.chhsiching.glmquotanotify.plan.ResetPlan
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.AlertSettings
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.poller.Poller
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * A stand-in for the boundaries whose tickets have not built them. Every
 * method refuses loudly, so wiring a graph before its tickets land is caught
 * at the first use, never silently.
 */
class UnbuiltBoundary :
    Notifier,
    Store,
    Poller,
    Plan,
    MonitorService {

    private fun refuse(what: String): Nothing =
        throw UnsupportedOperationException("$what is unbuilt; its ticket builds it")

    override suspend fun post(notification: GqnNotification) = refuse("Notifier")
    override suspend fun alertSettings(): AlertSettings = refuse("Store")
    override suspend fun saveAlertSettings(settings: AlertSettings) = refuse("Store")
    override suspend fun accounts(): List<Account> = refuse("Store")
    override suspend fun addAccount(name: String, key: String) = refuse("Store")
    override suspend fun renameAccount(account: Account, name: String): Boolean = refuse("Store")
    override suspend fun removeAccount(account: Account) = refuse("Store")
    override suspend fun replaceAccount(account: Account, name: String, key: String): Boolean = refuse("Store")
    override suspend fun dailyUsage(account: Account): DailyUsage? = refuse("Store")
    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) = refuse("Store")
    override suspend fun add(sample: Sample) = refuse("Store")
    override fun history(): Flow<List<Sample>> = refuse("Store")
    override fun samples(): Flow<Sample> = emptyFlow()
    override suspend fun restoreClock() = refuse("Poller")
    override suspend fun poll(account: Account): Sample = refuse("Poller")
    override fun monitor(account: Account, initial: Sample?, restricted: () -> Boolean): Flow<Sample> = refuse("Poller")
    override fun interval(allowances: io.github.chhsiching.glmquotanotify.api.Allowances?, restricted: Boolean): java.time.Duration = refuse("Poller")
    override fun planFor(scene: PlanScene, previous: PlanKey?): ResetPlan = refuse("Plan")
    override fun start(mode: MonitoringMode) = refuse("MonitorService")
    override fun stop() = refuse("MonitorService")
}
