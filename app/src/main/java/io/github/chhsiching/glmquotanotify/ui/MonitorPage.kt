package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.plan.PlanReason
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.forecast.RateSource
import io.github.chhsiching.glmquotanotify.forecast.RecentActivity
import io.github.chhsiching.glmquotanotify.forecast.exhaustionAt
import io.github.chhsiching.glmquotanotify.forecast.remainingAt
import io.github.chhsiching.glmquotanotify.ui.theme.GqnShapes
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

/**
 * The monitor page of ticket #4 as the prototype's ZCode design draws it at
 * `state=normal` and `state=badkey`: the head with the state word, the plan
 * pill, the statistics and the settings, the line of the last refresh; a
 * tile per allowance with the percentage left, the reset time and the meter;
 * the pace line, the daily usage row and the Peak Hours row. The reset
 * buttons and the Automatic Reset rule row follow the current account.
 * Without an account the page is the empty state with its one action.
 */
@Composable
fun MonitorPage(model: AppModel, onOpenSelfCheck: () -> Unit = {}) {
    if (!model.hasAccount) {
        EmptyMonitor(model)
        return
    }
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 0.dp)
            .padding(bottom = (24 * spacing).dp),
    ) {
        AccountTopBar(model)
        if (model.backgroundRestricted) DegradedBanner(model::openSettingsPage)
        else if (model.nightInterruption != null) NightBanner(model.nightInterruption!!, onOpenSelfCheck)
        else if (model.refused != null) RefusalBanner(model.refused!!, model::openSettingsPage)
        else if (model.stale) StaleBanner(model)
        else {
            ResetFailureBanner(model)
            ResetReadFailureBanner(model)
        }
        MonitorHead(model)
        model.allowances?.let { data -> AllowanceTiles(data, model) }
        PaceLine(model)
        ResetPlanRow(model)
        val preferred = expiringReset(model)?.kind ?: when {
            model.stateWord == "每周额度已用完" -> ResetKind.WEEK
            model.stateWord == "5 小时额度已用完" -> ResetKind.FIVE_HOUR
            model.stateWord == "每周余量紧张" && lowLevel(model.allowances?.weekly) == 1 -> ResetKind.WEEK
            model.stateWord == "5 小时余量紧张" && lowLevel(model.allowances?.fiveHour) == 1 -> ResetKind.FIVE_HOUR
            model.stateWord == "重置前将用完" -> if (model.weekIsCause()) ResetKind.WEEK else ResetKind.FIVE_HOUR
            else -> null
        }
        ResetActions(model, preferred)
        if (model.allowances != null) AllowanceCurve(model, model.stateWord == "未开始计时" || model.stateWord == "每周额度已用完" || model.weekIsCause())
        model.dailyUsage?.let { TodayUsageRow(it, model::openTodayStatisticsPage) }
        OtherAccounts(model)
        PeakRow(model)
    }
}

/** The plan is information, never a navigation control. */
@Composable
private fun ResetPlanRow(model: AppModel) {
    if (model.stale || model.resetInFlight || model.resetAwaitingRefresh || !model.resetObservation.trusted) return
    val plan = model.resetPlan ?: return
    val data = model.allowances ?: return
    val rate = model.forecast?.burnRate?.creditsPerHour ?: return
    val now = model.serverNow
    fun pending(allowance: Allowance?): Boolean {
        val left = allowance?.let(Format::remaining) ?: return false
        if (left <= 0) return true
        val refresh = allowance.resetTime ?: return false
        return exhaustionAt(left, rate, now, refresh) != null
    }
    val weeklyLimited = model.weekIsCause() ||
        ((data.weekly?.let(Format::remaining) ?: Double.POSITIVE_INFINITY) <
            (data.fiveHour?.usage ?: 0.0) - (data.fiveHour?.let(Format::remaining) ?: 0.0))
    if (!pending(data.fiveHour) && !(weeklyLimited && pending(data.weekly))) return
    val sentence = planLine(model, plan) ?: return
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = (44 * spacing).dp)
        .clip(RoundedCornerShape(8.dp)).background(GqnTheme.colors.fill)
        .padding(horizontal = 12.dp, vertical = (6 * spacing).dp), contentAlignment = Alignment.CenterStart) {
        Text(sentence, style = GqnTheme.type.bodyRelaxed, color = GqnTheme.colors.textPrimary)
    }
}

