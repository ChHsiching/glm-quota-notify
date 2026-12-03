package io.github.chhsiching.glmquotanotify

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class AccountNotificationIntentTest {
    @Test
    fun `notification content carries the selected account identifier`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notifier = AndroidNotifier(context)
        notifier.post(GqnNotification("alerts", "额度", "测试", accountId = "account-digest"))
        val manager = context.getSystemService(NotificationManager::class.java)
        val notification = manager.activeNotifications.single().notification
        val intent = shadowOf(notification.contentIntent).savedIntent
        assertThat(intent.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)).isEqualTo("account-digest")
        assertThat(intent.component?.className).isEqualTo(MainActivity::class.java.name)
    }
}
