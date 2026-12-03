package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The prototype's line icons, copied as path data from the prototype's
 * `app.js` (the ICON object), one per name the screens of this ticket draw.
 * A 24 box, `stroke: currentColor`, no fill; the rendered stroke follows the
 * skin: stroke-width 2.25 in a 16 dp box. The paths are the prototype's own
 * `d` strings, parsed by Compose's path parser.
 */
object GqnIcons {

    private fun vector(name: String, pathData: String): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(pathData).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.25f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

    /** `back` (app.js J 75): every full page's back arrow. */
    val Back: ImageVector = ImageVector.Builder(
        name = "GqnBack",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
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

    /** `chart` (J 77): the statistics button beside the state word. */
    val Chart: ImageVector = vector(
        "GqnChart",
        "M4 3.5v15a1.5 1.5 0 0 0 1.5 1.5H21 M8.6 16.5v-5.2M13 16.5V8.2M17.4 16.5v-2.8",
    )

    /** The clock of the records tab. */
    val Clock: ImageVector = vector("GqnClock", "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z M12 7v5l3 2")

    /** The chevron of a row that opens a page. */
    val Chevron: ImageVector = vector("GqnChevron", "M9 5.6l6.4 6.4L9 18.4")

    val Bell: ImageVector = vector("GqnBell", "M10.268 21a2 2 0 0 0 3.464 0 M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326")
    val Reset: ImageVector = vector("GqnReset", "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8 M3 3v5h5")
    val Gauge: ImageVector = vector("GqnGauge", "M6.72 19.94A9.2 9.2 0 1 1 17.28 19.94 M12 13.4l4.1-4.9 M12 13.4h.01")
    val Key: ImageVector = vector("GqnKey", "M12.2 15.6a4.6 4.6 0 1 1-9.2 0 4.6 4.6 0 0 1 9.2 0 M9.2 15.6a1.6 1.6 0 1 1-3.2 0 1.6 1.6 0 0 1 3.2 0 M11 12.3l9.2-9.2M16.4 7l2.9 2.9M13.4 10l1.9 1.9")
    val ChevronDown: ImageVector = vector("GqnChevronDown", "M6 9l6 6 6-6")
    val Check: ImageVector = vector("GqnCheck", "M4.8 12.6l4.8 4.9L19.2 6.8")
    val Copy: ImageVector = vector("GqnCopy", "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2 M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2")

    /** `settings` (J 82): the gear beside the state word. */
    val Settings: ImageVector = vector(
        "GqnSettings",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z " +
            "M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0z",
    )

    /** `refresh` (J 93): the control beside the time of the last refresh. */
    val Refresh: ImageVector = vector(
        "GqnRefresh",
        "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8 M21 3v5h-5 M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16 M8 16H3v5",
    )

    /** The gift and arrow of the Reset surfaces. */
    val Gift: ImageVector = vector("GqnGift", "M4 8h16a1 1 0 0 1 1 1v2a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1Z M12 8v13 M19 12v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7 M7.5 8a2.5 2.5 0 0 1 0-5A4.8 8 0 0 1 12 8a4.8 8 0 0 1 4.5-5 2.5 2.5 0 0 1 0 5")
    val ArrowRight: ImageVector = vector("GqnArrowRight", "M5 12h14 M12 5l7 7-7 7")
    val Close: ImageVector = vector("GqnClose", "M6 6l12 12 M18 6L6 18")

    /** The warning triangle on destructive confirmations. */
    val Triangle: ImageVector = vector("GqnTriangle", "M21.73 18l-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3Z M12 9v4 M12 17h.01")

    /** `info` (J 91): the sign of the monitor's banner. */
    val Info: ImageVector = vector(
        "GqnInfo",
        "M22 12a10 10 0 1 1-20 0 10 10 0 1 1 20 0Z M12 16v-4 M12 8h.01",
    )
}
