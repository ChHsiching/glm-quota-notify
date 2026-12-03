package io.github.chhsiching.glmquotanotify.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.setup.SetupSetting
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

private data class SetupRow(
    val setting: SetupSetting,
    val title: String,
    val reason: String,
    val action: String,
    val done: String,
    val status: Boolean?,
)

@Composable
fun SetupPage(model: AppModel) {
    BackHandler { model.closeSetupPage() }
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val status = model.setupStatus
    val rows = buildList {
        add(SetupRow(SetupSetting.NOTIFICATION, "通知", "未允许时无法收到提醒", "允许", "已允许", status.notificationsAllowed))
        add(SetupRow(SetupSetting.BATTERY, "电池优化", "减少系统对后台运行的限制", "设置", "无限制", status.batteryExempt))
        if (status.vendorSettingsApplicable) add(SetupRow(SetupSetting.POWER_POLICY, "省电策略", "设为无限制可减少后台限制", "设置", "已打开", null))
        add(SetupRow(SetupSetting.EXACT_ALARM, "精确闹钟", "监控被结束后尝试重新启动", "允许", "已允许", status.exactAlarmAllowed))
        if (status.vendorSettingsApplicable) add(SetupRow(SetupSetting.AUTOSTART, "自启动", "开机或更新后尝试启动监控", "设置", "已打开", null))
    }
    Column(Modifier.fillMaxSize()) {
        PageHead("后台运行", model::closeSetupPage, titleStart = 16.dp, titleOverlap = (-16 * spacing).dp)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 36.dp, bottom = (24 * spacing).dp)) {
            Text("后台提醒所需的系统设置", style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textSecondary)
            Column(Modifier.padding(top = 8.dp)) {
                SettingsCard {
                    rows.forEachIndexed { index, row ->
                        if (index != 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.rowRule))
                        SettingsRow(row.title, row.reason, divider = false,
                            onClick = { model.openSystemSetting(row.setting) }) {
                            if (row.status == true) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(GqnIcons.Check, null, tint = colors.textSecondary, modifier = Modifier.size((14 * scale).dp))
                                    Text(row.done, style = type.body, color = colors.textSecondary)
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (row.status == null) Text("未确认", style = type.body, color = colors.textSecondary)
                                    Box(Modifier.heightIn(min = (28 * spacing).dp).clip(RoundedCornerShape(6.dp))
                                        .background(colors.fill).clickable(role = Role.Button) { model.openSystemSetting(row.setting) }
                                        .semantics { contentDescription = "${row.title} ${row.action}" }
                                        .padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(row.action, style = type.bodyRelaxed, color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text("常驻通知在通知栏显示额度监控运行中。关闭不影响监控和提醒",
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(colors.fill).padding(horizontal = 14.dp, vertical = 10.dp),
                style = type.body, color = colors.textSecondary)
            PrimaryButton("完成", model::finishSetup, Modifier.padding(top = (24 * spacing).dp))
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = (32 * spacing).dp)
                .clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = model::useOnDemand),
                contentAlignment = Alignment.Center) {
                Text(if (model.monitoringMode == MonitoringMode.ON_DEMAND) "保持按需模式" else "改为按需模式",
                    style = type.bodyRelaxed, color = colors.textPrimary)
            }
        }
    }
}
