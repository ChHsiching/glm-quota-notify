package io.github.chhsiching.glmquotanotify.setup

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import io.github.chhsiching.glmquotanotify.service.MonitorService

/** Uses public Android state and treats Xiaomi-only controls as unconfirmed. */
class AndroidSetupAccess(
    private val context: Context,
    private val service: MonitorService,
    private val requestNotifications: () -> Unit,
) : SetupAccess {
    private val packageUri get() = Uri.parse("package:${context.packageName}")
    private val xiaomi: Boolean get() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

    override fun read(): SetupStatus = SetupStatus(
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        batteryExempt = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
        exactAlarmAllowed = service.exactAlarmAllowed,
        vendorSettingsApplicable = xiaomi,
    )

    override fun open(setting: SetupSetting) {
        when (setting) {
            SetupSetting.NOTIFICATION -> requestNotifications()
            SetupSetting.EXACT_ALARM -> service.openExactAlarmSettings()
            SetupSetting.BATTERY -> openFirst(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                appDetails(),
            )
            SetupSetting.POWER_POLICY -> openFirst(
                *vendorCandidates(
                    Intent("miui.intent.action.POWER_HIDE_MODE_APP_LIST").setPackage("com.miui.powerkeeper").putExtra("package_name", context.packageName),
                    Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
                        .putExtra("package_name", context.packageName)
                        .putExtra("package_label", context.applicationInfo.loadLabel(context.packageManager).toString()),
                ),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                appDetails(),
            )
            SetupSetting.AUTOSTART -> openFirst(
                *vendorCandidates(
                    Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                    Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter"),
                    Intent("miui.intent.action.APP_PERM_EDITOR").setPackage("com.miui.securitycenter").putExtra("extra_pkgname", context.packageName),
                ),
                appDetails(),
            )
        }
    }

    private fun vendorCandidates(vararg intents: Intent): Array<out Intent> = if (xiaomi) intents else emptyArray()
    private fun appDetails() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)

    private fun openFirst(vararg candidates: Intent) {
        for (candidate in candidates) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (candidate.resolveActivity(context.packageManager) == null) continue
            try {
                context.startActivity(candidate)
                return
            } catch (_: RuntimeException) {
                // A vendor may publish a destination but refuse it at launch.
            }
        }
    }
}
