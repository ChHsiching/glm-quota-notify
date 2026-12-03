package io.github.chhsiching.glmquotanotify.reset

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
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
)

/** Reads lists without delaying allowance Samples and owns the one-POST gate. */
class ResetManager(
    private val clock: Clock,
    private val store: Store,
    private val apiFor: (String) -> GlmApi,
    private val notifier: Notifier,
) {
    private class Entry {
        val lock = Mutex()
        val state = MutableStateFlow(ResetObservation())
        var lastAttempt: Instant? = null
        var lastSuccess: Instant? = null
        var acceptedRead: String? = null
        @Volatile var latestAllowance: Pair<Allowances, Instant>? = null
    }
    private val entries = ConcurrentHashMap<String, Entry>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private fun entry(account: Account): Entry = entries.computeIfAbsent(accountId(account)) { Entry() }
    fun observation(account: Account): StateFlow<ResetObservation> = entry(account).state

    /** Poll observations may reconcile an unknown outcome but never repeat the POST. */
    fun onPoll(account: Account, allowances: Allowances? = null) {
        val e = entry(account)
        if (allowances != null) e.latestAllowance = allowances to clock.now()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            loadRead(account, e)
            var attempt = store.resetAttempt(account)
            e.state.update { it.copy(attempt = attempt) }
            if (attempt?.phase == ResetPhase.IN_FLIGHT && allowances != null && allowanceRose(attempt, allowances) &&
                !clock.now().isBefore(attempt.submittedAt.plusSeconds(2))) {
                if (store.updateReset(account, attempt.request.requestId, null)) {
                    e.state.update { it.copy(attempt = null) }
                    attempt = null
                }
            }
            if (!e.lock.tryLock()) return@launch
            try {
                val now = clock.now()
                val accepted = attempt?.takeIf {
                    it.phase == ResetPhase.ACCEPTED && it.acceptedAt?.plusSeconds(2)?.let { at -> !now.isBefore(at) } == true
                }
                val forceAccepted = accepted != null && e.acceptedRead != accepted.request.requestId
                val due = e.lastAttempt?.let { Duration.between(it, now) >= Duration.ofMinutes(1) } ?: true
                if (!due && !forceAccepted) return@launch
                if (forceAccepted) e.acceptedRead = accepted!!.request.requestId
                val list = readLocked(account, e, force = forceAccepted)
                val current = store.resetAttempt(account)
                if (current?.phase == ResetPhase.IN_FLIGHT && list != null &&
                    list.available(now).count { it.kind.name == current.request.resetType } < current.availableCount &&
                    !now.isBefore(current.submittedAt.plusSeconds(2))) {
                    if (store.updateReset(account, current.request.requestId, null)) e.state.update { it.copy(attempt = null) }
                } else if (current?.phase == ResetPhase.ACCEPTED && allowances != null && list != null &&
                    current.acceptedAt?.plusSeconds(2)?.let { !now.isBefore(it) } == true) {
                    complete(account, e, current, allowances)
                }
            } finally { e.lock.unlock() }
        }
    }

    /** The confirmation invokes this once. A previous unknown outcome blocks it durably. */
    suspend fun use(account: Account, kind: ResetKind, allowances: Allowances) {
        val e = entry(account)
        if (!e.state.value.trusted || !matchesConfirmation(e, allowances) || allowances.resetGain(kind) <= 0) return
        val old = store.resetAttempt(account)
        if (old != null && old.phase != ResetPhase.FAILED) return
        val list = e.lock.withLock { readLocked(account, e, force = true) } ?: return
        if (!matchesConfirmation(e, allowances)) return
        val available = list.available(clock.now())
        val chosen = available.firstOrNull { it.kind == kind } ?: return
        val requestId = old?.takeIf { it.request.resetType == kind.name }?.request?.requestId ?: UUID.randomUUID().toString()
        val request = ResetUseRequest("PERSONAL", kind.name, chosen.record.recordId, requestId, chosen.record.grantType)
        val row = if (kind == ResetKind.FIVE_HOUR) allowances.fiveHour else allowances.weekly
        val attempt = ResetAttempt(request, clock.now(), available.count { it.kind == kind }, row?.remainingCredits(), ResetPhase.IN_FLIGHT)
        val started = withContext(NonCancellable) { store.beginReset(account, attempt) }
        if (!started) return
        e.state.update { it.copy(attempt = attempt, completedMessage = null, completedSample = null, completionId = null) }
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
                    e.state.update { it.copy(attempt = failed) }
                    e.lock.withLock { readLocked(account, e, force = true) }
                }
            }
            is GlmResult.Ok -> {
                val accepted = attempt.copy(phase = ResetPhase.ACCEPTED, acceptedAt = clock.now())
                withContext(NonCancellable) { store.updateReset(account, requestId, accepted) }
                e.state.update { it.copy(attempt = accepted) }
                delay(2_000)
                val refreshedList = e.lock.withLock {
                    e.acceptedRead = requestId
                    readLocked(account, e, force = true)
                }
                val refreshedAllowance = apiFor(account.key).allowances()
                if (refreshedList != null && refreshedAllowance is GlmResult.Ok) complete(account, e, accepted, refreshedAllowance.value)
            }
        }
    }

    private suspend fun loadRead(account: Account, e: Entry) {
        val previous = store.resetListRead(account) ?: return
        e.lastAttempt = previous.startedAt
        e.state.update { it.copy(list = previous.list, trusted = previous.trusted && !previous.reading, error = previous.error) }
    }

    private suspend fun readLocked(account: Account, e: Entry, force: Boolean = false): ResetList? {
        val now = clock.now()
        val id = UUID.randomUUID().toString()
        if (!store.beginResetListRead(account, now, id, force)) {
            loadRead(account, e)
            return null
        }
        e.lastAttempt = now
        e.state.update { it.copy(trusted = false) }
        return when (val result = apiFor(account.key).resets()) {
            is GlmResult.Ok -> {
                val read = store.finishResetListRead(account, id, result.value, null)
                if (read != null) {
                    e.lastSuccess = now
                    e.state.update { it.copy(list = read.list, trusted = true, error = null) }
                    result.value
                } else null
            }
            is GlmResult.Err -> {
                val read = store.finishResetListRead(account, id, null, result.error)
                if (read != null) e.state.update { it.copy(list = read.list, trusted = false, error = read.error) }
                null
            }
        }
    }

    private fun matchesConfirmation(e: Entry, allowances: Allowances): Boolean {
        val (latest, at) = e.latestAllowance ?: return false
        val age = Duration.between(at, clock.now())
        return latest == allowances && !age.isNegative && age < Duration.ofMinutes(2)
    }

    private fun allowanceRose(attempt: ResetAttempt, allowances: Allowances): Boolean {
        val row = if (attempt.request.resetType == ResetKind.FIVE_HOUR.name) allowances.fiveHour else allowances.weekly
        val before = attempt.remainingBefore ?: return false
        return row?.remainingCredits()?.let { it > before } == true
    }

    private suspend fun complete(account: Account, e: Entry, attempt: ResetAttempt, allowances: Allowances) {
        if (!store.updateReset(account, attempt.request.requestId, null)) return
        val sample = Sample(clock.now(), allowances, e.state.value.list.takeIf { e.state.value.trusted }, accountId(account))
        store.add(account, sample)
        val kind = if (attempt.request.resetType == ResetKind.FIVE_HOUR.name) "5 小时额度" else "每周额度"
        val message = "${kind}已重置"
        e.state.update { it.copy(attempt = null, completedMessage = message, completedSample = sample, completionId = attempt.request.requestId) }
        if (notifier.canPost("alerts")) {
            val prefix = if (store.accounts().size > 1) "${account.name} " else ""
            notifier.post(GqnNotification("alerts", prefix + message, "新额度已可用", accountId = accountId(account)))
        }
    }
}
