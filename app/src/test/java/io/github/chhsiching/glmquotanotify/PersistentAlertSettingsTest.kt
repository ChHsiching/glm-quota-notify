package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.graph.UnbuiltBoundary
import io.github.chhsiching.glmquotanotify.notify.AlertThresholds
import io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert
import io.github.chhsiching.glmquotanotify.notify.PeakHoursAlert
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.io.File
import java.time.Duration
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class PersistentAlertSettingsTest {
    @Test
    fun `settings and pause survive recreating the graph`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val clock = FixedClock(scenario.now)
        val dir = File("build/tmp/alert-settings-${System.nanoTime()}")
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        fun graph(): GqnGraph {
            val store = FileAccountStore(dir, cipher)
            val notifier = RecordingNotifier()
            val api = FakeGlmApi(scenario, serverNow = clock::phoneNow)
            val apiFor = { _: String -> api }
            return GqnGraph(clock, notifier, store,
                AlertingPoller(DefaultPoller(clock, store, apiFor), AllowanceAlerts(store, notifier)),
                UnbuiltBoundary(), UnbuiltBoundary(), apiFor)
        }
        val original = graph()
        original.store.addAccount("小明", "fake-a")
        original.store.addAccount("小红", "fake-b")
        val model = AppModel(original, backgroundScope)
        model.openSettingsPage()
        runCurrent()
        model.setAlertThresholds(AlertThresholds.TWENTY_TEN)
        model.pauseAlerts()
        model.setExhaustionLead(60)
        model.setRefreshLead(15)
        model.setEveryPercent(true)
        model.setResetExpiryAlert(ResetExpiryAlert.FIFTEEN_MINUTES)
        model.setPeakHoursAlert(PeakHoursAlert.OFF)
        runCurrent()

        val restarted = graph()
        val reopened = AppModel(restarted, backgroundScope)
        reopened.openSettingsPage()
        runCurrent()
        assertThat(reopened.alertSettings.thresholds).isEqualTo(AlertThresholds.TWENTY_TEN)
        assertThat(reopened.alertSettings.pausedUntil).isEqualTo(clock.now().plusSeconds(3600))
        assertThat(reopened.alertSettings.exhaustionLeadMinutes).isEqualTo(60)
        assertThat(reopened.alertSettings.refreshLeadMinutes).isEqualTo(15)
        assertThat(reopened.alertSettings.everyPercent).isTrue()
        assertThat(reopened.alertSettings.resetExpiryAlert).isEqualTo(ResetExpiryAlert.FIFTEEN_MINUTES)
        assertThat(reopened.alertSettings.peakHoursAlert).isEqualTo(PeakHoursAlert.OFF)

        suspend fun pollAll(target: GqnGraph, left: Int) {
            target.store.accounts().forEach { account ->
                (target.apiFor(account.key) as FakeGlmApi).script(GlmCall.ALLOWANCES, allowanceResponse(left))
                target.poller.poll(account)
            }
        }
        val firstRecorder = restarted.notifier as RecordingNotifier
        pollAll(restarted, 2400)
        clock.advance(Duration.ofMinutes(59))
        pollAll(restarted, 2400)
        assertThat(firstRecorder.recorded).isEmpty()
        clock.advance(Duration.ofMinutes(1))
        pollAll(restarted, 2400)
        assertThat(firstRecorder.recorded.filter { it.title.contains("额度剩余") }.map { it.title }).containsExactly(
            "小明 5 小时额度剩余 20%", "小红 5 小时额度剩余 20%",
        ).inOrder()

        reopened.setAlertsEnabled(false)
        runCurrent()
        val mutedGraph = graph()
        val muted = AppModel(mutedGraph, backgroundScope)
        muted.openSettingsPage()
        runCurrent()
        assertThat(muted.alertSettings.enabled).isFalse()
        pollAll(mutedGraph, 0)
        val secondRecorder = mutedGraph.notifier as RecordingNotifier
        assertThat(secondRecorder.recorded).isEmpty()
        muted.setAlertsEnabled(true)
        runCurrent()
        pollAll(mutedGraph, 0)
        assertThat(secondRecorder.recorded.map { it.title }).containsExactly(
            "小明 5 小时额度已用完", "小红 5 小时额度已用完",
        ).inOrder()
    }

    private fun allowanceResponse(left: Int) = """
        {"code":200,"success":true,"data":{"level":"pro","limits":[
          {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":${12000 - left},"remaining":$left,"nextResetTime":1795686120000},
          {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":31800,"remaining":28200,"nextResetTime":1796045700000}
        ]}}
    """.trimIndent()
}
