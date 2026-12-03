package io.github.chhsiching.glmquotanotify.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The palette of the ZCode skin, in light and dark. Every value is the
 * prototype's, read from the design notes (`design-tokens.md`, sections 2 and
 * 10, quoted from the prototype's `skin-zcode.css`); the tests hold them
 * against that document and against the research document of the ZCode design
 * system.
 */
data class GqnPalette(
    /** the page, head included */
    val page: Color,
    /** card, input */
    val card: Color,
    /** popover, menu, toast, dialog */
    val sheet: Color,
    /** text primary; status bar */
    val textPrimary: Color,
    /** text secondary */
    val textSecondary: Color,
    /** text tertiary; decoration, never a fact */
    val textTertiary: Color,
    /** secondary text of settings, rows, tabs */
    val textSoft: Color,
    /** a field, a select trigger, an overlay */
    val line: Color,
    /** the border of an input with focus; pressed trigger; chart rules */
    val lineFocus: Color,
    /** the line between two rows of one card */
    val rowRule: Color,
    /** the faint edge of a card, light theme alone */
    val cardEdge: Color,
    /** pill, row, inset list, notice */
    val fill: Color,
    /** tile, chart panel */
    val fillTile: Color,
    /** pressed outline button, list row */
    val fillHover: Color,
    /** pressed ghost button, icon button, row */
    val pressTint: Color,
    /** chosen section button */
    val selectedFill: Color,
    /** pressed menu item */
    val menuPress: Color,
    /** secondary button */
    val buttonSecondary: Color,
    /** switch off */
    val switchOff: Color,
    /** chart series 1 (blue): the Five-Hour Window, the history */
    val series1: Color,
    /** chart series 2 (green): the Weekly Cycle */
    val series2: Color,
    /** chart series 3 (purple) */
    val series3: Color,
    /** chart series 4 (orange) */
    val series4: Color,
    /** wasted share, unused meter */
    val seriesDim: Color,
    /** heatmap levels 1 to 4 */
    val heat1: Color,
    val heat2: Color,
    val heat3: Color,
    val heat4: Color,
    /** warning (graphics, signs, bars) */
    val warning: Color,
    /** warning text */
    val warningText: Color,
    /** notice background of a warning */
    val warningWash: Color,
    /** destructive (graphics) */
    val danger: Color,
    /** destructive text */
    val dangerText: Color,
    /** on destructive fill */
    val onDanger: Color,
    /** danger wash */
    val dangerWash: Color,
    /** success; the green fill of a reset confirmation */
    val success: Color,
    /** on success fill */
    val onSuccess: Color,
    /** the green pill's background */
    val successWash: Color,
    /** text on the success wash; the pill's text */
    val successText: Color,
    /** filled button, switch on */
    val primary: Color,
    /** text on the primary fill; switch thumb */
    val onPrimary: Color,
    /** the grabber of a bottom sheet */
    val handle: Color,
    /** behind sheets and confirmations */
    val scrim: Color,
    /** toast background, over a blur */
    val toastBg: Color,
)

/** hex at alpha, sRGB — the way the skin writes its translucent neutrals. */
private fun at(hex: Long, alpha: Float): Color = Color(
    red = ((hex shr 16) and 0xFF).toInt() / 255f,
    green = ((hex shr 8) and 0xFF).toInt() / 255f,
    blue = (hex and 0xFF).toInt() / 255f,
    alpha = alpha,
)

/** series colour composited over the page colour, for the heatmap levels. */
private fun overPage(series: Color, alpha: Float, page: Color): Color = Color(
    red = page.red * (1 - alpha) + series.red * alpha,
    green = page.green * (1 - alpha) + series.green * alpha,
    blue = page.blue * (1 - alpha) + series.blue * alpha,
    alpha = 1f,
)

object GqnColors {

