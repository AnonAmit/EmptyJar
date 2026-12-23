package com.anonamit.emptyjar.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * EmptyJar v4.0.0 palette — warm cream/parchment, chocolate brown.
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
val BgLight = Color(0xFFF6EEDD)
val SurfaceLight = Color(0xFFFFFBF0)
/** Muted fill: search fields, segmented tracks, icon tiles. */
val SurfaceMutedLight = Color(0xFFF1E4CC)
val TextLight = Color(0xFF3B2A20)
val TextSecondaryLight = Color(0xFF7A5F4C)
val TextTertiaryLight = Color(0xFFB39B82)
val SeparatorLight = Color(0xFFE3D5BE)
val AccentLight = Color(0xFF3B2A20)
val AccentContainerLight = Color(0xFFFBE7A1)
val OnAccentContainerLight = Color(0xFF5F4310)
val ErrorLight = Color(0xFFD70015)
val ErrorContainerLight = Color(0xFFFCE8E9)

// --- Dark ---
val BgDark = Color(0xFF211812)
val SurfaceDark = Color(0xFF2E211A)
val SurfaceMutedDark = Color(0xFF3A2A20)
val TextDark = Color(0xFFF6EEDD)
val TextSecondaryDark = Color(0xFFC9B096)
val TextTertiaryDark = Color(0xFF9A7B63)
val SeparatorDark = Color(0xFF4A3828)
val AccentDark = Color(0xFFF2C94C)
val AccentContainerDark = Color(0xFF4A3A1E)
val OnAccentContainerDark = Color(0xFFFBE7A1)
val ErrorDark = Color(0xFFFF453A)
val ErrorContainerDark = Color(0xFF3D1410)

// --- Paper (memory slips only) ---
/** Ivory writing paper on the neutral background. */
val PaperLight = Color(0xFFFBF5E6)
val PaperInkLight = Color(0xFF3B2A20)
val PaperLineLight = Color(0xFFE3D5BE)
val PaperEdgeLight = Color(0xFFDCC7A6)

/** Dark-mode paper: soft charcoal stock, light ink. */
val PaperDark = Color(0xFF3A2A20)
val PaperInkDark = Color(0xFFF6EEDD)
val PaperLineDark = Color(0xFF4A3828)
val PaperEdgeDark = Color(0xFF543E2C)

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
