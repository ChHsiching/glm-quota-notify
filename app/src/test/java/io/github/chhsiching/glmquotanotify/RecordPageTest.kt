package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.ui.App
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordPageTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `records page shows the account history and current cycle waste`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking {
            scenario.seedSamples(graph.store, graph.store.accounts().single())
        }
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("窗口记录").assertExists()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("今天 12:42 至 17:42").assertExists()
        compose.onNodeWithText("剩 7,440 积分").assertExists()
        compose.onNodeWithText("浪费的积分").performScrollTo()
        compose.onNodeWithText("9,760").assertExists()
        compose.onNodeWithText("窗口到期剩余").assertExists()
        compose.onNodeWithText("消耗速度").performScrollTo()
        compose.onNodeWithText("3,400").assertExists()
        compose.onNodeWithText("1,650").assertExists()
        compose.onNodeWithText("2,100").assertExists()
        compose.onNodeWithText("每周").performScrollTo().performClick()
        compose.onNodeWithText("周期记录").assertExists()
        compose.onNodeWithText("本周").performScrollTo()
        compose.onNodeWithText("剩 28,200 积分").assertExists()
        compose.onNodeWithText("近 12 周").performScrollTo().performClick()
        compose.onNodeWithText("82,100").assertExists()
    }
}
