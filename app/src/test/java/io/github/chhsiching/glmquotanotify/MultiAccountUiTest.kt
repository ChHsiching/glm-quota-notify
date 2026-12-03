package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.App
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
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

}
