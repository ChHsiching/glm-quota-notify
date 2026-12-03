package io.github.chhsiching.glmquotanotify.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.chhsiching.glmquotanotify.MainActivity
import io.github.chhsiching.glmquotanotify.R
import java.util.concurrent.atomic.AtomicInteger

/** Posts the app's content using the platform notification template. */
class AndroidNotifier(private val context: Context) : Notifier {
    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        val alert = NotificationChannel(ALERTS, "余量提醒", NotificationManager.IMPORTANCE_HIGH)
        val notice = NotificationChannel(NOTICES, "额度重置提醒", NotificationManager.IMPORTANCE_LOW)
        val service = NotificationChannel(SERVICE, "额度监控运行中", NotificationManager.IMPORTANCE_MIN).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        manager.createNotificationChannels(listOf(alert, notice, service))
    }

    override fun canPost(channel: String): Boolean =
        (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            manager.areNotificationsEnabled() &&
            (manager.getNotificationChannel(channel)?.importance?.let { it != NotificationManager.IMPORTANCE_NONE } == true)

    @SuppressLint("MissingPermission")
    override suspend fun post(notification: GqnNotification) {
        if (!canPost(notification.channel)) return
        val id = nextId.incrementAndGet()
        fun pending(destination: NotificationDestination): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            notification.accountId?.let { intent.putExtra(EXTRA_ACCOUNT_ID, it) }
            intent.putExtra(EXTRA_DESTINATION, destination.wireName())
            return PendingIntent.getActivity(context, nextId.incrementAndGet(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
        val openContent = pending(notification.contentDestination)
        val builder = NotificationCompat.Builder(context, notification.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.title)
            .setContentText(notification.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.text))
            .setContentIntent(openContent)
            .setAutoCancel(true)
            .setPriority(if (notification.channel == ALERTS) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
        notification.actions.forEach { action -> builder.addAction(0, action.label, pending(action.destination)) }
        manager.notify(id, builder.build())
    }

    companion object {
        const val EXTRA_ACCOUNT_ID = "io.github.chhsiching.glmquotanotify.ACCOUNT_ID"
        const val EXTRA_DESTINATION = "io.github.chhsiching.glmquotanotify.DESTINATION"
        const val ALERTS = "alerts"
        const val NOTICES = "notices"
        const val SERVICE = "resident"
        private val nextId = AtomicInteger((System.currentTimeMillis() and 0x7fffffff).toInt())
    }
}

fun NotificationDestination.wireName(): String = when (this) {
    NotificationDestination.Monitor -> "monitor"
    NotificationDestination.Retry -> "retry"
    NotificationDestination.EditAccount -> "edit-account"
}

fun notificationDestination(value: String?): NotificationDestination = when (value) {
    "retry" -> NotificationDestination.Retry
    "edit-account" -> NotificationDestination.EditAccount
    else -> NotificationDestination.Monitor
}
