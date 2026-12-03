package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.poller.Sample
import kotlinx.coroutines.CompletableDeferred
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.store.accountId
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MultiAccountTest {
    @Test
    fun `an account failure does not prevent another account from being polled`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        firstApi.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("refused"))

        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        assertThat(secondApi.requests.any { it.call == GlmCall.ALLOWANCES }).isTrue()
        assertThat(model.refused).isEqualTo("refused")
        assertThat(graph.store.latestSuccessful(second)?.allowances).isNotNull()
    }

    @Test
    fun `every account continues polling while the monitor is open`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("138 0013 8000", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        (graph.clock as io.github.chhsiching.glmquotanotify.seam.FixedClock).advance(java.time.Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()

        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }


    @Test
    fun `opening waits until the selected accounts monitor is ready`() = runTest {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = base.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        val gate = CompletableDeferred<Unit>()
        val delayedStore = object : Store by base.store {
            override suspend fun latestSuccessful(account: Account): Sample? {
                if (api.requests.any { it.call == GlmCall.ALLOWANCES }) gate.await()
                return base.store.latestSuccessful(account)
            }
        }
        val graph = GqnGraph(base.clock, base.notifier, delayedStore, base.poller, base.plan,
            base.service, base.apiFor, resets = base.resets)
        val model = AppModel(graph, backgroundScope)
        val opening = backgroundScope.launch { model.open() }
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        assertThat(opening.isCompleted).isFalse()

        gate.complete(Unit)
        runCurrent()
        assertThat(opening.isCompleted).isTrue()
        (graph.clock as io.github.chhsiching.glmquotanotify.seam.FixedClock).advance(java.time.Duration.ofMinutes(1))
        advanceTimeBy(60_000)
        runCurrent()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
    }

    @Test
    fun `deleting an account waits for its in-flight poll and discards its samples`() = runTest {
        val first = Account("小明", "first-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first))
        val api = graph.apiFor(first.key) as FakeGlmApi
        api.delayNext(GlmCall.ALLOWANCES, 3_000)
        backgroundScope.launch { graph.poller.poll(first) }
        runCurrent()
        val removal = backgroundScope.launch { graph.poller.removeAccount(first) }
        runCurrent()
        assertThat(removal.isCompleted).isFalse()
        advanceTimeBy(3_000)
        runCurrent()

        assertThat(removal.isCompleted).isTrue()
        assertThat(graph.store.accounts()).isEmpty()
        assertThat(graph.store.history(first).first()).isEmpty()
        val requestCount = api.requests.count { it.call == GlmCall.ALLOWANCES }
        graph.poller.poll(first)
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(requestCount)
    }

    @Test
    fun `selection survives reopening and duplicate keys are refused`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val model = AppModel(graph, backgroundScope)
        model.open()
        model.selectAccount(second)
        runCurrent()
        model.close()
        val reopened = AppModel(graph, backgroundScope)
        reopened.open()
        runCurrent()
        assertThat(reopened.account).isEqualTo(second)
        reopened.openAccountPage()
        reopened.editName("重复")
        reopened.pasteKey(first.key)
        assertThat(reopened.form.canSubmit).isFalse()
        assertThat(reopened.form.note).isEqualTo(AppModel.FormNote.Warn("Key 已存在"))
    }

    @Test
    fun `an alert uses the renamed account and keeps its routing identity`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        assertThat(graph.store.renameAccount(first, "新名称")).isTrue()
        (graph.apiFor(first.key) as FakeGlmApi).script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"unit":3,"usage":12000,"currentValue":8400,"remaining":3600,"nextResetTime":1795686120000},
              {"unit":6,"usage":60000,"currentValue":31800,"remaining":28200,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        graph.poller.poll(first)
        val notice = (graph.notifier as RecordingNotifier).recorded.first { it.title.contains("额度剩余") }
        assertThat(notice.title).isEqualTo("新名称 5 小时额度剩余 30%")
        assertThat(notice.accountId).isEqualTo(accountId(first))
    }

    @Test
    fun `removing the selected account restores the remaining account failure`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        (graph.apiFor(second.key) as FakeGlmApi).failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("second refused"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()

        model.editAccount(first)
        model.askToRemoveAccount()
        model.confirmAccountRemoval()
        runCurrent()

        assertThat(model.account).isEqualTo(second)
        assertThat(model.refused).isEqualTo("second refused")
    }

    @Test
    fun `a slow account does not delay another accounts first or scheduled sample`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        firstApi.delayNext(GlmCall.ALLOWANCES, 30_000)
        secondApi.script(GlmCall.ALLOWANCES, """
            {"code":200,"success":true,"data":{"level":"pro","limits":[
              {"unit":3,"usage":12000,"currentValue":10800,"remaining":1200,"nextResetTime":1795686120000},
              {"unit":6,"usage":60000,"currentValue":31800,"remaining":28200,"nextResetTime":1796045700000}
            ]}}
        """.trimIndent())
        val model = AppModel(graph, backgroundScope)
        val opening = backgroundScope.launch { model.open() }
        runCurrent()
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
        assertThat(opening.isCompleted).isFalse()

        (graph.clock as io.github.chhsiching.glmquotanotify.seam.FixedClock).advance(java.time.Duration.ofSeconds(10))
        advanceTimeBy(10_000)
        runCurrent()
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
        assertThat(opening.isCompleted).isFalse()
    }

    @Test
    fun `removing a slow account does not block another accounts poll`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        (graph.apiFor(first.key) as FakeGlmApi).delayNext(GlmCall.ALLOWANCES, 30_000)
        backgroundScope.launch { graph.poller.poll(first) }
        runCurrent()
        val removal = backgroundScope.launch { graph.poller.removeAccount(first) }
        runCurrent()
        val otherPoll = backgroundScope.launch { graph.poller.poll(second) }
        runCurrent()

        assertThat(removal.isCompleted).isFalse()
        assertThat(otherPoll.isCompleted).isTrue()
        assertThat(graph.store.latestSuccessful(second)?.allowances).isNotNull()
    }

    @Test
    fun `a verified replacement key is saved while the account is monitored`() = runTest {
        val original = Account("小明", "first-test-key")
        val key = "replacement-test-key-0123456789"
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(original))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        model.editAccount(original)
        model.replaceKey()
        model.pasteKey(key)
        runCurrent()
        assertThat(model.form.canSubmit).isTrue()

        model.submitAccount()
        runCurrent()

        assertThat(graph.store.accounts()).containsExactly(Account("小明", key))
        assertThat(graph.store.latestSuccessful(original)).isNotNull()
        assertThat(graph.store.latestSuccessful(Account("小明", key))).isNotNull()
    }

    @Test
    fun `retry from an open activity polls the intended account immediately`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val firstApi = graph.apiFor(first.key) as FakeGlmApi
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        val beforeFirst = firstApi.requests.count { it.call == GlmCall.ALLOWANCES }
        val beforeSecond = secondApi.requests.count { it.call == GlmCall.ALLOWANCES }
        model.openNotification(io.github.chhsiching.glmquotanotify.ui.AccountRoute(
            accountId(second), 1, io.github.chhsiching.glmquotanotify.notify.NotificationDestination.Retry,
        ))
        runCurrent()
        assertThat(model.account).isEqualTo(second)
        assertThat(firstApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(beforeFirst)
        assertThat(secondApi.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(beforeSecond + 1)
    }
    @Test
    fun `opening a refused key notification edits its account without retrying`() = runTest {
        val first = Account("小明", "first-test-key")
        val second = Account("工作机", "second-test-key")
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), listOf(first, second))
        val model = AppModel(graph, backgroundScope)
        val secondApi = graph.apiFor(second.key) as FakeGlmApi
        model.openNotification(io.github.chhsiching.glmquotanotify.ui.AccountRoute(
            accountId(second), 1, io.github.chhsiching.glmquotanotify.notify.NotificationDestination.EditAccount,
        ))
        model.open()
        runCurrent()
        assertThat(model.screen).isEqualTo(AppModel.Screen.ACCOUNT)
        assertThat(model.form.editing).isEqualTo(second)
        assertThat(secondApi.requests.filter { it.call == GlmCall.ALLOWANCES }).isEmpty()
    }
    @Test
    fun `a monitor notification returns a stopped activity to its account monitor`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val model = AppModel(graph, backgroundScope)
        model.open()
        runCurrent()
        val account = graph.store.accounts().single()
        model.openSettingsPage()
        model.close()
        model.openNotification(io.github.chhsiching.glmquotanotify.ui.AccountRoute(
            accountId(account), 1, io.github.chhsiching.glmquotanotify.notify.NotificationDestination.Monitor,
        ))
        model.open()
        runCurrent()
        assertThat(model.screen).isEqualTo(AppModel.Screen.MONITOR)
    }
}
