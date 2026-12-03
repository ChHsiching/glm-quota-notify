package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.plan.PlanReason
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import java.time.Duration
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetPlanUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the blocked worker sees an informational plan and the confirmation compares now`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        assertThat(model!!.resetPlanScene!!.pace).isWithin(0.01).of(5000.0)
        assertThat(model!!.resetPlanScene!!.tokensPerUnit).isNull()
        assertThat(model!!.resetPlanScene!!.resets).hasSize(2)
        compose.onNodeWithText("等到 17:20 刷新，用完后重置。59 分钟后可用，连续可用 8 小时 56 分钟")
            .assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("重置 5 小时额度").performScrollTo().performClick()
        compose.onNodeWithText("等到 17:20 刷新，用完后重置，连续可用 8 小时 56 分钟", substring = true).assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `switching accounts replaces the reset recommendation with that accounts observation`() {
        val scenario = ScenarioReader.readResource("plan-resetq")
        val first = Account(scenario.account.name, "first-plan-test-key")
        val second = Account("Second", "second-plan-test-key")
        val graph = GqnGraph.fake(scenario, listOf(first, second))
        (graph.apiFor(second.key) as FakeGlmApi).failAlways(GlmCall.RESETS, GlmError.Throttled(null))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlanScene != null }

        compose.runOnIdle { model!!.selectAccount(second) }
        compose.waitUntil(5000) { model?.account == second && model?.resetObservation?.error != null }
        compose.waitForIdle()
        assertThat(model!!.resetPlanScene).isNull()
        assertThat(model!!.resetPlan?.reason).isEqualTo(PlanReason.RESET_LIST_UNTRUSTED)

        compose.runOnIdle { model!!.selectAccount(first) }
        compose.waitUntil(5000) { model?.account == first && model?.resetPlanScene != null }
        assertThat(model!!.resetPlanScene!!.resets).hasSize(2)
    }

    @Test
    fun `removing the last account clears its reset plan`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlanScene != null }
        compose.runOnIdle {
            model!!.editAccount(model!!.account!!)
            model!!.askToRemoveAccount()
            model!!.confirmAccountRemoval()
        }
        compose.waitUntil(5000) { model?.account == null }
        assertThat(model!!.resetPlan).isNull()
        assertThat(model!!.resetPlanScene).isNull()
    }

    @Test
    fun `a weekly recommendation names its kind in the row and confirmation`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-out"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitForIdle()
        assertThat(model!!.resetPlan!!.kind).isEqualTo(ResetKind.WEEK)
        compose.onNodeWithText("明天 11:31 用完后重置本周额度。28 分钟后可用，连续可用 4 天 4 小时")
            .assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithText("重置 5 小时额度").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("重置本周额度").performScrollTo().performClick()
        compose.onNodeWithText("明天 11:31 用完后重置本周额度，连续可用 4 天 4 小时", substring = true).assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a failed Reset list is explicit and cannot produce a plan`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failNext(GlmCall.RESETS, GlmError.Throttled(null))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetObservation?.error != null }
        compose.waitForIdle()
        assertThat(model!!.resetPlan?.reason).isEqualTo(PlanReason.RESET_LIST_UNTRUSTED)
        compose.onNodeWithText("等到 17:20 刷新，用完后重置", substring = true).assertDoesNotExist()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a trusted empty Reset list remains empty even before a Burn Rate exists`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetObservation?.trusted == true && model?.allowances != null }
        compose.waitForIdle()
        assertThat(model!!.resetPlan?.reason).isEqualTo(PlanReason.NO_RESET)
    }

    @Test
    fun `an exhausted Weekly Cycle explains why the window cannot be used`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-weekout"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()
        compose.onNodeWithText("现在重置本周额度，连续可用 1 天").assertIsDisplayed()
        compose.onNodeWithText("受每周额度限制", substring = true).assertIsDisplayed()
        compose.onNodeWithText("当前不可用", substring = true).assertIsDisplayed()
        compose.onNodeWithText("按近 7 天各时段的用量").assertDoesNotExist()
    }

    @Test
    fun `an empty window with no refresh shows a notice and offers no Reset`() {
        val scenario = ScenarioReader.readResource("plan-resetq")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"nextResetTime\":1795684800000", "\"nextResetTime\":null")
        api.script(GlmCall.ALLOWANCES, body)
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetObservation?.trusted == true && model?.forecast != null }
        compose.waitForIdle()
        assertThat(model!!.resetPlan?.reason).isEqualTo(PlanReason.BLOCK_END_UNKNOWN)
        compose.onNodeWithText("正在确认额度").assertIsDisplayed()
        compose.onNodeWithText("重置 5 小时额度").assertDoesNotExist()
        compose.onNodeWithText("重置本周额度").assertDoesNotExist()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `the shown plan is invalidated when a refresh becomes due before another poll`() {
        val text = javaClass.getResourceAsStream("/plan-resetq.json")!!.bufferedReader().readText()
        val original = ScenarioReader.read(text)
        val due = original.now.plusSeconds(60).toEpochMilli()
        val scenario = ScenarioReader.read(text.replace("1795684800000", due.toString()))
        val graph = GqnGraph.fake(scenario)
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.figures != null }
        (graph.clock as FixedClock).advance(Duration.ofSeconds(61))
        compose.mainClock.advanceTimeBy(1100)
        compose.waitForIdle()
        assertThat(model!!.resetPlan?.reason).isEqualTo(PlanReason.BLOCK_END_UNKNOWN)
        compose.onNodeWithText("重置 5 小时额度").assertDoesNotExist()
    }

}
