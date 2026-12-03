package io.github.chhsiching.glmquotanotify.notify

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.reset.AvailableReset
import io.github.chhsiching.glmquotanotify.reset.ResetKind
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

/** Delivers account- and record-scoped Reset events from successful list observations. */
internal class ResetAlerts(private val store: Store, private val notifier: Notifier) {
    suspend fun seeds(previous: ResetList?, current: ResetList, now: Instant): Map<String, AlertProgress> {
        val old = previous?.available(now)?.map { it.kind to it.record.recordId }?.toSet()
        val choice = store.alertSettings().resetExpiryAlert
        return current.available(now).associate { reset -> key(reset) to initialProgress(reset, old, choice) }
    }

    suspend fun observe(
        account: Account,
        previous: ResetList?,
        current: ResetList,
        now: Instant,
        allowances: Allowances?,
        activeUse: Boolean,
    ) = lock(account).withLock {
        val reading = store.resetListRead(account)
        if (reading == null || reading.reading || !reading.trusted || reading.list != current || store.wasRemoved(account)) return@withLock
        val settings = store.alertSettings()
        val old = previous?.available(now)?.map { it.kind to it.record.recordId }?.toSet()
        val accounts = store.accounts()
        val name = accounts.firstOrNull { it.key == account.key }?.name ?: account.name
        val attempt = store.resetAttempt(account)
        val allowed = store.monitoringMode() == MonitoringMode.RESIDENT && settings.allowsAlert(now) && notifier.canPost("alerts")
        for (reset in current.available(now)) {
            val key = key(reset)
            val stored = store.alertProgress(account, key)
            val sent = stored?.sent?.toMutableSet() ?: initialProgress(reset, old, settings.resetExpiryAlert).sent.toMutableSet()
            if (settings.resetExpiryAlert != ResetExpiryAlert.OBTAINED_AND_ONE_HOUR) sent.add(OBTAINED)
            val pendingUse = attempt?.phase in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED) &&
                attempt?.request?.resetType == reset.kind.name && attempt.request.recordId == reset.record.recordId
            if (allowed && !activeUse && !pendingUse) {
                if (settings.resetExpiryAlert == ResetExpiryAlert.OBTAINED_AND_ONE_HOUR && OBTAINED !in sent) {
                    val date = reset.expiresAt.atZone(DISPLAY_ZONE)
                    val prefix = if (accounts.size > 1) "$name " else ""
                    val text = "${prefix}${date.monthValue} 月 ${date.dayOfMonth} 日 ${Format.hm(reset.expiresAt)} 到期"
                    notifier.post(alert(account, reset, "获得 1 次重置额度", text))
                    sent.add(OBTAINED)
                }
                val lead = when (settings.resetExpiryAlert) {
                    ResetExpiryAlert.OBTAINED_AND_ONE_HOUR -> Duration.ofHours(1)
                    ResetExpiryAlert.FIFTEEN_MINUTES -> Duration.ofMinutes(15)
                    ResetExpiryAlert.OFF -> null
                }
                val remaining = Duration.between(now, reset.expiresAt)
                if (lead != null && remaining <= lead && EXPIRY !in sent) {
                    val kind = if (reset.kind == ResetKind.FIVE_HOUR) "5 小时额度重置" else "每周额度重置"
                    val asciiEnding = name.lastOrNull()?.let { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' } == true
                    val prefix = if (accounts.size > 1) name + (if (asciiEnding) " 的" else "的") else ""
                    val gain = allowances?.resetGain(reset.kind)?.let { "，可恢复 ${Format.num(it)} 积分" }.orEmpty()
                    notifier.post(alert(account, reset, "重置额度 ${Format.dur(remaining, ceil = true)}后过期", prefix + kind + gain))
                    sent.add(EXPIRY)
                }
            }
            if (stored == null || stored.sent != sent) {
                store.saveAlertProgress(account, key, AlertProgress(reset.expiresAt, 0.0, sent))
            }
        }
    }

    /** A successful use must not later be reported as an expiring unused Reset. */
    suspend fun used(account: Account, kind: ResetKind, recordId: Long, expiresAt: Instant? = null) = lock(account).withLock {
        val key = key(kind, recordId)
        val old = store.alertProgress(account, key)
        store.saveAlertProgress(account, key, AlertProgress(expiresAt ?: old?.resetTime, 0.0, old?.sent.orEmpty() + OBTAINED + EXPIRY))
    }

    private fun alert(account: Account, reset: AvailableReset, title: String, text: String) = GqnNotification(
        "alerts", title, text, actions = listOf(NotificationAction("使用", NotificationDestination.ResetConfirmation(reset))),
        accountId = accountId(account),
    )

    private fun initialProgress(reset: AvailableReset, old: Set<Pair<ResetKind, Long>>?, choice: ResetExpiryAlert): AlertProgress {
        val alreadyKnown = old == null || (reset.kind to reset.record.recordId) in old ||
            choice != ResetExpiryAlert.OBTAINED_AND_ONE_HOUR
        return AlertProgress(reset.expiresAt, 0.0, if (alreadyKnown) setOf(OBTAINED) else emptySet())
    }

    private fun key(reset: AvailableReset) = key(reset.kind, reset.record.recordId)
    private fun key(kind: ResetKind, recordId: Long) = "reset:${kind.name}:$recordId"
    private fun lock(account: Account) = locks.computeIfAbsent(accountId(account)) { Mutex() }

    private companion object {
        val locks = ConcurrentHashMap<String, Mutex>()
        const val OBTAINED = 1
        const val EXPIRY = 2
    }
}
