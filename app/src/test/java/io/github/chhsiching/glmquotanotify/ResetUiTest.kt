package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a Reset action explains the gain and cost and cancel spends nothing`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()

        compose.onNodeWithText("2 次重置额度").assertIsDisplayed()
        compose.onNodeWithText("重置 5 小时额度").performScrollTo().performClick()
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()
        compose.onNodeWithText("可恢复 4,560 积分").assertIsDisplayed()
        compose.onNodeWithText("现在重置会丢掉 7,440 积分").assertIsDisplayed()
        compose.onNodeWithText("5 小时额度 1 小时 22 分钟后刷新").assertIsDisplayed()
        compose.onNodeWithText("首次请求后开始计时").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `full allowances do not offer a Reset`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"currentValue\":4560", "\"currentValue\":0")
            .replace("\"percentage\":38", "\"percentage\":0")
            .replace("\"remaining\":28200", "\"remaining\":60000")
            .replace("\"currentValue\":31800", "\"currentValue\":0")
            .replace("\"percentage\":53", "\"percentage\":0")
        api.script(GlmCall.ALLOWANCES, body)
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("重置 5 小时额度").assertDoesNotExist()
        compose.onNodeWithText("重置本周额度").assertDoesNotExist()
        compose.onNodeWithText("2 次重置额度").assertDoesNotExist()
    }

    @Test
    fun `a throttled list tells the owner it cannot be trusted`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failNext(GlmCall.RESETS, GlmError.Throttled(null))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("重置额度").assertIsDisplayed()
        compose.onNodeWithText("无法更新额度").assertIsDisplayed()
        compose.onNodeWithText("重置 5 小时额度").assertDoesNotExist()
    }

    @Test
    fun `confirming the on-page action sends one Reset request`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("重置 5 小时额度").performScrollTo().performClick()
        compose.onNodeWithText("重置").performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `confirmation shows the weekly cap on a Five-Hour Reset`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":28200", "\"remaining\":10000")
            .replace("\"currentValue\":31800", "\"currentValue\":50000")
            .replace("\"percentage\":53", "\"percentage\":83")
        api.script(GlmCall.ALLOWANCES, body)
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("重置 5 小时额度").performScrollTo().performClick()
        compose.onNodeWithText("可恢复 2,560 积分").assertIsDisplayed()
        compose.onNodeWithText("10,000 积分").assertIsDisplayed()
        compose.onNodeWithText("受每周额度限制，最多可用 10,000 积分").assertIsDisplayed()
    }


    @Test
    fun `weekly Reset explains the window refill even when the week is empty`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":28200", "\"remaining\":0")
            .replace("\"currentValue\":31800", "\"currentValue\":60000")
            .replace("\"percentage\":53", "\"percentage\":100")
        api.script(GlmCall.ALLOWANCES, body)
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("重置本周额度").performScrollTo().performClick()
        compose.onNodeWithText("5 小时额度同时重置").assertIsDisplayed()
    }

}
