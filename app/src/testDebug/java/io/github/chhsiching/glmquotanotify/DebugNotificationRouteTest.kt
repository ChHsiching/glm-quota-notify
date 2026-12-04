package io.github.chhsiching.glmquotanotify

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.notify.notificationDestination
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.accountId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [32])
class DebugNotificationRouteTest {
    @get:Rule val compose = createEmptyComposeRule()

    @After
    fun clearSession() {
        MainActivityGraph.clear()
    }

    @Test
    fun native_reset_action_opens_real_activity_on_the_same_fake_graph() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        runBlocking { graph.poller.poll(account) }
        val recorded = (graph.notifier as RecordingNotifier).recorded
            .single { it.title == "重置额度 42 分钟后过期" }
        val before = api.requests.count { it.call == GlmCall.ALLOWANCES }

        runBlocking { AndroidNotifier(context, MainActivityGraph.install(graph)).post(recorded) }
        val notification = context.getSystemService(NotificationManager::class.java)
            .activeNotifications.single().notification
        val intent = shadowOf(notification.actions.single().actionIntent).savedIntent
        assertThat(intent.component?.className).isEqualTo(MainActivity::class.java.name)
        assertThat(intent.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)).isEqualTo(accountId(account))
        assertThat(notificationDestination(intent)).isInstanceOf(NotificationDestination.ResetConfirmation::class.java)

        ActivityScenario.launch<MainActivity>(intent).use {
            compose.waitForIdle()
            compose.onNodeWithText("重置 5 小时额度？").assertExists()
            assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isGreaterThan(before)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        }
    }

    @Test
    fun unmarked_launch_stays_real_and_running_activity_accepts_fixture_action() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        runBlocking { graph.poller.poll(account) }
        val recorded = (graph.notifier as RecordingNotifier).recorded
            .single { it.title == "重置额度 42 分钟后过期" }
        runBlocking { AndroidNotifier(context, MainActivityGraph.install(graph)).post(recorded) }
        val intent = shadowOf(context.getSystemService(NotificationManager::class.java)
            .activeNotifications.single().notification.actions.single().actionIntent).savedIntent

        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { scenario ->
            compose.waitForIdle()
            compose.onNodeWithText("暂无账号").assertExists()
            val before = api.requests.count { it.call == GlmCall.ALLOWANCES }
            scenario.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent) }
            compose.waitForIdle()
            compose.onNodeWithText("重置 5 小时额度？").assertExists()
            assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isGreaterThan(before)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        }
    }

    @Test
    fun missing_or_replaced_session_finishes_without_falling_back_to_real_graph() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val intent = Intent(context, MainActivity::class.java).putExtras(MainActivityGraph.install(graph))

        MainActivityGraph.clear()
        val afterProcessLoss = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        assertThat(afterProcessLoss.get().isFinishing).isTrue()
        afterProcessLoss.destroy()

        MainActivityGraph.install(GqnGraph.fake(ScenarioReader.readResource("normal")))
        val afterReplacement = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        assertThat(afterReplacement.get().isFinishing).isTrue()
        afterReplacement.destroy()
    }

    @Test
    fun stale_notification_finishes_a_running_activity() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val intent = Intent(context, MainActivity::class.java).putExtras(MainActivityGraph.install(graph))

        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            compose.waitForIdle()
            MainActivityGraph.clear()
            scenario.onActivity {
                InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent)
                assertThat(it.isFinishing).isTrue()
            }
        }
    }

    @Test
    fun notification_body_reopens_monitor_without_the_previous_Reset_confirmation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        val extras = MainActivityGraph.install(graph)
        val launch = Intent(context, MainActivity::class.java).putExtras(extras)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancelAll()

        ActivityScenario.launch<MainActivity>(launch).use { scenario ->
            compose.waitForIdle()
            compose.onNodeWithText("重置 5 小时额度").performScrollTo().performClick()
            compose.onNodeWithText("重置 5 小时额度？").assertExists()
            runBlocking {
                AndroidNotifier(context, extras).post(
                    GqnNotification("alerts", "测试提醒", "提醒通道正常", accountId = accountId(account)),
                )
            }
            val intent = shadowOf(manager.activeNotifications.single().notification.contentIntent).savedIntent
            scenario.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(it, intent) }
            compose.waitForIdle()
            compose.onNodeWithText("重置 5 小时额度？").assertDoesNotExist()
            compose.onNodeWithText("重置 5 小时额度").assertExists()
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        }
    }

    @Test
    fun opted_in_runner_posts_a_scarcity_notification_with_its_fake_graph() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancelAll()
        val runner = Intent(context, SeamActivity::class.java)
            .putExtra("notif", "low15")
            .putExtra("notificationRoute", true)

        ActivityScenario.launch<SeamActivity>(runner).use {
            compose.waitForIdle()
            shadowOf(Looper.getMainLooper()).idleFor(10, TimeUnit.SECONDS)
            compose.waitForIdle()
            val notification = manager.activeNotifications.single().notification
            val body = shadowOf(notification.contentIntent).savedIntent
            val action = shadowOf(notification.actions.single().actionIntent).savedIntent
            assertThat(body.component?.className).isEqualTo(MainActivity::class.java.name)
            assertThat(action.component?.className).isEqualTo(MainActivity::class.java.name)
            val graph = MainActivityGraph.resolve(context, body)
            assertThat(graph).isNotNull()
            assertThat(MainActivityGraph.resolve(context, action)).isSameInstanceAs(graph)
            val account = runBlocking { graph!!.store.accounts().single() }
            assertThat(action.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)).isEqualTo(accountId(account))
            assertThat(graph!!.apiFor(account.key)).isInstanceOf(FakeGlmApi::class.java)
            assertThat(notificationDestination(action)).isInstanceOf(NotificationDestination.ResetConfirmation::class.java)
        }
    }
}
