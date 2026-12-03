package io.github.chhsiching.glmquotanotify.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.forecast.creditPrice
import io.github.chhsiching.glmquotanotify.forecast.ForecastPoint
import io.github.chhsiching.glmquotanotify.forecast.exhaustionAt
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.statistics.periodReadings
import io.github.chhsiching.glmquotanotify.statistics.periodRecords
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private data class Curve(
    val start: Instant,
    val reset: Instant,
    val asOf: Instant,
    val capacity: Double,
    val history: List<List<ForecastPoint>>,
    val forecast: List<ForecastPoint>,
    val weekly: Boolean,
    val missingHistory: Boolean = false,
)

private fun sampledHistory(segments: List<List<ForecastPoint>>, stepSeconds: Long): List<List<ForecastPoint>> =
    segments.map { segment ->
        segment.filterIndexed { index, point ->
            index == 0 || index == segment.lastIndex ||
                point.at.epochSecond / stepSeconds != segment[index + 1].at.epochSecond / stepSeconds
        }
    }
private fun windowCurve(model: AppModel): Curve? {
    val allowance = model.allowances?.fiveHour ?: return null
    val reset = allowance.resetTime ?: return null
    val capacity = allowance.usage?.takeIf { it > 0 } ?: return null
    val asOf = model.refreshedAt ?: return null
    val start = reset.minusSeconds(5 * 3600)
    if (asOf < start) return null
    val readings = model.recentSamples.mapNotNull { sample ->
        val row = sample.allowances?.fiveHour ?: return@mapNotNull null
        val left = Format.remaining(row) ?: return@mapNotNull null
        if (row.resetTime != reset || sample.fetchedAt < start || sample.fetchedAt > asOf) return@mapNotNull null
        ForecastPoint(sample.fetchedAt, left.coerceIn(0.0, capacity))
    }.distinctBy { it.at }.sortedBy { it.at }
    val segments = mutableListOf<MutableList<ForecastPoint>>()
    readings.forEach { point ->
        val last = segments.lastOrNull()?.lastOrNull()
        if (last == null || Duration.between(last.at, point.at) > Duration.ofMinutes(30)) {
            segments.add(mutableListOf(point))
        } else segments.last().add(point)
    }
    val source = if (!model.stale && model.refused == null && reset > model.serverNow &&
        (Format.remaining(allowance) ?: 0.0) > 0)
        model.forecast?.window.orEmpty() else emptyList()
    val projection = mutableListOf<ForecastPoint>()
    for (point in source) {
        if (projection.isNotEmpty() && point.remaining <= 0) {
            val previous = projection.last()
            val rate = model.forecast?.burnRate?.creditsPerHour ?: 0.0
            val at = exhaustionAt(previous.remaining, rate, previous.at, point.at) ?: point.at
            projection += ForecastPoint(at, 0.0)
            break
        }
        projection += point
    }
    return Curve(start, reset, asOf.coerceAtMost(reset), capacity, sampledHistory(segments, 600), projection, false)
}

