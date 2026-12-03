package io.github.chhsiching.glmquotanotify.ui

import io.github.chhsiching.glmquotanotify.plan.PlanAction
import io.github.chhsiching.glmquotanotify.plan.PlanTrigger
import io.github.chhsiching.glmquotanotify.plan.ResetPlan
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.reset.remainingCredits
import java.time.Duration
import java.time.Instant

private fun instant(ms: Double) = Instant.ofEpochMilli(ms.toLong())
private fun duration(ms: Double) = Format.dur(Duration.ofMillis(ms.coerceAtLeast(0.0).toLong()))

internal fun planTitle(model: AppModel, plan: ResetPlan): String {
    val at = plan.at?.let(::instant) ?: return "不使用重置额度"
    val now = model.serverNow
    val target = if (plan.kind == ResetKind.WEEK) "本周额度" else ""
    return when (plan.trigger) {
        PlanTrigger.NOW -> "现在重置$target"
        PlanTrigger.BEFORE_EXPIRY -> Format.hm(at) + if (target.isEmpty()) " 过期前使用" else " 过期前使用本周重置额度"
        PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION -> {
            val refresh = (if (plan.kind == ResetKind.WEEK) model.allowances?.weekly else model.allowances?.fiveHour)?.resetTime
            if (refresh != null) "等到 ${Format.whenText(refresh, now)} 刷新，用完后重置$target"
            else "${Format.whenText(at, now)} 用完后重置$target"
        }
        PlanTrigger.AT_TIME -> "等到 ${Format.whenText(at, now)} 再重置$target"
        PlanTrigger.AT_EXHAUSTION -> "${Format.whenText(at, now)} 用完后重置$target"
        null -> "不使用重置额度"
    }
}

internal fun planLine(model: AppModel, plan: ResetPlan): String? {
    val figures = plan.figures ?: return null
    val now = model.serverNow
    if (plan.action == PlanAction.USE_NOW) return "${planTitle(model, plan)}，连续可用 ${duration(figures.firstRun)}"
    if (plan.action == PlanAction.USE_LATER) {
        val available = figures.availableAt ?: return null
        val wait = if (available <= now.toEpochMilli()) "立即可用" else "${duration(available - now.toEpochMilli())}后可用"
        return "${planTitle(model, plan)}。$wait，连续可用 ${duration(figures.firstRun)}"
    }
    if (plan.action != PlanAction.KEEP) return null
    val data = model.allowances ?: return null
    if (plan.kind == ResetKind.FIVE_HOUR && data.fiveHour?.resetTime == null && (data.fiveHour?.remainingCredits() ?: 0.0) > 0) return "窗口未开始计时，不需要重置"
    if (plan.kind == ResetKind.WEEK) {
        val refresh = data.weekly?.resetTime ?: return null
        val prefix = if ((data.weekly?.remainingCredits() ?: 0.0) <= 0) "本周额度已用完，等到 " else "本周额度用完后等到 "
        return prefix + Format.whenText(refresh, now) + " 刷新，不使用重置额度"
    }
    val refresh = data.fiveHour?.resetTime ?: return null
    return if ((data.fiveHour?.remainingCredits() ?: 0.0) <= 0)
        "等到 ${Format.whenText(refresh, now)} 刷新，${duration(refresh.toEpochMilli().toDouble() - now.toEpochMilli())}后可用，不使用重置额度"
    else "用完剩余额度后等 ${Format.whenText(refresh, now)} 刷新，不使用重置额度"
}

internal fun confirmationPlanNote(model: AppModel, kind: ResetKind): Pair<String, Boolean>? {
    val plan = model.resetPlanFor(kind) ?: return null
    val figures = plan.figures ?: return null
    if (plan.action == PlanAction.USE_NOW) return "${planTitle(model, plan)}，连续可用 ${duration(figures.firstRun)}" to false
    if (plan.action == PlanAction.USE_LATER) {
        val extra = plan.alternative?.firstRun?.let { figures.firstRun - it } ?: 0.0
        val more = if (extra > 0) "，多 ${duration(extra)}" else ""
        return "${planTitle(model, plan)}，连续可用 ${duration(figures.firstRun)}$more" to true
    }
    if (plan.action != PlanAction.KEEP) return null
    val data = model.allowances ?: return null
    val remaining = (if (kind == ResetKind.FIVE_HOUR) data.fiveHour else data.weekly)?.remainingCredits() ?: return null
    val refresh = (if (kind == ResetKind.FIVE_HOUR) data.fiveHour else data.weekly)?.resetTime
    if (refresh != null) {
        val cost = if (kind == ResetKind.FIVE_HOUR && remaining > 0) "当前还剩 ${Format.num(remaining)} 积分，重置会丢掉。" else ""
        val wait = if (remaining <= 0) "${Format.whenText(refresh, model.serverNow)} 刷新后可用"
            else "等 ${Format.whenText(refresh, model.serverNow)} 刷新"
        return "$cost$wait，不使用重置额度" to true
    }
    return "现在重置会丢掉 ${Format.num(remaining)} 积分" to true
}
