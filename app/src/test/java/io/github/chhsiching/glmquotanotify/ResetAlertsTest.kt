package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import java.time.Duration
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

}
