package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The prototype's line icons, copied as ImageVector path data from the
 * prototype's `app.js` (the ICON object), one per name the prototype renders.
 * A 24 box, `stroke: currentColor`, no fill; the rendered stroke follows the
 * skin: stroke-width 2.25 in a 16 dp box.
 */
object GqnIcons {

    private fun builder(name: String) = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    )

    /** `back` (app.js J 75): every full page's back arrow. */
    val Back: ImageVector = builder("GqnBack").apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.25f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            // M14.5 5.5 L8 12 l6.5 6.5
            moveTo(14.5f, 5.5f)
            lineTo(8f, 12f)
            lineTo(14.5f, 18.5f)
        }
    }.build()
}
