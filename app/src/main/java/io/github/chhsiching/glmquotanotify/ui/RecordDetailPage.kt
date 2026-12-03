package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.forecast.Forecast
import io.github.chhsiching.glmquotanotify.forecast.RateSource
import io.github.chhsiching.glmquotanotify.forecast.exhaustionAt
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.statistics.PeriodRecord
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun RecordDetailPage(model: AppModel, record: PeriodRecord) {
    val density = LocalDensity.current
    val scale = density.fontScale
    val spacing = .5f + .5f * scale
    val titleBase = GqnTheme.type.display
    val titleStyle = with(density) { titleBase.copy(
        fontSize = (24 * scale).dp.toSp(), lineHeight = (32 * scale).dp.toSp(),
        letterSpacing = (-.6f * scale).dp.toSp(),
    ) }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars)) {
        PageHead(if (record.kind == PeriodKind.FIVE_HOUR) "5 小时窗口" else "每周周期",
            onBack = model::closeRecord, titleStart = 16.dp, titleOverlap = (-16 * spacing).dp,
            titleStyle = titleStyle)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 16.dp, bottom = (24 * spacing).dp)) {
            Text(if (record.kind == PeriodKind.FIVE_HOUR) windowTitle(record, model.clock.now()) else cycleTitle(record),
                style = GqnTheme.type.bodyRelaxed, color = GqnTheme.colors.textSecondary)
            if (record.kind == PeriodKind.WEEKLY) CycleDetail(model, record) else WindowDetail(model, record)
        }
    }
}

@Composable
private fun CycleDetail(model: AppModel, record: PeriodRecord) {
    val colors = GqnTheme.colors
    val days = model.recordUsage?.detail?.let { cycleDays(it, record) }.orEmpty()
    if (days.isNotEmpty()) DailyCreditChart(days, record.inProgress)
    DetailHeading("结算")
    val windows = model.recordHistory.filter {
        it.kind == PeriodKind.FIVE_HOUR && it.end.isAfter(record.start) && it.start.isBefore(record.end)
    }.sortedByDescending { it.start }
    val windowRemainder = windows.filter { !it.inProgress && !it.end.isAfter(record.end) }.sumOf { it.remaining }
    val rows = buildList {
        add("已用" to (Format.num(record.used) + " 积分" + if (record.inProgress) "，进行中" else ""))
        if (record.inProgress) {
            add("窗口到期剩余" to (Format.num(windowRemainder) + " 积分"))
            add("剩余" to (Format.num(record.remaining) + " 积分"))
        } else {
            if (record.capacity > 0) add("利用率" to ((record.used / record.capacity * 100).roundToInt().toString() + "%"))
            if (windowRemainder > 0) add("窗口到期剩余" to (Format.num(windowRemainder) + " 积分"))
            if (record.remaining > 0) add("周期结束剩余" to (Format.num(record.remaining) + " 积分"))
            if (model.allowances?.tier == PlanTier.PRO && record.capacity == 60_000.0) {
                add("折合金额" to ("¥" + String.format(Locale.US, "%.1f", record.used * 538.0 / (60_000.0 * 30.0 / 7.0))))
            }
        }
    }
    FactCard(rows)
    if (windows.isNotEmpty()) {
        DetailHeading("周期内的窗口")
        RecordCard {
            val scale = LocalDensity.current.fontScale
            val spacing = .5f + .5f * scale
            windows.forEachIndexed { index, window ->
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowRule))
                HistoryRow(window, model.clock.now(), scale, spacing) { model.openRecord(window) }
            }
        }
    }
}

