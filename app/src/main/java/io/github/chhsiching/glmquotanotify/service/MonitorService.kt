package io.github.chhsiching.glmquotanotify.service

/** Whether watching continues when the app is closed (GLOSSARY: Monitoring Mode). */
enum class MonitoringMode { RESIDENT, ON_DEMAND }

/**
 * The boundary of the monitoring foreground service (the specialUse service
 * of ADR-0002): start it in the chosen mode, stop it. The service itself is a
 * later ticket's.
 */
interface MonitorService {
    fun start(mode: MonitoringMode)
    fun stop()
    /** True when this boundary owns the Resident polling producer. */
    val managesPolling: Boolean get() = false
    fun setAppVisible(visible: Boolean) {}
    fun reschedule() {}
}
