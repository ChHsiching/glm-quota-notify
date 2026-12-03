package io.github.chhsiching.glmquotanotify.notify

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.clock.PeakHours
import io.github.chhsiching.glmquotanotify.forecast.BurnRate
import io.github.chhsiching.glmquotanotify.forecast.RateSource
import io.github.chhsiching.glmquotanotify.forecast.RecentActivity
import io.github.chhsiching.glmquotanotify.forecast.estimateForecast
import io.github.chhsiching.glmquotanotify.forecast.exhaustionAt
import io.github.chhsiching.glmquotanotify.forecast.remainingAt
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetOrigin
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.available
import io.github.chhsiching.glmquotanotify.reset.resetGain
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.Format
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.first

/** The stored aliases are kept for existing alert deduplication data. */
enum class AllowanceAlert(val kind: ResetKind, val storedKey: String, val label: String) {
    FIVE_HOUR(ResetKind.FIVE_HOUR, "5 小时额度", "5 小时额度"),
    WEEK(ResetKind.WEEK, "每周额度", "每周额度");

    companion object {
        fun forKind(kind: ResetKind): AllowanceAlert = entries.first { it.kind == kind }
    }
}

/** The last observation and sent tiers for one account and allowance. */
data class AlertProgress(val resetTime: Instant?, val share: Double, val sent: Set<Int>)

/** Account-scoped events sent for the current tariff day. */
data class PollAlertProgress(
    val peakStartDay: String? = null,
    val peakEndDay: String? = null,
    val consecutiveFailures: Int = 0,
    val failureSent: Boolean = false,
    val keyRefusedSent: Boolean = false,
)

/** Decides alerts from Samples and remembers each event across restarts. */
class AllowanceAlerts(private val store: Store, private val notifier: Notifier) {
    suspend fun accept(account: Account, sample: Sample) = lock(account).withLock {
        acceptLocked(account, sample)
    }

    /** Coalesces a manual success with the same allowance's recovery transition. */
    suspend fun markManualReset(account: Account, identity: AllowanceAlert, wasExhausted: Boolean): Boolean = lock(account).withLock {
        val previous = store.alertProgress(account, identity.storedKey) ?: return@withLock false
        if (previous.share <= 0) {
            store.saveAlertProgress(account, identity.storedKey, previous.copy(sent = previous.sent + MANUAL_RECOVERY))
            false
        } else if (wasExhausted && RECOVERY_EMITTED in previous.sent) {
            true
        } else {
            if (wasExhausted && RECOVERY_PENDING in previous.sent) {
                store.saveAlertProgress(account, identity.storedKey, previous.copy(sent = previous.sent - RECOVERY_PENDING + RECOVERY_EMITTED))
            }
            false
        }
    }

    private fun lock(account: Account): Mutex = locks.computeIfAbsent(accountId(account)) { Mutex() }

    private suspend fun acceptLocked(account: Account, sample: Sample) {
        if (store.wasRemoved(account)) return
        val settings = store.alertSettings()
        val accounts = store.accounts()
        val displayName = accounts.firstOrNull { it.key == account.key }?.name ?: account.name
        val prefix = if (accounts.size > 1) "$displayName " else ""
        val allowed = store.monitoringMode() != MonitoringMode.ON_DEMAND && settings.allowsAlert(sample.fetchedAt)
        checkFailure(account, sample, prefix, allowed)
        if (!allowed) return
        checkPeak(account, sample.fetchedAt, settings, prefix)
        val allowances = sample.allowances ?: return
        val history = store.history(account, sample.fetchedAt.minusSeconds(7 * 24 * 3600 + 1800)).first()
        val forecast = estimateForecast(history, sample.fetchedAt)
        val read = store.resetListRead(account)
        val available = read?.list?.takeIf { read.trusted && !read.reading }?.available(sample.fetchedAt).orEmpty()
        val attempt = store.resetAttempt(account)
        val awaitingRefresh = listOfNotNull(allowances.fiveHour, allowances.weekly).any {
            it.resetTime?.let { at -> !at.isAfter(sample.fetchedAt) } == true
        }
        fun action(kind: ResetKind): List<NotificationAction> {
            if (awaitingRefresh || (attempt != null && attempt.phase != ResetPhase.FAILED) || allowances.resetGain(kind) <= 0) return emptyList()
            val reset = available.firstOrNull { it.kind == kind } ?: return emptyList()
            return listOf(NotificationAction("使用重置额度", NotificationDestination.ResetConfirmation(reset)))
        }
        check(account, AllowanceAlert.FIVE_HOUR, allowances.fiveHour, prefix, sample.fetchedAt, forecast.burnRate,
            forecastEndEnabled = forecast.recentActivity != RecentActivity.NO_REQUESTS, settings = settings, resetAction = action(ResetKind.FIVE_HOUR))
        check(account, AllowanceAlert.WEEK, allowances.weekly, prefix, sample.fetchedAt, forecast.burnRate,
            forecastEndEnabled = true, settings = settings, resetAction = action(ResetKind.WEEK))
    }

