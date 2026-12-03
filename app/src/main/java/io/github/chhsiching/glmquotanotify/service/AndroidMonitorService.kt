package io.github.chhsiching.glmquotanotify.service

import android.app.Notification
import android.app.ActivityManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.chhsiching.glmquotanotify.MainActivity
import io.github.chhsiching.glmquotanotify.R
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.Format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** The platform boundary owns service starts, channel settings and the fallback job. */
class AndroidMonitorService(private val context: Context) : MonitorService {
    internal val schedule = ResidentSchedule()
    internal val watchdog = ResidentWatchdog(context)
    private val modes = MutableSharedFlow<MonitoringMode>(extraBufferCapacity = 1)
    private var fallbackScheduled = false
    @Volatile private var residentRequested = false
    @Volatile override var running: Boolean = false
        internal set
    @Volatile override var startFailed: Boolean = false
        internal set
    override val managesPolling: Boolean get() = true

    private var stopGeneration = 0L

    @Synchronized override fun start(mode: MonitoringMode) {
        if (mode != MonitoringMode.RESIDENT) { stop(); return }
        stopGeneration++
        residentRequested = true
        watchdog.arm()
        requestStart(ResidentStartReason.USER)
    }

    private fun requestStart(reason: ResidentStartReason) {
        try {
            val intent = Intent(context, ResidentForegroundService::class.java)
                .putExtra(ResidentForegroundService.EXTRA_START_REASON, reason.name)
            ContextCompat.startForegroundService(context, intent)
            startFailed = false
        } catch (_: RuntimeException) {
            startFailed = true
            scheduleFallback()
        }
    }

    @Synchronized internal fun recoveryGeneration(): Long = stopGeneration

    @Synchronized internal fun cancelRecovery(generation: Long) {
        if (generation == stopGeneration) watchdog.cancel()
    }

    @Synchronized internal fun recover(generation: Long, reason: ResidentStartReason) {
        if (generation != stopGeneration) return
        residentRequested = true
        watchdog.arm(force = true)
        if (!running) requestStart(reason)
    }

    @Synchronized override fun stop() {
        schedule.stopIntentionally()
        stopGeneration++
        residentRequested = false
        watchdog.cancel()
        cancelFallback()
        context.stopService(Intent(context, ResidentForegroundService::class.java))
        running = false
    }
    override fun setAppVisible(visible: Boolean) {
        schedule.setVisible(visible)
        if (!visible && residentRequested && context.getSystemService(ActivityManager::class.java).isBackgroundRestricted) scheduleFallback()
        else if (visible && running) cancelFallback()
    }
    override fun reschedule() = schedule.wake()
    override fun modeChanges(): Flow<MonitoringMode> = modes
    @Synchronized internal fun modeChanged(mode: MonitoringMode) {
        if (mode != MonitoringMode.RESIDENT) stopGeneration++
        residentRequested = mode == MonitoringMode.RESIDENT
        if (!residentRequested) { schedule.stopIntentionally(); watchdog.cancel(); cancelFallback() }
        modes.tryEmit(mode)
    }
    @Synchronized internal fun residentStarted(generation: Long): Boolean {
        if (generation != stopGeneration && !residentRequested) return false
        residentRequested = true
        watchdog.arm()
        return true
    }

    override val exactAlarmAllowed: Boolean get() = watchdog.allowed()
    override val watchdogArmed: Boolean get() = watchdog.armed()
    override fun openExactAlarmSettings() = watchdog.openPermissionSettings()

