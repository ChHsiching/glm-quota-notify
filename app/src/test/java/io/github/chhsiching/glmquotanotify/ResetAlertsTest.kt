package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ResetAlertsTest {
    @Test
    fun `a newly obtained Reset alerts once without spending it`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        graph.poller.poll(account)
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        graph.poller.poll(account)
        graph.poller.poll(account)
        val obtained = notifier.recorded.filter { it.title == "获得 1 次重置额度" }
        assertThat(obtained).hasSize(2)
        assertThat(obtained.map { it.channel }).containsExactly("alerts", "alerts")
        assertThat(obtained.flatMap { it.actions }.map { it.label }).containsExactly("使用", "使用")
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }
    @Test
    fun `an available Reset nearing expiry alerts once`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        graph.poller.poll(account)
        graph.poller.poll(account)
        val expiry = notifier.recorded.filter { it.title == "重置额度 42 分钟后过期" }
        assertThat(expiry).hasSize(1)
        assertThat(expiry.single().channel).isEqualTo("alerts")
        assertThat(expiry.single().actions.map { it.label }).containsExactly("使用")
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `an expiry alert targets its Reset confirmation`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        graph.poller.poll(account)
        val alert = (graph.notifier as RecordingNotifier).recorded.single { it.title == "重置额度 42 分钟后过期" }
        assertThat(alert.actions.single().destination)
            .isNotEqualTo(io.github.chhsiching.glmquotanotify.notify.NotificationDestination.Monitor)
    }

    @Test
    fun `the urgent allowance alert offers the useful Reset in hand`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-low15"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}""")
        graph.poller.poll(account)
        val alert = (graph.notifier as RecordingNotifier).recorded.single { it.channel == "alerts" && it.title == "5 小时额度剩余 9%" }
        assertThat(alert.actions.map { it.label }).containsExactly("使用重置额度")
        assertThat(alert.actions.single().destination).isEqualTo(
            io.github.chhsiching.glmquotanotify.notify.NotificationDestination.ResetConfirmation(
                io.github.chhsiching.glmquotanotify.reset.ResetKind.FIVE_HOUR, 1L, "GLOBAL",
                java.time.Instant.parse("2026-12-22T15:59:59Z"),
            ),
        )
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `fifteen minute choice and pause defer expiry until alerts are allowed`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        val settings = graph.store.alertSettings().copy(
            resetExpiryAlert = io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert.FIFTEEN_MINUTES,
        )
        graph.store.saveAlertSettings(settings)
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }).isEmpty()
        clock.advance(Duration.ofMinutes(27))
        graph.store.saveAlertSettings(settings.copy(pausedUntil = clock.now().plusSeconds(60)))
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }).isEmpty()
        clock.advance(Duration.ofMinutes(1))
        graph.poller.poll(account)
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }.map { it.title })
            .containsExactly("重置额度 14 分钟后过期")
        assertThat(notifier.recorded.none { it.title == "获得 1 次重置额度" }).isTrue()
    }

    @Test
    fun `forecast and exhaustion alerts offer their matching useful Reset`() = runTest {
        for ((scenario, title) in listOf(
            "alert-pace" to "5 小时额度 18 分钟后用完",
            "alert-out" to "5 小时额度已用完",
        )) {
            val graph = GqnGraph.fake(ScenarioReader.readResource(scenario))
            val account = graph.store.accounts().single()
            graph.poller.poll(account)
            val notification = (graph.notifier as RecordingNotifier).recorded.single { it.title == title }
            assertThat(notification.actions.map { it.label }).containsExactly("使用重置额度")
            assertThat((notification.actions.single().destination as io.github.chhsiching.glmquotanotify.notify.NotificationDestination.ResetConfirmation).kind)
                .isEqualTo(io.github.chhsiching.glmquotanotify.reset.ResetKind.FIVE_HOUR)
            assertThat((graph.apiFor(account.key) as FakeGlmApi).requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        }
    }

    @Test
    fun `a recreated reader does not repeat a Reset event after a failed list read`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        val sample = graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(1))
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "获得 1 次重置额度" }).isEqualTo(2)
        clock.advance(Duration.ofMinutes(1))
        api.failNext(GlmCall.RESETS, io.github.chhsiching.glmquotanotify.api.GlmError.Throttled(null))
        graph.poller.poll(account)
        val recreated = io.github.chhsiching.glmquotanotify.reset.ResetManager(graph.clock, graph.store, graph.apiFor, graph.notifier)
        clock.advance(Duration.ofMinutes(1))
        recreated.onPoll(account, sample.allowances)
        assertThat(notifier.recorded.count { it.title == "获得 1 次重置额度" }).isEqualTo(2)
    }

    @Test
    fun `mode and alert settings silence Reset events until enabled`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        val settings = graph.store.alertSettings()
        graph.store.saveMonitoringMode(io.github.chhsiching.glmquotanotify.service.MonitoringMode.ON_DEMAND)
        graph.poller.poll(account)
        graph.store.saveMonitoringMode(io.github.chhsiching.glmquotanotify.service.MonitoringMode.RESIDENT)
        graph.store.saveAlertSettings(settings.copy(enabled = false))
        graph.poller.poll(account)
        graph.store.saveAlertSettings(settings.copy(resetExpiryAlert = io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert.OFF))
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }).isEmpty()
        graph.store.saveAlertSettings(settings)
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }.map { it.title })
            .containsExactly("重置额度 42 分钟后过期")
    }

    @Test
    fun `expiry notices identify each account using the prototype wording`() = runTest {
        val first = io.github.chhsiching.glmquotanotify.store.Account("小明", "fake-first")
        val second = io.github.chhsiching.glmquotanotify.store.Account("dev-key", "fake-second")
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"), listOf(first, second))
        graph.poller.poll(first)
        graph.poller.poll(second)
        val notifications = (graph.notifier as RecordingNotifier).recorded.filter { it.title == "重置额度 42 分钟后过期" }
        assertThat(notifications.map { it.text }).containsExactly(
            "小明的5 小时额度重置，可恢复 4,560 积分",
            "dev-key 的5 小时额度重置，可恢复 4,560 积分",
        )
        assertThat(notifications.map { it.accountId }).containsExactly(
            io.github.chhsiching.glmquotanotify.store.accountId(first),
            io.github.chhsiching.glmquotanotify.store.accountId(second),
        )
    }

    @Test
    fun `a Reset absent from a successful list does not get an expiry alert`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        graph.store.saveAlertSettings(graph.store.alertSettings().copy(
            resetExpiryAlert = io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert.FIFTEEN_MINUTES,
        ))
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(28))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
        graph.poller.poll(account)
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }).isEmpty()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

    @Test
    fun `a different Reset kind does not appear on an exhausted allowance alert`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-out"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}]}}""")
        graph.poller.poll(account)
        val alert = (graph.notifier as RecordingNotifier).recorded.single { it.title == "5 小时额度已用完" }
        assertThat(alert.actions).isEmpty()
        assertThat(alert.contentDestination).isEqualTo(io.github.chhsiching.glmquotanotify.notify.NotificationDestination.Monitor)
    }

    @Test
    fun `a Reset that expires during its list read cannot produce an alert`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("resetexp"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        clock.advance(Duration.ofMinutes(41))
        api.delayNext(GlmCall.RESETS, 250)
        graph.poller.poll(account)
        clock.advance(Duration.ofMinutes(2))
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.withTimeout(3_000) {
                graph.resets.observation(account).first { it.trusted }
            }
        }
        assertThat(graph.store.alertProgress(account, "reset:FIVE_HOUR:1")).isNull()
        assertThat(notifier.recorded.filter { it.title.contains("后过期") }).isEmpty()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
    }

}
