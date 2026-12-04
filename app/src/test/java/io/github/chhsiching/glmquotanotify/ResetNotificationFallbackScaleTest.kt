package io.github.chhsiching.glmquotanotify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w320dp-h700dp-mdpi")
class ResetNotificationFallbackScaleTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the fallback remains readable and operable at twice the text size`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = runBlocking { graph.store.accounts().single() }
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-10 23:59:59","available":true},{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}""")
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 2L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        var model: AppModel? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                Box(Modifier.width(320.dp)) { App(graph, darkTheme = true, onModel = { model = it }) }
            }
        }
        compose.waitUntil(10000) { model?.resetsInHand?.size == 2 }
        compose.runOnIdle { model!!.openNotification(AccountRoute(accountId(account), 1, target)) }
        compose.waitForIdle()
        val close = compose.onNodeWithContentDescription("关闭重置额度提示").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode()
        val listButton = compose.onNodeWithText("查看重置额度").assertIsDisplayed().assertIsEnabled().fetchSemanticsNode()
        assertThat(close.boundsInRoot.bottom).isAtMost(listButton.boundsInRoot.top)
        val text = compose.onNodeWithText("查看重置额度", useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        text.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        assertThat(layouts.single().didOverflowHeight).isFalse()
        assertThat(layouts.single().getLineEnd(layouts.single().lineCount - 1)).isEqualTo("查看重置额度".length)
        compose.onNodeWithText("查看重置额度").performClick()
        compose.onNodeWithText("选中的额度", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("暂不可用", useUnmergedTree = true).performScrollTo()
        compose.onNodeWithText("暂不可用").assertIsNotEnabled()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
}
