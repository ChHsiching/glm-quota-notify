package io.github.chhsiching.glmquotanotify.ui

import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.service.ResidentRun
import io.github.chhsiching.glmquotanotify.service.ResidentStartReason
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.util.Locale

private enum class SelfCheckVerdict(val text: String) {
    ON_DEMAND("按需模式，仅打开应用时更新"),
    ALERTS_UNAVAILABLE("无法发送提醒"),
    BATTERY_NOT_EXEMPT("电池优化未设置"),
    ALARM_UNAVAILABLE("精确闹钟未设置"),
    RESTRICTED("监控正被系统限制"),
    STOPPED("监控未运行"),
    WATCHDOG_UNAVAILABLE("监控无法自动恢复"),
    CLOCK_OFFSET("时钟偏差超过 10 秒"),
    UPDATE_FAILED("无法更新额度"),
    NIGHT_INTERRUPTED("昨夜监控中断"),
    UNCONFIRMED("监控状态未确认"),
    HEALTHY("监控在后台正常运行"),
}

private data class SelfCheckPeriod(val runs: List<ResidentRun>, val now: Instant) {
    private val gapGroups: List<List<ResidentRun>> get() {
        val missing = runs.filter {
            it.planned && !it.cancelled && it.attemptedAt == null && it.completedAt == null &&
                !it.interval.isZero && !it.dueAt.plus(it.interval).isAfter(now)
        }
        val groups = mutableListOf<MutableList<ResidentRun>>()
        for (accountRuns in missing.groupBy { it.accountId }.values) {
            var current: MutableList<ResidentRun>? = null
            for (run in accountRuns.sortedBy { it.dueAt }) {
                val last = current?.lastOrNull()
                if (last == null || last.dueAt.plus(last.interval) != run.dueAt) {
                    current = mutableListOf()
                    groups.add(current)
                }
                current.add(run)
            }
        }
        return groups.sortedBy { it.first().dueAt }
    }
    val gaps: Pair<Int, Duration> get() {
        val groups = gapGroups
        return groups.size to (groups.maxOfOrNull { group ->
            group.fold(Duration.ZERO) { duration, run -> duration.plus(run.interval) }
        } ?: Duration.ZERO)
    }
    val gapRanges: String get() {
        val groups = gapGroups
        if (groups.size < 2) return ""
        val ranges = groups.map { group ->
            val first = group.first()
            val end = group.last().let { it.dueAt.plus(it.interval) }
            val completions = runs.asSequence().filter { it.accountId == first.accountId && !it.cancelled }
                .mapNotNull { it.completedAt }.filter { !it.isAfter(now) }.toList()
            val before = completions.filter { it.isBefore(first.dueAt) }.maxOrNull() ?: return ""
            val after = completions.filter { !it.isBefore(end) }.minOrNull() ?: return ""
            "${Format.hm(before)} 至 ${Format.hm(after)}"
        }
        return ranges.joinToString(prefix = "，\n前后完成 ", separator = "，\n")
    }
    val value: String get() {
        val scheduled = runs.filter { it.planned && !it.cancelled }
        if (scheduled.isEmpty()) return "暂无"
        val completed = scheduled.count { it.completedAt != null }
        return String.format(Locale.US, "%,d / %,d 次", completed, scheduled.size)
    }
    val description: String get() {
        if (runs.none { !it.cancelled }) return "暂无运行记录"
        val attempted = runs.count { it.attemptedAt != null && !it.cancelled }
        val completed = runs.count { it.completedAt != null && !it.cancelled }
        val failed = runs.count { it.completedAt != null && it.successful == false && !it.cancelled }
        val incomplete = runs.count { !it.cancelled && it.completedAt == null && (it.planned || it.attemptedAt != null) }
        val unscheduled = runs.any { !it.planned && !it.cancelled }
        return when {
            unscheduled -> "${attempted} 次尝试，${completed} 次完成" +
                (if (failed > 0) "，${failed} 次失败" else "") +
                (if (incomplete > 0) "，${incomplete} 次未完成" else "") +
                (if (gaps.first > 0) "，中断 ${gaps.first} 段，最长 ${Format.dur(gaps.second)}$gapRanges" else "")
            failed > 0 -> "${attempted} 次尝试，${failed} 次失败" + if (incomplete > 0) "，${incomplete} 次未完成" else ""
            gaps.first > 0 -> "中断 ${gaps.first} 段，最长 ${Format.dur(gaps.second)}$gapRanges"
            incomplete > 0 -> "${incomplete} 次未完成"
            else -> "无中断"
        }
    }
}

