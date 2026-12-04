package io.github.chhsiching.glmquotanotify

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
class SystemBackNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `system back from statistics returns to the monitor`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("统计").assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithText("5 小时剩余").assertIsDisplayed()
    }

    @Test
    fun `system back from account editing returns to settings`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(Account("Test Account", "first-test-key")))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("账号").performClick()
        compose.onNodeWithText("Test Account").performClick()
        compose.onNodeWithText("移除账号").assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithText("移除账号").assertDoesNotExist()
        compose.onNodeWithText("添加账号").assertIsDisplayed()
    }

    @Test
    fun `system back from adding the first account returns to the empty monitor`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = emptyList())
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithText("添加账号").performClick()
        compose.onNodeWithContentDescription("名称").assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithText("暂无账号").assertIsDisplayed()
    }

    @Test
    fun `system back walks through nested records before leaving statistics`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("每周").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("本周").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("本周").performScrollTo().performClick()
        compose.onNodeWithText("今天 12:42 至 17:42").performScrollTo().performClick()
        compose.onNodeWithText("5 小时窗口").assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("每周周期").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("周期记录").assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("5 小时剩余").assertIsDisplayed()
    }

    @Test
    fun `system back closes nested Reset overlays before leaving statistics`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.runOnIdle { model.openResetList() }
        compose.onNodeWithText("5 小时额度重置").assertExists()
        compose.runOnIdle { model.openResetConfirmation(ResetKind.FIVE_HOUR) }
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("重置 5 小时额度？").assertDoesNotExist()
        compose.onNodeWithText("5 小时额度重置").assertExists()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("5 小时额度重置").assertDoesNotExist()
        compose.onNodeWithText("统计").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("5 小时剩余").assertIsDisplayed()
    }

    @Suppress("DEPRECATION")
    @Test
    fun `system back dismisses account removal before leaving account editing`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(Account("Test Account", "first-test-key")))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("账号").performClick()
        compose.onNodeWithText("Test Account").performClick()
        compose.onNodeWithText("移除账号").performClick()
        compose.onNodeWithText("移除 Test Account？").assertIsDisplayed()

        compose.runOnIdle { ShadowDialog.getLatestDialog().onBackPressed() }
        compose.onNodeWithText("移除 Test Account？").assertDoesNotExist()
        compose.onNodeWithText("移除账号").assertIsDisplayed()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("添加账号").assertIsDisplayed()
    }
}
