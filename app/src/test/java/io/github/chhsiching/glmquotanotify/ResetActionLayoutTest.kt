package io.github.chhsiching.glmquotanotify

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w400dp-h1400dp-mdpi")
class ResetActionLayoutTest {
    @get:Rule val compose = createComposeRule()
    private val labels = listOf("重置 5 小时额度", "重置本周额度", "开启自动重置")
    private var model: AppModel? = null

    private fun showPhone(graph: GqnGraph, width: Int, fontScale: Float, awaitText: String? = labels[2]) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                Box(Modifier.width(width.dp)) { App(graph, darkTheme = false, onModel = { model = it }) }
            }
        }
        if (awaitText == null) {
            compose.waitUntil(10000) { model?.resetObservation?.trusted == true && model?.allowances != null }
        } else {
            compose.waitUntil(10000) { compose.onAllNodesWithText(awaitText).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(awaitText).performScrollTo()
        }
    }

    private fun readableAction(label: String, minimumWidth: Int, oneLine: Boolean): Rect {
        val button = compose.onNodeWithText(label).assertIsDisplayed().assertHasClickAction().fetchSemanticsNode()
        val text = compose.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        text.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        val layout = results.single()
        // Robolectric uses stub glyph widths; check the actual constraints and line coverage.
        assertThat(layout.layoutInput.constraints.maxWidth).isAtLeast(minimumWidth)
        assertThat(layout.didOverflowHeight).isFalse()
        assertThat(layout.getLineEnd(layout.lineCount - 1)).isEqualTo(label.length)
        for (line in 0 until layout.lineCount) assertThat(layout.isLineEllipsized(line)).isFalse()
        if (oneLine) assertThat(layout.lineCount).isEqualTo(1)
        assertThat(text.boundsInRoot.left).isAtLeast(button.boundsInRoot.left)
        assertThat(text.boundsInRoot.right).isAtMost(button.boundsInRoot.right)
        assertThat(text.boundsInRoot.top - button.boundsInRoot.top).isAtLeast(8f)
        assertThat(button.boundsInRoot.bottom - text.boundsInRoot.bottom).isAtLeast(8f)
        return button.boundsInRoot
    }

    @Test
    fun `all Reset actions have room for their labels on a phone`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-low15"))
        showPhone(graph, width = 360, fontScale = 1f)
        val buttons = labels.map { readableAction(it, minimumWidth = 130, oneLine = true) }
        assertThat(buttons[0].right).isAtMost(buttons[1].left)
        assertThat(buttons[0].top).isEqualTo(buttons[1].top)
        assertThat(buttons[2].top).isAtLeast(buttons[0].bottom)
        assertThat(buttons[2].top).isAtLeast(buttons[1].bottom)
    }

    @Test
    fun `all Reset actions remain readable and usable at twice the text size`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-low15"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        showPhone(graph, width = 320, fontScale = 2f)
        val buttons = labels.map { readableAction(it, minimumWidth = 240, oneLine = false) }
        assertThat(buttons[0].bottom).isAtMost(buttons[1].top)
        assertThat(buttons[1].bottom).isAtMost(buttons[2].top)

        compose.onNodeWithText(labels[0]).performScrollTo().performClick()
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()
        compose.onNodeWithText("取消").performScrollTo().performClick()
        compose.onNodeWithText(labels[1]).performScrollTo().performClick()
        compose.onNodeWithText("重置本周额度？").assertIsDisplayed()
        compose.onNodeWithText("取消").performScrollTo().performClick()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        compose.onNodeWithText(labels[2]).performScrollTo().performClick()
        compose.waitUntil(5000) { model?.automaticResetEnabled == true }
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `narrow phones stack the Reset actions without clipping`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-low15"))
        showPhone(graph, width = 240, fontScale = 1f)
        val buttons = labels.map { readableAction(it, minimumWidth = 168, oneLine = true) }
        assertThat(buttons[0].bottom).isAtMost(buttons[1].top)
        assertThat(buttons[1].bottom).isAtMost(buttons[2].top)
    }

    @Test
    fun `one Reset kind keeps its action and the later automatic plan reachable`() {
        val scenario = ScenarioReader.readResource("alert-low15")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val response = Json.parseToJsonElement(scenario.account.payloads.getValue(GlmCall.RESETS).toString()).jsonObject
        val data = response.getValue("data").jsonObject.toMutableMap()
        data["weekResets"] = JsonArray(emptyList())
        val edited = response.toMutableMap()
        edited["data"] = JsonObject(data)
        api.script(GlmCall.RESETS, JsonObject(edited).toString())
        showPhone(graph, width = 320, fontScale = 1f)
        compose.onNodeWithText(labels[1]).assertDoesNotExist()
        val manual = readableAction(labels[0], minimumWidth = 240, oneLine = true)
        val automatic = readableAction(labels[2], minimumWidth = 240, oneLine = true)
        assertThat(manual.bottom).isAtMost(automatic.top)
        compose.onNodeWithText(labels[0]).performScrollTo().performClick()
        compose.onNodeWithText("重置 5 小时额度？").assertIsDisplayed()
        compose.onNodeWithText("取消").performScrollTo().performClick()
    }

    @Test
    fun `without Resets no Reset action is offered`() {
        val scenario = ScenarioReader.readResource("alert-low15")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        showPhone(graph, width = 320, fontScale = 1f, awaitText = null)
        labels.forEach { compose.onNodeWithText(it).assertDoesNotExist() }
    }

    @Test
    fun `an enabled automatic plan leaves both manual actions readable`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-low15"))
        runBlocking { graph.store.saveAutomaticResetEnabled(graph.store.accounts().single(), true) }
        showPhone(graph, width = 360, fontScale = 1f, awaitText = labels[1])
        compose.waitUntil(5000) { model?.automaticResetEnabled == true }
        compose.onNodeWithText(labels[2]).assertDoesNotExist()
        val first = readableAction(labels[0], minimumWidth = 130, oneLine = true)
        val second = readableAction(labels[1], minimumWidth = 130, oneLine = true)
        assertThat(first.right).isAtMost(second.left)
        assertThat(first.top).isEqualTo(second.top)
    }
    @Test
    fun `a single Weekly Reset still opens its confirmation`() {
        val scenario = ScenarioReader.readResource("alert-low15")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val response = Json.parseToJsonElement(scenario.account.payloads.getValue(GlmCall.RESETS).toString()).jsonObject
        val data = response.getValue("data").jsonObject.toMutableMap()
        data["fiveHourResets"] = JsonArray(emptyList())
        val edited = response.toMutableMap()
        edited["data"] = JsonObject(data)
        api.script(GlmCall.RESETS, JsonObject(edited).toString())
        showPhone(graph, width = 320, fontScale = 1f, awaitText = labels[1])
        compose.onNodeWithText(labels[0]).assertDoesNotExist()
        readableAction(labels[1], minimumWidth = 240, oneLine = true)
        compose.onNodeWithText(labels[1]).performClick()
        compose.onNodeWithText("重置本周额度？").assertIsDisplayed()
        compose.onNodeWithText("取消").performScrollTo().performClick()
    }
}