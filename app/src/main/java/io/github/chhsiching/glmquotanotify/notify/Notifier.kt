package io.github.chhsiching.glmquotanotify.notify

import io.github.chhsiching.glmquotanotify.reset.AvailableReset
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import java.time.Instant

/** A destination is explicit so a notification tap never performs a Reset. */
sealed interface NotificationDestination {
    data object Monitor : NotificationDestination
    data object Retry : NotificationDestination
    data object EditAccount : NotificationDestination
    data class ResetConfirmation(
        val kind: ResetKind,
        val recordId: Long,
        val grantType: String,
        val expiresAt: Instant,
    ) : NotificationDestination {
        constructor(reset: AvailableReset) : this(reset.kind, reset.record.recordId, reset.record.grantType, reset.expiresAt)
        fun matches(reset: AvailableReset): Boolean = kind == reset.kind && recordId == reset.record.recordId &&
            grantType == reset.record.grantType && expiresAt == reset.expiresAt
    }
}

data class NotificationAction(val label: String, val destination: NotificationDestination)

/** Account identity is a non-secret digest and actions carry their own destinations. */
data class GqnNotification(
    val channel: String,
    val title: String,
    val text: String,
    val actions: List<NotificationAction> = emptyList(),
    val accountId: String? = null,
    val contentDestination: NotificationDestination = NotificationDestination.Monitor,
)

/** The Android adapter posts notifications; tests drive the recording notifier. */
interface Notifier {
    fun canPost(channel: String): Boolean = true
    suspend fun post(notification: GqnNotification)
}
