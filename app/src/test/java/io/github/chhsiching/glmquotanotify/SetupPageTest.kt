package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.SetupFixtureReader
import io.github.chhsiching.glmquotanotify.setup.SetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.ui.App
import kotlinx.coroutines.runBlocking
import io.github.chhsiching.glmquotanotify.ui.AppModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupPageTest {
    @get:Rule val compose = createComposeRule()

    private class RecordingSetupAccess : SetupAccess {
        var state = SetupFixtureReader.readResource("pending")
        val opened = mutableListOf<SetupSetting>()
        override fun read() = state
        override fun open(setting: SetupSetting) { opened += setting }
    }

    @Test
    fun `the On-demand alternative persists the mode and stops Resident`() {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        var stopped = 0
        val service = object : MonitorService {
            override val managesPolling = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() { stopped++ }
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service, base.apiFor, resets = base.resets)
        val platform = RecordingSetupAccess()
        compose.setContent { App(graph, darkTheme = false, setupAccess = platform) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("系统设置").performScrollTo().performClick()
        compose.onNodeWithText("改为按需模式").performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(runBlocking { graph.store.monitoringMode() }).isEqualTo(MonitoringMode.ON_DEMAND)
        assertThat(stopped).isGreaterThan(0)
        compose.onNodeWithText("仅在打开应用时更新额度，不发送提醒").assertIsDisplayed()
    }

    @Test
    fun `returning from Setup restores the Monitor Page Reset Plan`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-out"))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, setupAccess = RecordingSetupAccess(), onModel = { model = it }) }
        val sentence = "明天 11:31 用完后重置本周额度。28 分钟后可用，连续可用 4 天 4 小时"
        compose.onNodeWithText(sentence).assertIsDisplayed()
        compose.runOnIdle { model!!.openSetupPage(); model!!.refresh() }
        compose.waitUntil(5_000) { model?.resetPlanScene?.working == false }
        compose.runOnIdle { model!!.closeSetupPage() }
        compose.onNodeWithText(sentence).assertIsDisplayed()
    }

    @Test
    fun `settings opens Setup and returning from a vendor page does not confirm it`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val platform = RecordingSetupAccess()
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, setupAccess = platform, onModel = { model = it }) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("系统设置").performScrollTo().performClick()
        compose.onNodeWithText("后台提醒所需的系统设置").assertIsDisplayed()
        compose.onNodeWithContentDescription("自启动 设置").performScrollTo().performClick()
        compose.onNodeWithContentDescription("通知 允许").performScrollTo().performClick()
        compose.onNodeWithContentDescription("电池优化 设置").performScrollTo().performClick()
        compose.onNodeWithContentDescription("省电策略 设置").performScrollTo().performClick()
        compose.onNodeWithContentDescription("精确闹钟 允许").performScrollTo().performClick()
        assertThat(platform.opened).containsExactly(SetupSetting.AUTOSTART, SetupSetting.NOTIFICATION,
            SetupSetting.BATTERY, SetupSetting.POWER_POLICY, SetupSetting.EXACT_ALARM).inOrder()
        compose.onAllNodesWithText("未确认").assertCountEquals(2)
        compose.onAllNodesWithText("已打开").assertCountEquals(0)
        compose.runOnIdle {
            platform.state = platform.state.copy(notificationsAllowed = true)
            model!!.refreshSetup()
        }
        compose.onNodeWithText("已允许").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("未确认").assertCountEquals(2)
    }
}
