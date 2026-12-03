package io.github.chhsiching.glmquotanotify.plan

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.forecast.Forecast
import io.github.chhsiching.glmquotanotify.forecast.RecentActivity
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.ResetObservation
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.available
import io.github.chhsiching.glmquotanotify.reset.remainingCredits
import java.time.Instant

data class PlanView(val plan: ResetPlan, val scene: PlanScene? = null, val byKind: Map<ResetKind, ResetPlan> = emptyMap())

/** Builds the same trusted per-account scene for the monitor and Resident polling. */
fun assemblePlan(planner: Plan, now: Instant, data: Allowances?, forecast: Forecast?,
    observation: ResetObservation, stale: Boolean, present: Boolean,
    keys: MutableMap<ResetKind, PlanKey>): PlanView {
    fun notice(reason: PlanReason) = PlanView(ResetPlan(reason = reason))
    if (stale) return notice(PlanReason.DATA_STALE)
    if (observation.attempt?.phase in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED)) return notice(PlanReason.OUTCOME_UNKNOWN)
    if (listOfNotNull(data?.fiveHour, data?.weekly).any { it.resetTime?.let { at -> !at.isAfter(now) } == true })
        return notice(PlanReason.BLOCK_END_UNKNOWN)
    if (!observation.trusted) return notice(PlanReason.RESET_LIST_UNTRUSTED)
    val inHand = observation.list?.available(now).orEmpty()
    if (inHand.isEmpty()) return notice(PlanReason.NO_RESET)
    val window = data?.fiveHour ?: return notice(PlanReason.DATA_INCOMPLETE)
    val weekly = data.weekly ?: return notice(PlanReason.DATA_INCOMPLETE)
    val wc = window.usage
    val wk = weekly.usage
    val wleft = window.remainingCredits()
    val kleft = weekly.remainingCredits()
    val refresh = weekly.resetTime
    if (wc == null || wk == null || wleft == null || kleft == null || refresh == null ||
        !wc.isFinite() || !wk.isFinite() || !wleft.isFinite() || !kleft.isFinite() ||
        wc <= 0 || wk <= 0 || wleft < 0 || kleft < 0 || wleft > wc || kleft > wk)
        return notice(PlanReason.DATA_INCOMPLETE)
    if (wleft <= 0 && window.resetTime == null) return notice(PlanReason.BLOCK_END_UNKNOWN)
    val rate = forecast?.burnRate?.creditsPerHour
    if (rate == null || !rate.isFinite() || rate < 0) return notice(PlanReason.BURN_RATE_UNKNOWN)
    val scene = PlanScene(
        now = now.toEpochMilli().toDouble(), windowCapacity = wc, weeklyCapacity = wk,
        windowRemaining = wleft, weeklyRemaining = kleft,
        windowRefresh = window.resetTime?.toEpochMilli()?.toDouble(), weeklyRefresh = refresh.toEpochMilli().toDouble(),
        pace = rate, working = forecast.recentActivity == RecentActivity.ACTIVE || present,
        fresh = true, confirming = false,
        resets = inHand.map { PlanReset(it.kind, it.expiresAt.toEpochMilli().toDouble(), it.record.recordId.toString()) },
        tokensPerUnit = null,
    )
    val weekLimited = kleft < wc - wleft
    val primaryKind = when {
        weekLimited && inHand.any { it.kind == ResetKind.WEEK } -> ResetKind.WEEK
        inHand.any { it.kind == ResetKind.FIVE_HOUR } -> ResetKind.FIVE_HOUR
        inHand.any { it.kind == ResetKind.WEEK } -> ResetKind.WEEK
        else -> null
    }
    val primary = planner.planFor(scene, primaryKind?.let { keys[it] })
    val byKind = mutableMapOf<ResetKind, ResetPlan>()
    for (kind in inHand.map { it.kind }.distinct()) {
        val result = if (primary.kind == kind) primary else planner.planFor(
            scene.copy(resets = scene.resets.filter { it.kind == kind }), keys[kind],
        )
        byKind[kind] = result
        result.key?.let { keys[kind] = it }
    }
    return PlanView(primary, scene, byKind)
}
