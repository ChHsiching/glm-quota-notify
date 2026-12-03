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
    @Test
    fun `a failure action routes retry separately from the notification content`() = runTest {
        val graph = io.github.chhsiching.glmquotanotify.graph.GqnGraph.fake(
            io.github.chhsiching.glmquotanotify.seam.ScenarioReader.readResource("normal"),
        )
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
        api.failAlways(io.github.chhsiching.glmquotanotify.seam.GlmCall.ALLOWANCES,
            io.github.chhsiching.glmquotanotify.api.GlmError.Network("offline"))
        graph.poller.poll(account)
        graph.poller.poll(account)
        val failure = (graph.notifier as io.github.chhsiching.glmquotanotify.seam.RecordingNotifier)
            .recorded.single { it.title == "无法更新额度" }
        val context = ApplicationProvider.getApplicationContext<Context>()
        AndroidNotifier(context).post(failure)
        val notification = context.getSystemService(NotificationManager::class.java).activeNotifications.single().notification
        val content = shadowOf(notification.contentIntent).savedIntent
        val action = shadowOf(notification.actions.single().actionIntent).savedIntent
        assertThat(content.getStringExtra("io.github.chhsiching.glmquotanotify.DESTINATION")).isEqualTo("monitor")
        assertThat(action.getStringExtra("io.github.chhsiching.glmquotanotify.DESTINATION")).isEqualTo("retry")
        assertThat(action.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)).isEqualTo(
            io.github.chhsiching.glmquotanotify.store.accountId(account),
        )
    }
    @Test
    fun `a refused key notification has no retry and opens its account editor`() = runTest {
        val graph = io.github.chhsiching.glmquotanotify.graph.GqnGraph.fake(
            io.github.chhsiching.glmquotanotify.seam.ScenarioReader.readResource("normal"),
        )
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
        api.failAlways(io.github.chhsiching.glmquotanotify.seam.GlmCall.ALLOWANCES,
            io.github.chhsiching.glmquotanotify.api.GlmError.KeyRefused("令牌已过期或验证不正确"))
        graph.poller.poll(account)
        val refused = (graph.notifier as io.github.chhsiching.glmquotanotify.seam.RecordingNotifier)
            .recorded.single { it.title == "Key 已失效" }
        val context = ApplicationProvider.getApplicationContext<Context>()
        AndroidNotifier(context).post(refused)
        val notification = context.getSystemService(NotificationManager::class.java).activeNotifications.single().notification
        val content = shadowOf(notification.contentIntent).savedIntent
        assertThat(notification.actions?.toList().orEmpty()).isEmpty()
        assertThat(content.getStringExtra("io.github.chhsiching.glmquotanotify.DESTINATION")).isEqualTo("edit-account")
        assertThat(content.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)).isEqualTo(
            io.github.chhsiching.glmquotanotify.store.accountId(account),
        )
    }
}
