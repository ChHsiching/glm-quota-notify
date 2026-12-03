package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NightBannerTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `the monitor names the observed night gap and opens Self-check`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        runBlocking {
            graph.store.recordResidentPoll(graph.store.accounts().single(), Instant.parse("2026-11-25T17:10:00Z"), Duration.ofMinutes(1))
            graph.store.recordResidentPoll(graph.store.accounts().single(), Instant.parse("2026-11-25T20:22:00Z"), Duration.ofMinutes(1))
        }
        var opened = false
        compose.setContent { App(graph, onOpenSelfCheck = { opened = true }) }
        compose.waitForIdle()
        compose.onNodeWithText("昨夜监控中断").assertIsDisplayed()
        compose.onNodeWithText("最长 3 小时 12 分钟，提醒延迟").assertIsDisplayed()
        compose.onNodeWithText("查看自检").performClick()
        assertThat(opened).isTrue()
    }
}
