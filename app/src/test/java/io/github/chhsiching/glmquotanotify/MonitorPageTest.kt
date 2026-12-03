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
        text("高峰时段").assertIsDisplayed()
        text("按标准积分消耗，18:00 结束").assertIsDisplayed()

        // what left the phone: one quota call with the account's key, bare
        val fake = fakeOf(graph)
        assertThat(fake.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        assertThat(fake.requests[0].call).isEqualTo(GlmCall.ALLOWANCES)
        assertThat(fake.requests[0].method).isEqualTo("GET")
        assertThat(fake.requests[0].path).isEqualTo("/api/monitor/usage/quota/limit")
        assertThat(fake.requests[0].headers["Authorization"]).isEqualTo("fake-key")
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
        assertThat(fakeOf(graph).requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(fakeOf(graph).requests.filter { it.call == GlmCall.ALLOWANCES }[1].call).isEqualTo(GlmCall.ALLOWANCES)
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

}
