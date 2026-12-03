package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.statistics.PeriodRecord
import io.github.chhsiching.glmquotanotify.statistics.WastedCredits
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecordPage(model: AppModel, kind: Int, onKind: (Int) -> Unit, range: Int, onRange: (Int) -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = .5f + .5f * scale
    val selectedKind = if (kind == 0) PeriodKind.FIVE_HOUR else PeriodKind.WEEKLY
    val records = model.recordHistory.filter { it.kind == selectedKind }.let {
        if (kind == 0) it.sortedByDescending(PeriodRecord::start) else it.sortedBy(PeriodRecord::start)
    }
    Column(Modifier.padding(bottom = (24 * spacing).dp)) {
        SectionHeading(if (kind == 0) "窗口记录" else "周期记录", listOf("5 小时", "每周"), kind, onSelect = onKind)
        RecordCard {
            if (records.isEmpty()) {
                Text("暂无", Modifier.padding(16.dp), style = type.body, color = colors.textSecondary)
            } else {
                records.forEachIndexed { index, record ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowRule))
                    HistoryRow(record, model.clock.now(), scale, spacing) { model.openRecord(record) }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHeading("浪费的积分", listOf("本周期", "近 12 周"), range, top = 0, bottom = 8, onSelect = onRange)
        val waste = if (range == 0) model.currentWaste else model.twelveWeekWaste
        WasteLedger(waste, range == 1)
        if (model.allowances?.tier == PlanTier.PRO) {
            val money = waste.total * 538.0 / (60_000.0 * 30.0 / 7.0)
            val moneyText = if (waste.unknownExpiredResets > 0) "暂无"
                else "¥" + String.format(Locale.US, "%.1f", money)
            Text("按 Pro 月付标价 ¥538 折算，浪费合计 " + moneyText,
                modifier = Modifier.padding(top = 12.dp), style = type.bodyRelaxed, color = colors.textSecondary)
        }

        Spacer(Modifier.height(24.dp))
        Text("消耗速度", modifier = Modifier.padding(bottom = 8.dp), style = type.heading.copy(fontWeight = FontWeight.Normal),
            color = colors.textPrimary)
        val speeds = consumptionSpeeds(model.recordHistory, model.clock.now())
        RecordCard {
            listOf("高峰时段" to speeds.first, "非高峰时段" to speeds.second, "平均" to speeds.third)
                .forEachIndexed { index, (label, speed) ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowRule))
                    if (scale >= 1.4f) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = (8 * spacing).dp)) {
                            Text(label, style = type.body, color = colors.textPrimary)
                            Text(speed?.let(Format::num) ?: "暂无", Modifier.fillMaxWidth().padding(top = 4.dp),
                                textAlign = TextAlign.Right, style = type.body, color = colors.textSecondary)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = (12 * spacing).dp),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = type.body, color = colors.textPrimary)
                            Text(speed?.let(Format::num) ?: "暂无", style = type.body, color = colors.textSecondary)
                        }
                    }
                }
        }
        Text("单位为积分每小时，按有请求的小时计算", modifier = Modifier.padding(top = 12.dp),
            style = type.bodyRelaxed, color = colors.textSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionHeading(title: String, labels: List<String>, selected: Int, top: Int = 27, bottom: Int = 5, onSelect: (Int) -> Unit) {
    val heading = GqnTheme.type.heading.copy(fontWeight = FontWeight.Normal)
    if (title == "浪费的积分" && LocalDensity.current.fontScale >= 1.4f) {
        Column(Modifier.fillMaxWidth().padding(top = top.dp, bottom = bottom.dp)) {
            Text(title, style = heading, color = GqnTheme.colors.textPrimary)
            Box(Modifier.padding(top = 8.dp)) { TrendSegment(labels, selected, onSelect) }
        }
    } else {
        FlowRow(Modifier.fillMaxWidth().padding(top = top.dp, bottom = bottom.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = heading, color = GqnTheme.colors.textPrimary)
            TrendSegment(labels, selected, onSelect)
        }
    }
}

@Composable
internal fun RecordCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val colors = GqnTheme.colors
    Column(Modifier.fillMaxWidth().clip(shape).background(colors.card).border(1.dp, colors.cardEdge, shape), content = content)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryRow(record: PeriodRecord, now: Instant, scale: Float, spacing: Float, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val title = if (record.kind == PeriodKind.FIVE_HOUR) windowTitle(record, now)
        else if (record.inProgress) "本周" else cycleTitle(record)
    val sub = if (record.kind == PeriodKind.FIVE_HOUR) {
        (if (record.inProgress) "剩 " else "重置时剩 ") + Format.num(record.remaining) + " 积分"
    } else if (record.inProgress) {
        "剩 " + Format.num(record.remaining) + " 积分"
    } else {
        "利用率 " + (record.used / record.capacity * 100).roundToInt() + "%"
    }
    @Composable fun Name(modifier: Modifier = Modifier) {
        Column(modifier) {
            @Composable fun Pill() {
                Box(Modifier.clip(CircleShape).background(colors.fill).padding(horizontal = 8.dp, vertical = 1.dp)) {
                    Text("进行中", style = type.micro.copy(fontWeight = FontWeight.Normal), color = colors.textSecondary)
                }
            }
            if (record.inProgress && scale >= 1.4f) {
                Text(title, style = type.body, color = colors.textPrimary)
                Box(Modifier.padding(top = 2.dp, start = 8.dp)) { Pill() }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = type.body, color = colors.textPrimary)
                    if (record.inProgress) Pill()
                }
            }
            Text(sub, modifier = Modifier.padding(top = 2.dp), style = type.body, color = colors.textSecondary)
        }
    }
    @Composable fun Figure() {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(horizontalAlignment = Alignment.End) {
                Text(Format.num(record.used) + " 积分", style = type.body, color = colors.textSecondary)
                Meter(record.used / record.capacity, if (record.kind == PeriodKind.FIVE_HOUR) colors.series1 else colors.series2,
                    Modifier.padding(top = 4.dp).width(72.dp))
            }
            Icon(GqnIcons.Chevron, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size((16 * scale).dp))
        }
    }
    if (scale >= 1.4f) {
        Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = (8 * spacing).dp)) {
            Name()
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) { Figure() }
        }
    } else {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = (8 * spacing).dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Name(Modifier.weight(1f))
            Figure()
        }
    }
}

