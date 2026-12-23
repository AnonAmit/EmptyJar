package com.anonamit.emptyjar.ui.moment

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import java.time.LocalDate
import java.time.LocalTime

/**
 * Living ambience (v4.0.4): the jar room changes by itself with the
 * time of day and the weather. Auto is the default theme mode —
 * dawn peach, bright morning, warm afternoon, amber golden hour,
 * lavender-plum dusk, deep-chocolate night — tinted further by the
 * weather mood (sunny, cloudy, rainy, storm, snow, fog). Manual
 * themes stay one tap away in Settings and override Auto until Auto
 * is picked again.
 *
 * Weather comes from, in order: live location weather when the user
 * turned it on, a manual weather pick, or a sensible automatic
 * default derived from season and time of day. Nothing here ever
 * blocks on permission.
 */

enum class DayPeriod(
    val label: String,
    val description: String,
    val palette: UiPalette
) {
    DAWN(
        "Dawn",
        "Soft peach and rose, first light",
        UiPalette(
            dark = false,
            background = Color(0xFFF9E8DC),
            backgroundTop = Color(0xFFFDF0E2),
            backgroundBottom = Color(0xFFF3D9C6),
            parchment = Color(0xFFFFF3E6),
            surface = Color(0xFFFFF8EE),
            ink = Color(0xFF46302A),
            secondary = Color(0xFF7A5548),
            muted = Color(0xFFAC8574),
            hairline = Color(0xFFECD2BE),
            primary = Color(0xFF4A322A),
            onPrimary = Color(0xFFFFF3E6),
            butter = Color(0xFFF2C94C),
            lavender = Color(0xFFC3A6D8),
            butterSoft = Color(0xFFFBE3B8),
            lavenderSoft = Color(0xFFEBDFF5)
        )
    ),
    MORNING(
        "Morning",
        "Bright tea cream, the day opening",
        JarThemeMode.TEA_CREAM.palette
    ),
    AFTERNOON(
        "Afternoon",
        "Warm gold, long light",
        UiPalette(
            dark = false,
            background = Color(0xFFF7EAD0),
            backgroundTop = Color(0xFFFCF2D8),
            backgroundBottom = Color(0xFFEFDBAC),
            parchment = Color(0xFFFBF3DC),
            surface = Color(0xFFFFFAEA),
            ink = Color(0xFF40301E),
            secondary = Color(0xFF71563A),
            muted = Color(0xFFA3845E),
            hairline = Color(0xFFE6D3AC),
            primary = Color(0xFF40301E),
            onPrimary = Color(0xFFFBF3DC),
            butter = Color(0xFFF0BE3E),
            lavender = Color(0xFFB7A6E3),
            butterSoft = Color(0xFFFBE7A1),
            lavenderSoft = Color(0xFFDDD3F5)
        )
    ),
    GOLDEN_HOUR(
        "Golden hour",
        "Amber glow, slips lit warm",
        UiPalette(
            dark = false,
            background = Color(0xFFF6DFC0),
            backgroundTop = Color(0xFFFAEACB),
            backgroundBottom = Color(0xFFEAC894),
            parchment = Color(0xFFFAEDD2),
            surface = Color(0xFFFFF6E0),
            ink = Color(0xFF45301E),
            secondary = Color(0xFF7C5836),
            muted = Color(0xFFAC8558),
            hairline = Color(0xFFE4C99C),
            primary = Color(0xFF45301E),
            onPrimary = Color(0xFFFAEDD2),
            butter = Color(0xFFF2B93C),
            lavender = Color(0xFFBE9BD8),
            butterSoft = Color(0xFFFBE0A0),
            lavenderSoft = Color(0xFFE8D8F2)
        )
    ),
    DUSK(
        "Dusk",
        "Lavender plum, candles coming on",
        UiPalette(
            dark = true,
            background = Color(0xFF352A3D),
            backgroundTop = Color(0xFF42334C),
            backgroundBottom = Color(0xFF2A2133),
            parchment = Color(0xFF42334C),
            surface = Color(0xFF4A3A52),
            ink = Color(0xFFF6E9DC),
            secondary = Color(0xFFDCC6CE),
            muted = Color(0xFFB79FAE),
            hairline = Color(0xFF5E4A63),
            primary = Color(0xFFF2C94C),
            onPrimary = Color(0xFF3B2A20),
            butter = Color(0xFFF2C94C),
            lavender = Color(0xFFC3A6E3),
            butterSoft = Color(0xFF55432A),
            lavenderSoft = Color(0xFF4E4066)
        )
    ),
    NIGHT(
        "Night",
        "Deep chocolate, lamplight butter",
        JarThemeMode.NIGHT_LIBRARY.palette
    );

    companion object {
        /** Period for a device-local time. Boundaries in minutes. */
        fun forTime(time: LocalTime): DayPeriod {
            val m = time.hour * 60 + time.minute
            return when {
                m < 5 * 60 -> NIGHT
                m < 7 * 60 + 30 -> DAWN
                m < 11 * 60 + 30 -> MORNING
                m < 16 * 60 + 30 -> AFTERNOON
                m < 18 * 60 + 45 -> GOLDEN_HOUR
                m < 20 * 60 + 30 -> DUSK
                else -> NIGHT
            }
        }
    }
}

