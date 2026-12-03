package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsOff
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
class SettingsControlsAuditTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `alert switches and every reminder choice respond and persist`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithContentDescription("发送提醒").assertIsOn().performClick().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithContentDescription("每降 1% 提醒").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithContentDescription("每降 1% 提醒").performClick().assertIsOff()

        fun choose(label: String, current: String, next: String) {
            compose.onNodeWithContentDescription("$label $current").performScrollTo().performClick()
            compose.onNodeWithContentDescription("$label $next").performClick()
            compose.onNodeWithContentDescription("$label $next").assertExists()
        }
        for (label in listOf("额度用完提醒", "额度重置提醒")) {
            choose(label, "提前 30 分钟", "提前 15 分钟")
            choose(label, "提前 15 分钟", "提前 1 小时")
            choose(label, "提前 1 小时", "提前 30 分钟")
        }
        choose("余量提醒", "30% 和 15%", "20% 和 10%")
        choose("余量提醒", "20% 和 10%", "仅 15%")
        choose("余量提醒", "仅 15%", "30% 和 15%")
        choose("重置额度过期提醒", "获得时和提前 1 小时", "仅提前 15 分钟")
        choose("重置额度过期提醒", "仅提前 15 分钟", "关闭")
        choose("重置额度过期提醒", "关闭", "获得时和提前 1 小时")
        choose("高峰时段提醒", "提前 10 分钟", "提前 30 分钟")
        choose("高峰时段提醒", "提前 30 分钟", "关闭")
        compose.onNodeWithText("暂停 1 小时").performScrollTo().performClick()
        compose.onNodeWithText("剩余 1 小时").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithContentDescription("高峰时段提醒 关闭").performScrollTo().assertExists()
    }

    @Test
    fun `automatic Reset switch can be enabled and disabled in Settings`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("重置额度").performClick()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithContentDescription("自动重置").performClick().assertIsOff()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("重置额度").performClick()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsOff()
    }
}