    /** the light theme (skin-zcode.css lines 43-107). */
    val Light: GqnPalette = GqnPalette(
        page = Color(0xFFF8F8F8),
        card = Color(0xFFFFFFFF),
        sheet = Color(0xFFFFFFFF),
        textPrimary = Color(0xFF171717),
        textSecondary = Color(0xFF5A5A5A),
        textTertiary = Color(0xFF9E9E9E),
        textSoft = Color(0xFF595959),
        line = at(0x0D0D0D, 0.10f),
        lineFocus = at(0x0D0D0D, 0.15f),
        rowRule = at(0x0D0D0D, 0.07f),
        cardEdge = at(0x0D0D0D, 0.08f),
        fill = at(0x0D0D0D, 0.03f),
        fillTile = at(0x0D0D0D, 0.021f),
        fillHover = at(0x0D0D0D, 0.05f),
        pressTint = at(0x0D0D0D, 0.05f),
        selectedFill = at(0x0D0D0D, 0.05f),
        menuPress = Color(0xFFF0F0F0),
        buttonSecondary = Color(0xFFE6E6E6),
        switchOff = at(0x000000, 0.30f),
        series1 = Color(0xFF0B7FFF),
        series2 = Color(0xFF1E8A3E),
        series3 = Color(0xFF9E77ED),
        series4 = Color(0xFFE07B00),
        seriesDim = Color(0xFFADADAD),
        heat1 = overPage(Color(0xFF0B7FFF), 0.18f, Color(0xFFF8F8F8)),
        heat2 = overPage(Color(0xFF0B7FFF), 0.36f, Color(0xFFF8F8F8)),
        heat3 = overPage(Color(0xFF0B7FFF), 0.58f, Color(0xFFF8F8F8)),
        heat4 = Color(0xFF0066DD),
        warning = Color(0xFFE07B00),
        warningText = Color(0xFF914E00),
        warningWash = at(0xE07B00, 0.12f),
        danger = Color(0xFFE03131),
        dangerText = Color(0xFFB42020),
        onDanger = Color(0xFFFFFFFF),
        dangerWash = at(0xE03131, 0.12f),
        success = Color(0xFF1D863B),
        onSuccess = Color(0xFFFFFFFF),
        successWash = Color(0xFFEAF7EE),
        successText = Color(0xFF166B32),
        primary = Color(0xFF000000),
        onPrimary = Color(0xFFFFFFFF),
        handle = Color(0xFF9E9E9E),
        scrim = at(0x000000, 0.45f),
        toastBg = at(0xFFFFFF, 0.60f),
    )

    /** the dark theme (skin-zcode.css lines 108-161). */
    val Dark: GqnPalette = GqnPalette(
        page = Color(0xFF161616),
        card = Color(0xFF2B2B2B),
        sheet = Color(0xFF2B2B2B),
        textPrimary = Color(0xFFF5F5F5),
        textSecondary = Color(0xFFB3B3B3),
        textTertiary = Color(0xFF666666),
        textSoft = Color(0xFFB3B3B3),
        line = at(0xFFFFFF, 0.10f),
        lineFocus = at(0xFFFFFF, 0.15f),
        rowRule = at(0xFFFFFF, 0.07f),
        cardEdge = Color.Transparent,
        fill = at(0xFFFFFF, 0.05f),
        fillTile = at(0xFFFFFF, 0.035f),
        fillHover = at(0xFFFFFF, 0.10f),
        pressTint = at(0xFFFFFF, 0.05f),
        selectedFill = at(0xFFFFFF, 0.10f),
        menuPress = Color(0xFF363636),
        buttonSecondary = Color(0xFF363636),
        switchOff = at(0xFFFFFF, 0.30f),
        series1 = Color(0xFF4099FF),
        series2 = Color(0xFF46BF72),
        series3 = Color(0xFF7B5CE5),
        series4 = Color(0xFFFF8A30),
        seriesDim = Color(0xFF747474),
        heat1 = overPage(Color(0xFF4099FF), 0.24f, Color(0xFF161616)),
        heat2 = overPage(Color(0xFF4099FF), 0.42f, Color(0xFF161616)),
        heat3 = overPage(Color(0xFF4099FF), 0.62f, Color(0xFF161616)),
        heat4 = Color(0xFF80BEFF),
        warning = Color(0xFFFF8A30),
        warningText = Color(0xFFFFA159),
        warningWash = at(0xFF8A30, 0.16f),
        danger = Color(0xFFFF5C5C),
        dangerText = Color(0xFFFF8585),
        onDanger = Color(0xFFFFFFFF),
        dangerWash = at(0xFF5C5C, 0.12f),
        success = Color(0xFF46BF72),
        onSuccess = Color(0xFF000000),
        successWash = at(0x46BF72, 0.16f),
        successText = Color(0xFF87D9A4),
        primary = Color(0xFFFFFFFF),
        onPrimary = Color(0xFF000000),
        handle = Color(0xFF5E5E5E),
        scrim = at(0x000000, 0.64f),
        toastBg = at(0x2B2B2B, 0.60f),
    )
}
