package io.github.chhsiching.glmquotanotify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.reset.AvailableReset
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.plan.PlanReason
import io.github.chhsiching.glmquotanotify.plan.PlanAction
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.remainingCredits
import io.github.chhsiching.glmquotanotify.reset.forReset
import io.github.chhsiching.glmquotanotify.ui.theme.GqnShapes
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Duration
import java.time.Instant
import java.util.Locale

private fun monthDay(at: Instant): String = at.atZone(DISPLAY_ZONE).let { "${it.monthValue} 月 ${it.dayOfMonth} 日" }

internal fun resetCountdown(span: Duration): String {
    val seconds = span.seconds.coerceAtLeast(0)
    return if (seconds >= 3600) Format.dur(span, ceil = true)
    else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

@Composable
internal fun ResetGiftPill(model: AppModel) {
    val resets = model.resetsInHand
    if (resets.isEmpty() || resets.none { model.resetGain(it.kind) > 0 }) return
    val now = model.serverNow
    val first = resets.first()
    val left = Duration.between(now, first.expiresAt)
    val suffix = if (left < Duration.ofDays(1)) " ${resetCountdown(left)}后过期" else ""
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    Row(
        Modifier.heightIn(min = (24 * scale).dp).clip(GqnShapes.pill).background(colors.successWash)
            .padding(horizontal = 8.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(GqnIcons.Gift, contentDescription = null, tint = colors.successText, modifier = Modifier.size((13 * scale).dp))
        Text("${resets.size} 次重置额度$suffix", style = GqnTheme.type.label.copy(fontWeight = FontWeight(500)),
            color = colors.successText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun expiringReset(model: AppModel): AvailableReset? = model.resetsInHand.firstOrNull {
    model.resetGain(it.kind) > 0 && Duration.between(model.serverNow, it.expiresAt) < Duration.ofHours(1)
}

@Composable
internal fun ResetActions(model: AppModel, preferred: ResetKind?) {
    val kinds = model.resetsInHand.map { it.kind }.distinct().filter { model.resetGain(it) > 0 }
    val adopt = !model.automaticResetEnabled && model.resetPlan?.action == PlanAction.USE_LATER &&
        model.resetPlan?.at?.let { it > model.serverNow.toEpochMilli().toDouble() } == true
    if ((kinds.isEmpty() && !adopt) || model.stale || model.refused != null || model.resetInFlight || model.resetAwaitingRefresh ||
        model.resetPlan?.reason == PlanReason.BLOCK_END_UNKNOWN) return
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val textStyle = GqnTheme.type.bodyRelaxed
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        val twoFit = if (kinds.size == 2) {
            val widest = kinds.maxOf { kind ->
                textMeasurer.measure(resetActionLabel(kind), style = textStyle, softWrap = false, maxLines = 1).size.width
            }
            with(density) {
                // Reserve a comfortable width even for fonts with unusually narrow glyph metrics.
                val buttonWidth = maxOf(widest + 22.dp.roundToPx(), (144 * density.fontScale).dp.roundToPx())
                buttonWidth <= (maxWidth.roundToPx() - 8.dp.roundToPx()) / 2
            }
        } else false
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (twoFit) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kinds.forEach { ResetAction(model, it, preferred == it, Modifier.weight(1f)) }
                }
            } else {
                kinds.forEach { ResetAction(model, it, preferred == it, Modifier.fillMaxWidth()) }
            }
            if (adopt) AdoptResetAction(model, Modifier.fillMaxWidth())
        }
    }
}

private fun resetActionLabel(kind: ResetKind): String =
    if (kind == ResetKind.FIVE_HOUR) "重置 5 小时额度" else "重置本周额度"

@Composable
private fun AdoptResetAction(model: AppModel, modifier: Modifier) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(modifier.heightIn(min = (44 * spacing).dp).clip(RoundedCornerShape(8.dp))
        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
        .clickable(role = Role.Button, onClick = model::adoptAutomaticReset).padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        Text("开启自动重置", style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ResetAction(model: AppModel, kind: ResetKind, selected: Boolean, modifier: Modifier) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    val text = resetActionLabel(kind)
    Box(modifier.heightIn(min = (44 * spacing).dp).clip(RoundedCornerShape(8.dp))
        .background(if (selected) colors.primary else colors.fill)
        .clickable(role = Role.Button) { model.openResetConfirmation(kind) }
        .padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, style = GqnTheme.type.bodyRelaxed, color = if (selected) colors.onPrimary else colors.textPrimary, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun ResetFailureBanner(model: AppModel) {
    val failed = model.resetObservation.attempt?.takeIf { it.phase == ResetPhase.FAILED } ?: return
    val colors = GqnTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(colors.fill)
        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(GqnIcons.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text("重置失败", style = GqnTheme.type.bodyRelaxed.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
            failed.failure?.takeIf { it.isNotBlank() && it != "操作成功" && it != "envelope refused" }?.let {
                Text(it, style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
            }
        }
        SmallResetButton("重试", enabled = model.resetObservation.trusted, onClick = model::retryReset)
    }
}

@Composable
internal fun ResetReadFailureBanner(model: AppModel) {
    if (model.resetObservation.error == null) return
    val colors = GqnTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp)).background(colors.fill)
        .padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(GqnIcons.Info, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
        Column {
            Text("重置额度", style = GqnTheme.type.bodyRelaxed.copy(fontWeight = FontWeight(500)), color = colors.textPrimary)
            Text("无法更新额度", style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
        }
    }
}

@Composable
private fun SmallResetButton(text: String, enabled: Boolean = true, green: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(modifier.heightIn(min = (28 * spacing).dp).clip(RoundedCornerShape(6.dp))
        .background(if (green) colors.success else colors.buttonSecondary)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center) {
        Text(text, style = GqnTheme.type.bodyRelaxed, color = if (green) colors.onSuccess else colors.textPrimary)
    }
}

@Composable
private fun Overlay(onDismiss: () -> Unit, bottom: Boolean, content: @Composable () -> Unit) {
    BackHandler(onBack = onDismiss)
    val colors = GqnTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(colors.scrim).clickable(indication = null, interactionSource = interaction, onClick = onDismiss)) {
        Box(Modifier.align(if (bottom) Alignment.BottomCenter else Alignment.Center)
            .then(if (bottom) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }) {
            content()
        }
    }
}

@Composable
internal fun ResetTargetNoticeOverlay(model: AppModel) {
    val notice = model.resetTargetNotice ?: return
    val colors = GqnTheme.colors
    val heading = when (notice) {
        is ResetTargetNotice.Ordered -> "选中的重置额度"
        ResetTargetNotice.Changed -> "重置额度已变化"
        ResetTargetNotice.Unavailable -> "无法确认重置额度"
    }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    Overlay(model::dismissResetTargetNotice, bottom = false) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).clip(RoundedCornerShape(16.dp))
            .background(colors.sheet).border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(heading, Modifier.semantics { heading() }, style = GqnTheme.type.heading, color = colors.textPrimary)
            when (notice) {
                is ResetTargetNotice.Ordered -> {
                    val kind = if (notice.target.kind == ResetKind.FIVE_HOUR) "5 小时额度重置" else "每周额度重置"
                    Text("$kind，${monthDay(notice.target.expiresAt)} ${Format.hm(notice.target.expiresAt)} 过期",
                        Modifier.padding(top = 16.dp), style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
                    val explanation = if (notice.sameExpiry) "同类重置额度到期时间相同，先使用列表中优先的额度"
                    else "先使用更早到期的同类重置额度"
                    Text(explanation, Modifier.padding(top = 12.dp), style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary)
                }
                ResetTargetNotice.Changed -> Text("选中的重置额度已不可用", Modifier.padding(top = 16.dp),
                    style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
                ResetTargetNotice.Unavailable -> Text("暂时无法更新重置额度，稍后重试", Modifier.padding(top = 16.dp),
                    style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
            }
            if (LocalDensity.current.fontScale >= 1.4f) {
                Column(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ConfirmButton("关闭", green = false, modifier = Modifier.semantics { contentDescription = "关闭重置额度提示" }, onClick = model::dismissResetTargetNotice)
                    if (notice != ResetTargetNotice.Unavailable) ConfirmButton("查看重置额度", green = true, onClick = model::viewResetTargetList)
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    ConfirmButton("关闭", green = false, modifier = Modifier.semantics { contentDescription = "关闭重置额度提示" }, onClick = model::dismissResetTargetNotice)
                    if (notice != ResetTargetNotice.Unavailable) ConfirmButton("查看重置额度", green = true, onClick = model::viewResetTargetList)
                }
            }
        }
    }
}

/** The list is also a shared entry point for alert navigation. */
@Composable
internal fun ResetListOverlay(model: AppModel) {
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    Overlay(model::closeResetList, bottom = true) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight)
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(colors.sheet)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = (24 * spacing).dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).size(width = 36.dp, height = 4.dp)
                .clip(GqnShapes.pill).background(colors.handle))
            Row(Modifier.fillMaxWidth().padding(top = (12 * spacing).dp, bottom = (8 * spacing).dp), verticalAlignment = Alignment.CenterVertically) {
                Text("重置额度", Modifier.weight(1f), style = GqnTheme.type.heading.copy(fontWeight = FontWeight(600)), color = colors.textPrimary)
                Box(Modifier.size(32.dp).clickable(role = Role.Button, onClick = model::closeResetList)
                    .semantics { contentDescription = "关闭" }, contentAlignment = Alignment.Center) {
                    Icon(GqnIcons.Close, null, tint = colors.textSecondary, modifier = Modifier.size((20 * scale).dp))
                }
            }
            val records = model.resetsInHand
            val target = model.resetListTarget
            if (target != null && model.resetObservation.trusted && records.none(target::matches)) {
                Text("选中的重置额度已变化", Modifier.padding(vertical = 12.dp), style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
            }
            if (!model.resetObservation.trusted) {
                Text("无法更新重置额度，稍后重试", Modifier.padding(vertical = 12.dp), style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
            } else if (records.isEmpty()) {
                Text("暂无可用的重置额度", Modifier.padding(vertical = 12.dp), style = GqnTheme.type.bodyRelaxed, color = colors.textSecondary)
            } else records.forEachIndexed { index, item ->
                val firstOfKind = records.first { it.kind == item.kind } == item
                val priority = (index == 0 && records.size > 1) || (firstOfKind && records.count { it.kind == item.kind } > 1)
                ResetListRow(model, item, priority = priority, firstOfKind = firstOfKind,
                    Modifier.padding(horizontal = 4.dp).padding(top = if (index == 0) 0.dp else 8.dp))
            }
        }
    }
}

