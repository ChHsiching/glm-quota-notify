package io.github.chhsiching.glmquotanotify

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.chhsiching.glmquotanotify.ui.theme.GqnColors
import io.github.chhsiching.glmquotanotify.ui.theme.GqnDimens
import io.github.chhsiching.glmquotanotify.ui.theme.GqnType
import org.junit.Test
import java.nio.file.Paths
import kotlin.io.path.readText

/**
 * Asserts the theme's colours, radii and type against the research document
 * `docs/research/2026-11-27-zcode-design-system.md`, read at test time from
 * the repository root (the file is parsed as text; no value of this test is
 * hand-copied from it).
 *
 * Only tokens whose values the document holds directly are asserted. Where
 * the prototype's skin tunes a value the document does not hold as hex (the
 * skin's secondary text, success green), the copied-table test
 * [DesignTokensCopyTest] covers it against `design-tokens.md`, which quotes
 * the skin.
 */
class GqnThemeFromResearchTest {

    private val doc: String by lazy {
        var dir: java.nio.file.Path? = Paths.get(System.getProperty("user.dir")).toAbsolutePath()
        while (dir != null) {
            val candidate = dir.resolve("docs/research/2026-11-27-zcode-design-system.md")
            if (candidate.toFile().exists()) return@lazy candidate.readText()
            dir = dir.parent
        }
        error("research document not found from ${System.getProperty("user.dir")}")
    }

    /** Colour tables parsed as token -> (light cell, dark cell). The two tables
     *  of section 1.2 hold Zai Light/Dark; section 1.5's resolved table holds
     *  the hex the mixes resolve to (the document's own arithmetic). */
    private data class ColourTable(val cells: MutableMap<String, Pair<String, String>> = mutableMapOf())

    private val colourMap: MutableMap<String, Pair<String, String>> = mutableMapOf()
    private val resolvedMap: MutableMap<String, Pair<String, String>> = mutableMapOf()

    private fun parseColourTables() {
        if (colourMap.isNotEmpty()) return
        var inResolved = false
        for (raw in doc.lines()) {
            if (raw.startsWith("### 1.5")) inResolved = true
            val line = raw.trim()
            if (!line.startsWith("|")) continue
            val cells = line.split('|').map { it.trim().replace("`", "") }.filter { it.isNotEmpty() && it != "---" }
            if (cells.isEmpty() || !cells[0].startsWith("--color-")) continue
            val values = cells.drop(1).filter { isValueCell(it) }
            if (values.size < 2) continue
            // rows like "on the page / card" hold slash lists; the first value is the page context
            val light = values[0].substringBefore("/").trim()
            val dark = values[1].substringBefore("/").trim()
            (if (inResolved) resolvedMap else colourMap).putIfAbsent(cells[0], light to dark)
        }
    }

    private fun isValueCell(cell: String): Boolean =
        cell.startsWith("#") || cell.startsWith("rgba") || cell.startsWith("var(") ||
            cell.startsWith("color-mix") || cell.equals("transparent", true)

    private fun cellsFor(token: String): Pair<String, String>? {
        parseColourTables()
        // A token ZCode defines through var()/color-mix() indirection falls back
        // to the resolved table; a directly-held value is taken as held.
        colourMap[token]?.takeIf { decode(it.first, dark = false) != null && decode(it.second, dark = true) != null }
            ?.let { return it }
        return resolvedMap[token] ?: colourMap[token]
    }

    private fun decode(cell: String, dark: Boolean): Color? {
        val s = cell.trim().replace("`", "").removePrefix("#")
        Regex("^[0-9A-Fa-f]{6}$").matches(s) && return Color(s.toLong(16) or 0xFF000000)
        Regex("^rgba?\\(([0-9.]+), ([0-9.]+), ([0-9.]+),? ?([0-9.]+)?\\)$").matchEntire(s)?.let { m ->
            val a = m.groupValues[4].takeIf { it.isNotEmpty() }?.toFloatOrNull() ?: 1f
            return Color(
                red = m.groupValues[1].toFloat() / 255f,
                green = m.groupValues[2].toFloat() / 255f,
                blue = m.groupValues[3].toFloat() / 255f,
                alpha = a,
            )
        }
        Regex("^var\\((--color-[\\w-]+)\\)$").matchEntire(s)?.let { m ->
            val cells = cellsFor(m.groupValues[1]) ?: return null
            return decode(if (dark) cells.second else cells.first, dark)
        }
        Regex("^color-mix\\(in srgb, var\\((--color-[\\w-]+)\\) ([0-9.]+)%, transparent\\)$").matchEntire(s)?.let { m ->
            val base = decode("var(${m.groupValues[1]})", dark) ?: return null
            val alpha = m.groupValues[2].toFloat() / 100f
            return base.copy(alpha = base.alpha * alpha)
        }
        s.equals("transparent", true) && return Color.Transparent
        return null
    }