    private suspend fun checkFailure(account: Account, sample: Sample, prefix: String, allowed: Boolean) {
        val previous = store.pollAlertProgress(account)
        var progress = when {
            sample.allowances != null || sample.error is GlmError.KeyRefused ->
                previous.copy(consecutiveFailures = 0, failureSent = false)
            sample.error != null -> previous.copy(consecutiveFailures = (previous.consecutiveFailures + 1).coerceAtMost(2))
            else -> previous
        }
        val refused = sample.error as? GlmError.KeyRefused
        if (refused != null && !progress.keyRefusedSent && allowed && notifier.canPost("alerts")) {
            notifier.post(GqnNotification("alerts", "${prefix}Key 已失效", refused.message, accountId = accountId(account), contentDestination = NotificationDestination.EditAccount))
            progress = progress.copy(keyRefusedSent = true)
        }
        if (sample.error != null && sample.error !is GlmError.KeyRefused && progress.consecutiveFailures >= 2 &&
            !progress.failureSent && allowed && notifier.canPost("alerts")) {
            val latest = store.latestSuccessful(account)
            val age = latest?.let { Format.dur(Duration.between(it.fetchedAt, sample.fetchedAt)) + "前" }
            val text = if (sample.error is GlmError.Network) {
                if (age == null) "网络连接失败" else "网络连接失败，数据为 $age"
            } else if (age == null) "无法更新额度" else "最近一次更新在 $age"
            val title = if (prefix.isEmpty()) "无法更新额度" else "${prefix.removeSuffix(" ")}额度无法更新"
            notifier.post(GqnNotification("alerts", title, text, actions = listOf(NotificationAction("重试", NotificationDestination.Retry)), accountId = accountId(account)))
            progress = progress.copy(failureSent = true)
        }
        if (progress != previous) store.savePollAlertProgress(account, progress)
    }

    private suspend fun checkPeak(account: Account, now: Instant, settings: AlertSettings, prefix: String) {
        val lead = when (settings.peakHoursAlert) {
            PeakHoursAlert.TEN_MINUTES -> 10L
            PeakHoursAlert.THIRTY_MINUTES -> 30L
            PeakHoursAlert.OFF -> return
        }
        val local = now.atZone(DISPLAY_ZONE)
        if (!PeakHours.isWeekday(local.toLocalDate()) || !notifier.canPost("notices")) return
        val day = local.toLocalDate().toString()
        val time = local.toLocalTime()
        val progress = store.pollAlertProgress(account)
        when {
            !time.isBefore(PeakHours.START.minusMinutes(lead)) && time.isBefore(PeakHours.START) && (progress.peakStartDay == null || day > progress.peakStartDay) -> {
                notifier.post(GqnNotification("notices", "${prefix}${lead} 分钟后进入高峰时段", "按标准积分消耗，持续到 18:00", accountId = accountId(account)))
                store.savePollAlertProgress(account, progress.copy(peakStartDay = day))
            }
            !time.isBefore(PeakHours.END) && !time.isAfter(PeakHours.END.plusMinutes(1)) && (progress.peakEndDay == null || day > progress.peakEndDay) -> {
                notifier.post(GqnNotification("notices", "${prefix}高峰时段已结束", "非高峰时段积分消耗 50%", accountId = accountId(account)))
                store.savePollAlertProgress(account, progress.copy(peakEndDay = day))
            }
        }
    }

    private suspend fun check(
        account: Account, identity: AllowanceAlert, allowance: Allowance?, prefix: String,
        now: Instant, rate: BurnRate?, forecastEndEnabled: Boolean, settings: AlertSettings,
        resetAction: List<NotificationAction>,
    ) {
        allowance ?: return
        val label = identity.label
        val remaining = Format.remaining(allowance)
        val cap = allowance.usage?.takeIf { it > 0 }
        val share = if (remaining != null && cap != null) remaining / cap
            else allowance.percentageUsed?.let { (100 - it) / 100 } ?: return
        val reset = allowance.resetTime
        val previous = store.alertProgress(account, identity.storedKey)
        val tiers = previous?.sent?.toMutableSet() ?: mutableSetOf()
        val wasExhausted = previous?.share?.let { it <= 0 } == true
        val manualRecovery = MANUAL_RECOVERY in tiers
        val pendingAutomatic = store.resetAttempt(account)?.let {
            it.origin == ResetOrigin.AUTOMATIC && it.phase in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED) &&
                it.request.resetType == identity.kind.name
        } == true
        val newPeriod = previous != null && previous.resetTime != reset &&
            ((previous.resetTime != null && previous.resetTime <= now) || share > previous.share)
        if (newPeriod) tiers.clear()

