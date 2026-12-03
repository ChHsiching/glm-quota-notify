package io.github.chhsiching.glmquotanotify

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.service.AndroidMonitorService
import io.github.chhsiching.glmquotanotify.setup.AndroidSetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SetupPlatformTest {
    @Test
    fun `the exact alarm row reads the watchdog permission and opens its Android setting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = AndroidMonitorService(context)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        try {
            val access = AndroidSetupAccess(context, service) {}
            assertThat(access.read().exactAlarmAllowed).isFalse()
            access.open(SetupSetting.EXACT_ALARM)
            val intent = shadowOf(context as Application).nextStartedActivity
            assertThat(intent.action).isEqualTo(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            assertThat(intent.dataString).isEqualTo("package:${context.packageName}")
        } finally {
            service.stop()
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
        }
    }

    @Test
    fun `a resolvable Xiaomi policy screen is used and a launch refusal falls back to app details`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manufacturer = Build.MANUFACTURER
        val policy = Intent("miui.intent.action.POWER_HIDE_MODE_APP_LIST").setPackage("com.miui.powerkeeper")
            .putExtra("package_name", context.packageName)
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        val packageManager = shadowOf(context.packageManager)
        fun resolvable(intent: Intent, packageName: String) {
            packageManager.addResolveInfoForIntent(intent, ResolveInfo().apply {
                activityInfo = ActivityInfo().apply { this.packageName = packageName; name = "SettingsActivity" }
            })
        }
        resolvable(policy, "com.miui.powerkeeper")
        resolvable(fallback, "com.android.settings")
        val started = mutableListOf<Intent>()
        val refusingVendor = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent) {
                started += intent
                if (intent.`package` == "com.miui.powerkeeper" || intent.component?.packageName == "com.miui.powerkeeper") {
                    throw SecurityException("test refusal")
                }
            }
        }
        ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Xiaomi")
        try {
            val access = AndroidSetupAccess(refusingVendor, AndroidMonitorService(context)) {}
            assertThat(access.read().vendorSettingsApplicable).isTrue()
            access.open(SetupSetting.POWER_POLICY)
            assertThat(started.first().action).isEqualTo(policy.action)
            assertThat(started.first().`package`).isEqualTo("com.miui.powerkeeper")
            assertThat(started.last().action).isAnyOf(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            if (started.last().action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                assertThat(started.last().dataString).isEqualTo("package:${context.packageName}")
            }
        } finally {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", manufacturer)
        }
    }

    @Test
    fun `non Xiaomi phones fall back to standard app settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manufacturer = Build.MANUFACTURER
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        shadowOf(context.packageManager).addResolveInfoForIntent(fallback, ResolveInfo().apply {
            activityInfo = ActivityInfo().apply { packageName = "com.android.settings"; name = "SettingsActivity" }
        })
        val started = mutableListOf<Intent>()
        val recording = object : ContextWrapper(context) {
            override fun startActivity(intent: Intent) { started += intent }
        }
        ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", "Google")
        try {
            val access = AndroidSetupAccess(recording, AndroidMonitorService(context)) {}
            assertThat(access.read().vendorSettingsApplicable).isFalse()
            access.open(SetupSetting.AUTOSTART)
            assertThat(started).hasSize(1)
            assertThat(started.single().action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        } finally {
            ReflectionHelpers.setStaticField(Build::class.java, "MANUFACTURER", manufacturer)
        }
    }

    @Test
    fun `the notification row invokes the platform permission request`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var requested = 0
        val access = AndroidSetupAccess(context, AndroidMonitorService(context)) { requested++ }
        access.open(SetupSetting.NOTIFICATION)
        assertThat(requested).isEqualTo(1)
    }
}
