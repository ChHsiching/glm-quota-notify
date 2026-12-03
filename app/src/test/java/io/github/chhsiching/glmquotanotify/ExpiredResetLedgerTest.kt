package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.reset.AutomaticResetPermit
import io.github.chhsiching.glmquotanotify.reset.ResetOrigin
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.seam.seedResetObservations
import java.time.Duration
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ExpiredResetLedgerTest {
    @Test
    fun `an unused Reset disappearing at its expiry contributes its observed window usage once`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":44,"grantType":"GLOBAL","expireTime":"2026-11-26 16:21:07","available":true}],"weekResets":[]}}""")
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).total).isEqualTo(14320.0)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).total).isEqualTo(14320.0)
    }

    @Test
    fun `an unused Reset retained as unavailable at expiry is recorded once`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val known = window.replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-25 09:00:00\",\"fiveHourResets\"")
        api.script(GlmCall.RESETS, known)
        graph.poller.poll(account)
        clock.advance(Duration.ofSeconds(65))
        val expired = known.replace("\"available\":true", "\"available\":false")
        api.script(GlmCall.RESETS, expired)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, expired)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
    }

    @Test
    fun `a refill or non-natural allowance reset at expiry does not become unused expiry`() = runTest {
        for (retained in listOf(false, true)) for (clockChanged in listOf(false, true)) {
            val scenario = ScenarioReader.readResource("records")
            val graph = GqnGraph.fake(scenario)
            val account = graph.store.accounts().single()
            scenario.seedSamples(graph.store, account)
            val api = graph.apiFor(account.key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            api.script(GlmCall.RESETS, window)
            graph.poller.poll(account)
            clock.advance(Duration.ofMinutes(1))
            val normal = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            val allowance = if (clockChanged)
                normal.replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":1795689720000")
            else normal.replace("\"remaining\":7440", "\"remaining\":12000")
                .replace("\"currentValue\":4560", "\"currentValue\":0")
            api.script(GlmCall.ALLOWANCES, allowance)
            api.script(GlmCall.RESETS, if (retained) window.replace("\"available\":true", "\"available\":false") else empty)
            graph.poller.poll(account)
            val waste = graph.store.wastedCredits(account, clock.now())
            assertThat(waste.expiredResets).isEqualTo(0.0)
            assertThat(waste.unknownExpiredResets).isEqualTo(0)
        }
    }

    @Test
    fun `a natural refresh at expiry leaves the Reset value unknown`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val normal = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
        val before = normal.replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":1795681267000")
        api.script(GlmCall.ALLOWANCES, before)
        api.script(GlmCall.RESETS, window)
        graph.poller.poll(account)
        clock.advance(Duration.ofSeconds(65))
        val after = normal.replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":1795699267000")
            .replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"currentValue\":4560", "\"currentValue\":0")
        api.script(GlmCall.ALLOWANCES, after)
        api.script(GlmCall.RESETS, window.replace("\"available\":true", "\"available\":false"))
        graph.poller.poll(account)
        val waste = graph.store.wastedCredits(account, clock.now())
        assertThat(waste.expiredResets).isEqualTo(0.0)
        assertThat(waste.unknownExpiredResets).isEqualTo(1)
    }

    @Test
    fun `a Weekly Reset uses cycle credits and the same id remains independent per account`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val accounts = listOf(Account("first", "fake-first"), Account("second", "fake-second"))
        val graph = GqnGraph.fake(scenario, accounts)
        val clock = graph.clock as FixedClock
        accounts.forEach { account ->
            scenario.seedSamples(graph.store, account)
            val api = graph.apiFor(account.key) as FakeGlmApi
            api.script(GlmCall.RESETS, weekly)
            graph.poller.poll(account)
        }
        clock.advance(Duration.ofMinutes(1))
        accounts.forEach { account ->
            val api = graph.apiFor(account.key) as FakeGlmApi
            api.script(GlmCall.RESETS, empty)
            graph.poller.poll(account)
            assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(31800.0)
        }
        assertThat(graph.store.wastedCredits(accounts[0], clock.now()).total).isEqualTo(41560.0)
    }

    @Test
    fun `disappearance before expiry and an unavailable record do not become expired unused`() = runTest {
        for (unavailable in listOf(false, true)) {
            val scenario = ScenarioReader.readResource("records")
            val graph = GqnGraph.fake(scenario)
            val account = graph.store.accounts().single()
            scenario.seedSamples(graph.store, account)
            val api = graph.apiFor(account.key) as FakeGlmApi
            val clock = graph.clock as FixedClock
            api.script(GlmCall.RESETS, window.replace("16:21:07", "16:22:07"))
            graph.poller.poll(account)
            clock.advance(Duration.ofMinutes(1))
            api.script(GlmCall.RESETS, if (unavailable) window.replace("16:21:07", "16:22:07").replace("true}],", "false}],") else empty)
            graph.poller.poll(account)
            clock.advance(Duration.ofMinutes(1))
            api.script(GlmCall.RESETS, empty)
            graph.poller.poll(account)
            assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(0.0)
        }
    }

    @Test
    fun `a failed list cannot establish expiry and a missing boundary reading stays unknown`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        api.script(GlmCall.RESETS, window)
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(1))
        api.failNext(GlmCall.RESETS, GlmError.Throttled(null))
        api.failNext(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(0.0)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, empty)
        api.failNext(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        graph.poller.poll(account)
        val waste = graph.store.wastedCredits(account, clock.now())
        assertThat(waste.expiredResets).isEqualTo(0.0)
        assertThat(waste.unknownExpiredResets).isEqualTo(1)
    }

    @Test
    fun `the shared historical scenario adds one evidenced expiry only to twelve weeks`() = runTest {
        val scenario = ScenarioReader.readResource("records-expired")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        scenario.seedResetObservations(graph, account)
        val current = graph.store.wastedCredits(account, scenario.now)
        val history = graph.store.wastedCredits(account, scenario.now, weeks12 = true)
        assertThat(current.expiredResets).isEqualTo(0.0)
        assertThat(history.expiredResets).isEqualTo(20400.0)
        assertThat(history.total).isEqualTo(102500.0)
    }

    @Test
    fun `a completed app use is not later counted if its id reappears`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val laterWindow = window.replace("16:21:07", "16:22:07")
        api.script(GlmCall.RESETS, laterWindow)
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESETS, laterWindow)
        api.script(GlmCall.RESETS, empty)
        val job = backgroundScope.launch { graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!) }
        runCurrent()
        clock.advance(Duration.ofSeconds(2))
        advanceTimeBy(2000)
        runCurrent()
        job.join()
        assertThat(graph.resets.observation(account).value.attempt).isNull()
        clock.advance(Duration.ofSeconds(60))
        api.script(GlmCall.RESETS, laterWindow)
        graph.poller.poll(account)
        clock.advance(Duration.ofSeconds(60))
        api.script(GlmCall.RESETS, empty)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(0.0)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `an automatic completion remains excluded if its Reset id reappears`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val laterWindow = window.replace("16:21:07", "16:22:07")
        graph.store.saveAutomaticResetEnabled(account, true)
        api.script(GlmCall.RESETS, laterWindow)
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESETS, laterWindow)
        api.script(GlmCall.RESETS, empty)
        val permit = AutomaticResetPermit(sample.fetchedAt, { true }, { true })
        val job = backgroundScope.launch {
            graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!, automatic = permit)
        }
        runCurrent()
        clock.advance(Duration.ofSeconds(2))
        advanceTimeBy(2000)
        runCurrent()
        job.join()
        assertThat(graph.resets.observation(account).value.completedOrigin).isEqualTo(ResetOrigin.AUTOMATIC)
        assertThat(graph.store.automaticResetCompletion(account)).isNotNull()
        clock.advance(Duration.ofSeconds(60))
        api.script(GlmCall.RESETS, laterWindow)
        graph.poller.poll(account)
        clock.advance(Duration.ofSeconds(60))
        api.script(GlmCall.RESETS, empty)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(0.0)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `an unknown use is never replayed or reported as unused when its list falls`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        api.script(GlmCall.RESETS, window)
        val sample = graph.poller.poll(account)
        api.script(GlmCall.RESETS, window)
        api.failNext(GlmCall.RESET_USE, GlmError.Network("timeout"))
        graph.resets.use(account, ResetKind.FIVE_HOUR, sample.allowances!!)
        assertThat(graph.resets.observation(account).value.attempt?.phase).isEqualTo(ResetPhase.IN_FLIGHT)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, empty)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(0.0)
        assertThat(graph.store.wastedCredits(account, clock.now()).unknownExpiredResets).isEqualTo(0)
        assertThat(api.requests.count { it.call == GlmCall.RESET_USE }).isEqualTo(1)
    }

    @Test
    fun `a changed external Reset time excludes a disappearance at expiry`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        api.script(GlmCall.RESETS, window.replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-25 09:00:00\",\"fiveHourResets\""))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, empty.replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-26 16:20:40\",\"fiveHourResets\""))
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(0.0)
        assertThat(graph.store.wastedCredits(account, clock.now()).unknownExpiredResets).isEqualTo(0)
    }

    @Test
    fun `a first observation with no Reset cannot establish an expiry`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        scenario.seedSamples(graph.store, account)
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, empty)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, graph.clock.now()).expiredResets).isEqualTo(0.0)
        assertThat(graph.store.wastedCredits(account, graph.clock.now()).unknownExpiredResets).isEqualTo(0)
    }

    @Test
    fun `twelve week history includes windows and expiries in its earliest completed cycle`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val now = clock.now()
        val old = now.minus(Duration.ofDays(87))
        val expiry = old.plusSeconds(60)
        val oldAllowance = io.github.chhsiching.glmquotanotify.api.Allowance(100.0, 30.0, 70.0, 70.0, old.plusSeconds(7200))
        val oldData = io.github.chhsiching.glmquotanotify.api.Allowances(null, oldAllowance, null, emptyList())
        val id = io.github.chhsiching.glmquotanotify.store.accountId(account)
        clock.set(old)
        graph.store.add(account, io.github.chhsiching.glmquotanotify.poller.Sample(old, oldData, null, id))
        val api = graph.apiFor(account.key) as FakeGlmApi
        val wall = expiry.atZone(io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE)
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":88,"grantType":"GLOBAL","expireTime":"$wall","available":true}],"weekResets":[]}}""")
        graph.resets.onPoll(account, oldData).join()
        clock.set(expiry)
        api.script(GlmCall.RESETS, empty)
        graph.resets.onPoll(account, oldData).join()
        clock.set(now)
        val weekly = io.github.chhsiching.glmquotanotify.api.Allowance(600.0, 300.0, 300.0, 50.0, now.plus(Duration.ofDays(1)))
        val current = io.github.chhsiching.glmquotanotify.api.Allowances(null, null, weekly, emptyList())
        graph.store.add(account, io.github.chhsiching.glmquotanotify.poller.Sample(now, current, null, id))

        val history = graph.store.wastedCredits(account, now, weeks12 = true)
        assertThat(history.windowRemainder).isEqualTo(30.0)
        assertThat(history.expiredResets).isEqualTo(70.0)
        assertThat(graph.store.wastedCredits(account, now).expiredResets).isEqualTo(0.0)
    }
    @Test
    fun `stable server last use and equal allowance readings establish expiry across a degraded poll`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val earlier = window.replace("16:21:07", "16:27:37")
            .replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-25 09:00:00\",\"fiveHourResets\"")
        val later = empty.replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-25 09:00:00\",\"fiveHourResets\"")
        api.script(GlmCall.RESETS, earlier)
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(15))
        api.script(GlmCall.RESETS, later)
        graph.poller.poll(account)
        val waste = graph.store.wastedCredits(account, clock.now())
        assertThat(waste.expiredResets).isEqualTo(4560.0)
        assertThat(waste.unknownExpiredResets).isEqualTo(0)
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, later)
        graph.poller.poll(account)
        assertThat(graph.store.wastedCredits(account, clock.now()).expiredResets).isEqualTo(4560.0)
    }
    @Test
    fun `a proven expiry across a natural refresh keeps its worth unknown`() = runTest {
        val scenario = ScenarioReader.readResource("records")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val earlier = window.replace("16:21:07", "16:27:37")
            .replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-25 09:00:00\",\"fiveHourResets\"")
        val later = empty.replace("\"fiveHourResets\"", "\"lastFiveHourResetTime\":\"2026-11-25 09:00:00\",\"fiveHourResets\"")
        api.script(GlmCall.RESETS, earlier)
        graph.poller.poll(account)
        clock.advance(Duration.ofHours(2))
        api.script(GlmCall.RESETS, later)
        graph.poller.poll(account)
        val waste = graph.store.wastedCredits(account, clock.now())
        assertThat(waste.expiredResets).isEqualTo(0.0)
        assertThat(waste.unknownExpiredResets).isEqualTo(1)
    }

    private val empty = """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}"""
    private val window = """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":44,"grantType":"GLOBAL","expireTime":"2026-11-26 16:21:07","available":true}],"weekResets":[]}}"""
    private val weekly = """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[{"recordId":44,"grantType":"GLOBAL","expireTime":"2026-11-26 16:21:07","available":true}]}}"""

}
