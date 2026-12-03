package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test

class AutomaticResetResidentTest {
    @Test
    fun `a Resident poll executes an enabled immediate plan with the activity closed`() = runBlocking {
        val resident = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val graph = GqnGraph.fake(ScenarioReader.readResource("plan-weekout"), residentScope = resident)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
            graph.store.saveAutomaticResetEnabled(account, true)
            graph.service.start(MonitoringMode.RESIDENT)
            graph.poller.poll(account)
            withTimeout(5000) {
                while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10)
            }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        } finally {
            resident.cancel()
        }
    }
}
