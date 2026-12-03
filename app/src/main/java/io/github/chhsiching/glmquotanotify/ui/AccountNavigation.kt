package io.github.chhsiching.glmquotanotify.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.sp
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

@Composable
private fun AccountAvatar(name: String) {
    Box(Modifier.size(24.dp).clip(CircleShape).background(GqnTheme.colors.page)
        .border(1.dp, GqnTheme.colors.line, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.firstOrNull()?.toString() ?: "?", style = GqnTheme.type.micro.copy(lineHeight = 12.sp), color = GqnTheme.colors.textPrimary)
    }
}

private fun accountState(model: AppModel, account: Account): Pair<String, Int> {
    val id = accountId(account)
    val latest = model.accountLatest[id]
    if (latest?.error is GlmError.KeyRefused) return "无法获取额度" to 0
    val sample = model.accountSamples[id] ?: return "正在确认额度" to 2
    if (!model.serverNow.isBefore(sample.fetchedAt.plusSeconds(120))) return "数据已过期" to 1
    val data = sample.allowances ?: return "正在确认额度" to 2
    fun fraction(allowance: io.github.chhsiching.glmquotanotify.api.Allowance?): Double? {
        val cap = allowance?.usage ?: return null
        return if (cap > 0) Format.remaining(allowance)?.div(cap) else null
    }
    val five = fraction(data.fiveHour)
    val week = fraction(data.weekly)
    return when {
        week != null && week <= 0 -> "每周额度已用完" to 0
        five != null && five <= 0 -> "5 小时额度已用完" to 0
        week != null && week <= .30 && (five == null || week < five) -> "每周余量紧张" to 2
        five != null && five <= .30 -> "5 小时余量紧张" to 2
        week != null && week <= .30 -> "每周余量紧张" to 2
        data.fiveHour?.resetTime == null -> "未开始计时" to 5
        else -> "余量充足" to 4
    }
}

@Composable
internal fun AccountTopBar(model: AppModel) {
    if (model.accounts.size < 2) return
    val current = model.account ?: return
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val scale = LocalDensity.current.fontScale
    val spacing = 0.5f + 0.5f * scale
    val context = LocalContext.current
    val menuWidth = minOf(236 * scale, LocalConfiguration.current.screenWidthDp.toFloat() - 24).dp
    Row(Modifier.fillMaxWidth().heightIn(min = (44 * spacing).dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = model::toggleAccountMenu)
                    .semantics { contentDescription = "账号菜单" }) { AccountAvatar(current.name) }
                Row(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = model::toggleAccountMenu).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(current.name, style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textPrimary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = (160 * scale).dp))
                    Icon(GqnIcons.ChevronDown, contentDescription = null, tint = colors.textSecondary,
                        modifier = Modifier.padding(start = 4.dp).size((14 * scale).dp))
                }
            }
            DropdownMenu(expanded = model.accountMenuOpen, onDismissRequest = model::closeAccountMenu,
                offset = DpOffset(16.dp, 10.dp),
                modifier = Modifier.width(menuWidth).background(colors.card)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AccountAvatar(current.name)
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(current.name, style = type.body.copy(fontWeight = FontWeight(500)), color = colors.textPrimary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            model.accountSamples[accountId(current)]?.allowances?.tier?.let { AccountPlanPill(it) }
                        }
                        Row(Modifier.clickable {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("API key", current.key))
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Text(maskedKey(current.key), style = type.micro, color = colors.textSecondary)
                            Icon(GqnIcons.Copy, contentDescription = null, tint = colors.textSecondary,
                                modifier = Modifier.padding(start = 4.dp).size((14 * scale).dp))
                        }
                    }
                }
                HorizontalDivider(color = colors.rowRule, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
                model.accounts.forEach { item ->
                    val status = accountState(model, item).first
                    Row(Modifier.fillMaxWidth().heightIn(min = (28 * spacing).dp)
                        .clickable(role = Role.Button) { model.selectAccount(item) }
                        .semantics(mergeDescendants = true) { contentDescription = "切换到 ${item.name}" }
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.name, style = type.labelTight, color = colors.textPrimary, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(.62f))
                        Box(Modifier.weight(.38f), contentAlignment = Alignment.CenterEnd) {
                            Text(status, style = type.label, color = colors.textSecondary)
                        }
                        Box(Modifier.size((16 * scale).dp), contentAlignment = Alignment.Center) {
                            if (item.key == current.key) Icon(GqnIcons.Check, contentDescription = null,
                                tint = colors.textSecondary, modifier = Modifier.size((16 * scale).dp))
                        }
                    }
                }
                HorizontalDivider(color = colors.rowRule, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
                Row(Modifier.fillMaxWidth().heightIn(min = (28 * spacing).dp)
                    .clickable(role = Role.Button) { model.closeAccountMenu(); model.openStatisticsPage() }
                    .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(GqnIcons.Chart, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    Text("用量统计", style = type.labelTight, color = colors.textPrimary)
                }
            }
        }
    }
}

@Composable
internal fun OtherAccounts(model: AppModel) {
    val current = model.account ?: return
    val rest = model.accounts.filter { it.key != current.key }.sortedBy { accountState(model, it).second }
    if (rest.isEmpty()) return
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth().padding(top = (24 * spacing).dp)) {
        Text("其他账号", style = GqnTheme.type.body.copy(fontWeight = FontWeight(500)), color = colors.textSecondary,
            modifier = Modifier.padding(bottom = 8.dp))
        rest.forEach { item ->
            val (status, severity) = accountState(model, item)
            Layout(
                content = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                            if (severity <= 2) Box(Modifier.size(6.dp).clip(CircleShape)
                                .background(if (severity == 0) colors.danger else colors.warningText))
                        }
                        Text(item.name, style = GqnTheme.type.body, color = colors.textPrimary, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    Text(status, style = GqnTheme.type.body, color = colors.textSecondary, maxLines = 1)
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp).heightIn(min = (44 * spacing).dp)
                    .clip(RoundedCornerShape(8.dp)).background(colors.fill)
                    .clickable(role = Role.Button) { model.selectAccount(item) }
                    .semantics { contentDescription = "查看 ${item.name}" }.padding(horizontal = 12.dp, vertical = 6.dp),
            ) { measurables, constraints ->
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                val statusPlaceable = measurables[1].measure(loose)
                val gap = 8.dp.roundToPx()
                val wraps = measurables[0].maxIntrinsicWidth(constraints.maxHeight) + gap + statusPlaceable.width > constraints.maxWidth * .9f
                val nameWidth = if (wraps) constraints.maxWidth else (constraints.maxWidth - gap - statusPlaceable.width).coerceAtLeast(0)
                val namePlaceable = measurables[0].measure(loose.copy(maxWidth = nameWidth))
                val contentHeight = if (wraps) namePlaceable.height + 4.dp.roundToPx() + statusPlaceable.height
                    else maxOf(namePlaceable.height, statusPlaceable.height)
                val height = maxOf(constraints.minHeight, contentHeight)
                layout(constraints.maxWidth, height) {
                    namePlaceable.placeRelative(0, if (wraps) 0 else (height - namePlaceable.height) / 2)
                    statusPlaceable.placeRelative(constraints.maxWidth - statusPlaceable.width,
                        if (wraps) namePlaceable.height + 4.dp.roundToPx() else (height - statusPlaceable.height) / 2)
                }
            }
        }
    }
}