@Composable
private fun PaceLine(model: AppModel) {
    val completion = model.lastAutomaticReset
    val age = completion?.let { java.time.Duration.between(it.at, model.serverNow) }
    if (completion != null && age != null && !age.isNegative && age < java.time.Duration.ofMinutes(10)) {
        val seconds = age.seconds
        val elapsed = when {
            seconds < 5 -> "刚才"
            seconds < 60 -> "$seconds 秒前"
            else -> "${seconds / 60} 分钟前"
        }
        val kind = if (completion.kind == ResetKind.FIVE_HOUR) " 5 小时额度" else "每周额度"
        Text("${elapsed}已自动重置$kind", style = GqnTheme.type.bodyRelaxed,
            color = GqnTheme.colors.textSecondary, modifier = Modifier.padding(top = 12.dp))
        return
    }
    if (model.stale || model.refused != null || model.stateWord == "正在确认额度" ||
        model.stateWord == "未开始计时" || model.stateWord.startsWith("正在重置") || model.stateWord.endsWith("额度已用完")) return
    val expiring = expiringReset(model)
    if (model.stateWord == "余量充足" && expiring != null) {
        Text(
            "重置额度 ${resetCountdown(java.time.Duration.between(model.serverNow, expiring.expiresAt))}后过期，可恢复 ${Format.num(model.resetGain(expiring.kind))} 积分",
            style = GqnTheme.type.bodyRelaxed,
            color = GqnTheme.colors.warningText,
            modifier = Modifier.padding(top = 12.dp),
        )
        return
    }
    val forecast = model.forecast ?: return
    if (forecast.recentActivity == RecentActivity.NO_REQUESTS) {
        Text(
            "近 30 分钟无请求",
            style = GqnTheme.type.bodyRelaxed,
            color = GqnTheme.colors.textSecondary,
            modifier = Modifier.padding(top = 12.dp),
        )
        return
    }
    val rate = forecast.burnRate ?: return
    val basis = if (rate.source == RateSource.HISTORY) "按近期速度" else "按当前速度"
    val weekly = model.weekIsCause() && (model.stateWord == "每周余量紧张" || model.stateWord == "重置前将用完")
    val allowance = (if (weekly) model.allowances?.weekly else model.allowances?.fiveHour) ?: return
    val cap = allowance.usage ?: return
    val reset = allowance.resetTime ?: return
    val remaining = Format.remaining(allowance) ?: return
    val now = model.serverNow
    if (cap <= 0 || reset <= now) return
    val at = exhaustionAt(remaining, rate.creditsPerHour, now, reset)
    val sentence = if (at == null || at >= reset) {
        val left = remainingAt(remaining, rate.creditsPerHour, now, reset)
        "$basis，重置时剩 ${Math.round(left / cap * 100)}%"
    } else {
        "$basis，预计 ${Format.whenText(at, now)} 用完" +
            if (weekly) "" else "，比重置早 ${Format.dur(java.time.Duration.between(at, reset))}"
    }
    Text(
        sentence,
        style = GqnTheme.type.bodyRelaxed,
        color = if (model.stateWord == "重置前将用完") GqnTheme.colors.warningText else GqnTheme.colors.textSecondary,
        modifier = Modifier.padding(top = 12.dp),
    )
}

/** The state word of the head: 余量充足 when the poll answered, 无法获取额度
 *  when the key is refused (the other state words are ticket #6's). */
private val AppModel.stateWord: String
    get() = when {
        refused != null -> "无法获取额度"
        stale -> "数据已过期"
        resetPlan?.reason == PlanReason.BLOCK_END_UNKNOWN -> "正在确认额度"
        resetObservation.attempt?.phase == ResetPhase.IN_FLIGHT -> "正在确认额度"
        resetObservation.attempt?.phase == ResetPhase.ACCEPTED ->
            if (resetObservation.attempt?.request?.resetType == ResetKind.FIVE_HOUR.name) "正在重置 5 小时额度…" else "正在重置每周额度…"
        listOfNotNull(allowances?.fiveHour, allowances?.weekly).any { waitingForRefresh(it, serverNow, refreshedAt) } -> "正在确认额度"
        allowances?.weekly?.let { Format.remaining(it)?.let { left -> left <= 0 } } == true -> "每周额度已用完"
        allowances?.fiveHour?.let { Format.remaining(it)?.let { left -> left <= 0 } } == true -> "5 小时额度已用完"
        allowances?.fiveHour != null && allowances?.fiveHour?.resetTime == null -> "未开始计时"
        lowLevel(allowances?.weekly) < 3 && weekIsCause() -> "每周余量紧张"
        lowLevel(allowances?.fiveHour) < 3 -> "5 小时余量紧张"
        lowLevel(allowances?.weekly) < 3 -> "每周余量紧张"
        hasPaceWarning() -> "重置前将用完"
        allowances != null -> "余量充足"
        else -> ""
    }

