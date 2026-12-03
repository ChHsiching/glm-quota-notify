package io.github.chhsiching.glmquotanotify

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.notify.notificationDestination
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class ResetNotificationIntentTest {
    @Test
    fun `native action carries the exact account and Reset target`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        graph.poller.poll(account)
        val alert = (graph.notifier as RecordingNotifier).recorded.single { it.title == "重置额度 42 分钟后过期" }
        val context = ApplicationProvider.getApplicationContext<Context>()
        AndroidNotifier(context).post(alert)
        val notification = context.getSystemService(NotificationManager::class.java).activeNotifications.single().notification
        val intent = shadowOf(notification.actions.single().actionIntent).savedIntent
        assertThat(intent.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)).isEqualTo(accountId(account))
        assertThat(notificationDestination(intent)).isEqualTo(
            NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-11-26T09:02:07Z")),
        )
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
}
