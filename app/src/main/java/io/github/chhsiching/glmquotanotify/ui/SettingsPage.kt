package io.github.chhsiching.glmquotanotify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.notify.AlertThresholds
import io.github.chhsiching.glmquotanotify.notify.PeakHoursAlert
import io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Duration
import kotlinx.coroutines.delay

/** Sections share a strip; their contents are supplied by the owning tickets. */
enum class SettingsSection(val label: String, val icon: ImageVector) {
    ALERTS("提醒", GqnIcons.Bell),
    RESETS("重置额度", GqnIcons.Reset),
    BACKGROUND("后台运行", GqnIcons.Gauge),
    ACCOUNTS("账号", GqnIcons.Key),
}

/** The settings shell accepts the other sections when those pages are built. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPage(
    model: AppModel,
    otherSection: @Composable (SettingsSection) -> Unit = {},
    onOpenSelfCheck: (() -> Unit)? = null,
    onOpenSetup: (() -> Unit)? = null,
) {
    BackHandler { model.closeSettingsPage() }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    var toastVersion by remember { mutableIntStateOf(0) }
    var showToast by remember { mutableStateOf(false) }
    LaunchedEffect(toastVersion) {
        if (toastVersion > 0) {
            showToast = true
            delay(2600)
            showToast = false
        }
    }
    Box(Modifier.fillMaxSize().semantics { paneTitle = "设置" }) {
        Column(Modifier.fillMaxSize()) {
            SettingsBack(model::closeSettingsPage)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).padding(top = 12.dp, bottom = (24 * spacing).dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsSection.entries.filter { it != SettingsSection.ALERTS || model.monitoringMode != MonitoringMode.ON_DEMAND }.forEach { section ->
                        SettingsTab(section, section == model.settingsSection) { model.selectSettingsSection(section) }
                    }
                }
                Text(model.settingsSection.label, modifier = Modifier.padding(top = 16.dp), style = type.display, color = colors.textPrimary)
                if (model.settingsSection == SettingsSection.ALERTS) {
                    if (model.settingsLoaded) {
                        Column(Modifier.padding(top = 16.dp)) {
                            AlertsSettings(model) { model.pauseAlerts(); toastVersion++ }
                        }
                    }
                } else if (model.settingsSection == SettingsSection.RESETS) {
                    ResetSettings(model)
                } else if (model.settingsSection == SettingsSection.ACCOUNTS) {
                    Column(Modifier.padding(top = 16.dp)) { AccountsSettings(model) }
                } else if (model.settingsSection == SettingsSection.BACKGROUND) {
                    BackgroundSettings(model, onOpenSelfCheck, onOpenSetup)
                } else {
                    otherSection(model.settingsSection)
                }
            }
        }
        if (showToast) {
            Box(
                Modifier.align(Alignment.BottomCenter).padding(bottom = (24 * scale).dp)
                    .shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                    .background(colors.toastBg).border(1.dp, colors.line, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) { Text("提醒已暂停 1 小时", style = type.body, color = colors.textPrimary) }
        }
    }
}

@Composable
private fun SettingsBack(onBack: () -> Unit) {
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    Row(Modifier.fillMaxWidth().heightIn(min = (44 * spacing).dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.offset(x = (12f - 22f * spacing).dp).size((44 * spacing).dp)
                .clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = "返回" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(GqnIcons.Back, contentDescription = null, tint = GqnTheme.colors.textPrimary,
                modifier = Modifier.size((16 * scale).dp))
        }
    }
}

@Composable
private fun SettingsTab(section: SettingsSection, selected: Boolean, onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val foreground = if (selected) colors.textPrimary else colors.textSoft
    Row(
        Modifier.height((32 * spacing).dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.selectedFill else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(section.icon, contentDescription = null, tint = foreground, modifier = Modifier.size((16 * scale).dp))
        Text(section.label, style = GqnTheme.type.body, color = foreground, maxLines = 1)
    }
}

/** Shared card and row primitives for the other settings sections. */
@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = GqnTheme.colors
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(colors.card).border(1.dp, colors.cardEdge, RoundedCornerShape(12.dp)), content = content)
}

