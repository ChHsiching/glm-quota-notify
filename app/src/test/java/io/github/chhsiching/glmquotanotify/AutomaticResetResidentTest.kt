package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import java.time.Duration
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.plan.PlanAction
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
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-resident-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), residentScope = resident, automaticScope = resident)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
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
    @Test
    fun `a definite refusal is not automatically retried by later polls`() = runBlocking {
        val resident = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-refusal-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)),
                residentScope = resident, automaticScope = resident)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            api.script(GlmCall.RESET_USE, """{"code":200,"success":false,"msg":"指定的重置次数不可用，请刷新后重试"}""")
            graph.store.saveAutomaticResetEnabled(account, true)
            graph.service.start(MonitoringMode.RESIDENT)
            graph.poller.poll(account)
            withTimeout(5000) {
                while (api.requests.count { it.call == GlmCall.RESETS } < 3) delay(10)
            }
            repeat(4) {
                (graph.clock as FixedClock).advance(Duration.ofSeconds(61))
                graph.poller.poll(account)
                delay(100)
            }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        } finally {
            resident.cancel()
        }
    }

    @Test
    fun `an older delayed failure does not erase the newer successful plan`() = runBlocking {
        val resident = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-old-failure-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = resident)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(61))
            api.failNext(GlmCall.ALLOWANCES, GlmError.Network("fixture offline"))
            api.delayNext(GlmCall.RESETS, 1200)
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(1))
            graph.poller.poll(account)
            delay(1500)
            graph.automatic.setEnabled(account, true)
            withTimeout(5000) {
                while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10)
            }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        } finally {
            resident.cancel()
        }
    }

    @Test
    fun `On-demand stops automatic follow-up reads when the activity closes`() = runBlocking {
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-on-demand-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = appScope)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
            val model = AppModel(graph, appScope)
            model.open()
            api.delayNext(GlmCall.RESET_USE, 1000)
            model.chooseAutomaticReset(true)
            withTimeout(5000) {
                while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10)
            }
            model.close()
            delay(3400)
            assertThat(api.requests.count { it.call == GlmCall.RESETS }).isEqualTo(2)
            (graph.clock as FixedClock).advance(Duration.ofSeconds(61))
            val reopened = AppModel(graph, appScope)
            reopened.open()
            delay(200)
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
            reopened.close()
        } finally {
            appScope.cancel()
        }
    }

    @Test
    fun `closing On-demand during preflight leaves no POST or unfinished list read`() = runBlocking {
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-preflight-close-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = appScope)
            val api = graph.apiFor(key) as FakeGlmApi
            graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
            val model = AppModel(graph, appScope)
            model.open()
            withTimeout(5000) { while (model.resetPlan?.action != PlanAction.USE_NOW) delay(10) }
            api.delayNext(GlmCall.RESETS, 1500)
            model.chooseAutomaticReset(true)
            withTimeout(5000) { while (api.requests.count { it.call == GlmCall.RESETS } < 2) delay(10) }
            model.close()
            delay(100)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            val reopened = AppModel(graph, appScope)
            reopened.open()
            withTimeout(5000) { while (reopened.resetObservation.error == null) delay(10) }
            assertThat(reopened.resetObservation.error).isInstanceOf(GlmError.Network::class.java)
            assertThat(reopened.resetInFlight).isFalse()
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            reopened.close()
        } finally {
            appScope.cancel()
        }
    }

}
