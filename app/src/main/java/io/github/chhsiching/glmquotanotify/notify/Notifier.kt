package io.github.chhsiching.glmquotanotify.notify

/**
 * A notification the app posts (an alert, the resident notice of a later
 * ticket). `channel` names the Android notification channel; `actions` are
 * the button labels a heads-up may carry (使用重置额度, 重试, ...).
 */
data class GqnNotification(
    val channel: String,
    val title: String,
    val text: String,
    val actions: List<String> = emptyList(),
)

/** The boundary that posts notifications; its Android implementation is a
 *  later ticket's. Tests drive [io.github.chhsiching.glmquotanotify.seam.RecordingNotifier]. */
interface Notifier {
    suspend fun post(notification: GqnNotification)
}
