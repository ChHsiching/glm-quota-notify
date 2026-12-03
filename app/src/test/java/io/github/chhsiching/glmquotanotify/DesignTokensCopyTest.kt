package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.chhsiching.glmquotanotify.ui.theme.GqnColors
import io.github.chhsiching.glmquotanotify.ui.theme.GqnDimens
import io.github.chhsiching.glmquotanotify.ui.theme.GqnType
import androidx.compose.ui.graphics.Color
import org.junit.Test

/**
 * Asserts the whole palette, the type roles and the dimens against a verbatim
 * copy of the research notes document `design-tokens.md` (section 10, the
 * Compose proposal), shipped as the test resource `design-tokens-copy.md`.
 * That document holds every value of the prototype's style sheets with their
 * origin lines; this copy names it and is regenerated from it, never hand-typed.
 */
class DesignTokensCopyTest {

    private val copy: String by lazy {
        DesignTokensCopyTest::class.java.getResourceAsStream("/design-tokens-copy.md")!!
            .readBytes().decodeToString()
    }

    private fun section(heading: String): List<List<String>> {
        val lines = copy.lines()
        val start = lines.indexOfFirst { it.startsWith("### ") && it.contains(heading) }
        check(start >= 0) { "no section $heading in the copy" }
        val rows = mutableListOf<List<String>>()
        for (i in start + 1 until lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("### ")) break
            if (line.startsWith("|")) {
                val cells = line.split('|').map { it.trim() }.filter { it.isNotEmpty() && it != "---" }
                if (cells.isEmpty()) continue
                if (cells[0] == "Name") continue // the table's header row
                rows.add(cells)
            }
        }
        return rows
    }

    private fun cellText(cell: String) = cell.replace("`", "").trim()

    /** Decodes a copied colour cell: `#HEX`, `#HEX at n %`, `transparent`,
     *  `NAME at n % over BASE`, or a bare `NAME` (resolved against the palette
     *  the test asserts on). */
    private fun decode(cellText: String, dark: Boolean, names: Map<String, Pair<Color, Color>>): Color {
        // some copied cells carry a parenthetical note after the value
        val s = cellText.replace("`", "").substringBefore(" (").trim()
        Regex("^transparent$", RegexOption.IGNORE_CASE).matches(s) && return Color.Transparent
        Regex("^#[0-9A-Fa-f]{6}$").matches(s) && return Color(s.removePrefix("#").toLong(16) or 0xFF000000)
        Regex("^#[0-9A-Fa-f]{6} at ([0-9.]+) %$").matchEntire(s)?.let { m ->
            val hex = s.substringBefore(' ').removePrefix("#").toLong(16) or 0xFF000000
            val alpha = m.groupValues[1].toFloat() / 100f
            return Color(
                red = ((hex shr 16) and 0xFF).toInt() / 255f,
                green = ((hex shr 8) and 0xFF).toInt() / 255f,
                blue = (hex and 0xFF).toInt() / 255f,
                alpha = alpha,
            )
        }
        Regex("^(\\w+) at ([0-9.]+) % over (\\w+)$").matchEntire(s)?.let { m ->
            val top = decode(m.groupValues[1], dark, names)
            val alpha = m.groupValues[2].toFloat() / 100f
            val base = decode(m.groupValues[3], dark, names)
            return Color(
                red = base.red * (1 - alpha) + top.red * alpha,
                green = base.green * (1 - alpha) + top.green * alpha,
                blue = base.blue * (1 - alpha) + top.blue * alpha,
                alpha = 1f,
            )
        }
        names[s]?.let { return if (dark) it.second else it.first }
        error("cannot decode copied colour cell: $cellText")
    }

    private fun approx(a: Float, b: Float, tol: Float = 0.01f) = kotlin.math.abs(a - b) <= tol

    @Test
    fun `palette matches the copied GqnColors table`() {
        val actual = mapOf(
            "page" to (GqnColors.Light.page to GqnColors.Dark.page),
            "card" to (GqnColors.Light.card to GqnColors.Dark.card),
            "sheet" to (GqnColors.Light.sheet to GqnColors.Dark.sheet),
            "textPrimary" to (GqnColors.Light.textPrimary to GqnColors.Dark.textPrimary),
            "textSecondary" to (GqnColors.Light.textSecondary to GqnColors.Dark.textSecondary),
            "textTertiary" to (GqnColors.Light.textTertiary to GqnColors.Dark.textTertiary),
            "textSoft" to (GqnColors.Light.textSoft to GqnColors.Dark.textSoft),
            "line" to (GqnColors.Light.line to GqnColors.Dark.line),
            "lineFocus" to (GqnColors.Light.lineFocus to GqnColors.Dark.lineFocus),
            "rowRule" to (GqnColors.Light.rowRule to GqnColors.Dark.rowRule),
            "cardEdge" to (GqnColors.Light.cardEdge to GqnColors.Dark.cardEdge),
            "fill" to (GqnColors.Light.fill to GqnColors.Dark.fill),
            "fillTile" to (GqnColors.Light.fillTile to GqnColors.Dark.fillTile),
            "fillHover" to (GqnColors.Light.fillHover to GqnColors.Dark.fillHover),
            "pressTint" to (GqnColors.Light.pressTint to GqnColors.Dark.pressTint),
            "selectedFill" to (GqnColors.Light.selectedFill to GqnColors.Dark.selectedFill),
            "menuPress" to (GqnColors.Light.menuPress to GqnColors.Dark.menuPress),
            "buttonSecondary" to (GqnColors.Light.buttonSecondary to GqnColors.Dark.buttonSecondary),
            "switchOff" to (GqnColors.Light.switchOff to GqnColors.Dark.switchOff),
            "series1" to (GqnColors.Light.series1 to GqnColors.Dark.series1),
            "series2" to (GqnColors.Light.series2 to GqnColors.Dark.series2),
            "series3" to (GqnColors.Light.series3 to GqnColors.Dark.series3),
            "series4" to (GqnColors.Light.series4 to GqnColors.Dark.series4),
            "seriesDim" to (GqnColors.Light.seriesDim to GqnColors.Dark.seriesDim),
            "heat1" to (GqnColors.Light.heat1 to GqnColors.Dark.heat1),
            "heat2" to (GqnColors.Light.heat2 to GqnColors.Dark.heat2),
            "heat3" to (GqnColors.Light.heat3 to GqnColors.Dark.heat3),
            "heat4" to (GqnColors.Light.heat4 to GqnColors.Dark.heat4),
            "warning" to (GqnColors.Light.warning to GqnColors.Dark.warning),
            "warningText" to (GqnColors.Light.warningText to GqnColors.Dark.warningText),
            "warningWash" to (GqnColors.Light.warningWash to GqnColors.Dark.warningWash),
            "danger" to (GqnColors.Light.danger to GqnColors.Dark.danger),
            "dangerText" to (GqnColors.Light.dangerText to GqnColors.Dark.dangerText),
            "onDanger" to (GqnColors.Light.onDanger to GqnColors.Dark.onDanger),
            "dangerWash" to (GqnColors.Light.dangerWash to GqnColors.Dark.dangerWash),
            "success" to (GqnColors.Light.success to GqnColors.Dark.success),
            "onSuccess" to (GqnColors.Light.onSuccess to GqnColors.Dark.onSuccess),
            "successWash" to (GqnColors.Light.successWash to GqnColors.Dark.successWash),
            "successText" to (GqnColors.Light.successText to GqnColors.Dark.successText),
            "primary" to (GqnColors.Light.primary to GqnColors.Dark.primary),
            "onPrimary" to (GqnColors.Light.onPrimary to GqnColors.Dark.onPrimary),
            "handle" to (GqnColors.Light.handle to GqnColors.Dark.handle),
            "scrim" to (GqnColors.Light.scrim to GqnColors.Dark.scrim),
            "toastBg" to (GqnColors.Light.toastBg to GqnColors.Dark.toastBg),
        )
        val rows = section("GqnColors")
        assertWithMessage("every palette colour is in the copied table").that(rows.map { cellText(it[0]) })
            .containsExactlyElementsIn(actual.keys)
        val names = actual.mapValues { (_, pair) -> pair.first to pair.second }
        for (row in rows) {
            val name = cellText(row[0])
            val (lightActual, darkActual) = actual.getValue(name)
            val lightExpected = decode(row[1], dark = false, names = names)
            val darkExpected = decode(row[2], dark = true, names = names)
            assertWithMessage("$name light").that(approx(lightActual.red, lightExpected.red)).isTrue()
            assertWithMessage("$name light").that(approx(lightActual.green, lightExpected.green)).isTrue()
            assertWithMessage("$name light").that(approx(lightActual.blue, lightExpected.blue)).isTrue()
            assertWithMessage("$name light alpha").that(approx(lightActual.alpha, lightExpected.alpha)).isTrue()
            assertWithMessage("$name dark").that(approx(darkActual.red, darkExpected.red)).isTrue()
            assertWithMessage("$name dark").that(approx(darkActual.green, darkExpected.green)).isTrue()
            assertWithMessage("$name dark").that(approx(darkActual.blue, darkExpected.blue)).isTrue()
            assertWithMessage("$name dark alpha").that(approx(darkActual.alpha, darkExpected.alpha)).isTrue()
        }
    }

    @Test
    fun `type roles match the copied GqnType table`() {
        val actual = mapOf(
            "micro" to GqnType.micro,
            "label" to GqnType.label,
            "labelTight" to GqnType.labelTight,
            "body" to GqnType.body,
            "bodyRelaxed" to GqnType.bodyRelaxed,
            "bodyLoose" to GqnType.bodyLoose,
            "heading" to GqnType.heading,
            "figure" to GqnType.figure,
            "display" to GqnType.display,
        )
        for (row in section("GqnType")) {
            val name = cellText(row[0])
            val style = actual[name] ?: continue // chartText is SVG furniture of a later ticket
            val size = row[1].toFloat()
            val lineMultiplier = row[2].toFloat()
            val weight = Regex("\\d+").find(row[3])!!.value.toInt()
            assertWithMessage("$name size").that(style.fontSize.value).isEqualTo(size)
            assertWithMessage("$name line height").that(approx(style.lineHeight.value, size * lineMultiplier, 0.05f)).isTrue()
            assertWithMessage("$name weight").that(style.fontWeight).isEqualTo(androidx.compose.ui.text.font.FontWeight(weight))
            if (row.getOrNull(4)?.contains("0.025em") == true) {
                assertWithMessage("$name tracking").that(style.letterSpacing.value).isWithin(0.01f).of(-0.025f * size)
            }
            if (row.getOrNull(4)?.contains("0.01em") == true) {
                assertWithMessage("$name tracking").that(style.letterSpacing.value).isWithin(0.01f).of(-0.01f * size)
            }
        }
    }

    @Test
    fun `dimens match the copied GqnDimens table`() {
        val actual = mapOf(
            "screenWidth" to GqnDimens.screenWidth,
            "screenHeight" to GqnDimens.screenHeight,
            "statusBar" to GqnDimens.statusBar,
            "pagePaddingH" to GqnDimens.pagePaddingH,
            "pagePaddingBottom" to GqnDimens.pagePaddingBottom,
            "topbarMinHeight" to GqnDimens.topbarMinHeight,
            "topbarPaddingH" to GqnDimens.topbarPaddingH,
            "iconButton" to GqnDimens.iconButton,
            "selectHeight" to GqnDimens.selectHeight,
            "selectPadding" to GqnDimens.selectPadding,
            "segTrackPadding" to GqnDimens.segTrackPadding,
            "segButtonHeight" to GqnDimens.segButtonHeight,
            "segButtonPaddingH" to GqnDimens.segButtonPaddingH,
            "switchWidth" to GqnDimens.switchWidth,
            "switchHeight" to GqnDimens.switchHeight,
            "switchThumb" to GqnDimens.switchThumb,
            "switchTravel" to GqnDimens.switchTravel,
            "buttonHeight" to GqnDimens.buttonHeight,
            "buttonPaddingH" to GqnDimens.buttonPaddingH,
            "buttonSmallHeight" to GqnDimens.buttonSmallHeight,
            "buttonSmallPaddingH" to GqnDimens.buttonSmallPaddingH,
            "buttonGhostHeight" to GqnDimens.buttonGhostHeight,
            "fieldHeight" to GqnDimens.fieldHeight,
            "fieldPaddingH" to GqnDimens.fieldPaddingH,
            "fieldRadius" to GqnDimens.fieldRadius,
            "pasteButtonHeight" to GqnDimens.pasteButtonHeight,
            "settingsRowMinHeight" to GqnDimens.settingsRowMinHeight,
            "settingsRowPaddingH" to GqnDimens.settingsRowPaddingH,
            "settingsRowPaddingV" to GqnDimens.settingsRowPaddingV,
            "kvRowMinHeight" to GqnDimens.kvRowMinHeight,
            "listItemMinHeight" to GqnDimens.listItemMinHeight,
            "listItemPaddingH" to GqnDimens.listItemPaddingH,
            "pillMinHeight" to GqnDimens.pillMinHeight,
            "giftPillMinHeight" to GqnDimens.giftPillMinHeight,
            "pillPaddingH" to GqnDimens.pillPaddingH,
            "noticePadding" to GqnDimens.noticePadding,
            "bannerPadding" to GqnDimens.bannerPadding,
            "menuPadding" to GqnDimens.menuPadding,
            "menuItemMinHeight" to GqnDimens.menuItemMinHeight,
            "toastPadding" to GqnDimens.toastPadding,
            "cardRadius" to GqnDimens.cardRadius,
            "tileRadius" to GqnDimens.tileRadius,
            "noticeRadius" to GqnDimens.noticeRadius,
            "overlayRadius" to GqnDimens.overlayRadius,
            "buttonRadius" to GqnDimens.buttonRadius,
            "smallRadius" to GqnDimens.smallRadius,
            "segmentRadius" to GqnDimens.segmentRadius,
            "grabberSize" to GqnDimens.grabberSize,
            "meterHeight" to GqnDimens.meterHeight,
            "meterRadius" to GqnDimens.meterRadius,
            "barMaxWidth" to GqnDimens.barMaxWidth,
            "trendHeight" to GqnDimens.trendHeight,
            "curvePlotHeight" to GqnDimens.curvePlotHeight,
            "hoursPlotHeight" to GqnDimens.hoursPlotHeight,
            "targetMin" to GqnDimens.targetMin,
        )
        val rows = section("GqnDimens")
        val names = rows.map { cellText(it[0]) }.toSet()
        assertWithMessage("every asserted dimens name is in the copied table").that(names)
            .containsAtLeastElementsIn(actual.keys)
        for (row in rows) {
            val name = cellText(row[0])
            val expected = actual[name] ?: continue // insets, min() forms and per-cent rows carry no base number
            val number = Regex("^\\s*(\\d+(?:\\.\\d+)?)").find(cellText(row[1]))?.groupValues?.get(1)?.toFloatOrNull()
                ?: continue // inset pairs, min()/max() forms and per-cent rows have no single base number
            assertWithMessage("dimens $name").that(expected.value).isEqualTo(number)
        }
    }
}