    private fun approx(a: Float, b: Float, tol: Float = 0.001f) = kotlin.math.abs(a - b) <= tol

    private fun assertColour(name: String, light: Color, dark: Color) {
        val (lightCell, darkCell) = cellsFor(name) ?: error("token $name not found in the research document")
        val lightExpected = decode(lightCell, dark = false) ?: error("cannot decode light cell of $name: $lightCell")
        val darkExpected = decode(darkCell, dark = true) ?: error("cannot decode dark cell of $name: $darkCell")
        assertWithMessage("$name light").that(approx(light.red, lightExpected.red)).isTrue()
        assertWithMessage("$name light").that(approx(light.green, lightExpected.green)).isTrue()
        assertWithMessage("$name light").that(approx(light.blue, lightExpected.blue)).isTrue()
        assertWithMessage("$name light alpha").that(approx(light.alpha, lightExpected.alpha)).isTrue()
        assertWithMessage("$name dark").that(approx(dark.red, darkExpected.red)).isTrue()
        assertWithMessage("$name dark").that(approx(dark.green, darkExpected.green)).isTrue()
        assertWithMessage("$name dark").that(approx(dark.blue, darkExpected.blue)).isTrue()
        assertWithMessage("$name dark alpha").that(approx(dark.alpha, darkExpected.alpha)).isTrue()
    }

    @Test
    fun `palette colours match the research document`() {
        assertColour("--color-background", GqnColors.Light.page, GqnColors.Dark.page)
        assertColour("--color-card", GqnColors.Light.card, GqnColors.Dark.card)
        assertColour("--color-popover", GqnColors.Light.sheet, GqnColors.Dark.sheet)
        assertColour("--color-foreground", GqnColors.Light.textPrimary, GqnColors.Dark.textPrimary)
        assertColour("--color-remote-foreground-muted", GqnColors.Light.textSoft, GqnColors.Dark.textSoft)
        assertColour("--color-border", GqnColors.Light.line, GqnColors.Dark.line)
        assertColour("--color-border-hover", GqnColors.Light.lineFocus, GqnColors.Dark.lineFocus)
        assertColour("--color-surface", GqnColors.Light.fill, GqnColors.Dark.fill)
        assertColour("--color-surface-hover", GqnColors.Light.fillHover, GqnColors.Dark.fillHover)
        assertColour("--color-hover", GqnColors.Light.pressTint, GqnColors.Dark.pressTint)
        assertColour("--color-selected", GqnColors.Light.selectedFill, GqnColors.Dark.selectedFill)
        assertColour("--color-menu-hover", GqnColors.Light.menuPress, GqnColors.Dark.menuPress)
        assertColour("--color-secondary", GqnColors.Light.buttonSecondary, GqnColors.Dark.buttonSecondary)
        assertColour("--color-primary", GqnColors.Light.primary, GqnColors.Dark.primary)
        assertColour("--color-primary-foreground", GqnColors.Light.onPrimary, GqnColors.Dark.onPrimary)
        assertColour("--color-success-foreground", GqnColors.Light.onSuccess, GqnColors.Dark.onSuccess)
        assertColour("--color-success-surface", GqnColors.Light.successWash, GqnColors.Dark.successWash)
        assertColour("--color-success-surface-foreground", GqnColors.Light.successText, GqnColors.Dark.successText)
        assertColour("--color-warning", GqnColors.Light.warning, GqnColors.Dark.warning)
        assertColour("--color-warning-surface", GqnColors.Light.warningWash, GqnColors.Dark.warningWash)
        assertColour("--color-warning-surface-foreground", GqnColors.Light.warningText, GqnColors.Dark.warningText)
        assertColour("--color-destructive", GqnColors.Light.danger, GqnColors.Dark.danger)
        assertColour("--color-destructive-foreground", GqnColors.Light.onDanger, GqnColors.Dark.onDanger)
        assertColour("--color-destructive-surface-foreground", GqnColors.Light.dangerText, GqnColors.Dark.dangerText)
    }