private fun weeklyCurve(model: AppModel): Curve? {
    val allowance = model.allowances?.weekly ?: return null
    val reset = allowance.resetTime ?: return null
    val capacity = allowance.usage?.takeIf { it > 0 } ?: return null
    val remaining = Format.remaining(allowance) ?: return null
    val asOf = model.refreshedAt ?: return null
    val start = reset.minusSeconds(7 * 24 * 3600L)
    val cutoff = asOf.minusSeconds(7 * 24 * 3600L)
    // Use the same period boundaries as the records view so a corrected reset time
    // does not erase readings from the active cycle. Samples are already account-scoped
    // and limited to the recent seven days by the monitor.
    val readings = model.recentSamples.flatMap { it.periodReadings() }
        .filter { it.kind == PeriodKind.WEEKLY && it.at <= asOf }
        .distinctBy { it.at }.sortedBy { it.at }
    val records = periodRecords(readings, asOf).filter { it.kind == PeriodKind.WEEKLY }
    val capacities = readings.associate { it.at to it.capacity }
    val seconds = Array(2) { DoubleArray(24) }
    val standardCredits = Array(2) { DoubleArray(24) }
    records.forEach { record -> record.curve.zipWithNext().forEach interval@ { (a, b) ->
        val duration = Duration.between(a.at, b.at).toMillis() / 1000.0
        val spent = a.remaining - b.remaining
        if (duration <= 0 || duration > 1800 || b.at <= cutoff ||
            capacities[a.at] != capacities[b.at] || spent < 0) return@interval
        var at = maxOf(a.at, cutoff)
        while (at < b.at) {
            val local = at.atZone(DISPLAY_ZONE)
            val nextHour = local.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
            val end = minOf(nextHour, b.at)
            val part = Duration.between(at, end).toMillis() / 1000.0
            val day = if (local.dayOfWeek.value >= 6) 1 else 0
            seconds[day][local.hour] += part
            standardCredits[day][local.hour] += spent * part / duration / creditPrice(at)
            at = end
        }
    } }
    val missing = seconds.any { day -> day.any { it < 3600.0 } }
    val history = mutableListOf<MutableList<ForecastPoint>>()
    records.firstOrNull { it.end == reset }?.curve.orEmpty().forEach { reading ->
        val point = ForecastPoint(reading.at, reading.remaining.coerceIn(0.0, capacity))
        val last = history.lastOrNull()?.lastOrNull()
        if (last == null || Duration.between(last.at, point.at) > Duration.ofMinutes(30))
            history.add(mutableListOf(point)) else history.last().add(point)
    }
    val forecast = mutableListOf<ForecastPoint>()
    if (!missing && !model.stale && model.refused == null && reset > model.serverNow && remaining > 0) {
        var at = asOf
        var left = remaining
        forecast += ForecastPoint(at, left)
        while (at < reset && left > 0) {
            val local = at.atZone(DISPLAY_ZONE)
            val day = if (local.dayOfWeek.value >= 6) 1 else 0
            val hour = local.hour
            val nextHour = local.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
            val end = minOf(nextHour, reset)
            val duration = Duration.between(at, end).toMillis().toDouble()
            val rate = standardCredits[day][hour] * 3600.0 / seconds[day][hour] * creditPrice(at)
            val spent = rate * duration / 3600000.0
            if (spent >= left && spent > 0) {
                at = at.plusMillis((duration * left / spent).toLong())
                left = 0.0
            } else {
                at = end
                left -= spent
            }
            forecast += ForecastPoint(at, left)
        }
    }
    return Curve(start, reset, asOf.coerceAtMost(reset), capacity, sampledHistory(history, 3600), forecast, true, missing)
}

private fun weekday(at: Instant): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[at.atZone(DISPLAY_ZONE).dayOfWeek.value - 1]
private fun curveEndLabel(curve: Curve): String {
    val last = curve.forecast.lastOrNull() ?: return if (curve.history.lastOrNull()?.lastOrNull()?.remaining == 0.0) "已用完" else ""
    return if (last.remaining <= 0 && last.at < curve.reset) "预计 ${if (curve.weekly) weekday(last.at) + " " else ""}${Format.hm(last.at)} 用完"
        else "预计剩 ${(last.remaining / curve.capacity * 100).roundToInt()}%"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllowanceCurve(model: AppModel, defaultWeek: Boolean) {
    var chosen by remember(model.account) { mutableStateOf<Boolean?>(null) }
    val weekly = chosen ?: defaultWeek
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val spacing = .5f + .5f * scale
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text("剩余额度", style = GqnTheme.type.heading, color = colors.textPrimary)
            Row(Modifier.clip(CircleShape).background(colors.fill).padding(2.dp)) {
                listOf("5 小时", "每周").forEachIndexed { index, title ->
                    val selected = (index == 1) == weekly
                    Box(Modifier.clip(CircleShape).background(if (selected) colors.page else Color.Transparent)
                        .selectable(selected, role = Role.RadioButton) { chosen = index == 1 }
                        .height((28 * spacing).dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(title, style = GqnTheme.type.body, color = if (selected) colors.textPrimary else colors.textSecondary)
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.fillTile).padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 2.dp)) {
            val expired = (if (weekly) model.allowances?.weekly?.resetTime else model.allowances?.fiveHour?.resetTime)
                ?.let { model.serverNow >= it } ?: false
            val curve = remember(weekly, model.recentSamples, model.allowances, model.forecast, model.refreshedAt,
                model.stale, model.refused, expired) {
                if (weekly) weeklyCurve(model) else windowCurve(model)
            }
            if (curve != null) Column {
                CurvePlot(curve, scale)
                if (curve.weekly && curve.missingHistory && (model.allowances?.weekly?.let(Format::remaining) ?: 0.0) > 0) Column(Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("按近 7 天各时段的用量", style = GqnTheme.type.body, color = colors.textSecondary)
                    Text("暂无", style = GqnTheme.type.body, color = colors.textSecondary)
                }
            } else Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (weekly) Text("按近 7 天各时段的用量", style = GqnTheme.type.body, color = colors.textSecondary)
                Text(if (!weekly && model.allowances?.fiveHour?.resetTime == null) "首次请求后开始计时" else "暂无",
                    style = GqnTheme.type.body, color = colors.textSecondary)
            }
        }
    }
}

