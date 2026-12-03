package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.Notifier

/**
 * The recording notifier of the test seam: a test asserts on the channel,
 * title, text and actions of everything a run posts.
 */
class RecordingNotifier : Notifier {

    val recorded = mutableListOf<GqnNotification>()

    override suspend fun post(notification: GqnNotification) {
        recorded.add(notification)
    }
}
