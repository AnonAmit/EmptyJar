package com.anonamit.emptyjar.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import com.anonamit.emptyjar.ui.moment.JarThemeMode
import com.anonamit.emptyjar.ui.moment.LocalUiPalette
import com.anonamit.emptyjar.ui.moment.UiPalette

/**
 * EmptyJar v4 theme: warm cream room, chocolate brown, serif display
 * for all UI type. The editorial serif lives in [MemoryTextStyle] and
 * is used only for the words of a memory.
 *
 * v4.0.4: Auto is the default theme mode — MainActivity resolves
 * the living palette (time of day tinted by weather) and passes it
 * as [palette]; manual themes (Tea Cream, Night Library, Rainy
 * Slate, Sakura Blush, Matcha) override it from Settings. Palette
 * changes crossfade smoothly (instant with reduced motion). The
 * Material scheme and [LocalUiPalette] both derive from the
 * animated palette, and status/navigation bar icon contrast
 * follows it.
 */

private val LightColors = lightColorScheme(
    primary = AccentLight,
    onPrimary = Color.White,
    primaryContainer = AccentContainerLight,
    onPrimaryContainer = OnAccentContainerLight,
    secondary = TextSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SurfaceMutedLight,
    onSecondaryContainer = TextLight,
    tertiary = AccentLight,
    onTertiary = Color.White,
    tertiaryContainer = AccentContainerLight,
    onTertiaryContainer = OnAccentContainerLight,
    error = ErrorLight,
    onError = Color.White,
    errorContainer = ErrorContainerLight,
    onErrorContainer = ErrorLight,
    background = BgLight,
    onBackground = TextLight,
    surface = SurfaceLight,
    onSurface = TextLight,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = SurfaceLight,
    surfaceContainer = SurfaceMutedLight,
    surfaceContainerHigh = SurfaceMutedLight,
    surfaceContainerHighest = Color(0xFFEAD9B8),
    outline = TextTertiaryLight,
    outlineVariant = SeparatorLight,
    scrim = Color.Black,
    inverseSurface = TextLight,
    inverseOnSurface = BgLight,
    inversePrimary = AccentDark
)

private val DarkColors = darkColorScheme(
    primary = AccentDark,
    onPrimary = Color(0xFF3B2A20),
    primaryContainer = AccentContainerDark,
    onPrimaryContainer = OnAccentContainerDark,
    secondary = TextSecondaryDark,
    onSecondary = Color(0xFF3B2A20),
    secondaryContainer = SurfaceMutedDark,
    onSecondaryContainer = TextDark,
    tertiary = AccentDark,
    onTertiary = Color(0xFF3B2A20),
    tertiaryContainer = AccentContainerDark,
    onTertiaryContainer = OnAccentContainerDark,
    error = ErrorDark,
    onError = Color.White,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorDark,
    background = BgDark,
    onBackground = TextDark,
    surface = SurfaceDark,
    onSurface = TextDark,
    surfaceVariant = SurfaceMutedDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = BgDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceMutedDark,
    surfaceContainerHigh = Color(0xFF3A2A20),
    surfaceContainerHighest = Color(0xFF4A3828),
    outline = TextTertiaryDark,
    outlineVariant = SeparatorDark,
    scrim = Color.Black,
    inverseSurface = TextDark,
    inverseOnSurface = BgDark,
    inversePrimary = AccentLight
)

/**
 * System sans throughout. Scale follows a large-title hierarchy:
 * display = screen large title, headline = section/prompt,
 * title = row titles, body = reading text, label = controls/captions.
 */
private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.4).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 23.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(EJRadius.xs),
    small = RoundedCornerShape(EJRadius.sm),
    medium = RoundedCornerShape(EJRadius.md),
    large = RoundedCornerShape(EJRadius.lg),
    extraLarge = RoundedCornerShape(EJRadius.xl)
)

/** Appearance preference values persisted in SettingsStore. */
object AppearanceMode {
    const val SYSTEM = "SYSTEM"
    const val LIGHT = "LIGHT"
    const val DARK = "DARK"
}

