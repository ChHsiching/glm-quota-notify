package io.github.chhsiching.glmquotanotify

import android.app.Application
import android.content.Context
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
    fun `the notification row invokes the platform permission request`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var requested = 0
        val access = AndroidSetupAccess(context, AndroidMonitorService(context)) { requested++ }
        access.open(SetupSetting.NOTIFICATION)
        assertThat(requested).isEqualTo(1)
    }
}
