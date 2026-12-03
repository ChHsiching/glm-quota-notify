package io.github.chhsiching.glmquotanotify.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.plan.PlanScene
import io.github.chhsiching.glmquotanotify.plan.PlanWay
import io.github.chhsiching.glmquotanotify.plan.SpendMethod
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Instant

private const val HOUR_MS = 3_600_000.0
private data class PlotPoint(val time: Double, val fraction: Double)

/** Names the actual spend, including the selected kind when it is weekly-limited. */
internal fun planWayTitle(scene: PlanScene, way: PlanWay): String {
    val at = way.usedAt ?: return "不使用重置额度"
    val time = Instant.ofEpochMilli(at.toLong())
    val now = Instant.ofEpochMilli(scene.now.toLong())
    val target = when {
        way.kind == ResetKind.WEEK -> "本周额度"
        scene.weeklyRemaining < scene.windowCapacity - scene.windowRemaining -> " 5 小时额度"
        else -> ""
    }
    val first = way.firstSpend
    return when {
        at <= scene.now + 1 -> "现在重置$target"
        first?.method == SpendMethod.EXPIRY -> Format.hm(time) + when { way.kind == ResetKind.WEEK -> " 过期前使用本周重置额度"; target.isNotEmpty() -> " 过期前使用 5 小时重置额度"; else -> " 过期前使用" }
        first?.method == SpendMethod.BOUNDARY -> "等到 ${Format.whenText(time, now)} 再重置$target"
        first != null && first.refreshes > 0 -> {
            val refresh = if (way.kind == ResetKind.WEEK) scene.weeklyRefresh else scene.windowRefresh
            if (refresh == null) "${Format.whenText(time, now)} 用完后重置$target"
            else "等到 ${Format.whenText(Instant.ofEpochMilli(refresh.toLong()), now)} 刷新，用完后重置$target"
        }
        else -> "${Format.whenText(time, now)} 用完后重置$target"
    }
}

/** Keep the model's vertical refresh/spend jumps and the flat intervals when work is blocked. */
private fun planPoints(scene: PlanScene, way: PlanWay, end: Double): List<PlotPoint> {
    fun share(window: Double, weekly: Double): Double = if (way.kind == ResetKind.WEEK)
        weekly / scene.weeklyCapacity else minOf(window, weekly) / scene.windowCapacity
    data class Interval(val from: Double, val to: Double, val before: Double?, val after: Double?)
    val intervals = way.segments.map { Interval(it.from, it.to, share(it.windowBefore, it.weeklyBefore), share(it.windowAfter, it.weeklyAfter)) } +
        way.waits.map { Interval(it.from, it.to, null, null) }
    val points = mutableListOf(PlotPoint(scene.now, share(scene.windowRemaining, scene.weeklyRemaining)))
    var value = points.first().fraction
    var last = scene.now
    for (interval in intervals.sortedBy { it.from }) {
        if (interval.from > end) break
        if (interval.to < scene.now) continue
        val from = maxOf(interval.from, scene.now)
        if (from > last) points += PlotPoint(from, value)
        val before = interval.before ?: value
        val after = interval.after ?: before
        val originalDuration = interval.to - interval.from
        fun at(t: Double) = if (originalDuration <= 0) after else before + (after - before) * ((t - interval.from) / originalDuration).coerceIn(0.0, 1.0)
        val clippedEnd = minOf(interval.to, end)
        points += PlotPoint(from, at(from))
        points += PlotPoint(clippedEnd, at(clippedEnd))
        value = at(clippedEnd)
        last = clippedEnd
        if (last >= end) break
    }
    if (last < end) points += PlotPoint(end, value)
    return points
}