private fun waitingForRefresh(allowance: Allowance, now: java.time.Instant, fetchedAt: java.time.Instant?): Boolean {
    val reset = allowance.resetTime ?: return false
    return fetchedAt != null && now >= reset && fetchedAt < reset
}

private fun lowFraction(allowance: Allowance): Double? {
    val cap = allowance.usage
    val left = Format.remaining(allowance)
    if (cap != null && cap > 0 && left != null) return left / cap
    return allowance.percentageUsed?.let { (100.0 - it) / 100.0 }
}

private fun AppModel.weekIsCause(): Boolean {
    val data = allowances ?: return false
    val windowLevel = lowLevel(data.fiveHour)
    val weeklyLevel = lowLevel(data.weekly)
    if (weeklyLevel != windowLevel) return weeklyLevel < windowLevel
    if ((forecast?.burnRate?.creditsPerHour ?: 0.0) <= 0) return false
    val windowLeft = data.fiveHour?.let(Format::remaining) ?: return data.weekly != null
    val weeklyLeft = data.weekly?.let(Format::remaining) ?: return false
    return weeklyLeft < windowLeft
}

private fun AppModel.paceEnd(allowance: Allowance?, weekly: Boolean): java.time.Instant? {
    val rate = forecast?.burnRate?.creditsPerHour ?: return null
    val reset = allowance?.resetTime ?: return null
    val left = Format.remaining(allowance) ?: return null
    val now = serverNow
    if (reset <= now || left <= 0) return null
    val at = exhaustionAt(left, rate, now, reset) ?: return null
    val untilReset = java.time.Duration.between(now, reset).toMillis().toDouble()
    val cutoff = if (weekly) minOf(untilReset * 0.8, 5 * 3600_000.0) else untilReset * 0.8
    return at.takeIf { java.time.Duration.between(now, it).toMillis() < cutoff }
}

private fun AppModel.hasPaceWarning(): Boolean =
    paceEnd(allowances?.fiveHour, false) != null || paceEnd(allowances?.weekly, true) != null

private fun lowLevel(allowance: Allowance?): Int = when {
    allowance?.let(::lowFraction) == null -> 3
    lowFraction(allowance)!! <= 0.15 -> 1
    lowFraction(allowance)!! <= 0.30 -> 2
    else -> 3
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorHead(model: AppModel) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    val firstExpiry = model.resetsInHand.firstOrNull()?.expiresAt
    val longPill = firstExpiry != null && java.time.Duration.between(model.serverNow, firstExpiry) < java.time.Duration.ofDays(1)
    val stackActions = textScale >= 1.4f || longPill
    val level = if (model.stateWord == "每周余量紧张") {
        model.allowances?.weekly?.let(::lowFraction)
    } else model.allowances?.fiveHour?.let(::lowFraction)
    val stateColor = when {
        model.stateWord.endsWith("额度已用完") -> colors.dangerText
        model.stateWord == "重置前将用完" -> colors.warningText
        model.stateWord.endsWith("余量紧张") && level != null && level <= 0.15 -> colors.dangerText
        model.stateWord.endsWith("余量紧张") -> colors.warningText
        else -> colors.textPrimary
    }
    Column(
        Modifier.fillMaxWidth().padding(top = (6 + 10 * spacing).dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (stackActions) {
            HeadIdentity(model, Modifier.fillMaxWidth(), stateColor)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically) {
                GhostIcon(GqnIcons.Chart, "用量统计", onClick = model::openStatisticsPage)
                GhostIcon(GqnIcons.Settings, "设置", onClick = model::openSettingsPage)
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HeadIdentity(model, Modifier.weight(1f), stateColor)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GhostIcon(GqnIcons.Chart, "用量统计", onClick = model::openStatisticsPage)
                    GhostIcon(GqnIcons.Settings, "设置", onClick = model::openSettingsPage)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            model.refreshedAt?.let { fetchedAt ->
                Text(Format.hms(fetchedAt) + " 更新", style = type.body, color = colors.textSecondary)
            }
            Box(Modifier.padding(start = 4.dp)) { RefreshButton(onClick = model::refresh) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeadIdentity(model: AppModel, modifier: Modifier, stateColor: androidx.compose.ui.graphics.Color) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        Text(model.stateWord, style = GqnTheme.type.heading, color = stateColor)
        model.allowances?.tier?.let { PlanPill(it) }
        ResetGiftPill(model)
    }
}

/** The plan as a pill: the tier's name from the quota payload, never the account's name. */
@Composable
private fun PlanPill(tier: PlanTier) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val text = when (tier) {
        PlanTier.LITE -> "Lite"
        PlanTier.PRO -> "Pro"
        PlanTier.MAX -> "Max"
    }
    Box(
        Modifier
            .heightIn(min = (20 * textScale).dp)
            .clip(GqnShapes.pill)
            .background(colors.fill)
            .padding(horizontal = 8.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = type.micro.copy(fontWeight = FontWeight(500)), color = colors.textSecondary)
    }
}

/** The two icons beside the state word: a 24 dp ghost button with a 16 dp glyph. */
@Composable
internal fun GhostIcon(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val textScale = LocalDensity.current.fontScale
    Box(
        Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) colors.textPrimary else colors.textTertiary,
            modifier = Modifier.size((16 * textScale).dp),
        )
    }
}

