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
    @Test fun `the weekly forecast follows observed weekday and weekend hours separately`() {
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
            // A complete quiet weekend day makes the weekend profile observably different.
            val sunday = today.minusDays(4)
            repeat(49) { halfHour ->
                val at = sunday.atStartOfDay(DISPLAY_ZONE).toInstant().plusSeconds(halfHour * 1800L)
                val weekly = base.weekly!!.copy(remaining = 35000.0,
                    resetTime = base.weekly.resetTime!!.minusSeconds(7 * 24 * 3600L))
                graph.store.add(account, Sample(at, base.copy(weekly = weekly), null))
            }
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
        compose.onNodeWithContentDescription("每周剩余额度曲线，预计剩 37%", substring = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("按近 7 天各时段的用量", substring = true).assertIsDisplayed()
    }
    @Test fun `a missing weekend profile is reported as unavailable`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val payload = scenario.account.payloads.getValue(GlmCall.ALLOWANCES)
        val base = GlmJson.allowances(GlmJson.envelopeData(payload, strictSuccess = false)!!)
        val day = scenario.now.atZone(DISPLAY_ZONE).toLocalDate().minusDays(1)
        runBlocking {
            val account = graph.store.accounts().single()
            repeat(49) { halfHour ->
                val at = day.atStartOfDay(DISPLAY_ZONE).toInstant().plusSeconds(halfHour * 1800L)
                graph.store.add(account, Sample(at, base, null))
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("每周").performScrollTo().performClick()
        compose.onNodeWithText("按近 7 天各时段的用量").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("暂无").performScrollTo().assertIsDisplayed()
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
    @Test fun `a corrected weekly reset time keeps the active cycle history readable`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val payload = scenario.account.payloads.getValue(GlmCall.ALLOWANCES)
        val base = GlmJson.allowances(GlmJson.envelopeData(payload, strictSuccess = false)!!)
        val week = base.weekly!!
        val reset = week.resetTime!!
        runBlocking {
            val account = graph.store.accounts().single()
            listOf(-1800L to 30000.0, -900L to 29100.0).forEach { (offset, left) ->
                val earlier = week.copy(remaining = left, resetTime = reset.minusSeconds(60))
                graph.store.add(account, Sample(scenario.now.plusSeconds(offset), base.copy(weekly = earlier), null))
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("每周").performScrollTo().performClick()
        val curve = compose.onNodeWithContentDescription("每周剩余额度曲线", substring = true)
        curve.performScrollTo()
        val target = scenario.now.minusSeconds(1350)
        val elapsed = java.time.Duration.between(reset.minusSeconds(7 * 24 * 3600L), target).toMillis().toDouble()
        val x = ((42.4 + 287.6 * elapsed / (7 * 24 * 3600_000.0)) / 336.0).toFloat()
        curve.performTouchInput { down(Offset(width * x, height / 2f)) }
        curve.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "周四 15:57 剩 49%"))
        curve.performTouchInput { up() }
    }
}
