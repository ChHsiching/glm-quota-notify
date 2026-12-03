package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.ui.PageHead
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The head of a page, on the JVM under Robolectric: the back arrow and the
 * page's name under it, exactly as the prototype draws the head of a page —
 * in light and in dark, at 100 % and at the phone's font scale 2.0. The bar
 * row's 44 dp box grows by the spacing factor to 66 at 200 %; the title's
 * size, line height and tracking are pinned against the research document by
 * the theme tests, and the pairs on the device are the visual proof of the
 * head at both text scales. Ticket #4 moved the head off the first screen:
 * the monitor page opens headed by its state word, the account page draws
 * this head.
 */
@RunWith(AndroidJUnit4::class)
class AppHeadTest {

    @get:Rule
    val compose = createComposeRule()

    private fun setContent(darkTheme: Boolean, fontScale: Float) {
        compose.setContent {
            WithFontScale(fontScale) {
                GqnTheme(darkTheme = darkTheme) {
                    PageHead(title = "设置", onBack = { /* the navigation is a later ticket's */ })
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun WithFontScale(fontScale: Float, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale), content = content)
    }

    private val title get() = compose.onNodeWithText("设置")
    private val arrow get() = compose.onNodeWithContentDescription("返回")

    private fun assertArrowBox(heightPx: Int) {
        val height = arrow.fetchSemanticsNode().layoutInfo.height
        assertEquals("the head's 44 dp box at this text scale", heightPx, height)
    }

    @Test
    fun `the head shows the back arrow and the page name in light at 100 percent`() {
        setContent(darkTheme = false, fontScale = 1f)
        arrow.assertIsDisplayed()
        title.assertIsDisplayed()
        assertArrowBox(heightPx = 44)
    }

    @Test
    fun `the head shows the back arrow and the page name in dark at 100 percent`() {
        setContent(darkTheme = true, fontScale = 1f)
        arrow.assertIsDisplayed()
        title.assertIsDisplayed()
        assertArrowBox(heightPx = 44)
    }

    @Test
    fun `the head shows the back arrow and the page name in light at the font scale 2_0`() {
        setContent(darkTheme = false, fontScale = 2f)
        arrow.assertIsDisplayed()
        title.assertIsDisplayed()
        assertArrowBox(heightPx = 66)
    }

    @Test
    fun `the head shows the back arrow and the page name in dark at the font scale 2_0`() {
        setContent(darkTheme = true, fontScale = 2f)
        arrow.assertIsDisplayed()
        title.assertIsDisplayed()
        assertArrowBox(heightPx = 66)
    }
}
