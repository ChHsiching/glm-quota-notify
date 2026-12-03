package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.plan.PlanAction
import io.github.chhsiching.glmquotanotify.plan.PlanTrigger
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import java.time.Duration
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.ui.SettingsSection
import io.github.chhsiching.glmquotanotify.store.Account
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowToast

@RunWith(AndroidJUnit4::class)
class AutomaticResetUiTest {
    @get:Rule val compose = createComposeRule()
    private val worker = SupervisorJob()
    private val automaticScope = CoroutineScope(worker + Dispatchers.Default)

    @After fun stopExecutor() = runBlocking { worker.cancelAndJoin() }

    @Test
    fun `automatic reset is off on first use`() {
        val scenario = ScenarioReader.readResource("auto-screen-settings")
        val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, "automatic-off-fake")), automaticScope = automaticScope)
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlanScene != null }
        assertThat(model!!.resetPlan?.winner).isNotNull()
        compose.runOnIdle {
            model!!.openSettingsPage()
            model!!.selectSettingsSection(SettingsSection.RESETS)
        }
        compose.onNodeWithContentDescription("自动重置").assertIsOff()
    }
    @Test
    fun `enabling an immediate plan sends its Reset once`() {
        val scenario = ScenarioReader.readResource("plan-weekout")
        val key = "automatic-now-fake"
        val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = automaticScope)
        val api = graph.apiFor(key) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.action == PlanAction.USE_NOW }
        compose.runOnIdle { model!!.chooseAutomaticReset(true) }
        compose.waitUntil(5000) { api.requests.any { it.call == GlmCall.RESET_USE } }
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `automatic completion shows its line and a single shade alert`() {
        val scenario = ScenarioReader.readResource("plan-weekout")
        val key = "automatic-completion-fake"
        val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = automaticScope)
        val api = graph.apiFor(key) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.action == PlanAction.USE_NOW }
        api.script(GlmCall.RESETS, scenario.account.payloads.getValue(GlmCall.RESETS).toString())
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        val refreshed = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"currentValue\":60000", "\"currentValue\":0")
            .replace("\"remaining\":0", "\"remaining\":60000")
        api.script(GlmCall.ALLOWANCES, refreshed)
        compose.runOnIdle { model!!.chooseAutomaticReset(true) }
        compose.waitUntil(8000) { notifier.recorded.any { it.title == "每周额度已自动重置" } }
        val automatic = notifier.recorded.single { it.title == "每周额度已自动重置" }
        assertThat(automatic.channel).isEqualTo("notices")
        assertThat(automatic.text).isEqualTo("消耗 1 次重置额度")
        compose.onNodeWithText("刚才已自动重置每周额度").assertExists()
        assertThat(notifier.recorded.none { it.title == "每周额度已重置" }).isTrue()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(599))
        compose.mainClock.advanceTimeBy(1100)
        compose.onNodeWithText("已自动重置每周额度", substring = true).assertExists()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(1))
        compose.mainClock.advanceTimeBy(1100)
        compose.onNodeWithText("已自动重置每周额度", substring = true).assertDoesNotExist()
    }

    @Test
    fun `adopting a later plan names its scheduled moment`() {
        val scenario = ScenarioReader.readResource("plan-resetq")
        val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, "automatic-adopt-fake")), automaticScope = automaticScope)
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.action == PlanAction.USE_LATER }
        compose.onNodeWithText("开启自动重置").performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(5000) { model?.automaticResetEnabled == true }
        compose.waitForIdle()
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo("21:28 用完后自动重置")
    }

    @Test
    fun `an already due expiry is not presented as a later plan`() {
        val scenario = ScenarioReader.readResource("auto-expiry")
        val key = "automatic-due-expiry-fake"
        val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = automaticScope)
        val api = graph.apiFor(key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.trigger == PlanTrigger.BEFORE_EXPIRY }
        compose.onNodeWithText("开启自动重置").assertExists()
        clock.advance(Duration.ofMinutes(5))
        val allowance = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":1080", "\"remaining\":930")
            .replace("\"remaining\":28200", "\"remaining\":28050")
        api.script(GlmCall.ALLOWANCES, allowance)
        compose.runOnIdle { model!!.refresh() }
        compose.waitUntil(5000) { model?.refreshedAt == clock.now() }
        compose.waitForIdle()
        assertThat(model!!.resetPlan?.trigger).isEqualTo(PlanTrigger.BEFORE_EXPIRY)
        assertThat(model!!.resetPlan!!.at).isAtMost(clock.now().toEpochMilli().toDouble())
        compose.onNodeWithText("开启自动重置").assertDoesNotExist()
    }

    @Test
    fun `an expiry due now posts the automatic completion notice`() {
        val scenario = ScenarioReader.readResource("alert-autoreset")
        val key = "automatic-expiry-completion-fake"
        val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = automaticScope)
        val api = graph.apiFor(key) as FakeGlmApi
        val list = scenario.account.payloads.getValue(GlmCall.RESETS).toString()
        val allowance = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        api.script(GlmCall.RESETS, list)
        api.script(GlmCall.RESETS, list)
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        api.script(GlmCall.ALLOWANCES, allowance)
        api.script(GlmCall.ALLOWANCES, allowance.replace("\"remaining\":1080", "\"remaining\":12000")
            .replace("\"currentValue\":10920", "\"currentValue\":0")
            .replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":null"))
        runBlocking { graph.store.saveAutomaticResetEnabled(graph.store.accounts().single(), true) }
        compose.setContent { App(graph, darkTheme = false) }
        val notifier = graph.notifier as RecordingNotifier
        compose.waitUntil(8000) { notifier.recorded.any { it.title == "5 小时额度已自动重置" } }
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        assertThat(notifier.recorded.single { it.title == "5 小时额度已自动重置" }.channel).isEqualTo("notices")
    }

}
