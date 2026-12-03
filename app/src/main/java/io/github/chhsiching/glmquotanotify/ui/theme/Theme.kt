package io.github.chhsiching.glmquotanotify.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The palette, type roles and shapes of the current theme. */
val LocalGqnColors = staticCompositionLocalOf { GqnColors.Light }
val LocalGqnType = staticCompositionLocalOf { GqnType.all }
val LocalGqnShapes = staticCompositionLocalOf { GqnShapes }

/** Reads the skin's tokens inside a composition. */
object GqnTheme {
    val colors: GqnPalette
        @Composable get() = LocalGqnColors.current
    val type: GqnType
        @Composable get() = LocalGqnType.current
    val shapes: GqnShapes
        @Composable get() = LocalGqnShapes.current
}

/**
 * The app theme: ZCode's design language with Material3 underneath. Every
 * value the tokens define is the prototype's; no Material default survives
 * where a token exists, the surfaces carry no elevation tint, and the type
 * roles are the skin's.
 */
@Composable
fun GqnTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) GqnColors.Dark else GqnColors.Light
    val type = GqnType.all

    CompositionLocalProvider(
        LocalGqnColors provides palette,
        LocalGqnType provides type,
        LocalGqnShapes provides GqnShapes,
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme(palette),
            typography = materialTypography(type),
            shapes = GqnShapes.material,
            content = content,
        )
    }
}

/** Maps the skin's palette onto Material3's slots; unused slots take the
 *  nearest token, never a Material default. */
private fun materialColorScheme(p: GqnPalette): ColorScheme = ColorScheme(
    primary = p.primary,
    onPrimary = p.onPrimary,
    primaryContainer = p.buttonSecondary,
    onPrimaryContainer = p.textPrimary,
    inversePrimary = p.primary,
    secondary = p.primary,
    onSecondary = p.onPrimary,
    secondaryContainer = p.buttonSecondary,
    onSecondaryContainer = p.textPrimary,
    tertiary = p.series1,
    onTertiary = p.onPrimary,
    tertiaryContainer = p.fill,
    onTertiaryContainer = p.textPrimary,
    background = p.page,
    onBackground = p.textPrimary,
    surface = p.page,
    onSurface = p.textPrimary,
    surfaceVariant = p.fill,
    onSurfaceVariant = p.textSecondary,
    surfaceTint = Color.Transparent, // the skin elevates with shadows only, never a tint
    inverseSurface = p.textPrimary,
    inverseOnSurface = p.page,
    error = p.danger,
    onError = p.onDanger,
    errorContainer = p.dangerWash,
    onErrorContainer = p.dangerText,
    outline = p.line,
    outlineVariant = p.rowRule,
    scrim = p.scrim,
    surfaceBright = p.page,
    surfaceDim = p.page,
    surfaceContainer = p.card,
    surfaceContainerHigh = p.card,
    surfaceContainerHighest = p.card,
    surfaceContainerLow = p.page,
    surfaceContainerLowest = p.card,
)

/** Maps the skin's type roles onto Material3's slots. */
private fun materialTypography(t: GqnType): Typography = Typography(
    displayLarge = t.display,
    displayMedium = t.display,
    displaySmall = t.display,
    headlineLarge = t.heading,
    headlineMedium = t.heading,
    headlineSmall = t.heading,
    titleLarge = t.heading,
    titleMedium = t.heading,
    titleSmall = t.body,
    bodyLarge = t.body,
    bodyMedium = t.body,
    bodySmall = t.label,
    labelLarge = t.body,
    labelMedium = t.label,
    labelSmall = t.micro,
)