private data class Crossing(val percent: Int, val at: Instant)

private fun crossings(curve: Curve): List<Crossing> = listOf(30, 15).mapNotNull { percent ->
    val level = curve.capacity * percent / 100.0
    val pair = curve.forecast.zipWithNext().firstOrNull { (a, b) -> a.remaining > level && b.remaining <= level }
        ?: return@mapNotNull null
    val (a, b) = pair
    val fraction = (a.remaining - level) / (a.remaining - b.remaining)
    val time = a.at.plusMillis((Duration.between(a.at, b.at).toMillis() * fraction).toLong())
    Crossing(percent, time)
}
private data class CurveReading(val at: Instant, val left: Double, val label: String)

private fun readCurve(curve: Curve, fraction: Float): CurveReading? {
    val span = Duration.between(curve.start, curve.reset).toMillis()
    val at = curve.start.plusMillis((span * fraction.coerceIn(0f, 1f)).toLong())
    val line = if (at > curve.asOf) curve.forecast else curve.history.firstOrNull { segment ->
        segment.isNotEmpty() && at >= segment.first().at && at <= segment.last().at
    }.orEmpty()
    if (line.isEmpty() || at < line.first().at) return null
    val left = if (at > line.last().at) {
        if (at > curve.asOf && line.last().remaining <= 0) 0.0 else return null
    } else {
        val pair = line.zipWithNext().firstOrNull { (a, b) -> at >= a.at && at <= b.at }
        if (pair == null) line.firstOrNull { it.at == at }?.remaining ?: return null else {
            val (a, b) = pair
            val duration = Duration.between(a.at, b.at).toMillis()
            val f = if (duration == 0L) 1.0 else Duration.between(a.at, at).toMillis().toDouble() / duration
            a.remaining + (b.remaining - a.remaining) * f
        }
    }
    val label = (if (curve.weekly) weekday(at) + " " else "") + Format.hm(at) +
        " 剩 ${(left / curve.capacity * 100).roundToInt()}%"
    return CurveReading(at, left, label)
}
@Composable
private fun CurvePlot(curve: Curve, textScale: Float) {
    val colors = GqnTheme.colors
    val series = if (curve.weekly) colors.series2 else colors.series1
    val label = curveEndLabel(curve)
    val marks = crossings(curve)
    val basis = if (curve.weekly && curve.forecast.isNotEmpty()) "按近 7 天各时段的用量" else ""
    val desc = (if (curve.weekly) "每周" else "5 小时") + "剩余额度曲线" +
        (if (label.isNotEmpty()) "，$label" else "") +
        (if (basis.isNotEmpty()) "，$basis" else "") +
        marks.joinToString("") { "，${it.percent}% ${if (curve.weekly) weekday(it.at) + " " else ""}${Format.hm(it.at)}" }
    var reading by remember(curve) { mutableStateOf<CurveReading?>(null) }
    val fs = 12f * textScale
    val x0 = 10f + 2.7f * fs
    val x1 = 330f
    val measure = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = fs; typeface = Typeface.DEFAULT }
    val rows = if (basis.isNotEmpty() && measure.measureText(basis) + 12 + measure.measureText(label) > x1 - x0) 2 else 1
    val y0 = fs * 1.3f * rows + 2f
    val plot = 100f + 20f * (textScale - 1f)
    val y1 = y0 + plot
    val axis = y1 + fs + 2f
    val height = axis + 8f
    val span = Duration.between(curve.start, curve.reset).toMillis().toDouble()
    fun xpos(at: Instant): Float = x0 + (x1 - x0) * (Duration.between(curve.start, at).toMillis() / span).toFloat().coerceIn(0f, 1f)
    fun ypos(left: Double): Float = y1 - plot * (left / curve.capacity).toFloat().coerceIn(0f, 1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height((maxWidth.value * height / 336f).dp)
            .pointerInput(curve) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun update(x: Float) {
                        val chartX = x / size.width * 336f
                        reading = readCurve(curve, (chartX - x0) / (x1 - x0))
                    }
                    update(down.position.x)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.position - down.position
                        if (kotlin.math.abs(delta.y) > viewConfiguration.touchSlop &&
                            kotlin.math.abs(delta.y) > kotlin.math.abs(delta.x)) break
                        if (kotlin.math.abs(delta.x) > viewConfiguration.touchSlop) {
                            update(change.position.x)
                            change.consume()
                        }
                    }
                    reading = null
                }
            }
            .semantics { contentDescription = desc; reading?.let { stateDescription = it.label } }) {
            val unit = size.width / 336f
            fun off(x: Float, y: Float) = Offset(x * unit, y * unit)
            fun line(color: Color, xA: Float, yA: Float, xB: Float, yB: Float, dashed: Boolean = false) {
                drawLine(color, off(xA, yA), off(xB, yB), unit,
                    pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(3 * unit, 3 * unit)) else null)
            }
            drawRect(colors.warningWash, off(x0, ypos(curve.capacity * .30)), Size((x1 - x0) * unit, plot * .15f * unit))
            drawRect(colors.dangerWash, off(x0, ypos(curve.capacity * .15)), Size((x1 - x0) * unit, plot * .15f * unit))
            listOf(0f, .5f, 1f).forEach { line(colors.lineFocus, x0, y0 + plot * it, x1, y0 + plot * it, true) }
            if (curve.forecast.isNotEmpty()) {
                val nowX = xpos(curve.asOf)
                drawRect(series.copy(alpha = .07f), off(nowX, y0), Size((x1 - nowX) * unit, plot * unit))
            }
            fun path(points: List<ForecastPoint>, dotted: Boolean) {
                if (points.size < 2) return
                val p = Path()
                points.forEachIndexed { index, point ->
                    if (index == 0) p.moveTo(xpos(point.at) * unit, ypos(point.remaining) * unit)
                    else p.lineTo(xpos(point.at) * unit, ypos(point.remaining) * unit)
                }
                drawPath(p, series, style = Stroke(2 * unit, cap = StrokeCap.Round,
                    pathEffect = if (dotted) PathEffect.dashPathEffect(floatArrayOf(1.5f * unit, 5 * unit)) else null))
            }
            curve.history.forEach { path(it, false) }
            val latest = curve.history.lastOrNull()?.lastOrNull()
            if (latest != null) {
                line(colors.textSecondary.copy(alpha = .45f), xpos(curve.asOf), y0, xpos(curve.asOf), y1)
                drawCircle(series, 3 * unit, off(xpos(latest.at), ypos(latest.remaining)))
            }
            path(curve.forecast, true)
            curve.forecast.lastOrNull()?.let { end ->
                drawCircle(if (end.remaining <= 0 && end.at < curve.reset) colors.warningText else series,
                    3.5f * unit, off(xpos(end.at), ypos(end.remaining)))
            }
            drawIntoCanvas { canvas ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT; textSize = fs * unit; color = colors.textSecondary.toArgb() }
                fun text(value: String, x: Float, y: Float, align: Paint.Align = Paint.Align.LEFT) {
                    paint.textAlign = align
                    canvas.nativeCanvas.drawText(value, x * unit, y * unit, paint)
                }
                text("100%", x0 - 6, y0 + 4, Paint.Align.RIGHT)
                text("50%", x0 - 6, y0 + plot * .5f + 4, Paint.Align.RIGHT)
                text("0", x0 - 6, y1 + 4, Paint.Align.RIGHT)
                val start = if (curve.weekly) weekday(curve.start) else Format.hm(curve.start)
                val reset = (if (curve.weekly) weekday(curve.reset) + " " else "") + Format.hm(curve.reset) + " 重置"
                text(start, x0, axis)
                text(reset, x1, axis, Paint.Align.RIGHT)
                val startEdge = x0 + paint.measureText(start) / unit + 5
                val resetEdge = x1 - paint.measureText(reset) / unit - 5
                var edge = startEdge
                var tick = if (curve.weekly) curve.start.atZone(DISPLAY_ZONE).toLocalDate().plusDays(1).atStartOfDay(DISPLAY_ZONE).toInstant()
                    else curve.start.atZone(DISPLAY_ZONE).truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()
                while (tick < curve.reset) {
                    val name = if (curve.weekly) weekday(tick) else Format.hm(tick)
                    val width = paint.measureText(name) / unit
                    val x = xpos(tick)
                    if (x - width / 2 > edge && x + width / 2 < resetEdge) {
                        text(name, x, axis, Paint.Align.CENTER)
                        edge = x + width / 2 + 5
                    }
                    tick = tick.plusSeconds(if (curve.weekly) 24 * 3600L else 3600L)
                }
                val labelAlpha = if (reading == null) 1f else .25f
                if (basis.isNotEmpty()) {
                    paint.color = colors.textSecondary.copy(alpha = labelAlpha).toArgb()
                    text(basis, x0, fs)
                }
                if (label.isNotEmpty()) {
                    val endColor = if (curve.forecast.lastOrNull()?.let { it.remaining <= 0 && it.at < curve.reset } == true)
                        colors.warningText else colors.textSecondary
                    paint.color = endColor.copy(alpha = labelAlpha).toArgb()
                    text(label, x1, fs + (rows - 1) * fs * 1.3f, Paint.Align.RIGHT)
                }
                paint.color = colors.textSecondary.copy(alpha = labelAlpha).toArgb()
                val occupied = mutableListOf<androidx.compose.ui.geometry.Rect>()
                fun plotLabel(value: String, pointX: Float, preferredY: Float): androidx.compose.ui.geometry.Rect? {
                    val width = paint.measureText(value) / unit
                    val ascent = paint.ascent() / unit
                    val descent = paint.descent() / unit
                    val minY = y0 - ascent
                    val maxY = y1 - descent
                    val lineHeight = descent - ascent + 3
                    val futureLeft = xpos(curve.asOf) + 2
                    val minLeft = if (x1 - futureLeft >= width) futureLeft else x0
                    val positions = listOf(pointX + 5, pointX - width - 5, minLeft, x1 - width)
                        .map { it.coerceIn(minLeft, (x1 - width).coerceAtLeast(minLeft)) }.distinct()
                    val levels = listOf(preferredY, preferredY - lineHeight, preferredY + lineHeight, minY, maxY)
                        .map { it.coerceIn(minY, maxY) }.distinct()
                    fun crossesForecast(box: androidx.compose.ui.geometry.Rect): Boolean =
                        curve.forecast.zipWithNext().any { (a, b) ->
                            val ax = xpos(a.at)
                            val bx = xpos(b.at)
                            val left = maxOf(box.left - 2, ax)
                            val right = minOf(box.right + 2, bx)
                            if (left > right) false else {
                                val ay = ypos(a.remaining)
                                val by = ypos(b.remaining)
                                fun at(x: Float) = if (bx == ax) ay else ay + (by - ay) * (x - ax) / (bx - ax)
                                minOf(at(left), at(right)) <= box.bottom + 2 &&
                                    maxOf(at(left), at(right)) >= box.top - 2
                            }
                        }
                    for (baseline in levels) for (left in positions) {
                        val box = androidx.compose.ui.geometry.Rect(left, baseline + ascent, left + width, baseline + descent)
                        if (box.right > x1 || occupied.any { other ->
                                box.left < other.right + 4 && other.left < box.right + 4 &&
                                    box.top < other.bottom + 2 && other.top < box.bottom + 2
                            }) continue
                        if (crossesForecast(box)) {
                            val color = paint.color
                            paint.color = colors.fillTile.compositeOver(colors.page).copy(alpha = labelAlpha).toArgb()
                            paint.style = Paint.Style.STROKE
                            paint.strokeWidth = 3 * unit
                            paint.strokeJoin = Paint.Join.ROUND
                            text(value, left, baseline)
                            paint.style = Paint.Style.FILL
                            paint.color = color
                        }
                        text(value, left, baseline)
                        occupied += box
                        return box
                    }
                    return null
                }
                marks.forEach { mark ->
                    val name = (if (curve.weekly) weekday(mark.at) + " " else "") + Format.hm(mark.at)
                    val px = xpos(mark.at)
                    val py = ypos(curve.capacity * mark.percent / 100.0)
                    plotLabel(name, px, py - 5f)?.let { box ->
                        val ax = px.coerceIn(box.left, box.right)
                        val ay = py.coerceIn(box.top, box.bottom)
                        if (kotlin.math.abs(ax - px) + kotlin.math.abs(ay - py) > 10)
                            line(colors.textSecondary.copy(alpha = .45f * labelAlpha), ax, ay, px, py)
                    }
                }
                curve.forecast.firstOrNull()?.let { first ->
                    plotLabel("预计", xpos(first.at), ypos(first.remaining) - 7f)
                }
                reading?.let { value ->
                    val rx = xpos(value.at)
                    val ry = ypos(value.left)
                    line(colors.textPrimary.copy(alpha = .5f), rx, y0, rx, y1)
                    drawCircle(colors.fillTile, 4 * unit, off(rx, ry))
                    drawCircle(series, 4 * unit, off(rx, ry), style = Stroke(2 * unit))
                    paint.color = colors.textPrimary.toArgb()
                    val width = paint.measureText(value.label) / unit
                    val center = rx.coerceIn((width / 2).coerceAtMost(168f), (336f - width / 2).coerceAtLeast(168f))
                    val baseline = if (ry - 10 - fs * .8f >= 0) ry - 10 else ry + fs + 8
                    text(value.label, center, baseline, Paint.Align.CENTER)
                }
            }
        }
    }
}
