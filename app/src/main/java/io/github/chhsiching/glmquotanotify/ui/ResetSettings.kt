package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import io.github.chhsiching.glmquotanotify.plan.PlanReason
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.ResetKind

/** The Reset Plan precedes the Automatic Reset rule; its control belongs to the executor. */
@Composable
internal fun ResetSettings(model: AppModel) {
    val plan = model.resetPlan
    val data = model.allowances
    val noticeReason = if (model.resetInFlight) PlanReason.OUTCOME_UNKNOWN else plan?.reason
    val notice = when (noticeReason) {
        PlanReason.DATA_STALE -> "数据过期时不显示额度规划"
        PlanReason.OUTCOME_UNKNOWN -> when (model.resetObservation.attempt?.phase) {
            ResetPhase.ACCEPTED -> if (model.resetObservation.attempt?.request?.resetType == ResetKind.FIVE_HOUR.name)
                "正在重置 5 小时额度…" else "正在重置每周额度…"
            else -> "正在确认额度"
        }
        PlanReason.RESET_LIST_UNTRUSTED -> "无法更新额度"
        PlanReason.BLOCK_END_UNKNOWN, PlanReason.DATA_INCOMPLETE, PlanReason.BURN_RATE_UNKNOWN -> "正在确认额度"
        else -> null
    }
    Column(Modifier.padding(top = 16.dp)) {
        if (notice != null) {
            Text("额度规划", style = GqnTheme.type.body.copy(fontWeight = FontWeight(500)), color = GqnTheme.colors.textSoft,
                modifier = Modifier.padding(bottom = 8.dp))
            Box(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .background(GqnTheme.colors.fill).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(notice, style = GqnTheme.type.body, color = GqnTheme.colors.textSecondary)
            }
        } else if (plan?.winner != null && data?.fiveHour != null && data.weekly != null) {
            Text("额度规划", style = GqnTheme.type.body.copy(fontWeight = FontWeight(500)), color = GqnTheme.colors.textSoft,
                modifier = Modifier.padding(bottom = 8.dp))
            SettingsCard {
                SettingsRow("5 小时额度", divider = false) {
                    val value = data.fiveHour.resetTime?.let { "${Format.percentLeft(data.fiveHour)}，${Format.whenText(it, model.serverNow)} 重置" } ?: "未开始计时"
                    Text(value, style = GqnTheme.type.body, color = GqnTheme.colors.textSecondary)
                }
                SettingsRow("本周额度") {
                    val value = data.weekly.resetTime?.let { "${Format.percentLeft(data.weekly)}，${Format.whenText(it, model.serverNow)} 重置" } ?: "正在确认额度"
                    Text(value, style = GqnTheme.type.body, color = GqnTheme.colors.textSecondary)
                }
                Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    val scene = model.resetPlanScene
                    if (scene != null) {
                        val best = plan.winner
                        val other = plan.ways.firstOrNull {
                            it !== best && (it.key != best.key || it.segments != best.segments || it.waits != best.waits)
                        } ?: plan.chartAlternative?.takeIf { it.segments != best.segments || it.waits != best.waits }
                        val ways = listOfNotNull(best, other)
                        val titles = ways.map { planWayTitle(scene, it) }
                        ResetPlanChart(scene, ways, titles)
                        ResetPlanLegend(titles)
                    }
                    planLine(model, plan)?.let { Text(it, Modifier.padding(top = 12.dp), style = GqnTheme.type.bodyRelaxed, color = GqnTheme.colors.textSecondary) }
                }
            }
        }
        Column(Modifier.padding(top = if (plan?.winner != null || notice != null) 24.dp else 0.dp)) {
            SettingsCard { SettingsRow("自动重置", divider = false) { SettingsSwitch("自动重置", model.automaticResetEnabled, model::chooseAutomaticReset) } }
        }
    }
}


@Composable
internal fun ResetPlanLegend(titles: List<String>) {
    val largeText = LocalDensity.current.fontScale >= 1.4f
    FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        titles.forEachIndexed { index, title ->
            Row(modifier = if (largeText) Modifier.fillMaxWidth() else Modifier,
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (index == 0) GqnTheme.colors.series1 else GqnTheme.colors.series2))
                Text(title, modifier = if (largeText) Modifier.weight(1f, fill = false) else Modifier,
                    style = GqnTheme.type.label, color = GqnTheme.colors.textSecondary)
                if (index == 0) Box(Modifier.padding(start = 2.dp).heightIn(min = (20 * LocalDensity.current.fontScale).dp)
                    .clip(CircleShape).background(GqnTheme.colors.fill).padding(horizontal = 8.dp, vertical = 1.dp), contentAlignment = Alignment.Center) {
                    Text("推荐", style = GqnTheme.type.micro, color = GqnTheme.colors.textSecondary)
                }
            }
        }
    }
}
