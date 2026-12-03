package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatisticsActivityTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun twentyWeeksAndFactsComeFromTheActivitySeries() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val start = LocalDate.of(2025, 11, 27)
        val series = (0L until 365L).joinToString(",") { offset ->
            val date = start.plusDays(offset)
            val tokens = when (date.toString()) {
                "2026-07-09" -> 99_999_999
                "2026-08-01", "2026-08-02", "2026-08-03", "2026-08-04", "2026-08-05", "2026-08-06" -> 10_000
                "2026-11-23" -> 1_000
                "2026-11-24" -> 2_000
                "2026-11-25" -> 3_000
                "2026-11-26" -> 32_000
                else -> 0
            }
            val calls = if (date == LocalDate.of(2026, 11, 26)) 120 else if (tokens > 0) 1 else 0
            """{"date":"$date","totalTokens":$tokens,"modelCallCount":$calls,"mcpCalls":0}"""
        }
        api.script(GlmCall.ACTIVITY, """{"code":200,"data":{"summary":{"totalTokens":999999999,"currentStreakDays":99},"series":[$series]}}""")
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("活跃度").performScrollTo().assertExists()
        compose.onNodeWithText("9.8 万").assertExists()
        compose.onNodeWithText("3.2 万").assertExists()
        compose.onNodeWithText("4 天").assertExists()
        compose.onNodeWithText("6 天").assertExists()
        compose.onNodeWithText("11 月 26 日").assertExists()
        compose.onAllNodes(hasAnyAncestor(hasContentDescription("活跃度热力图")) and hasClickAction()).assertCountEquals(140)
        compose.onNodeWithContentDescription("11 月 26 日，3.2 万 Token").performScrollTo().performClick()
        compose.onNodeWithText("11 月 26 日 今天，3.2 万 Token，120 次调用").assertExists()
        compose.onNodeWithContentDescription("11 月 22 日，没有使用").performScrollTo().performClick()
        compose.onNodeWithText("11 月 22 日 周日，没有使用").assertExists()
        compose.onNodeWithContentDescription("11 月 22 日，没有使用").performScrollTo().performClick()
        compose.onNodeWithText("11 月 22 日 周日，没有使用").assertDoesNotExist()
        val request = api.requests.single { it.call == GlmCall.ACTIVITY }
        assertThat(request.query["startTime"]).isEqualTo("2025-11-27 00:00:00")
        assertThat(request.query["endTime"]).isEqualTo("2026-11-26 16:20:07")
    }

    @Test
    fun anObservedZeroPeriodShowsZeroRatherThanUnavailable() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val start = LocalDate.of(2026, 7, 10)
        val series = (0L until 140L).joinToString(",") { offset ->
            """{"date":"${start.plusDays(offset)}","totalTokens":0,"modelCallCount":0}"""
        }
        api.script(GlmCall.ACTIVITY, """{"code":200,"data":{"series":[$series]}}""")
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("活跃度").performScrollTo().assertExists()
        compose.onAllNodes(hasText("0") and hasAnyAncestor(hasContentDescription("活跃度统计"))).assertCountEquals(2)
        compose.onAllNodes(hasText("0 天") and hasAnyAncestor(hasContentDescription("活跃度统计"))).assertCountEquals(2)
    }

    @Test
    fun missingDaysAreNotPresentedAsNoUsage() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("活跃度").performScrollTo().assertExists()
        compose.onAllNodes(hasText("暂无") and hasAnyAncestor(hasContentDescription("活跃度统计"))).assertCountEquals(3)
        compose.onNodeWithText("11 天").assertExists()
        compose.onNodeWithContentDescription("7 月 10 日，暂无").performScrollTo().performClick()
        compose.onNodeWithText("7 月 10 日 周五，暂无").assertExists()
    }
}
