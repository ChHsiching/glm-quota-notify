package io.github.chhsiching.glmquotanotify.service

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** Whether watching continues when the app is closed (GLOSSARY: Monitoring Mode). */
enum class MonitoringMode { RESIDENT, ON_DEMAND }

/**
 * The boundary of the specialUse monitoring service: select its mode, manage
 * its lifecycle and expose the system channel settings.
 */
interface MonitorService {
    fun start(mode: MonitoringMode)
    fun stop()
    /** True when this boundary owns the Resident polling producer. */
    val managesPolling: Boolean get() = false
    fun setAppVisible(visible: Boolean) {}
    fun reschedule() {}
    val running: Boolean get() = false
    val startFailed: Boolean get() = false
    val exactAlarmAllowed: Boolean get() = true
    val watchdogArmed: Boolean get() = false
    fun openExactAlarmSettings() {}
    fun notificationVisible(): Boolean = true
    fun openNotificationSettings() {}
    fun modeChanges(): Flow<MonitoringMode> = emptyFlow()
}
