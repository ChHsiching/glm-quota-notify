package io.github.chhsiching.glmquotanotify.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The type roles of the skin (`design-tokens.md` section 3 and the `GqnType`
 * table at its end): the system font at two to three weights and six sizes,
 * sizes in sp so the phone's font scale (up to 2.0) grows every role.
 * Line heights are the multipliers of the prototype; nothing is invented.
 * The roles do not change between themes, so the companion holds one shared
 * set; the constructor parameters exist so callers can derive variants.
 */
data class GqnType(
    /** 12/1.5, weight 500 — plan pill, tile size caption, KPI sub, chart axes */
    val micro: TextStyle,
    /** 13/1.5, weight 400 — select value, legend, readout, hints, captions */
    val label: TextStyle,
    /** 13/1.375, weight 400 — menu items */
    val labelTight: TextStyle,
    /** 14/1.5, weight 400 — rows, values, KPI label */
    val body: TextStyle,
    /** 14/1.625, weight 400 — buttons, tile text, notices, captions, intro */
    val bodyRelaxed: TextStyle,
    /** 14/1.714, weight 400 — confirmation paragraph */
    val bodyLoose: TextStyle,
    /** 16/1.5, weight 500 — state word, section and sheet titles */
    val heading: TextStyle,
    /** 18/1.5, weight 600 — tile figure, KPI value */
    val figure: TextStyle,
    /** 24/1.3333, weight 600, tracking -0.025em — page title */
    val display: TextStyle,
    /** 12 units, line 1 — SVG chart text, a later ticket's charts */
    val chartText: TextStyle,
) {
    companion object {
        private val system = FontFamily.Default

        // The CSS line box: the line height is the box, glyphs centred in it
        // (half-leading), the box exactly the line height on every platform.
        private fun style(
            size: androidx.compose.ui.unit.TextUnit,
            line: androidx.compose.ui.unit.TextUnit,
            weight: FontWeight,
            tracking: androidx.compose.ui.unit.TextUnit? = null,
        ): TextStyle = TextStyle(
            fontFamily = system,
            fontSize = size,
            lineHeight = line,
            fontWeight = weight,
            letterSpacing = tracking ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
                alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.None,
                // the box is the line height even where the font's own metrics are taller,
                // as the browser's half-leading model does
                mode = androidx.compose.ui.text.style.LineHeightStyle.Mode.Tight,
            ),
        )

        val micro: TextStyle = style(12.sp, 18.sp, FontWeight(500))
        val label: TextStyle = style(13.sp, 19.5.sp, FontWeight(400))
        val labelTight: TextStyle = style(13.sp, 17.875.sp, FontWeight(400))
        val body: TextStyle = style(14.sp, 21.sp, FontWeight(400))
        val bodyRelaxed: TextStyle = style(14.sp, 22.75.sp, FontWeight(400))
        val bodyLoose: TextStyle = style(14.sp, 23.996.sp, FontWeight(400))
        val heading: TextStyle = style(16.sp, 24.sp, FontWeight(500))
        val figure: TextStyle = style(18.sp, 27.sp, FontWeight(600), tracking = (-0.18).sp)
        val display: TextStyle = style(24.sp, 32.sp, FontWeight(600), tracking = (-0.6).sp)
        val chartText: TextStyle = style(12.sp, 12.sp, FontWeight(400))

        /** The shared set, for building the Material mapping. */
        val all: GqnType = GqnType(micro, label, labelTight, body, bodyRelaxed, bodyLoose, heading, figure, display, chartText)
    }
}
