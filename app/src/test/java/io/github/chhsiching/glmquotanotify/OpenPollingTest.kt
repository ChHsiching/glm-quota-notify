package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Duration
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OpenPollingTest {
    @Test
    fun `an open monitor polls every minute with 31 percent left`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":8280,"remaining":3720,"percentage":69,"nextResetTime":1795686120000},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        clock.advance(Duration.ofSeconds(59))
        advanceTimeBy(59_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)

        clock.advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }

    @Test
    fun `an open monitor polls every ten seconds with 30 percent left`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":8400,"remaining":3600,"percentage":70,"nextResetTime":1795686120000},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        clock.advance(Duration.ofSeconds(9))
        advanceTimeBy(9_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        clock.advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }

    @Test
    fun `an open monitor polls every ten seconds ten minutes before a refresh`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        clock.set(java.time.Instant.parse("2026-11-26T09:32:00Z"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        clock.advance(Duration.ofSeconds(10))
        advanceTimeBy(10_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }

    @Test
    fun `a restricted phone keeps the normal cadence while the app is open`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope, isRestricted = { true })
        model.open()
        runCurrent()
        clock.advance(Duration.ofSeconds(59))
        advanceTimeBy(59_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        clock.advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }

    @Test
    fun `a manual refresh that reaches 30 percent starts the ten second cadence`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        clock.advance(Duration.ofSeconds(10))
        advanceTimeBy(10_000)
        api.script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":8400,"remaining":3600,"percentage":70,"nextResetTime":1795686120000},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        model.refresh()
        runCurrent()
        clock.advance(Duration.ofSeconds(9))
        advanceTimeBy(9_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        clock.advance(Duration.ofSeconds(1))
        advanceTimeBy(1_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(3)
    }

    @Test
    fun `frequent allowance polling does not read the Reset list`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":8400,"remaining":3600,"percentage":70,"nextResetTime":1795686120000},
              {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"percentage":53,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        val clock = graph.clock as FixedClock
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        clock.advance(Duration.ofSeconds(10))
        advanceTimeBy(10_000)
        runCurrent()

        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(api.requests.none { it.call == GlmCall.RESETS }).isTrue()
    }
}
