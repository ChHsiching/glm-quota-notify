package io.github.chhsiching.glmquotanotify.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * The corner radii of the skin (`design-tokens.md` section 6): pills and
 * segments run to a full pill, overlays take 16, cards and tiles 12, notices
 * 10, buttons and fields 8, small controls 6. Surfaces carry no outline; a
 * line is drawn only where the prototype draws one.
 */
object GqnShapes {
    val pill: RoundedCornerShape = RoundedCornerShape(GqnDimens.segmentRadius)
    val overlay: RoundedCornerShape = RoundedCornerShape(GqnDimens.overlayRadius)
    val card: RoundedCornerShape = RoundedCornerShape(GqnDimens.cardRadius)
    val notice: RoundedCornerShape = RoundedCornerShape(GqnDimens.noticeRadius)
    val button: RoundedCornerShape = RoundedCornerShape(GqnDimens.buttonRadius)
    val small: RoundedCornerShape = RoundedCornerShape(GqnDimens.smallRadius)

    /** The Material shape scheme underneath, every slot a skin radius. */
    val material: Shapes = Shapes(
        extraSmall = small,
        small = button,
        medium = card,
        large = overlay,
        extraLarge = overlay,
    )
}
