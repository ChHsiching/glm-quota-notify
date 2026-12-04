package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.api.ModelUsageReport
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.forecast.Forecast
import io.github.chhsiching.glmquotanotify.forecast.RecentActivity
import io.github.chhsiching.glmquotanotify.plan.PlanKey
import io.github.chhsiching.glmquotanotify.plan.PlanReason
import io.github.chhsiching.glmquotanotify.plan.PlanReset
import io.github.chhsiching.glmquotanotify.plan.PlanScene
import io.github.chhsiching.glmquotanotify.plan.ResetPlan
import io.github.chhsiching.glmquotanotify.reset.remainingCredits
import io.github.chhsiching.glmquotanotify.forecast.estimateForecast
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AlertSettings
import io.github.chhsiching.glmquotanotify.notify.AlertThresholds
import io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert
import io.github.chhsiching.glmquotanotify.notify.PeakHoursAlert
import io.github.chhsiching.glmquotanotify.notify.NotificationDestination
import io.github.chhsiching.glmquotanotify.statistics.ActivityUsage
import io.github.chhsiching.glmquotanotify.statistics.activityUsage
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.statistics.PeriodRecord
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.statistics.WastedCredits
import io.github.chhsiching.glmquotanotify.statistics.wasteFor
import io.github.chhsiching.glmquotanotify.statistics.PeriodUsage
import io.github.chhsiching.glmquotanotify.statistics.HourlyDay
import io.github.chhsiching.glmquotanotify.statistics.HourlyDistribution
import io.github.chhsiching.glmquotanotify.statistics.hourlyDistribution
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.reset.ResetObservation
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.ResetUseResult
import io.github.chhsiching.glmquotanotify.reset.AvailableReset
import io.github.chhsiching.glmquotanotify.reset.available
import io.github.chhsiching.glmquotanotify.reset.resetGain
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.setup.AndroidSetupAccess
import io.github.chhsiching.glmquotanotify.setup.NoSetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupAccess
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The app, on whichever graph is handed to it: the real graph in the
 * launcher, the fake graph in the debug runner. The first-run flow and the
 * monitor page of ticket #4: no account shows the monitor's empty state and
 * 添加账号 opens the account page, whose action verifies the key with one
 * quota request before it stores the account and shows the monitor. The open
 * screen requests a fresh Sample. Resident polling belongs to the shared
 * service; On-demand polling stops with the activity. The last Sample remains
 * visible when stale.
 */
data class AccountRoute(
    val accountId: String,
    val sequence: Long,
    val destination: NotificationDestination = NotificationDestination.Monitor,
)

internal sealed interface ResetTargetNotice {
    data class Ordered(val target: NotificationDestination.ResetConfirmation, val sameExpiry: Boolean) : ResetTargetNotice
    data object Changed : ResetTargetNotice
    data object Unavailable : ResetTargetNotice
}

@Composable
fun App(
    graph: GqnGraph,
    darkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier,
    notificationRoute: AccountRoute? = null,
    /** The debug runner's hook: it hands the model to the caller before the
     *  first load, so a shot can open a screen the flow would need taps for. */
    onModel: (AppModel) -> Unit = {},
    onResidentSelected: () -> Unit = {},
    onOpenSelfCheck: (() -> Unit)? = null,
    setupAccess: SetupAccess? = null,
    onNotificationRequest: () -> Unit = {},
    notificationPermissionVersion: Int = 0,
) {
    GqnTheme(darkTheme = darkTheme) {
        Surface(modifier = modifier.fillMaxSize(), color = GqnTheme.colors.page) {
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val access = remember(graph, setupAccess) {
                setupAccess ?: AndroidSetupAccess(context.applicationContext, graph.service, onNotificationRequest)
            }
            val model = remember(graph, access) {
                AppModel(graph, scope, onResidentSelected = onResidentSelected, setupAccess = access).also { model ->
                    notificationRoute?.let(model::openNotification)
                }
            }
            LaunchedEffect(model, notificationPermissionVersion) { model.refreshSetup() }
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            DisposableEffect(model, lifecycle) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) model.refreshSetup()
                }
                lifecycle.addObserver(observer)
                onDispose { lifecycle.removeObserver(observer) }
            }
            LaunchedEffect(model, lifecycle) {
                onModel(model)
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    try {
                        model.open()
                        awaitCancellation()
                    } finally {
                        model.close()
                    }
                }
            }
            LaunchedEffect(model, notificationRoute) {
                notificationRoute?.let(model::openNotification)
            }
            val resetToast = model.resetToast
            LaunchedEffect(resetToast) {
                if (resetToast != null) {
                    Toast.makeText(context, resetToast, Toast.LENGTH_SHORT).show()
                    model.consumeResetToast()
                }
            }
            Box(Modifier.fillMaxSize()) {
                // The status bar is the system's; pages clear its inset.
                Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    when (model.screen) {
                        AppModel.Screen.MONITOR -> MonitorPage(model, onOpenSelfCheck ?: model::openSelfCheckPage)
                        AppModel.Screen.ACCOUNT -> AccountPage(model)
                        AppModel.Screen.SETUP -> SetupPage(model)
                        AppModel.Screen.SELF_CHECK -> SelfCheckPage(model)
                        AppModel.Screen.STATISTICS -> StatisticsPage(model)
                        AppModel.Screen.SETTINGS -> SettingsPage(model, onOpenSelfCheck = onOpenSelfCheck ?: model::openSelfCheckPage, onOpenSetup = model::openSetupPage)
                    }
                }
                if (model.resetListOpen) ResetListOverlay(model)
                if (model.resetConfirmation != null) ResetConfirmationOverlay(model)
                if (model.resetTargetNotice != null) ResetTargetNoticeOverlay(model)
            }
        }
    }
}

/**
 * The state of the app's two screens of this ticket (no ViewModel: one
 * object, wired once). It owns the stored account, the last allowances
 * answer, the refusal that turned the key dead and the account page's form.
 * Everything it does leaves through the graph's boundaries: the store, the
 * transport per key and the clock.
 */
