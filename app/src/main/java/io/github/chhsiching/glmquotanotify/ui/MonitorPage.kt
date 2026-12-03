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
import io.github.chhsiching.glmquotanotify.ui.theme.GqnShapes
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

/**
 * The monitor page of ticket #4 as the prototype's ZCode design draws it at
 * `state=normal` and `state=badkey`: the head with the state word, the plan
 * pill, the statistics and the settings, the line of the last refresh; a
 * tile per allowance with the percentage left, the reset time and the meter;
 * the Peak Hours row. The pace line, the reset buttons, the curve, the cost
 * row and the automatic-reset row belong to later tickets and are not drawn.
 * Without an account the page is the empty state with its one action.
 */
@Composable
fun MonitorPage(model: AppModel) {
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
        if (model.refused != null) RefusalBanner(model.refused!!)
        else if (model.stale) StaleBanner(model)
        MonitorHead(model)
        model.allowances?.let { data -> AllowanceTiles(data, now = model.clock.now()) }
        model.dailyUsage?.let { TodayUsageRow(it, model::openStatisticsPage) }
        PeakRow(now = model.clock.now())
    }
}

/** The state word of the head: 余量充足 when the poll answered, 无法获取额度
 *  when the key is refused (the other state words are ticket #6's). */
private val AppModel.stateWord: String
    get() = when {
        refused != null -> "无法获取额度"
        stale -> "数据已过期"
        allowances?.fiveHour?.let { lowFraction(it) != null && lowFraction(it)!! <= 0.30 } == true -> "5 小时余量紧张"
        allowances != null -> "余量充足"
        else -> ""
    }

private fun lowFraction(allowance: Allowance): Double? {
    val cap = allowance.usage ?: return null
    val left = Format.remaining(allowance) ?: return null
    return if (cap > 0) left / cap else null
}

@Composable
private fun MonitorHead(model: AppModel) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = (6 + 10 * spacing).dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val level = model.allowances?.fiveHour?.let(::lowFraction)
                val stateColor = if (model.stateWord == "5 小时余量紧张") {
                    if (level != null && level <= 0.15) colors.dangerText else colors.warningText
                } else colors.textPrimary
                Text(model.stateWord, style = type.heading, color = stateColor)
                model.allowances?.tier?.let { PlanPill(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GhostIcon(GqnIcons.Chart, "用量统计", onClick = model::openStatisticsPage)
                GhostIcon(GqnIcons.Settings, "设置") { /* Settings is ticket #9's */ }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            model.refreshedAt?.let { fetchedAt ->
                Text(
                    Format.hms(fetchedAt) + " 更新",
                    style = type.body,
                    color = colors.textSecondary,
                )
            }
            Box(Modifier.padding(start = 4.dp)) {
                RefreshButton(onClick = model::refresh)
            }
        }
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
private fun GhostIcon(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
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

/** The stale-data notice and its retry action, as drawn by the prototype. */
@Composable
private fun StaleBanner(model: AppModel) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val age = model.refreshedAt?.let { java.time.Duration.between(it, model.clock.now()).seconds.coerceAtLeast(0) }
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
private fun RefusalBanner(message: String) {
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
        SmallButton("打开设置") { /* Settings is ticket #9's */ }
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
private fun AllowanceTiles(data: Allowances, now: java.time.Instant) {
    Column(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        data.fiveHour?.let { window ->
            AllowanceTile(title = "5 小时剩余", allowance = window, weekly = false, fact = null, now = now)
        }
        data.weekly?.let { weekly ->
            AllowanceTile(title = "每周剩余", allowance = weekly, weekly = true, fact = weeklyFact(data), now = now)
        }
    }
}

/**
 * The week's left-over whole Five-Hour Windows, when the week still covers
 * one: `还可用 2 个 5 小时窗口`, otherwise `不足 1 个 5 小时窗口`.
 */
private fun weeklyFact(data: Allowances): String? {
    val weeklyLeft = data.weekly?.remaining ?: return null
    val windowCap = data.fiveHour?.usage ?: return null
    if (windowCap <= 0) return null
    val windows = Math.floor(weeklyLeft / windowCap + 1e-9).toInt()
    return if (windows >= 1) "还可用 $windows 个 5 小时窗口" else "不足 1 个 5 小时窗口"
}

@Composable
private fun AllowanceTile(title: String, allowance: Allowance, weekly: Boolean, fact: String?, now: java.time.Instant) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    val cap = allowance.usage
    val remaining = Format.remaining(allowance)
    val fraction = if (remaining != null && cap != null && cap > 0) (remaining / cap).toFloat().coerceIn(0f, 1f) else 0f
    val low = remaining != null && cap != null && cap > 0 && fraction <= 0.30f
    val critical = low && fraction <= 0.15f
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
            TileTime(allowance, weekly, now)?.let {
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
private fun TileTime(allowance: Allowance, weekly: Boolean, now: java.time.Instant): String? = when {
    allowance.resetTime != null -> Format.whenText(allowance.resetTime, now) + " 重置"
    !weekly -> "首次请求后开始计时"
    else -> null
}

/** The row of facts about Peak Hours: its key at the left, the value following the clock at the right. */
@Composable
private fun PeakRow(now: java.time.Instant) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    val (key, value) = Format.peakRow(now)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.fill)
            .padding(horizontal = 12.dp)
            .heightIn(min = (44 * spacing).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(key, style = type.body, color = colors.textSecondary)
        Text(
            value,
            style = type.body,
            color = colors.textPrimary,
            textAlign = TextAlign.Right,
            modifier = Modifier.weight(1f),
        )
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
            GhostIcon(GqnIcons.Settings, "设置") { /* Settings is ticket #9's */ }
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
