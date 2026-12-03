package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.clock.SystemClock
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter

/**
 * The fixed clock the test advances by a span, and the recording notifier.
 */
class FixedClockAndRecordingNotifierTest {

    @Test
    fun `the fixed clock starts at its instant and advances by a span`() {
        val clock = FixedClock(Instant.parse("2026-11-26T08:20:07Z"))
        assertThat(clock.now()).isEqualTo(Instant.parse("2026-11-26T08:20:07Z"))
        clock.advance(Duration.ofMinutes(81))
        assertThat(clock.now()).isEqualTo(Instant.parse("2026-11-26T09:41:07Z"))
        clock.set(Instant.parse("2026-11-26T08:00:00Z"))
        assertThat(clock.now()).isEqualTo(Instant.parse("2026-11-26T08:00:00Z"))
    }

    @Test
    fun `the fixed clock formats the reset time as the prototype shows it`() {
        // The frozen scenario clock reads 16:20:07; the 5h window's refresh
        // is 17:42 in the display zone (UTC+8), the prototype's own label.
        val clock = FixedClock(Instant.parse("2026-11-26T08:20:07Z"))
        val hm = DateTimeFormatter.ofPattern("HH:mm").withZone(DISPLAY_ZONE)
        assertThat(hm.format(clock.now())).isEqualTo("16:20")
        assertThat(hm.format(Instant.ofEpochMilli(1795686120000))).isEqualTo("17:42")
    }

    @Test
    fun `the system clock reads the machine's time`() {
        val before = Instant.now()
        val now = SystemClock().now()
        val after = Instant.now()
        assertThat(now).isAtLeast(before)
        assertThat(now).isAtMost(after)
    }

    @Test
    fun `the recording notifier records channel, title, text and actions`() = runTest {
        val notifier = RecordingNotifier()
        notifier.post(
            GqnNotification(
                channel = "alerts",
                title = "5 小时额度剩余 9%",
                text = "按当前速度，预计 16:56 用完，比重置早 45 分钟",
                actions = listOf(io.github.chhsiching.glmquotanotify.notify.NotificationAction("使用重置额度", io.github.chhsiching.glmquotanotify.notify.NotificationDestination.Monitor)),
            ),
        )
        notifier.post(GqnNotification(channel = "resident", title = "额度监控运行中", text = "62% 17:42 重置"))
        assertThat(notifier.recorded).hasSize(2)
        assertThat(notifier.recorded[0].channel).isEqualTo("alerts")
        assertThat(notifier.recorded[0].title).isEqualTo("5 小时额度剩余 9%")
        assertThat(notifier.recorded[0].text).contains("比重置早 45 分钟")
        assertThat(notifier.recorded[0].actions.map { it.label }).containsExactly("使用重置额度")
        assertThat(notifier.recorded[1].actions).isEmpty()
    }
}
