package io.github.chhsiching.glmquotanotify.reset

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.forecast.Forecast
import io.github.chhsiching.glmquotanotify.forecast.estimateForecast
import io.github.chhsiching.glmquotanotify.plan.Plan
import io.github.chhsiching.glmquotanotify.plan.PlanKey
import io.github.chhsiching.glmquotanotify.plan.PlanView
import io.github.chhsiching.glmquotanotify.plan.assemblePlan
import io.github.chhsiching.glmquotanotify.poller.Sample
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import io.github.chhsiching.glmquotanotify.plan.PlanAction
import io.github.chhsiching.glmquotanotify.plan.PlanScene
import io.github.chhsiching.glmquotanotify.plan.PlanTrigger
import io.github.chhsiching.glmquotanotify.plan.ResetPlan
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The same lock covers plan publication, authorization and a durable claim. */
object AutomaticResetGuard { val lock = Any() }

class AutomaticResetPermit(
    val isOpen: () -> Boolean,
    val valid: () -> Boolean,
)

/** Executes only the current account's published plan, through the Reset use gate. */
class AutomaticReset(private val clock: Clock, private val store: Store, private val resets: ResetManager, private val planner: Plan) {
    private data class Shown(
        val plan: ResetPlan, val scene: PlanScene, val allowances: Allowances,
        val fetchedAt: Instant, val record: AvailableReset,
    )
    private class Entry {
        val writes = Mutex()
        var enabled = false
        var version = 0L
        var shown: Shown? = null
        var lastFetchedAt: Instant? = null
        val keys = mutableMapOf<ResetKind, PlanKey>()
    }
    private val entries = ConcurrentHashMap<String, Entry>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var open = false
    private var mode = MonitoringMode.RESIDENT
    private var focusedId: String? = null
    private var focusedOnPlan = false
    private fun entry(account: Account) = entries.computeIfAbsent(accountId(account)) { Entry() }

    fun setOpen(value: Boolean) = synchronized(AutomaticResetGuard.lock) { open = value }
    fun setMode(value: MonitoringMode) = synchronized(AutomaticResetGuard.lock) { mode = value }

    suspend fun load(account: Account): Boolean {
        val e = entry(account)
        val version = synchronized(AutomaticResetGuard.lock) { e.version }
        val saved = store.automaticResetEnabled(account)
        return synchronized(AutomaticResetGuard.lock) {
            if (e.version == version) e.enabled = saved
            e.enabled
        }
    }

    /** Turning off invalidates a pending preflight before the disk write suspends. */
    fun setEnabled(account: Account, enabled: Boolean) {
        val e = entry(account)
        val version = synchronized(AutomaticResetGuard.lock) {
            e.enabled = false
            ++e.version
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            e.writes.withLock {
                if (synchronized(AutomaticResetGuard.lock) { e.version != version }) return@withLock
                store.saveAutomaticResetEnabled(account, enabled)
                synchronized(AutomaticResetGuard.lock) { if (e.version == version) e.enabled = enabled }
            }
            if (enabled) execute(account)
        }
    }

    fun setFocus(account: Account, onPlan: Boolean) = synchronized(AutomaticResetGuard.lock) {
        focusedId = accountId(account)
        focusedOnPlan = onPlan
    }

    fun evaluate(account: Account, allowances: Allowances?, forecast: Forecast?, observation: ResetObservation,
        now: Instant, fetchedAt: Instant?, stale: Boolean, present: Boolean): PlanView = synchronized(AutomaticResetGuard.lock) {
        val e = entry(account)
        val result = assemblePlan(planner, now, allowances, forecast, observation, stale, present, e.keys)
        if (fetchedAt == null || e.lastFetchedAt == null || !fetchedAt.isBefore(e.lastFetchedAt)) {
            val plan = result.plan
            val scene = result.scene
            val record = observation.list?.available(now)?.firstOrNull { it.kind == plan.kind }
            e.shown = if (plan.key != null && scene != null && allowances != null && fetchedAt != null &&
                record != null && plan.winner?.firstSpend?.recordId == record.record.recordId.toString())
                Shown(plan, scene, allowances, fetchedAt, record) else null
            if (fetchedAt != null) e.lastFetchedAt = fetchedAt
        }
        result
    }

    /** Called after the existing poll and its Reset observation, without starting a poll. */
    fun afterPoll(account: Account, sample: Sample, observationJob: Job) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            observationJob.join()
            if (sample.allowances == null || store.wasRemoved(account)) return@launch
            if (store.latestSuccessful(account) != sample) return@launch
            load(account)
            val now = clock.now()
            val history = store.history(account, now.minusSeconds(7 * 24 * 3600 + 1800)).first()
            if (store.latestSuccessful(account) != sample) return@launch
            val present = synchronized(AutomaticResetGuard.lock) {
                open && focusedId == accountId(account) && focusedOnPlan
            }
            val stale = now.isBefore(sample.fetchedAt) || !now.isBefore(sample.fetchedAt.plusSeconds(120))
            evaluate(account, sample.allowances, estimateForecast(history, now), resets.observation(account).value,
                now, sample.fetchedAt, stale, present)
            execute(account)
        }
    }

    private fun due(shown: Shown): Boolean {
        val now = clock.now()
        if (now.isBefore(shown.fetchedAt) || !now.isBefore(shown.fetchedAt.plusSeconds(120)) ||
            !now.isBefore(shown.record.expiresAt) || shown.allowances.resetGain(shown.record.kind) <= 0) return false
        val plan = shown.plan
        if (plan.action !in setOf(PlanAction.USE_NOW, PlanAction.USE_LATER)) return false
        val at = plan.at ?: return false
        return when (plan.trigger) {
            PlanTrigger.NOW -> true
            PlanTrigger.AT_TIME -> now.toEpochMilli().toDouble() >= at
            PlanTrigger.BEFORE_EXPIRY -> !now.isBefore(shown.record.expiresAt.minusSeconds(15 * 60))
            PlanTrigger.AT_EXHAUSTION, PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION -> {
                if (now.toEpochMilli().toDouble() < at) false else {
                    val segment = plan.winner?.segments?.lastOrNull { it.to <= at + 1.0 }
                    val weekBlocked = segment?.weeklyAfter?.let { it <= 0 } == true
                    val windowBlocked = segment?.windowAfter?.let { it <= 0 } == true
                    val window = shown.allowances.fiveHour?.remainingCredits()?.let { it <= 0 } == true
                    val week = shown.allowances.weekly?.remainingCredits()?.let { it <= 0 } == true
                    when {
                        shown.record.kind == ResetKind.FIVE_HOUR -> window
                        weekBlocked -> week
                        windowBlocked -> window
                        else -> window || week
                    }
                }
            }
            null -> false
        }
    }

    fun execute(account: Account) {
        val e = entry(account)
        val expected = synchronized(AutomaticResetGuard.lock) {
            e.shown?.takeIf { e.enabled && (mode == MonitoringMode.RESIDENT || open) && due(it) }
        } ?: return
        val permit = AutomaticResetPermit(
            isOpen = { open },
            valid = {
                val current = e.shown
                e.enabled && (mode == MonitoringMode.RESIDENT || open) && current != null &&
                    current.plan.key == expected.plan.key && current.record == expected.record &&
                    current.allowances == expected.allowances && current.fetchedAt == expected.fetchedAt && due(current)
            },
        )
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            resets.use(account, expected.record.kind, expected.allowances, expected = expected.record, automatic = permit)
        }
    }
}
