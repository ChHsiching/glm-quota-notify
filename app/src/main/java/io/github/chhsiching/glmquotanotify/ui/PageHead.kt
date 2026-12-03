package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.chhsiching.glmquotanotify.ui.theme.GqnDimens
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import io.github.chhsiching.glmquotanotify.ui.theme.GqnType

/**
 * The head of a page, exactly as the prototype draws it: a quiet row on the
 * page colour — never tinted, never ruled — at least 44 dp tall and growing
 * with the text scale (the spacing factor reaches 1.5 at 200 %), 8 dp of
 * padding at the sides; at the left the back arrow, a 24 dp ghost button with
 * a 16 dp glyph whose touch target reaches 44; under it the page's name at
 * 24 sp, weight 600, tracking -0.025em.
 */
@Composable
fun PageHead(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    titleStart: Dp = 8.dp,
    titleOverlap: Dp = 0.dp,
    titleStyle: TextStyle = GqnType.display,
) {
    val textScale = LocalDensity.current.fontScale
    val spacingFactor = (0.5f + 0.5f * textScale).coerceAtLeast(1f)
    val colors = GqnTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(titleOverlap)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = (GqnDimens.topbarMinHeight.value * spacingFactor).dp)
                .padding(horizontal = GqnDimens.topbarPaddingH),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        // the prototype's ghost button is 24 at x = 8 with a target
                        // reaching 10 out each side; the glyph's centre sits at 20,
                        // so the box is shifted left to put it there at every scale
                        .offset(x = (12f - 22f * spacingFactor).dp)
                        .size((GqnDimens.targetMin.value * spacingFactor).dp)
                        .clip(RoundedCornerShape(GqnDimens.smallRadius))
                        .clickable(onClick = onBack, role = Role.Button)
                        .semantics { contentDescription = "返回" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = GqnIcons.Back,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size((16f * textScale).dp),
                    )
                }
            }
        }
        Text(
            text = title,
            style = titleStyle,
            color = colors.textPrimary,
            modifier = Modifier.padding(start = titleStart, end = 8.dp, top = 4.dp, bottom = 8.dp),
        )
    }
}
