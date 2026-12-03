package io.github.chhsiching.glmquotanotify.service

import java.time.Duration
import java.time.Instant

/** A single observed Resident schedule or a system-triggered recovery attempt. */
data class ResidentRun(
    val id: String,
    val accountId: String,
    val scheduledAt: Instant,
    val dueAt: Instant,
    val interval: Duration,
    val planned: Boolean = true,
    val attemptedAt: Instant? = null,
    val completedAt: Instant? = null,
    val successful: Boolean? = null,
    val cancelled: Boolean = false,
)
