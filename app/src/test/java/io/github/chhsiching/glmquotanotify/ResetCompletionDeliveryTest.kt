package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetCompletionDeliveryTest {
    @Test
    fun `a completion while closed is shown once after reopening`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        val original = AppModel(graph, backgroundScope)
        original.open()
        runCurrent()
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"currentValue\":4560", "\"currentValue\":0")
            .replace("\"percentage\":38", "\"percentage\":0")
        api.script(GlmCall.ALLOWANCES, body)
        backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, original.allowances!!) }
        runCurrent()
        original.close()
        (graph.clock as FixedClock).advance(Duration.ofSeconds(2))
        advanceTimeBy(2_000)
        runCurrent()

        val reopened = AppModel(graph, backgroundScope)
        reopened.open()
        runCurrent()
        assertThat(reopened.resetToast).isEqualTo("5 小时额度已重置")
        reopened.consumeResetToast()
        reopened.close()
        val recreated = AppModel(graph, backgroundScope)
        recreated.open()
        runCurrent()
        assertThat(recreated.resetToast).isNull()
        recreated.close()
    }
}
