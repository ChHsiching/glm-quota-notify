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
    val fetchedAt: Instant,
    val isOpen: () -> Boolean,
    val valid: () -> Boolean,
)

/** Evaluated inside each store's atomic claim boundary. */
fun mayClaimAutomaticReset(
    removed: Boolean, used: Boolean, enabled: Boolean, mode: MonitoringMode,
    previous: ResetAttempt?, attempt: ResetAttempt, permit: AutomaticResetPermit,
): Boolean = !removed && !used && enabled && (mode == MonitoringMode.RESIDENT || permit.isOpen()) && permit.valid() &&
    (previous == null || (previous.phase == ResetPhase.FAILED &&
        !previous.failedTarget(attempt.request.resetType, attempt.request.recordId, attempt.request.grantType)))

/** Executes only the current account's published plan, through the Reset use gate. */
class AutomaticReset(private val clock: Clock, private val store: Store, private val resets: ResetManager, private val planner: Plan,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)) {
    private data class RefreshBoundary(val kind: ResetKind, val at: Double)
    private data class TriggerAnchor(
        val key: PlanKey, val record: AvailableReset, val trigger: PlanTrigger, val at: Double,
        val blockedKind: ResetKind, val refreshes: List<RefreshBoundary>,
    )
    private data class Shown(
        val plan: ResetPlan, val scene: PlanScene, val allowances: Allowances,
        val fetchedAt: Instant, val record: AvailableReset, val revision: Long, val anchor: TriggerAnchor,
    )
    private class Entry {
        val writes = Mutex()
        var enabled = false
        var version = 0L
        var settingWritePending = false
        var shown: Shown? = null
        var anchor: TriggerAnchor? = null
        var planVersion = 0L
        var latestSample: Sample? = null
        var latestRevision = 0L
        var operation: Job? = null
        var lastFetchedAt: Instant? = null
        val keys = mutableMapOf<ResetKind, PlanKey>()
    }
    private val entries = ConcurrentHashMap<String, Entry>()
    private var open = false
    private var mode = MonitoringMode.RESIDENT
    private var focusedId: String? = null
    private var focusedOnPlan = false
    private fun entry(account: Account) = entries.computeIfAbsent(accountId(account)) { Entry() }

    fun setOpen(value: Boolean) {
        val cancel = synchronized(AutomaticResetGuard.lock) {
            open = value
            if (!value && mode == MonitoringMode.ON_DEMAND) entries.values.mapNotNull { it.operation } else emptyList()
        }
        cancel.forEach { it.cancel() }
    }
    fun setMode(value: MonitoringMode) {
        val cancel = synchronized(AutomaticResetGuard.lock) {
            mode = value
            if (value == MonitoringMode.ON_DEMAND && !open) entries.values.mapNotNull { it.operation } else emptyList()
        }
        cancel.forEach { it.cancel() }
    }

    suspend fun load(account: Account): Boolean {
        val e = entry(account)
        val version = synchronized(AutomaticResetGuard.lock) { e.version }
        val saved = store.automaticResetEnabled(account)
        return synchronized(AutomaticResetGuard.lock) {
            if (e.version == version && !e.settingWritePending) e.enabled = saved
            e.enabled
        }
    }

