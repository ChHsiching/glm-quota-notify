package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog

/**
 * The first-run flow of ticket #4, driven through the seam: the monitor
 * without an account and its one action; the account page's new state with
 * the name field, the key field with its paste action, the rule of the key
 * and the full-width action; the action verifying the key with one quota
 * request — the refused key keeps the page with `Key 无效`, the accepted one
 * stores the account, named by what the owner typed, and shows the monitor.
 */
@RunWith(AndroidJUnit4::class)
class FirstRunTest {

    @get:Rule
    val compose = createComposeRule()

    private val scenario = ScenarioReader.readResource("normal")

    private fun emptyGraph() = GqnGraph.fake(scenario, accounts = emptyList())

    private fun setContent(graph: GqnGraph) {
        compose.setContent {
            WithFontScale { App(graph, darkTheme = false) }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun WithFontScale(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1f), content = content)
    }

    private fun text(value: String) = compose.onNodeWithText(value)

    private val key = "5f2c8e91d4a7b3f0e6c1a9d8b2f4e7c3.aB3xY9kL2mQ5wR7t"

    @Test
    fun `the monitor without an account offers adding one`() {
        setContent(emptyGraph())

        text("监控").assertIsDisplayed()
        text("暂无账号").assertIsDisplayed()
        text("添加账号后开始监控额度").assertIsDisplayed()
        text("添加账号").assertIsDisplayed()
        // the statistics have nothing to count without an account
        compose.onNodeWithContentDescription("用量统计").assertIsNotEnabled()
        compose.onNodeWithContentDescription("设置").assertIsEnabled()
    }

    @Test
    fun `adding an account opens the account page in its new state`() {
        setContent(emptyGraph())
        text("添加账号").performClick()
        compose.waitForIdle()

        text("名称").assertIsDisplayed()
        // the label and, while the field is empty, the placeholder
        compose.onAllNodesWithText("API key").assertCountEquals(2)
        text("粘贴").assertIsDisplayed()
        text("key 仅保存在本机，仅发送至智谱官方接口").assertIsDisplayed()
        // the action waits until a name and a key are there
        text("添加").assertIsNotEnabled()
    }

    @Test
    fun `adding an account sends the key bare, stores the typed name and shows the monitor`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        compose.onNodeWithContentDescription("API key").performTextInput(key)
        text("添加").assertIsEnabled()
        text("添加").performClick()
        compose.waitForIdle()

        // what left the phone: one quota request with the typed key, no Bearer
        val fake = graph.apiFor(key) as FakeGlmApi
        assertThat(fake.requests).hasSize(1)
        assertThat(fake.requests[0].headers["Authorization"]).isEqualTo(key)
        assertThat(fake.requests[0].headers["Authorization"]).doesNotContain("Bearer")
        assertThat(fake.requests[0].path).isEqualTo("/api/monitor/usage/quota/limit")

        // the account is named by what the owner typed, never by the plan's name
        val stored = runBlocking { graph.store.accounts() }
        assertThat(stored).hasSize(1)
        assertThat(stored[0].name).isEqualTo("小明的作业机")
        assertThat(stored[0].name).isNotEqualTo("Pro")

        // the monitor shows the account's allowances
        text("余量充足").assertIsDisplayed()
        text("62%").assertIsDisplayed()

        // nothing in the log carries the key
        assertThat(ShadowLog.getLogs().any { it.msg?.contains(key) == true }).isFalse()
    }

    @Test
    fun `paste puts the clipboard into the key field`() {
        val context: android.content.Context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("key", key))

        setContent(emptyGraph())
        text("添加账号").performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        text("添加").assertIsNotEnabled()
        text("粘贴").performClick()
        compose.waitForIdle()
        // the pasted key fills the field: the action wakes
        text("添加").assertIsEnabled()
    }

    @Test
    fun `a refused key shows Key 无效 and keeps the page`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        compose.onNodeWithContentDescription("API key").performTextInput(key)
        (graph.apiFor(key) as FakeGlmApi).failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        text("添加").performClick()
        compose.waitForIdle()

        // the refused state: the prototype's sentence, the page kept, no account stored
        text("Key 无效").assertIsDisplayed()
        text("名称").assertIsDisplayed()
        text("API key").assertIsDisplayed()
        text("添加").assertIsNotEnabled()
        assertThat(runBlocking { graph.store.accounts() }).isEmpty()
    }
}
