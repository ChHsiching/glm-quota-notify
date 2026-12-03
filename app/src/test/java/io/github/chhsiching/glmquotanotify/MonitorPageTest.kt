package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration

/**
 * The monitor page at the prototype's `state=normal` and `state=badkey`
 * (ticket #4), driven through the seam: the fake answers the quota call, the
 * fixed clock pins the time of the last refresh, and the screen is asserted
 * at what the owner reads — the state word, the plan pill, the two tiles with
 * the percentage left and the reset time, the week's left-over windows, the
 * Peak Hours row — plus the request record the fake kept.
 */
@RunWith(AndroidJUnit4::class)
class MonitorPageTest {

    @get:Rule
    val compose = createComposeRule()

    private val scenario = ScenarioReader.readResource("normal")

    private fun setContent(graph: GqnGraph) {
        compose.setContent {
            WithFontScale(1f) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun WithFontScale(fontScale: Float, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale), content = content)
    }

    private fun text(value: String) = compose.onNodeWithText(value)

    private fun fakeOf(graph: GqnGraph): FakeGlmApi = graph.apiFor("fake-key") as FakeGlmApi

    @Test
    fun `the monitor at state=normal shows the head, the two tiles and the peak row`() {
        val graph = GqnGraph.fake(scenario)
        setContent(graph)

        // the head: the state word, the plan pill from the payload's level,
        // the statistics and the settings at its right
        text("余量充足").assertIsDisplayed()
        text("Pro").assertIsDisplayed()
        compose.onNodeWithContentDescription("用量统计").assertIsDisplayed()
        compose.onNodeWithContentDescription("设置").assertIsDisplayed()
        // the line of the last refresh: the clock time in the display zone
        text("16:20:07 更新").assertIsDisplayed()
        compose.onNodeWithContentDescription("刷新额度").assertIsDisplayed()

        // a tile per allowance: title, credits, percentage left, reset time
        text("5 小时剩余").assertIsDisplayed()
        text("12,000 积分").assertIsDisplayed()
        text("62%").assertIsDisplayed()
        text("17:42 重置").assertIsDisplayed()
        text("每周剩余").assertIsDisplayed()
        text("60,000 积分").assertIsDisplayed()
        text("47%").assertIsDisplayed()
        text("周一 21:35 重置").assertIsDisplayed()
        // the week's left-over whole windows under its tile
        text("还可用 2 个 5 小时窗口").assertIsDisplayed()

        // the row of facts about Peak Hours, the time to its end from the clock
        text("高峰时段").performScrollTo().assertIsDisplayed()
        text("按标准积分消耗，18:00 结束").assertIsDisplayed()

        // what left the phone: one quota call with the account's key, bare
        val fake = fakeOf(graph)
        val quotaRequests = fake.requests.filter { it.call == GlmCall.ALLOWANCES }
        assertThat(quotaRequests).hasSize(1)
        assertThat(quotaRequests[0].method).isEqualTo("GET")
        assertThat(quotaRequests[0].path).isEqualTo("/api/monitor/usage/quota/limit")
        assertThat(quotaRequests[0].headers["Authorization"]).isEqualTo("fake-key")
    }

    @Test
    fun `a window without a reset time shows no time and says how it starts`() {
        val graph = GqnGraph.fake(scenario)
        fakeOf(graph).script(
            GlmCall.ALLOWANCES,
            """
            {"code":200,"msg":"操作成功","success":true,"data":{"level":"pro","limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":0,"remaining":12000,"percentage":0},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
            ]}}
            """.trimIndent(),
        )
        setContent(graph)

        text("100%").assertIsDisplayed()
        text("首次请求后开始计时").assertIsDisplayed()
        compose.onNodeWithText("17:42 重置").assertDoesNotExist()
        // the week's own reset time is still there
        text("周一 21:35 重置").assertIsDisplayed()
    }

    @Test
    fun `the percentage under one percent reads less than one percent`() {
        val graph = GqnGraph.fake(scenario)
        fakeOf(graph).script(
            GlmCall.ALLOWANCES,
            """
            {"code":200,"msg":"操作成功","success":true,"data":{"level":"pro","limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":11940,"remaining":60,"percentage":99,"nextResetTime":1795686120000},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
            ]}}
            """.trimIndent(),
        )
        setContent(graph)

        text("<1%").assertIsDisplayed()
    }

    @Test
    fun `the refresh action polls again and the time of the last refresh follows the clock`() {
        val graph = GqnGraph.fake(scenario)
        setContent(graph)
        text("16:20:07 更新").assertIsDisplayed()

        (graph.clock as FixedClock).advance(Duration.ofMinutes(2))
        compose.onNodeWithContentDescription("刷新额度").performClick()
        compose.waitForIdle()

        // what left the phone: a second quota request
        val quotaRequests = fakeOf(graph).requests.filter { it.call == GlmCall.ALLOWANCES }
        assertThat(quotaRequests).hasSize(2)
        // the line of the last refresh follows the fixed clock
        text("16:22:07 更新").assertIsDisplayed()
        // the data is still on screen
        text("62%").assertIsDisplayed()
    }