@Composable
private fun WindowDetail(model: AppModel, record: PeriodRecord) {
    val usage = model.recordUsage
    val detail = usage?.detail
    val hours = if (record.inProgress && detail != null) windowHours(record, detail, model.clock.now()) else emptyList()
    val forecast = model.forecast?.takeIf { record.inProgress && !model.stale }
    WindowCurve(record, forecast)
    DetailHeading("详情")
    val rows = buildList {
        add("开始" to windowTitle(record, model.clock.now()).substringBefore(" 至 "))
        add((if (record.inProgress) "刷新" else "结束") to Format.hm(record.end))
        add("已用" to (Format.num(record.used) + " 积分" + if (record.inProgress) "，进行中" else ""))
        if (!record.inProgress) add("重置时剩余" to (Format.num(record.remaining) + " 积分"))
        val creditHours = hours.filter { it.credits != null }
        val startHour = record.start.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
        val lastHour = minOf(record.end, model.clock.now()).minusMillis(1).truncatedTo(java.time.temporal.ChronoUnit.HOURS)
        val expectedHours = java.time.temporal.ChronoUnit.HOURS.between(startHour, lastHour) + 1
        if (creditHours.size.toLong() == expectedHours && creditHours.size == hours.size && creditHours.isNotEmpty()) {
            val total = creditHours.sumOf { it.credits!! }
            if (total > 0) {
                val peak = creditHours.filter { hour ->
                    val local = hour.at.atZone(DISPLAY_ZONE)
                    local.dayOfWeek.value <= 5 && local.hour in 14..17
                }.sumOf { it.credits!! }
                add("高峰时段" to ((peak / total * 100).roundToInt().toString() + "% 的积分"))
            }
        }
        if (record.inProgress) {
            val modelTokens = detail?.perModel.orEmpty().map { it.totalTokens }
            val total = usage?.models?.totalTokensUsage?.takeIf { it.isFinite() && it >= 0 } ?: modelTokens.takeIf { values ->
                values.isNotEmpty() && values.all { it != null && it.isFinite() && it >= 0 }
            }?.filterNotNull()?.sum()
            val rate = detail?.summary?.cacheHitRate?.value?.takeIf { it in 0.0..100.0 }
            if (total != null) add("Token" to (compact(total) + " Token" +
                (rate?.let { "，缓存命中 ${it.roundToInt()}%" } ?: "")))
            usage?.models?.totalModelCallCount?.takeIf { it.isFinite() && it >= 0 }?.let { add("调用次数" to (Format.num(it) + " 次")) }
        }
    }
    FactCard(rows)
    val models = if (record.inProgress) detail?.perModel.orEmpty().mapNotNull { model ->
        val name = model.modelName ?: model.modelCode ?: return@mapNotNull null
        val total = model.totalTokens?.takeIf { it.isFinite() && it >= 0 } ?: return@mapNotNull null
        name to (compact(total) + " Token")
    } else emptyList()
    if (models.isNotEmpty()) {
        DetailHeading("按模型")
        FactCard(models)
    }
    if (hours.isNotEmpty()) {
        DetailHeading("时段分布")
        val colors = GqnTheme.colors
        val spacing = .5f + .5f * LocalDensity.current.fontScale
        RecordCard {
            hours.forEachIndexed { index, hour ->
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowRule))
                val value = compact(hour.tokens) + " Token"
                Row(Modifier.fillMaxWidth().heightIn(min = (48 * spacing).dp)
                    .semantics { contentDescription = hour.label + "，" + value }
                    .padding(horizontal = 16.dp, vertical = (8 * spacing).dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(hour.label, style = GqnTheme.type.body, color = colors.textSecondary)
                    Text(value, style = GqnTheme.type.body, color = colors.textPrimary)
                }
            }
        }
    }
}

private data class WindowHour(val at: Instant, val label: String, val tokens: Double, val credits: Double?)

