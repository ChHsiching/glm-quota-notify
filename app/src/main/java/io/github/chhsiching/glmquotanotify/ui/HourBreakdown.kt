package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.statistics.HourlyDistribution
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.DayOfWeek
import java.time.LocalDate

@Composable
internal fun HourBreakdown(distribution: HourlyDistribution?, day: LocalDate?, multiDay: Boolean) {
    val weekend = !multiDay && day?.dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    val showPeak = multiDay || (day != null && !weekend)
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val values = distribution?.credits ?: List(24) { null }
    val max = values.filterNotNull().maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val plotHeight = 88 + 16 * (textScale - 1)
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("时段分布", style = type.heading, color = colors.textPrimary)
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fillTile).padding(12.dp)) {
            Text(if (weekend) "周末全天为低峰时段" else "高峰时段（周一至周五，UTC+8）",
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = type.micro.copy(fontWeight = FontWeight(400)),
                color = if (showPeak) colors.warningText else colors.textSecondary)
            Box(Modifier.fillMaxWidth().height(plotHeight.dp).semantics {
                if (showPeak) contentDescription = "高峰时段：周一至周五 14:00–18:00（UTC+8）"
            }.drawBehind {
                if (showPeak) {
                    drawRoundRect(colors.warningWash, topLeft = Offset(size.width * 14f / 24f, -6.dp.toPx()),
                        size = Size(size.width * 4f / 24f, size.height + 6.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx()))
                }
            }) {
                Row(Modifier.fillMaxWidth().fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom) {
                    values.forEachIndexed { hour, value ->
                        Box(Modifier.weight(1f).fillMaxHeight().semantics {
                            contentDescription = "${hour.toString().padStart(2, '0')}:00，${number(value)} 积分"
                        }, contentAlignment = Alignment.BottomCenter) {
                            if (value != null && value > 0) {
                                Box(Modifier.fillMaxWidth().height((plotHeight * value / max).toFloat().dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp)).background(colors.series1))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("0", "6", "12", "18", "24").forEach {
                    Text(it, style = type.micro.copy(fontWeight = FontWeight(400)), color = colors.textSecondary)
                }
            }
        }
        if (multiDay) {
            Text("柱形含周末，周末全天低峰", modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                style = type.micro, color = colors.textSecondary)
        }
        val share = distribution?.offPeakPercent?.let { "$it%" } ?: "暂无"
        Text("低峰时段占 $share 的积分", modifier = Modifier.padding(top = if (multiDay) 6.dp else 12.dp),
            style = type.bodyRelaxed, color = colors.textSecondary)
        if (distribution == null || !distribution.complete) {
            val message = if (distribution?.credits?.any { it != null } == true) {
                "部分时段数据暂无"
            } else {
                "暂无时段数据"
            }
            Text(message, modifier = Modifier.padding(top = 6.dp),
                style = type.micro, color = colors.textSecondary)
        }
    }
}
