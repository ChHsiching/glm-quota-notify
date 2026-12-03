package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.ui.App
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetComparisonAuditTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a kept Reset shows the real immediate alternative without spending it`() {
        val fixture = ScenarioReader.readResource("auto-screen-settings")
        val history = ScenarioReader.readResource("curve-normal").events
        val scenario = fixture.copy(events = history + fixture.events.filterNot { "windowRemaining" in it.change })
        val graph = GqnGraph.fake(scenario)
        runBlocking { scenario.seedSamples(graph.store, graph.store.accounts().single()) }
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("重置额度").performClick()
        compose.onNodeWithText("不使用重置额度").assertIsDisplayed()
        compose.onNodeWithText("现在重置").assertIsDisplayed()
        compose.onNodeWithText("推荐").assertIsDisplayed()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
}