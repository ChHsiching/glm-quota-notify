package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AlertThresholds
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import java.time.Duration
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AlertSettingsTest {
    @Test
    fun `the selected thresholds drive both scarcity alerts`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        model.openSettingsPage()
        model.setAlertThresholds(AlertThresholds.TWENTY_TEN)
        runCurrent()
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        listOf(31, 30, 21, 20, 11, 10).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val alerts = (graph.notifier as RecordingNotifier).recorded.filter { it.title.contains("额度剩余") }
        assertThat(alerts.map { it.title }).containsExactly("5 小时额度剩余 20%", "5 小时额度剩余 10%").inOrder()
        assertThat(alerts.map { it.channel }).containsExactly("notices", "alerts").inOrder()
    }

    @Test
    fun `one hour pause silences both accounts across poller restart`() = runTest {
        val accounts = listOf(Account("小明", "fake-a"), Account("小红", "fake-b"))
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts)
        val model = AppModel(graph, backgroundScope)
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        model.openSettingsPage()
        runCurrent()
        model.pauseAlerts()
        runCurrent()
        val restarted = AlertingPoller(DefaultPoller(clock, graph.store, graph.apiFor), AllowanceAlerts(graph.store, notifier))
        suspend fun pollAll() {
            accounts.forEach { account ->
                (graph.apiFor(account.key) as FakeGlmApi).script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
                restarted.poll(account)
            }
        }
        pollAll()
        clock.advance(Duration.ofMinutes(59))
        pollAll()
        assertThat(notifier.recorded).isEmpty()
        clock.advance(Duration.ofMinutes(1))
        pollAll()
        assertThat(notifier.recorded.filter { it.title.contains("额度剩余") }.map { it.title }).containsExactly(
            "小明 5 小时额度剩余 30%", "小红 5 小时额度剩余 30%",
        ).inOrder()
    }

    @Test
    fun `turning alerts off silences both allowances and turning them on restores them`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        model.openSettingsPage()
        runCurrent()
        model.setAlertsEnabled(false)
        runCurrent()
        api.script(GlmCall.ALLOWANCES, allowanceResponse(0, 0))
        graph.poller.poll(account)
        assertThat(notifier.recorded).isEmpty()
        model.setAlertsEnabled(true)
        runCurrent()
        api.script(GlmCall.ALLOWANCES, allowanceResponse(0, 0))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).containsExactly("5 小时额度已用完", "每周额度已用完").inOrder()
    }

    @Test
    fun `a one hour exhaustion lead warns at the selected time`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        model.openSettingsPage()
        runCurrent()
        model.setExhaustionLead(60)
        runCurrent()
        clock.set(java.time.Instant.parse("2026-11-26T08:00:00Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(7200, 28200))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(29))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(4880, 28200))
        graph.poller.poll(account)
        assertThat(notifier.recorded.none { it.title.contains("后用完") }).isTrue()
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(4800, 28200))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).contains("5 小时额度 1 小时后用完")
    }

    @Test
    fun `each observed percent below fifteen can be announced once`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.FIFTEEN_ONLY)
        model.setEveryPercent(true)
        runCurrent()
        listOf(16, 15, 14, 14, 13, 11, 11).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val notices = (graph.notifier as RecordingNotifier).recorded.filter { it.channel == "notices" }
        assertThat(notices.map { it.title }).containsExactly(
            "5 小时额度剩余 14%", "5 小时额度剩余 13%", "5 小时额度剩余 11%",
        ).inOrder()
    }

    @Test
    fun `the natural refresh alert uses the selected lead`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        model.openSettingsPage()
        runCurrent()
        model.setRefreshLead(60)
        runCurrent()
        clock.set(java.time.Instant.parse("2026-11-26T08:41:59Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(7440, 28200))
        graph.poller.poll(account)
        assertThat(notifier.recorded.none { it.title.contains("后重置") }).isTrue()
        clock.advance(Duration.ofSeconds(1))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(7440, 28200))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).contains("5 小时额度 1 小时后重置")
    }

    @Test
    fun `per percent notices also use percentage only allowance responses`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.FIFTEEN_ONLY)
        model.setEveryPercent(true)
        runCurrent()
        listOf(84, 85, 86, 87).forEach { used ->
            api.script(GlmCall.ALLOWANCES, """{"code":200,"success":true,"data":{"limits":[{"type":"TOKENS_LIMIT","unit":3,"percentage":$used}]}}""")
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val notices = (graph.notifier as RecordingNotifier).recorded.filter { it.channel == "notices" }
        assertThat(notices.map { it.title }).containsExactly("5 小时额度剩余 14%", "5 小时额度剩余 13%").inOrder()
    }

    @Test
    fun `an urgent threshold replaces the same percent notice but later declines still notify`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.TWENTY_TEN)
        model.setEveryPercent(true)
        runCurrent()
        listOf(11, 10, 11, 10, 9).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val recorded = (graph.notifier as RecordingNotifier).recorded
        assertThat(recorded.filter { it.title == "5 小时额度剩余 10%" }.map { it.channel }).containsExactly("alerts")
        assertThat(recorded.filter { it.title == "5 小时额度剩余 9%" }.map { it.channel }).containsExactly("notices")
    }

    @Test
    fun `a blocked urgent channel still allows per percent notices`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val recorded = graph.notifier as RecordingNotifier
        val platform = object : Notifier {
            override fun canPost(channel: String) = channel != "alerts"
            override suspend fun post(notification: GqnNotification) { recorded.post(notification) }
        }
        val poller = AlertingPoller(DefaultPoller(clock, graph.store, graph.apiFor), AllowanceAlerts(graph.store, platform))
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.TWENTY_TEN)
        model.setEveryPercent(true)
        runCurrent()
        listOf(21, 20, 11, 10, 9).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        assertThat(recorded.recorded.filter { it.title == "5 小时额度剩余 10%" }.map { it.channel }).containsExactly("notices")
        assertThat(recorded.recorded.filter { it.title == "5 小时额度剩余 9%" }.map { it.channel }).containsExactly("notices")
    }

    @Test
    fun `a first threshold notice also satisfies the same observed percent`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.TWENTY_TEN)
        model.setEveryPercent(true)
        runCurrent()
        listOf(21, 14, 13).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val recorded = graph.notifier as RecordingNotifier
        assertThat(recorded.recorded.filter { it.title == "5 小时额度剩余 14%" }.map { it.channel }).containsExactly("notices")
        assertThat(recorded.recorded.filter { it.title == "5 小时额度剩余 13%" }.map { it.channel }).containsExactly("notices")
    }

    @Test
    fun `a skipped urgent threshold suppresses only the observed percent`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.TWENTY_TEN)
        model.setEveryPercent(true)
        runCurrent()
        listOf(21, 20, 11, 9, 8).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val recorded = graph.notifier as RecordingNotifier
        assertThat(recorded.recorded.filter { it.title == "5 小时额度剩余 9%" }.map { it.channel }).containsExactly("alerts")
        assertThat(recorded.recorded.filter { it.title == "5 小时额度剩余 8%" }.map { it.channel }).containsExactly("notices")
    }

    private fun allowanceResponse(window: Int, weekly: Int) = """
        {"code":200,"success":true,"data":{"level":"pro","limits":[
          {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":${12000 - window},"remaining":$window,"nextResetTime":1795686120000},
          {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":${60000 - weekly},"remaining":$weekly,"nextResetTime":1796045700000}
        ]}}
    """.trimIndent()
}
