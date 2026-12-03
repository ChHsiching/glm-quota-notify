package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.ui.App
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MultiAccountUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `settings lists the owners named accounts`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(
            Account("小明", "first-test-key"), Account("138 0013 8000", "second-test-key"),
        ))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("账号").performClick()
        compose.onNodeWithText("小明").assertIsDisplayed()
        compose.onNodeWithText("138 0013 8000").assertIsDisplayed()
    }

    @Test
    fun `editing a name keeps the same account and its history`() {
        val initial = Account("小明", "first-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(initial))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("账号").performClick()
        compose.onNodeWithText("小明").performClick()
        compose.onNodeWithContentDescription("名称").performTextClearance()
        compose.onNodeWithContentDescription("名称").performTextInput("工作机")
        compose.onNodeWithText("保存").performClick()
        compose.waitForIdle()

        val renamed = runBlocking { graph.store.accounts().single() }
        assertThat(renamed).isEqualTo(Account("工作机", initial.key))
        assertThat(runBlocking { graph.store.latestSuccessful(renamed) }).isNotNull()
    }


    @Test
    fun `confirming removal deletes that accounts samples and keeps the other account`() {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("账号").performClick()
        compose.onNodeWithText("小明").performClick()
        compose.onNodeWithText("移除账号").performClick()
        compose.onNodeWithText("不再监控该账号", substring = true).assertIsDisplayed()
        val remove = compose.onNodeWithText("移除").fetchSemanticsNode().boundsInRoot
        val cancel = compose.onNodeWithText("取消").fetchSemanticsNode().boundsInRoot
        assertThat(remove.width).isEqualTo(cancel.width)
        assertThat(remove.bottom).isAtMost(cancel.top)
        compose.onNodeWithText("取消").performClick()
        assertThat(runBlocking { graph.store.accounts() }).containsExactly(first, second)
        compose.onNodeWithText("移除账号").performClick()
        compose.onNodeWithText("移除").performClick()
        compose.waitForIdle()

        assertThat(runBlocking { graph.store.accounts() }).containsExactly(second)
        assertThat(runBlocking { graph.store.history(first).first() }).isEmpty()
        assertThat(runBlocking { graph.store.latestSuccessful(second) }).isNotNull()
    }


    @Test
    fun `account menu switches between independently monitored readings`() {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        (graph.apiFor(second.key) as FakeGlmApi).script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"lite","limits":[
              {"unit":3,"usage":2000,"currentValue":1820,"remaining":180,"nextResetTime":1795683900000},
              {"unit":6,"usage":10000,"currentValue":5600,"remaining":4400,"nextResetTime":1795915200000}
            ]}}
        """.trimIndent())
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithText("62%").assertIsDisplayed()
        compose.onNodeWithContentDescription("账号菜单").performClick()
        compose.onNodeWithContentDescription("切换到 138 0013 8000").performClick()
        compose.onNodeWithText("9%").assertIsDisplayed()
        compose.onNodeWithText("5 小时余量紧张").assertIsDisplayed()
        compose.onNodeWithContentDescription("账号菜单").performClick()
        compose.onNodeWithContentDescription("切换到 小明").performClick()
        compose.onNodeWithText("62%").assertIsDisplayed()
    }

    @Test
    fun `a single account has no account menu`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onAllNodesWithContentDescription("账号菜单").assertCountEquals(0)
    }


    @Test
    fun `replacing a key starts separate history without erasing the former key`() {
        val original = Account("小明", "first-test-key")
        val replacement = "replacement-test-key-0123456789"
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(original))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("账号").performClick()
        compose.onNodeWithText("小明").performClick()
        compose.onNodeWithText("更换").performClick()
        compose.onNodeWithContentDescription("API key").performTextInput(replacement)
        compose.waitUntil(timeoutMillis = 5_000) {
            (graph.apiFor(replacement) as FakeGlmApi).requests.any { it.call == GlmCall.ALLOWANCES }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            val nodes = compose.onAllNodesWithText("保存").fetchSemanticsNodes()
            nodes.size == 1 && !nodes.single().config.contains(SemanticsProperties.Disabled)
        }
        compose.onNodeWithText("保存").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { graph.store.accounts().single().key == replacement }
        }
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { graph.store.latestSuccessful(Account("小明", replacement)) != null }
        }

        val updated = runBlocking { graph.store.accounts().single() }
        assertThat(updated).isEqualTo(Account("小明", replacement))
        assertThat(runBlocking { graph.store.latestSuccessful(original) }).isNotNull()
        assertThat(runBlocking { graph.store.latestSuccessful(updated) }).isNotNull()
    }


    @Test
    fun `a notification opens its own account even when the activity is already open`() {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val route = mutableStateOf<AccountRoute?>(null)
        var model: AppModel? = null
        compose.setContent { App(graph, darkTheme = false, notificationRoute = route.value, onModel = { model = it }) }
        compose.runOnIdle { route.value = AccountRoute(accountId(second), 1) }
        compose.runOnIdle { assertThat(model?.account).isEqualTo(second) }
        compose.runOnIdle { model?.openSettingsPage() }
        compose.runOnIdle { route.value = AccountRoute(accountId(second), 2) }
        compose.runOnIdle { assertThat(model?.screen).isEqualTo(AppModel.Screen.MONITOR) }
    }

    @Test
    fun `a cold refused-key route opens the intended editor before any retry`() {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val api = graph.apiFor(second.key) as FakeGlmApi
        var model: AppModel? = null
        val route = AccountRoute(accountId(second), 1,
            io.github.chhsiching.glmquotanotify.notify.NotificationDestination.EditAccount)
        compose.setContent { App(graph, darkTheme = false, notificationRoute = route, onModel = { model = it }) }
        compose.waitUntil(timeoutMillis = 5_000) { model?.screen == AppModel.Screen.ACCOUNT }
        compose.runOnIdle {
            assertThat(model?.form?.editing).isEqualTo(second)
            assertThat(api.requests.filter { it.call == GlmCall.ALLOWANCES }).isEmpty()
        }
    }
}
