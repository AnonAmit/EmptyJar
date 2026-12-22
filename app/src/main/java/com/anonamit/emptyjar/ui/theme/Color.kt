package com.anonamit.emptyjar.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * EmptyJar v3.0.0 palette — cool neutral studio, ice-blue accent.
 *
 * Fixed contract (shared with the jar renderer, whose scene background
 * matches [BgLight] / [BgDark] exactly):
 * - Light: bg #F5F5F7, surface #FFFFFF, text #1D1D1F, secondary #6E6E73,
 *   accent #007AFF.
 * - Dark: bg #0B0B0D, surface #171719, text #F5F5F7, secondary #A1A1AA,
 *   accent #0A84FF.
 *
 * No orange, yellow, or amber anywhere in the UI. The only warm surface
 * left is the paper slip itself (ivory in light mode, soft charcoal
 * stock in dark mode) — paper is content, not chrome.
 */

// --- Light ---
val BgLight = Color(0xFFF5F5F7)
val SurfaceLight = Color(0xFFFFFFFF)
/** Muted fill: search fields, segmented tracks, icon tiles. */
val SurfaceMutedLight = Color(0xFFECECF0)
val TextLight = Color(0xFF1D1D1F)
val TextSecondaryLight = Color(0xFF6E6E73)
val TextTertiaryLight = Color(0xFFAEAEB2)
val SeparatorLight = Color(0xFFD9D9DE)
val AccentLight = Color(0xFF007AFF)
val AccentContainerLight = Color(0xFFE3EFFF)
val OnAccentContainerLight = Color(0xFF0040A0)
val ErrorLight = Color(0xFFD70015)
val ErrorContainerLight = Color(0xFFFCE8E9)

// --- Dark ---
val BgDark = Color(0xFF0B0B0D)
val SurfaceDark = Color(0xFF171719)
val SurfaceMutedDark = Color(0xFF232327)
val TextDark = Color(0xFFF5F5F7)
val TextSecondaryDark = Color(0xFFA1A1AA)
val TextTertiaryDark = Color(0xFF636366)
val SeparatorDark = Color(0xFF2C2C30)
val AccentDark = Color(0xFF0A84FF)
val AccentContainerDark = Color(0xFF0A2A4D)
val OnAccentContainerDark = Color(0xFFB9D9FF)
val ErrorDark = Color(0xFFFF453A)
val ErrorContainerDark = Color(0xFF3D1410)

// --- Paper (memory slips only) ---
/** Ivory writing paper on the neutral background. */
val PaperLight = Color(0xFFFDFCF7)
val PaperInkLight = Color(0xFF1D1D1F)
val PaperLineLight = Color(0xFFE7E5DC)
val PaperEdgeLight = Color(0xFFE3E1D8)

/** Dark-mode paper: soft charcoal stock, light ink. */
val PaperDark = Color(0xFF202023)
val PaperInkDark = Color(0xFFF5F5F7)
val PaperLineDark = Color(0xFF2E2E33)
val PaperEdgeDark = Color(0xFF333338)

// --- Legacy v2 names, remapped ---
// Wrapped/Break screens (another workstream) still import a few of
// these. They now resolve to the v3 neutral/accent palette so nothing
// amber survives anywhere. Do not use in new code.
val Cream = BgLight
val Paper = PaperLight
val PaperWarm = SurfaceMutedLight
val Amber = AccentLight
val AmberDeep = AccentLight
val AmberSoft = AccentContainerLight
val AmberDark = AccentLight
val AmberDarker = AccentLight
val AmberGlow = AccentDark
val Ink = TextLight
val InkSoft = TextSecondaryLight
val InkDeep = TextLight
val Sage = TextSecondaryLight
val SageDark = TextSecondaryLight
val Coral = ErrorLight
val CoralDark = ErrorLight
val Peach = SurfaceMutedLight
val RoseSoft = SurfaceMutedLight
val HoneyLight = BgLight
val PaperLine = PaperLineLight
val PaperShadow = Color(0xFF1D1D1F)
val GlassWhite = Color(0xFFFFFFFF)
val GlassWarm = SurfaceLight
val GlassNight = SurfaceDark
val GlassNightDeep = BgDark
val NightBg = BgDark
val NightBgDeep = BgDark
val NightSurface = SurfaceDark
val NightCard = SurfaceDark
val NightInk = TextDark
val NightInkSoft = TextSecondaryDark
val NightAmber = AccentDark
