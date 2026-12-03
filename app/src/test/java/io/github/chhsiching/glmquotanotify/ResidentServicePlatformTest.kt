package io.github.chhsiching.glmquotanotify

import android.app.NotificationManager
import android.app.Notification
import android.app.ActivityManager
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.app.job.JobScheduler
import android.os.Looper
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.ResidentForegroundService
import io.github.chhsiching.glmquotanotify.service.AndroidMonitorService
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResidentServicePlatformTest {
    @Test
    fun `resident monitoring is declared as a special-use foreground service`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = ComponentName(context, "io.github.chhsiching.glmquotanotify.service.ResidentForegroundService")
        val service = context.packageManager.getServiceInfo(name, 0)
        assertThat(service.exported).isFalse()
        assertThat(service.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            .isEqualTo(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }
    @Test
    fun `hiding the silent service channel does not stop Resident Samples`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        runBlocking { graph.poller.poll(graph.store.accounts().single()) }
        AndroidNotifier(context)
        ResidentForegroundService.graphProvider = { graph }
        val serviceController = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            val service = serviceController.get()
            val notification = shadowOf(service).lastForegroundNotification
            assertThat(notification.channelId).isEqualTo(AndroidNotifier.SERVICE)
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = manager.getNotificationChannel(AndroidNotifier.SERVICE)
            assertThat(channel.sound).isNull()
            assertThat(channel.shouldVibrate()).isFalse()
            channel.importance = NotificationManager.IMPORTANCE_NONE
            manager.createNotificationChannel(channel)
            assertThat(manager.getNotificationChannel(AndroidNotifier.SERVICE).importance).isEqualTo(NotificationManager.IMPORTANCE_NONE)
            assertThat(AndroidMonitorService(context).notificationVisible()).isFalse()
            shadowOf(Looper.getMainLooper()).idle()
            (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
            shadowOf(Looper.getMainLooper()).idleFor(60, TimeUnit.SECONDS)
            assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(2)
            assertThat(shadowOf(service).isStoppedBySelf).isFalse()
        } finally {
            serviceController.destroy()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }

    @Test
    fun `a refused Resident start schedules and then cancels the degraded job`() {
        val app = ApplicationProvider.getApplicationContext<android.content.Context>()
        val refused = object : ContextWrapper(app) {
            override fun startForegroundService(service: Intent): ComponentName? = throw IllegalStateException("refused")
            override fun stopService(name: Intent): Boolean = true
        }
        val controller = AndroidMonitorService(refused)
        val jobs = app.getSystemService(JobScheduler::class.java)
        controller.start(MonitoringMode.RESIDENT)
        assertThat(controller.startFailed).isTrue()
        val job = jobs.allPendingJobs.single { it.service.className.endsWith("DegradedPollJobService") }
        assertThat(job.intervalMillis).isEqualTo(15 * 60_000L)
        controller.stop()
        assertThat(jobs.allPendingJobs.none { it.service.className.endsWith("DegradedPollJobService") }).isTrue()
    }

    @Test
    fun `the stop notification action selects On-demand and stops the service`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        AndroidNotifier(context)
        ResidentForegroundService.graphProvider = { graph }
        val serviceController = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            val service = serviceController.get()
            service.onStartCommand(Intent(context, ResidentForegroundService::class.java).setAction(ResidentForegroundService.ACTION_STOP), 0, 1)
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(runBlocking { graph.store.monitoringMode() }).isEqualTo(MonitoringMode.ON_DEMAND)
            assertThat(shadowOf(service).isStoppedBySelf).isTrue()
        } finally {
            serviceController.destroy()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }

    @Test
    fun `a restricted background schedules the degraded fallback`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val activityManager = context.getSystemService(ActivityManager::class.java)
        shadowOf(activityManager).setBackgroundRestricted(true)
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName = ComponentName(context, ResidentForegroundService::class.java)
            override fun stopService(name: Intent): Boolean = true
        }
        val controller = AndroidMonitorService(startable)
        val jobs = context.getSystemService(JobScheduler::class.java)
        try {
            controller.start(MonitoringMode.RESIDENT)
            controller.setAppVisible(true)
            controller.setAppVisible(false)
            assertThat(jobs.allPendingJobs.single { it.service.className.endsWith("DegradedPollJobService") }.intervalMillis)
                .isEqualTo(15 * 60_000L)
        } finally {
            controller.stop()
            shadowOf(activityManager).setBackgroundRestricted(false)
        }
    }

    @Test
    fun `On-demand schedules no background job on a restricted device`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val activityManager = context.getSystemService(ActivityManager::class.java)
        shadowOf(activityManager).setBackgroundRestricted(true)
        val controller = AndroidMonitorService(context)
        val jobs = context.getSystemService(JobScheduler::class.java)
        try {
            controller.setAppVisible(true)
            controller.setAppVisible(false)
            assertThat(jobs.allPendingJobs.none { it.service.className.endsWith("DegradedPollJobService") }).isTrue()
        } finally {
            controller.stop()
            shadowOf(activityManager).setBackgroundRestricted(false)
        }
    }

    @Test
    fun `the Activity and service use one real graph for the process`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val fromActivity = GqnGraph.real(context)
        val fromService = GqnGraph.real(context.applicationContext)
        assertThat(fromService).isSameInstanceAs(fromActivity)
        assertThat(fromService.store).isSameInstanceAs(fromActivity.store)
        assertThat(fromService.poller).isSameInstanceAs(fromActivity.poller)
        assertThat(fromService.clock).isSameInstanceAs(fromActivity.clock)
    }

    @Test
    fun `the Resident notification names its account when another account has no Sample yet`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val accounts = listOf(Account("first", "fake-first"), Account("second", "fake-second"))
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = accounts)
        runBlocking { graph.poller.poll(accounts.first()) }
        AndroidNotifier(context)
        ResidentForegroundService.graphProvider = { graph }
        val serviceController = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            shadowOf(Looper.getMainLooper()).idle()
            val manager = context.getSystemService(NotificationManager::class.java)
            val notification = shadowOf(manager).getNotification(ResidentForegroundService.NOTIFICATION_ID)
            assertThat(notification.extras.getString(Notification.EXTRA_TEXT)).contains("first")
        } finally {
            serviceController.destroy()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }

    @Test
    fun `the Resident notification surfaces the account with the lowest allowance`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val accounts = listOf(Account("first", "fake-first"), Account("second", "fake-second"))
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = accounts)
        val secondApi = graph.apiFor(accounts[1].key) as FakeGlmApi
        val weeklyLow = ScenarioReader.readResource("alert-weeklow").account.payloads.getValue(GlmCall.ALLOWANCES)
        secondApi.script(GlmCall.ALLOWANCES, weeklyLow.toString())
        runBlocking { accounts.forEach { graph.poller.poll(it) } }
        AndroidNotifier(context)
        ResidentForegroundService.graphProvider = { graph }
        val serviceController = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            shadowOf(Looper.getMainLooper()).idle()
            val manager = context.getSystemService(NotificationManager::class.java)
            val notification = shadowOf(manager).getNotification(ResidentForegroundService.NOTIFICATION_ID)
            assertThat(notification.extras.getString(Notification.EXTRA_TEXT)).startsWith("second ")
        } finally {
            serviceController.destroy()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }


    @Test
    fun `the Resident notification refreshes after accounts change without another Sample`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val accounts = mutableListOf(Account("first", "fake-first"), Account("second", "fake-second"))
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"), accounts = accounts.toList())
        runBlocking { accounts.forEach { base.poller.poll(it) } }
        val store = object : Store by base.store {
            override suspend fun accounts(): List<Account> = accounts.toList()
        }
        val control = AndroidMonitorService(context)
        val graph = GqnGraph(base.clock, base.notifier, store, base.poller, base.plan, control, base.apiFor, resets = base.resets)
        AndroidNotifier(context)
        ResidentForegroundService.graphProvider = { graph }
        val serviceController = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            shadowOf(Looper.getMainLooper()).idle()
            val manager = context.getSystemService(NotificationManager::class.java)
            fun text() = shadowOf(manager).getNotification(ResidentForegroundService.NOTIFICATION_ID)
                .extras.getString(Notification.EXTRA_TEXT)
            assertThat(text()).startsWith("first ")
            accounts.removeAt(0)
            control.reschedule()
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(text()).doesNotContain("first")
        } finally {
            serviceController.destroy()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }

}
