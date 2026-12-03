package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.store.Account
import kotlinx.coroutines.runBlocking
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StatisticsPageTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the statistics icon opens the usage page`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("统计").assertIsDisplayed()
        compose.onNodeWithText("趋势").assertIsDisplayed()
    }

    @Test
    fun `today figures compare with yesterday through the fake API`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.USAGE_DETAIL_TODAY, detail(4560, 62))
        api.script(GlmCall.USAGE_DETAIL_TODAY, detail(3040, 52))
        api.script(GlmCall.MODEL_USAGE, modelUsage(32000, 120))
        api.script(GlmCall.MODEL_USAGE, modelUsage(20000, 100))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()

        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("3.2 万").assertExists()
        compose.onNodeWithText("4,560").assertExists()
        compose.onNodeWithText("120").assertExists()
        compose.onNodeWithText("62%").assertExists()
        compose.onNodeWithText("较昨日同时段 +60%").assertExists()
        compose.onNodeWithText("较昨日同时段 +50%").assertExists()
        compose.onNodeWithText("较昨日同时段 +20%").assertExists()
        compose.onNodeWithText("较昨日同时段 +10 个百分点").assertExists()

        val detailRequests = api.requests.filter { it.call == GlmCall.USAGE_DETAIL_TODAY }
        assertThat(detailRequests.map { it.query["startTime"] }).containsExactly(
            "2026-11-26 00:00:00", "2026-11-25 00:00:00",
        ).inOrder()
        assertThat(detailRequests.map { it.query["endTime"] }).containsExactly(
            "2026-11-26 16:20:07", "2026-11-25 16:20:07",
        ).inOrder()
    }


    @Test
    fun `trend groups credits and tokens by model or token kind and reads the touched hour`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.USAGE_DETAIL_TODAY, """
            {"code":200,"data":{"summary":{"totalCredits":{"value":300},"cacheHitRate":{"value":50}},
             "modelUsage":{"xTime":["14:00","15:00"],"modelDataList":[
              {"modelName":"GLM-5.4","totalCreditsUsage":[100,20],"totalTokensUsage":[1000,200],
               "uncachedInputCreditsUsage":[30,5],"cachedInputCreditsUsage":[20,5],"outputCreditsUsage":[50,10],
               "uncachedInputTokensUsage":[400,50],"cachedInputTokensUsage":[300,50],"outputTokensUsage":[300,100]},
              {"modelName":"GLM-5.3","totalCreditsUsage":[140,40],"totalTokensUsage":[2000,400],
               "uncachedInputCreditsUsage":[20,10],"cachedInputCreditsUsage":[20,10],"outputCreditsUsage":[100,20],
               "uncachedInputTokensUsage":[600,100],"cachedInputTokensUsage":[400,100],"outputTokensUsage":[1000,200]}
             ]}}}
        """.trimIndent())
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("今天 14:00，240 积分").performScrollTo().performClick()
        compose.onAllNodesWithText("240 积分").assertCountEquals(2)
        compose.onNodeWithText("100").assertExists()
        compose.onNodeWithText("140").assertExists()
        compose.onNodeWithText("类型").performClick()
        compose.onAllNodesWithText("输入").assertCountEquals(2)
        compose.onAllNodesWithText("缓存命中").assertCountEquals(2)
        compose.onAllNodesWithText("输出").assertCountEquals(2)
        compose.onNodeWithText("150").assertExists()
        compose.onNodeWithText("Token").performClick()
        compose.onAllNodesWithText("3,000 Token").assertCountEquals(2)
        compose.onNodeWithText("1,000").assertExists()
        compose.onNodeWithText("700").assertExists()
        compose.onNodeWithText("1,300").assertExists()
        compose.onNodeWithText("模型").performClick()
        compose.onNodeWithText("1,000").assertExists()
        compose.onNodeWithText("2,000").assertExists()
    }


    @Test
    fun `the monitor shows today's cost and opens its statistics`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.MODEL_USAGE, modelUsage(32000, 120))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()

        compose.onNodeWithText("今日用量", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("4,560 积分", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("3.2 万 Token", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("120 次调用", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("今日用量，打开用量统计").performScrollTo().performClick()
        compose.onNodeWithText("统计").assertIsDisplayed()
    }


    @Test
    fun `statistics exposes the Pro plan-price value for today's credits`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        lateinit var screen: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { screen = it }) }
        compose.waitForIdle()

        val money = screen.dailyUsage?.planPriceMoney
        assertThat(money).isNotNull()
        assertThat(money!!).isWithin(0.0001).of(9.540533)
    }


    @Test
    fun `a second account's stored usage cannot change the current account's page`() = runBlocking {
        val first = Account("first", "first-fake-key")
        val second = Account("second", "second-fake-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        secondApi.script(GlmCall.USAGE_DETAIL_TODAY, detail(99999, 99))
        val own = (firstApi.usageDetailToday("a", "b") as GlmResult.Ok).value
        val other = (secondApi.usageDetailToday("a", "b") as GlmResult.Ok).value
        graph.store.saveDailyUsage(first, DailyUsage(own, null, null, null, PlanTier.PRO, java.time.LocalDate.of(2026, 11, 26)))
        graph.store.saveDailyUsage(second, DailyUsage(other, null, null, null, PlanTier.PRO, java.time.LocalDate.of(2026, 11, 26)))
        firstApi.failAlways(GlmCall.USAGE_DETAIL_TODAY, GlmError.Network("offline"))
        firstApi.failAlways(GlmCall.MODEL_USAGE, GlmError.Network("offline"))

        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("4,560 积分", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("99,999 积分", useUnmergedTree = true).assertDoesNotExist()
    }


    @Test
    fun `a failed prior period does not compare a fresh figure with an older cached cutoff`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.USAGE_DETAIL_TODAY, detail(4560, 62))
        api.script(GlmCall.USAGE_DETAIL_TODAY, detail(3040, 52))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()

        api.script(GlmCall.USAGE_DETAIL_TODAY, detail(8000, 80))
        api.script(GlmCall.USAGE_DETAIL_TODAY, "not a payload")
        compose.onNodeWithContentDescription("刷新额度").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("8,000").assertExists()
        compose.onNodeWithText("较昨日同时段 +163%").assertDoesNotExist()
    }

    @Test
    fun `opening statistics on a new day requests and shows the new day`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        api.script(GlmCall.USAGE_DETAIL_TODAY, detail(8888, 72))
        (graph.clock as FixedClock).advance(java.time.Duration.ofDays(1))

        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("8,888").assertExists()
        assertThat(api.requests.filter { it.call == GlmCall.USAGE_DETAIL_TODAY }.last().query["startTime"])
            .isEqualTo("2026-11-26 00:00:00")
    }

    @Test
    fun `the statistics tabs and range controls remain navigable`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("窗口记录").assertExists()
        compose.onNodeWithText("用量").performClick()
        compose.onNodeWithText("近 7 天").performClick()
        compose.onNodeWithText("Token 总数").assertExists()
        compose.onNode(hasText("今天") and hasClickAction()).performClick()
        compose.onNodeWithText("趋势").assertIsDisplayed()
    }


    @Test
    fun `the shared prototype scenario uses the prior day's same hours`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("1619 万").assertExists()
        compose.onNodeWithText("334").assertExists()
        compose.onNodeWithText("57%").assertExists()
        compose.onNodeWithText("较昨日同时段 −70%").assertExists()
        compose.onNodeWithText("较昨日同时段 −58%").assertExists()
        compose.onNodeWithText("较昨日同时段 −54%").assertExists()
        compose.onNodeWithText("较昨日同时段 −7 个百分点").assertExists()
    }


    @Test
    fun `chart labels remain readable at twice the text size`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("statistics"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                App(graph, darkTheme = false)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNode(hasText("67%") and hasAnyAncestor(hasContentDescription("用量趋势"))).performScrollTo()
        for (label in listOf("00", "09", "16", "67%")) {
            val layouts = mutableListOf<TextLayoutResult>()
            val action = compose.onNode(hasText(label) and hasAnyAncestor(hasContentDescription("用量趋势")))
                .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
            action.action!!.invoke(layouts)
            val layout = layouts.single()
            assertThat(layout.lineCount).isEqualTo(1)
            assertThat(layout.getLineEnd(0)).isEqualTo(label.length)
            // Robolectric uses stub glyph metrics; the emulator capture verifies real glyphs.
            assertThat(layout.layoutInput.constraints.maxWidth).isAtLeast(if (label == "67%") 64 else 48)
        }
    }

    private fun detail(credits: Int, hitRate: Int) = """
        {"code":200,"data":{"summary":{"totalCredits":{"value":$credits},
        "cacheHitRate":{"value":$hitRate}},"modelUsage":{"xTime":["16:00"],
        "modelDataList":[]}}}
    """.trimIndent()

    private fun modelUsage(tokens: Int, calls: Int) = """
        {"code":200,"data":{"totalUsage":{"totalTokensUsage":$tokens,
        "totalModelCallCount":$calls}}}
    """.trimIndent()
}
