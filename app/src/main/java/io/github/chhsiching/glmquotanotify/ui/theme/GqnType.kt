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

        val micro: TextStyle =
            TextStyle(fontFamily = system, fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight(500))
        val label: TextStyle =
            TextStyle(fontFamily = system, fontSize = 13.sp, lineHeight = 19.5.sp, fontWeight = FontWeight(400))
        val labelTight: TextStyle =
            TextStyle(fontFamily = system, fontSize = 13.sp, lineHeight = 17.875.sp, fontWeight = FontWeight(400))
        val body: TextStyle =
            TextStyle(fontFamily = system, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight(400))
        val bodyRelaxed: TextStyle =
            TextStyle(fontFamily = system, fontSize = 14.sp, lineHeight = 22.75.sp, fontWeight = FontWeight(400))
        val bodyLoose: TextStyle =
            TextStyle(fontFamily = system, fontSize = 14.sp, lineHeight = 23.996.sp, fontWeight = FontWeight(400))
        val heading: TextStyle =
            TextStyle(fontFamily = system, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight(500))
        val figure: TextStyle =
            TextStyle(fontFamily = system, fontSize = 18.sp, lineHeight = 27.sp, fontWeight = FontWeight(600), letterSpacing = (-0.18).sp)
        val display: TextStyle =
            TextStyle(fontFamily = system, fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight(600), letterSpacing = (-0.6).sp)
        val chartText: TextStyle =
            TextStyle(fontFamily = system, fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight(400))

        /** The shared set, for building the Material mapping. */
        val all: GqnType = GqnType(micro, label, labelTight, body, bodyRelaxed, bodyLoose, heading, figure, display, chartText)
    }
}