/** The refresh action: the 32 dp icon button beside the time of the last refresh. */
@Composable
private fun RefreshButton(onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val textScale = LocalDensity.current.fontScale
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "刷新额度" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = GqnIcons.Refresh,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size((16 * textScale).dp),
        )
    }
}

/** A background restriction is an attempted cadence, not a delivery guarantee. */
@Composable
private fun DegradedBanner(onSettings: () -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fill).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(GqnIcons.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size((16 * textScale).dp))
        Column(Modifier.weight(1f)) {
            Text("后台监控已降级", style = type.bodyRelaxed.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
            Text("后台每 15 分钟尝试更新", style = type.bodyRelaxed, color = colors.textSecondary)
            if (textScale >= 1.5f) {
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.CenterEnd) {
                    SmallButton("打开设置", onSettings)
                }
            }
        }
        if (textScale < 1.5f) SmallButton("打开设置", onSettings)
    }
}

/** A completed night with a confirmed interruption, shown once. */
@Composable
private fun NightBanner(longest: java.time.Duration, onSelfCheck: () -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fill).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(GqnIcons.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size((16 * textScale).dp))
        Column(Modifier.weight(1f)) {
            Text("昨夜监控中断", style = type.bodyRelaxed.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
            Text("最长 ${Format.dur(longest)}，提醒延迟", style = type.bodyRelaxed, color = colors.textSecondary)
            if (textScale >= 1.5f) {
                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.CenterEnd) {
                    SmallButton("查看自检", onSelfCheck)
                }
            }
        }
        if (textScale < 1.5f) SmallButton("查看自检", onSelfCheck)
    }
}
/** The stale-data notice and its retry action, as drawn by the prototype. */
@Composable
private fun StaleBanner(model: AppModel) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val age = model.refreshedAt?.let { java.time.Duration.between(it, model.serverNow).seconds.coerceAtLeast(0) }
    val message = when {
        model.lastError is io.github.chhsiching.glmquotanotify.api.GlmError.Network -> "网络连接失败"
        age != null -> {
            val ageText = if (age >= 3600) "${age / 3600} 小时前" else "${age / 60} 分钟前"
            "最近一次更新在 $ageText"
        }
        else -> null
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fill).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(GqnIcons.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size((16 * textScale).dp))
        Column(Modifier.weight(1f)) {
            Text("无法更新额度", style = type.bodyRelaxed.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
            message?.let { Text(it, style = type.bodyRelaxed, color = colors.textSecondary) }
        }
        SmallButton("重试", onClick = model::refresh)
    }
}
/** The banner of a refused key: the sign red, the title, the server's sentence, the way to Settings. */
@Composable
private fun RefusalBanner(message: String, onSettings: () -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.fill)
            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = GqnIcons.Info,
            contentDescription = null,
            tint = colors.danger,
            modifier = Modifier.size((16 * textScale).dp),
        )
        Column(Modifier.weight(1f)) {
            Text("Key 已失效", style = type.bodyRelaxed.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
            Text(message, style = type.bodyRelaxed, color = colors.textSecondary)
        }
        SmallButton("打开设置", onSettings)
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(
        Modifier
            .heightIn(min = (28 * spacing).dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.buttonSecondary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = type.bodyRelaxed, color = colors.textPrimary)
    }
}

