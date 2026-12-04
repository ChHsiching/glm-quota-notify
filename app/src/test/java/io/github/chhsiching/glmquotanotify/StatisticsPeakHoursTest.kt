package io.github.chhsiching.glmquotanotify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatisticsPeakHoursTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `weekend today is entirely off peak`() {
        val scenario = ScenarioReader.readResource("statistics_breakdown")
            .copy(now = Instant.parse("2026-11-28T08:20:07Z"))
        val graph = GqnGraph.fake(scenario)
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("周末全天为低峰时段").performScrollTo().assertExists()
        compose.onNodeWithText("高峰时段").assertDoesNotExist()
        compose.onNodeWithContentDescription("北京时间周一至周五 14 至 18 时为高峰").assertDoesNotExist()
        compose.onNodeWithText("低峰时段占 100% 的积分").assertExists()
    }

    @Test
    fun `statistics refreshes once after midnight without showing yesterday as today`() {
        val scenario = ScenarioReader.readResource("statistics_breakdown")
            .copy(now = Instant.parse("2026-11-27T15:59:50Z"))
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("4,560").assertExists()

        api.delayNext(GlmCall.USAGE_DETAIL_TODAY, 30_000)
        compose.runOnIdle { model.refresh() }
        compose.waitUntil(5_000) {
            api.requests.count { it.call == GlmCall.USAGE_DETAIL_TODAY && it.query["startTime"] == "2026-11-27 00:00:00" } >= 2
        }
        api.delayNext(GlmCall.USAGE_DETAIL_TODAY, 5_000)
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":1234}},
              "modelUsage":{"xTime":["00:00"],"modelDataList":[
                {"modelName":"Example","totalCredits":1234,"totalCreditsUsage":[1234]}]}}}
        """.trimIndent())
        api.script(GlmCall.MODEL_USAGE, """
            {"code":200,"data":{"totalUsage":{"totalTokensUsage":2000,"totalModelCallCount":3}}}
        """.trimIndent())
        compose.runOnIdle { (graph.clock as FixedClock).advance(Duration.ofSeconds(20)) }
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitUntil(5_000) {
            api.requests.any { it.call == GlmCall.USAGE_DETAIL_TODAY && it.query["startTime"] == "2026-11-28 00:00:00" }
        }

        compose.onNodeWithText("4,560").assertDoesNotExist()
        compose.onNodeWithText("周末全天为低峰时段").performScrollTo().assertExists()
        compose.onNodeWithText("暂无时段数据").assertExists()
        compose.onNodeWithContentDescription("北京时间周一至周五 14 至 18 时为高峰").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        compose.onAllNodesWithText("1,234")[0].performScrollTo().assertExists()
        compose.onNodeWithContentDescription("00:00，1,234 积分").assertExists()
        compose.onNodeWithText("低峰时段占 100% 的积分").assertExists()

        compose.mainClock.advanceTimeBy(30_000)
        compose.onAllNodesWithText("1,234")[0].assertExists()
        for (call in listOf(GlmCall.USAGE_DETAIL_TODAY, GlmCall.MODEL_USAGE)) {
            assertThat(api.requests.count { it.call == call && it.query["startTime"] == "2026-11-28 00:00:00" }).isEqualTo(1)
        }
    }
    @Test
    fun `a failed midnight refresh does not retry on every clock tick`() {
        val scenario = ScenarioReader.readResource("statistics_breakdown")
            .copy(now = Instant.parse("2026-11-27T15:59:50Z"))
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()

        api.failAlways(GlmCall.USAGE_DETAIL_TODAY, GlmError.Network("offline"))
        api.failAlways(GlmCall.MODEL_USAGE, GlmError.Network("offline"))
        compose.runOnIdle { (graph.clock as FixedClock).advance(Duration.ofSeconds(20)) }
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitUntil(5_000) {
            api.requests.any { it.call == GlmCall.MODEL_USAGE && it.query["startTime"] == "2026-11-28 00:00:00" }
        }
        compose.waitForIdle()
        compose.onNodeWithText("周末全天为低峰时段").performScrollTo().assertExists()
        compose.onNodeWithText("暂无时段数据").assertExists()
        compose.onNodeWithText("4,560").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(10_000)
        for (call in listOf(GlmCall.USAGE_DETAIL_TODAY, GlmCall.MODEL_USAGE)) {
            assertThat(api.requests.count { it.call == call && it.query["startTime"] == "2026-11-28 00:00:00" }).isEqualTo(1)
        }
    }
    @Test
    fun `an earlier account request cannot replace the selected account usage`() {
        val first = Account("First", "first-fake-key")
        val second = Account("Second", "second-fake-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_breakdown"), listOf(first, second))
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()

        firstApi.delayNext(GlmCall.USAGE_DETAIL_TODAY, 30_000)
        firstApi.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":7777}},
              "modelUsage":{"xTime":[],"modelDataList":[]}}}
        """.trimIndent())
        compose.runOnIdle { model.refresh() }
        compose.waitUntil(5_000) {
            firstApi.requests.count { it.call == GlmCall.USAGE_DETAIL_TODAY && it.query["startTime"] == "2026-11-26 00:00:00" } >= 2
        }
        secondApi.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":9876}},
              "modelUsage":{"xTime":[],"modelDataList":[]}}}
        """.trimIndent())
        compose.runOnIdle { model.selectAccount(second) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("9,876").assertExists()

        compose.mainClock.advanceTimeBy(30_000)
        compose.onNodeWithText("9,876").assertExists()
        compose.onNodeWithText("7,777").assertDoesNotExist()
    }
    @Test
    fun `multi day charts identify weekday peak hours while counting weekend credits off peak`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_breakdown"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("北京时间周一至周五 14 至 18 时高峰").performScrollTo().assertExists()
        compose.onNodeWithContentDescription("北京时间周一至周五 14 至 18 时为高峰").assertExists()
        compose.onNodeWithText("柱形含周末，周末全天低峰").assertExists()
        compose.onNodeWithText("低峰时段占 77% 的积分").assertExists()
        compose.onNodeWithContentDescription("14:00，8,769 积分").assertExists()

        compose.onNodeWithText("近 30 天").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("北京时间周一至周五 14 至 18 时高峰").performScrollTo().assertExists()
        compose.onNodeWithText("柱形含周末，周末全天低峰").assertExists()
        compose.onNodeWithText("低峰时段占 71% 的积分").assertExists()
        compose.onNodeWithContentDescription("14:00，24,052 积分").assertExists()
    }

    @Test
    fun `peak hour explanations fit a narrow screen at twice the text size`() {
        val scenario = ScenarioReader.readResource("statistics_breakdown")
            .copy(now = Instant.parse("2026-11-28T08:20:07Z"))
        val graph = GqnGraph.fake(scenario)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                Box(Modifier.width(320.dp)) { App(graph, darkTheme = false) }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        assertTextFits("周末全天为低峰时段")

        compose.onNodeWithText("近 7 天").performScrollTo().performClick()
        compose.waitForIdle()
        assertTextFits("北京时间周一至周五 14 至 18 时高峰")
        assertTextFits("柱形含周末，周末全天低峰")
    }

    private fun assertTextFits(text: String) {
        val node = compose.onNodeWithText(text).performScrollTo().fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val layout = layouts.single()
        val rootBounds = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertThat(node.boundsInRoot.top).isAtLeast(rootBounds.top)
        assertThat(node.boundsInRoot.bottom).isAtMost(rootBounds.bottom)
        assertThat(node.boundsInRoot.left).isAtLeast(0f)
        assertThat(node.boundsInRoot.right).isAtMost(320f)
        assertWithMessage("%s: size=%s constraints=%s lines=%s widthOverflow=%s heightOverflow=%s lastLineEnd=%s lastLineRight=%s",
            text, layout.size, layout.layoutInput.constraints, layout.lineCount, layout.didOverflowWidth,
            layout.didOverflowHeight, layout.getLineEnd(layout.lineCount - 1), layout.getLineRight(layout.lineCount - 1))
            .that(layout.hasVisualOverflow).isFalse()
        assertThat(layout.getLineEnd(layout.lineCount - 1)).isEqualTo(text.length)
    }
}