/** Material scheme derived from a UI-theme palette. */
private fun schemeFor(palette: UiPalette) =
    if (palette.dark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.butterSoft,
            onPrimaryContainer = palette.ink,
            secondary = palette.secondary,
            onSecondary = palette.background,
            secondaryContainer = palette.surface,
            onSecondaryContainer = palette.ink,
            tertiary = palette.lavender,
            onTertiary = palette.background,
            tertiaryContainer = palette.lavenderSoft,
            onTertiaryContainer = palette.ink,
            error = ErrorDark,
            onError = Color.White,
            errorContainer = ErrorContainerDark,
            onErrorContainer = ErrorDark,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.parchment,
            onSurface = palette.ink,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.secondary,
            surfaceContainerLowest = palette.background,
            surfaceContainerLow = palette.parchment,
            surfaceContainer = palette.surface,
            surfaceContainerHigh = palette.surface,
            surfaceContainerHighest = palette.hairline,
            outline = palette.muted,
            outlineVariant = palette.hairline,
            scrim = Color(0xFF2A1D15),
            inverseSurface = palette.ink,
            inverseOnSurface = palette.background,
            inversePrimary = palette.primary
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.butterSoft,
            onPrimaryContainer = palette.ink,
            secondary = palette.secondary,
            onSecondary = Color.White,
            secondaryContainer = palette.parchment,
            onSecondaryContainer = palette.ink,
            tertiary = palette.lavender,
            onTertiary = Color.White,
            tertiaryContainer = palette.lavenderSoft,
            onTertiaryContainer = palette.ink,
            error = ErrorLight,
            onError = Color.White,
            errorContainer = ErrorContainerLight,
            onErrorContainer = ErrorLight,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.surface,
            onSurface = palette.ink,
            surfaceVariant = palette.parchment,
            onSurfaceVariant = palette.secondary,
            surfaceContainerLowest = palette.surface,
            surfaceContainerLow = palette.surface,
            surfaceContainer = palette.parchment,
            surfaceContainerHigh = palette.parchment,
            surfaceContainerHighest = palette.hairline,
            outline = palette.muted,
            outlineVariant = palette.hairline,
            scrim = Color(0xFF2A1D15),
            inverseSurface = palette.ink,
            inverseOnSurface = palette.background,
            inversePrimary = palette.butter
        )
    }

@Composable
fun EmptyJarTheme(
    jarTheme: JarThemeMode = JarThemeMode.TEA_CREAM,
    palette: UiPalette = jarTheme.palette,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = animatedPalette(palette, reducedMotion)
    // Keep system-bar icons readable against the chosen theme.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = !palette.dark
            controller.isAppearanceLightNavigationBars = !palette.dark
        }
    }
    CompositionLocalProvider(LocalUiPalette provides palette) {
        MaterialTheme(
            colorScheme = schemeFor(palette),
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

/**
 * Crossfades every palette colour toward [target] so dawn, dusk and
 * weather shifts melt into each other instead of snapping. Reduced
 * motion switches instantly. The dark flag follows the target.
 */
@Composable
private fun animatedPalette(target: UiPalette, reducedMotion: Boolean): UiPalette {
    val spec = tween<Color>(durationMillis = if (reducedMotion) 0 else 1400)
    val background by animateColorAsState(target.background, spec, label = "bg")
    val backgroundTop by animateColorAsState(target.backgroundTop, spec, label = "bgTop")
    val backgroundBottom by animateColorAsState(
        target.backgroundBottom, spec, label = "bgBottom"
    )
    val parchment by animateColorAsState(target.parchment, spec, label = "parchment")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val ink by animateColorAsState(target.ink, spec, label = "ink")
    val secondary by animateColorAsState(target.secondary, spec, label = "secondary")
    val muted by animateColorAsState(target.muted, spec, label = "muted")
    val hairline by animateColorAsState(target.hairline, spec, label = "hairline")
    val primary by animateColorAsState(target.primary, spec, label = "primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "onPrimary")
    val butter by animateColorAsState(target.butter, spec, label = "butter")
    val lavender by animateColorAsState(target.lavender, spec, label = "lavender")
    val butterSoft by animateColorAsState(target.butterSoft, spec, label = "butterSoft")
    val lavenderSoft by animateColorAsState(
        target.lavenderSoft, spec, label = "lavenderSoft"
    )
    return UiPalette(
        dark = target.dark,
        background = background,
        backgroundTop = backgroundTop,
        backgroundBottom = backgroundBottom,
        parchment = parchment,
        surface = surface,
        ink = ink,
        secondary = secondary,
        muted = muted,
        hairline = hairline,
        primary = primary,
        onPrimary = onPrimary,
        butter = butter,
        lavender = lavender,
        butterSoft = butterSoft,
        lavenderSoft = lavenderSoft
    )
}
