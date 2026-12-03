package io.github.chhsiching.glmquotanotify.notify

import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.forecast.BurnRate
import io.github.chhsiching.glmquotanotify.forecast.RateSource
import io.github.chhsiching.glmquotanotify.forecast.RecentActivity
import io.github.chhsiching.glmquotanotify.forecast.estimateForecast
import io.github.chhsiching.glmquotanotify.forecast.exhaustionAt
import io.github.chhsiching.glmquotanotify.forecast.remainingAt
import io.github.chhsiching.glmquotanotify.poller.Sample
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

/** The last observation and sent tiers for one account and allowance. */
data class AlertProgress(val resetTime: Instant?, val share: Double, val sent: Set<Int>)

/** Decides alerts from successful Samples and remembers each tier across restarts. */
class AllowanceAlerts(private val store: Store, private val notifier: Notifier) {
    suspend fun accept(account: Account, sample: Sample) = lock(account).withLock {
        acceptLocked(account, sample)
    }

    /** Coalesces a manual success with the same allowance's recovery transition. */
    suspend fun markManualReset(account: Account, label: String, wasExhausted: Boolean): Boolean = lock(account).withLock {
        val previous = store.alertProgress(account, label) ?: return@withLock false
        if (previous.share <= 0) {
            store.saveAlertProgress(account, label, previous.copy(sent = previous.sent + MANUAL_RECOVERY))
            false
        } else if (wasExhausted && RECOVERY_EMITTED in previous.sent) {
            true
        } else {
            if (wasExhausted && RECOVERY_PENDING in previous.sent) {
                store.saveAlertProgress(account, label, previous.copy(sent = previous.sent - RECOVERY_PENDING + RECOVERY_EMITTED))
            }
            false
        }
    }

    private fun lock(account: Account): Mutex = locks.computeIfAbsent(accountId(account)) { Mutex() }

    private suspend fun acceptLocked(account: Account, sample: Sample) {
        val allowances = sample.allowances ?: return
        val prefix = if (store.accounts().size > 1) "${account.name} " else ""
        val history = store.history(account, sample.fetchedAt.minusSeconds(7 * 24 * 3600 + 1800)).first()
        val forecast = estimateForecast(history, sample.fetchedAt)
        check(account, "5 小时额度", allowances.fiveHour, prefix, sample.fetchedAt, forecast.burnRate,
            forecastEndEnabled = forecast.recentActivity != RecentActivity.NO_REQUESTS)
        check(account, "每周额度", allowances.weekly, prefix, sample.fetchedAt, forecast.burnRate, forecastEndEnabled = true)
    }

    private suspend fun check(
        account: Account, label: String, allowance: Allowance?, prefix: String,
        now: Instant, rate: BurnRate?, forecastEndEnabled: Boolean,
    ) {
        allowance ?: return
        val remaining = Format.remaining(allowance)
        val cap = allowance.usage?.takeIf { it > 0 }
        val share = if (remaining != null && cap != null) remaining / cap
            else allowance.percentageUsed?.let { (100 - it) / 100 } ?: return
        val reset = allowance.resetTime
        val previous = store.alertProgress(account, label)
        val tiers = previous?.sent?.toMutableSet() ?: mutableSetOf()
        val wasExhausted = previous?.share?.let { it <= 0 } == true
        val manualRecovery = MANUAL_RECOVERY in tiers
        val newPeriod = previous != null && previous.resetTime != reset &&
            ((previous.resetTime != null && previous.resetTime <= now) || share > previous.share)
        if (newPeriod) tiers.clear()

        fun notification(channel: String, title: String, text: String) =
            GqnNotification(channel, title, text, accountId = accountId(account))
        suspend fun postOnce(tier: Int, notification: GqnNotification) {
            if (tier !in tiers && notifier.canPost(notification.channel)) {
                notifier.post(notification)
                tiers.add(tier)
            }
        }
        if (share <= 0) {
            val text = reset?.takeIf { it > now }
                ?.let { Format.dur(Duration.between(now, it), ceil = true) + "后重置" }.orEmpty()
            postOnce(EXHAUSTED, notification("alerts", "${prefix}${label}已用完", text))
            store.saveAlertProgress(account, label, AlertProgress(reset, share, tiers))
            return
        }
        if (wasExhausted) {
            tiers.clear()
            if (!manualRecovery) tiers.add(RECOVERY_PENDING)
        }
        if (RECOVERY_PENDING in tiers && notifier.canPost("alerts")) {
            notifier.post(notification("alerts", "${prefix}${label}已重置", "新额度已可用"))
            tiers.remove(RECOVERY_PENDING)
            tiers.add(RECOVERY_EMITTED)
        }
        if (remaining != null && reset != null && reset > now &&
            Duration.between(now, reset) <= Duration.ofMinutes(30)) {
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
                    if (label == "每周额度") "" else "，比重置早 ${Format.dur(Duration.between(end, reset))}"
            }
        }
        if (forecastEndEnabled && end != null && reset != null && end > now && end < reset &&
            Duration.between(now, end) <= Duration.ofMinutes(30)) {
            val lead = Format.dur(Duration.between(now, end), ceil = true)
            postOnce(FORECAST, notification("alerts", "${prefix}${label} ${lead}后用完", "比重置早 ${Format.dur(Duration.between(end, reset))}"))
        }
        if (share <= 0.30) {
            postOnce(LOW_30, notification("notices", "${prefix}${label}剩余 ${Format.percentLeft(allowance)}", pace))
        }
        if (share <= 0.15) {
            postOnce(LOW_15, notification("alerts", "${prefix}${label}剩余 ${Format.percentLeft(allowance)}", pace))
        }
        store.saveAlertProgress(account, label, AlertProgress(reset, share, tiers))
    }

    private companion object {
        val locks = ConcurrentHashMap<String, Mutex>()
        const val EXHAUSTED = 0
        const val LOW_15 = 15
        const val LOW_30 = 30
        const val REFRESH = 31
        const val FORECAST = 32
        const val RECOVERY_PENDING = 33
        const val RECOVERY_EMITTED = 34
        const val MANUAL_RECOVERY = 35
    }
}