@Composable
fun SettingsRow(
    label: String,
    description: String? = null,
    divider: Boolean = true,
    onClick: (() -> Unit)? = null,
    labelWeight: FontWeight = FontWeight(500),
    control: @Composable () -> Unit,
) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    Layout(
        content = {
            Column {
                Text(label, style = type.body.copy(fontWeight = labelWeight), color = colors.textPrimary)
                if (description != null) {
                    Text(description, modifier = Modifier.padding(top = 2.dp), style = type.body, color = colors.textSecondary)
                }
            }
            Box { control() }
        },
        modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).drawBehind {
            if (divider) drawLine(colors.rowRule, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
        }.heightIn(min = (48 * spacing).dp).padding(horizontal = 16.dp, vertical = (8 * spacing).dp),
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val controlPlaceable = measurables[1].measure(loose)
        val gap = 16.dp.roundToPx()
        val lineGap = (4 * spacing).dp.roundToPx()
        // Native select text is slightly narrower than the reference font; keep the long choice on its own line.
        val minimumTextWidth = minOf(constraints.maxWidth, (160 * scale + 6).dp.roundToPx())
        val wraps = constraints.maxWidth - controlPlaceable.width - gap < minimumTextWidth
        val textWidth = if (wraps) constraints.maxWidth else (constraints.maxWidth - controlPlaceable.width - gap).coerceAtLeast(0)
        val textPlaceable = measurables[0].measure(loose.copy(maxWidth = textWidth))
        val contentHeight = if (wraps) textPlaceable.height + lineGap + controlPlaceable.height
            else maxOf(textPlaceable.height, controlPlaceable.height)
        val height = maxOf(contentHeight, constraints.minHeight)
        layout(constraints.maxWidth, height) {
            val top = (height - contentHeight) / 2
            textPlaceable.placeRelative(0, if (wraps) top else (height - textPlaceable.height) / 2)
            controlPlaceable.placeRelative(constraints.maxWidth - controlPlaceable.width,
                if (wraps) top + textPlaceable.height + lineGap else (height - controlPlaceable.height) / 2)
        }
    }
}

@Composable
private fun BackgroundSettings(model: AppModel, onOpenSelfCheck: (() -> Unit)?, onOpenSetup: (() -> Unit)?) {
    val resident = model.monitoringMode == MonitoringMode.RESIDENT
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    Text("后台监控状态", Modifier.padding(top = 4.dp), style = type.bodyRelaxed, color = colors.textSecondary)
    Column(Modifier.padding(top = 16.dp)) {
        SettingsCard {
            SettingsRow("监控模式", if (resident) "持续监控并提前发送提醒" else "仅在打开应用时更新额度，不发送提醒", divider = false) {
                MonitoringModeControl(model.monitoringMode, model::chooseMonitoringMode)
            }
            SettingsRow("后台运行自检", if (!resident) "按需模式，仅打开应用时更新" else if (model.backgroundServiceRunning) "监控在后台正常运行" else null,
                onClick = onOpenSelfCheck) {
                SettingsValue(if (!resident) "未开启" else if (model.backgroundServiceRunning) "正常" else "待设置", chevron = true)
            }
            SettingsRow("更新间隔") { SettingsValue(model.backgroundInterval) }
            if (resident) {
                SettingsRow("时钟") { SettingsValue("已按服务器校时") }
                SettingsRow("监控通知", "通知栏显示额度监控运行中") {
                    SettingsSwitch("监控通知", model.serviceNotificationVisible) { model.openServiceNotificationSettings() }
                }
            }
        }
        if (resident) {
            Box(Modifier.padding(top = (24 * spacing).dp)) {
                SettingsCard { SettingsRow("系统设置", divider = false, onClick = onOpenSetup) { SettingsValue(model.backgroundSetupSummary, chevron = true) } }
            }
        }
    }
}

@Composable
private fun MonitoringModeControl(mode: MonitoringMode, onChange: (MonitoringMode) -> Unit) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Row(Modifier.clip(CircleShape).background(colors.fill).padding(2.dp)) {
        listOf(MonitoringMode.RESIDENT to "常驻", MonitoringMode.ON_DEMAND to "按需").forEach { (choice, label) ->
            Box(Modifier.height((28 * spacing).dp).clip(CircleShape)
                .background(if (choice == mode) colors.card else Color.Transparent)
                .selectable(selected = choice == mode, role = Role.RadioButton) { onChange(choice) }
                .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                Text(label, style = GqnTheme.type.body, color = if (choice == mode) colors.textPrimary else colors.textSecondary)
            }
        }
    }
}

@Composable
private fun SettingsValue(value: String, chevron: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(value, style = GqnTheme.type.body, color = GqnTheme.colors.textSecondary)
        if (chevron) Icon(GqnIcons.Chevron, contentDescription = null, tint = GqnTheme.colors.textTertiary,
            modifier = Modifier.size((16 * LocalDensity.current.fontScale).dp))
    }
}

