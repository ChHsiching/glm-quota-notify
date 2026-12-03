package io.github.chhsiching.glmquotanotify.service

import io.github.chhsiching.glmquotanotify.poller.Poller
import io.github.chhsiching.glmquotanotify.store.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A wake-up also recomputes the cadence when visibility or a manual poll changes. */
class ResidentSchedule {
    private val changes = MutableStateFlow(0L)
    var appVisible: Boolean = false
        private set

    fun setVisible(visible: Boolean) {
        if (appVisible != visible) {
            appVisible = visible
            wake()
        }
    }

    fun wake() { changes.value += 1 }
    fun version(): Long = changes.value
    suspend fun awaitChange(version: Long) { changes.first { it != version } }
}

/** One producer for all stored accounts; the platform service owns its lifetime. */
class ResidentLoop(
    private val store: Store,
    private val poller: Poller,
    private val restricted: () -> Boolean,
    private val schedule: ResidentSchedule,
) {
    suspend fun run() {
        poller.restoreClock()
        while (currentCoroutineContext().isActive) {
            val version = schedule.version()
            val accounts = store.accounts()
            val backgroundRestricted = !schedule.appVisible && restricted()
            val waitMillis = accounts.map { account ->
                poller.interval(store.latestSuccessful(account)?.allowances, backgroundRestricted).toMillis()
            }.minOrNull() ?: 60_000L
            val changed = withTimeoutOrNull(waitMillis) { schedule.awaitChange(version); true } ?: false
            if (!changed) {
                for (account in accounts) {
                    if (store.accounts().contains(account)) poller.poll(account)
                }
            }
        }
    }
}

/** In-memory platform seam, using the same producer as the Android service. */
class InMemoryMonitorService(
    private val scope: CoroutineScope,
    store: Store,
    poller: Poller,
    restricted: () -> Boolean,
) : MonitorService {
    private val schedule = ResidentSchedule()
    private val loop = ResidentLoop(store, poller, restricted, schedule)
    private var job: Job? = null
    override val managesPolling: Boolean get() = true

    override fun start(mode: MonitoringMode) {
        if (mode != MonitoringMode.RESIDENT) { stop(); return }
        if (job?.isActive != true) job = scope.launch { loop.run() }
    }

    override fun stop() { job?.cancel(); job = null }
    override fun setAppVisible(visible: Boolean) = schedule.setVisible(visible)
    override fun reschedule() = schedule.wake()
}
