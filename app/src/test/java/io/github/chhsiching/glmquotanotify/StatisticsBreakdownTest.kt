package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatisticsBreakdownTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `hourly credits and off peak share follow each selected range`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_breakdown"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("低峰时段占 77% 的积分").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("14:00，8,769 积分").assertExists()
        assertThat(api.requests.filter { it.call == GlmCall.USAGE_DETAIL_TODAY }.map { it.query["startTime"] })
            .contains("2026-11-21 00:00:00")

        compose.onNodeWithText("近 30 天").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("低峰时段占 71% 的积分").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("14:00，24,052 积分").assertExists()
        assertThat(api.requests.filter { it.call == GlmCall.USAGE_DETAIL_TODAY }.map { it.query["startTime"] })
            .contains("2026-10-28 00:00:00")
    }
    @Test
    fun `changing range discards an unfinished hourly result`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_breakdown"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        api.delayNext(GlmCall.USAGE_DETAIL_TODAY, 30_000)
        compose.runOnIdle { model.selectStatisticsRange(1) }
        compose.waitUntil(5_000) {
            api.requests.any { it.call == GlmCall.USAGE_DETAIL_TODAY && it.query["startTime"] == "2026-11-20 00:00:00" }
        }
        compose.runOnIdle { model.selectStatisticsRange(2) }
        compose.waitForIdle()
        compose.onNodeWithText("低峰时段占 71% 的积分").performScrollTo().assertExists()
        compose.onNodeWithText("低峰时段占 77% 的积分").assertDoesNotExist()
    }

    @Test
    fun `returning to statistics restarts a cancelled hourly load`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_breakdown"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        api.delayNext(GlmCall.USAGE_DETAIL_TODAY, 30_000)
        compose.runOnIdle { model.selectStatisticsRange(1) }
        compose.waitUntil(5_000) {
            api.requests.any { it.call == GlmCall.USAGE_DETAIL_TODAY && it.query["startTime"] == "2026-11-20 00:00:00" }
        }
        compose.runOnIdle { model.close() }
        compose.runOnIdle { runBlocking { model.open() } }
        compose.waitForIdle()
        compose.onNodeWithText("低峰时段占 77% 的积分").performScrollTo().assertExists()
    }

    @Test
    fun `a missing day does not turn incomplete hourly credits into zero`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_breakdown"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        api.failNext(GlmCall.USAGE_DETAIL_TODAY, GlmError.Network("offline"))
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("低峰时段占 暂无 的积分").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("14:00，暂无 积分").assertExists()
        compose.onNodeWithText("暂无时段数据").assertExists()
    }

    @Test
    fun `missing axis and series values keep later hours aligned`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"modelUsage":{"xTime":[null,"01:00"],"modelDataList":[
              {"modelName":"Example","totalCreditsUsage":[null,50]}]}}}
        """.trimIndent())
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("时段分布").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("00:00，暂无 积分").assertExists()
        compose.onNodeWithContentDescription("01:00，50 积分").assertExists()
        compose.onNodeWithText("部分时段数据暂无").assertExists()
        compose.onNodeWithText("低峰时段占 暂无 的积分").assertExists()
    }

    @Test
    fun `an observed zero day is not presented as missing hourly data`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":0}},
              "modelUsage":{"xTime":[],"modelDataList":[]}}}
        """.trimIndent())
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("时段分布").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("00:00，0 积分").assertExists()
        compose.onNodeWithText("暂无时段数据").assertDoesNotExist()
        compose.onNodeWithText("部分时段数据暂无").assertDoesNotExist()
    }

    @Test
    fun `model percentages remain fully readable at twice the text size`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                App(graph, darkTheme = false)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        val share = compose.onNode(hasText("67%") and hasAnyAncestor(hasContentDescription("按模型"))).performScrollTo()
        val layouts = mutableListOf<TextLayoutResult>()
        val node = share.fetchSemanticsNode()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        assertThat(node.boundsInRoot.width).isAtLeast(64f)
        assertThat(layouts.single().lineCount).isEqualTo(1)
        assertThat(layouts.single().getLineEnd(0)).isEqualTo(3)
    }

    @Test
    fun `model shares follow the selected range and the largest appears first`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        api.script(GlmCall.USAGE_DETAIL_DAYS, """
            {"code":200,"data":{"modelUsage":{"xTime":[],"modelDataList":[
              {"modelCode":"small","modelName":"Small","totalCredits":100,"totalTokens":120000},
              {"modelCode":"large","modelName":"Large","totalCredits":300,"totalTokens":60000}
            ]}}}
        """.trimIndent())
        api.script(GlmCall.MODEL_USAGE, """{"code":200,"data":{"totalUsage":{"totalModelCallCount":999,
            "modelSummaryList":[{"modelName":"Large","totalTokens":60000},{"modelName":"Small","totalTokens":120000}]}}}""")
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("按模型").performScrollTo().assertExists()
        compose.onNodeWithText("Large").assertExists()
        val largeY = compose.onNodeWithText("Large").fetchSemanticsNode().positionInRoot.y
        compose.onNodeWithText("Small").assertExists()
        val smallY = compose.onNodeWithText("Small").fetchSemanticsNode().positionInRoot.y
        assertThat(smallY).isGreaterThan(largeY)
        compose.onNodeWithText("75%").assertExists()
        compose.onNodeWithText("25%").assertExists()
        compose.onNodeWithText("6 万 Token").assertExists()
        compose.onNodeWithText("300 积分").assertExists()
        compose.onAllNodesWithText("调用次数暂无").assertCountEquals(2)
        compose.onNodeWithText("999").assertExists()

        compose.onNodeWithText("Token").performScrollTo().performClick()
        compose.onNodeWithText("67%").assertExists()
        compose.onNodeWithText("33%").assertExists()
        val smallAfterSwitch = compose.onNodeWithText("Small").fetchSemanticsNode().positionInRoot.y
        val largeAfterSwitch = compose.onNodeWithText("Large").fetchSemanticsNode().positionInRoot.y
        assertThat(smallAfterSwitch).isLessThan(largeAfterSwitch)
    }
}
