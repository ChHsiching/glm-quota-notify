package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.api.GlmJson
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import kotlinx.coroutines.runBlocking
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AllowanceCurveTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `the monitor opens on the window and switches to the weekly curve`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-normal"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("剩余额度").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("5 小时").assertIsSelected()
        compose.onNodeWithText("每周").performClick().assertIsSelected()
    }
    @Test fun `the window curve names the forecast at refresh`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-normal"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("5 小时剩余额度曲线，预计剩 31%")
            .performScrollTo().assertIsDisplayed()
    }
    @Test fun `the weekly curve identifies missing history instead of forecasting`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-normal"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("每周").performScrollTo().performClick()
        compose.onNodeWithText("按近 7 天各时段的用量").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("暂无").performScrollTo().assertIsDisplayed()
    }
    @Test fun `the weekly forecast follows the observed hour of work`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val payload = scenario.account.payloads.getValue(GlmCall.ALLOWANCES)
        val base = GlmJson.allowances(GlmJson.envelopeData(payload, strictSuccess = false)!!)
        val today = scenario.now.atZone(DISPLAY_ZONE).toLocalDate()
        val days = listOf(today.minusDays(1), today)
        val work = days.flatMap { day -> listOf(0, 30).map { minute ->
            day.atTime(10, minute).atZone(DISPLAY_ZONE).toInstant()
        } }.filter { it < scenario.now }
        runBlocking {
            val account = graph.store.accounts().single()
            days.forEach { day ->
                repeat(48) { halfHour ->
                    val at = day.atStartOfDay(DISPLAY_ZONE).toInstant().plusSeconds(halfHour * 1800L)
                    if (at < scenario.now) {
                        val left = 28200.0 + 1500.0 * work.count { it >= at }
                        val weekly = base.weekly!!.copy(remaining = left)
                        graph.store.add(account, Sample(at, base.copy(weekly = weekly), null))
                    }
                }
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("每周").performScrollTo().performClick()
        compose.onNodeWithContentDescription("每周剩余额度曲线，预计剩 27%", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("按近 7 天各时段的用量", substring = true).assertIsDisplayed()
    }
    @Test fun `the forecast identifies when it enters both alert levels`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-pace"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("30% 16:28", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("15% 16:33", substring = true).assertIsDisplayed()
    }
    @Test fun `dragging the window curve reads forecast and observed values`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("forecast-normal"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        val curve = compose.onNodeWithContentDescription("5 小时剩余额度曲线", substring = true)
        curve.performScrollTo()
        curve.performTouchInput { down(Offset(width * .999f, height / 2f)) }
        curve.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "17:42 剩 31%"))
        curve.performTouchInput { moveTo(Offset(width * .72f, height / 2f)) }
        curve.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "16:10 剩 66%"))
        curve.performTouchInput { up() }
    }
    @Test fun `an exhausted window is identified as already used up`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("curve-out"))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("5 小时剩余额度曲线，已用完").performScrollTo().assertIsDisplayed()
    }
}
