package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RecordHistoryTest {
    @Test
    fun `polls build window and cycle records and count a window cut short`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val firstEnd = Instant.parse("2026-11-25T09:00:00Z")
        val secondEnd = Instant.parse("2026-11-25T11:00:00Z")
        val thirdEnd = Instant.parse("2026-11-26T11:00:00Z")
        val weekEnd = Instant.parse("2026-11-30T00:00:00Z")
        suspend fun poll(at: String, windowEnd: Instant, windowLeft: Int, weekLeft: Int) {
            clock.set(Instant.parse(at))
            api.script(GlmCall.ALLOWANCES, payload(windowEnd, windowLeft, weekEnd, weekLeft))
            graph.poller.poll(account)
        }
        poll("2026-11-25T04:00:00Z", firstEnd, 800, 5000)
        poll("2026-11-25T05:00:00Z", firstEnd, 400, 4700)
        poll("2026-11-25T06:00:00Z", secondEnd, 900, 4600)
        poll("2026-11-26T06:00:00Z", thirdEnd, 700, 4000)

        val records = graph.store.records(account, clock.now())
        val windows = records.filter { it.kind == PeriodKind.FIVE_HOUR }.sortedBy { it.start }
        assertThat(windows).hasSize(3)
        assertThat(windows[0].start).isEqualTo(Instant.parse("2026-11-25T04:00:00Z"))
        assertThat(windows[0].end).isEqualTo(Instant.parse("2026-11-25T06:00:00Z"))
        assertThat(windows[0].remaining).isEqualTo(400.0)
        assertThat(windows[0].pace).isEqualTo(400.0)
        assertThat(windows[1].remaining).isEqualTo(900.0)
        assertThat(windows[2].inProgress).isTrue()
        val cycle = records.single { it.kind == PeriodKind.WEEKLY }
        assertThat(cycle.start).isEqualTo(Instant.parse("2026-11-23T00:00:00Z"))
        assertThat(cycle.end).isEqualTo(weekEnd)
        assertThat(cycle.pace!!).isWithin(.0001).of(38.46153846)
        assertThat(cycle.remaining).isEqualTo(4000.0)
        assertThat(cycle.used).isEqualTo(2000.0)
        assertThat(graph.store.wastedCredits(account, clock.now()).windowRemainder).isEqualTo(1300.0)
    }

    @Test
    fun `a reset time correction without a refill does not create waste`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val weekEnd = Instant.parse("2026-11-30T00:00:00Z")
        clock.set(Instant.parse("2026-11-25T04:00:00Z"))
        api.script(GlmCall.ALLOWANCES, payload(Instant.parse("2026-11-25T09:00:00Z"), 800, weekEnd, 5000))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-25T05:00:00Z"))
        api.script(GlmCall.ALLOWANCES, payload(Instant.parse("2026-11-25T09:30:00Z"), 700, weekEnd, 4900))
        graph.poller.poll(account)

        val windows = graph.store.records(account, clock.now()).filter { it.kind == PeriodKind.FIVE_HOUR }
        assertThat(windows).hasSize(1)
        assertThat(windows.single().remaining).isEqualTo(700.0)
        assertThat(graph.store.wastedCredits(account, clock.now()).windowRemainder).isEqualTo(0.0)
    }
    @Test
    fun `twelve week ledger includes completed cycles and excludes the current cycle`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)

        val ledger = graph.store.wastedCredits(account, scenario.now, weeks12 = true)
        assertThat(ledger.used).isEqualTo(639300.0)
        assertThat(ledger.granted).isEqualTo(720000.0)
        assertThat(ledger.cycleRemainder).isEqualTo(80700.0)
        assertThat(ledger.windowRemainder).isEqualTo(1400.0)
    }
    @Test
    fun `a stale reset time after expiry does not change the ended window`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val end = Instant.parse("2026-11-25T09:00:00Z")
        val weekEnd = Instant.parse("2026-11-30T00:00:00Z")
        suspend fun poll(at: String, left: Int) {
            clock.set(Instant.parse(at))
            api.script(GlmCall.ALLOWANCES, payload(end, left, weekEnd, 5000))
            graph.poller.poll(account)
        }
        poll("2026-11-25T04:00:00Z", 800)
        poll("2026-11-25T08:59:00Z", 400)
        poll("2026-11-25T09:01:00Z", 100)

        val window = graph.store.records(account, clock.now()).single { it.kind == PeriodKind.FIVE_HOUR }
        assertThat(window.end).isEqualTo(end)
        assertThat(window.remaining).isEqualTo(400.0)
        assertThat(graph.store.wastedCredits(account, clock.now()).windowRemainder).isEqualTo(400.0)
    }
    @Test
    fun `a refill with no new window time closes the preceding window`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val end = Instant.parse("2026-11-25T09:00:00Z")
        val weekEnd = Instant.parse("2026-11-30T00:00:00Z")
        clock.set(Instant.parse("2026-11-25T04:00:00Z"))
        api.script(GlmCall.ALLOWANCES, payload(end, 400, weekEnd, 5000))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-25T05:00:00Z"))
        api.script(GlmCall.ALLOWANCES, """{"code":200,"data":{"level":"pro","limits":[
            {"unit":3,"usage":1000,"remaining":1000,"currentValue":0},
            {"unit":6,"usage":6000,"remaining":5000,"currentValue":1000,"nextResetTime":${weekEnd.toEpochMilli()}}
        ]}}""")
        graph.poller.poll(account)

        val window = graph.store.records(account, clock.now()).single { it.kind == PeriodKind.FIVE_HOUR }
        assertThat(window.end).isEqualTo(clock.now())
        assertThat(window.remaining).isEqualTo(400.0)
        assertThat(graph.store.wastedCredits(account, clock.now()).windowRemainder).isEqualTo(400.0)
    }
    private fun payload(windowEnd: Instant, windowLeft: Int, weekEnd: Instant, weekLeft: Int): String =
        """{"code":200,"data":{"level":"pro","limits":[
          {"unit":3,"usage":1000,"remaining":$windowLeft,"currentValue":${1000-windowLeft},"nextResetTime":${windowEnd.toEpochMilli()}},
          {"unit":6,"usage":6000,"remaining":$weekLeft,"currentValue":${6000-weekLeft},"nextResetTime":${weekEnd.toEpochMilli()}}
        ]}}"""
}