@Composable
private fun Meter(share: Double, color: Color, modifier: Modifier = Modifier) {
    val colors = GqnTheme.colors
    Box(modifier.height(6.dp).clip(CircleShape).background(colors.fillHover)) {
        Box(Modifier.fillMaxWidth(share.coerceIn(0.0, 1.0).toFloat()).height(6.dp).clip(CircleShape).background(color))
    }
}

@Composable
private fun WasteLedger(waste: WastedCredits, twelveWeeks: Boolean) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    RecordCard {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (waste.unknownExpiredResets > 0) "暂无" else Format.num(waste.total), style = type.figure, color = colors.textPrimary)
                Text(if (twelveWeeks) "利用率 ${if (waste.granted > 0) (waste.used / waste.granted * 100).roundToInt() else 0}%"
                    else "周期结束后结算", style = type.body, color = colors.textSecondary)
            }
            val scale = maxOf(waste.granted, waste.used + waste.total)
            val complete = waste.unknownExpiredResets == 0
            val chartDescription = if (complete)
                "已使用 ${Format.num(waste.used)} 积分，浪费 ${Format.num(waste.total)} 积分，图表上限 ${Format.num(scale)} 积分"
            else "已使用 ${Format.num(waste.used)} 积分，浪费 暂无"
            Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp).clip(CircleShape)
                .background(colors.fillHover).semantics { contentDescription = chartDescription }) {
                val used = if (complete && scale > 0) waste.used / scale else 0.0
                val lost = if (complete && scale > 0) waste.total / scale else 0.0
                Row(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth(used.toFloat()).height(8.dp).background(colors.series1))
                    if (used < 1.0) Box(Modifier.fillMaxWidth((lost / (1.0 - used)).toFloat()).height(8.dp).background(colors.danger))
                }
            }
            val parts = listOf(Triple("已使用", waste.used, colors.series1),
                Triple("窗口到期剩余", waste.windowRemainder, colors.series2),
                Triple("周期结束剩余", waste.cycleRemainder, colors.warning),
                Triple("重置额度过期未用", waste.expiredResets, colors.danger))
                .filter { it.second > 0 || it.first == "重置额度过期未用" && waste.unknownExpiredResets > 0 }
            parts.forEachIndexed { index, (label, value, color) ->
                Row(Modifier.fillMaxWidth().padding(top = if (index == 0) 16.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                    Text(label, style = type.body, color = colors.textPrimary)
                    Meter(if (complete && scale > 0) value / scale else 0.0, color, Modifier.weight(1f))
                    val unknown = !complete
                    Text(if (unknown) "暂无" else "${if (scale > 0) (value / scale * 100).roundToInt() else 0}%",
                        Modifier.width((44 * LocalDensity.current.fontScale).dp), textAlign = TextAlign.Right,
                        style = type.body, color = colors.textSecondary)
                }
            }
        }
    }
}

