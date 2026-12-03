package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.api.UsageDetail
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import kotlin.math.roundToInt

/** The model totals for the selected range; unavailable counts stay unavailable. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ModelBreakdown(detail: UsageDetail?, tokens: Boolean) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val textScale = LocalDensity.current.fontScale
    val spacing = .5f + .5f * textScale
    val palette = listOf(colors.series1, colors.series2, colors.series3, colors.series4)
    val models = detail?.perModel.orEmpty().withIndex()
        .filter { it.value.modelName != null || it.value.modelCode != null }
        .sortedByDescending { (if (tokens) it.value.totalTokens else it.value.totalCredits) ?: Double.NEGATIVE_INFINITY }
    val amounts = models.map { if (tokens) it.value.totalTokens else it.value.totalCredits }
    val total = if (amounts.all { it != null }) amounts.filterNotNull().sum() else null
    val largest = amounts.filterNotNull().maxOrNull()?.coerceAtLeast(0.0) ?: 0.0
    Column(Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Text("按模型", style = type.heading, color = colors.textPrimary)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
            .background(colors.card).border(1.dp, colors.cardEdge, RoundedCornerShape(12.dp))
            .semantics { contentDescription = "按模型" }) {
            if (models.isEmpty()) {
                Text("暂无", modifier = Modifier.padding(horizontal = 16.dp, vertical = (12 * spacing).dp),
                    style = type.body, color = colors.textSecondary)
            }
            models.forEachIndexed { row, indexed ->
                val model = indexed.value
                val value = amounts[row]
                val color = palette[indexed.index % palette.size]
                Column(Modifier.fillMaxWidth().drawBehind {
                    if (row > 0) drawLine(colors.rowRule, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
                }.padding(horizontal = 16.dp, vertical = (12 * spacing).dp)) {
                    Row(Modifier.widthIn(max = 320.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                        Text(model.modelName ?: model.modelCode.orEmpty(), modifier = Modifier.weight(1f),
                            style = type.body, color = colors.textPrimary)
                        Text(if (value == null || total == null) "暂无" else "${if (total > 0) (value / total * 100).roundToInt() else 0}%",
                            modifier = Modifier.widthIn(min = (44 + 20 * (textScale - 1)).dp),
                            textAlign = TextAlign.Right, maxLines = 1, softWrap = false,
                            style = type.body, color = colors.textSecondary)
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(CircleShape).background(colors.fillHover)) {
                        if (value != null && largest > 0) {
                            Box(Modifier.fillMaxWidth((value / largest).toFloat().coerceIn(0f, 1f)).height(6.dp)
                                .clip(CircleShape).background(color))
                        }
                    }
                    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${compact(model.totalTokens)} Token", style = type.label, color = colors.textSecondary)
                        Text("${number(model.totalCredits)} 积分", style = type.label, color = colors.textSecondary)
                        Text("暂无 次调用", style = type.label, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}