enum class WeatherMood(
    val label: String,
    val description: String,
    /** Palette tint blended over the time-of-day palette. */
    val tint: Color,
    /** 0..1 blend strength for backgrounds/surfaces. */
    val tintStrength: Float,
    /** Extra darkening of the room ground, 0..1. */
    val dim: Float
) {
    SUNNY(
        "Sunny", "Sun rays and dust motes",
        Color(0xFFFFE9B0), 0.16f, 0f
    ),
    CLOUDY(
        "Cloudy", "Soft clouds drifting over",
        Color(0xFFC9CFC9), 0.30f, 0.05f
    ),
    RAINY(
        "Rainy", "Rain on the glass, candles lit",
        Color(0xFF9FB4BC), 0.34f, 0.10f
    ),
    STORM(
        "Storm", "Heavy rain, far-off thunder glow",
        Color(0xFF6E7A8C), 0.44f, 0.20f
    ),
    SNOW(
        "Snow", "Quiet flakes settling",
        Color(0xFFE8EEF4), 0.30f, 0.02f
    ),
    FOG(
        "Fog", "Mist bands, everything hushed",
        Color(0xFFD8DCD2), 0.38f, 0.06f
    );

    companion object {
        fun fromName(name: String?): WeatherMood? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

        /** WMO weather codes (Open-Meteo) mapped to a mood. */
        fun fromWmoCode(code: Int): WeatherMood = when (code) {
            0, 1 -> SUNNY
            2, 3 -> CLOUDY
            45, 48 -> FOG
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> RAINY
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> STORM
            else -> CLOUDY
        }

        /**
         * Automatic weather when there is no live weather and no
         * manual pick: a gentle seasonal guess (Indian seasons,
         * where EmptyJar is made) shaped by the time of day, so the
         * room still lives and changes by itself offline.
         */
        fun automaticDefault(date: LocalDate, period: DayPeriod): WeatherMood {
            val month = date.monthValue
            return when {
                // Monsoon months lean rainy, stormier at dusk/night.
                month in 6..9 -> when (period) {
                    DayPeriod.DUSK, DayPeriod.NIGHT -> STORM
                    DayPeriod.DAWN, DayPeriod.MORNING -> CLOUDY
                    else -> RAINY
                }
                // Winter: foggy dawns, sunny days, hushed nights.
                month == 12 || month <= 2 -> when (period) {
                    DayPeriod.DAWN, DayPeriod.MORNING -> FOG
                    DayPeriod.NIGHT -> CLOUDY
                    else -> SUNNY
                }
                // Summer: bright, golden, clear nights.
                month in 3..5 -> when (period) {
                    DayPeriod.NIGHT -> CLOUDY
                    else -> SUNNY
                }
                // Post-monsoon autumn: soft cloud and sun.
                else -> when (period) {
                    DayPeriod.DAWN -> FOG
                    DayPeriod.AFTERNOON, DayPeriod.GOLDEN_HOUR -> SUNNY
                    else -> CLOUDY
                }
            }
        }
    }
}

/** Blend a base palette toward a weather tint. */
fun UiPalette.tintedBy(weather: WeatherMood): UiPalette {
    val t = weather.tint
    val s = weather.tintStrength
    val ground = { c: Color ->
        lerp(lerp(c, t, s), Color(0xFF241A12), weather.dim * 0.55f)
    }
    return copy(
        background = ground(background),
        backgroundTop = ground(backgroundTop),
        backgroundBottom = ground(backgroundBottom),
        parchment = lerp(parchment, t, s * 0.55f),
        surface = lerp(surface, t, s * 0.45f),
        hairline = lerp(hairline, t, s * 0.7f),
        butterSoft = lerp(butterSoft, t, s * 0.4f),
        lavenderSoft = lerp(lavenderSoft, t, s * 0.4f)
    )
}

/**
 * The resolved living ambience for right now. [weather] is null only
 * when a manual theme is picked and no weather was chosen — the
 * manual palette then shows exactly as picked.
 */
data class Ambience(
    val autoTheme: Boolean,
    val period: DayPeriod,
    val weather: WeatherMood?,
    /** Where the weather came from: live, manual, or automatic. */
    val weatherSource: String
) {
    /** Short label for home/settings, e.g. "Golden hour · Rainy". */
    val label: String
        get() = if (weather != null) {
            "${period.label} · ${weather.label}"
        } else {
            period.label
        }
}

val LocalAmbience = compositionLocalOf {
    Ambience(
        autoTheme = true,
        period = DayPeriod.MORNING,
        weather = WeatherMood.SUNNY,
        weatherSource = "automatic"
    )
}
