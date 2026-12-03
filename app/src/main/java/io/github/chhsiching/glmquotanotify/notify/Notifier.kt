package io.github.chhsiching.glmquotanotify.notify

/**
 * A notification the app posts (an alert, the resident notice of a later
 * ticket). `channel` names the Android notification channel; `actions` are
 * the button labels a heads-up may carry (使用重置额度, 重试, ...). `accountId`
 * is the non-secret account digest, retained for multi-account routing.
 */
data class GqnNotification(
    val channel: String,
    val title: String,
    val text: String,
    val actions: List<String> = emptyList(),
    val accountId: String? = null,
)

/** The Android adapter posts notifications; tests drive the recording notifier. */
interface Notifier {
    fun canPost(channel: String): Boolean = true
    suspend fun post(notification: GqnNotification)
}
