package io.github.chhsiching.glmquotanotify.notify

enum class AlertThresholds(val first: Int?, val urgent: Int) {
    THIRTY_FIFTEEN(30, 15),
    TWENTY_TEN(20, 10),
    FIFTEEN_ONLY(null, 15),
}

enum class ResetExpiryAlert { OBTAINED_AND_ONE_HOUR, FIFTEEN_MINUTES, OFF }
enum class PeakHoursAlert { TEN_MINUTES, THIRTY_MINUTES, OFF }

data class AlertSettings(
    val enabled: Boolean = true,
    val thresholds: AlertThresholds = AlertThresholds.THIRTY_FIFTEEN,
    val exhaustionLeadMinutes: Int = 30,
    val refreshLeadMinutes: Int = 30,
    val everyPercent: Boolean = false,
    val resetExpiryAlert: ResetExpiryAlert = ResetExpiryAlert.OBTAINED_AND_ONE_HOUR,
    val peakHoursAlert: PeakHoursAlert = PeakHoursAlert.TEN_MINUTES,
    val pausedUntil: java.time.Instant? = null,
) {
    fun allowsAlert(now: java.time.Instant): Boolean = enabled && (pausedUntil?.let { !now.isBefore(it) } ?: true)
}
