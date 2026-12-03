package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.plan.PlanAction
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.ui.SettingsSection
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutomaticResetUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `automatic reset is off on first use`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-resetq"))
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlanScene != null }
        compose.runOnIdle {
            model!!.openSettingsPage()
            model!!.selectSettingsSection(SettingsSection.RESETS)
        }
        compose.onNodeWithContentDescription("自动重置").assertIsOff()
    }
    @Test
    fun `enabling an immediate plan sends its Reset once`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("plan-weekout"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.waitUntil(5000) { model?.resetPlan?.action == PlanAction.USE_NOW }
        compose.runOnIdle { model!!.chooseAutomaticReset(true) }
        compose.waitUntil(5000) { api.requests.any { it.call == GlmCall.RESET_USE } }
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

}
