package io.github.chhsiching.glmquotanotify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.service.ResidentRun
import io.github.chhsiching.glmquotanotify.service.ResidentStartReason
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Instant
import java.time.LocalTime
import java.util.Locale

private data class SelfCheckPeriod(val runs: List<ResidentRun>) {
    val value: String get() {
        val scheduled = runs.filter { it.planned && !it.cancelled }
        if (scheduled.isEmpty()) return "暂无"
        val completed = scheduled.count { it.completedAt != null }
        return String.format(Locale.US, "%,d / %,d 次", completed, scheduled.size)
    }
    val description: String get() {
        if (runs.none { !it.cancelled }) return "暂无运行记录"
        val attempted = runs.count { it.attemptedAt != null && !it.cancelled }
        val failed = runs.count { it.completedAt != null && it.successful == false && !it.cancelled }
        val missed = runs.count { it.planned && !it.cancelled && it.attemptedAt == null }
        return when {
            failed > 0 -> "${attempted} 次尝试，${failed} 次失败"
            missed > 0 -> "${missed} 次未完成"
            else -> "无中断"
        }
    }
}

@Composable
fun SelfCheckPage(model: AppModel) {
    BackHandler { model.closeSelfCheckPage() }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val status = model.setupStatus
    val offset = model.selfCheckOffsetMillis
    val verdict = when {
        model.monitoringMode == MonitoringMode.ON_DEMAND -> "按需模式，仅打开应用时更新"
        !status.notificationsAllowed || !model.selfCheckAlertsAvailable -> "无法发送提醒"
        !status.batteryExempt -> "电池优化未设置"
        !status.exactAlarmAllowed -> "精确闹钟未设置"
        model.selfCheckRestricted -> "监控正被系统限制"
        !model.selfCheckWatchdogArmed -> "监控无法自动恢复"
        !model.selfCheckServiceRunning -> "监控未运行"
        offset != null && (offset > 10_000 || offset < -10_000) -> "时钟偏差超过 10 秒"
        model.lastError != null -> "无法更新额度"
        offset == null -> "监控状态未确认"
        else -> "监控在后台正常运行"
    }
    val caption = when (verdict) {
        "按需模式，仅打开应用时更新" -> "不在后台运行，不发送提醒"
        "无法发送提醒" -> "通知权限未开启"
        "电池优化未设置", "精确闹钟未设置" -> "系统会限制后台运行"
        "监控正被系统限制" -> "更新间隔 15 分钟"
        "时钟偏差超过 10 秒" -> "已按服务器校时"
        "监控无法自动恢复", "监控未运行", "监控状态未确认", "无法更新额度" -> "暂无运行记录"
        else -> "当前运行正常"
    }
    val healthy = verdict == "监控在后台正常运行"
    val neutral = model.monitoringMode == MonitoringMode.ON_DEMAND
    val accent = when {
        healthy -> colors.successText
        neutral -> colors.textSecondary
        verdict == "无法发送提醒" -> colors.dangerText
        else -> colors.warningText
    }
    val now = model.clock.now()
    val local = now.atZone(DISPLAY_ZONE)
    val nightEndDate = if (local.toLocalTime().isBefore(LocalTime.of(8, 0))) local.toLocalDate().minusDays(1) else local.toLocalDate()
    val nightEnd = nightEndDate.atTime(8, 0).atZone(DISPLAY_ZONE).toInstant()
    val nightStart = nightEndDate.minusDays(1).atTime(23, 0).atZone(DISPLAY_ZONE).toInstant()
    fun period(from: Instant, until: Instant) = SelfCheckPeriod(model.selfCheckRuns.filter {
        !it.dueAt.isBefore(from) && it.dueAt.isBefore(until) && !it.dueAt.isAfter(now)
    })
    val day = period(now.minusSeconds(24 * 3600L), now.plusMillis(1))
    val night = period(nightStart, nightEnd)
    val sticky = model.selfCheckStarts.count { it.reason == ResidentStartReason.STICKY }
    val watchdog = model.selfCheckStarts.count { it.reason == ResidentStartReason.WATCHDOG }
    val boot = model.selfCheckStarts.count { it.reason == ResidentStartReason.BOOT || it.reason == ResidentStartReason.UPDATE }
    val recovery = sticky + watchdog + boot
    val lastSuccess = model.selfCheckSamples.filter { it.allowances != null }.maxByOrNull { it.fetchedAt }
    val lastFailure = model.selfCheckSamples.filter { it.error != null }.maxByOrNull { it.fetchedAt }
    val failureDescription = lastFailure?.let { sample ->
        val reason = when (sample.error) {
            is GlmError.Network -> "网络连接失败"
            is GlmError.KeyRefused -> "Key 已失效"
            else -> "无法更新额度"
        }
        "上次失败 ${Format.hm(sample.fetchedAt)}，$reason"
    }
    Column(Modifier.fillMaxSize()) {
        PageHead("运行自检", model::closeSelfCheckPage, titleStart = 16.dp, titleOverlap = (-16 * spacing).dp)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 36.dp, bottom = (24 * spacing).dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(if (healthy) GqnIcons.Check else if (verdict == "无法发送提醒") GqnIcons.Close else GqnIcons.Info,
                    contentDescription = null, tint = accent, modifier = Modifier.size((12 * scale).dp))
                Text(verdict, style = type.body, color = accent)
            }
            Text(caption, Modifier.padding(top = 4.dp), style = type.bodyRelaxed, color = colors.textSecondary)
            Text("运行记录", Modifier.padding(top = 24.dp, bottom = 8.dp),
                style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textTertiary)
            SettingsCard {
                SettingsRow("最近 24 小时", day.description, divider = false) { SelfCheckValue(day.value) }
                SettingsRow("昨夜 23:00 至 08:00", night.description) { SelfCheckValue(night.value) }
                SettingsRow("自动恢复", if (model.selfCheckStarts.isEmpty()) "暂无运行记录" else
                    "被结束后重启 $sticky，闹钟唤醒 $watchdog，开机或更新 $boot") {
                    SelfCheckValue(if (model.selfCheckStarts.isEmpty()) "暂无" else "$recovery 次")
                }
                SettingsRow("上次更新", failureDescription) { SelfCheckValue(lastSuccess?.let { Format.hms(it.fetchedAt) } ?: "暂无") }
                SettingsRow("时钟") { SelfCheckValue(offset?.let { "${kotlin.math.abs(it / 1_000)} 秒" } ?: "暂无") }
            }
            Text("相关设置", Modifier.padding(top = 24.dp, bottom = 8.dp),
                style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textTertiary)
            val pending = buildList {
                if (!status.notificationsAllowed) add("通知")
                if (!status.batteryExempt) add("电池优化")
                if (status.vendorSettingsApplicable) add("省电策略")
                if (!status.exactAlarmAllowed) add("精确闹钟")
                if (status.vendorSettingsApplicable) add("自启动")
            }
            SettingsCard {
                SettingsRow("系统设置", pending.joinToString("，").ifEmpty { null }, divider = false,
                    onClick = model::openSetupPage) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelfCheckValue(model.backgroundSetupSummary)
                        Icon(GqnIcons.Chevron, null, tint = colors.textTertiary, modifier = Modifier.size((16 * scale).dp))
                    }
                }
            }
            if (model.selfCheckNotificationFailure && verdict != "无法发送提醒") {
                Text("无法发送提醒", Modifier.padding(top = 8.dp), style = type.body, color = colors.dangerText)
            }
            PrimaryButton("发送测试提醒", model::sendSelfCheckNotification, Modifier.padding(top = 24.dp))
        }
    }
}

@Composable
private fun SelfCheckValue(value: String) {
    Text(value, style = GqnTheme.type.body, color = GqnTheme.colors.textSecondary)
}