@Composable
private fun ResetListRow(model: AppModel, item: AvailableReset, priority: Boolean, firstOfKind: Boolean, modifier: Modifier) {
    val colors = GqnTheme.colors
    val gain = model.resetGain(item.kind)
    val weekly = item.kind == ResetKind.WEEK
    val title = if (weekly) "每周额度重置" else "5 小时额度重置"
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.fill).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (priority && LocalDensity.current.fontScale >= 1.4f) {
                Text(title, style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary)
                ResetPriority()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary)
                    if (priority) ResetPriority()
                }
            }
            if (model.resetListTarget?.matches(item) == true) {
                Text("选中的额度", style = GqnTheme.type.label, color = colors.textSecondary)
            }
            Text("可恢复 ${Format.num(gain)} 积分", style = GqnTheme.type.label, color = colors.textSecondary)
            if (!firstOfKind) Text("先使用列表中优先的同类重置额度", style = GqnTheme.type.label, color = colors.textSecondary)
            if (weekly) {
                Text("5 小时额度同时重置", style = GqnTheme.type.label, color = colors.textSecondary)
            }
            Text(monthDay(item.expiresAt) + "过期", style = GqnTheme.type.label,
                color = if (Duration.between(model.serverNow, item.expiresAt) < Duration.ofHours(1)) colors.warningText else colors.textSecondary)
        }
        val enabled = firstOfKind && gain > 0 && !model.stale && model.refused == null && !model.resetInFlight &&
            !model.resetAwaitingRefresh && model.resetPlan?.reason != PlanReason.BLOCK_END_UNKNOWN
        val label = if (!firstOfKind) "暂不可用" else if (gain <= 0) "无需重置" else "重置"
        val reason = if (firstOfKind) "" else "，先使用列表中优先的同类重置额度"
        val description = "$title，${monthDay(item.expiresAt)} ${Format.hm(item.expiresAt)} 过期，$label$reason"
        SmallResetButton(label, enabled = enabled, green = enabled, modifier = Modifier.semantics { contentDescription = description }) {
            model.openListedReset(item)
        }
    }
}