private fun windowHours(record: PeriodRecord, detail: UsageDetail, now: Instant): List<WindowHour> {
    if (detail.xTime.isEmpty() || detail.perModel.isEmpty()) return emptyList()
    val tokens = detail.perModel.map { it.series["totalTokensUsage"] ?: it.series["tokensUsage"] }
    if (tokens.any { it == null || it.size != detail.xTime.size }) return emptyList()
    val credits = detail.perModel.map { it.series["totalCreditsUsage"] }
    val hasCredits = credits.all { it != null && it.size == detail.xTime.size }
    val start = record.start.atZone(DISPLAY_ZONE)
    val end = minOf(record.end, now)
    val hourPattern = Regex("^(\\d{1,2}):(\\d{2})(?::\\d{2})?$")
    val datedPattern = Regex("^(\\d{4}-\\d{2}-\\d{2})[ T](\\d{1,2}:\\d{2})(?::\\d{2})?$")
    if (detail.xTime.any { !hourPattern.matches(it) && !datedPattern.matches(it) }) return emptyList()
    val hours = detail.xTime.mapIndexedNotNull { index, raw ->
        val dated = datedPattern.matchEntire(raw)
        val clock = dated?.groupValues?.get(2) ?: raw
        val match = hourPattern.matchEntire(clock) ?: return@mapIndexedNotNull null
        val hh = match.groupValues[1].toIntOrNull() ?: return@mapIndexedNotNull null
        val mm = match.groupValues[2].toIntOrNull() ?: return@mapIndexedNotNull null
        if (hh !in 0..23 || mm != 0) return@mapIndexedNotNull null
        val date = if (dated != null) runCatching { LocalDate.parse(dated.groupValues[1]) }.getOrNull()
            ?: return@mapIndexedNotNull null else start.toLocalDate()
        var at = date.atTime(LocalTime.of(hh, mm)).atZone(DISPLAY_ZONE).toInstant()
        if (dated == null && !at.plusSeconds(3600).isAfter(record.start) &&
            start.toLocalDate() != end.atZone(DISPLAY_ZONE).toLocalDate()) at = at.plusSeconds(86400)
        if (!at.isBefore(end) || !at.plusSeconds(3600).isAfter(record.start)) return@mapIndexedNotNull null
        val tokenValues = tokens.map { it?.getOrNull(index) }
        if (tokenValues.any { it == null || !it.isFinite() || it < 0 }) return@mapIndexedNotNull null
        val creditValues = credits.map { it?.getOrNull(index) }
        val creditTotal = if (hasCredits && creditValues.all { it != null && it.isFinite() && it >= 0 })
            creditValues.filterNotNull().sum() else null
        WindowHour(at, String.format(Locale.US, "%02d:%02d", hh, mm), tokenValues.filterNotNull().sum(), creditTotal)
    }
    return if (hours.map { it.at }.toSet().size == hours.size) hours else emptyList()
}

