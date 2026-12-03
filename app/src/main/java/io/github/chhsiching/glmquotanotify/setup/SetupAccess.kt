package io.github.chhsiching.glmquotanotify.setup

/** Settings the owner can inspect or open from Setup. */
enum class SetupSetting { NOTIFICATION, BATTERY, POWER_POLICY, EXACT_ALARM, AUTOSTART }

data class SetupStatus(
    val notificationsAllowed: Boolean,
    val batteryExempt: Boolean,
    val exactAlarmAllowed: Boolean,
    val vendorSettingsApplicable: Boolean,
) {
    val pendingCount: Int get() = listOf(notificationsAllowed, batteryExempt, exactAlarmAllowed).count { !it } +
        if (vendorSettingsApplicable) 2 else 0
    val settingCount: Int get() = if (vendorSettingsApplicable) 5 else 3
}

/** The navigation and OS-reading boundary. Opening a screen does not change its state. */
interface SetupAccess {
    fun read(): SetupStatus
    fun open(setting: SetupSetting)
}

object NoSetupAccess : SetupAccess {
    override fun read() = SetupStatus(false, false, false, vendorSettingsApplicable = false)
    override fun open(setting: SetupSetting) = Unit
}