@Composable
internal fun ResetPlanChart(scene: PlanScene, ways: List<PlanWay>, titles: List<String>) {
    if (ways.isEmpty()) return
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val weekly = ways.first().kind == ResetKind.WEEK
    val end = if (weekly) scene.weeklyRefresh else scene.now + 24 * HOUR_MS
    if (end <= scene.now) return
    val fs = 12 * scale
    val x0 = 10 + 2.7f * fs
    val x1 = 330f
    val y0 = fs + 4
    val plot = 100 + 20 * (scale - 1)
    val y1 = y0 + plot
    val axis = y1 + fs + 2
    val height = axis + 8
    val desc = (if (ways.size > 1) "两种用法下的剩余额度，" else "当前用法下的剩余额度，") + titles.joinToString("和")
    val startInstant = Instant.ofEpochMilli(scene.now.toLong())
    val endInstant = Instant.ofEpochMilli(end.toLong())
    val lines = ways.map { planPoints(scene, it, end) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(12.dp))
        .background(colors.fillTile).padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 2.dp)) {
        Canvas(Modifier.fillMaxWidth().height((maxWidth.value * height / 336f).dp).semantics { contentDescription = desc }) {
            val unit = size.width / 336f
            fun x(time: Double) = x0 + ((time - scene.now) / (end - scene.now)).toFloat() * (x1 - x0)
            fun y(fraction: Double) = y1 - fraction.coerceIn(0.0, 1.0).toFloat() * plot
            listOf(0f, .5f, 1f).forEach { f ->
                val yy = y0 + plot * f
                drawLine(colors.lineFocus, Offset(x0 * unit, yy * unit), Offset(x1 * unit, yy * unit), unit,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * unit, 3 * unit)))
            }
            lines.forEachIndexed { index, points ->
                val path = Path()
                points.forEachIndexed { i, p ->
                    if (i == 0) path.moveTo(x(p.time) * unit, y(p.fraction) * unit)
                    else path.lineTo(x(p.time) * unit, y(p.fraction) * unit)
                }
                drawPath(path, if (index == 0) colors.series1 else colors.series2,
                    style = Stroke(width = 2 * unit, cap = StrokeCap.Round,
                        pathEffect = if (index == 0) null else PathEffect.dashPathEffect(floatArrayOf(5 * unit, 4 * unit))))
            }
            drawIntoCanvas { canvas ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT; textSize = fs * unit; color = colors.textSecondary.toArgb() }
                fun label(text: String, px: Float, py: Float, align: Paint.Align = Paint.Align.LEFT) {
                    paint.textAlign = align
                    canvas.nativeCanvas.drawText(text, px * unit, py * unit, paint)
                }
                label("100%", x0 - 6, y0 + 4, Paint.Align.RIGHT)
                label("50%", x0 - 6, y0 + plot / 2 + 4, Paint.Align.RIGHT)
                label("0", x0 - 6, y1 + 4, Paint.Align.RIGHT)
                val startLabel = Format.hm(startInstant)
                val endLabel = if (weekly) Format.whenText(endInstant, startInstant) else Format.hm(endInstant)
                label(startLabel, x0, axis)
                label(endLabel, x1, axis, Paint.Align.RIGHT)
                var tick = if (weekly) startInstant.atZone(DISPLAY_ZONE).toLocalDate().plusDays(1).atStartOfDay(DISPLAY_ZONE).toInstant()
                    else startInstant.plusSeconds(6 * 3600)
                var left = x0 + paint.measureText(startLabel) / unit + 8
                val right = x1 - paint.measureText(endLabel) / unit - 8
                val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
                while (tick < endInstant && endInstant.epochSecond - tick.epochSecond > 3 * 3600) {
                    val name = if (weekly) weekdays[tick.atZone(DISPLAY_ZONE).dayOfWeek.value - 1] else Format.hm(tick)
                    val tx = x(tick.toEpochMilli().toDouble())
                    val width = paint.measureText(name) / unit
                    if (tx - width / 2 > left && tx + width / 2 < right) {
                        label(name, tx, axis, Paint.Align.CENTER)
                        left = tx + width / 2 + 8
                    }
                    tick = tick.plusSeconds(if (weekly) 24 * 3600L else 6 * 3600L)
                }
            }
        }
    }
}
