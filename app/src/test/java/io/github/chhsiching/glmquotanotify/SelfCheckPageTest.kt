package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.notify.GqnNotification
import io.github.chhsiching.glmquotanotify.setup.SetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.setup.SetupStatus
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.SelfCheckFixtureReader
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import java.time.Duration
import java.time.Instant
import java.io.File
import kotlinx.coroutines.runBlocking
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.service.pollConfiguredOnce
import io.github.chhsiching.glmquotanotify.service.ResidentStart
import io.github.chhsiching.glmquotanotify.service.ResidentStartReason
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.service.ResidentRun
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelfCheckPageTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `settings opens the Self-check`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("运行自检").assertIsDisplayed()
    }

    @Test
    fun `a deliberate test reminder reaches the alerts channel`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("发送测试提醒").performScrollTo().performClick()
        compose.waitForIdle()
        val sent = (graph.notifier as RecordingNotifier).recorded.single { it.title == "测试提醒" }
        assertThat(sent.channel).isEqualTo("alerts")
        assertThat(sent.text).isEqualTo("提醒通道正常")
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `the log counts a scheduled Resident run but not the open page fetch`() {
        val scheduler = TestCoroutineScheduler()
        val residentScope = TestScope(StandardTestDispatcher(scheduler))
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = residentScope.backgroundScope)
        graph.service.start(MonitoringMode.RESIDENT)
        scheduler.runCurrent()
        (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
        scheduler.advanceTimeBy(60_000)
        scheduler.runCurrent()
        graph.service.stop()
        scheduler.runCurrent()
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("1 / 1 次").assertIsDisplayed()
        graph.service.stop()
    }

    @Test
    fun `a phone ninety seconds fast is flagged on the Self-check`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        (base.clock as FixedClock).advance(Duration.ofSeconds(90))
        (base.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi).scriptDate(GlmCall.ALLOWANCES, scenario.now)
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service, base.apiFor, resets = base.resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("时钟偏差超过 10 秒").assertIsDisplayed()
        compose.onNodeWithText("90 秒", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Self-check orders permissions before restriction watchdog and clock`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        (base.clock as FixedClock).advance(Duration.ofSeconds(90))
        (base.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi).scriptDate(GlmCall.ALLOWANCES, scenario.now)
        val restricted = mutableStateOf(true)
        val watchdog = mutableStateOf(false)
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed get() = watchdog.value
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, isBackgroundRestricted = { restricted.value }, resets = base.resets)
        val setup = object : SetupAccess {
            var status = SetupStatus(false, false, false, false)
            override fun read() = status
            override fun open(setting: SetupSetting) = Unit
        }
        var model: io.github.chhsiching.glmquotanotify.ui.AppModel? = null
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup, onModel = { model = it }) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("无法发送提醒").assertIsDisplayed()
        compose.runOnIdle { setup.status = setup.status.copy(notificationsAllowed = true); model!!.refreshSetup() }
        compose.onNodeWithText("电池优化未设置").assertIsDisplayed()
        compose.runOnIdle { setup.status = SetupStatus(true, true, true, false); model!!.refreshSetup() }
        compose.onNodeWithText("监控正被系统限制").assertIsDisplayed()
        compose.runOnIdle { restricted.value = false }
        compose.onNodeWithText("监控无法自动恢复").assertIsDisplayed()
        compose.runOnIdle { watchdog.value = true }
        compose.onNodeWithText("时钟偏差超过 10 秒").assertIsDisplayed()
    }

    @Test
    fun `refreshing setup rereads the Resident notification channel`() {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val service = object : MonitorService {
            var visible = true
            override val running = true
            override val watchdogArmed = true
            override fun notificationVisible() = visible
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, resets = base.resets)
        var model: io.github.chhsiching.glmquotanotify.ui.AppModel? = null
        compose.setContent { App(graph, darkTheme = false, onModel = { model = it }) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("通知栏显示").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { service.visible = false; model!!.refreshSetup() }
        compose.onNodeWithText("已关闭").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `reopened log shows separate day and night completions attempts and failures`() {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val dir = File("build/tmp/self-check-${System.nanoTime()}")
        val cipher = object : KeyCipher {
            override fun encrypt(plain: ByteArray) = plain
            override fun decrypt(blob: ByteArray) = blob
        }
        val first = FileAccountStore(dir, cipher)
        val account = Account("Test account", FakeGlmApi.DEFAULT_KEY)
        val night = Instant.parse("2026-11-25T17:00:00Z")
        runBlocking {
            first.addAccount(account.name, account.key)
            listOf(
                ResidentRun("one", accountId(account), night, night, Duration.ofMinutes(1), attemptedAt = night, completedAt = night, successful = true),
                ResidentRun("two", accountId(account), night.plusSeconds(60), night.plusSeconds(60), Duration.ofMinutes(1), attemptedAt = night.plusSeconds(60), completedAt = night.plusSeconds(60), successful = false),
                ResidentRun("three", accountId(account), night.plusSeconds(120), night.plusSeconds(120), Duration.ofMinutes(1)),
                ResidentRun("four", accountId(account), night.plusSeconds(8 * 3600), night.plusSeconds(8 * 3600), Duration.ofMinutes(1), attemptedAt = night.plusSeconds(8 * 3600), completedAt = night.plusSeconds(8 * 3600), successful = true),
            ).forEach { first.saveResidentRun(it) }
        }
        val store = FileAccountStore(dir, cipher)
        val resets = ResetManager(base.clock, store, base.apiFor, base.notifier)
        val poller = DefaultPoller(base.clock, store, resets, base.apiFor)
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, store, poller, base.plan, service, base.apiFor, resets = resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("3 / 4 次", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("3 / 4 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2 / 3 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2 次尝试，1 次失败，1 次未完成", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Self-check opens Setup and returns to itself`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("系统设置").performScrollTo().performClick()
        compose.onNodeWithText("后台提醒所需的系统设置").assertIsDisplayed()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("运行自检").assertIsDisplayed()
    }

    @Test
    fun `the Self-check shows the last failed fetch and actual service recoveries`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        val clock = base.clock as FixedClock
        val api = base.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        runBlocking {
            val account = base.store.accounts().single()
            base.poller.poll(account)
            clock.advance(Duration.ofMinutes(1))
            api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
            base.poller.poll(account)
            base.store.recordResidentStart(ResidentStart(clock.now().minusSeconds(30), ResidentStartReason.STICKY))
            base.store.recordResidentStart(ResidentStart(clock.now().minusSeconds(10), ResidentStartReason.WATCHDOG))
        }
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service, base.apiFor, resets = base.resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("无法更新额度").assertIsDisplayed()
        compose.onNodeWithText("自动恢复").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("被结束后重启 1，闹钟唤醒 1，开机或更新 0").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("上次失败 16:21，网络连接失败").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `rechecking performs one fresh fetch and updates the verdict`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        val api = base.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service, base.apiFor, resets = base.resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("无法更新额度").assertIsDisplayed()
        val before = api.requests.count { it.call == GlmCall.ALLOWANCES }
        api.clearFailure(GlmCall.ALLOWANCES)
        compose.onNodeWithText("重新检测").performScrollTo().performClick()
        compose.waitUntil(5_000) { api.requests.count { it.call == GlmCall.ALLOWANCES } > before }
        compose.onNodeWithText("监控在后台正常运行").performScrollTo().assertIsDisplayed()
        assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(before + 1)
    }

    @Test
    fun `On-demand Self-check explains the mode and offers Resident Setup`() {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        runBlocking { graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND) }
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("按需模式，仅打开应用时更新").assertIsDisplayed()
        compose.onNodeWithText("按需模式没有后台运行记录").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("发送测试提醒").assertCountEquals(0)
        compose.onNodeWithText("改为常驻监控").performScrollTo().performClick()
        compose.onNodeWithText("后台提醒所需的系统设置").assertIsDisplayed()
    }

    @Test
    fun `restricted verdict names the observed running time and interval`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        val account = runBlocking { base.store.accounts().single() }
        val started = scenario.now.minusSeconds(42 * 60)
        val due = scenario.now.minusSeconds(60)
        runBlocking {
            base.store.recordResidentStart(ResidentStart(started, ResidentStartReason.USER))
            base.store.saveResidentRun(ResidentRun("observed", accountId(account), due.minusSeconds(15 * 60),
                due, Duration.ofMinutes(15), attemptedAt = due, completedAt = due, successful = true))
        }
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, isBackgroundRestricted = { true }, resets = base.resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("监控正被系统限制").assertIsDisplayed()
        compose.onNodeWithText("已连续运行 42 分钟，更新间隔 15 分钟").assertIsDisplayed()
    }

    @Test
    fun `a degraded recovery fetch records an attempt and failure without inventing a planned slot`() {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = base.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
        runBlocking { pollConfiguredOnce(base.store, base.poller) }
        val service = object : MonitorService {
            override val running = false
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, isBackgroundRestricted = { true }, resets = base.resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("1 次尝试，1 次完成，1 次失败").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Self-check retains the last night interruption after its banner was consumed`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        val account = runBlocking { base.store.accounts().single() }
        val first = Instant.parse("2026-11-25T17:10:00Z")
        runBlocking {
            base.store.recordResidentPoll(account, first, Duration.ofMinutes(1))
            base.store.recordResidentPoll(account, first.plus(Duration.ofHours(3).plusMinutes(12)), Duration.ofMinutes(1))
            assertThat(base.store.takeLastNightInterruption(scenario.now)).isEqualTo(Duration.ofHours(3).plusMinutes(12))
        }
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service, base.apiFor, resets = base.resets)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("昨夜监控中断").assertIsDisplayed()
    }

    @Test
    fun `the shared normal fixture drives day and night counts on the page`() {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        runBlocking {
            SelfCheckFixtureReader.readResource("normal").seed(graph.store, graph.store.accounts().single(), scenario.now)
        }
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("1,436 / 1,440 次", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("1,436 / 1,440 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("538 / 540 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("中断 1 段，最长 4 分钟", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("中断 1 段，最长 2 分钟", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a blocked alerts channel never claims to send a test reminder`() {
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        var sent = 0
        val blocked = object : Notifier {
            override fun canPost(channel: String) = false
            override suspend fun post(notification: GqnNotification) { sent++ }
        }
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, blocked, base.store, base.poller, base.plan, service,
            base.apiFor, resets = base.resets, automatic = base.automatic)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("发送测试提醒").performScrollTo().performClick()
        compose.onNodeWithText("提醒通道未开启").performScrollTo().assertIsDisplayed()
        assertThat(sent).isEqualTo(0)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `a stopped empty account interval is not counted after Resident resumes`() {
        val scheduler = TestCoroutineScheduler()
        val residentScope = TestScope(StandardTestDispatcher(scheduler))
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), residentScope = residentScope.backgroundScope)
        val account = runBlocking { graph.store.accounts().single() }
        val clock = graph.clock as FixedClock
        graph.service.start(MonitoringMode.RESIDENT)
        scheduler.runCurrent()
        clock.advance(Duration.ofMinutes(1))
        scheduler.advanceTimeBy(60_000)
        scheduler.runCurrent()
        graph.service.stop()
        scheduler.runCurrent()
        runBlocking { graph.poller.removeAccount(account) }
        clock.advance(Duration.ofHours(3))
        scheduler.advanceTimeBy(3 * 3600_000L)
        scheduler.runCurrent()
        runBlocking { graph.store.addAccount(account.name, account.key) }
        graph.service.start(MonitoringMode.RESIDENT)
        scheduler.runCurrent()
        clock.advance(Duration.ofMinutes(1))
        scheduler.advanceTimeBy(60_000)
        scheduler.runCurrent()
        graph.service.stop()
        scheduler.runCurrent()
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("2 / 2 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        graph.service.stop()
    }

    @Test
    fun `unbounded missed slots do not invent interruption ranges`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        val account = runBlocking { base.store.accounts().single() }
        val interval = Duration.ofMinutes(1)
        fun observed(id: String, ageMinutes: Long, completed: Boolean): ResidentRun {
            val due = scenario.now.minus(Duration.ofMinutes(ageMinutes))
            return ResidentRun(id, accountId(account), due.minus(interval), due, interval,
                attemptedAt = due.takeIf { completed }, completedAt = due.takeIf { completed },
                successful = true.takeIf { completed })
        }
        runBlocking {
            listOf(observed("before", 121, true), observed("first-gap", 120, false),
                observed("between", 119, true), observed("unbounded-gap", 60, false))
                .forEach { base.store.saveResidentRun(it) }
        }
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, resets = base.resets)
        compose.setContent { App(graph, darkTheme = false) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("中断 2 段，最长 1 分钟", useUnmergedTree = true).assertIsDisplayed()
        compose.onAllNodesWithText("14:19 至 14:21", substring = true, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `the shared night fixture keeps day and night evidence consistent`() {
        val scenario = ScenarioReader.readResource("normal")
        val base = GqnGraph.fake(scenario)
        runBlocking { SelfCheckFixtureReader.readResource("night").seed(base.store, base.store.accounts().single(), scenario.now) }
        val service = object : MonitorService {
            override val running = true
            override val watchdogArmed = true
            override fun start(mode: MonitoringMode) = Unit
            override fun stop() = Unit
        }
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, service,
            base.apiFor, resets = base.resets, automatic = base.automatic)
        val setup = object : SetupAccess {
            override fun read() = SetupStatus(true, true, true, false)
            override fun open(setting: SetupSetting) = Unit
        }
        compose.setContent { App(graph, darkTheme = false, setupAccess = setup) }
        compose.onNodeWithContentDescription("设置").performClick()
        compose.onNodeWithText("后台运行").performClick()
        compose.onNodeWithText("后台运行自检").performScrollTo().performClick()
        compose.onNodeWithText("昨夜监控中断").assertIsDisplayed()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("1,161 / 1,440 次", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("1,161 / 1,440 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("261 / 540 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("中断 2 段，最长 3 小时 12 分钟", substring = true, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("最长 3 小时 12 分钟，\n前后完成：01:10 至 04:22，\n05:29 至 06:58", substring = true, useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("01:10 至 04:22", substring = true, useUnmergedTree = true).assertCountEquals(2)
        compose.onAllNodesWithText("05:29 至 06:58", substring = true, useUnmergedTree = true).assertCountEquals(2)
    }
}