@Composable
fun SelfCheckPage(model: AppModel) {
    BackHandler { model.closeSelfCheckPage() }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val context = LocalContext.current
    val recheckVersion = model.selfCheckRecheckVersion
    LaunchedEffect(recheckVersion) {
        if (recheckVersion > 0) Toast.makeText(context, "已重新检测", Toast.LENGTH_SHORT).show()
    }
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val status = model.setupStatus
    val offset = model.selfCheckOffsetMillis
    val nightInterruption = model.selfCheckNightInterruption ?: model.nightInterruption
    val now = model.clock.now()
    val activeSince = model.selfCheckStarts.filter { !it.at.isAfter(now) }.maxByOrNull { it.at }?.at
        ?.takeIf { model.selfCheckServiceRunning }
    val lastInterval = model.selfCheckRuns.filter { it.completedAt != null && !it.completedAt.isAfter(now) && !it.cancelled && !it.interval.isZero }
        .maxByOrNull { it.completedAt!! }?.interval
    val runtime = activeSince?.let { "已连续运行 " + Format.dur(Duration.between(it, now)) }
    val interval = lastInterval?.let { duration ->
        val text = if (duration.seconds >= 60 && duration.seconds % 60L == 0L) "${duration.seconds / 60} 分钟"
            else "${duration.seconds} 秒"
        "更新间隔 $text"
    }
    val verdict = when {
        model.monitoringMode == MonitoringMode.ON_DEMAND -> SelfCheckVerdict.ON_DEMAND
        !status.notificationsAllowed || !model.selfCheckAlertsAvailable -> SelfCheckVerdict.ALERTS_UNAVAILABLE
        !status.batteryExempt -> SelfCheckVerdict.BATTERY_NOT_EXEMPT
        !status.exactAlarmAllowed -> SelfCheckVerdict.ALARM_UNAVAILABLE
        model.selfCheckRestricted -> SelfCheckVerdict.RESTRICTED
        !model.selfCheckServiceRunning -> SelfCheckVerdict.STOPPED
        !model.selfCheckWatchdogArmed -> SelfCheckVerdict.WATCHDOG_UNAVAILABLE
        offset != null && (offset > 10_000 || offset < -10_000) -> SelfCheckVerdict.CLOCK_OFFSET
        model.accountLatest.values.any { it.error != null } || model.lastError != null -> SelfCheckVerdict.UPDATE_FAILED
        nightInterruption != null -> SelfCheckVerdict.NIGHT_INTERRUPTED
        offset == null || model.accountLatest.isEmpty() -> SelfCheckVerdict.UNCONFIRMED
        else -> SelfCheckVerdict.HEALTHY
    }
    val caption = when (verdict) {
        SelfCheckVerdict.ON_DEMAND -> "不在后台运行，不发送提醒"
        SelfCheckVerdict.ALERTS_UNAVAILABLE -> if (!status.notificationsAllowed) "通知权限未开启" else "提醒通道未开启"
        SelfCheckVerdict.BATTERY_NOT_EXEMPT, SelfCheckVerdict.ALARM_UNAVAILABLE,
        SelfCheckVerdict.WATCHDOG_UNAVAILABLE -> "系统会限制后台运行"
        SelfCheckVerdict.RESTRICTED -> listOfNotNull(runtime, interval).joinToString("，").ifEmpty { "暂无运行记录" }
        SelfCheckVerdict.CLOCK_OFFSET -> "已按服务器校时"
        SelfCheckVerdict.STOPPED -> "未运行"
        SelfCheckVerdict.UNCONFIRMED -> "暂无"
        SelfCheckVerdict.UPDATE_FAILED -> if (model.lastError is GlmError.Network) "网络连接失败" else "暂无"
        SelfCheckVerdict.NIGHT_INTERRUPTED -> "当前运行正常"
        SelfCheckVerdict.HEALTHY -> runtime ?: "当前运行正常"
    }
    val healthy = verdict == SelfCheckVerdict.HEALTHY
    val neutral = verdict == SelfCheckVerdict.ON_DEMAND
    val accent = when {
        healthy -> colors.successText
        neutral -> colors.textSecondary
        verdict == SelfCheckVerdict.ALERTS_UNAVAILABLE -> colors.dangerText
        else -> colors.warningText
    }
    val local = now.atZone(DISPLAY_ZONE)
    val nightEndDate = if (local.toLocalTime().isBefore(LocalTime.of(8, 0))) local.toLocalDate().minusDays(1) else local.toLocalDate()
    val nightEnd = nightEndDate.atTime(8, 0).atZone(DISPLAY_ZONE).toInstant()
    val nightStart = nightEndDate.minusDays(1).atTime(23, 0).atZone(DISPLAY_ZONE).toInstant()
    fun period(from: Instant, until: Instant) = SelfCheckPeriod(model.selfCheckRuns.filter {
        !it.dueAt.isBefore(from) && it.dueAt.isBefore(until) && !it.dueAt.isAfter(now)
    }, now)
    val day = period(now.minusSeconds(24 * 3600L), now.plusMillis(1))
    val night = period(nightStart, nightEnd)
    val recentStarts = model.selfCheckStarts.filter { !it.at.isBefore(now.minusSeconds(24 * 3600L)) }
    val sticky = recentStarts.count { it.reason == ResidentStartReason.STICKY }
    val watchdog = recentStarts.count { it.reason == ResidentStartReason.WATCHDOG }
    val boot = recentStarts.count { it.reason == ResidentStartReason.BOOT || it.reason == ResidentStartReason.UPDATE }
    val permission = recentStarts.count { it.reason == ResidentStartReason.PERMISSION }
    val recovery = sticky + watchdog + boot + permission
    val lastSuccess = model.selfCheckSamples.filter { it.allowances != null }.maxByOrNull { it.fetchedAt }
    val lastFailure = model.selfCheckSamples.filter { it.error != null }.maxByOrNull { it.fetchedAt }
    val failureDescription = lastFailure?.let { sample ->
        val reason = when (sample.error) {
            is GlmError.Network -> "网络连接失败"
            is GlmError.KeyRefused -> "Key 已失效"
            else -> "无法更新额度"
        }
        val date = sample.fetchedAt.atZone(DISPLAY_ZONE).toLocalDate()
        val whenText = if (date == local.toLocalDate().minusDays(1)) "昨天 ${Format.hm(sample.fetchedAt)}"
            else Format.hm(sample.fetchedAt)
        "上次失败 $whenText，$reason"
    }
    Column(Modifier.fillMaxSize()) {
        PageHead("运行自检", model::closeSelfCheckPage, titleStart = 16.dp, titleOverlap = (-16 * spacing).dp)
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 12.dp, bottom = (24 * spacing).dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(if (healthy) GqnIcons.Check else if (verdict == SelfCheckVerdict.ALERTS_UNAVAILABLE) GqnIcons.Close else GqnIcons.Info,
                    contentDescription = null, tint = accent, modifier = Modifier.size((12 * scale).dp))
                Text(verdict.text, style = type.body, color = if (healthy || neutral) colors.textPrimary else accent)
            }
            Text(caption, Modifier.padding(top = 4.dp), style = type.bodyRelaxed, color = colors.textSecondary)
            Text("运行记录", Modifier.padding(top = 24.dp, bottom = 8.dp),
                style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textSecondary)
            SettingsCard {
                if (model.monitoringMode == MonitoringMode.RESIDENT) {
                    SelfCheckRow("最近 24 小时", day.description, divider = false) { SelfCheckValue(day.value) }
                    val nightDescription = nightInterruption?.let {
                        val longest = "最长 " + Format.dur(it)
                        when {
                            night.gaps.first > 0 -> "中断 ${night.gaps.first} 段，$longest${night.gapRanges}"
                            night.value == "暂无" -> longest
                            else -> night.description + "，" + longest
                        }
                    } ?: night.description
                    SelfCheckRow("昨夜 23:00 至 08:00", nightDescription) { SelfCheckValue(night.value) }
                    SelfCheckRow("自动恢复", if (model.selfCheckStarts.isEmpty()) "暂无运行记录" else
                        "被结束后重启 $sticky，闹钟唤醒 $watchdog，开机或更新 $boot" +
                            if (permission > 0) "，权限恢复 $permission" else "") {
                        SelfCheckValue(if (model.selfCheckStarts.isEmpty()) "暂无" else "$recovery 次")
                    }
                    SelfCheckRow("上次更新", failureDescription) { SelfCheckValue(lastSuccess?.let { Format.hms(it.fetchedAt) } ?: "暂无") }
                } else {
                    SelfCheckRow("上次更新", divider = false) { SelfCheckValue(lastSuccess?.let { Format.hms(it.fetchedAt) } ?: "暂无") }
                }
            }
            Text("相关设置", Modifier.padding(top = 24.dp, bottom = 8.dp),
                style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textSecondary)
            val pending = buildList {
                if (!status.notificationsAllowed) add("通知")
                if (!status.batteryExempt) add("电池优化")
                if (status.vendorSettingsApplicable) add("省电策略")
                if (!status.exactAlarmAllowed) add("精确闹钟")
                if (status.vendorSettingsApplicable) add("自启动")
            }
            SettingsCard {
                if (model.monitoringMode == MonitoringMode.ON_DEMAND) {
                    SelfCheckRow("改为常驻监控", "在后台更新额度并发送提醒", divider = false,
                        onClick = model::openSetupPage) {
                        Icon(GqnIcons.Chevron, null, tint = colors.textTertiary, modifier = Modifier.size((16 * scale).dp))
                    }
                } else {
                    SelfCheckRow("系统设置", pending.joinToString("，").ifEmpty { null }, divider = false,
                        onClick = model::openSetupPage) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val readablePending = listOf(status.notificationsAllowed, status.batteryExempt, status.exactAlarmAllowed).count { !it }
                            val summary = when {
                                readablePending > 0 -> "${status.pendingCount} 项待处理"
                                status.vendorSettingsApplicable -> "2 项设置未确认"
                                else -> "${status.settingCount} 项已设置"
                            }
                            SelfCheckValue(summary)
                            Icon(GqnIcons.Chevron, null, tint = colors.textTertiary, modifier = Modifier.size((16 * scale).dp))
                        }
                    }
                    SelfCheckRow("常驻通知") { SelfCheckValue(if (model.serviceNotificationVisible) "通知栏显示" else "已关闭") }
                    SelfCheckRow("时钟", when {
                        offset == null -> null
                        offset < 0 -> "手机快于服务器"
                        offset > 0 -> "手机慢于服务器"
                        else -> "已按服务器校时"
                    }) { SelfCheckValue(offset?.let { "${kotlin.math.abs(it / 1_000)} 秒" } ?: "暂无") }
                }
            }
            if (model.selfCheckNotificationFailure && verdict != SelfCheckVerdict.ALERTS_UNAVAILABLE) {
                Text("无法发送提醒", Modifier.padding(top = 8.dp), style = type.body, color = colors.dangerText)
            }
            if (model.monitoringMode == MonitoringMode.RESIDENT) {
                SelfCheckAction("发送测试提醒", model::sendSelfCheckNotification, Modifier.padding(top = 24.dp))
                SelfCheckAction("重新检测", model::recheckSelfCheck, Modifier.padding(top = 8.dp))
            }
            val foot = if (model.monitoringMode == MonitoringMode.ON_DEMAND) "按需模式没有后台运行记录"
                else if (model.selfCheckRuns.isEmpty()) "暂无运行记录" else "数据来自本机的运行日志"
            Text(foot, Modifier.padding(top = 16.dp), style = type.bodyRelaxed, color = colors.textSecondary)
        }
    }
}

@Composable
private fun SelfCheckAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(modifier.fillMaxWidth().heightIn(min = (44 * spacing).dp).clip(RoundedCornerShape(8.dp))
        .background(colors.fill).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center) {
        Text(label, style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary)
    }
}

@Composable
private fun SelfCheckRow(
    label: String,
    description: String? = null,
    divider: Boolean = true,
    onClick: (() -> Unit)? = null,
    control: @Composable () -> Unit,
) {
    SettingsRow(label, description, divider, onClick, labelWeight = FontWeight.Normal, control = control)
}

@Composable
private fun SelfCheckValue(value: String) {
    Text(value, style = GqnTheme.type.body, color = GqnTheme.colors.textSecondary)
}