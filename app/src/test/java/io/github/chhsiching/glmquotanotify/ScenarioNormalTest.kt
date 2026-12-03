package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant

/**
 * The scenario of the prototype's state=normal: the clock, the Pro plan, the
 * allowances and reset times exactly as prototype-map.md sections 1 and 3
 * hold them (Thursday 2026-11-26 16:20:07 +08:00; 5h 7,440 left of 12,000
 * refreshing 17:42; weekly 28,200 left of 60,000 refreshing 周一 21:35; two
 * Resets expiring 12-22 23:59).
 */
class ScenarioNormalTest {

    private val scenario = ScenarioReader.readResource("normal")

    @Test
    fun `the scenario pins the prototype's frozen clock`() {
        assertThat(scenario.id).isEqualTo("normal")
        assertThat(scenario.now).isEqualTo(Instant.parse("2026-11-26T08:20:07Z"))
        assertThat(scenario.account.name).isEqualTo("小明")
        assertThat(scenario.account.plan).isEqualTo("pro")
        assertThat(scenario.events).isEmpty()
    }

    @Test
    fun `the quota payload reproduces the normal state's allowances`() = runTest {
        val fake = io.github.chhsiching.glmquotanotify.seam.FakeGlmApi(scenario)
        val allowances = (fake.allowances() as GlmResult.Ok).value
        assertThat(allowances.tier).isEqualTo(PlanTier.PRO)
        val fiveHour = allowances.fiveHour!!
        assertThat(fiveHour.usage).isEqualTo(12000.0)
        assertThat(fiveHour.remaining).isEqualTo(7440.0)
        assertThat(fiveHour.resetTime).isEqualTo(Instant.ofEpochMilli(1795686120000)) // 11-26 17:42
        val weekly = allowances.weekly!!
        assertThat(weekly.usage).isEqualTo(60000.0)
        assertThat(weekly.remaining).isEqualTo(28200.0)
        assertThat(weekly.resetTime).isEqualTo(Instant.ofEpochMilli(1796045700000)) // 11-30 21:35
    }

    @Test
    fun `the reset list carries the two Resets expiring 12-22 23_59`() = runTest {
        val fake = io.github.chhsiching.glmquotanotify.seam.FakeGlmApi(scenario)
        val resets = (fake.resets() as GlmResult.Ok).value
        assertThat(resets.fiveHourResets).hasSize(1)
        assertThat(resets.weekResets).hasSize(1)
        assertThat(resets.fiveHourResets[0].expireTime).isEqualTo("2026-12-22 23:59:59")
        assertThat(resets.weekResets[0].available).isTrue()
    }

    @Test
    fun `the fake's server date is the scenario's now`() = runTest {
        val fake = io.github.chhsiching.glmquotanotify.seam.FakeGlmApi(scenario)
        val meta = (fake.allowances() as GlmResult.Ok).meta
        assertThat(meta.serverDate).isEqualTo(Instant.parse("2026-11-26T08:20:07Z"))
        assertThat(meta.httpCode).isEqualTo(200)
    }
}
