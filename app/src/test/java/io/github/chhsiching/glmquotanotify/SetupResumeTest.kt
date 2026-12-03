package io.github.chhsiching.glmquotanotify

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.SetupFixtureReader
import io.github.chhsiching.glmquotanotify.setup.SetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupResumeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `resuming after a system dialog reads the actual setting again`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val access = object : SetupAccess {
            var status = SetupFixtureReader.readResource("pending")
            override fun read() = status
            override fun open(setting: SetupSetting) = Unit
        }
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, setupAccess = access, onModel = { model = it }) }
        compose.runOnIdle { model!!.openSetupPage() }
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        access.status = access.status.copy(notificationsAllowed = true)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.onNodeWithText("已允许").assertIsDisplayed()
    }
}