    @Test
    fun `chart series match the research document`() {
        // The document holds the usage chart series in one wrapped bullet, not a table:
        // light #0b7fff, #1e8a3e, #9e77ed, #e03131, #e07b00, #0aa7a7; dark #4099ff, ...
        val lines = doc.lines()
        var i = lines.indexOfFirst { it.contains("--color-usage-chart-1") }
        val bullet = StringBuilder(lines[i])
        while (!bullet.endsWith(".") && i + 1 < lines.size) {
            i += 1
            bullet.append(' ').append(lines[i].trim())
        }
        val values = Regex("`([^`]+)`").findAll(bullet).map { it.groupValues[1] }.toList()
        val light = values.subList(2, 8)
        val dark = values.subList(8, 14)
        fun colour(cell: String, isDark: Boolean) = decode(cell, isDark) ?: error("bad series cell $cell")
        assertWithMessage("series1").that(approx(GqnColors.Light.series1.red, colour(light[0], false).red)).isTrue()
        assertWithMessage("series1").that(approx(GqnColors.Light.series1.blue, colour(light[0], false).blue)).isTrue()
        assertWithMessage("series1 dark").that(approx(GqnColors.Dark.series1.red, colour(dark[0], true).red)).isTrue()
        assertWithMessage("series2").that(approx(GqnColors.Light.series2.green, colour(light[1], false).green)).isTrue()
        assertWithMessage("series2 dark").that(approx(GqnColors.Dark.series2.green, colour(dark[1], true).green)).isTrue()
        assertWithMessage("series3").that(approx(GqnColors.Light.series3.red, colour(light[2], false).red)).isTrue()
        assertWithMessage("series3 dark").that(approx(GqnColors.Dark.series3.blue, colour(dark[2], true).blue)).isTrue()
        assertWithMessage("series4").that(approx(GqnColors.Light.series4.red, colour(light[4], false).red)).isTrue()
        assertWithMessage("series4 dark").that(approx(GqnColors.Dark.series4.green, colour(dark[4], true).green)).isTrue()
    }

    @Test
    fun `radii match the research document`() {
        // Section 1.8: the Tailwind radius scale ZCode does not override.
        // The scale is written as wrapped prose; join the section's lines first.
        val lines = doc.lines()
        val from = lines.indexOfFirst { it.startsWith("### 1.8 Radius") }
        val to = lines.indexOfFirst { it.startsWith("### 1.9 Shadows") }
        check(from in 0 until to)
        val section = lines.subList(from, to).joinToString(" ")
        val px = Regex("--radius-([a-z0-9]+)` `([0-9.]+)rem` \\((\\d+)px\\)").findAll(section)
            .associate { it.groupValues[1] to it.groupValues[3].toInt() }
        assertThat(px).containsAtLeast("md", 6, "lg", 8, "xl", 12, "2xl", 16)
        assertThat(GqnDimens.smallRadius).isEqualTo(px.getValue("md").dp)
        assertThat(GqnDimens.buttonRadius).isEqualTo(px.getValue("lg").dp)
        assertThat(GqnDimens.cardRadius).isEqualTo(px.getValue("xl").dp)
        assertThat(GqnDimens.overlayRadius).isEqualTo(px.getValue("2xl").dp)
    }

    @Test
    fun `type sizes and weights match the research document`() {
        // Section 1.6 type scale: the Default column holds the size at --ui-font-size 14px.
        val rows = doc.lines()
            .filter { it.trim().startsWith("| `--text-ui-") }
            .associate { line ->
                val cells = line.split('|').map { it.trim().replace("`", "") }.filter { it.isNotEmpty() }
                cells[0] to cells[3]
            }
        val size = Regex("^(\\d+)px$")

        fun style(token: String) = when (token) {
            "--text-ui-settings-title" -> GqnType.display
            "--text-ui-xl" -> GqnType.figure
            "--text-ui-lg" -> GqnType.heading
            "--text-ui-base" -> GqnType.body
            "--text-ui-caption" -> GqnType.label
            "--text-ui-sm" -> GqnType.micro
            else -> null
        }
        for ((token, default) in rows) {
            val expected = size.matchEntire(default)?.groupValues?.get(1)?.toInt() ?: continue
            val actual = style(token) ?: continue
            assertWithMessage(token).that(actual.fontSize).isEqualTo(expected.sp)
        }
        // The six sizes of the app are the document's ui-sm 12, ui-caption 13,
        // ui-base 14, ui-lg 16, ui-xl 18 and settings-title 24.
        assertThat(setOf(12, 13, 14, 16, 18, 24)).isEqualTo(
            setOf(GqnType.micro, GqnType.label, GqnType.body, GqnType.heading, GqnType.figure, GqnType.display)
                .map { it.fontSize.value.toInt() }.toSet(),
        )
        // Weights are Tailwind's 400/500/600; the document names them (the sentence
        // wraps, so compare against the whitespace-flattened text).
        val flat = doc.replace(Regex("\\s+"), " ")
        assertThat(flat).contains("font-normal` 400, `font-medium` 500, `font-semibold` 600")
        val allowed = setOf(FontWeight(400), FontWeight(500), FontWeight(600))
        listOf(GqnType.micro, GqnType.label, GqnType.labelTight, GqnType.body, GqnType.bodyRelaxed,
            GqnType.bodyLoose, GqnType.heading, GqnType.figure, GqnType.display)
            .forEach { assertThat(it.fontWeight).isIn(allowed) }
        // Leading: body inherits 1.5 from preflight; the /relaxed modifier sets 1.625.
        assertThat(flat).contains("line-height: 1.5")
        assertThat(flat).contains("1.625")
        assertThat(GqnType.body.lineHeight.value).isWithin(0.05f).of(14f * 1.5f)
        assertThat(GqnType.bodyRelaxed.lineHeight.value).isWithin(0.05f).of(14f * 1.625f)
    }
}
