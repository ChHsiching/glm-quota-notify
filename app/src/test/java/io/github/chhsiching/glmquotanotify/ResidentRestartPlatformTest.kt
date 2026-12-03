package io.github.chhsiching.glmquotanotify

import android.app.Service
import android.app.AlarmManager
import android.content.ComponentName
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.app.Application
import android.os.Looper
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
import io.github.chhsiching.glmquotanotify.service.WatchdogReceiver
import io.github.chhsiching.glmquotanotify.service.ResidentStartReason
import io.github.chhsiching.glmquotanotify.service.ResidentStart
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import io.github.chhsiching.glmquotanotify.store.Store
import java.util.concurrent.TimeUnit
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResidentRestartPlatformTest {
    @Test
    fun `a sticky null-intent restart resumes polling on the shared graph`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY) as FakeGlmApi
        AndroidNotifier(context)
        ResidentForegroundService.graphProvider = { graph }
        val controller = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            val result = controller.get().onStartCommand(null, 0, 1)
            shadowOf(Looper.getMainLooper()).idle()
            (graph.clock as FixedClock).advance(Duration.ofMinutes(1))
            shadowOf(Looper.getMainLooper()).idleFor(60, TimeUnit.SECONDS)
            assertThat(result).isEqualTo(Service.START_STICKY)
            assertThat(api.requests.count { it.call == GlmCall.ALLOWANCES }).isEqualTo(1)
            controller.get().onStartCommand(null, 0, 2)
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(runBlocking { graph.store.residentStarts(Instant.MIN) })
                .containsExactly(ResidentStart(Instant.parse("2026-11-26T08:20:07Z"), ResidentStartReason.STICKY))
        } finally {
            controller.destroy()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }
    @Test
    fun `Resident arms one exact watchdog and On-demand cancels it`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName = ComponentName(context, ResidentForegroundService::class.java)
            override fun stopService(name: Intent): Boolean = true
        }
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val control = AndroidMonitorService(startable)
        try {
            control.start(MonitoringMode.RESIDENT)
            val alarms = shadowOf(alarmManager).scheduledAlarms
            assertThat(alarms).hasSize(1)
            assertThat(alarms.single().isAllowWhileIdle).isTrue()
            assertThat(alarms.single().triggerAtTime - SystemClock.elapsedRealtime()).isIn(300_000L..900_000L)
            control.start(MonitoringMode.ON_DEMAND)
            assertThat(shadowOf(alarmManager).scheduledAlarms).isEmpty()
        } finally {
            control.stop()
        }
    }

    @Test
    fun `a watchdog delivery restarts a dead Resident service`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        var latch: CountDownLatch? = null
        val starts = mutableListOf<Intent>()
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName {
                synchronized(starts) { starts.add(service) }
                latch?.countDown()
                return ComponentName(context, ResidentForegroundService::class.java)
            }
            override fun stopService(name: Intent): Boolean = true
        }
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val control = AndroidMonitorService(startable)
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, control, base.apiFor, resets = base.resets)
        ResidentForegroundService.graphProvider = { graph }
        val manager = context.getSystemService(AlarmManager::class.java)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val receiver = WatchdogReceiver()
        context.registerReceiver(receiver, IntentFilter(WatchdogReceiver.ACTION), Context.RECEIVER_NOT_EXPORTED)
        try {
            control.start(MonitoringMode.RESIDENT)
            synchronized(starts) { starts.clear() }
            val alarm = shadowOf(manager).peekNextScheduledAlarm()
            latch = CountDownLatch(1)
            shadowOf(manager).fireAlarm(alarm)
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(latch!!.await(3, TimeUnit.SECONDS)).isTrue()
            assertThat(synchronized(starts) { starts.size }).isEqualTo(1)
        } finally {
            control.stop()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
            context.unregisterReceiver(receiver)
        }
    }

    @Test
    fun `boot and package replacement restart a configured Resident`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        var latch = CountDownLatch(1)
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName {
                latch.countDown()
                return ComponentName(context, ResidentForegroundService::class.java)
            }
            override fun stopService(name: Intent): Boolean = true
        }
        val control = AndroidMonitorService(startable)
        val graph = GqnGraph(base.clock, base.notifier, base.store, base.poller, base.plan, control, base.apiFor, resets = base.resets)
        ResidentForegroundService.graphProvider = { graph }
        try {
            for (action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED)) {
                val intent = Intent(action).setPackage(context.packageName)
                val resolved = context.packageManager.queryBroadcastReceivers(intent, 0)
                    .firstOrNull { it.activityInfo.name.endsWith("ResidentRecoveryReceiver") }
                assertThat(resolved).isNotNull()
                assertThat(resolved!!.activityInfo.exported).isFalse()
                val receiver = Class.forName(resolved.activityInfo.name).getDeclaredConstructor().newInstance() as android.content.BroadcastReceiver
                context.registerReceiver(receiver, IntentFilter(action), Context.RECEIVER_EXPORTED)
                try {
                    latch = CountDownLatch(1)
                    context.sendBroadcast(intent)
                    shadowOf(Looper.getMainLooper()).idle()
                    assertThat(latch.await(3, TimeUnit.SECONDS)).isTrue()
                } finally {
                    context.unregisterReceiver(receiver)
                }
            }
        } finally {
            control.stop()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }

    @Test
    fun `a deliberate stop wins when service startup was already in progress`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName = ComponentName(context, ResidentForegroundService::class.java)
            override fun stopService(name: Intent): Boolean = true
        }
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val readStarted = CompletableDeferred<Unit>()
        val releaseRead = CompletableDeferred<Unit>()
        val store = object : Store by base.store {
            override suspend fun monitoringMode(): MonitoringMode {
                val prior = base.store.monitoringMode()
                readStarted.complete(Unit)
                releaseRead.await()
                return prior
            }
        }
        val control = AndroidMonitorService(startable)
        val graph = GqnGraph(base.clock, base.notifier, store, base.poller, base.plan, control, base.apiFor, resets = base.resets)
        AndroidNotifier(context)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        ResidentForegroundService.graphProvider = { graph }
        control.start(MonitoringMode.RESIDENT)
        val service = Robolectric.buildService(ResidentForegroundService::class.java).create()
        try {
            assertThat(readStarted.isCompleted).isTrue()
            runBlocking { store.saveMonitoringMode(MonitoringMode.ON_DEMAND) }
            control.stop()
            releaseRead.complete(Unit)
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(shadowOf(service.get()).isStoppedBySelf).isTrue()
            assertThat(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms).isEmpty()
        } finally {
            service.destroy()
            control.stop()
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }

    @Test
    fun `missing exact alarm access is visible and opens its system setting`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName = ComponentName(context, ResidentForegroundService::class.java)
            override fun stopService(name: Intent): Boolean = true
        }
        val control = AndroidMonitorService(startable)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        try {
            control.start(MonitoringMode.RESIDENT)
            assertThat(control.exactAlarmAllowed).isFalse()
            assertThat(control.watchdogArmed).isFalse()
            assertThat(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms).isEmpty()
            control.openExactAlarmSettings()
            val setting = shadowOf(context as Application).nextStartedActivity
            assertThat(setting.action).isEqualTo(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            assertThat(setting.dataString).isEqualTo("package:${context.packageName}")
        } finally {
            control.stop()
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
        }
    }

    @Test
    fun `a stale watchdog delivery cannot start On-demand monitoring`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val checked = CountDownLatch(1)
        val store = object : Store by base.store {
            override suspend fun monitoringMode(): MonitoringMode = base.store.monitoringMode().also { checked.countDown() }
        }
        val afterDelivery = AtomicBoolean(false)
        val started = CountDownLatch(1)
        val startable = object : ContextWrapper(context) {
            override fun startForegroundService(service: Intent): ComponentName {
                if (afterDelivery.get()) started.countDown()
                return ComponentName(context, ResidentForegroundService::class.java)
            }
            override fun stopService(name: Intent): Boolean = true
        }
        val control = AndroidMonitorService(startable)
        val graph = GqnGraph(base.clock, base.notifier, store, base.poller, base.plan, control, base.apiFor, resets = base.resets)
        val receiver = WatchdogReceiver()
        context.registerReceiver(receiver, IntentFilter(WatchdogReceiver.ACTION), Context.RECEIVER_NOT_EXPORTED)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        ResidentForegroundService.graphProvider = { graph }
        try {
            control.start(MonitoringMode.RESIDENT)
            val manager = context.getSystemService(AlarmManager::class.java)
            val alarm = shadowOf(manager).peekNextScheduledAlarm()
            runBlocking { store.saveMonitoringMode(MonitoringMode.ON_DEMAND) }
            afterDelivery.set(true)
            shadowOf(manager).fireAlarm(alarm)
            shadowOf(Looper.getMainLooper()).idle()
            assertThat(checked.await(3, TimeUnit.SECONDS)).isTrue()
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
            while (control.watchdogArmed && System.nanoTime() < deadline) Thread.yield()
            assertThat(control.watchdogArmed).isFalse()
            assertThat(started.count).isEqualTo(1)
            assertThat(shadowOf(manager).scheduledAlarms).isEmpty()
        } finally {
            control.stop()
            context.unregisterReceiver(receiver)
            ResidentForegroundService.graphProvider = { GqnGraph.real(it) }
        }
    }
}
