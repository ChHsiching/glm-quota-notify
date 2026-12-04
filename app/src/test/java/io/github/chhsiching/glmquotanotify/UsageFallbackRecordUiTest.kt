package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UsageFallbackRecordUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `billing-only window data does not invent a model or usage total`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        api.script(GlmCall.USAGE_DETAIL_TODAY, """{"code":200,"data":{"modelUsage":{
          "xTime":["12:00","13:00","14:00","15:00","16:00"],"modelDataList":[
            {"modelCode":"cached_input","totalTokens":1200,"totalTokensUsage":[200,200,200,300,300],
             "totalCreditsUsage":[2,2,2,3,3]}]}}}""")
        api.script(GlmCall.MODEL_USAGE, """{"code":200,"data":{"totalUsage":{}}}""")
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.waitUntil(10000) { model.recordUsage?.detail != null }
        compose.waitForIdle()

        compose.onNodeWithText("5 小时窗口").assertExists()
        compose.onNodeWithText("按模型").assertDoesNotExist()
        compose.onNodeWithText("时段分布").assertDoesNotExist()
        compose.onNodeWithText("Token").assertDoesNotExist()
        compose.onNodeWithText("0 Token").assertDoesNotExist()
    }

    @Test
    fun `billing-only cycle data does not create a daily credit chart`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        lateinit var model: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("每周").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("8 月 31 日至9 月 7 日").fetchSemanticsNodes().isNotEmpty() }
        api.script(GlmCall.USAGE_DETAIL_DAYS, """{"code":200,"data":{"modelUsage":{
          "xTime":["2026-08-31","2026-09-01"],"modelDataList":[
            {"modelCode":"output","totalCreditsUsage":[200,300]}]}}}""")
        compose.onNodeWithText("8 月 31 日至9 月 7 日").performScrollTo().performClick()
        compose.waitUntil(10000) { model.recordUsage?.detail != null }
        compose.waitForIdle()

        compose.onNodeWithText("每周周期").assertExists()
        compose.onNodeWithContentDescription("每日消耗").assertDoesNotExist()
    }
}
