package io.github.chhsiching.glmquotanotify.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

enum class ResidentStartReason { USER, STICKY, BOOT, UPDATE, WATCHDOG, PERMISSION }

/** A one-shot, while-idle watchdog. The receiver rearms it after every delivery. */
internal class ResidentWatchdog(private val context: Context) {
    private val alarms get() = context.getSystemService(AlarmManager::class.java)
    private val preferences get() = context.getSharedPreferences("resident_watchdog", Context.MODE_PRIVATE)
    private fun bootCount() = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context, 10722, Intent(context, WatchdogReceiver::class.java).setAction(WatchdogReceiver.ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun allowed(): Boolean = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
    fun armed(): Boolean = allowed() && preferences.getInt("boot", -1) == bootCount() &&
        preferences.getLong("due", 0L) > SystemClock.elapsedRealtime()

    @Synchronized fun arm(force: Boolean = false): Boolean {
        if (!allowed()) { cancel(); return false }
        if (!force && armed()) return true
        val due = SystemClock.elapsedRealtime() + INTERVAL_MILLIS
        return try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, pending())
            preferences.edit().putLong("due", due).putInt("boot", bootCount()).apply()
            true
        } catch (_: RuntimeException) {
            preferences.edit().clear().apply()
            false
        }
    }

    @Synchronized fun cancel() {
        alarms.cancel(pending())
        preferences.edit().clear().apply()
    }

    fun openPermissionSettings() {
        val intent = if (Build.VERSION.SDK_INT >= 31) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: RuntimeException) {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    companion object { const val INTERVAL_MILLIS = 10 * 60_000L }
}

/** Restarts are admitted only after the persisted mode and accounts have been checked. */
private fun BroadcastReceiver.recoverAsync(context: Context, reason: ResidentStartReason) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val graph = ResidentForegroundService.graphProvider(context.applicationContext)
            val control = graph.service as? AndroidMonitorService ?: return@launch
            val generation = control.recoveryGeneration()
            if (graph.store.monitoringMode() != MonitoringMode.RESIDENT || graph.store.accounts().isEmpty()) {
                control.cancelRecovery(generation)
                return@launch
            }
            control.recover(generation, reason)
        } finally {
            pending.finish()
        }
    }
}

class WatchdogReceiver : BroadcastReceiver() {
    companion object { const val ACTION = "io.github.chhsiching.glmquotanotify.WATCHDOG" }
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION) recoverAsync(context, ResidentStartReason.WATCHDOG)
    }
}

class ResidentRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reason = when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> ResidentStartReason.BOOT
            Intent.ACTION_MY_PACKAGE_REPLACED -> ResidentStartReason.UPDATE
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> ResidentStartReason.PERMISSION
            else -> return
        }
        recoverAsync(context, reason)
    }
}
