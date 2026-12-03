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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UsageTrend(detail: UsageDetail, initialTokens: Boolean = false, initialByType: Boolean = false) {
    if (detail.xTime.isEmpty()) return
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    var tokens by remember(initialTokens) { mutableStateOf(initialTokens) }
    var byType by remember(initialByType) { mutableStateOf(initialByType) }
    var selected by remember(detail) { mutableStateOf(detail.xTime.lastIndex) }
    var hidden by remember(byType) { mutableStateOf(emptySet<Int>()) }
    val names = if (byType) listOf("输入", "缓存命中", "输出") else detail.perModel.mapNotNull { it.modelName ?: it.modelCode }
    val palette = if (byType) listOf(colors.series1, colors.series3, colors.series4)
        else listOf(colors.series1, colors.series2, colors.series3, colors.series4)
    val unit = if (tokens) "Token" else "积分"
    fun values(index: Int): List<Double> = if (byType) {
        val keys = if (tokens) listOf("uncachedInputTokensUsage", "cachedInputTokensUsage", "outputTokensUsage")
            else listOf("uncachedInputCreditsUsage", "cachedInputCreditsUsage", "outputCreditsUsage")
        keys.map { key -> detail.perModel.sumOf { it.at(key, index) } }
    } else {
        detail.perModel.filter { it.modelName != null || it.modelCode != null }.map { model ->
            if (tokens) model.totalTokensAt(index) else model.at("totalCreditsUsage", index)
        }
    }
    val chart = detail.xTime.indices.map { index -> values(index).mapIndexed { j, v -> if (j in hidden) 0.0 else v } }
    val max = (chart.maxOfOrNull { it.sum() } ?: 0.0).coerceAtLeast(1.0)
    val chosen = selected.coerceIn(detail.xTime.indices)
    val selectedValues = chart[chosen]
    val selectedTotal = selectedValues.sum()
    val line = colors.lineFocus
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fillTile).padding(12.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TrendSegment(listOf("积分", "Token"), if (tokens) 1 else 0) { tokens = it == 1 }
            Box(Modifier.width(1.dp).height(16.dp).background(colors.line))
            TrendSegment(listOf("模型", "类型"), if (byType) 1 else 0) { byType = it == 1 }
        }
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
        Text(compact(max) + " " + unit, modifier = Modifier.padding(top = 12.dp), style = type.micro.copy(fontWeight = FontWeight(400)), color = colors.textSecondary)
        Row(Modifier.fillMaxWidth().height((128 + 16 * (textScale - 1)).dp).drawBehind {
            val effect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
            listOf(0f, .5f, 1f).forEach { y -> drawLine(line, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx(), pathEffect = effect) }
        }, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            detail.xTime.forEachIndexed { index, hour ->
                val data = chart[index]
                val total = data.sum()
                Box(Modifier.weight(1f).fillMaxHeight()
                    .background(if (index == chosen) colors.fillHover else Color.Transparent,
                        RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .clickable(role = Role.Button) { selected = index }
                    .semantics { contentDescription = "今天 $hour，${number(total)} $unit" }, contentAlignment = Alignment.BottomCenter) {
                    Column(Modifier.fillMaxWidth().alpha(if (index == detail.xTime.lastIndex) .55f else 1f), verticalArrangement = Arrangement.Bottom) {
                        data.asReversed().forEachIndexed { reverse, value ->
                            if (value > 0) {
                                val colorIndex = data.lastIndex - reverse
                                val shape = if (colorIndex == data.indexOfLast { it > 0 }) RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp) else RoundedCornerShape(0.dp)
                                Box(Modifier.fillMaxWidth().height(((128 + 16 * (textScale - 1)) * value / max).toFloat().dp)
                                    .clip(shape).background(palette[colorIndex % palette.size]))
                            }
                        }
                    }
                }
            }
        }
        // Give tick text the chart width rather than a single, often narrower bucket.
        val factor = if (textScale >= 2) 3 else if (textScale >= 1.5f) 2 else 1
        val ticks = detail.xTime.indices.filter { index ->
            index == detail.xTime.lastIndex || (index % (3 * factor) == 0 && detail.xTime.lastIndex - index >= 2 * factor)
        }
        Layout(
            content = {
                Box(Modifier.background(colors.fillHover, RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)))
                ticks.forEach { index ->
                    Text(detail.xTime[index].take(2), style = type.micro.copy(fontWeight = FontWeight(400)),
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
                    val center = ticks[labelIndex] * (bucket + gap) + bucket / 2
                    label.placeRelative((center - label.width / 2).coerceIn(0, (width - label.width).coerceAtLeast(0)), 0)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).drawBehind {
            drawLine(colors.rowRule, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
        }.padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("今天 ${detail.xTime[chosen]}", style = type.label, color = colors.textPrimary)
            Text((if (tokens) compact(selectedTotal) else number(selectedTotal)) + " " + unit, style = type.label, color = colors.textPrimary)
        }
        names.forEachIndexed { index, name ->
            if (index !in hidden) {
                val value = selectedValues.getOrElse(index) { 0.0 }
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(palette[index % palette.size]))
                    Text(name, modifier = Modifier.weight(1f), style = type.label, color = colors.textSecondary)
                    Text(if (tokens) compact(value) else number(value), style = type.label, color = colors.textPrimary)
                    Text("${if (selectedTotal > 0) (value / selectedTotal * 100).roundToInt() else 0}%",
                        modifier = Modifier.width((44 + 20 * (textScale - 1)).dp), textAlign = TextAlign.Right,
                        style = type.label, color = colors.textSecondary, maxLines = 1, softWrap = false)
                }
            }
        }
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

private fun ModelUsageEntry.at(key: String, index: Int): Double = series[key]?.getOrNull(index) ?: 0.0
private fun ModelUsageEntry.totalTokensAt(index: Int): Double =
    series["totalTokensUsage"]?.getOrNull(index) ?: series["tokensUsage"]?.getOrNull(index) ?: 0.0