class AppModel(
    private val graph: GqnGraph,
    private val scope: CoroutineScope,
    private val isRestricted: () -> Boolean = graph.isBackgroundRestricted,
    private val onResidentSelected: () -> Unit = {},
    private val setupAccess: SetupAccess = NoSetupAccess,
    private val recordDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    enum class Screen { MONITOR, ACCOUNT, STATISTICS, SETTINGS, SETUP, SELF_CHECK }

    var alertSettings by mutableStateOf(AlertSettings())
        private set

    var monitoringMode by mutableStateOf(MonitoringMode.RESIDENT)
        private set

    private var isOpen = false
    private var modeChangesJob: Job? = null
    private val modeMutex = Mutex()
    var serviceNotificationVisible by mutableStateOf(true)
        private set
    var backgroundServiceRunning by mutableStateOf(graph.service.running || !graph.service.managesPolling)
        private set
    var nightInterruption by mutableStateOf<java.time.Duration?>(null)
        private set
    var backgroundRestricted by mutableStateOf(isRestricted() || graph.service.startFailed)
        private set
    var setupStatus by mutableStateOf(setupAccess.read())
        private set
    val backgroundSetupSummary: String get() = if (setupStatus.pendingCount == 0)
        "${setupStatus.settingCount} 项已设置" else "${setupStatus.pendingCount} 项待处理"

    fun refreshSetup() {
        setupStatus = setupAccess.read()
        serviceNotificationVisible = graph.service.notificationVisible()
    }
    fun openSystemSetting(setting: SetupSetting) { setupAccess.open(setting) }
    val backgroundInterval: String get() = when {
        monitoringMode == MonitoringMode.ON_DEMAND -> "打开应用时"
        backgroundRestricted -> "后台 15 分钟"
        else -> "${graph.poller.interval(allowances, false, resetObservation.list.takeIf { resetObservation.trusted }).seconds} 秒"
    }

    fun openServiceNotificationSettings() = graph.service.openNotificationSettings()

    fun chooseMonitoringMode(mode: MonitoringMode) {
        if (monitoringMode == mode) return
        monitoringMode = mode
        graph.automatic.setMode(mode)
        updateBackgroundStatus()
        scope.launch {
            modeMutex.withLock {
                if (mode != monitoringMode) return@withLock
                graph.store.saveMonitoringMode(mode)
                if (mode == MonitoringMode.RESIDENT && isOpen) onResidentSelected()
                if (mode == MonitoringMode.ON_DEMAND && graph.service.managesPolling) graph.service.stop()
                if (account != null) {
                    if (isOpen) startPolling()
                    else if (mode == MonitoringMode.RESIDENT && graph.service.managesPolling) graph.service.start(mode)
                }
            }
        }
    }

    var settingsSection by mutableStateOf(SettingsSection.ALERTS)
        private set
    var settingsLoaded by mutableStateOf(false)
        private set
    private var settingsLoadJob: Job? = null

    fun openSettingsPage() {
        screen = Screen.SETTINGS
        settingsSection = if (monitoringMode == MonitoringMode.ON_DEMAND) SettingsSection.RESETS else SettingsSection.ALERTS
        updateResetPlan()
        settingsLoaded = false
        settingsLoadJob?.cancel()
        settingsLoadJob = scope.launch {
            alertSettings = graph.store.alertSettings()
            monitoringMode = graph.store.monitoringMode()
            updateBackgroundStatus()
            serviceNotificationVisible = graph.service.notificationVisible()
            if (monitoringMode == MonitoringMode.ON_DEMAND && settingsSection == SettingsSection.ALERTS) {
                selectSettingsSection(SettingsSection.RESETS)
            }
            settingsLoaded = true
        }
        startFreshness()
    }

    fun selectSettingsSection(section: SettingsSection) {
        settingsSection = section
        updateResetPlan()
    }

    fun closeSettingsPage() {
        screen = Screen.MONITOR
        updateResetPlan()
        if (!hasAccount) freshnessJob?.cancel()
    }

    fun setResetExpiryAlert(choice: ResetExpiryAlert) {
        alertSettings = alertSettings.copy(resetExpiryAlert = choice)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun setPeakHoursAlert(choice: PeakHoursAlert) {
        alertSettings = alertSettings.copy(peakHoursAlert = choice)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun setRefreshLead(minutes: Int) {
        if (minutes !in setOf(15, 30, 60)) return
        alertSettings = alertSettings.copy(refreshLeadMinutes = minutes)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun setEveryPercent(enabled: Boolean) {
        alertSettings = alertSettings.copy(everyPercent = enabled)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun setExhaustionLead(minutes: Int) {
        if (minutes !in setOf(15, 30, 60)) return
        alertSettings = alertSettings.copy(exhaustionLeadMinutes = minutes)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun setAlertsEnabled(enabled: Boolean) {
        alertSettings = alertSettings.copy(enabled = enabled)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun pauseAlerts() {
        alertSettings = alertSettings.copy(pausedUntil = graph.clock.now().plusSeconds(3600))
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    fun setAlertThresholds(thresholds: AlertThresholds) {
        alertSettings = alertSettings.copy(thresholds = thresholds)
        val settings = alertSettings
        scope.launch { graph.store.saveAlertSettings(settings) }
    }

    /** One line under the account form's fields: the refusal in the danger
     *  tone, the warning of the moment in the secondary tone. */
    sealed interface FormNote {
        data class Warn(val text: String) : FormNote
        data class Plain(val text: String) : FormNote
    }

    data class AccountForm(
        val name: String = "",
        val key: String = "",
        val editing: Account? = null,
        val replacingKey: Boolean = false,
        val verifying: Boolean = false,
        /** the key checked out with the quota call: the action may add it */
        val verified: Boolean = false,
        /** what the check answered, the prototype's plan line */
        val planNote: String? = null,
        val note: FormNote? = null,
        /** the last verification was refused: the action waits for a changed key */
        val keyRefused: Boolean = false,
    ) {
        val canSubmit: Boolean
            get() = name.isNotBlank() && !verifying &&
                if (editing == null || replacingKey) verified else name != editing.name
    }

    private var accountReturnScreen = Screen.MONITOR
    private var setupReturnScreen = Screen.MONITOR
    private var selfCheckReturnScreen = Screen.MONITOR

    var selfCheckRuns by mutableStateOf<List<io.github.chhsiching.glmquotanotify.service.ResidentRun>>(emptyList())
        private set
    var selfCheckOffsetMillis by mutableStateOf<Long?>(null)
        private set
    var selfCheckStarts by mutableStateOf<List<io.github.chhsiching.glmquotanotify.service.ResidentStart>>(emptyList())
        private set
    var selfCheckSamples by mutableStateOf<List<Sample>>(emptyList())
        private set
    var selfCheckNightInterruption by mutableStateOf<java.time.Duration?>(null)
        private set

    private suspend fun readSelfCheck() {
        val now = graph.clock.now()
        val configured = graph.store.accounts().map(::accountId).toSet()
        selfCheckRuns = graph.store.residentRuns(now.minusSeconds(48 * 3600L))
        selfCheckStarts = graph.store.residentStarts(Instant.EPOCH).filter { !it.at.isAfter(now) }
        selfCheckSamples = graph.store.history().first().filter { it.accountId in configured && !it.fetchedAt.isAfter(now) }
        selfCheckOffsetMillis = graph.store.observedServerOffsetMillis()
        selfCheckNightInterruption = graph.store.lastNightInterruption(now)
    }

    private fun loadSelfCheck() { scope.launch { readSelfCheck() } }

    var selfCheckRecheckVersion by mutableStateOf(0)
        private set

    private var selfCheckRechecking = false

    fun recheckSelfCheck() {
        if (selfCheckRechecking) return
        selfCheckRechecking = true
        refreshSetup()
        scope.launch {
            try {
                if (account != null) {
                    poll()
                    graph.service.reschedule()
                }
                readSelfCheck()
                selfCheckRecheckVersion++
            } finally { selfCheckRechecking = false }
        }
    }

    fun openSelfCheckPage() {
        selfCheckReturnScreen = screen
        screen = Screen.SELF_CHECK
        refreshSetup()
        loadSelfCheck()
    }

    fun closeSelfCheckPage() { screen = selfCheckReturnScreen }

    val selfCheckRestricted: Boolean get() = isRestricted() || graph.service.startFailed
    val selfCheckWatchdogArmed: Boolean get() = graph.service.watchdogArmed
    val selfCheckServiceRunning: Boolean get() = graph.service.running
    val selfCheckAlertsAvailable: Boolean get() = graph.notifier.canPost("alerts")

    var selfCheckNotificationFailure by mutableStateOf(false)
        private set

    fun sendSelfCheckNotification() {
        refreshSetup()
        if (!setupStatus.notificationsAllowed || !graph.notifier.canPost("alerts")) {
            selfCheckNotificationFailure = true
            return
        }
        selfCheckNotificationFailure = false
        scope.launch {
            graph.notifier.post(io.github.chhsiching.glmquotanotify.notify.GqnNotification(
                "alerts", "测试提醒", "提醒通道正常",
            ))
        }
    }

    fun openSetupPage() {
        refreshSetup()
        setupReturnScreen = screen
        screen = Screen.SETUP
        updateResetPlan()
    }

    fun closeSetupPage() {
        screen = setupReturnScreen
        refreshSetup()
        if (screen == Screen.SELF_CHECK) loadSelfCheck()
        updateResetPlan()
    }

    fun finishSetup() {
        chooseMonitoringMode(MonitoringMode.RESIDENT)
        closeSetupPage()
    }

    fun useOnDemand() {
        chooseMonitoringMode(MonitoringMode.ON_DEMAND)
        closeSetupPage()
    }
    var confirmingAccountRemoval by mutableStateOf(false)
        private set
    private var submitJob: Job? = null
    private var verificationJob: Job? = null
    private var refreshJob: Job? = null
    private var pollingJob: Job? = null
    private var initialPollJob: Job? = null
    private var observingResident = false
    private var freshnessJob: Job? = null
    private var resetObservationJob: Job? = null
    private var seenResetCompletion: String? = null
    private var pendingResetCompletion: Pair<Account, String>? = null
    private var dailyJob: Job? = null
    private var dailyJobAccount: Account? = null
    private var dailyJobDate: LocalDate? = null
    private var recordJob: Job? = null
    private var recordDetailJob: Job? = null
    private var recordUsageAskedAt: Instant? = null
    private var recordAccount: Account? = null
    private var periodJob: Job? = null
    private var hourlyJob: Job? = null
    private var activityJob: Job? = null
    private var lastSuccessfulSample: Sample? = null
    private var monitoringStartedAt: Instant? = null
    var resetObservation by mutableStateOf(ResetObservation())
        private set
    var resetToast by mutableStateOf<String?>(null)
        private set
    var lastAutomaticReset by mutableStateOf<io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion?>(null)
        private set
    var automaticResetEnabled by mutableStateOf(false)
        private set

    fun chooseAutomaticReset(enabled: Boolean) {
        val current = account ?: return
        automaticResetEnabled = enabled
        graph.automatic.setEnabled(current, enabled)
    }

    fun adoptAutomaticReset() {
        val plan = resetPlan?.takeIf { it.action == io.github.chhsiching.glmquotanotify.plan.PlanAction.USE_LATER } ?: return
        val at = plan.at?.let { Instant.ofEpochMilli(it.toLong()) } ?: return
        if (!at.isAfter(serverNow)) return
        val moment = Format.whenText(at, serverNow)
        val suffix = when (plan.trigger) {
            io.github.chhsiching.glmquotanotify.plan.PlanTrigger.AT_EXHAUSTION,
            io.github.chhsiching.glmquotanotify.plan.PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION -> "用完后自动重置"
            io.github.chhsiching.glmquotanotify.plan.PlanTrigger.BEFORE_EXPIRY -> "过期前自动重置"
            else -> "自动重置"
        }
        pendingResetCompletion = null
        resetToast = "$moment $suffix"
        chooseAutomaticReset(true)
    }

    private fun watchResets(current: Account) {
        resetObservationJob?.cancel()
        resetObservation = graph.resets.observation(current).value
        automaticResetEnabled = false
        lastAutomaticReset = null
        resetObservationJob = scope.launch {
            val enabled = graph.automatic.load(current)
            if (account == current) {
                automaticResetEnabled = enabled
                lastAutomaticReset = graph.store.automaticResetCompletion(current)
                val pending = graph.store.takeAutomaticResetToast(current)
                if (pending != null && account == current) resetToast = automaticToast(current, pending.kind)
            }
            graph.resets.observation(current).collect { observed ->
                if (account != current) return@collect
                resetObservation = observed
                updateResetPlan()
                val sample = observed.completedSample
                val completion = observed.completionId
                if (completion != null && completion != seenResetCompletion) {
                    seenResetCompletion = completion
                    if (sample != null) acceptSample(sample)
                    pendingResetCompletion = current to completion
                    if (observed.completedOrigin == io.github.chhsiching.glmquotanotify.reset.ResetOrigin.AUTOMATIC) {
                        lastAutomaticReset = graph.store.automaticResetCompletion(current)
                        val pending = graph.store.takeAutomaticResetToast(current)
                        if (pending != null) resetToast = automaticToast(current, pending.kind)
                        else if (resetToast == null) graph.resets.acknowledgeCompletion(current, completion)
                    } else resetToast = observed.completedMessage
                }
            }
        }
    }

    private fun automaticToast(account: Account, kind: ResetKind): String {
        val name = accounts.firstOrNull { it.key == account.key }?.name ?: account.name
        val prefix = if (accounts.size > 1) "${name}的 " else ""
        return prefix + if (kind == ResetKind.FIVE_HOUR) "5 小时额度已自动重置" else "每周额度已自动重置"
    }

    fun consumeResetToast() {
        pendingResetCompletion?.let { (owner, completion) -> graph.resets.acknowledgeCompletion(owner, completion) }
        pendingResetCompletion = null
        resetToast = null
    }

    var resetListOpen by mutableStateOf(false)
        private set
    internal var resetTargetNotice by mutableStateOf<ResetTargetNotice?>(null)
        private set
    internal var resetListTarget by mutableStateOf<NotificationDestination.ResetConfirmation?>(null)
        private set
    var resetConfirmation by mutableStateOf<ResetKind?>(null)
        private set
    private var confirmedReset: AvailableReset? = null
    private var notificationReset: NotificationDestination.ResetConfirmation? = null
    private var confirmedAllowances: Allowances? = null
    private var retryingReset = false

    val resetsInHand: List<AvailableReset>
        get() = if (resetObservation.trusted) resetObservation.list?.available(serverNow).orEmpty() else emptyList()
    val resetInFlight: Boolean
        get() = resetObservation.attempt?.phase in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED)

    fun resetGain(kind: ResetKind): Double = allowances?.resetGain(kind) ?: 0.0
    val resetAwaitingRefresh: Boolean
        get() = listOfNotNull(allowances?.fiveHour, allowances?.weekly).any {
            it.resetTime?.let { at -> !at.isAfter(serverNow) } == true
        }

    fun openResetList() { resetListTarget = null; resetListOpen = true }
    fun closeResetList() { resetListOpen = false; resetListTarget = null }

    internal fun dismissResetTargetNotice() { resetTargetNotice = null }

    internal fun viewResetTargetList() {
        val target = (resetTargetNotice as? ResetTargetNotice.Ordered)?.target
        if (!resetObservation.trusted) {
            resetTargetNotice = ResetTargetNotice.Unavailable
            return
        }
        if (target != null) {
            if (resetObservation.list?.available(clock.now())?.any(target::matches) != true) {
                resetTargetNotice = ResetTargetNotice.Changed
                return
            }
        }
        resetListTarget = target
        resetTargetNotice = null
        resetListOpen = true
    }

    internal fun openListedReset(reset: AvailableReset) {
        openResetTarget(NotificationDestination.ResetConfirmation(reset))
    }

    private fun openResetTarget(target: NotificationDestination.ResetConfirmation) {
        if (!resetObservation.trusted) {
            resetTargetNotice = ResetTargetNotice.Unavailable
            return
        }
        val available = resetsInHand
        val matching = available.firstOrNull(target::matches)
        val first = available.firstOrNull { it.kind == target.kind }
        when {
            matching == null -> resetTargetNotice = ResetTargetNotice.Changed
            first != matching -> resetTargetNotice = ResetTargetNotice.Ordered(target, first?.expiresAt == matching.expiresAt)
            else -> {
                openResetConfirmation(target.kind, target)
                if (resetConfirmation == null) resetToast = if (resetGain(target.kind) <= 0) "当前无需重置" else "暂时无法确认重置额度"
            }
        }
    }

    /** Shared confirmation entry for the Monitor Page and later alert actions. */
    fun openResetConfirmation(kind: ResetKind, expected: NotificationDestination.ResetConfirmation? = null) {
        if (stale || refused != null || resetInFlight || resetAwaitingRefresh ||
            resetPlan?.reason == PlanReason.BLOCK_END_UNKNOWN || !resetObservation.trusted || resetGain(kind) <= 0) return
        val chosen = resetsInHand.firstOrNull { it.kind == kind } ?: return
        if (expected != null && !expected.matches(chosen)) return
        notificationReset = expected
        confirmedReset = chosen
        confirmedAllowances = allowances
        retryingReset = false
        resetConfirmation = kind
        updateResetPlan()
    }

    fun cancelResetConfirmation() {
        resetConfirmation = null
        confirmedReset = null
        notificationReset = null
        confirmedAllowances = null
        retryingReset = false
        updateResetPlan()
    }

    fun confirmReset() {
        val current = account ?: return
        val kind = resetConfirmation ?: return
        val data = allowances ?: return
        val target = notificationReset
        val chosen = resetsInHand.firstOrNull { it.kind == kind }
        if (chosen == null || (target != null && !target.matches(chosen))) {
            if (target != null) {
                cancelResetConfirmation()
                openResetTarget(target)
            }
            return
        }
        if (stale || refused != null || resetInFlight || resetAwaitingRefresh ||
            resetPlan?.reason == PlanReason.BLOCK_END_UNKNOWN || !resetObservation.trusted || resetGain(kind) <= 0) return
        if (chosen != confirmedReset || data != confirmedAllowances) {
            confirmedReset = chosen
            confirmedAllowances = data
            retryingReset = false
            pendingResetCompletion = null
            resetToast = "额度已更新"
            return
        }
        val retry = retryingReset
        resetConfirmation = null
        resetListOpen = false
        scope.launch {
            if (graph.resets.use(current, kind, data, retry = retry, expected = chosen) == ResetUseResult.CONFIRM_AGAIN && account == current) {
                if (target == null) openResetConfirmation(kind) else cancelResetConfirmation()
                pendingResetCompletion = null
                resetToast = "额度已更新"
            }
        }
    }

    fun retryReset() {
        val kind = resetObservation.attempt?.request?.resetType?.let { name ->
            ResetKind.entries.firstOrNull { it.name == name }
        } ?: return
        openResetConfirmation(kind)
        if (resetConfirmation == kind) retryingReset = true
    }

    var serverNow by mutableStateOf(graph.clock.now())
        private set
    var recentSamples by mutableStateOf<List<Sample>>(emptyList())
        private set
    var forecast by mutableStateOf<Forecast?>(null)
        private set
    var stale by mutableStateOf(false)
        private set
    var planSample by mutableStateOf<Sample?>(null)
        private set
    var resetPlan by mutableStateOf<ResetPlan?>(null)
        private set
    var resetPlanScene by mutableStateOf<PlanScene?>(null)
        private set
    private var resetPlansByKind by mutableStateOf<Map<ResetKind, ResetPlan>>(emptyMap())
    fun resetPlanFor(kind: ResetKind): ResetPlan? = resetPlansByKind[kind]

    /** The same scene and hysteresis are used by the open page and Resident polling. */
    private fun updateResetPlan() {
        val current = account ?: run { resetPlan = null; resetPlanScene = null; resetPlansByKind = emptyMap(); return }
        val present = isOpen && (screen == Screen.MONITOR ||
            (screen == Screen.SETTINGS && settingsSection == SettingsSection.RESETS) || resetConfirmation != null)
        graph.automatic.setFocus(current, present)
        val view = graph.automatic.evaluate(current, allowances, forecast, resetObservation, serverNow,
            refreshedAt, stale || refused != null, present)
        resetPlan = view.plan
        resetPlanScene = view.scene
        resetPlansByKind = view.byKind
        graph.automatic.execute(current)
    }
    var lastError by mutableStateOf<GlmError?>(null)
        private set

    var screen by mutableStateOf(Screen.MONITOR)
        private set

    /** All configured accounts and their most recent successful readings. */
    var accounts by mutableStateOf<List<Account>>(emptyList())
        private set
    var accountSamples by mutableStateOf<Map<String, Sample>>(emptyMap())
        private set
    var accountLatest by mutableStateOf<Map<String, Sample>>(emptyMap())
        private set
    var accountMenuOpen by mutableStateOf(false)
        private set
    private var selectionJob: Job? = null
    private var pendingNotificationRoute: AccountRoute? = null
    private var notificationJob: Job? = null
    private var lastNotificationRoute: AccountRoute? = null
    private var opening = false

    /** the account the monitor watches; null while none is stored */
    var account by mutableStateOf<Account?>(null)
        private set

    /** the last allowances answer the poll received */
    var allowances by mutableStateOf<Allowances?>(null)
        private set

    /** the server's message when it refused the key; null while the key works */
    var refused by mutableStateOf<String?>(null)
        private set

    /** the clock time of the last answered poll: the line of the last refresh */
    var refreshedAt by mutableStateOf<Instant?>(null)
        private set

    private val dailyMutex = Mutex()

    var dailyUsage by mutableStateOf<DailyUsage?>(null)
        private set

    var recordHistory by mutableStateOf<List<PeriodRecord>>(emptyList())
        private set
    private var recordStack by mutableStateOf<List<Pair<PeriodKind, Instant>>>(emptyList())
    val selectedRecord: PeriodRecord?
        get() = recordStack.lastOrNull()?.let { key ->
            recordHistory.firstOrNull { it.kind == key.first && it.start == key.second }
        }

    data class RecordUsage(val detail: UsageDetail?, val models: ModelUsageReport?)
    var recordUsage by mutableStateOf<RecordUsage?>(null)
        private set

    fun openRecord(record: PeriodRecord) {
        if (recordHistory.none { it.kind == record.kind && it.start == record.start }) return
        recordStack = recordStack + (record.kind to record.start)
        recordUsageAskedAt = null
        requestRecordUsage()
    }

    fun closeRecord() {
        if (recordStack.isNotEmpty()) recordStack = recordStack.dropLast(1)
        recordUsageAskedAt = null
        requestRecordUsage()
    }

    private fun requestRecordUsage(clear: Boolean = true) {
        recordDetailJob?.cancel()
        if (clear) recordUsage = null
        val current = account ?: return
        val record = selectedRecord ?: return
        if (record.kind == PeriodKind.FIVE_HOUR && (!record.inProgress || !clock.now().isBefore(record.end))) return
        val end = if (record.inProgress) minOf(clock.now(), record.end) else record.end
        if (!end.isAfter(record.start)) return
        recordUsageAskedAt = clock.now()
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(DISPLAY_ZONE)
        val startTime = fmt.format(record.start)
        val endTime = fmt.format(end)
        recordDetailJob = scope.launch {
            val api = graph.apiFor(current.key)
            val detail = if (record.kind == PeriodKind.WEEKLY) api.usageDetailDays(startTime, endTime).valueOrNull()
                else api.usageDetailToday(startTime, endTime).valueOrNull()
            val models = if (record.kind == PeriodKind.FIVE_HOUR) api.modelUsage(startTime, endTime).valueOrNull() else null
            if (account == current && selectedRecord?.let { it.kind == record.kind && it.start == record.start } == true &&
                (clear || detail != null || models != null)) {
                recordUsage = RecordUsage(detail, models)
            }
        }
    }
    var currentWaste by mutableStateOf(WastedCredits(0.0, 0.0, 0.0, 0.0))
        private set
    var twelveWeekWaste by mutableStateOf(WastedCredits(0.0, 0.0, 0.0, 0.0))
        private set
    var statisticsStartRecord by mutableStateOf(false)
        private set
    var statisticsStartTwelveWeeks by mutableStateOf(false)
        private set

    fun configureRecordStatistics(record: Boolean, twelveWeeks: Boolean) {
        statisticsStartRecord = record
        statisticsStartTwelveWeeks = twelveWeeks
    }

    var statisticsRange by mutableStateOf(0)
        private set
    var statisticsStep by mutableStateOf(0)
        private set
    var periodUsage by mutableStateOf<PeriodUsage?>(null)
        private set
    var activityUsage by mutableStateOf<ActivityUsage?>(null)
        private set
    var hourlyUsage by mutableStateOf<HourlyDistribution?>(null)
        private set

    fun selectStatisticsRange(range: Int) {
        if (range !in 0..2) return
        statisticsRange = range
        statisticsStep = 0
        periodJob?.cancel()
        hourlyJob?.cancel()
        periodUsage = null
        hourlyUsage = null
        if (range == 0) requestDailyUsage() else {
            requestPeriodUsage()
            requestHourlyUsage()
        }
    }

    fun stepStatistics(delta: Int) {
        val max = when (statisticsRange) { 1 -> 7; 2 -> 1; else -> return }
        val step = (statisticsStep + delta).coerceIn(0, max)
        if (step == statisticsStep) return
        statisticsStep = step
        periodJob?.cancel()
        hourlyJob?.cancel()
        periodUsage = null
        hourlyUsage = null
        requestPeriodUsage()
        requestHourlyUsage()
    }

    fun openTodayStatisticsPage() {
        selectStatisticsRange(0)
        openStatisticsPage()
    }

    private fun ensurePeriodUsage() {
        val days = if (statisticsRange == 1) 7L else 30L
        val end = graph.clock.now().atZone(DISPLAY_ZONE).toLocalDate().minusDays(days * statisticsStep)
        if (periodUsage?.end != end) {
            periodJob?.cancel()
            periodUsage = null
            requestPeriodUsage()
        }
    }

    private fun requestPeriodUsage() {
        val current = account ?: return
        val range = statisticsRange
        val step = statisticsStep
        if (range == 0) return
        periodJob = scope.launch {
            val now = graph.clock.now().atZone(DISPLAY_ZONE).toLocalDateTime()
            val days = if (range == 1) 7L else 30L
            val start = now.toLocalDate().minusDays(days - 1 + days * step)
            val endDate = start.plusDays(days - 1)
            val end = if (step == 0) now else endDate.plusDays(1).atStartOfDay().minusSeconds(1)
            val priorStart = start.minusDays(days)
            val priorEnd = start.atStartOfDay().minusSeconds(1)
            val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            val api = graph.apiFor(current.key)
            val detail = api.usageDetailDays(start.atStartOfDay().format(fmt), end.format(fmt)).valueOrNull()
            val previous = api.usageDetailDays(priorStart.atStartOfDay().format(fmt), priorEnd.format(fmt)).valueOrNull()
            val models = api.modelUsage(start.atStartOfDay().format(fmt), end.format(fmt)).valueOrNull()
            val previousModels = api.modelUsage(priorStart.atStartOfDay().format(fmt), priorEnd.format(fmt)).valueOrNull()
            if (account == current && statisticsRange == range && statisticsStep == step) {
                periodUsage = PeriodUsage(start, endDate, detail, models, previous, previousModels)
            }
        }
    }

    /** Fetch each day separately so the endpoint can return its hour buckets. */
    private fun requestHourlyUsage() {
        hourlyJob?.cancel()
        if (screen != Screen.STATISTICS || statisticsRange == 0) return
        val current = account ?: return
        val range = statisticsRange
        val step = statisticsStep
        val now = graph.clock.now().atZone(DISPLAY_ZONE).toLocalDateTime()
        val count = if (range == 1) 7 else 30
        val first = now.toLocalDate().minusDays((count - 1 + count * step).toLong())
        val api = graph.apiFor(current.key)
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        hourlyJob = scope.launch {
            val limit = Semaphore(4)
            val days = coroutineScope {
                (0 until count).map { offset ->
                    async {
                        val date = first.plusDays(offset.toLong())
                        val isToday = date == now.toLocalDate()
                        val through = if (isToday) now.hour else 23
                        val end = if (isToday) now else date.atTime(23, 59, 59)
                        val detail = limit.withPermit {
                            api.usageDetailToday(date.atStartOfDay().format(fmt), end.format(fmt)).valueOrNull()
                        }
                        HourlyDay(date, through, detail)
                    }
                }.awaitAll()
            }
            if (account == current && screen == Screen.STATISTICS && statisticsRange == range && statisticsStep == step) {
                hourlyUsage = hourlyDistribution(days)
            }
        }
    }

    private fun requestActivity() {
        activityJob?.cancel()
        activityUsage = null
        val current = account ?: return
        val now = graph.clock.now().atZone(DISPLAY_ZONE).toLocalDateTime()
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        activityJob = scope.launch {
            val report = graph.apiFor(current.key).activity(
                now.toLocalDate().minusDays(364).atStartOfDay().format(fmt), now.format(fmt)
            ).valueOrNull()
            if (account == current && screen == Screen.STATISTICS) {
                activityUsage = activityUsage(report, now.toLocalDate())
            }
        }
    }

    var statisticsTokens by mutableStateOf(false)
        private set
    var statisticsByType by mutableStateOf(false)
        private set

    fun changeStatisticsMeasure(tokens: Boolean) { statisticsTokens = tokens }

    fun configureStatistics(tokens: Boolean, byType: Boolean) {
        statisticsTokens = tokens
        statisticsByType = byType
    }

    var form by mutableStateOf(AccountForm())
        private set

    val clock: Clock get() = graph.clock

    /** Whether the monitor has an account to show; without one it offers the empty state. */
    val hasAccount: Boolean get() = account != null

    /** The first load: the stored account, then one poll with its key. */
    suspend fun open() {
        opening = true
        isOpen = true
        graph.automatic.setOpen(true)
        refreshSetup()
        monitoringMode = graph.store.monitoringMode()
        graph.automatic.setMode(monitoringMode)
        updateBackgroundStatus()
        serviceNotificationVisible = graph.service.notificationVisible()
        graph.service.setAppVisible(true)
        modeChangesJob?.cancel()
        modeChangesJob = scope.launch {
            graph.service.modeChanges().collect { mode ->
                monitoringMode = mode
                graph.automatic.setMode(mode)
                updateBackgroundStatus()
                if (mode == MonitoringMode.ON_DEMAND && settingsSection == SettingsSection.ALERTS) {
                    settingsSection = SettingsSection.RESETS
                }
                if (isOpen && account != null) startPolling()
            }
        }
        graph.poller.restoreClock()
        accounts = graph.store.accounts()
        accountSamples = accounts.mapNotNull { stored ->
            graph.store.latestSuccessful(stored)?.let { accountId(stored) to it }
        }.toMap()
        accountLatest = accounts.mapNotNull { stored ->
            graph.store.history(stored).first().lastOrNull()?.let { accountId(stored) to it }
        }.toMap()
        val routed = pendingNotificationRoute
        val selected = routed?.accountId ?: account?.let(::accountId) ?: graph.store.selectedAccountId()
        val storedAccount = accounts.firstOrNull { accountId(it) == selected } ?: accounts.firstOrNull()
        if (routed != null && storedAccount?.let(::accountId) == routed.accountId) graph.store.saveSelectedAccountId(routed.accountId)
        pendingNotificationRoute = null
        if (account != storedAccount) {
            clearRecordData()
            dailyJob?.cancel()
            periodJob?.cancel()
            hourlyJob?.cancel()
            activityJob?.cancel()
            dailyUsage = null
            periodUsage = null
            hourlyUsage = null
            activityUsage = null
        }
        account = storedAccount
        if (account != null) {
            if (monitoringMode == MonitoringMode.RESIDENT && !backgroundRestricted && nightInterruption == null) {
                nightInterruption = graph.store.takeLastNightInterruption(clock.now())
            }
            val current = account!!
            dailyUsage = graph.store.dailyUsage(current)?.takeIf {
                it.date == graph.clock.now().atZone(DISPLAY_ZONE).toLocalDate()
            }
            if (monitoringStartedAt == null) monitoringStartedAt = clock.now()
            loadLastSample(account!!)
            watchResets(current)
            startFreshness()
            val editingRefusedKey = routed?.destination == NotificationDestination.EditAccount &&
                routed.accountId == accountId(current)
            if (editingRefusedKey) editAccount(current)
            val validatingReset = routed?.destination is NotificationDestination.ResetConfirmation &&
                routed.accountId == accountId(current)
            startPolling(pollOnStart = true,
                skipInitialAccount = if (editingRefusedKey || validatingReset) accountId(current) else null)?.await()
            if (!editingRefusedKey) requestDailyUsage(force = true)
            if (screen == Screen.STATISTICS) {
                if (statisticsRange != 0) {
                    ensurePeriodUsage()
                    if (hourlyUsage == null) requestHourlyUsage()
                }
                requestActivity()
            }
        }
        opening = false
        val pending = pendingNotificationRoute
        pendingNotificationRoute = null
        if (pending != null) dispatchNotification(pending)
        else if (routed?.destination is NotificationDestination.ResetConfirmation) dispatchNotification(routed)
    }

    private suspend fun loadLastSample(current: Account) {
        forecast = null
        resetPlan = null
        resetPlanScene = null
        resetPlansByKind = emptyMap()
        recentSamples = emptyList()
        val last = graph.store.latestSuccessful(current)
        if (account?.key != current.key) return
        lastSuccessfulSample = last
        allowances = lastSuccessfulSample?.allowances
        refreshedAt = lastSuccessfulSample?.fetchedAt
        updateFreshness()
    }

    private fun startFreshness() {
        freshnessJob?.cancel()
        freshnessJob = scope.launch {
            var checkedMinute: Long? = null
            var checkedStatisticsDate: LocalDate? = null
            while (isActive) {
                delay(1_000)
                updateFreshness()
                if (isOpen && screen == Screen.STATISTICS && account != null) {
                    val today = serverNow.atZone(DISPLAY_ZONE).toLocalDate()
                    if (checkedStatisticsDate != today) {
                        checkedStatisticsDate = today
                        if (dailyUsage?.date != today) {
                            dailyUsage = null
                            requestDailyUsage()
                        }
                    }
                } else {
                    checkedStatisticsDate = null
                }
                val minute = clock.now().epochSecond / 60
                if (isOpen && hasAccount && screen == Screen.MONITOR && monitoringMode == MonitoringMode.RESIDENT &&
                    !backgroundRestricted && nightInterruption == null && checkedMinute != minute) {
                    checkedMinute = minute
                    nightInterruption = graph.store.takeLastNightInterruption(clock.now())
                }
                if (isOpen && observingResident && graph.service.startFailed) {
                    startForegroundPolling()
                }
            }
        }
    }

    private fun startPolling(pollOnStart: Boolean = false, skipInitialAccount: String? = null): CompletableDeferred<Unit>? {
        pollingJob?.cancel()
        initialPollJob?.cancel()
        observingResident = false
        startFreshness()
        val current = account ?: return null
        val configured = accounts.toList()
        if (configured.none { it.key == current.key }) return null
        if (monitoringMode == MonitoringMode.RESIDENT && graph.service.managesPolling) {
            pollingJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                graph.poller.samples().collect { acceptSample(it) }
            }
            graph.service.start(MonitoringMode.RESIDENT)
            if (!graph.service.startFailed) {
                observingResident = true
                if (!pollOnStart) return null
                val selectedReady = CompletableDeferred<Unit>()
                initialPollJob = scope.launch {
                    coroutineScope {
                        configured.forEach { monitored ->
                            launch {
                                try {
                                    if (accountId(monitored) != skipInitialAccount) {
                                        acceptSample(graph.poller.poll(monitored))
                                        graph.service.reschedule()
                                    }
                                } finally {
                                    if (monitored.key == current.key) selectedReady.complete(Unit)
                                }
                            }
                        }
                    }
                }
                initialPollJob?.invokeOnCompletion { selectedReady.complete(Unit) }
                return selectedReady
            }
            pollingJob?.cancel()
        }
        return startForegroundPolling(pollOnStart, skipInitialAccount)
    }

    private fun startForegroundPolling(pollOnStart: Boolean = false, skipInitialAccount: String? = null): CompletableDeferred<Unit>? {
        observingResident = false
        pollingJob?.cancel()
        val current = account ?: return null
        val configured = accounts.toList()
        if (configured.none { it.key == current.key }) return null
        val selectedReady = CompletableDeferred<Unit>()
        pollingJob = scope.launch {
            coroutineScope {
                configured.forEach { monitored ->
                    launch {
                        try {
                            if (pollOnStart && accountId(monitored) != skipInitialAccount) acceptSample(graph.poller.poll(monitored))
                            val initial = graph.store.latestSuccessful(monitored)
                            val monitor = launch(start = CoroutineStart.UNDISPATCHED) {
                                graph.poller.monitor(monitored, initial) { false }.collect { sample ->
                                    acceptSample(sample)
                                }
                            }
                            if (monitored.key == current.key) selectedReady.complete(Unit)
                            monitor.join()
                        } finally {
                            if (monitored.key == current.key) selectedReady.complete(Unit)
                        }
                    }
                }
            }
        }
        pollingJob?.invokeOnCompletion { selectedReady.complete(Unit) }
        return if (pollOnStart) selectedReady else null
    }

    fun close() {
        isOpen = false
        graph.automatic.setOpen(false)
        opening = false
        updateResetPlan()
        observingResident = false
        modeChangesJob?.cancel()
        graph.service.setAppVisible(false)
        pollingJob?.cancel()
        initialPollJob?.cancel()
        freshnessJob?.cancel()
        selectionJob?.cancel()
        notificationJob?.cancel()
        resetObservationJob?.cancel()
        refreshJob?.cancel()
        submitJob?.cancel()
        dailyJob?.cancel()
        recordJob?.cancel()
        recordDetailJob?.cancel()
        periodJob?.cancel()
        hourlyJob?.cancel()
        activityJob?.cancel()
    }

    /** The refresh action: poll again with the account's key. */
    fun refresh() {
        val wasPolling = pollingJob?.isActive == true || refreshJob?.isActive == true
        refreshJob?.cancel()
        pollingJob?.cancel()
        initialPollJob?.cancel()
        refreshJob = scope.launch {
            poll()
            graph.service.reschedule()
            if (wasPolling) startPolling()
        }
        requestDailyUsage(force = true)
        if (screen == Screen.STATISTICS && statisticsRange != 0) requestHourlyUsage()
    }

    private suspend fun poll() {
        val current = account ?: return
        acceptSample(graph.poller.poll(current))
    }

    private suspend fun acceptSample(sample: Sample) {
        if (accounts.none { accountId(it) == sample.accountId }) return
        accountLatest = accountLatest + (sample.accountId to sample)
        if (sample.allowances != null) accountSamples = accountSamples + (sample.accountId to sample)
        val current = account ?: return
        if (sample.accountId != accountId(current)) return
        val now = clock.now()
        val samples = graph.store.history(current, now.minusSeconds(7 * 24 * 3600 + 1800)).first()
        if (account != current) return
        lastError = sample.error
        if (sample.allowances != null) {
            lastSuccessfulSample = sample
            allowances = sample.allowances
            refused = null
            refreshedAt = sample.fetchedAt
        } else if (sample.error is GlmError.KeyRefused) {
            refused = sample.error.message
        }
        recentSamples = samples
        forecast = estimateForecast(samples, now)
        updateFreshness()
        updateResetPlan()
        if (screen == Screen.STATISTICS) {
            requestRecordData()
            if (activityUsage?.end != now.atZone(DISPLAY_ZONE).toLocalDate() && activityJob?.isActive != true) {
                requestActivity()
            }
            if (sample.allowances != null && selectedRecord?.let { it.kind == PeriodKind.FIVE_HOUR && it.inProgress } == true &&
                recordDetailJob?.isActive != true && recordUsageAskedAt?.let { !now.isBefore(it.plusSeconds(60)) } == true) {
                requestRecordUsage(clear = false)
            }
        }
    }

    private fun updateBackgroundStatus() {
        backgroundServiceRunning = graph.service.running || !graph.service.managesPolling
        backgroundRestricted = monitoringMode == MonitoringMode.RESIDENT && (isRestricted() || graph.service.startFailed)
    }

    private fun updateFreshness() {
        updateBackgroundStatus()
        val wasWaiting = resetAwaitingRefresh
        val previousResets = resetsInHand
        serverNow = clock.now()
        val last = lastSuccessfulSample
        val since = last?.fetchedAt ?: monitoringStartedAt
        val wasStale = stale
        stale = since != null && !serverNow.isBefore(since.plusSeconds(120))
        planSample = last?.copy(stale = stale)
        if (stale != wasStale || wasWaiting != resetAwaitingRefresh || previousResets != resetsInHand) updateResetPlan()
    }

    fun openNotification(id: String) {
        routeNotification(AccountRoute(id, 0))
    }

    fun openNotification(route: AccountRoute) {
        if (route == lastNotificationRoute) return
        lastNotificationRoute = route
        routeNotification(route)
    }

    private fun routeNotification(route: AccountRoute) {
        notificationJob?.cancel()
        if (resetConfirmation != null) cancelResetConfirmation()
        resetTargetNotice = null
        resetListTarget = null
        resetListOpen = false
        accountMenuOpen = false
        if (route.destination != NotificationDestination.EditAccount) screen = Screen.MONITOR
        if (!isOpen || opening) pendingNotificationRoute = route else dispatchNotification(route)
    }

    private fun dispatchNotification(route: AccountRoute) {
        val target = accounts.firstOrNull { accountId(it) == route.accountId } ?: return
        when (route.destination) {
            NotificationDestination.EditAccount -> editAccount(target)
            NotificationDestination.Monitor -> {
                screen = Screen.MONITOR
                selectAccount(target)
            }
            NotificationDestination.Retry -> {
                screen = Screen.MONITOR
                selectAccount(target)
                scope.launch {
                    acceptSample(graph.poller.poll(target))
                    graph.service.reschedule()
                }
            }
            is NotificationDestination.ResetConfirmation -> {
                screen = Screen.MONITOR
                notificationJob?.cancel()
                cancelResetConfirmation()
                resetListOpen = false
                selectAccount(target)
                notificationJob = scope.launch {
                    selectionJob?.join()
                    if (!isOpen || account?.key != target.key) return@launch
                    acceptSample(graph.poller.poll(target))
                    val observed = withTimeoutOrNull(16_000) {
                        graph.resets.observation(target).first { it.trusted || it.error != null }
                    }
                    if (!isOpen || account?.key != target.key) return@launch
                    if (observed != null) resetObservation = observed
                    updateFreshness()
                    if (observed?.trusted == true) openResetTarget(route.destination)
                    else resetTargetNotice = ResetTargetNotice.Unavailable
                }
            }
        }
    }

    fun toggleAccountMenu() { if (accounts.size > 1) accountMenuOpen = !accountMenuOpen }
    fun closeAccountMenu() { accountMenuOpen = false }

    /** Selects a view without stopping the other accounts' monitors. */
    fun selectAccount(selected: Account) {
        val target = accounts.firstOrNull { it.key == selected.key } ?: return
        accountMenuOpen = false
        screen = Screen.MONITOR
        if (account?.key == target.key) return
        selectionJob?.cancel()
        dailyJob?.cancel()
        periodJob?.cancel()
        hourlyJob?.cancel()
        activityJob?.cancel()
        clearRecordData()
        dailyUsage = null
        periodUsage = null
        hourlyUsage = null
        activityUsage = null
        resetObservationJob?.cancel()
        resetObservation = ResetObservation()
        cancelResetConfirmation()
        resetTargetNotice = null
        resetListTarget = null
        resetListOpen = false
        seenResetCompletion = null
        account = target
        lastSuccessfulSample = null
        allowances = null
        refused = null
        lastError = null
        refreshedAt = null
        recentSamples = emptyList()
        forecast = null
        monitoringStartedAt = clock.now()
        watchResets(target)
        selectionJob = scope.launch {
            graph.store.saveSelectedAccountId(accountId(target))
            loadLastSample(target)
            if (account?.key != target.key) return@launch
            accountLatest[accountId(target)]?.let { acceptSample(it) }
            requestDailyUsage(force = true)
        }
    }

    fun openStatisticsPage() {
        if (hasAccount) {
            updateFreshness()
            screen = Screen.STATISTICS
            if (statisticsRange == 0) requestDailyUsage() else {
                ensurePeriodUsage()
                if (hourlyUsage == null) requestHourlyUsage()
            }
            requestRecordData()
            requestActivity()
        }
    }

    private fun requestRecordData() {
        val current = account ?: return
        recordJob?.cancel()
        if (recordAccount != current) {
            clearRecordData()
            recordAccount = current
        }
        recordJob = scope.launch {
            val now = graph.clock.now()
            val data = withContext(recordDispatcher) {
                val history = graph.store.records(current, now)
                val fates = graph.store.resetFates(current)
                Triple(history, wasteFor(history, now, false, fates), wasteFor(history, now, true, fates))
            }
            if (account == current) {
                recordHistory = data.first
                recordStack = recordStack.takeWhile { key -> data.first.any { it.kind == key.first && it.start == key.second } }
                currentWaste = data.second
                twelveWeekWaste = data.third
            }
        }
    }

    private fun clearRecordData() {
        recordJob?.cancel()
        recordDetailJob?.cancel()
        recordUsageAskedAt = null
        recordUsage = null
        recordAccount = null
        recordStack = emptyList()
        recordHistory = emptyList()
        currentWaste = WastedCredits(0.0, 0.0, 0.0, 0.0)
        twelveWeekWaste = WastedCredits(0.0, 0.0, 0.0, 0.0)
    }
    private fun requestDailyUsage(force: Boolean = false) {
        val current = account ?: return
        val date = clock.now().atZone(DISPLAY_ZONE).toLocalDate()
        if (dailyJob?.isActive == true) {
            if (!force && dailyJobAccount == current && dailyJobDate == date) return
            dailyJob?.cancel()
        }
        dailyJobAccount = current
        dailyJobDate = date
        dailyJob = scope.launch { loadDailyUsage(current, date, force) }
    }

    private suspend fun loadDailyUsage(current: Account, date: LocalDate, force: Boolean) = dailyMutex.withLock {
        val now = graph.clock.now().atZone(DISPLAY_ZONE).toLocalDateTime()
        if (account != current || now.toLocalDate() != date) return@withLock
        if (!force && dailyUsage?.date == now.toLocalDate() &&
            (dailyUsage?.today != null || dailyUsage?.todayModels != null)) return@withLock
        if (dailyUsage?.date != now.toLocalDate()) dailyUsage = null
        val start = now.toLocalDate().atStartOfDay()
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val api = graph.apiFor(current.key)
        val cached = graph.store.dailyUsage(current)?.takeIf { it.date == now.toLocalDate() }
        val fetchedToday = api.usageDetailToday(start.format(fmt), now.format(fmt)).valueOrNull()
        val fetchedTodayModels = api.modelUsage(start.format(fmt), now.format(fmt)).valueOrNull()
        val fetchedYesterday = api.usageDetailToday(start.minusDays(1).format(fmt), now.minusDays(1).format(fmt)).valueOrNull()
        val fetchedYesterdayModels = api.modelUsage(start.minusDays(1).format(fmt), now.minusDays(1).format(fmt)).valueOrNull()
        val today = fetchedToday ?: cached?.today
        val todayModels = fetchedTodayModels ?: cached?.todayModels
        // A comparison must use responses from the same elapsed-time cutoff.
        val yesterday = if (fetchedToday != null) fetchedYesterday else cached?.yesterday
        val yesterdayModels = if (fetchedTodayModels != null) fetchedYesterdayModels else cached?.yesterdayModels
        if (account == current && clock.now().atZone(DISPLAY_ZONE).toLocalDate() == date) {
            graph.store.saveDailyUsage(current, DailyUsage(today, todayModels, yesterday, yesterdayModels,
                allowances?.tier ?: cached?.tier, date))
            val saved = graph.store.dailyUsage(current)
            if (account == current && clock.now().atZone(DISPLAY_ZONE).toLocalDate() == date) {
                dailyUsage = saved
            }
        }
    }

    fun closeStatisticsPage() {
        recordStack = emptyList()
        recordDetailJob?.cancel()
        recordUsageAskedAt = null
        recordUsage = null
        hourlyJob?.cancel()
        activityJob?.cancel()
        hourlyUsage = null
        activityUsage = null
        screen = Screen.MONITOR
    }

    fun openAccountPage() {
        accountReturnScreen = screen
        form = AccountForm()
        screen = Screen.ACCOUNT
    }

    fun editAccount(current: Account) {
        accountReturnScreen = screen
        form = AccountForm(name = current.name, editing = current)
        screen = Screen.ACCOUNT
    }

    fun closeAccountPage() {
        verificationJob?.cancel()
        confirmingAccountRemoval = false
        screen = accountReturnScreen
    }

    fun askToRemoveAccount() { if (form.editing != null) confirmingAccountRemoval = true }
    fun cancelAccountRemoval() { confirmingAccountRemoval = false }

    fun confirmAccountRemoval() {
        val removed = form.editing ?: return
        confirmingAccountRemoval = false
        selectionJob?.cancel()
        pollingJob?.cancel()
        initialPollJob?.cancel()
        refreshJob?.cancel()
        submitJob = scope.launch {
            graph.poller.removeAccount(removed)
            accounts = graph.store.accounts()
            if (accounts.isEmpty()) graph.service.stop() else graph.service.reschedule()
            accountSamples = accountSamples - accountId(removed)
            accountLatest = accountLatest - accountId(removed)
            if (account?.key == removed.key) {
                dailyJob?.cancel()
                periodJob?.cancel()
                hourlyJob?.cancel()
                activityJob?.cancel()
                clearRecordData()
                dailyUsage = null
                periodUsage = null
                hourlyUsage = null
                activityUsage = null
                resetObservationJob?.cancel()
                resetObservation = ResetObservation()
                cancelResetConfirmation()
                resetListOpen = false
                account = accounts.firstOrNull()
                refused = null
                lastError = null
                monitoringStartedAt = clock.now()
                val next = account
                graph.store.saveSelectedAccountId(next?.let(::accountId))
                if (next != null) {
                    loadLastSample(next)
                    watchResets(next)
                    accountLatest[accountId(next)]?.let { acceptSample(it) }
                    requestDailyUsage(force = true)
                } else {
                    lastSuccessfulSample = null
                    allowances = null
                    refreshedAt = null
                    recentSamples = emptyList()
                    forecast = null
                    updateResetPlan()
                }
            }
            form = AccountForm()
            screen = accountReturnScreen
            if (account != null) startPolling()
        }
    }

    fun editName(value: String) {
        form = form.copy(name = value.take(20))
    }

    fun replaceKey() {
        if (form.editing != null) form = form.copy(replacingKey = true, key = "", verified = false, note = null)
    }

    /**
     * A changed key clears the verification: the action waits for the key to
     * check out again. As the prototype does (the field's input listener), a
     * typed key that grows to the length of a real one is verified once.
     */
    fun editKey(value: String) {
        verificationJob?.cancel()
        form = form.copy(key = value, keyRefused = false, verified = false, verifying = false, planNote = null, note = null)
        if (value.trim().length >= KEY_MIN_LENGTH) verify(value.trim(), delayMillis = 500)
    }

    /**
     * 粘贴: the clipboard's text into the key field, checked at once with one
     * quota request (the prototype's paste verifies as it fills); the answer
     * is the plan line, `Key 无效`, or `该账号没有 Coding Plan`.
     */
    fun pasteKey(text: String?) {
        val key = text?.trim().orEmpty()
        if (key.isEmpty()) return
        form = form.copy(key = key, keyRefused = false, verified = false, planNote = null, note = null)
        verify(key)
    }

    private fun verify(key: String, delayMillis: Long = 0) {
        verificationJob?.cancel()
        if (accounts.any { it.key == key && it.key != form.editing?.key }) {
            form = form.copy(verifying = false, verified = false, note = FormNote.Warn("Key 已存在"))
            return
        }
        form = form.copy(verifying = true, note = FormNote.Plain("正在验证…"))
        verificationJob = scope.launch {
            if (delayMillis > 0) delay(delayMillis)
            val result = graph.apiFor(key).allowances()
            if (form.key.trim() != key || screen != Screen.ACCOUNT) return@launch
            when (result) {
                is GlmResult.Ok -> {
                    val a = result.value
                    val five = a.fiveHour?.usage
                    val week = a.weekly?.usage
                    val tier = a.tier
                    form = if (five != null && week != null && tier != null) {
                        val line = "${tierName(tier)} 套餐，5 小时 ${Format.num(five)} 积分，每周 ${Format.num(week)} 积分"
                        form.copy(verifying = false, verified = true, planNote = line, note = FormNote.Plain(line))
                    } else {
                        form.copy(verifying = false, note = FormNote.Warn("该账号没有 Coding Plan"))
                    }
                }
                is GlmResult.Err -> {
                    val error = result.error
                    form = if (error is GlmError.KeyRefused) {
                        form.copy(verifying = false, keyRefused = true, note = FormNote.Warn("Key 无效"))
                    } else {
                        form.copy(verifying = false, note = FormNote.Plain("无法验证，请重试"))
                    }
                }
            }
        }
    }

    /**
     * 添加: the account is stored — named by what the owner typed — and the
     * monitor opens on one poll with its key. Only a key that checked out
     * reaches the action (the prototype's disabled 添加).
     */
    fun submitAccount() {
        if (submitJob?.isActive == true) return
        val editing = form.editing
        if (editing != null) {
            val name = form.name
            if (!form.canSubmit) return
            if (form.replacingKey) {
                val key = form.key.trim()
                selectionJob?.cancel()
                pollingJob?.cancel()
                initialPollJob?.cancel()
                refreshJob?.cancel()
                submitJob = scope.launch {
                    if (graph.poller.replaceAccount(editing, name, key)) {
                        accounts = graph.store.accounts()
                        graph.service.reschedule()
                        val replacement = accounts.first { it.key == key }
                        val selected = account?.key == editing.key
                        if (selected) {
                            account = null
                            selectAccount(replacement)
                        }
                        val sample = graph.poller.poll(replacement)
                        acceptSample(sample)
                        graph.service.reschedule()
                        form = AccountForm()
                        screen = accountReturnScreen
                        startPolling()
                    }
                }
                return
            }
            submitJob = scope.launch {
                if (graph.store.renameAccount(editing, name)) {
                    accounts = graph.store.accounts()
                    graph.service.reschedule()
                    if (account?.key == editing.key) {
                        account = accounts.firstOrNull { it.key == editing.key }
                        account?.let(::watchResets)
                    }
                    form = AccountForm()
                    screen = accountReturnScreen
                }
            }
            return
        }
        val name = form.name
        val key = form.key.trim()
        if (!form.canSubmit || name.isEmpty() || key.isEmpty()) return
        form = form.copy(verifying = true)
        submitJob = scope.launch {
            val firstAccount = try {
                val empty = graph.store.accounts().isEmpty()
                graph.store.addAccount(name, key)
                empty
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                form = form.copy(verifying = false, note = FormNote.Warn("保存失败"))
                return@launch
            }
            accounts = graph.store.accounts()
            form = AccountForm()
            screen = if (accountReturnScreen == Screen.STATISTICS) Screen.MONITOR else accountReturnScreen
            if (firstAccount) openSetupPage()
            graph.service.reschedule()
            pollingJob?.cancel()
            initialPollJob?.cancel()
            refreshJob?.cancel()
            dailyJob?.cancel()
            periodJob?.cancel()
            hourlyJob?.cancel()
            activityJob?.cancel()
            periodUsage = null
            dailyUsage = null
            hourlyUsage = null
            activityUsage = null
            clearRecordData()
            account = Account(name = name, key = key)
            graph.store.saveSelectedAccountId(accountId(account!!))
            refused = null
            lastError = null
            monitoringStartedAt = clock.now()
            loadLastSample(account!!)
            watchResets(account!!)
            startFreshness()
            val residentOwnsPolling = monitoringMode == MonitoringMode.RESIDENT && graph.service.managesPolling
            if (residentOwnsPolling) startPolling()
            refreshJob = scope.launch {
                poll()
                graph.service.reschedule()
                if (!residentOwnsPolling) startPolling()
                requestDailyUsage(force = true)
            }
        }
    }

    private fun tierName(tier: PlanTier): String = when (tier) {
        PlanTier.PRO -> "Pro"
        PlanTier.LITE -> "Lite"
        PlanTier.MAX -> "Max"
    }

    private companion object {
        /** the shortest string the prototype verifies (app.js `accVerify`) */
        const val KEY_MIN_LENGTH = 20
    }
}

private fun <T> GlmResult<T>.valueOrNull(): T? = when (this) {
    is GlmResult.Ok -> value
    is GlmResult.Err -> null
}
