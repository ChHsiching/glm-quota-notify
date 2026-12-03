package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.format.DateTimeFormatter

/**
 * One test drives the three seam pieces together and asserts on what was
 * recorded: the fake api answers the scenario, the fixed clock formats the
 * reset time of the answer, and the notification that leaves through the
 * recording notifier carries both — plus the request record the fake kept.
 * This is the shape every later ticket's test takes.
 */
class SeamTogetherTest {

    @Test
    fun `a poll over the seam produces the recorded alert and the recorded request`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val api = FakeGlmApi(scenario)
        val clock = FixedClock(scenario.now)
        val notifier = RecordingNotifier()
        val hm = DateTimeFormatter.ofPattern("HH:mm").withZone(io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE)

        // the poll: read the allowances and say what the screen would say
        val result = api.allowances()
        val allowances = (result as GlmResult.Ok).value
        val fiveHour = allowances.fiveHour!!
        val remainingPct = 100 - fiveHour.percentageUsed!!.toInt()
        val resetAt = hm.format(fiveHour.resetTime!!)

        notifier.post(
            GqnNotification(
                channel = "shade",
                title = "5 小时额度剩余 $remainingPct%",
                text = "$resetAt 重置",
            ),
        )

        // what was recorded: the notification (channel, title, text, actions)
        assertThat(notifier.recorded).hasSize(1)
        val alert = notifier.recorded[0]
        assertThat(alert.channel).isEqualTo("shade")
        assertThat(alert.title).isEqualTo("5 小时额度剩余 62%")
        assertThat(alert.text).isEqualTo("17:42 重置")
        assertThat(alert.actions).isEmpty()

        // what was recorded: the request the fake received (path, headers, query)
        assertThat(api.requests).hasSize(1)
        val request = api.requests[0]
        assertThat(request.call.toString()).isEqualTo("ALLOWANCES")
        assertThat(request.path).isEqualTo("/api/monitor/usage/quota/limit")
        assertThat(request.headers["Authorization"]).isEqualTo(FakeGlmApi.DEFAULT_KEY)
        assertThat(request.headers["Accept-Language"]).isEqualTo("zh-CN")

        // the clock is the scenario's frozen instant
        assertThat(clock.now()).isEqualTo(scenario.now)
    }
}
