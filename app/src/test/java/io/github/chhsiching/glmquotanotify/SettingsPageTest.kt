package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsPageTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the owner can choose reminder options and see them after reopening settings`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = emptyList())
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("发送提醒").assertIsDisplayed()
        compose.onNodeWithContentDescription("重置额度过期提醒 获得时和提前 1 小时").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("重置额度过期提醒 仅提前 15 分钟").performClick()
        compose.onNodeWithContentDescription("高峰时段提醒 提前 10 分钟").performScrollTo().performClick()
        compose.onNodeWithContentDescription("高峰时段提醒 关闭").performClick()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithContentDescription("重置额度过期提醒 仅提前 15 分钟").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("高峰时段提醒 关闭").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `on-demand removes alert settings and background permission controls`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("按需").performClick()
        compose.onNodeWithText("仅在打开应用时更新额度，不发送提醒").assertIsDisplayed()
        compose.onNodeWithText("提醒").assertDoesNotExist()
        compose.onNodeWithText("系统设置").assertDoesNotExist()
        compose.onNodeWithText("监控通知").assertDoesNotExist()
    }
    @Test
    fun `the reminder controls remain usable at twice the text size`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = emptyList())
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                App(graph, darkTheme = false)
            }
        }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithContentDescription("余量提醒 30% 和 15%").performScrollTo().performClick()
        compose.onNodeWithContentDescription("余量提醒 20% 和 10%").performClick()
        compose.onNodeWithContentDescription("每降 1% 提醒").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithText("暂停 1 小时").performScrollTo().performClick()
        compose.onNodeWithText("剩余 1 小时").performScrollTo().assertIsDisplayed()
    }
}
