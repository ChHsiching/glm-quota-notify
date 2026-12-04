package io.github.chhsiching.glmquotanotify.reset

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.ResetRecord
import io.github.chhsiching.glmquotanotify.api.ResetUseRequest
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** The API's two Reset kinds. */
enum class ResetKind { FIVE_HOUR, WEEK }

data class AvailableReset(val kind: ResetKind, val record: ResetRecord, val expiresAt: Instant)

enum class ResetPhase { IN_FLIGHT, ACCEPTED, FAILED }

/** A durable outcome of a Reset observed for one account. */
enum class ResetFateKind { EXPIRED_UNUSED, BLOCKED, USED }

data class ResetFate(
    val kind: ResetKind,
    val recordId: Long,
    val expiresAt: Instant,
    val outcome: ResetFateKind,
    val credits: Double? = null,
)

/** Older used markers held the submit time; ambiguous fates held the target expiry. */
internal fun blocksResetRepeat(outcome: ResetFateKind, markerAt: Instant, targetExpiresAt: Instant?): Boolean =
    outcome == ResetFateKind.USED || (outcome == ResetFateKind.BLOCKED &&
        targetExpiresAt != null && markerAt.isBefore(targetExpiresAt))

enum class ResetOrigin { MANUAL, AUTOMATIC }

data class AutomaticResetCompletion(
    val requestId: String,
    val kind: ResetKind,
    val at: Instant,
    val toastPending: Boolean = true,
)

/** A list attempt is shared by recreated readers of the same account. */
data class ResetListRead(
    val requestId: String,
    val startedAt: Instant,
    val reading: Boolean,
    val list: ResetList?,
    val trusted: Boolean,
    val error: GlmError?,
    val lastSuccessAt: Instant? = null,
) {
    fun mayStart(now: Instant, force: Boolean): Boolean {
        val withinMinute = now.isBefore(startedAt.plusSeconds(60))
        return !(withinMinute && (!force || reading || error is GlmError.Throttled))
    }
}

/** Written before the POST, so process death cannot make an unknown outcome retryable. */
data class ResetAttempt(
    val request: ResetUseRequest,
    val submittedAt: Instant,
    val availableCount: Int,
    val remainingBefore: Double?,
    val phase: ResetPhase,
    val acceptedAt: Instant? = null,
    val failure: String? = null,
    val origin: ResetOrigin = ResetOrigin.MANUAL,
    val naturalRefreshAt: Instant? = null,
    val targetExpiresAt: Instant? = null,
    val capacityBefore: Double? = null,
)

/** A refused target needs the owner's explicit retry, which reuses its request id. */
fun ResetAttempt.failedTarget(kind: String, recordId: Long, grantType: String): Boolean =
    phase == ResetPhase.FAILED && request.resetType == kind && request.recordId == recordId && request.grantType == grantType

/** Only available, unexpired records with a parseable Beijing expiry are in hand. */
fun ResetList.available(now: Instant): List<AvailableReset> {
    fun records(kind: ResetKind, rows: List<ResetRecord>) = rows.mapNotNull { record ->
        val expires = try {
            LocalDateTime.parse(record.expireTime, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                .atZone(DISPLAY_ZONE).toInstant()
        } catch (_: Exception) { null }
        if (record.available && expires != null && expires > now) AvailableReset(kind, record, expires) else null
    }
    return (records(ResetKind.FIVE_HOUR, fiveHourResets) + records(ResetKind.WEEK, weekResets))
        .sortedWith(compareBy<AvailableReset> { it.expiresAt }.thenBy { it.record.recordId }
            .thenBy { it.kind }.thenBy { it.record.grantType })
}

fun Allowance.remainingCredits(): Double? = remaining ?: if (usage != null && used != null) usage - used else null

/** The allowance restored by a Reset of this kind. */
fun Allowances.forReset(kind: ResetKind): Allowance? = when (kind) {
    ResetKind.FIVE_HOUR -> fiveHour
    ResetKind.WEEK -> weekly
}

/** The amount a Reset can make usable, accounting for the Weekly Cycle. */
fun Allowances.resetGain(kind: ResetKind): Double {
    val row = forReset(kind)
    val cap = row?.usage ?: return 0.0
    val left = row.remainingCredits() ?: return 0.0
    if (!cap.isFinite() || !left.isFinite() || cap <= 0) return 0.0
    val ceiling = if (kind == ResetKind.FIVE_HOUR) minOf(cap, weekly?.remainingCredits() ?: return 0.0) else cap
    return (ceiling - left).coerceAtLeast(0.0)
}
