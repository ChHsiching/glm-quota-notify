package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.ui.SettingsSection
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SetupAccountFlowTest {
    @Test
    fun `a slow first poll does not block adding the next account from Settings`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = emptyList())
        val firstKey = "first-fake-account-key-123456"
        val secondKey = "second-fake-account-key-12345"
        val model = AppModel(graph, backgroundScope)
        model.open()
        model.openSettingsPage()
        model.selectSettingsSection(SettingsSection.ACCOUNTS)
        model.openAccountPage()
        model.editName("工作机")
        model.pasteKey(firstKey)
        runCurrent()
        (graph.apiFor(firstKey) as FakeGlmApi).delayNext(GlmCall.ALLOWANCES, 120_000)
        model.submitAccount()
        runCurrent()
        assertThat(model.screen).isEqualTo(AppModel.Screen.SETUP)
        model.finishSetup()
        assertThat(model.screen).isEqualTo(AppModel.Screen.SETTINGS)
        model.openAccountPage()
        model.editName("家里电脑")
        model.pasteKey(secondKey)
        runCurrent()
        model.submitAccount()
        runCurrent()
        assertThat(graph.store.accounts().map { it.name }).containsExactly("工作机", "家里电脑")
        assertThat(model.screen).isEqualTo(AppModel.Screen.SETTINGS)
        model.close()
    }
}