@Composable
private fun ResetPriority() {
    val colors = GqnTheme.colors
    Text("优先", Modifier.clip(GqnShapes.pill).background(colors.fillHover).padding(horizontal = 8.dp),
        style = GqnTheme.type.micro, color = colors.textSecondary)
}

/** The confirmation carries the gain, overwritten credits, spend and period clock. */
@Composable
internal fun ResetConfirmationOverlay(model: AppModel) {
    val kind = model.resetConfirmation ?: return
    val record = model.resetsInHand.firstOrNull { it.kind == kind } ?: return
    val allowance = model.allowances?.forReset(kind) ?: return
    val remaining = allowance.remainingCredits() ?: return
    val gain = model.resetGain(kind)
    val weeklyLeft = model.allowances?.weekly?.remainingCredits()
    val capped = kind == ResetKind.FIVE_HOUR && weeklyLeft != null && allowance.usage != null && weeklyLeft < allowance.usage
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp
    Overlay(model::cancelResetConfirmation, bottom = false) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxHeight).clip(RoundedCornerShape(16.dp)).background(colors.sheet)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp)).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text(if (kind == ResetKind.FIVE_HOUR) "重置 5 小时额度？" else "重置本周额度？", style = GqnTheme.type.heading, color = colors.textPrimary)
            Column(Modifier.fillMaxWidth().padding(top = 20.dp).clip(RoundedCornerShape(8.dp)).background(colors.fill).padding(16.dp)) {
                Text(if (kind == ResetKind.FIVE_HOUR) "5 小时剩余" else "每周剩余", style = GqnTheme.type.label, color = colors.textSecondary)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Format.percentLeft(allowance), style = GqnTheme.type.heading.copy(fontWeight = FontWeight(600)), color = colors.textSecondary)
                    Icon(GqnIcons.ArrowRight, null, tint = colors.textTertiary, modifier = Modifier.size(16.dp))
                    val after = if (capped) "${Format.num(weeklyLeft)} 积分" else "100%"
                    Text(after, style = GqnTheme.type.heading.copy(fontWeight = FontWeight(600)), color = colors.textPrimary)
                }
            }
            Hint("可恢复 ${Format.num(gain)} 积分")
            if (capped) Hint("受每周额度限制，最多可用 ${Format.num(weeklyLeft)} 积分", warning = true)
            else allowance.resetTime?.let { refresh ->
                val until = Duration.between(model.serverNow, refresh)
                if (!until.isNegative && !until.isZero && until < Duration.ofHours(3)) {
                    val label = if (kind == ResetKind.FIVE_HOUR) "5 小时额度" else "每周额度"
                    Hint("$label ${Format.dur(until, ceil = true)}后刷新", warning = true)
                }
            }
            Hint("现在重置会丢掉 ${Format.num(remaining)} 积分", warning = true)
            if (kind == ResetKind.WEEK) Hint("5 小时额度同时重置")
            Hint("消耗 1 次重置额度，${monthDay(record.expiresAt)}过期，重置后无法撤销")
            confirmationPlanNote(model, kind)?.let { (text, warning) -> Hint(text, warning) }
            Hint(if (kind == ResetKind.FIVE_HOUR) "首次请求后开始计时" else "每周额度从重置时开始计时")
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                ConfirmButton("取消", green = false, onClick = model::cancelResetConfirmation)
                ConfirmButton("重置", green = true, onClick = model::confirmReset)
            }
        }
    }
}

@Composable
private fun Hint(text: String, warning: Boolean = false) {
    Text(text, Modifier.padding(top = 16.dp), style = GqnTheme.type.label.copy(lineHeight = GqnTheme.type.bodyRelaxed.lineHeight),
        color = if (warning) GqnTheme.colors.warningText else GqnTheme.colors.textSecondary)
}

@Composable
private fun ConfirmButton(text: String, green: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(modifier.heightIn(min = (44 * spacing).dp).widthIn(min = 64.dp).clip(RoundedCornerShape(8.dp))
        .then(if (green) Modifier.background(colors.success) else Modifier.border(1.dp, colors.line, RoundedCornerShape(8.dp)))
        .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center) {
        Text(text, style = GqnTheme.type.bodyRelaxed, color = if (green) colors.onSuccess else colors.textPrimary)
    }
}
