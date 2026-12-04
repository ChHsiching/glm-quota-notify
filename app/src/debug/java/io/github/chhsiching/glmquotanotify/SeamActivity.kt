package io.github.chhsiching.glmquotanotify

import android.os.Bundle
import android.content.Intent
import androidx.core.content.ContextCompat
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.service.ResidentForegroundService
import android.app.NotificationManager
import android.util.Log
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.seam.SetupFixtureReader
import io.github.chhsiching.glmquotanotify.seam.SelfCheckFixtureReader
import io.github.chhsiching.glmquotanotify.setup.SetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.seam.seedSamples
import io.github.chhsiching.glmquotanotify.seam.seedResetAttempt
import io.github.chhsiching.glmquotanotify.seam.seedResetObservations
import io.github.chhsiching.glmquotanotify.seam.seedAutomaticCompletion
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.SettingsSection
import io.github.chhsiching.glmquotanotify.store.Account
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The on-device runner of the debug build: it takes the intent extra
 * `scenario` (a scenario id from the repository's scenarios/ folder), builds
 * the fake graph from it, and shows the same App() the launcher shows. It
 * follows the system theme like the app, so a shoot sets the device's night
 * mode and font scale. It is not a launcher entry.
 *
 * For the screens of ticket #4 it takes the prototype's own address as
 * extras, named in the README:
 *  - `open=account&acc=empty|new|invalid` — the first-run screens: no stored
 *    account; `new` and `invalid` open the account page (the invalid one in
 *    the state a refused verification leaves);
 *  - `fail=allowances:key` — the dead-key state: the open poll answers with
 *    the scenario's numbers, then the key is refused and the runner drives
 *    one refresh, as the owner's 刷新 would.
 */
class SeamActivity : ComponentActivity() {

    private val runnerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val notification = intent.getStringExtra("notif")
        val scenarioId = intent.getStringExtra(EXTRA_SCENARIO) ?: notification?.takeUnless { it == "fgs" || it == "test" }?.let { "alert-$it" } ?: "normal"
        val fixture = ScenarioReader.readAsset(assets, scenarioId)
        val scenario = if (scenarioId in setOf("auto-screen-settings", "auto-screen-completed", "auto-screen-exp")) {
            val history = ScenarioReader.readAsset(assets, "curve-normal").events
            fixture.copy(events = history + fixture.events.filterNot { "windowRemaining" in it.change })
        } else fixture
        val open = intent.getStringExtra(EXTRA_OPEN)
        val accountCount = intent.getStringExtra("accounts")?.toIntOrNull()?.coerceIn(1, 3)
        val section = intent.getStringExtra("sec")
        val mode = intent.getStringExtra("mode")
        val state = intent.getStringExtra("state")
        val setup = intent.getStringExtra("setup")
        val setupAccess = if (open == "onboard" || open == "health" || notification == "test") {
            val variant = when {
                open == "health" || notification == "test" -> "normal"
                setup == "pending" -> "pending"
                state == "degraded" -> "degraded"
                else -> "normal"
            }
            val status = SetupFixtureReader.readAsset(assets, variant)
            object : SetupAccess {
                override fun read() = status
                override fun open(setting: SetupSetting) = Unit
            }
        } else null
        val acc = intent.getStringExtra(EXTRA_ACC)
        val fail = intent.getStringExtra(EXTRA_FAIL)
        val measure = intent.getStringExtra("zm")
        val grouping = intent.getStringExtra("zby")
        val tab = intent.getStringExtra("ztab")
        val waste = intent.getStringExtra("zwaste")
        val range = intent.getStringExtra("zrange")
        val step = intent.getStringExtra("zstep")?.toIntOrNull() ?: 0
        val firstRun = open == "account" && (acc == "empty" || acc == "new" || acc == "invalid")
        val baseGraph = when {
            firstRun -> GqnGraph.fake(scenario, accounts = emptyList(), isRestricted = { state == "degraded" })
            accountCount != null -> {
                val fixtures = listOf(
                    Account("小明", "5f2c-fake-account-key-xR7t"),
                    Account("138 0013 8000", "9d1e-fake-account-key-xk4Q"),
                    Account("dev-key", "c07a-fake-account-key-xXz2"),
                ).take(accountCount)
                val readings = fixtures.associate { account ->
                    account.key to ScenarioReader.readAsset(assets, "multi-account", account.name)
                }
                GqnGraph.fake(scenario, fixtures, readings, isRestricted = { state == "degraded" })
            }
            else -> GqnGraph.fake(scenario, isRestricted = { state == "degraded" })
        }
        val graph = if (open == "health" || notification == "test") {
            val service = object : MonitorService {
                override val managesPolling = notification == "test"
                override val running = true
                override val watchdogArmed = true
                override fun start(mode: MonitoringMode) = Unit
                override fun stop() = Unit
            }
            GqnGraph(baseGraph.clock, baseGraph.notifier, baseGraph.store, baseGraph.poller, baseGraph.plan,
                service, baseGraph.apiFor, baseGraph.isBackgroundRestricted, baseGraph.resets, baseGraph.automatic)
        } else baseGraph
        if (mode == "ondemand") runBlocking { graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND) }
        if (open == "health" && mode != "ondemand") runBlocking {
            val variant = when (state) { "night" -> "night"; "degraded" -> "degraded"; else -> "normal" }
            SelfCheckFixtureReader.readAsset(assets, variant).seed(graph.store, graph.store.accounts().single(), scenario.now)
            (graph.clock as FixedClock).advance(java.time.Duration.ofSeconds(2))
        }
        if (notification == "autoreset") {
            val account = runBlocking { graph.store.accounts().single() }
            val fake = graph.apiFor(account.key) as FakeGlmApi
            val list = scenario.account.payloads.getValue(GlmCall.RESETS).toString()
            val allowance = scenario.account.payloads.getValue(GlmCall.ALLOWANCES).toString()
            fake.script(GlmCall.RESETS, list)
            fake.script(GlmCall.RESETS, list)
            fake.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
            fake.script(GlmCall.ALLOWANCES, allowance)
            fake.script(GlmCall.ALLOWANCES, allowance.replace("\"remaining\":1080", "\"remaining\":12000")
                .replace("\"currentValue\":10920", "\"currentValue\":0")
                .replace("\"nextResetTime\":1795686120000", "\"nextResetTime\":null"))
            runBlocking { graph.store.saveAutomaticResetEnabled(account, true) }
        }
        if (notification == "failed" || notification == "badkey") {
            val fake = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
            if (notification == "failed") {
                val clock = graph.clock as FixedClock
                clock.set(scenario.now.minusSeconds(12 * 60))
                runBlocking { graph.poller.poll(graph.store.accounts().single()) }
                clock.set(scenario.now)
                fake.failAlways(GlmCall.ALLOWANCES, GlmError.Network("fixture offline"))
                runBlocking { graph.poller.poll(graph.store.accounts().single()) }
            } else {
                fake.failAlways(GlmCall.ALLOWANCES, GlmError.KeyRefused("令牌已过期或验证不正确"))
            }
        }
        if (state == "night" && open != "health") runBlocking {
            val endDate = scenario.now.atZone(io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE).toLocalDate()
            val first = endDate.atTime(1, 10).atZone(io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE).toInstant()
            val account = graph.store.accounts().firstOrNull() ?: return@runBlocking
            graph.store.recordResidentPoll(account, first, java.time.Duration.ofMinutes(1))
            graph.store.recordResidentPoll(account, first.plus(java.time.Duration.ofHours(3).plusMinutes(12)), java.time.Duration.ofMinutes(1))
        }
        if (notification == "resetgot") {
            val fake = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
            val clock = graph.clock as FixedClock
            clock.set(scenario.now.minusSeconds(61))
            fake.script(GlmCall.RESETS, """{"code":200,"success":true,"data":{"fiveHourResets":[],"weekResets":[]}}""")
            runBlocking { graph.poller.poll(graph.store.accounts().single()) }
            clock.set(scenario.now)
        }
        if (notification != null) {
            getSystemService(NotificationManager::class.java).cancelAll()
            if (notification == "recovered") {
                (graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi).script(GlmCall.ALLOWANCES, """
                    {"code":200,"success":true,"data":{"level":"pro","limits":[
                      {"type":"CREDIT_LIMIT","unit":3,"number":5,"usage":12000,"currentValue":12000,"remaining":0,"nextResetTime":1795686120000},
                      {"type":"CREDIT_LIMIT","unit":6,"number":1,"usage":60000,"currentValue":17400,"remaining":42600,"nextResetTime":1796045700000}
                    ]}}
                """.trimIndent())
            }
        }
        if (scenarioId == "stale") (graph.clock as FixedClock).set(scenario.now.minusSeconds(12 * 60))
        if (!firstRun && scenario.events.isNotEmpty()) {
            runBlocking {
                val account = graph.store.accounts().first()
                scenario.seedSamples(graph.store, account)
                scenario.seedResetObservations(graph, account)
                scenario.seedResetAttempt(graph.store, account)
                scenario.seedAutomaticCompletion(graph.store, account)
            }
        }
        val notificationExtras = if (notification != null && notification != "fgs" &&
            intent.getBooleanExtra(EXTRA_NOTIFICATION_ROUTE, false)) {
            MainActivityGraph.install(graph)
        } else null
        if (notification == "fgs" || notification == "test") {
            AndroidNotifier(applicationContext)
            ResidentForegroundService.graphProvider = { graph }
            ContextCompat.startForegroundService(this, Intent(this, ResidentForegroundService::class.java))
            if (notification == "fgs") runnerScope.launch {
                repeat(100) {
                    if (graph.store.accounts().firstOrNull()?.let { graph.store.latestSuccessful(it) } != null) {
                        delay(1_500)
                        Log.i("GqnPreview", "posted:fgs")
                        return@launch
                    }
                    delay(50)
                }
            }
        }
        setContent {
            App(
                graph,
                setupAccess = setupAccess,
                onModel = { model ->
                    if (open == "onboard") model.openSetupPage()
                    if (open == "health") {
                        runnerScope.launch {
                            repeat(200) {
                                if (model.hasAccount && model.refreshedAt != null) {
                                    model.openSelfCheckPage()
                                    Log.i("GqnPreview", "health-ready")
                                    return@launch
                                }
                                delay(50)
                            }
                        }
                    }
                    if (notification == "test") model.sendSelfCheckNotification()
                    if (accountCount != null) {
                        runnerScope.launch {
                            repeat(400) {
                                val opened = when (open) {
                                    "menu" -> model.accountMenuOpen
                                    "account" -> model.screen == io.github.chhsiching.glmquotanotify.ui.AppModel.Screen.ACCOUNT
                                    else -> true
                                }
                                if (model.accounts.size == accountCount && model.accountSamples.size == accountCount &&
                                    model.dailyUsage != null && opened) {
                                    Log.i("GqnPreview", "accounts-ready:$accountCount:${open.orEmpty()}")
                                    return@launch
                                }
                                delay(100)
                            }
                        }
                    }
                    if (notification != null && notification != "fgs") {
                        runnerScope.launch {
                            if (notification == "recovered") {
                                delay(800)
                                model.refresh()
                            }
                            val target = when (notification) {
                                "low30" -> "notices" to "5 小时额度剩余 28%"
                                "low15" -> "alerts" to "5 小时额度剩余 9%"
                                "pace" -> "alerts" to "5 小时额度 18 分钟后用完"
                                "out" -> "alerts" to "5 小时额度已用完"
                                "weeklow" -> "alerts" to "每周额度剩余 6%"
                                "weekout" -> "alerts" to "每周额度已用完"
                                "resetsoon" -> "notices" to "5 小时额度 25 分钟后重置"
                                "resetgot" -> "alerts" to "获得 1 次重置额度"
                                "resetexp" -> "alerts" to "重置额度 42 分钟后过期"
                                "recovered" -> "alerts" to "5 小时额度已重置"
                                "autoreset" -> "notices" to "5 小时额度已自动重置"
                                "peaksoon" -> "notices" to "10 分钟后进入高峰时段"
                                "peakend" -> "notices" to "高峰时段已结束"
                                "failed" -> "alerts" to "无法更新额度"
                                "badkey" -> "alerts" to "Key 已失效"
                                "test" -> "alerts" to "测试提醒"
                                else -> return@launch
                            }
                            val recorded = graph.notifier as RecordingNotifier
                            repeat(100) {
                                val found = recorded.recorded.firstOrNull { it.channel == target.first && it.title == target.second }
                                if (found != null) {
                                    delay(1_500)
                                    AndroidNotifier(applicationContext, notificationExtras).post(found)
                                    Log.i("GqnPreview", "posted:$notification")
                                    return@launch
                                }
                                delay(50)
                            }
                            Log.e("GqnPreview", "no matching notification: $notification")
                        }
                    }
                    if (open == "resets" || open == "alert") {
                        runnerScope.launch {
                            repeat(100) {
                                if (model.hasAccount && model.resetObservation.trusted) {
                                    model.openResetList()
                                    if (open == "alert") model.resetsInHand.firstOrNull()?.let { model.openResetConfirmation(it.kind) }
                                    return@launch
                                }
                                delay(50)
                            }
                        }
                    }
                    if (open == "settings") {
                        model.openSettingsPage()
                        when (section) {
                            "background" -> model.selectSettingsSection(SettingsSection.BACKGROUND)
                            "resets" -> model.selectSettingsSection(SettingsSection.RESETS)
                            "accounts" -> model.selectSettingsSection(SettingsSection.ACCOUNTS)
                        }
                    }
                    if (open == "menu" || (open == "account" && acc == "edit")) {
                        runnerScope.launch {
                            repeat(100) {
                                val current = model.account
                                if (current != null && (open != "menu" || model.accounts.size > 1)) {
                                    if (open == "menu") model.toggleAccountMenu() else model.editAccount(current)
                                    return@launch
                                }
                                delay(50)
                            }
                        }
                    }
                    if (open == "stats") {
                        model.configureStatistics(measure == "tokens", grouping == "type")
                        model.configureRecordStatistics(tab == "record", waste == "w12")
                        runnerScope.launch {
                            repeat(100) {
                                if (model.hasAccount) {
                                    model.openStatisticsPage()
                                    when (range) {
                                        "today" -> model.selectStatisticsRange(0)
                                        "7d" -> model.selectStatisticsRange(1)
                                        "30d" -> model.selectStatisticsRange(2)
                                    }
                                    repeat(step.coerceIn(0, 7)) { model.stepStatistics(1) }
                                    return@launch
                                }
                                delay(50)
                            }
                        }
                    }
                    if (open == "win" || open == "cyc") {
                        model.configureRecordStatistics(record = true, twelveWeeks = false)
                        runnerScope.launch {
                            repeat(200) {
                                if (model.hasAccount) {
                                    model.openStatisticsPage()
                                    val kind = if (open == "win") PeriodKind.FIVE_HOUR else PeriodKind.WEEKLY
                                    val index = intent.getStringExtra(if (open == "win") "w" else "c")?.toIntOrNull() ?: 0
                                    repeat(200) {
                                        val records = model.recordHistory.filter { it.kind == kind }.let { entries ->
                                            if (kind == PeriodKind.FIVE_HOUR) entries.sortedByDescending { it.start }
                                            else entries.sortedBy { it.start }
                                        }
                                        records.getOrNull(index)?.let { model.openRecord(it); return@launch }
                                        delay(50)
                                    }
                                    return@launch
                                }
                                delay(50)
                            }
                        }
                    }
                    when (acc) {
                        // the prototype's ?acc=new draws the form with the key pasted and checked out
                        "new" -> {
                            model.openAccountPage()
                            model.editName(DEMO_NAME)
                            model.pasteKey(DEMO_KEY)
                        }
                        // ?acc=invalid: the same paste, the key refused
                        "invalid" -> {
                            model.openAccountPage()
                            (graph.apiFor(DEMO_KEY) as FakeGlmApi).failAlways(
                                GlmCall.ALLOWANCES,
                                GlmError.KeyRefused(REFUSED_KEY_SENTENCE),
                            )
                            model.editName(DEMO_NAME)
                            model.pasteKey(DEMO_KEY)
                        }
                    }
                    if (scenarioId == "stale") {
                        runnerScope.launch {
                            delay(1_500)
                            val key = graph.store.accounts().firstOrNull()?.key ?: return@launch
                            val api = graph.apiFor(key) as FakeGlmApi
                            api.failAlways(GlmCall.ALLOWANCES, GlmError.Network("offline"))
                            (graph.clock as FixedClock).set(scenario.now)
                            model.refresh()
                        }
                    }
                    if (fail == FAIL_REFUSED_ALLOWANCES) {
                        runnerScope.launch {
                            delay(2_500)
                            val key = graph.store.accounts().firstOrNull()?.key ?: return@launch
                            (graph.apiFor(key) as FakeGlmApi).failAlways(
                                GlmCall.ALLOWANCES,
                                GlmError.KeyRefused(REFUSED_KEY_SENTENCE),
                            )
                            model.refresh()
                        }
                    }
                },
            )
        }
    }

    override fun onDestroy() {
        if (intent.getStringExtra("notif") in setOf("fgs", "test")) {
            stopService(Intent(this, ResidentForegroundService::class.java))
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
        runnerScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NOTIFICATION_ROUTE = "notificationRoute"
        const val EXTRA_SCENARIO = "scenario"
        const val EXTRA_OPEN = "open"
        const val EXTRA_ACC = "acc"
        const val EXTRA_FAIL = "fail"

        private const val FAIL_REFUSED_ALLOWANCES = "allowances:key"

        /** The prototype's demo key (app.js DEMO_KEY), plainly fake; only the fake api ever sees it. */
        private const val DEMO_KEY = "5f2c8e91d4a7b3f0e6c1a9d8b2f4e7c3.aB3xY9kL2mQ5wR7t"

        /** The name the prototype's invalid state opens with. */
        private const val DEMO_NAME = "新账号"

        /** The server's own sentence for a refused token (api-shapes.md). */
        private const val REFUSED_KEY_SENTENCE = "令牌已过期或验证不正确"
    }
}