    override fun notificationVisible(): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java)
        return manager.getNotificationChannel(AndroidNotifier.SERVICE)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, AndroidNotifier.SERVICE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    @Synchronized internal fun scheduleFallback() {
        if (fallbackScheduled) return
        val info = JobInfo.Builder(FALLBACK_JOB_ID, ComponentName(context, DegradedPollJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(15 * 60_000L)
            .build()
        val result = runCatching { context.getSystemService(JobScheduler::class.java).schedule(info) }
            .getOrDefault(JobScheduler.RESULT_FAILURE)
        fallbackScheduled = result == JobScheduler.RESULT_SUCCESS
    }

    @Synchronized internal fun cancelFallback() {
        context.getSystemService(JobScheduler::class.java).cancel(FALLBACK_JOB_ID)
        fallbackScheduled = false
    }

    private companion object { const val FALLBACK_JOB_ID = 10721 }
}

/** The single foreground owner of Resident polling and its restart observations. */
class ResidentForegroundService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var graph: GqnGraph
    private var loopJob: Job? = null
    private var promoted = false
    private var startRecorded = false
    private val control get() = graph.service as? AndroidMonitorService

    override fun onCreate() {
        super.onCreate()
        graph = graphProvider(applicationContext)
        val serviceControl = control
        val startupGeneration = serviceControl?.recoveryGeneration()
        val initial = residentNotification(this, graph, emptyList())
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION_ID, initial, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(NOTIFICATION_ID, initial)
        } catch (_: RuntimeException) {
            control?.apply { startFailed = true; running = false; scheduleFallback() }
            stopSelf()
            return
        }
        promoted = true
        control?.apply { running = true; startFailed = false }
        loopJob = scope.launch {
            if (graph.store.monitoringMode() != MonitoringMode.RESIDENT) {
                control?.modeChanged(MonitoringMode.ON_DEMAND)
                stopSelf()
                return@launch
            }
            if (serviceControl != null && startupGeneration != null && !serviceControl.residentStarted(startupGeneration)) {
                stopSelf()
                return@launch
            }
            control?.apply {
                if (!schedule.appVisible && graph.isBackgroundRestricted()) scheduleFallback() else cancelFallback()
            }
            launch {
                graph.poller.samples().collect { updateNotification() }
            }
            val schedule = control?.schedule ?: ResidentSchedule()
            launch {
                var version = schedule.version()
                while (isActive) {
                    schedule.awaitChange(version)
                    version = schedule.version()
                    updateNotification()
                }
            }
            updateNotification()
            ResidentLoop(graph.store, graph.poller, {
                val restricted = graph.isBackgroundRestricted()
                if (restricted && !schedule.appVisible) control?.scheduleFallback()
                restricted
            }, schedule).run()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            scope.launch {
                graph.store.saveMonitoringMode(MonitoringMode.ON_DEMAND)
                control?.modeChanged(MonitoringMode.ON_DEMAND)
                control?.cancelFallback()
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (promoted && !startRecorded) {
            startRecorded = true
            val reason = if (intent == null) ResidentStartReason.STICKY else
                ResidentStartReason.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_START_REASON) } ?: ResidentStartReason.USER
            scope.launch {
                if (graph.store.monitoringMode() == MonitoringMode.RESIDENT) {
                    graph.poller.restoreClock()
                    graph.store.recordResidentStart(ResidentStart(graph.clock.now(), reason))
                }
            }
        }
        return START_STICKY
    }

    private suspend fun updateNotification() {
        val accounts = graph.store.accounts()
        val samples = accounts.mapNotNull { account ->
            graph.store.latestSuccessful(account)?.let { account to it }
        }
        getSystemService(NotificationManager::class.java).notify(
            NOTIFICATION_ID, residentNotification(this, graph, samples, accountCount = accounts.size),
        )
    }

    override fun onDestroy() {
        loopJob?.cancel()
        scope.cancel()
        control?.running = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "io.github.chhsiching.glmquotanotify.STOP_RESIDENT"
        const val EXTRA_START_REASON = "resident_start_reason"
        const val NOTIFICATION_ID = 10720
        internal var graphProvider: (Context) -> GqnGraph = { GqnGraph.real(it) }
    }
}

/** A refused service start can still attempt a periodic poll when Android permits jobs. */
class DegradedPollJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val graph = GqnGraph.real(applicationContext)
        work = scope.launch(Dispatchers.IO) {
            val control = graph.service as? AndroidMonitorService
            if (graph.store.monitoringMode() == MonitoringMode.RESIDENT && control?.running != true &&
                control?.schedule?.appVisible != true) {
                graph.poller.restoreClock()
                pollConfiguredOnce(graph.store, graph.poller) { account, sample ->
                    graph.store.recordResidentPoll(account, sample.fetchedAt, java.time.Duration.ofMinutes(15))
                }
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean { work?.cancel(); return false }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}

internal fun residentNotification(
    context: Context,
    graph: GqnGraph,
    samples: List<Pair<Account, Sample>>,
    accountCount: Int = samples.size,
): Notification {
    val now = graph.clock.now()
    fun remainingShare(allowance: io.github.chhsiching.glmquotanotify.api.Allowance): Double? {
        val remaining = Format.remaining(allowance)
        val usage = allowance.usage
        if (remaining != null && usage != null && usage > 0) return remaining / usage
        return allowance.percentageUsed?.let { (100.0 - it) / 100.0 }
    }
    val ordered = samples.sortedBy { (_, sample) ->
        listOfNotNull(sample.allowances?.fiveHour, sample.allowances?.weekly)
            .mapNotNull(::remainingShare).minOrNull() ?: Double.POSITIVE_INFINITY
    }
    val many = accountCount > 1
    fun line(account: Account, label: String, allowance: io.github.chhsiching.glmquotanotify.api.Allowance?): String {
        if (allowance == null) return ""
        val name = if (many) "${account.name}  " else ""
        val reset = allowance.resetTime?.let { Format.whenText(it, now) + " 重置" } ?: "未开始计时"
        return name + label + " " + Format.percentLeft(allowance) + "  " + reset
    }
    val lines = ordered.flatMap { (account, sample) ->
        listOf(line(account, "5 小时", sample.allowances?.fiveHour), line(account, "每周", sample.allowances?.weekly)).filter { it.isNotEmpty() }
    }
    val first = ordered.firstOrNull()
    val collapsed = first?.let { (account, sample) ->
        val row = sample.allowances?.fiveHour
        val prefix = if (many) account.name + " " else ""
        if (row == null) "正在更新额度" else prefix + Format.percentLeft(row) + " " +
            (row.resetTime?.let { Format.whenText(it, now) + " 重置" } ?: "未开始计时")
    } ?: "正在更新额度"
    val openIntent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    first?.first?.let { openIntent.putExtra(AndroidNotifier.EXTRA_ACCOUNT_ID, accountId(it)) }
    val open = PendingIntent.getActivity(context, 0, openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val stop = PendingIntent.getService(context, 1, Intent(context, ResidentForegroundService::class.java).setAction(ResidentForegroundService.ACTION_STOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val style = NotificationCompat.InboxStyle()
    lines.forEach { style.addLine(it) }
    return NotificationCompat.Builder(context, AndroidNotifier.SERVICE)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("额度监控运行中")
        .setContentText(collapsed)
        .setStyle(style)
        .setContentIntent(open)
        .addAction(0, "停止监控", stop)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setSilent(true)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setOngoing(true)
        .build()
}
