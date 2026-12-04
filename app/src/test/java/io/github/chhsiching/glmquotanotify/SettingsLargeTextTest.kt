package io.github.chhsiching.glmquotanotify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h1000dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsLargeTextTest {
    @get:Rule val compose = createComposeRule()
    private val label = "重置额度过期提醒"
    private val value = "获得时和提前 1 小时"
    private val selection get() = "$label $value"

    private fun showSettings(width: Int, fontScale: Float) {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), emptyList())
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                Box(Modifier.width(width.dp)) { App(graph, darkTheme = false) }
            }
        }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithContentDescription(selection).performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
    }

    private fun displayedLines(): List<String> {
        val text = compose.onNodeWithText("获得时和", substring = true, useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        text.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val layout = layouts.single()
        for (line in 0 until layout.lineCount) {
            assertThat(layout.getLineRight(line)).isAtMost(layout.size.width + 0.01f)
        }
        assertThat(layout.didOverflowHeight).isFalse()
        for (line in 0 until layout.lineCount) assertThat(layout.isLineEllipsized(line)).isFalse()
        val source = layout.layoutInput.text.text
        return (0 until layout.lineCount).map { line ->
            source.substring(layout.getLineStart(line), layout.getLineEnd(line, visibleEnd = true)).trim()
        }
    }

    @Test
    fun `the expiry choice wraps at a meaningful boundary and its menu responds to touch`() {
        showSettings(width = 320, fontScale = 2f)
        assertThat(displayedLines()).containsExactly("获得时和", "提前 1 小时").inOrder()

        compose.onNodeWithContentDescription(selection).performTouchInput { click() }
        compose.onNodeWithContentDescription("$label 仅提前 15 分钟").assertIsDisplayed().assertIsEnabled().assertHasClickAction()
        compose.onNodeWithContentDescription("$label 仅提前 15 分钟").assertIsDisplayed().assertIsEnabled()
            .performTouchInput { click() }
        compose.onNodeWithContentDescription("$label 仅提前 15 分钟").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `the expiry choice remains one line at normal size and works while alerts are disabled`() {
        showSettings(width = 400, fontScale = 1f)
        assertThat(displayedLines()).containsExactly(value)
        compose.onNodeWithContentDescription("发送提醒").performScrollTo().assertIsOn().performClick().assertIsOff()
        compose.onNodeWithContentDescription(selection).performScrollTo().assertIsEnabled().performTouchInput { click() }
        compose.onNodeWithContentDescription("$label 仅提前 15 分钟").assertIsEnabled().performTouchInput { click() }
        compose.onNodeWithContentDescription("$label 仅提前 15 分钟").assertIsDisplayed()
        compose.onNodeWithContentDescription("发送提醒").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithContentDescription("$label 仅提前 15 分钟").performScrollTo().assertIsDisplayed()
    }
}
