package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import java.time.Duration
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AllowanceAlertsTest {
    @Test
    fun `the window reports each scarcity tier once during a decline`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        listOf(31, 30, 29, 15, 14).forEach { left ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(left * 120, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val alerts = (graph.notifier as RecordingNotifier).recorded.filter { it.title.contains("额度剩余") }
        assertThat(alerts.map { it.title }).containsExactly("5 小时额度剩余 30%", "5 小时额度剩余 15%").inOrder()
        assertThat(alerts.map { it.channel }).containsExactly("notices", "alerts").inOrder()
    }

    @Test
    fun `the weekly cycle reports scarcity exhaustion and recovery once at their transitions`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        listOf(18600, 9000, 0, 0, 60000, 60000).forEach { weekly ->
            api.script(GlmCall.ALLOWANCES, allowanceResponse(7440, weekly))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(10))
        }
        val alerts = (graph.notifier as RecordingNotifier).recorded.filter { it.channel == "alerts" }
        assertThat(alerts.map { it.title }).containsExactly(
            "每周额度剩余 15%", "每周额度已用完", "每周额度已重置",
        ).inOrder()
        assertThat(alerts.last().text).isEqualTo("新额度已可用")
    }
    @Test
    fun `a refresh with credits left is announced at thirty minutes and only once`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        clock.set(java.time.Instant.parse("2026-11-26T09:11:59Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(7440, 28200))
        graph.poller.poll(account)
        assertThat(notifier.recorded.none { it.title.contains("后重置") }).isTrue()
        clock.advance(Duration.ofSeconds(1))
        repeat(2) {
            api.script(GlmCall.ALLOWANCES, allowanceResponse(7440, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(1))
        }
        val notice = notifier.recorded.single { it.title.contains("后重置") }
        assertThat(notice.channel).isEqualTo("notices")
        assertThat(notice.title).isEqualTo("5 小时额度 30 分钟后重置")
        assertThat(notice.text).isEqualTo("剩余 7,440 积分未使用")
    }
    @Test
    fun `the forecast warns thirty minutes before exhaustion only once`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        clock.set(java.time.Instant.parse("2026-11-26T08:00:00Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(29))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(1860, 28200))
        graph.poller.poll(account)
        assertThat(notifier.recorded.none { it.title.contains("后用完") }).isTrue()
        clock.advance(Duration.ofMinutes(1))
        repeat(2) {
            api.script(GlmCall.ALLOWANCES, allowanceResponse(1800, 28200))
            graph.poller.poll(account)
        }
        val warning = notifier.recorded.single { it.title.contains("后用完") }
        assertThat(warning.channel).isEqualTo("alerts")
        assertThat(warning.title).isEqualTo("5 小时额度 30 分钟后用完")
        assertThat(warning.text).isEqualTo("比重置早 42 分钟")
    }
    @Test
    fun `an idle window stays flat while the weekly forecast and scarcity notices continue`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        val historyPoller = DefaultPoller(clock, graph.store, graph.apiFor)
        clock.set(java.time.Instant.parse("2026-11-26T07:00:00Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(4200, 30000))
        historyPoller.poll(account)
        clock.advance(Duration.ofMinutes(30))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(600, 30000))
        historyPoller.poll(account)
        clock.advance(Duration.ofMinutes(30))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(600, 600))
        graph.poller.poll(account)

        val forecastWarnings = notifier.recorded.filter { it.title.contains("后用完") }
        assertThat(forecastWarnings.map { it.title }).containsExactly("每周额度 10 分钟后用完")
        assertThat(notifier.recorded.map { it.title }).containsAtLeast(
            "5 小时额度剩余 5%", "每周额度剩余 1%",
        )
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(60, 540))
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后用完") }.map { it.title }).containsExactly(
            "每周额度 10 分钟后用完", "5 小时额度 4 分钟后用完",
        ).inOrder()
    }
    @Test
    fun `a tier remains sent after a restart and is available in the next window`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        clock.set(java.time.Instant.parse("2026-11-26T09:40:00Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
        graph.poller.poll(account)
        val restarted = AlertingPoller(DefaultPoller(clock, graph.store, graph.apiFor), AllowanceAlerts(graph.store, notifier))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
        restarted.poll(account)
        assertThat(notifier.recorded.count { it.title == "5 小时额度剩余 30%" }).isEqualTo(1)
        clock.advance(Duration.ofMinutes(3))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200, 1795704120000))
        restarted.poll(account)
        assertThat(notifier.recorded.count { it.title == "5 小时额度剩余 30%" }).isEqualTo(2)
    }
    @Test
    fun `the shared prototype scenarios produce their notification content`() = runTest {
        val examples = listOf(
            listOf("low30", "notices", "5 小时额度剩余 28%", "按当前速度，重置时剩 15%"),
            listOf("low15", "alerts", "5 小时额度剩余 9%", "按当前速度，预计 16:56 用完，比重置早 45 分钟"),
            listOf("pace", "alerts", "5 小时额度 18 分钟后用完", "比重置早 1 小时 3 分钟"),
            listOf("out", "alerts", "5 小时额度已用完", "29 分钟后重置"),
            listOf("weeklow", "alerts", "每周额度剩余 6%", "按当前速度，预计 17:38 用完"),
            listOf("weekout", "alerts", "每周额度已用完", "1 天 5 小时后重置"),
            listOf("resetsoon", "notices", "5 小时额度 25 分钟后重置", "剩余 4,560 积分未使用"),
            listOf("recovered", "alerts", "5 小时额度已重置", "新额度已可用"),
        )
        for ((id, channel, title, text) in examples) {
            val graph = GqnGraph.fake(ScenarioReader.readResource("alert-$id"))
            val account = graph.store.accounts().single()
            if (id == "recovered") {
                val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
                api.script(GlmCall.ALLOWANCES, allowanceResponse(0, 42600))
                graph.poller.poll(account)
            }
            graph.poller.poll(account)
            val matches = (graph.notifier as RecordingNotifier).recorded.filter { it.channel == channel && it.title == title }
            assertThat(matches.map { it.text }).containsExactly(text)
            if (id in setOf("low15", "pace", "out", "weeklow", "weekout")) {
                assertThat(matches.single().actions.map { it.label }).containsExactly("使用重置额度")
            } else {
                assertThat(matches.single().actions).isEmpty()
            }
        }
    }
    @Test
    fun `the weekly forecast also warns at the thirty minute lead`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        clock.set(java.time.Instant.parse("2026-11-26T08:00:00Z"))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(11000, 3600))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(29))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(9260, 1860))
        graph.poller.poll(account)
        assertThat(notifier.recorded.none { it.title == "每周额度 30 分钟后用完" }).isTrue()
        clock.advance(Duration.ofMinutes(1))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(9200, 1800))
        graph.poller.poll(account)
        val warning = notifier.recorded.single { it.title == "每周额度 30 分钟后用完" }
        assertThat(warning.channel).isEqualTo("alerts")
    }
    @Test
    fun `each account receives its own named scarcity alert`() = runTest {
        val accounts = listOf(Account("小明", "fake-a"), Account("138 0013 8000", "fake-b"))
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts)
        val clock = graph.clock as FixedClock
        for (account in accounts) {
            val api = graph.apiFor(account.key) as FakeGlmApi
            api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
            graph.poller.poll(account)
            clock.advance(Duration.ofSeconds(1))
        }
        val notices = (graph.notifier as RecordingNotifier).recorded.filter { it.channel == "notices" }
        assertThat(notices.map { it.title }).containsExactly(
            "小明 5 小时额度剩余 30%", "138 0013 8000 5 小时额度剩余 30%",
        ).inOrder()
        assertThat(notices.map { it.accountId }).containsExactly(
            "9f74e4efee8db5b6f712ce92b9d23d665400532944ca73333d6d5db561268006",
            "d33c1391a5a10e4e3ebc460d51d5ee50ab6959ef3084971715990c5ebd0e5e5f",
        ).inOrder()
    }
    @Test
    fun `an alert waits for notification permission instead of being marked sent`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val recorded = graph.notifier as RecordingNotifier
        var allowed = false
        val platform = object : Notifier {
            override fun canPost(channel: String): Boolean = allowed
            override suspend fun post(notification: GqnNotification) {
                if (allowed) recorded.post(notification)
            }
        }
        val poller = AlertingPoller(DefaultPoller(clock, graph.store, graph.apiFor), AllowanceAlerts(graph.store, platform))
        api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
        poller.poll(account)
        assertThat(recorded.recorded).isEmpty()
        allowed = true
        api.script(GlmCall.ALLOWANCES, allowanceResponse(3600, 28200))
        poller.poll(account)
        assertThat(recorded.recorded.map { it.title }).containsExactly("5 小时额度剩余 30%")
    }
    private fun allowanceResponse(window: Int, weekly: Int, windowReset: Long = 1795686120000) = """
        {"code":200,"success":true,"data":{"level":"pro","limits":[
          {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":${12000 - window},"remaining":$window,"nextResetTime":$windowReset},
          {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":${60000 - weekly},"remaining":$weekly,"nextResetTime":1796045700000}
        ]}}
    """.trimIndent()
}