@Composable
private fun WindowCurve(record: PeriodRecord, forecast: Forecast?) {
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val left = (42 + 23 * (scale - 1)).dp
    val bottom = (23 * scale).dp
    val points = record.curve.filter { !it.at.isBefore(record.start) && !it.at.isAfter(record.end) }.sortedBy { it.at }
    val projection = forecast?.window.orEmpty().takeIf { line ->
        line.size > 1 && line.first().at >= record.start && line.first().at < record.end &&
            kotlin.math.abs(line.first().remaining - record.remaining) < .5
    }.orEmpty()
    val exhausted = if (projection.isNotEmpty() && forecast?.burnRate != null)
        exhaustionAt(projection.first().remaining, forecast.burnRate.creditsPerHour, projection.first().at, record.end) else null
    val endLabel = if (projection.isEmpty()) null else if (exhausted != null && exhausted < record.end)
        "预计 " + Format.hm(exhausted) + " 用完" else "预计剩 " + (projection.last().remaining / record.capacity * 100).roundToInt() + "%"
    val basis = if (projection.isEmpty() || forecast?.burnRate == null) null else
        if (forecast.burnRate.source == RateSource.HISTORY) "按近期速度" else "按当前速度"
    val twoLabelRows = scale >= 1.5f && basis != null && endLabel != null
    val top = (18 * scale + if (twoLabelRows) 12 * scale else 0f).dp
    val chartHeight = (146 + 50 * (scale - 1) + if (twoLabelRows) 18 * scale else 0f).dp
    val span = Duration.between(record.start, record.end).toMillis().coerceAtLeast(1).toFloat()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 24.dp).clip(RoundedCornerShape(12.dp))
        .background(colors.fillTile).padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 2.dp)
        .height(chartHeight)
        .semantics { contentDescription = "5 小时剩余额度曲线" }) {
        Canvas(Modifier.fillMaxSize().padding(start = left, top = top, bottom = bottom)) {
            drawRect(colors.warningWash, topLeft = Offset(0f, size.height * .7f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * .15f))
            drawRect(colors.dangerWash, topLeft = Offset(0f, size.height * .85f),
                size = androidx.compose.ui.geometry.Size(size.width, size.height * .15f))
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            listOf(0f, .5f, 1f).forEach { y ->
                drawLine(colors.lineFocus, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx(), pathEffect = dash)
            }
            fun x(at: Instant) = (Duration.between(record.start, at).toMillis() / span).coerceIn(0f, 1f) * size.width
            fun y(value: Double) = (1f - (value / record.capacity.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)) * size.height
            if (projection.isNotEmpty()) {
                val fromX = x(projection.first().at)
                drawRect(colors.series1.copy(alpha = .07f), topLeft = Offset(fromX, 0f),
                    size = androidx.compose.ui.geometry.Size(size.width - fromX, size.height))
            }
            if (points.size > 1) {
                val path = Path()
                points.forEachIndexed { i, point -> if (i == 0) path.moveTo(x(point.at), y(point.remaining)) else path.lineTo(x(point.at), y(point.remaining)) }
                drawPath(path, colors.series1, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
            points.lastOrNull()?.let { last ->
                val px = x(last.at)
                if (record.inProgress) drawLine(colors.textSecondary.copy(alpha = .45f), Offset(px, 0f), Offset(px, size.height), 1.dp.toPx())
                drawCircle(colors.series1, radius = 3.dp.toPx(), center = Offset(px, y(last.remaining)))
            }
            if (projection.isNotEmpty()) {
                val line = if (exhausted == null) projection else projection.takeWhile { it.at < exhausted } +
                    io.github.chhsiching.glmquotanotify.forecast.ForecastPoint(exhausted, 0.0)
                val path = Path()
                line.forEachIndexed { i, point -> if (i == 0) path.moveTo(x(point.at), y(point.remaining)) else path.lineTo(x(point.at), y(point.remaining)) }
                drawPath(path, colors.series1, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.5.dp.toPx(), 5.dp.toPx()))))
                line.lastOrNull()?.let { drawCircle(colors.series1, radius = 3.5.dp.toPx(), center = Offset(x(it.at), y(it.remaining))) }
            }
        }
        val micro = GqnTheme.type.micro.copy(fontWeight = FontWeight.Normal)
        val axisTop = if (twoLabelRows) (top.value - 9 * scale).dp else (12 * scale).dp
        val axisMiddleOffset = if (twoLabelRows) ((top.value - bottom.value) / 2).dp else 0.dp
        Text("100%", Modifier.align(Alignment.TopStart).widthIn(min = left - 6.dp).padding(top = axisTop),
            style = micro, color = colors.textSecondary, textAlign = TextAlign.Right)
        Text("50%", Modifier.align(Alignment.CenterStart).offset(y = axisMiddleOffset).widthIn(min = left - 6.dp),
            style = micro, color = colors.textSecondary, textAlign = TextAlign.Right)
        Text("0", Modifier.align(Alignment.BottomStart).widthIn(min = left - 6.dp).padding(bottom = (15 * scale).dp),
            style = micro, color = colors.textSecondary, textAlign = TextAlign.Right)
        if (!record.inProgress) {
            Text("重置时剩 " + Format.num(record.remaining) + " 积分", Modifier.align(Alignment.TopEnd), style = micro, color = colors.textSecondary)
        }
        basis?.let { Text(it, Modifier.align(Alignment.TopStart).padding(start = left), style = micro, color = colors.textSecondary) }
        endLabel?.let { Text(it, Modifier.align(Alignment.TopEnd).padding(top = if (twoLabelRows) (14 * scale).dp else 0.dp),
            style = micro, color = colors.textSecondary) }
        Row(Modifier.align(Alignment.BottomEnd).fillMaxWidth().padding(start = left), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Format.hm(record.start), style = micro, color = colors.textSecondary)
            Text(Format.hm(record.end) + " 重置", style = micro, color = colors.textSecondary)
        }
        if (scale < 1.4f) {
            var tick = record.start.atZone(DISPLAY_ZONE).withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant()
            while (tick < record.end) {
                val fraction = Duration.between(record.start, tick).toMillis() / span
                val x = left.value + (maxWidth - left).value * fraction
                if (x > left.value + 44 && x < maxWidth.value - 94) {
                    Text(Format.hm(tick), Modifier.align(Alignment.BottomStart).offset(x = (x - 16).dp),
                        style = micro, color = colors.textSecondary)
                }
                tick = tick.plusSeconds(3600)
            }
        }
    }
}

@Composable
private fun DetailHeading(text: String) {
    Text(text, Modifier.padding(top = 24.dp, bottom = 8.dp), style = GqnTheme.type.heading.copy(fontWeight = FontWeight.Normal),
        color = GqnTheme.colors.textPrimary)
}

