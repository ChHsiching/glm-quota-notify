package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.plan.PlanAction
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test

class AutomaticResetGuardTest {
    @Test
    fun `a day of blocked polls sends nothing with the default switch off`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-day-off-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            repeat(25) {
                val resetAt = clock.now().plusSeconds(5 * 3600).toEpochMilli()
                api.script(GlmCall.ALLOWANCES, body.replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":$resetAt"))
                graph.poller.poll(account)
                clock.advance(Duration.ofHours(1))
            }
            delay(200)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        } finally { worker.cancel() }
    }

    @Test
    fun `a Reset with zero gain is never sent`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-zero-gain-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
                .replace("\"remaining\":0", "\"remaining\":60000").replace("\"currentValue\":60000", "\"currentValue\":0")
            api.script(GlmCall.ALLOWANCES, body)
            api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}]}}""")
            graph.store.saveAutomaticResetEnabled(account, true)
            graph.poller.poll(account)
            delay(250)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        } finally { worker.cancel() }
    }

    @Test
    fun `an unknown in-flight outcome is never posted again`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val key = "automatic-in-flight-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            api.failNext(GlmCall.RESET_USE, GlmError.Network("fixture timeout"))
            graph.store.saveAutomaticResetEnabled(account, true)
            graph.poller.poll(account)
            withTimeout(5000) { while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10) }
            (graph.clock as FixedClock).advance(Duration.ofSeconds(61))
            graph.poller.poll(account)
            delay(250)
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        } finally { worker.cancel() }
    }

    @Test
    fun `a stale sample cannot authorize an attempt after preflight`() = preflightGuard("automatic-stale-fake") { graph, model, api ->
        (graph.clock as FixedClock).advance(Duration.ofSeconds(121))
    }

    @Test
    fun `turning the switch off during preflight sends no POST`() = preflightGuard("automatic-off-preflight-fake") { _, model, _ ->
        model.chooseAutomaticReset(false)
    }

    @Test
    fun `a changed shown plan cannot authorize an older preflight`() = preflightGuard("automatic-changed-plan-fake") { graph, model, api ->
        val previous = model.resetPlan?.key
        val scenario = ScenarioReader.readResource("plan-weekout")
        val changed = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":4560", "\"remaining\":12000").replace("\"currentValue\":7440", "\"currentValue\":0")
            .replace("\"remaining\":0", "\"remaining\":30000").replace("\"currentValue\":60000", "\"currentValue\":30000")
        (graph.clock as FixedClock).advance(Duration.ofSeconds(1))
        api.script(GlmCall.ALLOWANCES, changed)
        model.refresh()
        withTimeout(5000) { while (model.resetGain(ResetKind.WEEK) != 30000.0) delay(10) }
        assertThat(model.resetPlan?.key).isNotEqualTo(previous)
        assertThat(model.resetGain(ResetKind.WEEK)).isGreaterThan(0.0)
    }

    private fun preflightGuard(key: String, change: suspend (GqnGraph, AppModel, FakeGlmApi) -> Unit) = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-weekout")
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val api = graph.apiFor(key) as FakeGlmApi
            val model = AppModel(graph, worker)
            model.open()
            withTimeout(5000) { while (model.resetPlan?.action != PlanAction.USE_NOW) delay(10) }
            api.delayNext(GlmCall.RESETS, 1500)
            model.chooseAutomaticReset(true)
            withTimeout(5000) { while (api.requests.count { it.call == GlmCall.RESETS } < 2) delay(10) }
            change(graph, model, api)
            delay(1700)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            model.close()
        } finally { worker.cancel() }
    }
}
