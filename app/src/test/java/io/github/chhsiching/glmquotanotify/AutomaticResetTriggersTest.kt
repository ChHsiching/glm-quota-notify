package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.plan.PlanTrigger
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Instant
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Test

class AutomaticResetTriggersTest {
    @Test
    fun `an expiring Reset waits until fifteen minutes before expiry`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("auto-expiry")
            val key = "automatic-expiry-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            fun reading(window: String, weekly: String) = body.replace("\"remaining\":1080", "\"remaining\":$window")
                .replace("\"remaining\":28200", "\"remaining\":$weekly")
            graph.store.saveAutomaticResetEnabled(account, true)
            graph.poller.poll(account)
            delay(100)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            clock.advance(Duration.ofSeconds(299))
            api.script(GlmCall.ALLOWANCES, reading("930.5", "28050.5"))
            graph.poller.poll(account)
            delay(100)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            clock.advance(Duration.ofSeconds(1))
            api.script(GlmCall.ALLOWANCES, reading("930", "28050"))
            graph.poller.poll(account)
            withTimeout(5000) { while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10) }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        } finally {
            worker.cancel()
        }
    }
    @Test
    fun `the next exhaustion is not spent early and runs at the block`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("auto-exhaustion")
            val key = "automatic-exhaustion-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            fun reading(window: String, weekly: String) = body.replace("\"remaining\":1080", "\"remaining\":$window")
                .replace("\"remaining\":28200", "\"remaining\":$weekly")
            graph.store.saveAutomaticResetEnabled(account, true)
            graph.poller.poll(account)
            clock.advance(Duration.ofMinutes(18))
            api.script(GlmCall.ALLOWANCES, reading("540", "27660"))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(1079))
            api.script(GlmCall.ALLOWANCES, reading("0.5", "27120.5"))
            graph.poller.poll(account)
            delay(100)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            clock.advance(Duration.ofSeconds(1))
            api.script(GlmCall.ALLOWANCES, reading("0", "27120"))
            graph.poller.poll(account)
            withTimeout(5000) { while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10) }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
        } finally {
            worker.cancel()
        }
    }

    @Test
    fun `a timed plan waits for the stated price boundary`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("auto-time")
            val key = "automatic-time-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            graph.store.saveAutomaticResetEnabled(account, true)
            val model = AppModel(graph, worker)
            model.open()
            withTimeout(5000) { while (model.resetPlan?.trigger == null) delay(10) }
            assertThat(model.resetPlan?.trigger).isEqualTo(PlanTrigger.AT_TIME)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            clock.set(Instant.parse("2026-11-26T09:59:59Z"))
            model.refresh()
            withTimeout(5000) { while (model.refreshedAt != clock.now()) delay(10) }
            assertThat(model.resetPlan?.trigger).isEqualTo(PlanTrigger.AT_TIME)
            assertThat(model.resetPlan?.at).isEqualTo(Instant.parse("2026-11-26T10:00:00Z").toEpochMilli().toDouble())
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            clock.advance(Duration.ofSeconds(1))
            graph.poller.poll(account)
            withTimeout(5000) { while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10) }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
            model.close()
        } finally {
            worker.cancel()
        }
    }

    @Test
    fun `the after-refresh plan waits for that refreshed window to be exhausted`() = runBlocking {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val scenario = ScenarioReader.readResource("plan-resetq")
            val key = "automatic-after-refresh-fake"
            val graph = GqnGraph.fake(scenario, accounts = listOf(Account(scenario.account.name, key)), automaticScope = worker)
            val account = graph.store.accounts().single()
            val api = graph.apiFor(key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            val original = scenario.account.payloads.getValue(GlmCall.ALLOWANCES)
            fun reading(window: Double, weekly: Double, reset: Long): String {
                val data = original.getValue("data").jsonObject
                val rows = data.getValue("limits").jsonArray.mapIndexed { index, row ->
                    val obj = row.jsonObject
                    val left = if (index == 0) window else weekly
                    val capacity = if (index == 0) 12000.0 else 60000.0
                    JsonObject(obj + mapOf("remaining" to JsonPrimitive(left), "currentValue" to JsonPrimitive(capacity - left)) +
                        if (index == 0) mapOf("nextResetTime" to JsonPrimitive(reset)) else emptyMap())
                }
                return JsonObject(original + ("data" to JsonObject(data + ("limits" to JsonArray(rows))))).toString()
            }
            graph.store.saveAutomaticResetEnabled(account, true)
            val model = AppModel(graph, worker)
            model.open()
            withTimeout(5000) { while (model.resetPlan?.trigger == null) delay(10) }
            assertThat(model.resetPlan?.trigger).isEqualTo(PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION)
            clock.set(Instant.parse("2026-11-26T09:19:59Z"))
            graph.poller.poll(account)
            delay(100)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            val refresh = Instant.parse("2026-11-26T09:20:00Z")
            val nextRefresh = refresh.plusSeconds(5 * 3600).toEpochMilli()
            clock.set(refresh)
            api.script(GlmCall.ALLOWANCES, reading(12000.0, 52000.0, nextRefresh))
            graph.poller.poll(account)
            for (step in 1..12) {
                val seconds = step * 1200L
                val spent = 5000.0 * (minOf(seconds, 2400L) + maxOf(0L, seconds - 2400L) * 0.5) / 3600.0
                clock.set(refresh.plusSeconds(seconds))
                api.script(GlmCall.ALLOWANCES, reading(12000.0 - spent, 52000.0 - spent, nextRefresh))
                graph.poller.poll(account)
            }
            val before = 4 * 3600L + 7 * 60L + 59L
            val spentBefore = 5000.0 * (2400.0 + (before - 2400L) * 0.5) / 3600.0
            clock.set(refresh.plusSeconds(before))
            api.script(GlmCall.ALLOWANCES, reading(12000.0 - spentBefore, 52000.0 - spentBefore, nextRefresh))
            graph.poller.poll(account)
            delay(100)
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            clock.advance(Duration.ofSeconds(1))
            api.script(GlmCall.ALLOWANCES, reading(0.0, 40000.0, nextRefresh))
            graph.poller.poll(account)
            withTimeout(5000) { while (api.requests.none { it.call == GlmCall.RESET_USE }) delay(10) }
            assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
            model.close()
        } finally {
            worker.cancel()
        }
    }

}
