package io.github.chhsiching.glmquotanotify

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.setup.SetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.setup.SetupStatus
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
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
        compose.onNodeWithText("3 / 4 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2 / 3 次", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("2 次尝试，1 次失败", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithText("网络连接失败", substring = true).performScrollTo().assertIsDisplayed()
    }
}