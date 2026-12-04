package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetNotificationFallbackUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a later Reset notification explains the order and lets the owner inspect the list`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true},{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-10 23:59:59","available":true}],"weekResets":[]}}""")
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 2L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        var model: AppModel? = null
        compose.setContent { App(graph, onModel = { model = it }) }
        compose.waitUntil(10000) { model?.resetsInHand?.size == 2 }
        compose.runOnIdle { model!!.openNotification(AccountRoute(accountId(account), 1, target)) }
        compose.waitForIdle()

        compose.onNodeWithText("选中的重置额度").assertIsDisplayed()
        compose.onNodeWithText("5 小时额度重置，12 月 22 日 23:59 过期").assertIsDisplayed()
        compose.onNodeWithText("先使用更早到期的同类重置额度").assertIsDisplayed()
        compose.onNodeWithText("查看重置额度").performClick()
        compose.onNodeWithText("选中的额度").assertIsDisplayed()
        compose.onNodeWithText("暂不可用").assertIsNotEnabled()
        compose.onNodeWithText("重置").assertIsEnabled().performClick()
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()
        compose.onNodeWithText("消耗 1 次重置额度，12 月 10 日过期，重置后无法撤销").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `a missing notification target explains the change and opens the current list`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        var model: AppModel? = null
        compose.setContent { App(graph, onModel = { model = it }) }
        compose.waitUntil(10000) { model?.resetObservation?.trusted == true }
        compose.runOnIdle { model!!.openNotification(AccountRoute(accountId(account), 1, target)) }
        compose.waitForIdle()
        compose.onNodeWithText("重置额度已变化").assertIsDisplayed()
        compose.onNodeWithText("选中的重置额度已不可用").assertIsDisplayed()
        compose.onNodeWithText("查看重置额度").performClick()
        compose.onNodeWithText("暂无可用的重置额度").assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `same expiry alerts identify the target and disable only the nonpriority item`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true},{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}""")
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 2L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        var model: AppModel? = null
        compose.setContent { App(graph, onModel = { model = it }) }
        compose.waitUntil(10000) { model?.resetsInHand?.size == 2 }
        compose.runOnIdle { model!!.openNotification(AccountRoute(accountId(account), 1, target)) }
        compose.waitForIdle()
        compose.onNodeWithText("同类重置额度到期时间相同，先使用列表中优先的额度").assertIsDisplayed()
        compose.onNodeWithText("查看重置额度").performClick()
        compose.onNodeWithText("选中的额度").assertIsDisplayed()
        compose.onNodeWithContentDescription("5 小时额度重置，12 月 22 日 23:59 过期，暂不可用，先使用列表中优先的同类重置额度").assertIsNotEnabled()
        compose.onNodeWithContentDescription("5 小时额度重置，12 月 22 日 23:59 过期，重置").assertIsEnabled().performClick()
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `the list reports a notification target that expires while it is open`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-11-26 16:20:09","available":true},{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-11-26 16:20:11","available":true}],"weekResets":[]}}""")
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 2L, "GLOBAL", Instant.parse("2026-11-26T08:20:11Z"))
        var model: AppModel? = null
        compose.setContent { App(graph, onModel = { model = it }) }
        compose.waitUntil(10000) { model?.resetsInHand?.size == 2 }
        compose.runOnIdle { model!!.openNotification(AccountRoute(accountId(account), 1, target)) }
        compose.waitForIdle()
        compose.onNodeWithText("查看重置额度").performClick()
        compose.onNodeWithText("选中的额度").assertIsDisplayed()
        compose.runOnIdle {
            (graph.clock as FixedClock).advance(Duration.ofSeconds(5))
            model!!.refresh()
        }
        compose.waitUntil(10000) { model?.resetsInHand?.isEmpty() == true }
        compose.onNodeWithText("选中的重置额度已变化").assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

}
