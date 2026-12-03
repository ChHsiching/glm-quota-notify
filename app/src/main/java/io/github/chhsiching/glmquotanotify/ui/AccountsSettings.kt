package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.store.accountId
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

internal fun maskedKey(key: String): String = if (key.length <= 8) "••••" else key.take(4) + "..." + key.takeLast(4)

@Composable
internal fun AccountPlanPill(tier: PlanTier) {
    val label = when (tier) { PlanTier.PRO -> "Pro"; PlanTier.LITE -> "Lite"; PlanTier.MAX -> "Max" }
    Box(Modifier.clip(RoundedCornerShape(50)).background(GqnTheme.colors.fill).padding(horizontal = 8.dp, vertical = 1.dp)) {
        Text(label, style = GqnTheme.type.micro, color = GqnTheme.colors.textSecondary)
    }
}

@Composable
internal fun AccountsSettings(model: AppModel) {
    val colors = GqnTheme.colors
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    if (model.accounts.isEmpty()) {
        Text("暂无账号", style = GqnTheme.type.body, color = colors.textSecondary,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.fill).padding(14.dp))
    } else {
        SettingsCard {
            model.accounts.forEachIndexed { index, item ->
                Box(Modifier.fillMaxWidth().clickable(role = Role.Button) { model.editAccount(item) }) {
                    SettingsRow(item.name, maskedKey(item.key), divider = index != 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            model.accountSamples[accountId(item)]?.allowances?.tier?.let { AccountPlanPill(it) }
                            Icon(GqnIcons.Chevron, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = (44 * spacing).dp)
        .clip(RoundedCornerShape(8.dp)).background(colors.fill)
        .clickable(role = Role.Button, onClick = model::openAccountPage).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center) {
        Text("添加账号", style = GqnTheme.type.bodyRelaxed, color = colors.textPrimary)
    }
}
