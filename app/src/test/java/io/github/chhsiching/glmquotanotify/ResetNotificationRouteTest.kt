package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.ui.AppModel
import java.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ResetNotificationRouteTest {
    @Test
    fun `the notification opens the matching account confirmation without spending`() = runTest {
        val first = Account("first", "fake-first")
        val second = Account("second", "fake-second")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        model.openNotification(AccountRoute(accountId(second), 1, target))
        runCurrent()
        assertThat(model.account).isEqualTo(second)
        assertThat(model.resetConfirmation).isEqualTo(ResetKind.FIVE_HOUR)
        val api = graph.apiFor(second.key) as FakeGlmApi
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.cancelResetConfirmation()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }
    @Test
    fun `an older notification never substitutes a different earliest Reset`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        (graph.clock as io.github.chhsiching.glmquotanotify.seam.FixedClock).advance(java.time.Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":3,"grantType":"GLOBAL","expireTime":"2026-11-26 16:50:00","available":true},{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}""")
        model.openNotification(AccountRoute(accountId(account), 1, target))
        runCurrent()
        assertThat(model.resetConfirmation).isNull()
        assertThat(model.resetTargetNotice).isEqualTo(io.github.chhsiching.glmquotanotify.ui.ResetTargetNotice.Ordered(target, sameExpiry = false))
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

    @Test
    fun `a changed record after confirmation is never sent`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        model.openNotification(AccountRoute(accountId(account), 1, target))
        runCurrent()
        assertThat(model.resetConfirmation).isEqualTo(ResetKind.FIVE_HOUR)
        (graph.clock as io.github.chhsiching.glmquotanotify.seam.FixedClock).advance(java.time.Duration.ofMinutes(1))
        api.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[{"recordId":3,"grantType":"GLOBAL","expireTime":"2026-11-26 16:50:00","available":true},{"recordId":1,"grantType":"GLOBAL","expireTime":"2026-12-22 23:59:59","available":true}],"weekResets":[]}}""")
        model.refresh()
        runCurrent()
        model.confirmReset()
        runCurrent()
        assertThat(model.resetConfirmation).isNull()
        assertThat(model.resetTargetNotice).isEqualTo(io.github.chhsiching.glmquotanotify.ui.ResetTargetNotice.Ordered(target, sameExpiry = false))
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

    @Test
    fun `a cold Reset notification validates once without spending`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        model.openNotification(AccountRoute(accountId(account), 1, target))
        model.open()
        runCurrent()
        assertThat(model.resetConfirmation).isEqualTo(ResetKind.FIVE_HOUR)
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

    @Test
    fun `a notification does not open confirmation after its gain becomes zero`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val body = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            .replace("\"remaining\":7440", "\"remaining\":12000")
            .replace("\"currentValue\":4560", "\"currentValue\":0")
            .replace("\"percentage\":38", "\"percentage\":0")
        api.script(GlmCall.ALLOWANCES, body)
        val target = NotificationDestination.ResetConfirmation(ResetKind.FIVE_HOUR, 1L, "GLOBAL", Instant.parse("2026-12-22T15:59:59Z"))
        model.openNotification(AccountRoute(accountId(account), 1, target))
        runCurrent()
        assertThat(model.resetConfirmation).isNull()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

    @Test
    fun `a Monitor notification dismisses Reset overlays for the selected account`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val account = graph.store.accounts().single()
        val api = graph.apiFor(account.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        model.openResetConfirmation(ResetKind.FIVE_HOUR)
        assertThat(model.resetConfirmation).isEqualTo(ResetKind.FIVE_HOUR)
        model.openNotification(AccountRoute(accountId(account), 1, NotificationDestination.Monitor))
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
        assertThat(model.resetConfirmation).isNull()

        model.openResetList()
        assertThat(model.resetListOpen).isTrue()
        model.openNotification(AccountRoute(accountId(account), 2, NotificationDestination.Monitor))
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
        assertThat(model.resetListOpen).isFalse()
        assertThat(api.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

    @Test
    fun `Monitor notifications switch accounts and dismiss Reset overlays without spending`() = runTest {
        val first = Account("first", "fake-first")
        val second = Account("second", "fake-second")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        model.openResetConfirmation(ResetKind.FIVE_HOUR)
        assertThat(model.resetConfirmation).isEqualTo(ResetKind.FIVE_HOUR)
        model.openNotification(AccountRoute(accountId(second), 1, NotificationDestination.Monitor))
        runCurrent()
        assertThat(model.account).isEqualTo(second)
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
        assertThat(model.resetConfirmation).isNull()

        model.openResetList()
        assertThat(model.resetListOpen).isTrue()
        model.openNotification(AccountRoute(accountId(first), 2, NotificationDestination.Monitor))
        runCurrent()
        assertThat(model.account).isEqualTo(first)
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
        assertThat(model.resetListOpen).isFalse()
        assertThat(firstApi.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        assertThat(secondApi.requests.none { it.call == GlmCall.RESET_USE }).isTrue()
        model.close()
    }

}
