package com.anonamit.emptyjar.ui.moment

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * UI themes (v4.0.2): the app-chrome palette — background, cards,
 * pills, dock, buttons, Wrapped/Break — chosen in Settings and
 * persisted device-locally as `uiTheme` in SettingsStore.
 *
 * Themes are independent of the room backdrop (Tea / Library / Rainy
 * stays a painted scene choice on home). [JarThemeMode.TEA_CREAM] is
 * the default and matches the v4.0.1 home exactly. Every theme stays
 * in the warm Moment Jar family: no blue, no pure black.
 */
data class UiPalette(
    val dark: Boolean,
    val background: Color,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val parchment: Color,
    /** Frosted card surface. */
    val surface: Color,
    val ink: Color,
    val secondary: Color,
    val muted: Color,
    val hairline: Color,
    /** Primary pill/button fill. */
    val primary: Color,
    val onPrimary: Color,
    val butter: Color,
    val lavender: Color,
    val butterSoft: Color,
    val lavenderSoft: Color
)

enum class JarThemeMode(
    val label: String,
    val description: String,
    val palette: UiPalette
) {
    TEA_CREAM(
        "Tea Cream",
        "Warm cream and chocolate, the original room",
        UiPalette(
            dark = false,
            background = Color(0xFFF6EEDD),
            backgroundTop = Color(0xFFFBF3DF),
            backgroundBottom = Color(0xFFEFDFC2),
            parchment = Color(0xFFFBF5E6),
            surface = Color(0xFFFFFBF0),
            ink = Color(0xFF3B2A20),
            secondary = Color(0xFF6B4F3A),
            muted = Color(0xFF9A7B63),
            hairline = Color(0xFFE3D5BE),
            primary = Color(0xFF3B2A20),
            onPrimary = Color(0xFFFBF5E6),
            butter = Color(0xFFF2C94C),
            lavender = Color(0xFFB7A6E3),
            butterSoft = Color(0xFFFBE7A1),
            lavenderSoft = Color(0xFFDDD3F5)
        )
    ),
    NIGHT_LIBRARY(
        "Night Library",
        "Deep chocolate, lamplight butter",
        UiPalette(
            dark = true,
            background = Color(0xFF241811),
            backgroundTop = Color(0xFF2E211A),
            backgroundBottom = Color(0xFF1D130D),
            parchment = Color(0xFF2E211A),
            surface = Color(0xFF3B2A20),
            ink = Color(0xFFF6EEDD),
            secondary = Color(0xFFD8C3A5),
            muted = Color(0xFFB39B82),
            hairline = Color(0xFF54402F),
            primary = Color(0xFFF2C94C),
            onPrimary = Color(0xFF3B2A20),
            butter = Color(0xFFF2C94C),
            lavender = Color(0xFFB7A6E3),
            butterSoft = Color(0xFF4A3A1E),
            lavenderSoft = Color(0xFF3E3555)
        )
    ),
    RAINY_SLATE(
        "Rainy Slate",
        "Quiet slate and stone, candle-warm accents",
        UiPalette(
            dark = false,
            background = Color(0xFFE9E7DE),
            backgroundTop = Color(0xFFF2F0E7),
            backgroundBottom = Color(0xFFDCDACD),
            parchment = Color(0xFFF4F1E8),
            surface = Color(0xFFF7F5EC),
            ink = Color(0xFF2F3A3A),
            secondary = Color(0xFF55645F),
            muted = Color(0xFF8A968F),
            hairline = Color(0xFFD5D8CE),
            primary = Color(0xFF33413F),
            onPrimary = Color(0xFFF4F1E8),
            butter = Color(0xFFE9C46A),
            lavender = Color(0xFFA8B8D8),
            butterSoft = Color(0xFFF6E3B4),
            lavenderSoft = Color(0xFFDCE4F2)
        )
    ),
    SAKURA_BLUSH(
        "Sakura Blush",
        "Blossom blush and plum-brown ink",
        UiPalette(
            dark = false,
            background = Color(0xFFFBEFEA),
            backgroundTop = Color(0xFFFFF5F0),
            backgroundBottom = Color(0xFFF6DFD8),
            parchment = Color(0xFFFFF6F0),
            surface = Color(0xFFFFFAF6),
            ink = Color(0xFF4A2C2A),
            secondary = Color(0xFF8A5A52),
            muted = Color(0xFFB98A7E),
            hairline = Color(0xFFF0D9CE),
            primary = Color(0xFF5C3530),
            onPrimary = Color(0xFFFFF6F0),
            butter = Color(0xFFF2C94C),
            lavender = Color(0xFFC3A6D8),
            butterSoft = Color(0xFFFBE7A1),
            lavenderSoft = Color(0xFFEBDFF5)
        )
    ),
    MATCHA(
        "Matcha",
        "Soft matcha green and warm cream",
        UiPalette(
            dark = false,
            background = Color(0xFFEEF0DF),
            backgroundTop = Color(0xFFF6F7EA),
            backgroundBottom = Color(0xFFE0E4C6),
            parchment = Color(0xFFF6F7EA),
            surface = Color(0xFFFBFCEF),
            ink = Color(0xFF35402A),
            secondary = Color(0xFF5F6B4A),
            muted = Color(0xFF93A07E),
            hairline = Color(0xFFDCE0C4),
            primary = Color(0xFF3E4A2E),
            onPrimary = Color(0xFFF6F7EA),
            butter = Color(0xFFEFC65C),
            lavender = Color(0xFFB7A6E3),
            butterSoft = Color(0xFFF6E3B4),
            lavenderSoft = Color(0xFFDDD3F5)
        )
    );

    companion object {
        fun fromName(name: String?): JarThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: TEA_CREAM
    }
}

/** Active UI palette; defaults to Tea Cream outside a provider. */
val LocalUiPalette = compositionLocalOf { JarThemeMode.TEA_CREAM.palette }
