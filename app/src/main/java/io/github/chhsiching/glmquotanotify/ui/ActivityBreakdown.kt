package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.statistics.ActivityCell
import io.github.chhsiching.glmquotanotify.statistics.ActivityUsage
import io.github.chhsiching.glmquotanotify.statistics.activityUsage
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActivityBreakdown(usage: ActivityUsage?, today: LocalDate) {
    val data = remember(usage, today) { usage ?: activityUsage(null, today) }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = .5f + .5f * textScale
    val palette = listOf(colors.fillHover, colors.heat1, colors.heat2, colors.heat3, colors.heat4)
    var selected by remember(data) { mutableStateOf<LocalDate?>(null) }
    val positive = remember(data) { data.days.mapNotNull { it.tokens?.takeIf { value -> value > 0 } }.sorted() }
    fun threshold(p: Double) = positive.getOrNull((positive.size * p).toInt().coerceAtMost(positive.lastIndex)) ?: 0.0
    val t1 = threshold(.34)
    val t2 = threshold(.67)
    val t3 = threshold(.9)
    fun level(tokens: Double?): Int = when {
        tokens == null || tokens <= 0 -> 0
        tokens <= t1 -> 1
        tokens <= t2 -> 2
        tokens <= t3 -> 3
        else -> 4
    }
    Column(Modifier.fillMaxWidth().padding(top = 24.dp).semantics { contentDescription = "活跃度统计" }) {
        FlowRow(Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("活跃度", style = type.heading, color = colors.textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("少", style = type.micro.copy(fontWeight = FontWeight(400)), color = colors.textSecondary)
                palette.forEach { color -> Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color)) }
                Text("多", style = type.micro.copy(fontWeight = FontWeight(400)), color = colors.textSecondary)
            }
        }
        val values = listOf(
            Figure(compact(data.totalTokens), "累计 Token 数", "近 20 周"),
            Figure(compact(data.peak?.tokens ?: data.totalTokens?.takeIf { it == 0.0 }), "峰值 Token 数", data.peak?.date?.let(::monthDay)),
            Figure(data.currentStreak?.let { "$it 天" } ?: "暂无", "当前连续天数", null),
            Figure(data.longestStreak?.let { "$it 天" } ?: "暂无", "最长连续天数", "近 20 周"),
        )
        if (textScale >= 1.4f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                values.forEach { FigureTile(it, Modifier.fillMaxWidth(), spacing, 2.dp) }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                values.chunked(2).forEach { pair ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { FigureTile(it, Modifier.weight(1f).fillMaxHeight(), spacing, 2.dp) }
                    }
                }
            }
        }
        val lead = data.days.first().date.dayOfWeek.value - 1
        val columns = (lead + data.days.size + 6) / 7

        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp)
            .clip(RoundedCornerShape(12.dp)).background(colors.fill).padding(12.dp)
            .semantics { contentDescription = "活跃度热力图" }) {
            val cell = (maxWidth - (3 * (columns - 1)).dp) / columns
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(columns) { index ->
                        val first = data.days[(index * 7 - lead).coerceAtLeast(0)]
                        val previous = if (index == 0) null else data.days[((index - 1) * 7 - lead).coerceAtLeast(0)]
                        Box(Modifier.width(cell).height((18 * textScale).dp)) {
                            if (previous == null || first.date.monthValue != previous.date.monthValue) {
                                Text("${first.date.monthValue} 月", modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                                    maxLines = 1, softWrap = false, style = type.micro.copy(fontWeight = FontWeight(400)),
                                    color = colors.textSecondary)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(columns) { column ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(7) { row ->
                                val index = column * 7 + row - lead
                                if (index in data.days.indices) {
                                    val day = data.days[index]
                                    val chosen = selected == day.date
                                    val outline = if (chosen) Modifier.border(2.dp, colors.textPrimary, RoundedCornerShape(3.dp)) else Modifier
                                    Box(Modifier.size(cell).then(outline).clip(RoundedCornerShape(3.dp))
                                        .background(palette[level(day.tokens)])
                                        .clickable(role = Role.Button) { selected = if (chosen) null else day.date }
                                        .semantics { contentDescription = activityDescription(day); this.selected = chosen })
                                } else {
                                    Box(Modifier.size(cell).clip(RoundedCornerShape(3.dp))
                                        .background(if (index < 0) colors.fillHover else Color.Transparent))
                                }
                            }
                        }
                    }
                }
            }
        }
        selected?.let { date ->
            data.days.firstOrNull { it.date == date }?.let { day ->
                Text(activityReadout(day, today), modifier = Modifier.padding(top = 12.dp),
                    style = type.bodyRelaxed, color = colors.textSecondary)
            }
        }
    }
}

private fun monthDay(date: LocalDate): String = "${date.monthValue} 月 ${date.dayOfMonth} 日"
private fun activityDescription(day: ActivityCell): String =
    "${monthDay(day.date)}，" + when (day.tokens) {
        null -> "暂无"
        0.0 -> "没有使用"
        else -> "${compact(day.tokens)} Token"
    }

private fun activityReadout(day: ActivityCell, today: LocalDate): String {
    val dayLabel = when (day.date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[day.date.dayOfWeek.value - 1]
    }
    val values = when (day.tokens) {
        null -> "暂无"
        0.0 -> "没有使用"
        else -> "${compact(day.tokens)} Token，${number(day.calls)} 次调用"
    }
    return "${monthDay(day.date)} $dayLabel，$values"
}