    @Test
    fun `a refused key shows the dead-key state and keeps the last data`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("badkey"))
        setContent(graph)
        // the open poll answered with the scenario's numbers
        text("余量充足").assertIsDisplayed()
        text("62%").assertIsDisplayed()

        // the key is refused from now on; the refresh action meets it
        fakeOf(graph).failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        compose.onNodeWithContentDescription("刷新额度").performClick()
        compose.waitForIdle()

        // the dead-key state: the banner, the state word, the server's sentence
        text("无法获取额度").assertIsDisplayed()
        text("Key 已失效").assertIsDisplayed()
        text("令牌已过期或验证不正确").assertIsDisplayed()
        text("打开设置").assertIsDisplayed()
        // the last data and its time stay on screen (the stale state is ticket #5's)
        text("62%").assertIsDisplayed()
        text("17:42 重置").assertIsDisplayed()
        text("16:20:07 更新").assertIsDisplayed()
    }

    @Test
    fun `offline first open shows no invented refresh time`() {
        val graph = GqnGraph.fake(scenario)
        val api = fakeOf(graph)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        lateinit var model: io.github.chhsiching.glmquotanotify.ui.AppModel
        compose.setContent { WithFontScale(1f) { App(graph, darkTheme = false, onModel = { model = it }) } }
        compose.waitForIdle()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(2))
        model.refresh()
        compose.waitForIdle()

        text("数据已过期").assertIsDisplayed()
        text("无法更新额度").assertIsDisplayed()
        text("网络连接失败").assertIsDisplayed()
        text("16:22:07 更新").assertDoesNotExist()
    }

    @Test
    fun `stale data shows the last reading and retry fetches again`() {
        val graph = GqnGraph.fake(scenario)
        lateinit var model: io.github.chhsiching.glmquotanotify.ui.AppModel
        compose.setContent { WithFontScale(1f) { App(graph, darkTheme = false, onModel = { model = it }) } }
        compose.waitForIdle()
        val api = fakeOf(graph)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        (graph.clock as FixedClock).advance(Duration.ofMinutes(2))
        model.refresh()
        compose.waitForIdle()

        text("数据已过期").assertIsDisplayed()
        text("无法更新额度").assertIsDisplayed()
        text("网络连接失败").assertIsDisplayed()
        text("16:20:07 更新").assertIsDisplayed()
        text("62%").assertIsDisplayed()
        api.clearFailure(GlmCall.ALLOWANCES)
        text("重试").performClick()
        compose.waitForIdle()
        text("余量充足").assertIsDisplayed()
        text("数据已过期").assertDoesNotExist()
    }

    @Test
    fun `a low Five-Hour Window gives the corresponding state word`() {
        val graph = GqnGraph.fake(scenario)
        fakeOf(graph).script(GlmCall.ALLOWANCES,
            scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
                .replace("\"remaining\":7440", "\"remaining\":3360"))
        setContent(graph)

        text("5 小时余量紧张").assertIsDisplayed()
    }


    @Test
    fun `an exhausted Weekly Cycle takes precedence when both allowances are exhausted`() {
        val graph = GqnGraph.fake(scenario)
        fakeOf(graph).script(GlmCall.ALLOWANCES,
            scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
                .replace("\"remaining\":7440", "\"remaining\":0")
                .replace("\"remaining\":28200", "\"remaining\":0"))
        setContent(graph)

        text("每周额度已用完").assertIsDisplayed()
    }


    @Test
    fun `a measured pace is stated once under the tiles`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        clock.set(scenario.now.minusSeconds(600))
        fakeOf(graph).script(GlmCall.ALLOWANCES,
            scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
                .replace("\"remaining\":7440", "\"remaining\":7898.333333333333"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        setContent(graph)

        text("按当前速度，重置时剩 31%").assertIsDisplayed()
    }


    @Test
    fun `an observed quiet half hour explains the flat forecast`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        clock.set(scenario.now.minusSeconds(1800))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        setContent(graph)

        text("近 30 分钟无请求").assertIsDisplayed()
    }


    @Test
    fun `the pace line names the exhaustion time and the lead to refresh`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        clock.set(scenario.now.minusSeconds(600))
        fakeOf(graph).script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":1380"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        fakeOf(graph).script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":1080"))
        setContent(graph)

        text("按当前速度，预计 16:56 用完，比重置早 45 分钟").assertIsDisplayed()
    }


    @Test
    fun `the state follows an idle window then the more severe allowance`() {
        val graph = GqnGraph.fake(scenario)
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        fakeOf(graph).script(GlmCall.ALLOWANCES, body
            .replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":null"))
        setContent(graph)
        text("未开始计时").assertIsDisplayed()

        fakeOf(graph).script(GlmCall.ALLOWANCES, body
            .replace("\"remaining\":7440", "\"remaining\":3360")
            .replace("\"remaining\":28200", "\"remaining\":6000"))
        compose.onNodeWithContentDescription("刷新额度").performClick()
        compose.waitForIdle()
        text("每周余量紧张").assertIsDisplayed()
    }


    @Test
    fun `a fast pace warns before either allowance is low`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        clock.set(scenario.now.minusSeconds(600))
        fakeOf(graph).script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":10266.666666666666"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        fakeOf(graph).script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":6600"))
        setContent(graph)

        text("重置前将用完").assertIsDisplayed()
        text("按当前速度，预计 16:38 用完，比重置早 1 小时 3 分钟").assertIsDisplayed()
    }


    @Test
    fun `a refresh that has passed without a new Sample waits for confirmation`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        clock.set(scenario.now.minusSeconds(60))
        fakeOf(graph).script(GlmCall.ALLOWANCES,
            scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
                .replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":1795681177000"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        fakeOf(graph).failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        setContent(graph)

        text("正在确认额度").assertIsDisplayed()
        text("正在更新额度").assertIsDisplayed()
        text("62%").assertIsDisplayed()
    }


    @Test
    fun `equal severity selects the allowance that will run out first`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        clock.set(scenario.now.minusSeconds(600))
        fakeOf(graph).script(GlmCall.ALLOWANCES, body
            .replace("\"remaining\":7440", "\"remaining\":1380")
            .replace("\"remaining\":28200", "\"remaining\":900"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        fakeOf(graph).script(GlmCall.ALLOWANCES, body
            .replace("\"remaining\":7440", "\"remaining\":1080")
            .replace("\"remaining\":28200", "\"remaining\":600"))
        setContent(graph)

        text("每周余量紧张").assertIsDisplayed()
        text("按当前速度，预计 16:40 用完").assertIsDisplayed()
    }


    @Test
    fun `the shared forecast scenario reproduces the measured pace`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-normal"))
        setContent(graph)

        text("62%").assertIsDisplayed()
        text("按当前速度，重置时剩 31%").assertIsDisplayed()
    }


    @Test
    fun `the state updates when server time crosses a refresh without a new poll`() {
        val graph = GqnGraph.fake(scenario)
        fakeOf(graph).script(GlmCall.ALLOWANCES,
            scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
                .replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":1795681237000"))
        setContent(graph)
        text("余量充足").assertIsDisplayed()

        (graph.clock as FixedClock).advance(Duration.ofSeconds(31))
        compose.mainClock.advanceTimeBy(1_100)
        compose.waitForIdle()
        text("正在确认额度").assertIsDisplayed()
    }


    @Test
    fun `a separately threatened week shows its exhaustion in the weekly tile`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-pace"))
        setContent(graph)

        text("17:37 用完").assertIsDisplayed()
        text("还可用 2 个 5 小时窗口").assertDoesNotExist()
        text("按当前速度，预计 16:38 用完，比重置早 1 小时 3 分钟").assertIsDisplayed()
    }


    @Test
    fun `a historical pace is identified when recent activity is unknown`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        clock.set(scenario.now.minusSeconds(7200))
        fakeOf(graph).script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":8040"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now.minusSeconds(5400))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        setContent(graph)

        text("按近期速度，重置时剩 48%").assertIsDisplayed()
    }


    @Test
    fun `an idle window does not display a quiet pace line`() {
        val idle = ScenarioReader.readResource("forecast-idle")
        val graph = GqnGraph.fake(idle)
        val clock = graph.clock as FixedClock
        clock.set(idle.now.minusSeconds(1800))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(idle.now)
        setContent(graph)

        text("未开始计时").assertIsDisplayed()
        text("近 30 分钟无请求").assertDoesNotExist()
    }


    @Test
    fun `a percentage-only allowance still identifies a critical window`() {
        val graph = GqnGraph.fake(scenario)
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"usage\":12000,", "")
            .replace("\"currentValue\":4560,", "")
            .replace("\"remaining\":7440,", "")
            .replace("\"percentage\":38", "\"percentage\":85")
        fakeOf(graph).script(GlmCall.ALLOWANCES, body)
        setContent(graph)

        text("15%").assertIsDisplayed()
        text("5 小时余量紧张").assertIsDisplayed()
    }


    @Test
    fun `a separately threatened week uses the historical pace when recent coverage is unknown`() {
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        clock.set(scenario.now.minusSeconds(7200))
        fakeOf(graph).script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":11107"))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now.minusSeconds(6600))
        kotlinx.coroutines.runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        clock.set(scenario.now)
        setContent(graph)

        text("17:37 用完").assertIsDisplayed()
    }

}
