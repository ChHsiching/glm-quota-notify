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
import androidx.compose.ui.test.performScrollTo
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
import io.github.chhsiching.glmquotanotify.store.Store
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog

/**
 * The first-run flow of ticket #4, driven through the seam: the monitor
 * without an account and its one action; the account page's new state with
 * the name field, the key field with its paste action, the rule of the key
 * and the full-width action. The paste checks the key with one quota request,
 * as the prototype's paste does: the plan line opens the 添加 action, a
 * refused key keeps the page with `Key 无效`, a key without a Coding Plan
 * says so; 添加 stores the account, named by what the owner typed, and shows
 * the monitor.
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

    private fun paste(value: String = key) {
        val context: android.content.Context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("key", value))
        text("粘贴").performClick()
        compose.waitForIdle()
    }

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
        // the action waits until a name and a checked key are there
        text("添加").assertIsNotEnabled()
    }

    @Test
    fun `paste checks the key with one quota request and shows the plan line`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        text("添加").assertIsNotEnabled()
        paste()

        // what left the phone: one quota request with the pasted key, bare in the header
        val fake = graph.apiFor(key) as FakeGlmApi
        assertThat(fake.requests).hasSize(1)
        assertThat(fake.requests[0].headers["Authorization"]).isEqualTo(key)
        assertThat(fake.requests[0].headers["Authorization"]).doesNotContain("Bearer")
        assertThat(fake.requests[0].path).isEqualTo("/api/monitor/usage/quota/limit")

        // the prototype's answer, then the action wakes
        text("Pro 套餐，5 小时 12,000 积分，每周 60,000 积分").assertIsDisplayed()
        text("添加").assertIsEnabled()
    }

    @Test
    fun `the checked key without a name asks for one`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()

        paste()
        text("未填写名称").assertIsDisplayed()
        text("添加").assertIsNotEnabled()

        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        compose.onAllNodesWithText("未填写名称").assertCountEquals(0)
        text("添加").assertIsEnabled()
    }

    @Test
    fun `adding stores the typed name, sends no second, checks and shows the monitor`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()

        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        paste()
        text("添加").performClick()
        compose.waitForIdle()

        // the account is named by what the owner typed, never by the plan's name
        val stored = runBlocking { graph.store.accounts() }
        assertThat(stored).hasSize(1)
        assertThat(stored[0].name).isEqualTo("小明的作业机")
        assertThat(stored[0].name).isNotEqualTo("Pro")

        // Setup follows the first account; the monitor remains available after completion.
        text("后台运行").assertIsDisplayed()
        text("后台提醒所需的系统设置").assertIsDisplayed()
        text("完成").performClick()
        compose.waitForIdle()

        // the monitor shows the account's allowances
        text("余量充足").assertIsDisplayed()
        text("62%").assertIsDisplayed()

        // nothing in the log carries the key
        assertThat(ShadowLog.getLogs().any { it.msg?.contains(key) == true }).isFalse()
    }

    @Test
    fun `adding accounts from Settings returns there and only the first opens Setup`() {
        val graph = emptyGraph()
        setContent(graph)
        compose.onNodeWithContentDescription("设置").performClick()
        text("账号").performClick()
        text("添加账号").performClick()
        compose.onNodeWithContentDescription("名称").performTextInput("工作机")
        paste()
        text("添加").performClick()
        text("后台提醒所需的系统设置").assertIsDisplayed()
        text("完成").performScrollTo().performClick()
        text("工作机").assertIsDisplayed()

        text("添加账号").performScrollTo().performClick()
        compose.onNodeWithContentDescription("名称").performTextInput("家里电脑")
        paste("another-fake-account-key-123456")
        text("添加").performClick()
        compose.waitForIdle()
        text("家里电脑").assertIsDisplayed()
        text("后台提醒所需的系统设置").assertDoesNotExist()
    }

    @Test
    fun `a failed account write stays on the form and never opens Setup`() {
        val base = emptyGraph()
        val failedStore = object : Store by base.store {
            override suspend fun addAccount(name: String, key: String) { throw java.io.IOException("test failure") }
        }
        val graph = GqnGraph(base.clock, base.notifier, failedStore, base.poller, base.plan, base.service, base.apiFor, resets = base.resets)
        setContent(graph)
        text("添加账号").performClick()
        compose.onNodeWithContentDescription("名称").performTextInput("工作机")
        paste()
        text("添加").performClick()
        compose.waitForIdle()
        text("保存失败").assertIsDisplayed()
        text("添加").assertIsEnabled()
        text("后台提醒所需的系统设置").assertDoesNotExist()
        assertThat(runBlocking { graph.store.accounts() }).isEmpty()
    }

    @Test
    fun `a refused key shows Key 无效 and keeps the page`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()
        (graph.apiFor(key) as FakeGlmApi).failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))

        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        paste()

        // the refused state: the prototype's sentence, the page kept, no account stored
        text("Key 无效").assertIsDisplayed()
        text("名称").assertIsDisplayed()
        text("添加").assertIsNotEnabled()
        assertThat(runBlocking { graph.store.accounts() }).isEmpty()
    }

    @Test
    fun `a key without a Coding Plan says so and keeps the action shut`() {
        val graph = emptyGraph()
        setContent(graph)
        text("添加账号").performClick()
        compose.waitForIdle()

        // a healthy answer that carries no allowance row: no Coding Plan on this key
        (graph.apiFor(key) as FakeGlmApi).script(
            GlmCall.ALLOWANCES,
            """{"code":200,"msg":"操作成功","success":true,"data":{"level":"pro","limits":[]}}""",
        )
        compose.onNodeWithContentDescription("名称").performTextInput("小明的作业机")
        paste()

        text("该账号没有 Coding Plan").assertIsDisplayed()
        text("添加").assertIsNotEnabled()
        assertThat(runBlocking { graph.store.accounts() }).isEmpty()
    }
}