        fun notification(channel: String, title: String, text: String, actions: List<NotificationAction> = emptyList()) =
            GqnNotification(channel, title, text, actions = actions, accountId = accountId(account))
        suspend fun postOnce(tier: Int, notification: GqnNotification): Boolean {
            if (tier !in tiers && notifier.canPost(notification.channel)) {
                notifier.post(notification)
                tiers.add(tier)
                return true
            }
            return false
        }
        if (share <= 0) {
            val text = reset?.takeIf { it > now }
                ?.let { Format.dur(Duration.between(now, it), ceil = true) + "后重置" }.orEmpty()
            postOnce(EXHAUSTED, notification("alerts", "${prefix}${label}已用完", text, resetAction))
            store.saveAlertProgress(account, identity.storedKey, AlertProgress(reset, share, tiers))
            return
        }
        if (wasExhausted) {
            tiers.clear()
            if (!manualRecovery && !pendingAutomatic) tiers.add(RECOVERY_PENDING)
        }
        if (RECOVERY_PENDING in tiers && notifier.canPost("alerts")) {
            notifier.post(notification("alerts", "${prefix}${label}已重置", "新额度已可用"))
            tiers.remove(RECOVERY_PENDING)
            tiers.add(RECOVERY_EMITTED)
        }
        if (remaining != null && reset != null && reset > now &&
            Duration.between(now, reset) <= Duration.ofMinutes(settings.refreshLeadMinutes.toLong())) {
            val time = Format.dur(Duration.between(now, reset), ceil = true)
            postOnce(REFRESH, notification("notices", "${prefix}${label} ${time}后重置", "剩余 ${Format.num(remaining)} 积分未使用"))
        }
        val end = if (remaining != null && rate != null && reset != null && reset > now) {
            exhaustionAt(remaining, rate.creditsPerHour, now, reset)
        } else null
        val pace = if (rate == null || remaining == null || cap == null || reset == null || reset <= now) "" else {
            val basis = if (rate.source == RateSource.HISTORY) "按近期速度" else "按当前速度"
            if (end == null || end >= reset) {
                val left = remainingAt(remaining, rate.creditsPerHour, now, reset)
                "$basis，重置时剩 ${Math.round(left / cap * 100)}%"
            } else {
                "$basis，预计 ${Format.whenText(end, now)} 用完" +
                    if (identity == AllowanceAlert.WEEK) "" else "，比重置早 ${Format.dur(Duration.between(end, reset))}"
            }
        }
        if (forecastEndEnabled && end != null && reset != null && end > now && end < reset &&
            Duration.between(now, end) <= Duration.ofMinutes(settings.exhaustionLeadMinutes.toLong())) {
            val lead = Format.dur(Duration.between(now, end), ceil = true)
            postOnce(FORECAST, notification("alerts", "${prefix}${label} ${lead}后用完", "比重置早 ${Format.dur(Duration.between(end, reset))}", resetAction))
        }
        val firstPosted = settings.thresholds.first?.let { threshold ->
            if (share <= threshold / 100.0) {
                postOnce(threshold, notification("notices", "${prefix}${label}剩余 ${Format.percentLeft(allowance)}", pace))
            } else false
        } ?: false
        val urgent = settings.thresholds.urgent
        val urgentPosted = if (share <= urgent / 100.0) {
            postOnce(urgent, notification("alerts", "${prefix}${label}剩余 ${Format.percentLeft(allowance)}", pace, resetAction))
        } else false
        if (settings.everyPercent && (previous == null || newPeriod || share < previous.share)) {
            val observedPercent = kotlin.math.ceil(share * 100 - 1e-9).toInt()
            if (observedPercent in 1..14) {
                val percentTier = PERCENT_BASE + observedPercent
                if (firstPosted || urgentPosted) tiers.add(percentTier)
                else postOnce(percentTier, notification("notices", "${prefix}${label}剩余 ${Format.percentLeft(allowance)}", pace))
            }
        }
        store.saveAlertProgress(account, identity.storedKey, AlertProgress(reset, share, tiers))
    }

    private companion object {
        val locks = ConcurrentHashMap<String, Mutex>()
        const val PERCENT_BASE = 100
        const val EXHAUSTED = 0
        const val REFRESH = 31
        const val FORECAST = 32
        const val RECOVERY_PENDING = 33
        const val RECOVERY_EMITTED = 34
        const val MANUAL_RECOVERY = 35
    }
}
