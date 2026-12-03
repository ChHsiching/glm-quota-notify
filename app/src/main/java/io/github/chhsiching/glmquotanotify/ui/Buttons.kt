package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

/**
 * The full-width primary action (`.zbtn.block`): 44·sp tall, 8 at the
 * corners, the primary fill, disabled at half opacity. The empty monitor's
 * call to action is the same box with a minimum width of 160.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minWidth: Dp? = null,
) {
    val colors = GqnTheme.colors
    val type = GqnTheme.type
    val spacing = 0.5f + 0.5f * LocalDensity.current.fontScale
    Box(
        modifier
            .then(if (minWidth != null) Modifier.widthIn(min = minWidth) else Modifier.fillMaxWidth())
            .heightIn(min = (44 * spacing).dp)
            .graphicsLayer(alpha = if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.primary)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = type.bodyRelaxed, color = colors.onPrimary)
    }
}
