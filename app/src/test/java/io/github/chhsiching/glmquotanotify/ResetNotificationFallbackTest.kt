package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.ui.AppModel
import io.github.chhsiching.glmquotanotify.ui.ResetTargetNotice
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetNotificationFallbackTest {
    @Test
    fun `missing used or expired notification targets report that the Reset changed`() = runTest {
        val cases = listOf(
            "" to Instant.parse("2026-12-22T15:59:59Z"),
            """{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":false}""" to Instant.parse("2026-12-22T15:59:59Z"),
            """{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-11-26 16:20:00","available":true}""" to Instant.parse("2026-11-26T08:20:00Z"),
        )
        for ((rows, expiry) in cases) {
            val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
            val account = graph.store.accounts().single()
            val api = graph.apiFor(account.key) as FakeGlmApi
            api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[$rows],"weekResets":[]}}""")
            val model = AppModel(graph, backgroundScope)
            model.open()
            runCurrent()
            val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", expiry)
            model.openNotification(AccountRoute(accountId(account), 1, target))
            runCurrent()
            assertThat(model.resetTargetNotice).isEqualTo(ResetTargetNotice.Changed)
            assertThat(model.resetConfirmation).isNull()
            assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
            model.close()
        }
    }

    @Test
    fun `an untrusted list is not reported as a changed Reset`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.failAlways(GlmCall.RESETS, GlmError.Throttled(null))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        model.openNotification(AccountRoute(accountId(account), 1, target))
        runCurrent()
        assertThat(model.resetTargetNotice).isEqualTo(ResetTargetNotice.Unavailable)
        assertThat(model.resetConfirmation).isNull()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

    @Test
    fun `equal expiry selection stays stable when the server returns the records in reverse order`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val first = """{"recordId":1,"grantType":"DIRECT","expireTime":"2026-12-22 23:59:59","available":true}"""
        val second = """{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}"""
        fun response(rows: String) = """{"code":200,"success":true,"data":{"fiveHourResets":[$rows],"weekResets":[]}}"""
        api.script(GlmCall.RESETS, response("$second,$first"))
        api.script(GlmCall.RESETS, response("$first,$second"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        assertThat(model.resetsInHand.map { it.record.recordId }).containsExactly(1L, 2L).inOrder()
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 2L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        model.openNotification(AccountRoute(accountId(account), 1, target))
        runCurrent()
        assertThat(model.resetTargetNotice).isEqualTo(ResetTargetNotice.Ordered(target, sameExpiry = true))
        assertThat(model.resetConfirmation).isNull()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.viewResetTargetList()
        assertThat(model.resetListTarget).isEqualTo(target)
        model.openListedReset(model.resetsInHand.last())
        assertThat(model.resetTargetNotice).isEqualTo(ResetTargetNotice.Ordered(target, sameExpiry = true))
        assertThat(model.resetConfirmation).isNull()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.viewResetTargetList()
        model.openListedReset(model.resetsInHand.first())
        assertThat(model.resetConfirmation).isEqualTo(ResetKind.FIVE_HOUR)
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.confirmReset()
        runCurrent()
        val request = api.requests.single { it.call == GlmCall.RESET_USE }
        val body = Json.parseToJsonElement(request.body!!).jsonObject
        assertThat(body.getValue("recordId").jsonPrimitive.content).isEqualTo("1")
        assertThat(body.getValue("grantType").jsonPrimitive.content).isEqualTo("DIRECT")
        model.close()
    }

    @Test
    fun `a target that expires while the notice is open is not shown as available`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-11-26 16:20:09","available":true},{"recordId":2,"grantType":"GLOBAL","expireTime":"2026-11-26 16:20:11","available":true}],"weekResets":[]}}""")
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 2L, "GLOBAL", Instant.parse("2026-11-26T08:20:11Z"))
        model.openNotification(AccountRoute(accountId(account), 1, target))
        runCurrent()
        assertThat(model.resetTargetNotice).isEqualTo(ResetTargetNotice.Ordered(target, sameExpiry = false))
        (graph.clock as FixedClock).advance(Duration.ofSeconds(5))
        model.refresh()
        runCurrent()
        model.viewResetTargetList()
        assertThat(model.resetTargetNotice).isEqualTo(ResetTargetNotice.Changed)
        assertThat(model.resetListOpen).isFalse()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }
}
