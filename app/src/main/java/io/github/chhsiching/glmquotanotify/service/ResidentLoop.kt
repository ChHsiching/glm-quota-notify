package io.github.chhsiching.glmquotanotify.service

import io.github.chhsiching.glmquotanotify.poller.Poller
import io.github.chhsiching.glmquotanotify.store.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** A wake-up also recomputes the cadence when visibility or a manual poll changes. */
class ResidentSchedule {
    private val changes = MutableStateFlow(0L)
    @Volatile private var stops = 0L
    fun stopIntentionally() { stops += 1; wake() }
    fun stopVersion(): Long = stops
    @Volatile var appVisible: Boolean = false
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

/** One background recovery pass across the currently configured accounts. */
internal suspend fun pollConfiguredOnce(
    store: Store,
    poller: Poller,
    onSample: suspend (io.github.chhsiching.glmquotanotify.store.Account, io.github.chhsiching.glmquotanotify.poller.Sample) -> Unit = { _, _ -> },
) = coroutineScope {
    store.accounts().forEach { account ->
        launch {
            if (store.monitoringMode() == MonitoringMode.RESIDENT && store.accounts().any { it.key == account.key }) {
                val recorder = poller.observedNow()?.let { now ->
                    ResidentRunRecorder(store, account).also { it.unplannedAttempt(now) }
                }
                val sample = poller.poll(account)
                recorder?.completed(sample)
                onSample(account, sample)
            }
        }
    }
}

/** One producer for all stored accounts; the platform service owns its lifetime. */
class ResidentLoop(
    private val store: Store,
    private val poller: Poller,
    private val restricted: () -> Boolean,
    private val schedule: ResidentSchedule,
) {
    suspend fun run() = coroutineScope {
        poller.restoreClock()
        val jobs = mutableMapOf<io.github.chhsiching.glmquotanotify.store.Account, Pair<Job, ResidentRunRecorder>>()
        val stopVersion = schedule.stopVersion()
        var version = schedule.version()
        try {
        while (currentCoroutineContext().isActive) {
            val accounts = store.accounts()
            for (removed in jobs.keys.filter { it !in accounts }) jobs.remove(removed)?.let { (job, recorder) ->
                recorder.cancelPending()
                job.cancelAndJoin()
            }
            for (account in accounts) {
                if (account !in jobs) {
                    val last = store.latestSuccessful(account)
                    val recorder = ResidentRunRecorder(store, account)
                    val job = launch {
                        poller.monitorResident(account, last, recorder) { !schedule.appVisible && restricted() }.collect { sample ->
                            val interval = poller.interval(sample.allowances, !schedule.appVisible && restricted(), sample.resets)
                            store.recordResidentPoll(account, sample.fetchedAt, interval)
                        }
                    }
                    jobs[account] = job to recorder
                }
            }
            val changed = withTimeoutOrNull(60_000L) { schedule.awaitChange(version); true } ?: false
            if (changed) {
                version = schedule.version()
                jobs.values.forEach { (job, recorder) -> recorder.cancelPending(); job.cancelAndJoin() }
                jobs.clear()
            }
        }
        } finally {
            if (schedule.stopVersion() != stopVersion) withContext(NonCancellable) {
                jobs.values.forEach { (_, recorder) -> recorder.cancelPending() }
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
    override val running: Boolean get() = job?.isActive == true

    override fun start(mode: MonitoringMode) {
        if (mode != MonitoringMode.RESIDENT) { stop(); return }
        if (job?.isActive != true) job = scope.launch { loop.run() }
    }

    override fun stop() { schedule.stopIntentionally(); job?.cancel(); job = null }
    override fun setAppVisible(visible: Boolean) = schedule.setVisible(visible)
    override fun reschedule() = schedule.wake()
}