@Composable
private fun FactCard(rows: List<Pair<String, String>>) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = .5f + .5f * LocalDensity.current.fontScale
    RecordCard {
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowRule))
            val density = LocalDensity.current
            val textMeasure = rememberTextMeasurer()
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val innerWidth = maxWidth - 32.dp
                val valueWidth = with(density) { textMeasure.measure(AnnotatedString(value), style = type.body).size.width.toDp() }
                val labelWidth = minOf(innerWidth, (160 * density.fontScale).dp)
                if (labelWidth + 16.dp + valueWidth > innerWidth) {
                    Column(Modifier.fillMaxWidth().heightIn(min = (48 * spacing).dp)
                        .padding(horizontal = 16.dp, vertical = (8 * spacing).dp)) {
                        Text(label, style = type.body, color = colors.textPrimary)
                        Text(value, Modifier.fillMaxWidth().padding(top = 4.dp), style = type.body,
                            color = colors.textSecondary, textAlign = TextAlign.Right)
                    }
                } else {
                    Row(Modifier.fillMaxWidth().heightIn(min = (48 * spacing).dp)
                        .padding(horizontal = 16.dp, vertical = (8 * spacing).dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f), style = type.body, color = colors.textPrimary)
                        Text(value, style = type.body, color = colors.textSecondary, textAlign = TextAlign.Right)
                    }
                }
            }
        }
    }
}

private data class CycleDay(val date: LocalDate, val credits: Double)

private fun cycleDays(detail: UsageDetail, record: PeriodRecord): List<CycleDay> {
    if (detail.xTime.isEmpty() || detail.perModel.isEmpty()) return emptyList()
    val series = detail.perModel.map { it.series["totalCreditsUsage"] }
    if (series.any { it == null || it.size != detail.xTime.size }) return emptyList()
    val start = record.start.atZone(DISPLAY_ZONE).toLocalDate()
    val end = record.end.atZone(DISPLAY_ZONE).toLocalDate()
    val dates = detail.xTime.map { raw -> runCatching { LocalDate.parse(raw.take(10)) }.getOrNull() }
    if (dates.any { it == null } || dates.filterNotNull().toSet().size != dates.size) return emptyList()
    if (series.any { values -> values!!.any { it == null || !it.isFinite() || it < 0 } }) return emptyList()
    return dates.mapIndexedNotNull { index, value ->
        val date = value ?: return@mapIndexedNotNull null
        if (date.isBefore(start) || date.isAfter(end)) return@mapIndexedNotNull null
        CycleDay(date, series.sumOf { it!![index]!! })
    }
}

@Composable
private fun DailyCreditChart(days: List<CycleDay>, inProgress: Boolean) {
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val max = (days.maxOfOrNull { it.credits } ?: 0.0).coerceAtLeast(1.0)
    val line = colors.lineFocus
    val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    Column(Modifier.fillMaxWidth().padding(top = 24.dp).semantics { contentDescription = "每日消耗" }) {
        Text(compact(max) + " 积分", style = GqnTheme.type.micro.copy(fontWeight = FontWeight.Normal), color = colors.textSecondary)
        Row(Modifier.fillMaxWidth().height((128 + 16 * (scale - 1)).dp).drawBehind {
            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
            listOf(0f, .5f, 1f).forEach { y ->
                drawLine(line, Offset(0f, size.height * y), Offset(size.width, size.height * y), 1.dp.toPx(), pathEffect = dash)
            }
        }, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { index, day ->
                val label = names[day.date.dayOfWeek.value - 1]
                Box(Modifier.weight(1f).fillMaxHeight().semantics {
                    contentDescription = label + "，" + Format.num(day.credits) + " 积分"
                }, contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.widthIn(max = 24.dp).fillMaxWidth()
                        .height(((128 + 16 * (scale - 1)) * (day.credits / max)).toFloat().dp)
                        .alpha(if (inProgress && index == days.lastIndex) .55f else 1f)
                        .clip(if (day.credits >= max) RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp) else RoundedCornerShape(0.dp))
                        .background(if (inProgress) colors.series2 else colors.series1))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEachIndexed { index, day ->
                if (scale < 1.4f || days.size <= 7 || index == 0 || index == days.lastIndex || index % 2 == 0) {
                    Text(names[day.date.dayOfWeek.value - 1], style = GqnTheme.type.micro.copy(fontWeight = FontWeight.Normal), color = colors.textSecondary)
                }
            }
        }
    }
}
