package io.github.chhsiching.glmquotanotify.poller

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.reset.available
import io.github.chhsiching.glmquotanotify.reset.remainingCredits
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The cadence is a pure decision over the last reading and server time. */
fun pollCadence(allowances: Allowances?, now: Instant, restricted: Boolean, resets: ResetList? = null): Duration {
    if (restricted) return Duration.ofMinutes(15)
    val rows = listOfNotNull(allowances?.fiveHour, allowances?.weekly)
    val low = rows.any { it.isAtStake() }
    val soon = rows.mapNotNull { it.resetTime }
        .any { !it.isBefore(now) && !it.isAfter(now.plusSeconds(600)) }
    val resetSoon = resets?.available(now)?.any { !it.expiresAt.isAfter(now.plusSeconds(600)) } == true
    return if (low || soon || resetSoon) Duration.ofSeconds(10) else Duration.ofSeconds(60)
}

private fun Allowance.isAtStake(): Boolean {
    val left = remainingCredits()
    return if (usage != null && usage > 0 && left != null) left <= usage * 0.30
    else percentageUsed?.let { it >= 70.0 } == true
}

class DefaultPoller(
    private val clock: Clock,
    private val store: Store,
    private val resets: ResetManager,
    private val apiFor: (String) -> GlmApi,
    private val automatic: io.github.chhsiching.glmquotanotify.reset.AutomaticReset? = null,
) : Poller {
    constructor(clock: Clock, store: Store, apiFor: (String) -> GlmApi) :
        this(clock, store, ResetManager(clock, store, apiFor, object : io.github.chhsiching.glmquotanotify.notify.Notifier {
            override suspend fun post(notification: io.github.chhsiching.glmquotanotify.notify.GqnNotification) = Unit
        }), apiFor)

    private val accountLocks = ConcurrentHashMap<String, Mutex>()
    private val clockLock = Mutex()
    private fun lock(account: Account): Mutex = accountLocks.computeIfAbsent(accountId(account)) { Mutex() }
    private val offsets = ArrayDeque<Long>()
    private val updates = MutableSharedFlow<Sample>(extraBufferCapacity = 16)

    override fun samples(): Flow<Sample> = updates
    override fun observedNow(): Instant = clock.now()
    override suspend fun restoreClock() = clockLock.withLock { clock.adjustOffset(Duration.ofMillis(store.serverOffsetMillis())) }
    override fun interval(allowances: Allowances?, restricted: Boolean): Duration =
        pollCadence(allowances, clock.now(), restricted)
    override fun interval(allowances: Allowances?, restricted: Boolean, resets: ResetList?): Duration =
        pollCadence(allowances, clock.now(), restricted, resets)

    override fun monitor(account: Account, initial: Sample?, restricted: () -> Boolean): Flow<Sample> =
        monitorLoop(account, initial, null, restricted)

    override fun monitorResident(account: Account, initial: Sample?, observer: PollScheduleObserver, restricted: () -> Boolean): Flow<Sample> =
        monitorLoop(account, initial, observer, restricted)

    private fun monitorLoop(account: Account, initial: Sample?, observer: PollScheduleObserver?, restricted: () -> Boolean): Flow<Sample> = flow {
        var last = initial
        val observed = resets.observation(account)
        fun cadence(): Duration {
            val reading = observed.value
            val now = clock.now()
            val usual = pollCadence(last?.allowances, now, restricted(), reading.list.takeIf { reading.trusted })
            val accepted = reading.attempt?.takeIf { it.phase == ResetPhase.ACCEPTED && !resets.isActive(account) }
            val deadline = accepted?.acceptedAt?.plusSeconds(2) ?: return usual
            val until = Duration.between(now, deadline)
            return minOf(usual, if (until.isNegative || until.isZero) Duration.ofSeconds(10) else until)
        }
        var due = clock.now().plus(cadence())
        var announced: Instant? = null
        while (true) {
            val state = observed.value
            due = minOf(due, clock.now().plus(cadence()))
            if (announced != due) {
                observer?.scheduled(clock.now(), due)
                announced = due
            }
            val wait = Duration.between(clock.now(), due).toMillis()
            val changed = if (wait > 0) withTimeoutOrNull(wait) { observed.first { it != state } } else null
            if (changed != null) continue
            observer?.attempted(clock.now())
            val sample = poll(account)
            observer?.completed(sample)
            if (sample.allowances != null) last = sample
            emit(sample)
            due = clock.now().plus(cadence())
            announced = null
        }
    }

    override suspend fun removeAccount(account: Account) = lock(account).withLock {
        resets.removeAccount(account)
    }
    override suspend fun replaceAccount(account: Account, name: String, key: String): Boolean = lock(account).withLock {
        resets.replaceAccount(account, name, key)
    }

    override suspend fun poll(account: Account): Sample = lock(account).withLock {
        if (store.wasRemoved(account)) return@withLock Sample(clock.now(), null, null, accountId(account))
        val api = apiFor(account.key)
        val result = api.allowances()
        val resultReceivedAt = clock.phoneNow()
        val serverDate = when (result) {
            is GlmResult.Ok -> result.meta.serverDate
            is GlmResult.Err -> result.meta?.serverDate
        }
        if (serverDate != null) updateServerTime(serverDate, resultReceivedAt)
        val observedAt = clock.now()
        val resetJob = resets.onPoll(account, (result as? GlmResult.Ok)?.value, observedAt)
        val revision = resets.observationRevision(account)
        val resetReading = resets.observation(account).value
        val sample = Sample(
            fetchedAt = observedAt,
            allowances = (result as? GlmResult.Ok)?.value,
            resets = resetReading.list.takeIf { resetReading.trusted },
            accountId = accountId(account),
            error = (result as? GlmResult.Err)?.error,
        )
        store.add(account, sample)
        automatic?.afterPoll(account, sample, resetJob, revision)
        updates.tryEmit(sample)
        sample
    }

    private suspend fun updateServerTime(date: Instant, receivedAt: Instant) = clockLock.withLock {
        offsets.addLast(Duration.between(receivedAt, date).toMillis())
        if (offsets.size > 5) offsets.removeFirst()
        val sorted = offsets.sorted()
        val middle = sorted.size / 2
        val offset = if (sorted.size % 2 == 1) sorted[middle]
        else sorted[middle - 1] + (sorted[middle] - sorted[middle - 1]) / 2
        clock.adjustOffset(Duration.ofMillis(offset))
        store.saveServerOffsetMillis(offset)
    }
}