internal fun windowTitle(record: PeriodRecord, now: Instant): String {
    fun day(at: Instant): String {
        val date = at.atZone(DISPLAY_ZONE).toLocalDate()
        val today = now.atZone(DISPLAY_ZONE).toLocalDate()
        return when (Duration.between(date.atStartOfDay(), today.atStartOfDay()).toDays()) {
            0L -> "今天"
            1L -> "昨天"
            else -> listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[date.dayOfWeek.value - 1]
        }
    }
    val endDay = if (record.start.atZone(DISPLAY_ZONE).toLocalDate() != record.end.atZone(DISPLAY_ZONE).toLocalDate())
        day(record.end) + " " else ""
    return day(record.start) + " " + Format.hm(record.start) + " 至 " + endDay + Format.hm(record.end)
}

internal fun cycleTitle(record: PeriodRecord): String {
    val start = record.start.atZone(DISPLAY_ZONE)
    val end = record.end.atZone(DISPLAY_ZONE)
    val right = if (start.month == end.month) "${end.dayOfMonth} 日" else "${end.monthValue} 月 ${end.dayOfMonth} 日"
    return "${start.monthValue} 月 ${start.dayOfMonth} 日至$right"
}

private fun consumptionSpeeds(records: List<PeriodRecord>, now: Instant): Triple<Double?, Double?, Double?> {
    val cutoff = now.minus(Duration.ofDays(7))
    var peakCredits = 0.0
    var peakSeconds = 0.0
    var offCredits = 0.0
    var offSeconds = 0.0
    records.asSequence().filter { it.kind == PeriodKind.FIVE_HOUR }.forEach { record ->
        record.curve.zipWithNext().forEach { (first, last) ->
            val delta = first.remaining - last.remaining
            val duration = Duration.between(first.at, last.at).toMillis() / 1000.0
            if (delta <= 0 || duration <= 0 || !last.at.isAfter(cutoff)) return@forEach
            var cursor = maxOf(first.at, cutoff)
            while (cursor.isBefore(last.at)) {
                val zoned = cursor.atZone(DISPLAY_ZONE)
                val nextHour = zoned.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant()
                val end = minOf(last.at, nextHour)
                val seconds = Duration.between(cursor, end).toMillis() / 1000.0
                val credits = delta * seconds / duration
                if (zoned.dayOfWeek.value <= 5 && zoned.hour in 14..17) {
                    peakSeconds += seconds
                    peakCredits += credits
                } else {
                    offSeconds += seconds
                    offCredits += credits
                }
                cursor = end
            }
        }
    }
    fun rate(credits: Double, seconds: Double) = if (seconds > 0) credits * 3600 / seconds else null
    return Triple(rate(peakCredits, peakSeconds), rate(offCredits, offSeconds),
        rate(peakCredits + offCredits, peakSeconds + offSeconds))
}
