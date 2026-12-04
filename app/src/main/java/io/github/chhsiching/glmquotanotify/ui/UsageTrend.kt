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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.ModelUsageEntry
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UsageTrend(
    detail: UsageDetail,
    initialTokens: Boolean = false,
    initialByType: Boolean = false,
    range: Int = 0,
    step: Int = 0,
    periodStart: LocalDate? = null,
    periodEnd: LocalDate? = null,
    onStep: (Int) -> Unit = {},
    onMeasureChanged: (Boolean) -> Unit = {},
) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    var tokens by remember(initialTokens) { mutableStateOf(initialTokens) }
    var byType by remember(initialByType) { mutableStateOf(initialByType) }
    var selected by remember(detail, range, step) { mutableStateOf(detail.xTime.lastIndex) }
    var hidden by remember(byType) { mutableStateOf(emptySet<Int>()) }
    val models = detail.perModel.mapNotNull { model -> model.trendName()?.let { name -> name to model } }
    val names = if (byType) listOf("输入", "缓存命中", "输出") else models.map { it.first }
    val tokenSeries = if (tokens && !byType) models.map { it.second.totalTokensSeries(detail.xTime.size) } else emptyList()
    val palette = if (byType) listOf(colors.series1, colors.series3, colors.series4)
        else listOf(colors.series1, colors.series2, colors.series3, colors.series4)
    val unit = if (tokens) "Token" else "积分"
    fun values(index: Int): List<Double?> = if (byType) {
        val keys = if (tokens) listOf("uncachedInputTokensUsage", "cachedInputTokensUsage", "outputTokensUsage")
            else listOf("uncachedInputCreditsUsage", "cachedInputCreditsUsage", "outputCreditsUsage")
        keys.map { key -> detail.perModel.map { it.at(key, index, detail.xTime.size) }.knownSum() }
    } else {
        models.mapIndexed { modelIndex, (_, model) ->
            if (tokens) tokenSeries[modelIndex].getOrNull(index) else model.at("totalCreditsUsage", index, detail.xTime.size)
        }
    }
    val validAxis = detail.xTime.isNotEmpty() && detail.xTime.none(String::isBlank) &&
        detail.xTime.distinct().size == detail.xTime.size
    val chart = detail.xTime.indices.map { index -> if (validAxis) values(index) else List(names.size) { null } }
    // An unidentified row may contain usage outside the named models.
    val unidentified = models.size != detail.perModel.size
    val totals = chart.map { data ->
        val visible = data.filterIndexed { index, _ -> index !in hidden }
        when {
            !byType && unidentified -> null
            visible.isNotEmpty() -> visible.knownSum()
            data.any { it != null } -> 0.0
            else -> null
        }
    }
    val maxTotal = totals.filterNotNull().maxOrNull()
    val max = (maxTotal ?: 0.0).coerceAtLeast(1.0)
    val chosen = if (detail.xTime.isEmpty()) 0 else selected.coerceIn(detail.xTime.indices)
    val selectedValues = chart.getOrNull(chosen).orEmpty()
    val selectedTotal = totals.getOrNull(chosen)
    val line = colors.lineFocus
    val today = periodEnd?.plusDays((if (range == 1) 7L else 30L) * step)
    fun bucketDate(index: Int): LocalDate? = if (periodStart == null || periodEnd == null) null
        else trendDate(detail.xTime[index], index, detail.xTime.size, periodStart, periodEnd)
    fun dayLabel(date: LocalDate): String = when (date) {
        today -> "今天"
        today?.minusDays(1) -> "昨天"
        else -> listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[date.dayOfWeek.value - 1]
    }
    fun bucketLabel(index: Int): String {
        val raw = detail.xTime[index]
        if (range == 0) return "今天 $raw"
        val date = bucketDate(index) ?: return raw
        return if (range == 1) dayLabel(date) else "${date.monthValue} 月 ${date.dayOfMonth} 日 ${dayLabel(date)}"
    }
    fun axisLabel(index: Int): String {
        if (range == 0) return detail.xTime[index].take(2)
        val date = bucketDate(index) ?: return detail.xTime[index]
        return if (range == 1 || date == today) dayLabel(date) else date.dayOfMonth.toString()
    }
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fillTile).semantics { contentDescription = "用量趋势" }.padding(12.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TrendSegment(listOf("积分", "Token"), if (tokens) 1 else 0) { tokens = it == 1; onMeasureChanged(tokens) }
            Box(Modifier.width(1.dp).height(16.dp).background(colors.line))
            TrendSegment(listOf("模型", "类型"), if (byType) 1 else 0) { byType = it == 1 }
            if (range != 0) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End)) {
                    val days = if (range == 1) 7 else 30
                    val maxStep = if (range == 1) 7 else 1
                    StepButton(GqnIcons.Back, "前 $days 天", step < maxStep, spacing, textScale) { onStep(1) }
                    StepButton(GqnIcons.Chevron, "后 $days 天", step > 0, spacing, textScale) { onStep(-1) }
                }
            }
        }
        if (step > 0 && periodStart != null && periodEnd != null) {
            Text("${periodStart.monthValue} 月 ${periodStart.dayOfMonth} 日至${periodEnd.monthValue} 月 ${periodEnd.dayOfMonth} 日",
                modifier = Modifier.padding(top = 12.dp), style = type.bodyRelaxed, color = colors.textSecondary)
        }
        if (detail.xTime.isEmpty()) return@Column
        FlowRow(Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            names.forEachIndexed { index, name ->
                Row(Modifier.clip(RoundedCornerShape(6.dp)).clickable { hidden = if (index in hidden) hidden - index else hidden + index }
                    .padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(palette[index % palette.size].copy(alpha = if (index in hidden) .4f else 1f)))
                    Text(name, style = type.label, color = if (index in hidden) colors.textTertiary else colors.textSecondary)
                }
            }
        }
        Text(if (maxTotal == null) "暂无" else compact(max) + " " + unit,
            modifier = Modifier.padding(top = 12.dp), style = type.micro.copy(fontWeight = FontWeight(400)), color = colors.textSecondary)
        Row(Modifier.fillMaxWidth().height((128 + 16 * (textScale - 1)).dp).drawBehind {
            val effect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
            listOf(0f, .5f, 1f).forEach { y -> drawLine(line, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx(), pathEffect = effect) }
        }, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            detail.xTime.forEachIndexed { index, _ ->
                val data = chart[index]
                val total = totals[index]
                Box(Modifier.weight(1f).fillMaxHeight()
                    .drawBehind {
                        if (index == chosen) {
                            val top = (20 * textScale).dp.toPx()
                            val radius = minOf(6.dp.toPx(), size.width / 2)
                            val outline = Path().apply {
                                moveTo(0f, -top + radius)
                                quadraticTo(0f, -top, radius, -top)
                                lineTo(size.width - radius, -top)
                                quadraticTo(size.width, -top, size.width, -top + radius)
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            drawPath(outline, colors.fillHover)
                        }
                    }
                    .clickable(role = Role.Button) { selected = index }
                    .semantics { contentDescription = "${bucketLabel(index)}，${number(total)} $unit" }, contentAlignment = Alignment.BottomCenter) {
                    if (total == null) {
                        Box(Modifier.widthIn(max = 12.dp).fillMaxWidth().height(2.dp).background(colors.textSecondary))
                    } else {
                        val topIndex = data.indices.lastOrNull { it !in hidden && (data[it] ?: 0.0) > 0 }
                        Column(Modifier.widthIn(max = 24.dp).fillMaxWidth()
                            .alpha(if (step == 0 && index == detail.xTime.lastIndex) .55f else 1f), verticalArrangement = Arrangement.Bottom) {
                            data.asReversed().forEachIndexed { reverse, value ->
                                val colorIndex = data.lastIndex - reverse
                                if (colorIndex !in hidden && value != null && value > 0) {
                                    val shape = if (colorIndex == topIndex) RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp) else RoundedCornerShape(0.dp)
                                    Box(Modifier.fillMaxWidth().height(((128 + 16 * (textScale - 1)) * value / max).toFloat().dp)
                                        .clip(shape).background(palette[colorIndex % palette.size]))
                                }
                            }
                        }
                    }
                }
            }
        }
        // Give tick text the chart width rather than a single, often narrower bucket.
        val factor = if (textScale >= 2) 3 else if (textScale >= 1.5f) 2 else 1
        val every = when (range) { 1 -> factor; 2 -> 5 * factor; else -> 3 * factor }
        val room = if (range == 1 && factor == 1) 0 else 2 * factor
        val ticks = detail.xTime.indices.filter { index ->
            index == detail.xTime.lastIndex || (index % every == 0 && detail.xTime.lastIndex - index >= room)
        }
        Layout(
            content = {
                Box(Modifier.background(colors.fillHover, RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)))
                ticks.forEach { index ->
                    Text(axisLabel(index), style = type.micro.copy(fontWeight = FontWeight(400)),
                        color = colors.textSecondary, maxLines = 1, softWrap = false)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val gap = 2.dp.roundToPx()
            val bucket = ((width - gap * (detail.xTime.size - 1)) / detail.xTime.size).coerceAtLeast(0)
            val labels = measurables.drop(1).map { it.measure(Constraints(maxWidth = width)) }
            val height = labels.maxOfOrNull { it.height } ?: 0
            val highlight = measurables.first().measure(Constraints.fixed(bucket, height))
            layout(width, height) {
                highlight.placeRelative(chosen * (bucket + gap), 0)
                labels.forEachIndexed { labelIndex, label ->
                    val index = ticks[labelIndex]
                    val center = index * (bucket + gap) + bucket / 2
                    val left = when (index) {
                        0 -> 0
                        detail.xTime.lastIndex -> width - label.width
                        else -> center - label.width / 2
                    }
                    label.placeRelative(left.coerceIn(0, (width - label.width).coerceAtLeast(0)), 0)
                }
            }
        }
        if (totals.any { it == null }) {
            Text("— 暂无数据", modifier = Modifier.padding(top = 4.dp), style = type.micro, color = colors.textSecondary)
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).drawBehind {
            drawLine(colors.rowRule, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
        }.padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(bucketLabel(chosen), style = type.label, color = colors.textPrimary)
            Text((if (tokens) compact(selectedTotal) else number(selectedTotal)) + " " + unit, style = type.label, color = colors.textPrimary)
        }
        names.forEachIndexed { index, name ->
            if (index !in hidden) {
                val value = selectedValues.getOrNull(index)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(palette[index % palette.size]))
                    Text(name, modifier = Modifier.weight(1f), style = type.label, color = colors.textSecondary)
                    Text(if (tokens) compact(value) else number(value), style = type.label, color = colors.textPrimary)
                    Text(if (value == null || selectedTotal == null) "暂无" else
                        "${if (selectedTotal > 0) (value / selectedTotal * 100).roundToInt() else 0}%",
                        modifier = Modifier.width((44 + 20 * (textScale - 1)).dp), textAlign = TextAlign.Right,
                        style = type.label, color = colors.textSecondary, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun StepButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
    enabled: Boolean, spacing: Float, textScale: Float, onClick: () -> Unit) {
    Box(Modifier.size((28 * spacing).dp).clip(RoundedCornerShape(6.dp))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size((16 * textScale).dp),
            tint = if (enabled) GqnTheme.colors.textPrimary else GqnTheme.colors.textTertiary.copy(alpha = .5f))
    }
}

@Composable
internal fun TrendSegment(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Row(Modifier.clip(CircleShape).background(colors.fill).padding(2.dp)) {
        labels.forEachIndexed { index, label ->
            Box(Modifier.clip(CircleShape).background(if (index == selected) colors.page else Color.Transparent)
                .clickable(role = Role.RadioButton) { onSelect(index) }.height((28 * spacing).dp).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center) {
                Text(label, style = type.body.copy(fontWeight = FontWeight(400)),
                    color = if (index == selected) colors.textPrimary else colors.textSecondary)
            }
        }
    }
}

private fun trendDate(raw: String, index: Int, count: Int, start: LocalDate, end: LocalDate): LocalDate? {
    runCatching { LocalDate.parse(raw.take(10)) }.getOrNull()?.let { return it }
    val parts = Regex("""^(\d{1,2})[-/](\d{1,2})$""").matchEntire(raw)
    if (parts != null) {
        val month = parts.groupValues[1].toInt()
        val day = parts.groupValues[2].toInt()
        for (year in (start.year - 1)..(end.year + 1)) {
            val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
            if (date != null && !date.isBefore(start) && !date.isAfter(end)) return date
        }
    }
    val days = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1
    return if (count.toLong() == days) start.plusDays(index.toLong()) else null
}

private fun ModelUsageEntry.trendName(): String? =
    modelName?.trim()?.takeIf { it.isNotEmpty() } ?: modelCode?.trim()?.takeIf { it.isNotEmpty() }

private fun List<Double?>.knownSum(): Double? =
    if (isNotEmpty() && all { it != null }) filterNotNull().sum().takeIf { it.isFinite() } else null

private fun Double?.asUsage(): Double? = this?.takeIf { it.isFinite() && it >= 0 }

private fun ModelUsageEntry.at(key: String, index: Int, axisSize: Int): Double? =
    series[key]?.takeIf { it.size == axisSize }?.getOrNull(index).asUsage()

private fun ModelUsageEntry.totalTokensSeries(axisSize: Int): List<Double?> {
    val primary = series["totalTokensUsage"]
    // A misaligned primary cannot be matched to this axis or repaired per bucket.
    if (primary != null && primary.size != axisSize) return emptyList()
    val alias = series["tokensUsage"].orEmpty()
    val chosen = if (primary.orEmpty().none { it.asUsage() != null } && alias.size == axisSize && alias.all { it.asUsage() != null }) {
        alias
    } else {
        primary.orEmpty()
    }
    return chosen.map { it.asUsage() }
}