@Composable
private fun AlertsSettings(model: AppModel, onPause: () -> Unit) {
    val settings = model.alertSettings
    val thresholdOptions = listOf(
        AlertThresholds.THIRTY_FIFTEEN to "30% 和 15%",
        AlertThresholds.TWENTY_TEN to "20% 和 10%",
        AlertThresholds.FIFTEEN_ONLY to "仅 15%",
    )
    val leadOptions = listOf(30 to "提前 30 分钟", 15 to "提前 15 分钟", 60 to "提前 1 小时")
    val expiryOptions = listOf(
        ResetExpiryAlert.OBTAINED_AND_ONE_HOUR to "获得时和提前 1 小时",
        ResetExpiryAlert.FIFTEEN_MINUTES to "仅提前 15 分钟",
        ResetExpiryAlert.OFF to "关闭",
    )
    val peakOptions = listOf(
        PeakHoursAlert.TEN_MINUTES to "提前 10 分钟",
        PeakHoursAlert.THIRTY_MINUTES to "提前 30 分钟",
        PeakHoursAlert.OFF to "关闭",
    )
    val remaining = settings.pausedUntil?.takeIf { it > model.serverNow }
        ?.let { "剩余 " + Format.dur(Duration.between(model.serverNow, it), ceil = true) }
    SettingsCard {
        SettingsRow("发送提醒", divider = false) { SettingsSwitch("发送提醒", settings.enabled, model::setAlertsEnabled) }
        SettingsRow("余量提醒") { SettingsSelect("余量提醒", settings.thresholds, thresholdOptions, model::setAlertThresholds) }
        SettingsRow("额度用完提醒") { SettingsSelect("额度用完提醒", settings.exhaustionLeadMinutes, leadOptions, model::setExhaustionLead) }
        SettingsRow("每降 1% 提醒", "仅在余量低于 15% 时") { SettingsSwitch("每降 1% 提醒", settings.everyPercent, model::setEveryPercent) }
        SettingsRow("额度重置提醒") { SettingsSelect("额度重置提醒", settings.refreshLeadMinutes, leadOptions, model::setRefreshLead) }
        SettingsRow("重置额度过期提醒") { SettingsSelect("重置额度过期提醒", settings.resetExpiryAlert, expiryOptions, model::setResetExpiryAlert,
            breakBefore = mapOf(ResetExpiryAlert.OBTAINED_AND_ONE_HOUR to "提前")) }
        SettingsRow("高峰时段提醒") { SettingsSelect("高峰时段提醒", settings.peakHoursAlert, peakOptions, model::setPeakHoursAlert) }
        SettingsRow("暂停提醒", remaining) { PauseButton(onPause) }
    }
}

@Composable
internal fun SettingsSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = GqnTheme.colors
    Box(
        Modifier.size(width = 32.dp, height = 18.dp).clip(CircleShape)
            .background(if (checked) colors.primary else colors.switchOff)
            .toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .semantics { contentDescription = label },
    ) {
        Box(Modifier.offset(x = if (checked) 15.dp else 1.dp, y = 1.dp).size(16.dp)
            .clip(CircleShape).background(colors.onPrimary))
    }
}

@Composable
fun <T> SettingsSelect(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    onChange: (T) -> Unit,
    breakBefore: Map<T, String> = emptyMap(),
) {
    val colors = GqnTheme.colors
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val value = options.first { it.first == selected }.second
    val valueStyle = GqnTheme.type.label
    val textMeasurer = rememberTextMeasurer()
    var expanded by remember { mutableStateOf(false) }
    Box {
        SubcomposeLayout(
            modifier = Modifier.heightIn(min = (32 * spacing).dp).clip(RoundedCornerShape(6.dp)).background(colors.fill)
                .border(1.dp, colors.line, RoundedCornerShape(6.dp))
                .clickable(role = Role.Button) { expanded = true }
                .semantics(mergeDescendants = true) { contentDescription = "$label $value" }
                .padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        ) { constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val icon = subcompose("icon") {
                Icon(GqnIcons.ChevronDown, contentDescription = null, tint = colors.textSecondary,
                    modifier = Modifier.size((14 * scale).dp))
            }.single().measure(loose)
            val gap = 6.dp.roundToPx()
            val available = (constraints.maxWidth - icon.width - gap).coerceAtLeast(0)
            val preferred = breakBefore[selected]?.let(value::indexOf)?.takeIf { it > 0 }
            val naturalWidth = textMeasurer.measure(value, style = valueStyle, softWrap = false, maxLines = 1).size.width
            val displayValue = if (preferred != null && naturalWidth > available) {
                value.substring(0, preferred) + "\n" + value.substring(preferred)
            } else value
            val text = subcompose("value") { Text(displayValue, style = valueStyle, color = colors.textPrimary) }
                .single().measure(loose.copy(maxWidth = available))
            val width = constraints.constrainWidth(text.width + gap + icon.width)
            val height = constraints.constrainHeight(maxOf(text.height, icon.height))
            layout(width, height) {
                text.placeRelative(0, (height - text.height) / 2)
                icon.placeRelative(text.width + gap, (height - icon.height) / 2)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false },
            modifier = Modifier.width(minOf(236 * scale, 376f).dp).background(colors.sheet)) {
            options.forEach { (choice, title) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = (28 * spacing).dp)
                        .selectable(selected = choice == selected, role = Role.RadioButton) { onChange(choice); expanded = false }
                        .semantics(mergeDescendants = true) { contentDescription = "$label $title" }
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, Modifier.weight(1f), style = GqnTheme.type.labelTight, color = colors.textPrimary)
                    if (choice == selected) Icon(GqnIcons.Check, contentDescription = null, tint = colors.textSecondary,
                        modifier = Modifier.size((16 * scale).dp))
                }
            }
        }
    }
}

@Composable
private fun PauseButton(onClick: () -> Unit) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(
        Modifier.heightIn(min = (28 * spacing).dp).clip(RoundedCornerShape(6.dp)).background(colors.fill)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text("暂停 1 小时", style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary) }
}
