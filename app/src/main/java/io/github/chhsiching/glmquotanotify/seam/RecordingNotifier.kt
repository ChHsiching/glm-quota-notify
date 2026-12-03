package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.Notifier

/**
 * The recording notifier of the test seam: a test asserts on the channel,
 * title, text and actions of everything a run posts.
 */
class RecordingNotifier : Notifier {

    private val notifications = java.util.Collections.synchronizedList(mutableListOf<GqnNotification>())
    val recorded: List<GqnNotification> get() = synchronized(notifications) { notifications.toList() }

    override suspend fun post(notification: GqnNotification) {
        notifications.add(notification)
    }
}
