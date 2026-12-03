package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import java.time.Duration
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedResetObservations
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.ui.App
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerScaleUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `ledger scales every known component when observed opportunities exceed the grant`() {
        val scenario = ScenarioReader.readResource("records-expired")
        val graph = GqnGraph.fake(scenario)
        runBlocking {
            val account = graph.store.accounts().single()
            scenario.seedSamples(graph.store, account)
            scenario.seedResetObservations(graph, account)
        }
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("近 12 周").performScrollTo().performClick()

        compose.onNodeWithText("102,500").assertExists()
        compose.onNodeWithText("利用率 89%").assertExists()
        compose.onNodeWithText("86%").assertExists()
        compose.onNodeWithContentDescription("已使用 639,300 积分，浪费 102,500 积分，图表上限 741,800 积分").assertExists()
    }
    @Test
    fun `an unfinished cycle keeps its grant as the chart scale`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("浪费的积分").performScrollTo()
        compose.onNodeWithText("9,760").assertExists()
        compose.onNodeWithContentDescription("已使用 31,800 积分，浪费 9,760 积分，图表上限 60,000 积分").assertExists()
    }

    @Test
    fun `an unknown expiry does not present a complete waste chart`() {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        runBlocking {
            val account = graph.store.accounts().single()
            scenario.seedSamples(graph.store, account)
            val api = graph.apiFor(account.key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":44,"grantType":"GLOBAL","expireTime":"2026-11-26 16:21:07","available":true}],"weekResets":[]}}""")
            graph.poller.poll(account)
            clock.advance(Duration.ofMinutes(1))
            api.failNext(GlmCall.RESETS, GlmError.Throttled(null))
            api.failNext(GlmCall.ALLOWANCES, GlmError.Network("offline"))
            graph.poller.poll(account)
            clock.advance(Duration.ofMinutes(1))
            api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
            api.failNext(GlmCall.ALLOWANCES, GlmError.Network("offline"))
            graph.poller.poll(account)
        }
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("用量统计").performClick()
        compose.onNodeWithText("记录").performClick()
        compose.waitUntil(10000) { compose.onAllNodesWithText("今天 12:42 至 17:42").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("浪费的积分").performScrollTo()
        compose.onNodeWithText("重置额度过期未用").assertExists()
        compose.onNodeWithContentDescription("已使用 31,800 积分，浪费 暂无").assertExists()
    }
}