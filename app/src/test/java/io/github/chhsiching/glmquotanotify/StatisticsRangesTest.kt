package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsNotEnabled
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatisticsRangesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `seven days shows its figures and compares the preceding seven days`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        api.script(GlmCall.USAGE_DETAIL_DAYS, detail(28200, 62))
        api.script(GlmCall.USAGE_DETAIL_DAYS, detail(30000, 60))
        api.script(GlmCall.MODEL_USAGE, modelUsage(1400000, 2110))
        api.script(GlmCall.MODEL_USAGE, modelUsage(1000000, 2000))

        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("140 万").assertExists()
        compose.onNodeWithText("28,200").assertExists()
        compose.onNodeWithText("2,110").assertExists()
        compose.onNodeWithText("62%").assertExists()
        compose.onNodeWithText("较前 7 天 +40%").assertExists()
        compose.onNodeWithText("较前 7 天 −6%").assertExists()
        compose.onNodeWithText("较前 7 天 +2 个百分点").assertExists()
        val requests = api.requests.filter { it.call == GlmCall.USAGE_DETAIL_DAYS }
        assertThat(requests.map { it.query["startTime"] }).containsExactly(
            "2026-11-20 00:00:00", "2026-11-13 00:00:00",
        ).inOrder()
        assertThat(requests.map { it.query["endTime"] }).containsExactly(
            "2026-11-26 16:20:07", "2026-11-19 23:59:59",
        ).inOrder()
    }

    @Test
    fun `thirty days steps to the preceding month and never requests more than thirty days`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        listOf(4000, 2000, 2000, 1000).forEach { api.script(GlmCall.USAGE_DETAIL_DAYS, detail(it, 50)) }
        listOf(400000, 200000, 200000, 100000).forEach { api.script(GlmCall.MODEL_USAGE, modelUsage(it, 100)) }

        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 30 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("4,000").assertExists()
        compose.onNodeWithContentDescription("前 30 天").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2,000").assertExists()
        compose.onNodeWithText("9 月 28 日至10 月 27 日").assertExists()
        compose.onNodeWithContentDescription("前 30 天").assertIsNotEnabled()
        val ranges = api.requests.filter { it.call == GlmCall.USAGE_DETAIL_DAYS }
        assertThat(ranges.map { it.query["startTime"] }).containsExactly(
            "2026-10-28 00:00:00", "2026-09-28 00:00:00",
            "2026-09-28 00:00:00", "2026-08-29 00:00:00",
        ).inOrder()
        assertThat(ranges.map { it.query["endTime"] }).containsExactly(
            "2026-11-26 16:20:07", "2026-10-27 23:59:59",
            "2026-10-27 23:59:59", "2026-09-27 23:59:59",
        ).inOrder()
        val fmt = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        api.requests.filter { it.call == GlmCall.MODEL_USAGE || it.call == GlmCall.USAGE_DETAIL_DAYS }.forEach {
            val start = java.time.LocalDateTime.parse(it.query.getValue("startTime"), fmt)
            val end = java.time.LocalDateTime.parse(it.query.getValue("endTime"), fmt)
            assertThat(java.time.Duration.between(start, end)).isAtMost(java.time.Duration.ofDays(30))
        }
        compose.onNodeWithContentDescription("后 30 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("9 月 28 日至10 月 27 日").assertDoesNotExist()
    }

    @Test
    fun `the seven day trend reads the selected day's values`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        api.script(GlmCall.USAGE_DETAIL_DAYS, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":300}},
            "modelUsage":{"xTime":["2026-11-20","2026-11-26"],"modelDataList":[
            {"modelName":"GLM-5.4","totalCreditsUsage":[100,20],"totalTokensUsage":[1000,200]},
            {"modelName":"GLM-5.3","totalCreditsUsage":[140,40],"totalTokensUsage":[2000,400]}]}}}
        """.trimIndent())
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("周五，240 积分").performScrollTo().performClick()
        compose.onNodeWithText("100").assertExists()
        compose.onNodeWithText("140").assertExists()
        compose.onNodeWithText("Token").performClick()
        compose.onNodeWithContentDescription("周五，3,000 Token").assertExists()
    }

    @Test
    fun `an unavailable trend still lets the owner step to another week`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        api.failAlways(GlmCall.USAGE_DETAIL_DAYS, GlmError.Network("offline"))
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("前 7 天").performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(api.requests.filter { it.call == GlmCall.USAGE_DETAIL_DAYS }.map { it.query["startTime"] })
            .contains("2026-11-13 00:00:00")
    }

    @Test
    fun `the shared scenario reproduces the prototype ranges and earlier week`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_ranges"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("4.41 亿").assertExists()
        compose.onNodeWithText("89,400").assertExists()
        compose.onNodeWithText("6,628").assertExists()
        compose.onNodeWithContentDescription("前 7 天").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("53,320").assertExists()
        compose.onNodeWithText("11 月 13 日至11 月 19 日").assertExists()
        compose.onNodeWithText("近 30 天").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("12.45 亿").assertExists()
        compose.onNodeWithText("265,520").assertExists()
        compose.onNodeWithText("19,660").assertExists()
    }

    @Test
    fun `the today row opens today while the statistics icon keeps the selected range`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics_ranges"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.onNodeWithContentDescription("前 7 天").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("返回").performScrollTo().performClick()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("53,320").assertExists()
        compose.onNodeWithContentDescription("返回").performScrollTo().performClick()
        compose.onNodeWithContentDescription("今日用量，打开用量统计").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("较昨日同时段 −70%").assertExists()
        compose.onNodeWithText("53,320").assertDoesNotExist()
    }

    private fun detail(credits: Int, hitRate: Int) = """
        {"code":200,"data":{"summary":{"totalCredits":{"value":$credits},
        "cacheHitRate":{"value":$hitRate}},"modelUsage":{"xTime":["2026-11-26"],
        "modelDataList":[]}}}
    """.trimIndent()

    private fun modelUsage(tokens: Int, calls: Int) = """
        {"code":200,"data":{"totalUsage":{"totalTokensUsage":$tokens,
        "totalModelCallCount":$calls}}}
    """.trimIndent()
}