/** The tiles: one per allowance, gap 12, 16 under the head. */
@Composable
private fun AllowanceTiles(data: Allowances, model: AppModel) {
    val now = model.serverNow
    val fetchedAt = model.refreshedAt
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        data.fiveHour?.let { window ->
            val left = Format.remaining(window)
            val weeklyLeft = data.weekly?.let(Format::remaining)
            val fact = when {
                weeklyLeft != null && weeklyLeft <= 0 -> "受每周额度限制\n当前不可用"
                weeklyLeft != null && left != null && weeklyLeft < left -> "受每周额度限制\n最多可用 ${Format.num(weeklyLeft)} 积分"
                else -> null
            }
            AllowanceTile(title = "5 小时剩余", allowance = window, weekly = false, fact = fact, now = now, waiting = waitingForRefresh(window, now, fetchedAt))
        }
        data.weekly?.let { weekly ->
            AllowanceTile(title = "每周剩余", allowance = weekly, weekly = true, fact = weeklyFact(data, model), now = now, waiting = waitingForRefresh(weekly, now, fetchedAt))
        }
    }
}

/**
 * The week's left-over whole Five-Hour Windows, when the week still covers
 * one: `还可用 2 个 5 小时窗口`, otherwise `不足 1 个 5 小时窗口`.
 */
private fun weeklyFact(data: Allowances, model: AppModel): String? {
    val weeklyLeft = data.weekly?.let(Format::remaining) ?: return null
    if (weeklyLeft <= 0) return null
    val state = model.stateWord
    if (!model.stale && model.refused == null && state != "正在确认额度" &&
        !state.endsWith("额度已用完") && state != "未开始计时" &&
        model.forecast?.let { it.recentActivity != RecentActivity.NO_REQUESTS && it.burnRate != null } == true) {
        val end = model.paceEnd(data.weekly, true)
        if (end != null) {
            if (model.weekIsCause() && (state == "每周余量紧张" || state == "重置前将用完")) return null
            return Format.whenText(end, model.serverNow) + " 用完"
        }
    }
    val windowCap = data.fiveHour?.usage ?: return null
    if (windowCap <= 0) return null
    val windows = Math.floor(weeklyLeft / windowCap + 1e-9).toInt()
    return if (windows >= 1) "还可用 $windows 个 5 小时窗口" else "不足 1 个 5 小时窗口"
}

