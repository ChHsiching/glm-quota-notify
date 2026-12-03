package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test

class BurnRateTest {
    @Test
    fun `a falling half hour reports its standard price Burn Rate`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val initial = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":8000")
        api.script(GlmCall.ALLOWANCES, initial)
        graph.poller.poll(graph.store.accounts().single())
        (graph.clock as FixedClock).advance(Duration.ofMinutes(30))
        val model = AppModel(graph, backgroundScope)
        model.open()

        assertThat(model.forecast?.burnRate?.creditsPerHour).isWithin(0.001).of(1120.0)
        assertThat(model.forecast?.burnRate?.source?.name).isEqualTo("RECENT")
    }

    @Test
    fun `a quiet half hour uses history but forecasts a flat window`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val account = graph.store.accounts().single()
        clock.set(scenario.now.minusSeconds(3600))
        api.script(GlmCall.ALLOWANCES, scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":8000"))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(30))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(30))
        val model = AppModel(graph, backgroundScope)
        model.open()

        val forecast = model.forecast!!
        assertThat(forecast.burnRate?.source?.name).isEqualTo("HISTORY")
        assertThat(forecast.burnRate?.creditsPerHour).isWithin(0.001).of(560.0)
        assertThat(forecast.recentActivity.name).isEqualTo("NO_REQUESTS")
        assertThat(forecast.window.first().at).isEqualTo(scenario.now)
        assertThat(forecast.window.last().at).isEqualTo(model.allowances?.fiveHour?.resetTime)
        assertThat(forecast.window.map { it.remaining }.distinct()).containsExactly(7440.0)
    }


    @Test
    fun `a falling interval across the peak boundary allocates consumption over time`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        clock.set(java.time.Instant.parse("2026-11-26T05:50:00Z"))
        api.script(GlmCall.ALLOWANCES, scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":7740"))
        graph.poller.poll(graph.store.accounts().single())
        clock.advance(Duration.ofMinutes(20))
        val model = AppModel(graph, backgroundScope)
        model.open()

        assertThat(model.forecast?.burnRate?.creditsPerHour).isWithin(0.001).of(1350.0)
    }


    @Test
    fun `the ten minute forecast changes price at the boundary and ends at refresh`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":1795688700000")
        clock.set(java.time.Instant.parse("2026-11-26T09:45:00Z"))
        api.script(GlmCall.ALLOWANCES, body.replace("\"remaining\":7440", "\"remaining\":7640"))
        graph.poller.poll(graph.store.accounts().single())
        clock.advance(Duration.ofMinutes(10))
        api.script(GlmCall.ALLOWANCES, body)
        val model = AppModel(graph, backgroundScope)
        model.open()

        val points = model.forecast!!.window
        assertThat(points.map { it.remaining }).containsExactly(7440.0, 7290.0, 7190.0, 7090.0).inOrder()
        assertThat(points.map { it.at }).containsExactly(
            java.time.Instant.parse("2026-11-26T09:55:00Z"),
            java.time.Instant.parse("2026-11-26T10:05:00Z"),
            java.time.Instant.parse("2026-11-26T10:15:00Z"),
            java.time.Instant.parse("2026-11-26T10:25:00Z"),
        ).inOrder()
    }


    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `switching accounts clears the previous account forecast while the new poll waits`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        clock.set(scenario.now.minusSeconds(600))
        api.script(GlmCall.ALLOWANCES, scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":8000"))
        graph.poller.poll(graph.store.accounts().single())
        clock.set(scenario.now)
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        assertThat(model.forecast?.burnRate).isNotNull()

        model.openAccountPage()
        model.editName("second")
        model.pasteKey("second-fake-key")
        runCurrent()
        (graph.apiFor("second-fake-key") as FakeGlmApi).delayNext(GlmCall.ALLOWANCES, 120_000)
        model.submitAccount()
        runCurrent()

        assertThat(model.account?.key).isEqualTo("second-fake-key")
        assertThat(model.forecast).isNull()
        model.close()
    }


    @Test
    fun `a long unobserved gap is not treated as a quiet half hour`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val clock = graph.clock as FixedClock
        clock.set(scenario.now.minusSeconds(7200))
        graph.poller.poll(graph.store.accounts().single())
        clock.set(scenario.now)
        val model = AppModel(graph, backgroundScope)
        model.open()

        assertThat(model.forecast?.recentActivity?.name).isEqualTo("UNKNOWN")
        assertThat(model.forecast?.burnRate).isNull()
        assertThat(model.forecast?.window).isEmpty()
    }


    @Test
    fun `credits spent and the cap establish the pace when remaining is absent`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440,", "")
        api.script(GlmCall.ALLOWANCES, body.replace("\"currentValue\":4560", "\"currentValue\":4000"))
        graph.poller.poll(graph.store.accounts().single())
        (graph.clock as FixedClock).advance(Duration.ofMinutes(30))
        api.script(GlmCall.ALLOWANCES, body)
        val model = AppModel(graph, backgroundScope)
        model.open()

        assertThat(model.forecast?.burnRate?.creditsPerHour).isWithin(0.001).of(1120.0)
        assertThat(model.forecast?.burnRate?.source?.name).isEqualTo("RECENT")
        assertThat(model.forecast?.window?.first()?.remaining).isEqualTo(7440.0)
    }

}
