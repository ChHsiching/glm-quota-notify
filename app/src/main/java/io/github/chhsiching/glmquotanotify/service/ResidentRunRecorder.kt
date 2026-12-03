package io.github.chhsiching.glmquotanotify.service

import io.github.chhsiching.glmquotanotify.poller.PollScheduleObserver
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Serializes the lifecycle of one account's actual scheduled slot. */
internal class ResidentRunRecorder(private val store: Store, private val account: Account) : PollScheduleObserver {
    private val mutex = Mutex()
    private var current: ResidentRun? = null

    override suspend fun scheduled(at: Instant, due: Instant) = mutex.withLock {
        val before = current
        val run = before?.copy(dueAt = due, interval = Duration.between(at, due).coerceAtLeast(Duration.ZERO))
            ?: ResidentRun(UUID.randomUUID().toString(), accountId(account), at, due, Duration.between(at, due).coerceAtLeast(Duration.ZERO))
        current = run
        store.saveResidentRun(run)
    }

    suspend fun unplannedAttempt(at: Instant) = mutex.withLock {
        val run = ResidentRun(UUID.randomUUID().toString(), accountId(account), at, at, Duration.ZERO,
            planned = false, attemptedAt = at)
        current = run
        store.saveResidentRun(run)
    }

    override suspend fun attempted(at: Instant) = mutex.withLock {
        current?.copy(attemptedAt = at)?.let { current = it; store.saveResidentRun(it) }
        Unit
    }

    override suspend fun completed(sample: Sample) = mutex.withLock {
        val outcome = when {
            sample.error != null -> false
            sample.allowances != null -> true
            else -> null
        }
        current?.copy(completedAt = sample.fetchedAt, successful = outcome)?.let {
            store.saveResidentRun(it)
        }
        current = null
    }

    suspend fun cancelPending() = mutex.withLock {
        current?.takeIf { it.attemptedAt == null }?.copy(cancelled = true)?.let {
            store.saveResidentRun(it)
            current = null
        }
    }
}
