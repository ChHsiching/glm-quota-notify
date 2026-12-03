package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResetUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a Reset action explains the gain and cost and cancel spends nothing`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        compose.setContent { App(graph, darkTheme = false) }
        compose.waitForIdle()

        compose.onNodeWithText("2 次重置额度").assertIsDisplayed()
        compose.onNodeWithText("重置 5 小时额度").performScrollTo().performClick()
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()
        compose.onNodeWithText("可恢复 4,560 积分").assertIsDisplayed()
        compose.onNodeWithText("现在重置会丢掉 7,440 积分").assertIsDisplayed()
        compose.onNodeWithText("首次请求后开始计时").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
}
