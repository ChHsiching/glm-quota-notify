package io.github.chhsiching.glmquotanotify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.statistics.HourlyDay
import io.github.chhsiching.glmquotanotify.statistics.hourlyDistribution
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatisticsPage(model: AppModel) {
    BackHandler { model.closeStatisticsPage() }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    var record by remember(model.statisticsStartRecord) { mutableStateOf(model.statisticsStartRecord) }
    var kind by remember(model.account) { mutableStateOf(0) }
    var wasteRange by remember(model.account, model.statisticsStartTwelveWeeks) {
        mutableStateOf(if (model.statisticsStartTwelveWeeks) 1 else 0)
    }
    val listScroll = rememberScrollState()
    val selected = model.selectedRecord
    if (selected != null) {
        BackHandler { model.closeRecord() }
        key(selected.kind, selected.start) { RecordDetailPage(model, selected) }
        return
    }
    val range = model.statisticsRange
    Column(Modifier.fillMaxSize().verticalScroll(listScroll).windowInsetsPadding(WindowInsets.navigationBars)) {
        PageHead(title = "统计", onBack = model::closeStatisticsPage,
            titleStart = 16.dp, titleOverlap = (-16 * spacing).dp)
        Column(Modifier.padding(horizontal = 16.dp)) {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StatisticsTab("用量", GqnIcons.Chart, !record) { record = false }
                StatisticsTab("记录", GqnIcons.Clock, record) { record = true }
            }
            Text(if (record) "记录" else "用量", modifier = Modifier.padding(top = 16.dp), style = type.display, color = colors.textPrimary)
            if (record) {
                RecordPage(model, kind, { kind = it }, wasteRange, { wasteRange = it })
            } else {
                if (LocalDensity.current.fontScale >= 1.4f) {
                    Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp)) {
                        Text("趋势", style = type.heading.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(400)), color = colors.textPrimary)
                        Box(Modifier.padding(top = 8.dp)) {
                            TrendSegment(listOf("今天", "近 7 天", "近 30 天"), range, model::selectStatisticsRange)
                        }
                    }
                } else {
                    FlowRow(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("趋势", style = type.heading.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(400)), color = colors.textPrimary)
                        TrendSegment(listOf("今天", "近 7 天", "近 30 天"), range, model::selectStatisticsRange)
                    }
                }
                val d = model.dailyUsage
                val period = model.periodUsage
                val current = if (range == 0) d?.today else period?.current
                val previous = if (range == 0) d?.yesterday else period?.previous
                val models = if (range == 0) d?.todayModels else period?.currentModels
                val previousModels = if (range == 0) d?.yesterdayModels else period?.previousModels
                val comparison = when (range) { 1 -> "较前 7 天"; 2 -> "较前 30 天"; else -> "较昨日同时段" }
                if ((range == 0 && d != null) || range != 0) {
                    val credits = current?.summary?.totalCredits?.value
                    val oldCredits = previous?.summary?.totalCredits?.value
                    val rate = current?.summary?.cacheHitRate?.value
                    val oldRate = previous?.summary?.cacheHitRate?.value
                    val values = listOf(
                        Figure(compact(models?.totalTokensUsage), "Token 总数", change(models?.totalTokensUsage, previousModels?.totalTokensUsage, comparison)),
                        Figure(number(credits), "已用积分", change(credits, oldCredits, comparison)),
                        Figure(number(models?.totalModelCallCount), "调用次数", change(models?.totalModelCallCount, previousModels?.totalModelCallCount, comparison)),
                        Figure(rate?.let { "${it.roundToInt()}%" } ?: "暂无", "Cache 命中率", points(rate, oldRate, comparison)),
                    )
                    if (LocalDensity.current.fontScale >= 1.4f) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            values.forEach { FigureTile(it, Modifier.fillMaxWidth(), spacing) }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            values.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { FigureTile(it, Modifier.weight(1f), spacing) }
                                }
                            }
                        }
                    }
                    if (current != null || range != 0) {
                        UsageTrend(current ?: UsageDetail(null, emptyList(), emptyList()),
                            model.statisticsTokens, model.statisticsByType, range,
                            model.statisticsStep, period?.start, period?.end, model::stepStatistics, model::changeStatisticsMeasure)
                    }
                    ModelBreakdown(current, model.statisticsTokens)
                    val now = remember(model) {
                        derivedStateOf(structuralEqualityPolicy()) {
                            model.serverNow.atZone(DISPLAY_ZONE).truncatedTo(ChronoUnit.HOURS)
                        }
                    }.value
                    val day = if (range == 0) d?.date?.takeIf { it == now.toLocalDate() } else null
                    val hours = if (range == 0 && d != null) {
                        day?.let { hourlyDistribution(listOf(HourlyDay(it, now.hour, d.today))) }
                    } else if (range == 0) null else model.hourlyUsage
                    HourBreakdown(hours, day, range != 0)
                }
                ActivityBreakdown(model.activityUsage, model.clock.now().atZone(DISPLAY_ZONE).toLocalDate())
            }
        }
    }
}

@Composable
private fun StatisticsTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val textScale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * textScale
    Row(Modifier.clip(RoundedCornerShape(10.dp))
        .background(if (selected) colors.selectedFill else androidx.compose.ui.graphics.Color.Transparent)
        .clickable(role = Role.Tab, onClick = onClick).height((32 * spacing).dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = if (selected) colors.textPrimary else colors.textSecondary,
            modifier = Modifier.size((16 * textScale).dp))
        Text(label, style = GqnTheme.type.body, color = if (selected) colors.textPrimary else colors.textSecondary)
    }
}

internal data class Figure(val value: String, val label: String, val change: String?)

@Composable
internal fun FigureTile(figure: Figure, modifier: Modifier, spacing: Float, contentSpacing: androidx.compose.ui.unit.Dp = 0.dp) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(colors.fillTile)
        .padding(horizontal = 16.dp, vertical = (16 * spacing).dp)) {
        Text(figure.value, style = type.figure, color = colors.textPrimary)
        Text(figure.label, modifier = Modifier.padding(top = contentSpacing), style = type.body, color = colors.textSecondary)
        figure.change?.let {
            val tone = if (figure.label == "Cache 命中率" && it.contains("−")) colors.dangerText
                else if (figure.label == "Cache 命中率" && it.contains("+")) colors.successText else colors.textSecondary
            Text(it, modifier = Modifier.padding(top = contentSpacing), style = type.micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(400)), color = tone)
        }
    }
}

internal fun number(value: Double?): String = value?.let(Format::num) ?: "暂无"
internal fun compact(value: Double?): String {
    if (value == null) return "暂无"
    val n = Math.round(value)
    return when {
        n >= 100_000_000 -> String.format(Locale.US, "%.2f", n / 100_000_000.0).trimEnd('0').trimEnd('.') + " 亿"
        n >= 1_000_000 -> "${Math.round(n / 10_000.0)} 万"
        n >= 10_000 -> String.format(Locale.US, "%.1f", n / 10_000.0).removeSuffix(".0") + " 万"
        else -> Format.num(value)
    }
}
private fun signed(n: Int): String = if (n > 0) "+$n" else if (n < 0) "−${-n}" else "0"
private fun change(value: Double?, previous: Double?, comparison: String): String? =
    if (value == null || previous == null || previous == 0.0) null
    else "$comparison ${signed(((value - previous) / previous * 100).roundToInt())}%"
private fun points(value: Double?, previous: Double?, comparison: String): String? =
    if (value == null || previous == null) null
    else "$comparison ${signed((value - previous).roundToInt())} 个百分点"