@Composable
private fun AllowanceTile(title: String, allowance: Allowance, weekly: Boolean, fact: String?, now: java.time.Instant, waiting: Boolean) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    val cap = allowance.usage
    val share = lowFraction(allowance)
    val fraction = share?.toFloat()?.coerceIn(0f, 1f) ?: 0f
    val low = share != null && share <= 0.30
    val critical = share != null && share <= 0.15
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.fillTile)
            .padding(horizontal = 16.dp, vertical = (16 * spacing).dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = (20 * spacing).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = type.bodyRelaxed,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (cap != null) {
                Text(
                    Format.num(cap) + " 积分",
                    style = type.micro.copy(fontWeight = FontWeight(400)),
                    color = colors.textSecondary,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                Format.percentLeft(allowance),
                style = type.figure,
                color = if (critical) colors.dangerText else if (low) colors.warningText else colors.textPrimary,
                modifier = Modifier.alignByBaseline(),
            )
            TileTime(allowance, weekly, now, waiting)?.let {
                Text(
                    it,
                    style = type.bodyRelaxed,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .height(8.dp)
                .clip(GqnShapes.pill)
                .background(colors.page),
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(GqnShapes.pill)
                        .background(if (critical) colors.danger else if (low) colors.warning else if (weekly) colors.series2 else colors.series1),
                )
            }
        }
        if (fact != null) {
            Text(
                fact,
                style = type.bodyRelaxed,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** The day's credits, tokens and calls open the statistics for today. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayUsageRow(usage: DailyUsage, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(12.dp))
        .background(colors.fill).clickable(role = Role.Button, onClick = onClick)
        .semantics { contentDescription = "今日用量，打开用量统计" }
        .padding(horizontal = 16.dp, vertical = (12 * spacing).dp)) {
        Text("今日用量", style = type.body, color = colors.textSecondary)
        val credits = number(usage.today?.summary?.totalCredits?.value) + " 积分"
        val tokens = compact(usage.todayModels?.totalTokensUsage) + " Token"
        val calls = number(usage.todayModels?.totalModelCallCount) + " 次调用"
        if (LocalDensity.current.fontScale < 1.4f) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(credits, modifier = Modifier.weight(1f), style = type.body, color = colors.textPrimary)
                Text(tokens, modifier = Modifier.weight(1f), style = type.body, color = colors.textPrimary)
                Text(calls, modifier = Modifier.weight(1f), style = type.body, color = colors.textPrimary)
                Icon(GqnIcons.Chevron, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        } else if (LocalDensity.current.fontScale >= 1.8f) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(credits, style = type.body, color = colors.textPrimary)
                Text(tokens, style = type.body, color = colors.textPrimary)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(calls, modifier = Modifier.weight(1f), style = type.body, color = colors.textPrimary)
                    Icon(GqnIcons.Chevron, contentDescription = null, tint = colors.textSecondary,
                        modifier = Modifier.size((16 * LocalDensity.current.fontScale).dp))
                }
            }
        } else {
            FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(credits, style = type.body, color = colors.textPrimary)
                Text(tokens, style = type.body, color = colors.textPrimary)
                Text(calls, style = type.body, color = colors.textPrimary)
                Icon(GqnIcons.Chevron, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** The moment the allowance refreshes; an idle window has none and says how it starts instead. */
private fun TileTime(allowance: Allowance, weekly: Boolean, now: java.time.Instant, waiting: Boolean): String? = when {
    waiting -> "正在更新额度"
    allowance.resetTime != null -> Format.whenText(allowance.resetTime, now) + " 重置"
    !weekly -> "首次请求后开始计时"
    else -> null
}

/** Peak Hours is a fact; the Automatic Reset rule opens its settings section. */
@Composable
private fun PeakRow(model: AppModel) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val (key, value) = Format.peakRow(model.serverNow)
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(12.dp)).background(colors.fill)) {
        val fact = Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = (44 * spacing).dp)
        if (scale >= 1.6f) {
            Column(fact.padding(vertical = 8.dp)) {
                Text(key, style = type.body, color = colors.textSecondary)
                Text(value, style = type.body, color = colors.textPrimary, textAlign = TextAlign.Right,
                    modifier = Modifier.fillMaxWidth(.9f).align(Alignment.End))
            }
        } else {
            Row(fact, verticalAlignment = Alignment.CenterVertically) {
                Text(key, style = type.body, color = colors.textSecondary)
                Text(value, style = type.body, color = colors.textPrimary, textAlign = TextAlign.Right, modifier = Modifier.weight(1f))
            }
        }
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button) {
            model.openSettingsPage()
            model.selectSettingsSection(SettingsSection.RESETS)
        }.padding(horizontal = 12.dp).drawBehind {
            drawLine(colors.rowRule, androidx.compose.ui.geometry.Offset.Zero,
                androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx())
        }.heightIn(min = (44 * spacing).dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("自动重置", style = type.body, color = colors.textSecondary, modifier = Modifier.weight(1f))
            val rule = if (!model.automaticResetEnabled) "关闭" else model.resetPlan?.let { planTitle(model, it) } ?: "不使用重置额度"
            Text(rule, style = type.body, color = colors.textPrimary, textAlign = TextAlign.Right)
            Icon(GqnIcons.Chevron, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size((16 * scale).dp))
        }
    }
}
/** The monitor without an account: the quiet head, then the dashed empty frame and its one action. */
@Composable
private fun EmptyMonitor(model: AppModel) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = (44 * spacing).dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "监控",
                style = type.body.copy(fontWeight = FontWeight(500)),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            GhostIcon(GqnIcons.Chart, "用量统计", enabled = false) { /* nothing to count without an account */ }
            GhostIcon(GqnIcons.Settings, "设置", onClick = model::openSettingsPage)
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = (24 * spacing).dp),
        ) {
            val stroke = 1.dp
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
                    .drawBehind {
                        drawRoundRect(
                            color = colors.line,
                            cornerRadius = CornerRadius(12.dp.toPx()),
                            style = Stroke(
                                width = stroke.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                            ),
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = (40 * spacing).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("暂无账号", style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
                Text(
                    "添加账号后开始监控额度",
                    style = type.bodyRelaxed,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                PrimaryButton(
                    "添加账号",
                    onClick = model::openAccountPage,
                    modifier = Modifier.padding(top = (20 * spacing).dp),
                    minWidth = 160.dp,
                )
            }
        }
    }
}
