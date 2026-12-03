package io.github.chhsiching.glmquotanotify.reset

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlert
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.notify.ResetAlerts
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The last list, its trust, the durable attempt and a completed-use message. */
data class ResetObservation(
    val list: ResetList? = null,
    val trusted: Boolean = false,
    val error: GlmError? = null,
    val attempt: ResetAttempt? = null,
    val completedMessage: String? = null,
    val completedSample: Sample? = null,
    val completionId: String? = null,
    val completedOrigin: ResetOrigin? = null,
)

enum class ResetUseResult { NOT_SENT, CONFIRM_AGAIN, SENT }

/** Reads lists without delaying allowance Samples and owns the one-POST gate. */
class ResetManager(
    private val clock: Clock,
    private val store: Store,
    private val apiFor: (String) -> GlmApi,
    private val notifier: Notifier,
) {
    private data class ListObservation(val list: ResetList, val observedAt: Instant)

    private class Entry {
        val lock = Mutex()
        val lifecycle = Mutex()
        val state = MutableStateFlow(ResetObservation())
        var lastAttempt: Instant? = null
        var acceptedRead: String? = null
        @Volatile var latestAllowance: Pair<Allowances, Instant>? = null
        @Volatile var latestObservationAt: Instant? = null
        var observationRevision: Long = 0
    }
    companion object {
        // Shared by all graphs in this process, including an Activity being recreated.
        private val activeCalls = ConcurrentHashMap<String, String>()
    }
    private val entries = ConcurrentHashMap<String, Entry>()
    private val resetAlerts = ResetAlerts(store, notifier)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private fun entry(account: Account): Entry = entries.computeIfAbsent(accountId(account)) { Entry() }
    private fun update(e: Entry, transform: (ResetObservation) -> ResetObservation) =
        synchronized(AutomaticResetGuard.lock) { e.state.update(transform) }
    fun observation(account: Account): StateFlow<ResetObservation> = entry(account).state

    /** A completion remains available until a visible screen has displayed it. */
    fun acknowledgeCompletion(account: Account, completionId: String) {
        entry(account).state.update { observed ->
            if (observed.completionId != completionId) observed
            else observed.copy(completedMessage = null, completedSample = null, completionId = null, completedOrigin = null)
        }
    }
    internal fun isActive(account: Account): Boolean = activeCalls.containsKey(accountId(account))
    fun observationRevision(account: Account): Long = synchronized(AutomaticResetGuard.lock) { entry(account).observationRevision }

    /** A deleted account loses cached observations but retains an unresolved POST gate. */
    suspend fun removeAccount(account: Account) {
        val old = entry(account)
        old.lifecycle.withLock {
            store.removeAccount(account)
            entries.remove(accountId(account), old)
        }
    }

    suspend fun replaceAccount(account: Account, name: String, key: String): Boolean {
        val old = entry(account)
        return old.lifecycle.withLock {
            val changed = store.replaceAccount(account, name, key)
            if (changed && account.key != key) entries.remove(accountId(account), old)
            changed
        }
    }

    /** Poll observations may reconcile an unknown outcome but never repeat the POST. */
    fun onPoll(account: Account, allowances: Allowances? = null, observedAt: Instant = clock.now()): Job {
        val e = entry(account)
        synchronized(AutomaticResetGuard.lock) {
            e.latestObservationAt = observedAt
            e.observationRevision++
            if (allowances != null) e.latestAllowance = allowances to observedAt
        }
        return scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (store.wasRemoved(account)) return@launch
            loadRead(account, e)
            var attempt = store.resetAttempt(account)
            if (!isActive(account) && attempt != null) attempt = restoreLegacyTarget(account, attempt)
            update(e) { it.copy(attempt = attempt) }
            if (!isActive(account) && attempt?.phase == ResetPhase.IN_FLIGHT && allowances != null && allowanceRose(attempt, allowances, observedAt) &&
                !clock.now().isBefore(attempt.submittedAt.plusSeconds(2))) {
                if (attempt.origin == ResetOrigin.AUTOMATIC) {
                    complete(account, e, attempt, allowances)
                    attempt = store.resetAttempt(account)
                } else {
                    markReconciledUse(account, attempt)
                    if (store.updateReset(account, attempt.request.requestId, null)) {
                        update(e) { it.copy(attempt = null) }
                        attempt = null
                    }
                }
            }
            if (!e.lock.tryLock()) return@launch
            try {
                val now = clock.now()
                val accepted = attempt?.takeIf {
                    !isActive(account) && it.phase == ResetPhase.ACCEPTED && it.acceptedAt?.plusSeconds(2)?.let { at -> !now.isBefore(at) } == true
                }
                val forceAccepted = accepted != null && e.acceptedRead != accepted.request.requestId
                val due = e.lastAttempt?.let { Duration.between(it, now) >= Duration.ofMinutes(1) } ?: true
                if (!due && !forceAccepted) {
                    val current = e.state.value
                    if (current.trusted && current.list != null) {
                        resetAlerts.observe(account, current.list, current.list, now, freshAllowance(e, now), isActive(account))
                    }
                    return@launch
                }
                if (forceAccepted) e.acceptedRead = accepted!!.request.requestId
                val read = readLocked(account, e, force = forceAccepted)
                val current = store.resetAttempt(account)
                if (!isActive(account) && current?.phase == ResetPhase.IN_FLIGHT && read != null &&
                    targetSpent(current, read.list, read.observedAt) &&
                    !read.observedAt.isBefore(current.submittedAt.plusSeconds(2))) {
                    if (current.origin == ResetOrigin.AUTOMATIC) complete(account, e, current, allowances)
                    else {
                        markReconciledUse(account, current)
                        if (store.updateReset(account, current.request.requestId, null)) update(e) { it.copy(attempt = null) }
                    }
                } else if (!isActive(account) && current?.phase == ResetPhase.ACCEPTED && allowances != null && read != null &&
                    current.acceptedAt?.plusSeconds(2)?.let { !now.isBefore(it) } == true &&
                    (allowanceRose(current, allowances, observedAt) || targetSpent(current, read.list, read.observedAt))) {
                    complete(account, e, current, allowances)
                }
            } finally { e.lock.unlock() }
        }
    }

    /** One confirmed action; only an explicit retry may reuse a failed request's UUID. */
    suspend fun use(
        account: Account,
        kind: ResetKind,
        allowances: Allowances,
        retry: Boolean = false,
        expected: AvailableReset? = null,
        automatic: AutomaticResetPermit? = null,
    ): ResetUseResult {
        val e = entry(account)
        val accountKey = accountId(account)
        val operation = UUID.randomUUID().toString()
        if (activeCalls.putIfAbsent(accountKey, operation) != null) return ResetUseResult.NOT_SENT
        try {
            if (!e.state.value.trusted || allowances.resetGain(kind) <= 0) return ResetUseResult.NOT_SENT
            if (!matchesConfirmation(e, allowances)) return if (e.latestAllowance?.first != allowances)
                ResetUseResult.CONFIRM_AGAIN else ResetUseResult.NOT_SENT
            val displayed = e.state.value.list?.available(clock.now())?.firstOrNull { it.kind == kind }
                ?: return ResetUseResult.NOT_SENT
            if (expected != null && displayed != expected) return ResetUseResult.CONFIRM_AGAIN
            val old = store.resetAttempt(account)
            if (old != null && old.phase != ResetPhase.FAILED) return ResetUseResult.NOT_SENT
            if (automatic != null && old?.failedTarget(kind.name, displayed.record.recordId, displayed.record.grantType) == true)
                return ResetUseResult.NOT_SENT
            val list = e.lock.withLock { readLocked(account, e, force = true, preserveTrust = automatic != null)?.list } ?: return ResetUseResult.NOT_SENT
            if (!matchesConfirmation(e, allowances)) return ResetUseResult.CONFIRM_AGAIN
            val available = list.available(clock.now())
            val chosen = available.firstOrNull { it.kind == kind } ?: return ResetUseResult.CONFIRM_AGAIN
            if (chosen != displayed) return ResetUseResult.CONFIRM_AGAIN
            val requestId = old?.takeIf {
                retry && it.phase == ResetPhase.FAILED && it.request.resetType == kind.name &&
                    it.request.recordId == chosen.record.recordId && it.request.grantType == chosen.record.grantType
            }?.request?.requestId ?: UUID.randomUUID().toString()
            val request = ResetUseRequest("PERSONAL", kind.name, chosen.record.recordId, requestId, chosen.record.grantType)
            val row = allowances.forReset(kind)
            val attempt = ResetAttempt(request, clock.now(), available.count { it.kind == kind }, row?.remainingCredits(), ResetPhase.IN_FLIGHT,
                origin = if (automatic == null) ResetOrigin.MANUAL else ResetOrigin.AUTOMATIC, naturalRefreshAt = row?.resetTime?.let { deadline ->
                    if (kind == ResetKind.FIVE_HOUR) listOfNotNull(deadline, allowances.weekly?.resetTime).minOrNull() else deadline
                },
                targetExpiresAt = chosen.expiresAt, capacityBefore = row?.usage)
            val started = withContext(NonCancellable) {
                if (automatic == null) store.beginReset(account, attempt)
                else store.beginAutomaticReset(account, attempt, AutomaticResetPermit(automatic.fetchedAt, automatic.isOpen) {
                    automatic.valid() && e.latestObservationAt == automatic.fetchedAt && matchesConfirmation(e, allowances) && e.state.value.trusted &&
                        e.state.value.list?.available(clock.now())?.firstOrNull { it.kind == kind } == chosen
                })
            }
            if (!started) return ResetUseResult.NOT_SENT
            update(e) { it.copy(attempt = attempt, completedMessage = null, completedSample = null, completionId = null, completedOrigin = null) }
            when (val result = apiFor(account.key).useReset(request)) {
                is GlmResult.Err -> {
                    val definite = result.error is GlmError.KeyRefused ||
                        (result.error is GlmError.Malformed && result.error.definiteRefusal)
                    if (definite) {
                        val message = when (val error = result.error) {
                            is GlmError.KeyRefused -> error.message
                            is GlmError.Malformed -> error.message
                            else -> ""
                        }
                        val failed = attempt.copy(phase = ResetPhase.FAILED, failure = message)
                        withContext(NonCancellable) { store.updateReset(account, requestId, failed) }
                        update(e) { it.copy(attempt = failed) }
                        e.lock.withLock { readLocked(account, e, force = true) }
                    }
                }
                is GlmResult.Ok -> {
                    val accepted = attempt.copy(phase = ResetPhase.ACCEPTED, acceptedAt = clock.now())
                    withContext(NonCancellable) { store.updateReset(account, requestId, accepted) }
                    update(e) { it.copy(attempt = accepted) }
                    delay(2_000)
                    if (store.wasRemoved(account)) return ResetUseResult.SENT
                    val refreshedList = e.lock.withLock {
                        e.acceptedRead = requestId
                        readLocked(account, e, force = true)
                    }
                    val refreshedAllowance = apiFor(account.key).allowances()
                    if (refreshedList != null && refreshedAllowance is GlmResult.Ok &&
                        (allowanceRose(accepted, refreshedAllowance.value, clock.now()) ||
                            targetSpent(accepted, refreshedList.list, refreshedList.observedAt)))
                        complete(account, e, accepted, refreshedAllowance.value)
                }
            }
            return ResetUseResult.SENT
        } finally {
            activeCalls.remove(accountKey, operation)
        }
    }

    /** Recover only the exact target from a trusted list read no later than submission. */
    private suspend fun restoreLegacyTarget(account: Account, attempt: ResetAttempt): ResetAttempt? {
        if (attempt.targetExpiresAt != null || attempt.phase == ResetPhase.FAILED) return attempt
        val read = store.resetListRead(account) ?: return attempt
        val observedAt = read.lastSuccessAt ?: return attempt
        if (!read.trusted || read.reading || observedAt.isAfter(attempt.submittedAt)) return attempt
        val target = read.list?.available(attempt.submittedAt)?.singleOrNull {
            it.kind.name == attempt.request.resetType && it.record.recordId == attempt.request.recordId &&
                it.record.grantType == attempt.request.grantType
        } ?: return attempt
        val restored = attempt.copy(targetExpiresAt = target.expiresAt)
        return if (store.updateReset(account, attempt.request.requestId, restored)) restored else store.resetAttempt(account)
    }

    private suspend fun loadRead(account: Account, e: Entry) {
        val previous = store.resetListRead(account) ?: return
        e.lastAttempt = previous.startedAt
        update(e) { it.copy(list = previous.list, trusted = previous.trusted && !previous.reading, error = previous.error) }
    }

    private suspend fun readLocked(account: Account, e: Entry, force: Boolean = false, preserveTrust: Boolean = false): ListObservation? {
        val now = clock.now()
        val id = UUID.randomUUID().toString()
        if (!store.beginResetListRead(account, now, id, force)) {
            loadRead(account, e)
            return null
        }
        e.lastAttempt = now
        if (!preserveTrust) update(e) { it.copy(trusted = false) }
        var finalized = false
        return try {
            val previousRead = store.resetListRead(account)
            val previous = previousRead?.list
            when (val result = apiFor(account.key).resets()) {
                is GlmResult.Ok -> {
                    val observedAt = clock.now()
                    val seeds = resetAlerts.seeds(previous, result.value, observedAt)
                    val fates = expiryFates(account, previousRead, result.value, observedAt, e.latestAllowance)
                    val read = store.finishResetListRead(account, id, result.value, null, seeds, observedAt, fates)
                    finalized = true
                    if (read != null) {
                        update(e) { it.copy(list = read.list, trusted = true, error = null) }
                        val alertAt = clock.now()
                        resetAlerts.observe(account, previous, result.value, alertAt, freshAllowance(e, alertAt), isActive(account))
                        ListObservation(result.value, observedAt)
                    } else null
                }
                is GlmResult.Err -> {
                    val read = store.finishResetListRead(account, id, null, result.error)
                    finalized = true
                    if (read != null) update(e) { it.copy(list = read.list, trusted = false, error = read.error) }
                    null
                }
            }
        } catch (cancelled: CancellationException) {
            if (!finalized) withContext(NonCancellable) {
                val error = GlmError.Network("Reset list read cancelled")
                val read = store.finishResetListRead(account, id, null, error)
                if (read != null) update(e) { it.copy(list = read.list, trusted = false, error = read.error) }
            }
            throw cancelled
        }
    }

    /** Compare successful observations, never a retained or failed list as a new observation. */
    private suspend fun expiryFates(
        account: Account, previous: ResetListRead?, current: ResetList, now: Instant,
        latest: Pair<Allowances, Instant>?,
    ): List<ResetFate> {
        val old = previous?.list ?: return emptyList()
        val seenAt = previous.lastSuccessAt ?: return emptyList()
        fun stableLastUse(kind: ResetKind): Boolean {
            val before = if (kind == ResetKind.FIVE_HOUR) old.lastFiveHourResetTime else old.lastWeekResetTime
            val after = if (kind == ResetKind.FIVE_HOUR) current.lastFiveHourResetTime else current.lastWeekResetTime
            if (before == null || before != after) return false
            val at = runCatching {
                java.time.LocalDateTime.parse(before, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .atZone(io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE).toInstant()
            }.getOrNull() ?: return false
            return !at.isAfter(seenAt)
        }
        val candidates = old.available(seenAt).mapNotNull { reset ->
            val records = if (reset.kind == ResetKind.FIVE_HOUR) current.fiveHourResets else current.weekResets
            val present = records.firstOrNull { it.recordId == reset.record.recordId }
            if (present?.available == true) return@mapNotNull null
            val lastResetBefore = if (reset.kind == ResetKind.FIVE_HOUR) old.lastFiveHourResetTime else old.lastWeekResetTime
            val lastResetAfter = if (reset.kind == ResetKind.FIVE_HOUR) current.lastFiveHourResetTime else current.lastWeekResetTime
            val nearBoundary = !now.isBefore(reset.expiresAt) &&
                !seenAt.isBefore(reset.expiresAt.minusSeconds(60)) && !now.isAfter(reset.expiresAt.plusSeconds(60))
            val sameRecord = present == null ||
                (present.expireTime == reset.record.expireTime && present.grantType == reset.record.grantType)
            val expiredUnused = sameRecord && !now.isBefore(reset.expiresAt) &&
                (nearBoundary || stableLastUse(reset.kind)) && lastResetBefore == lastResetAfter
            ResetFate(reset.kind, reset.record.recordId, reset.expiresAt,
                if (expiredUnused) ResetFateKind.EXPIRED_UNUSED else ResetFateKind.BLOCKED)
        }
        if (candidates.none { it.outcome == ResetFateKind.EXPIRED_UNUSED } || latest == null) return candidates
        val history = store.history(account).first()
        fun row(data: Allowances?, kind: ResetKind): Allowance? =
            if (kind == ResetKind.FIVE_HOUR) data?.fiveHour else data?.weekly
        fun used(allowance: Allowance?): Double? {
            val cap = allowance?.usage
            val value = allowance?.used ?: if (cap != null && allowance?.remaining != null) cap - allowance.remaining else null
            return value?.takeIf { it.isFinite() && it >= 0.0 && (cap == null || cap.isFinite() && cap > 0 && it <= cap) }
        }
        fun observedFate(reset: ResetFate): ResetFate {
            val (data, at) = latest
            val stable = stableLastUse(reset.kind)
            if (at.isBefore(reset.expiresAt) || at.isAfter(now) ||
                (!stable && at.isAfter(reset.expiresAt.plusSeconds(60)))) return reset
            val before = history.asSequence().filter {
                it.fetchedAt.isBefore(reset.expiresAt) &&
                    !it.fetchedAt.isBefore(if (stable) seenAt else reset.expiresAt.minusSeconds(120)) &&
                    row(it.allowances, reset.kind) != null
            }.maxByOrNull { it.fetchedAt } ?: return reset
            val a = row(before.allowances, reset.kind) ?: return reset
            val b = row(data, reset.kind) ?: return reset
            val aUsed = used(a)
            val bUsed = used(b)
            val scheduled = a.resetTime
            val changedClock = b.resetTime != null && b.resetTime != scheduled
            val usedFell = aUsed != null && bUsed != null && bUsed < aUsed
            val aLeft = a.remainingCredits()?.takeIf { it.isFinite() && it >= 0.0 }
            val bLeft = b.remainingCredits()?.takeIf { it.isFinite() && it >= 0.0 }
            val refilled = a.usage != null && a.usage > 0 && a.usage == b.usage &&
                aLeft != null && bLeft != null && aLeft <= a.usage && bLeft <= a.usage && bLeft > aLeft
            // Before the scheduled refresh, these observations indicate a non-natural reset or refill.
            if (scheduled != null && scheduled.isAfter(at) && (changedClock || usedFell || refilled)) {
                return reset.copy(outcome = ResetFateKind.BLOCKED)
            }
            if (aUsed == null || bUsed == null || scheduled == null || scheduled != b.resetTime ||
                !scheduled.isAfter(at) || bUsed < aUsed) return reset
            return reset.copy(credits = bUsed.takeIf { at == reset.expiresAt || aUsed == bUsed })
        }
        return candidates.map { fate ->
            if (fate.outcome == ResetFateKind.EXPIRED_UNUSED) observedFate(fate) else fate
        }
    }

    private suspend fun markReconciledUse(account: Account, attempt: ResetAttempt) {
        val kind = ResetKind.entries.firstOrNull { it.name == attempt.request.resetType } ?: return
        resetAlerts.used(account, kind, attempt.request.recordId)
    }

    private fun freshAllowance(e: Entry, now: Instant): Allowances? = e.latestAllowance?.let { (data, at) ->
        val age = Duration.between(at, now)
        data.takeIf { !age.isNegative && age < Duration.ofMinutes(2) }
    }

    private fun matchesConfirmation(e: Entry, allowances: Allowances): Boolean {
        val (latest, at) = e.latestAllowance ?: return false
        val age = Duration.between(at, clock.now())
        val refreshDue = listOfNotNull(allowances.fiveHour, allowances.weekly).any {
            it.resetTime?.let { at -> !at.isAfter(clock.now()) } == true
        }
        return latest == allowances && !age.isNegative && age < Duration.ofMinutes(2) && !refreshDue
    }

    private fun targetSpent(attempt: ResetAttempt, list: ResetList, observedAt: Instant): Boolean {
        val expiresAt = attempt.targetExpiresAt ?: return false
        if (!observedAt.isBefore(expiresAt)) return false
        val rows = when (attempt.request.resetType) {
            ResetKind.FIVE_HOUR.name -> list.fiveHourResets
            ResetKind.WEEK.name -> list.weekResets
            else -> return false
        }
        val target = rows.firstOrNull { it.recordId == attempt.request.recordId } ?: return true
        val actualExpiry = runCatching {
            java.time.LocalDateTime.parse(target.expireTime, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                .atZone(io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE).toInstant()
        }.getOrNull()
        return target.grantType == attempt.request.grantType && actualExpiry == expiresAt && !target.available
    }

    private fun allowanceRose(attempt: ResetAttempt, allowances: Allowances, observedAt: Instant): Boolean {
        val kind = ResetKind.entries.firstOrNull { it.name == attempt.request.resetType } ?: return false
        val row = allowances.forReset(kind)
        val deadline = attempt.naturalRefreshAt ?: return false
        if (observedAt.isBefore(attempt.submittedAt.plusSeconds(2)) || !observedAt.isBefore(deadline)) return false
        val before = attempt.remainingBefore ?: return false
        val capacity = attempt.capacityBefore ?: return false
        val after = row?.remainingCredits() ?: return false
        return capacity.isFinite() && capacity > 0 && row.usage == capacity &&
            before.isFinite() && before in 0.0..capacity && after.isFinite() && after in 0.0..capacity && after > before
    }

    private suspend fun complete(account: Account, e: Entry, attempt: ResetAttempt, allowances: Allowances?) = withContext(NonCancellable) {
        e.lifecycle.withLock {
            if (store.wasRemoved(account)) return@withLock
            if (store.resetAttempt(account)?.request?.requestId != attempt.request.requestId) return@withLock
            markReconciledUse(account, attempt)
            val resetKind = if (attempt.request.resetType == ResetKind.FIVE_HOUR.name) ResetKind.FIVE_HOUR else ResetKind.WEEK
            val identity = AllowanceAlert.forKind(resetKind)
            val kind = identity.label
            val automatic = attempt.origin == ResetOrigin.AUTOMATIC
            val alreadyPosted = AllowanceAlerts(store, notifier).markManualReset(account, identity, attempt.remainingBefore?.let { it <= 0 } == true)
            val completedAt = clock.now()
            val completion = if (automatic) AutomaticResetCompletion(attempt.request.requestId, resetKind, completedAt) else null
            if (!store.completeReset(account, attempt.request.requestId, completion)) return@withLock
            val sample = allowances?.let { Sample(completedAt, it, e.state.value.list.takeIf { e.state.value.trusted }, accountId(account)) }
            if (sample != null) store.add(account, sample)
            val accounts = store.accounts()
            val displayName = accounts.firstOrNull { it.key == account.key }?.name ?: account.name
            val prefix = if (accounts.size > 1) "$displayName " else ""
            val message = if (automatic) "${kind}已自动重置" else "${kind}已重置"
            update(e) { it.copy(attempt = null, completedMessage = message, completedSample = sample,
                completionId = attempt.request.requestId, completedOrigin = attempt.origin) }
            val channel = if (automatic) "notices" else "alerts"
            if ((automatic || !alreadyPosted) && store.monitoringMode() == MonitoringMode.RESIDENT &&
                store.alertSettings().allowsAlert(completedAt) && notifier.canPost(channel)) {
                val title = if (automatic) message else prefix + message
                val text = if (automatic) prefix + "消耗 1 次重置额度" else "新额度已可用"
                notifier.post(GqnNotification(channel, title, text, accountId = accountId(account)))
            }
        }
    }
}
