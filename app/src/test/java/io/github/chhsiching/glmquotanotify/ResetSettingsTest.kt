package io.github.chhsiching.glmquotanotify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import java.time.Duration
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.ScenarioEvent
import io.github.chhsiching.glmquotanotify.seam.seedResetAttempt
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.ui.SettingsSection
import io.github.chhsiching.glmquotanotify.ui.ResetPlanLegend
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the Reset settings show the current allowances and the recommended plan`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithText("额度规划").assertIsDisplayed()
        compose.onNodeWithText("0%，17:20 重置").assertIsDisplayed()
        compose.onNodeWithText("87%，周一 21:35 重置").assertIsDisplayed()
        compose.onNodeWithText("推荐").assertIsDisplayed()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsDisplayed().assertIsOff()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `the settings chart compares two ranked Reset ways`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithContentDescription("两种用法下的剩余额度", substring = true).assertIsDisplayed()
        compose.onNodeWithText("推荐").assertIsDisplayed()
        compose.onNodeWithText("等到 17:20 刷新，用完后重置").assertIsDisplayed()
    }
    @Test
    fun `the settings comparison names a Weekly Reset`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-weekout"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        compose.waitForIdle()
        assertThat(model!!.resetPlan!!.kind).isEqualTo(ResetKind.WEEK)
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithContentDescription("两种用法下的剩余额度", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("现在重置本周额度").performScrollTo().assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `the Weekly plan sentence stays consistent when opening settings`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-out"))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        val sentence = "明天 11:31 用完后重置本周额度。28 分钟后可用，连续可用 4 天 4 小时"
        compose.onNodeWithText(sentence).assertIsDisplayed()
        val account = model!!.account
        val now = model!!.resetPlanScene!!.now
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithText(sentence).performScrollTo().assertIsDisplayed()
        assertThat(model!!.account).isEqualTo(account)
        assertThat(model!!.resetPlanScene!!.now).isEqualTo(now)
        assertThat(model!!.resetPlanScene!!.working).isTrue()
        compose.runOnIdle { model!!.selectSettingsSection(SettingsSection.ACCOUNTS) }
        assertThat(model!!.resetPlanScene!!.working).isFalse()
        compose.runOnIdle { model!!.selectSettingsSection(SettingsSection.RESETS) }
        assertThat(model!!.resetPlanScene!!.working).isTrue()
        compose.runOnIdle { model!!.close() }
        assertThat(model!!.resetPlanScene!!.working).isFalse()
    }

    @Test
    fun `stale data replaces the plan with a notice`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        (graph.clock as FixedClock).advance(Duration.ofMinutes(3))
        compose.mainClock.advanceTimeBy(1100)
        compose.waitUntil(5000) { model?.stale == true }
        compose.onNodeWithText("数据过期时不显示额度规划").assertIsDisplayed()
        compose.onNodeWithContentDescription("两种用法下的剩余额度", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsDisplayed().assertIsOff()
    }
    @Test
    fun `the automatic rule row opens Reset settings while the plan stays informational`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("等到 17:20 刷新，用完后重置。59 分钟后可用，连续可用 8 小时 56 分钟").assertHasNoClickAction()
        compose.onNodeWithText("自动重置").performScrollTo().performClick()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsDisplayed().assertIsOff()
        compose.onNodeWithText("额度规划").performScrollTo().assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `a kept Weekly Reset explains the Weekly Cycle even when the window is idle`() {
        val original = ScenarioReader.readResource("plan-resetq")
        val body = original.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"currentValue\":12000", "\"currentValue\":0")
            .replace("\"remaining\":0", "\"remaining\":12000")
            .replace("\"percentage\":100", "\"percentage\":0")
            .replace("\"nextResetTime\":1795684800000", "\"nextResetTime\":null")
            .replace("\"currentValue\":8000", "\"currentValue\":1")
            .replace("\"remaining\":52000", "\"remaining\":59999")
        val payload = ScenarioReader.json.parseToJsonElement(body).jsonObject
        val flat = ScenarioReader.json.parseToJsonElement("""{"windowRemaining":12000,"weeklyRemaining":59999}""").jsonObject
        val scenario = original.copy(account = original.account.copy(payloads = original.account.payloads + (GlmCall.ALLOWANCES to payload)),
            events = listOf(ScenarioEvent(-1800, flat), ScenarioEvent(-600, flat)))
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}]}}""")
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        compose.onNodeWithText("重置本周额度").performScrollTo().performClick()
        compose.onNodeWithText("等 周一 21:35 刷新，不使用重置额度").assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `with no Reset in hand only the automatic rule remains`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-no-reset"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetObservation?.trusted == true && model?.allowances != null }
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithText("额度规划").assertDoesNotExist()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsDisplayed().assertIsOff()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `an unresolved Reset shows a notice and never sends another request`() {
        val scenario = ScenarioReader.readResource("plan-in-flight")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        runBlocking { scenario.seedResetAttempt(graph.store, graph.store.accounts().single()) }
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetInFlight == true }
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithText("正在确认额度").assertIsDisplayed()
        compose.onNodeWithContentDescription("两种用法下的剩余额度", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("自动重置").performScrollTo().assertIsDisplayed().assertIsOff()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(3))
        compose.mainClock.advanceTimeBy(1100)
        compose.waitUntil(5000) { model?.stale == true }
        compose.onNodeWithText("正在确认额度").assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a fresh fake Sample changes the visible plan without reopening settings`() {
        val scenario = ScenarioReader.readResource("plan-resetq")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        compose.runOnIdle { model!!.openSettingsPage(); model!!.selectSettingsSection(SettingsSection.RESETS) }
        compose.onNodeWithText("0%，17:20 重置").assertIsDisplayed()
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"currentValue\":12000", "\"currentValue\":9000")
            .replace("\"remaining\":0", "\"remaining\":3000")
            .replace("\"percentage\":100", "\"percentage\":75")
        api.script(GlmCall.ALLOWANCES, body)
        compose.runOnIdle { model!!.refresh() }
        compose.waitUntil(5000) { model?.allowances?.fiveHour?.remaining == 3000.0 }
        compose.onNodeWithText("25%，17:20 重置").assertIsDisplayed()
        compose.onNodeWithContentDescription("两种用法下的剩余额度", substring = true).assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `the recommended label remains visible at twice the text size`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                GqnTheme(darkTheme = false) {
                    Box(Modifier.width(400.dp).testTag("narrow-screen")) {
                        ResetPlanLegend(listOf("Long recommendation ".repeat(50), "Alternative"))
                    }
                }
            }
        }
        val label = compose.onNodeWithText("推荐")
        label.assertIsDisplayed()
        val labelBounds = label.getUnclippedBoundsInRoot()
        val screenBounds = compose.onNodeWithTag("narrow-screen").getUnclippedBoundsInRoot()
        assertThat((labelBounds.right - labelBounds.left).value).isAtLeast(2f)
        assertThat(labelBounds.right.value).isAtMost(screenBounds.right.value)
    }
}