    /** Turning off invalidates a pending preflight before the disk write suspends. */
    fun setEnabled(account: Account, enabled: Boolean) {
        val e = entry(account)
        val (version, prior) = synchronized(AutomaticResetGuard.lock) {
            e.enabled = false
            e.settingWritePending = true
            ++e.version to e.operation
        }
        prior?.cancel()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            e.writes.withLock {
                if (synchronized(AutomaticResetGuard.lock) { e.version != version }) return@withLock
                store.saveAutomaticResetEnabled(account, enabled)
                synchronized(AutomaticResetGuard.lock) {
                    if (e.version == version) {
                        e.enabled = enabled
                        e.settingWritePending = false
                    }
                }
            }
            if (enabled) execute(account)
        }
    }

    fun setFocus(account: Account, onPlan: Boolean) = synchronized(AutomaticResetGuard.lock) {
        focusedId = accountId(account)
        focusedOnPlan = onPlan
    }

    fun evaluate(account: Account, allowances: Allowances?, forecast: Forecast?, observation: ResetObservation,
        now: Instant, fetchedAt: Instant?, stale: Boolean, present: Boolean, expectedRevision: Long? = null): PlanView =
        synchronized(AutomaticResetGuard.lock) {
            val e = entry(account)
            val revision = resets.observationRevision(account)
            val latest = e.latestSample
            val matchesLatest = latest == null || (e.latestRevision == revision && latest.fetchedAt == fetchedAt && latest.allowances == allowances)
            val eligible = matchesLatest && (expectedRevision == null || expectedRevision == revision)
            val result = assemblePlan(planner, now, allowances, forecast, observation, stale, present,
                if (eligible) e.keys else e.keys.toMutableMap())
            var displayed = result
            if (eligible && (fetchedAt == null || e.lastFetchedAt == null || !fetchedAt.isBefore(e.lastFetchedAt))) {
                val plan = result.plan
                val scene = result.scene
                val record = observation.list?.available(now)?.firstOrNull { it.kind == plan.kind }
                val shown = if (plan.key != null && plan.trigger != null && plan.at != null && scene != null &&
                    allowances != null && fetchedAt != null && record != null &&
                    plan.winner?.firstSpend?.recordId == record.record.recordId.toString()) {
                    val retained = e.anchor?.takeIf { it.key == plan.key && it.record == record }
                    val segment = plan.winner.segments.lastOrNull { it.to <= plan.at + 1.0 }
                    val blockedKind = when {
                        plan.kind == ResetKind.FIVE_HOUR -> ResetKind.FIVE_HOUR
                        segment?.weeklyAfter?.let { it <= 0.000001 } == true -> ResetKind.WEEK
                        segment?.windowAfter?.let { it <= 0.000001 } == true -> ResetKind.FIVE_HOUR
                        scene.weeklyRemaining <= 0 -> ResetKind.WEEK
                        else -> ResetKind.FIVE_HOUR
                    }
                    val refreshes = listOfNotNull(
                        scene.windowRefresh?.takeIf { it <= plan.at }?.let { RefreshBoundary(ResetKind.FIVE_HOUR, it) },
                        scene.weeklyRefresh.takeIf { it <= plan.at }?.let { RefreshBoundary(ResetKind.WEEK, it) },
                    )
                    val anchor = retained ?: TriggerAnchor(plan.key, record, plan.trigger, plan.at, blockedKind, refreshes)
                    e.anchor = anchor
                    val shownPlan = if (anchor.trigger == PlanTrigger.AT_TIME && now.toEpochMilli().toDouble() < anchor.at)
                        plan.copy(action = PlanAction.USE_LATER, trigger = anchor.trigger, at = anchor.at) else plan
                    if (shownPlan !== plan) displayed = result.copy(plan = shownPlan,
                        byKind = result.byKind + (record.kind to shownPlan))
                    Shown(shownPlan, scene, allowances, fetchedAt, record, revision, anchor)
                } else null
                if (e.shown?.plan?.key != shown?.plan?.key || e.shown?.record != shown?.record) e.planVersion++
                e.shown = shown
                if (fetchedAt != null) e.lastFetchedAt = fetchedAt
            }
            displayed
        }

    /** Reuse the newest poll when an older Reset-list read finishes late. */
    fun afterPoll(account: Account, sample: Sample, observationJob: Job, revision: Long) {
        val e = entry(account)
        synchronized(AutomaticResetGuard.lock) {
            if (revision >= e.latestRevision) {
                e.latestRevision = revision
                e.latestSample = sample
                e.shown = null
                e.planVersion++
            }
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            observationJob.join()
            val latest = synchronized(AutomaticResetGuard.lock) {
                e.latestSample?.let { it to e.latestRevision }
            } ?: return@launch
            val current = latest.first
            val currentRevision = latest.second
            if (resets.observationRevision(account) != currentRevision || store.wasRemoved(account)) return@launch
            if (current.allowances == null) return@launch
            load(account)
            val now = clock.now()
            val history = store.history(account, now.minusSeconds(7 * 24 * 3600 + 1800)).first()
            val stillCurrent = synchronized(AutomaticResetGuard.lock) {
                e.latestRevision == currentRevision && resets.observationRevision(account) == currentRevision
            }
            if (!stillCurrent) return@launch
            val present = synchronized(AutomaticResetGuard.lock) {
                open && focusedId == accountId(account) && focusedOnPlan
            }
            val stale = now.isBefore(current.fetchedAt) || !now.isBefore(current.fetchedAt.plusSeconds(120))
            evaluate(account, current.allowances, estimateForecast(history, now), resets.observation(account).value,
                now, current.fetchedAt, stale, present, expectedRevision = currentRevision)
            execute(account)
        }
    }

    private fun due(shown: Shown): Boolean {
        val now = clock.now()
        if (now.isBefore(shown.fetchedAt) || !now.isBefore(shown.fetchedAt.plusSeconds(120)) ||
            !now.isBefore(shown.record.expiresAt) || shown.allowances.resetGain(shown.record.kind) <= 0) return false
        val plan = shown.plan
        if (plan.action !in setOf(PlanAction.USE_NOW, PlanAction.USE_LATER)) return false
        val anchor = shown.anchor
        val nowMs = now.toEpochMilli().toDouble()
        fun blocked(): Boolean {
            val allowance = shown.allowances.forReset(anchor.blockedKind)
            return allowance?.remainingCredits()?.let { it <= 0 } == true
        }
        fun refreshed(): Boolean = anchor.refreshes.any { boundary ->
            val allowance = shown.allowances.forReset(boundary.kind)
            val next = allowance?.resetTime?.toEpochMilli()?.toDouble()
            nowMs >= boundary.at && shown.fetchedAt.toEpochMilli().toDouble() >= boundary.at && next != null && next > boundary.at
        }
        return when (anchor.trigger) {
            PlanTrigger.NOW -> nowMs >= anchor.at && blocked()
            PlanTrigger.AT_TIME -> nowMs >= anchor.at && blocked()
            PlanTrigger.BEFORE_EXPIRY -> !now.isBefore(shown.record.expiresAt.minusSeconds(15 * 60))
            PlanTrigger.AT_EXHAUSTION -> blocked()
            PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION -> refreshed() && blocked()
        }
    }

    fun execute(account: Account) {
        val e = entry(account)
        val captured = synchronized(AutomaticResetGuard.lock) {
            e.shown?.takeIf { e.enabled && (mode == MonitoringMode.RESIDENT || open) && due(it) }
                ?.let { Triple(it, e.version, e.planVersion) }
        } ?: return
        val expected = captured.first
        val permit = AutomaticResetPermit(
            fetchedAt = expected.fetchedAt,
            isOpen = { open },
            valid = {
                val current = e.shown
                e.enabled && e.version == captured.second && e.planVersion == captured.third &&
                    resets.observationRevision(account) == expected.revision &&
                    (mode == MonitoringMode.RESIDENT || open) && current != null &&
                    current.plan.key == expected.plan.key && current.record == expected.record &&
                    current.allowances == expected.allowances && current.fetchedAt == expected.fetchedAt && due(current)
            },
        )
        val job = scope.launch(start = CoroutineStart.LAZY) {
            resets.use(account, expected.record.kind, expected.allowances, expected = expected.record, automatic = permit)
        }
        val installed = synchronized(AutomaticResetGuard.lock) {
            if (e.operation?.isCompleted == false || !permit.valid()) false else {
                e.operation = job
                true
            }
        }
        job.invokeOnCompletion {
            synchronized(AutomaticResetGuard.lock) { if (e.operation === job) e.operation = null }
        }
        if (installed) job.start() else job.cancel()
    }
}
