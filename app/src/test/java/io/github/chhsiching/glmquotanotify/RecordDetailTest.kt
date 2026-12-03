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
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import java.time.Duration
import org.junit.Assert.assertTrue
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecordDetailTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a window opens from its row and returns to the records list`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.onNodeWithText("5 小时窗口").assertExists()
        compose.onNodeWithText("4,560 积分，进行中").assertExists()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("窗口记录").assertExists()
        compose.onNodeWithText("今天 12:42 至 17:42").assertExists()
    }

    @Test
    fun `the active window requests its own hours and shows only its returned usage`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        api.script(GlmCall.USAGE_DETAIL_TODAY, """{
            "code":200,"data":{"summary":{"cacheHitRate":{"value":62}},"modelUsage":{
              "xTime":["12:00","13:00","14:00","15:00","16:00"],
              "modelDataList":[
                {"modelName":"GLM-5.4","totalTokens":21000,"totalTokensUsage":[1000,3000,4000,6000,7000],"totalCreditsUsage":[100,400,1000,1500,1560]},
                {"modelName":"GLM-5.3","totalTokens":8000,"totalTokensUsage":[500,500,1000,2000,4000]},
                {"modelName":"GLM-5.3-Flash","totalTokens":3000,"totalTokensUsage":[500,500,1000,0,1000]}
              ]}}}
        """)
        api.script(GlmCall.MODEL_USAGE, """{"code":200,"data":{"totalUsage":{"totalTokensUsage":32000,"totalModelCallCount":120}}}""")
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("3.2 万 Token，缓存命中 62%").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("120 次").assertExists()
        compose.onNodeWithText("2.1 万 Token").assertExists()
        compose.onNodeWithContentDescription("13:00，4,000 Token").assertExists()
        assertTrue(api.requests.any { it.call == GlmCall.USAGE_DETAIL_TODAY &&
            it.query["startTime"] == "2026-11-26 12:42:00" && it.query["endTime"] == "2026-11-26 16:20:07" })
        assertTrue(api.requests.any { it.call == GlmCall.MODEL_USAGE &&
            it.query["startTime"] == "2026-11-26 12:42:00" && it.query["endTime"] == "2026-11-26 16:20:07" })
    }


    @Test
    fun `a window opened from a cycle returns through the cycle to the same list`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("每周").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("本周").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("本周").performScrollTo().performClick()
        compose.onNodeWithText("每周周期").assertExists()
        compose.onNodeWithText("周期内的窗口").performScrollTo().assertExists()
        compose.onNodeWithText("今天 12:42 至 17:42").performScrollTo().performClick()
        compose.onNodeWithText("5 小时窗口").assertExists()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("每周周期").assertExists()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("周期记录").assertExists()
        compose.onNodeWithText("本周").assertExists()
    }


    @Test
    fun `a finished cycle shows its returned daily credits and recorded remainder`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("每周").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("8 月 31 日至9 月 7 日").fetchSemanticsNodes().isNotEmpty() }
        api.script(GlmCall.USAGE_DETAIL_DAYS, """{"code":200,"data":{"modelUsage":{
          "xTime":["2026-08-31","2026-09-01","2026-09-02","2026-09-03","2026-09-04","2026-09-05","2026-09-06"],
          "modelDataList":[{"modelName":"GLM-5.4","totalCreditsUsage":[200,9000,10000,8000,8000,10000,10000]}]}}}""")
        compose.onNodeWithText("8 月 31 日至9 月 7 日").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("周期结束剩余").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("4,800 积分").assertExists()
        compose.onNodeWithContentDescription("周二，9,000 积分").assertExists()
        assertTrue(api.requests.any { it.call == GlmCall.USAGE_DETAIL_DAYS &&
            it.query["startTime"] == "2026-08-31 21:35:00" && it.query["endTime"] == "2026-09-07 21:35:00" })
    }


    @Test
    fun `the active window shows its recorded curve and excludes hours outside it`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.onNodeWithContentDescription("5 小时剩余额度曲线").assertExists()
        compose.onNodeWithText("开始").assertExists()
        compose.onNodeWithText("今天 12:42").assertExists()
        compose.onNodeWithText("刷新").assertExists()
        compose.onNodeWithText("17:42").assertExists()
        compose.waitUntil(10000) { compose.onAllNodesWithText("按模型").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("00:00，0 Token").assertDoesNotExist()
    }


    @Test
    fun `a finished window shows credits and never requests its tokens`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("昨天 10:10 至 15:10").fetchSemanticsNodes().isNotEmpty() }
        val requestsBefore = api.requests.size
        compose.onNodeWithText("昨天 10:10 至 15:10").performClick()
        compose.onNodeWithText("重置时剩余").assertExists()
        compose.onNodeWithText("1,200 积分").assertExists()
        compose.onNodeWithText("Token").assertDoesNotExist()
        assertTrue(api.requests.drop(requestsBefore).none {
            it.call == GlmCall.USAGE_DETAIL_TODAY || it.call == GlmCall.MODEL_USAGE
        })
    }

    @Test
    fun `changing account discards the selected record and the previous account history`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        lateinit var appModel: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { appModel = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        api.delayNext(GlmCall.USAGE_DETAIL_TODAY, 1000)
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.onNodeWithText("5 小时窗口").assertExists()
        compose.runOnIdle {
            appModel.openAccountPage()
            appModel.editName("Other")
            appModel.pasteKey("fake-other-account-1234567890")
        }
        compose.waitUntil(10000) { appModel.form.verified }
        compose.runOnIdle { appModel.submitAccount() }
        compose.waitUntil(10000) { appModel.account?.name == "Other" }
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("5 小时窗口").assertDoesNotExist()
        compose.onNodeWithText("记录").performClick()
        compose.onNodeWithText("昨天 10:10 至 15:10").assertDoesNotExist()
    }


    @Test
    fun `the active window curve displays the current account forecast`() {
        val scenario = ScenarioReader.readResource("record_detail")
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("预计剩 31%").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("按当前速度").assertExists()
    }


    @Test
    fun `an open active window refreshes its bounded usage after a later poll`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        lateinit var appModel: AppModel
        compose.setContent { App(graph, darkTheme = false, onModel = { appModel = it }) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("按模型").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle {
            (graph.clock as FixedClock).advance(Duration.ofSeconds(61))
            appModel.refresh()
        }
        compose.waitUntil(10000) { api.requests.any { it.call == GlmCall.USAGE_DETAIL_TODAY &&
            it.query["startTime"] == "2026-11-26 12:42:00" && it.query["endTime"] == "2026-11-26 16:21:08" } }
    }


    @Test
    fun `missing hourly values do not become zero or an invented peak share`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = runBlocking { graph.store.accounts().single() }
        runBlocking { scenario.seedSamples(graph.store, account) }
        val api = graph.apiFor(account.key) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        api.script(GlmCall.USAGE_DETAIL_TODAY, """{"code":200,"data":{"modelUsage":{
          "xTime":["12:00","13:00","14:00","15:00","16:00"],
          "modelDataList":[{"modelName":"GLM-5.4","totalTokens":1300,
          "totalTokensUsage":[100,null,300,400,500],"totalCreditsUsage":[10,20,null,40,50]}]}}}""")
        api.script(GlmCall.MODEL_USAGE, """{"code":200,"data":{"totalUsage":{"totalTokensUsage":1300}}}""")
        compose.onNodeWithText("今天 12:42 至 17:42").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("按模型").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("14:00，300 Token").assertExists()
        compose.onNodeWithContentDescription("13:00，0 Token").assertDoesNotExist()
        compose.onNodeWithText("高峰时段").assertDoesNotExist()
    }

}
