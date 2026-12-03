package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PeakAndFailureAlertsTest {
    @Test
    fun `weekday peak notice fires once at the configured lead`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val clock = graph.clock as FixedClock
        val account = graph.store.accounts().single()
        val notifier = graph.notifier as RecordingNotifier
        clock.set(Instant.parse("2026-11-26T05:49:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).doesNotContain("10 分钟后进入高峰时段")
        clock.set(Instant.parse("2026-11-26T05:50:00Z"))
        graph.poller.poll(account)
        graph.poller.poll(account)
        val notices = notifier.recorded.filter { it.title == "10 分钟后进入高峰时段" }
        assertThat(notices).hasSize(1)
        assertThat(notices.single().channel).isEqualTo("notices")
        assertThat(notices.single().text).isEqualTo("按标准积分消耗，持续到 18:00")
        assertThat(notices.single().accountId).isEqualTo(io.github.chhsiching.glmquotanotify.store.accountId(account))
    }
    @Test
    fun `a fresh monitor hours after peak end does not issue a stale notice`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        clock.set(Instant.parse("2026-11-26T14:00:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).doesNotContain("高峰时段已结束")
        clock.set(Instant.parse("2026-11-27T10:00:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "高峰时段已结束" }).isEqualTo(1)
    }
    @Test
    fun `the peak end preview fixture emits its notice`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("alert-peakend"))
        graph.poller.poll(graph.store.accounts().single())
        assertThat((graph.notifier as RecordingNotifier).recorded.map { it.title }).contains("高峰时段已结束")
    }

    @Test
    fun `two consecutive failures notify once until an answer`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        graph.poller.poll(account)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).doesNotContain("无法更新额度")
        graph.poller.poll(account)
        graph.poller.poll(account)
        val failures = notifier.recorded.filter { it.title == "无法更新额度" }
        assertThat(failures).hasSize(1)
        assertThat(failures.single().channel).isEqualTo("alerts")
        assertThat(failures.single().actions.map { it.label }).containsExactly("重试")
        api.clearFailure(GlmCall.ALLOWANCES)
        graph.poller.poll(account)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        graph.poller.poll(account)
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "无法更新额度" }).isEqualTo(2)
    }
    @Test
    fun `a refused key alerts only once until it is changed`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val old = graph.store.accounts().single()
        val api = graph.apiFor(old.key) as FakeGlmApi
        val notifier = graph.notifier as RecordingNotifier
        api.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        graph.poller.poll(old)
        graph.poller.poll(old)
        api.clearFailure(GlmCall.ALLOWANCES)
        graph.poller.poll(old)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        graph.poller.poll(old)
        val refused = notifier.recorded.filter { it.title == "Key 已失效" }
        assertThat(refused).hasSize(1)
        assertThat(refused.single().text).isEqualTo("令牌已过期或验证不正确")
        assertThat(refused.single().actions).isEmpty()
        assertThat(graph.poller.replaceAccount(old, old.name, "new-fake-key")).isTrue()
        val replacement = graph.store.accounts().single()
        (graph.apiFor(replacement.key) as FakeGlmApi).failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        graph.poller.poll(replacement)
        assertThat(notifier.recorded.count { it.title == "Key 已失效" }).isEqualTo(2)
    }
    @Test
    fun `peak choices follow weekdays and do not repeat delayed events`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        val off = graph.store.alertSettings().copy(peakHoursAlert = io.github.chhsiching.glmquotanotify.notify.PeakHoursAlert.OFF)
        graph.store.saveAlertSettings(off)
        clock.set(Instant.parse("2026-11-27T05:30:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.map { it.title }).doesNotContain("30 分钟后进入高峰时段")
        graph.store.saveAlertSettings(off.copy(peakHoursAlert = io.github.chhsiching.glmquotanotify.notify.PeakHoursAlert.THIRTY_MINUTES))
        clock.set(Instant.parse("2026-11-27T05:29:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-27T05:30:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-27T05:55:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-27T10:00:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-27T11:05:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-28T05:30:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-29T10:00:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-30T05:29:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "30 分钟后进入高峰时段" }).isEqualTo(1)
        assertThat(notifier.recorded.count { it.title == "高峰时段已结束" }).isEqualTo(1)
        graph.store.saveAlertSettings(graph.store.alertSettings().copy(pausedUntil = Instant.parse("2026-11-30T05:31:00Z")))
        clock.set(Instant.parse("2026-11-30T05:30:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "30 分钟后进入高峰时段" }).isEqualTo(1)
        clock.set(Instant.parse("2026-11-30T05:31:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "30 分钟后进入高峰时段" }).isEqualTo(2)
    }
    @Test
    fun `failure counts and names belong to each account`() = runTest {
        val first = io.github.chhsiching.glmquotanotify.store.Account("小明", "first-fake")
        val second = io.github.chhsiching.glmquotanotify.store.Account("工作机", "second-fake")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        for (account in listOf(first, second)) {
            (graph.apiFor(account.key) as FakeGlmApi).failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        }
        graph.poller.poll(first)
        graph.poller.poll(second)
        graph.poller.poll(second)
        val notifier = graph.notifier as RecordingNotifier
        assertThat(notifier.recorded.filter { it.title.contains("额度无法更新") }.map { it.title })
            .containsExactly("工作机额度无法更新")
        graph.poller.poll(first)
        val failures = notifier.recorded.filter { it.title.contains("额度无法更新") }
        assertThat(failures.map { it.title }).containsExactly("工作机额度无法更新", "小明额度无法更新").inOrder()
        assertThat(failures.map { it.accountId }).containsExactly(
            io.github.chhsiching.glmquotanotify.store.accountId(second),
            io.github.chhsiching.glmquotanotify.store.accountId(first),
        ).inOrder()
    }
    @Test
    fun `a delayed older sample never repeats an already delivered peak event`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        val notifier = graph.notifier as RecordingNotifier
        clock.set(Instant.parse("2026-11-26T05:50:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-27T05:50:00Z"))
        graph.poller.poll(account)
        clock.set(Instant.parse("2026-11-26T05:51:00Z"))
        graph.poller.poll(account)
        assertThat(notifier.recorded.count { it.title == "10 分钟后进入高峰时段" }).isEqualTo(2)
    }
    @Test
    fun `poll alerts respect mode settings and notification permission`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val clock = graph.clock as FixedClock
        clock.set(Instant.parse("2026-11-26T05:50:00Z"))
        val api = graph.apiFor(account.key) as FakeGlmApi
        val recorder = RecordingNotifier()
        var permission = true
        val platform = object : io.github.chhsiching.glmquotanotify.notify.Notifier {
            override fun canPost(channel: String) = permission
            override suspend fun post(notification: io.github.chhsiching.glmquotanotify.notify.GqnNotification) = recorder.post(notification)
        }
        val poller = io.github.chhsiching.glmquotanotify.poller.AlertingPoller(
            io.github.chhsiching.glmquotanotify.poller.DefaultPoller(clock, graph.store, graph.apiFor),
            io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts(graph.store, platform),
        )
        graph.store.saveMonitoringMode(io.github.chhsiching.glmquotanotify.service.MonitoringMode.ON_DEMAND)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        poller.poll(account)
        poller.poll(account)
        api.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
        poller.poll(account)
        graph.store.saveMonitoringMode(io.github.chhsiching.glmquotanotify.service.MonitoringMode.RESIDENT)
        graph.store.saveAlertSettings(graph.store.alertSettings().copy(enabled = false))
        poller.poll(account)
        graph.store.saveAlertSettings(graph.store.alertSettings().copy(enabled = true))
        permission = false
        poller.poll(account)
        assertThat(recorder.recorded).isEmpty()
        permission = true
        poller.poll(account)
        assertThat(recorder.recorded.map { it.title }).containsExactly("Key 已失效", "10 分钟后进入高峰时段").inOrder()
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        poller.poll(account)
        poller.poll(account)
        assertThat(recorder.recorded.count { it.title == "无法更新额度" }).isEqualTo(1)
    }
}
