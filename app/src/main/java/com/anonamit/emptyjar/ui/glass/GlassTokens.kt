package com.anonamit.emptyjar.ui.glass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.AmberGlow
import com.anonamit.emptyjar.ui.theme.GlassNight
import com.anonamit.emptyjar.ui.theme.GlassWarm
import com.anonamit.emptyjar.ui.theme.GlassWhite
import com.anonamit.emptyjar.ui.theme.PaperShadow

/**
 * Liquid Glass design tokens for EmptyJar v2.0.0.
 *
 * Spacing follows a 4dp system; radii favour generous 28dp+ corners;
 * glass colours are translucent layers (base tint + vertical light
 * gradient + luminous border + warm inner glow) tuned per theme so text
 * placed on top keeps safe contrast in both light and dark mode.
 */

object GlassSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    /** Horizontal screen gutter. */
    val screen = 20.dp
    /** Bottom clearance so scroll content clears the floating nav pill. */
    val navClearance = 108.dp
}

object GlassRadius {
    val card = 28.dp
    val sheet = 32.dp
    val button = 28.dp
    val small = 16.dp
    val paper = 12.dp
    val pill = 999.dp
    val chip = 999.dp
}

/** True when the active colour scheme is a dark one. */
@Composable
@ReadOnlyComposable
fun isGlassDark(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * The layered colours that make a glass surface. [base] is the translucent
 * body tint, [lightTop]/[lightBottom] form the vertical light gradient,
 * [borderTop]/[borderBottom] the luminous edge, [glow] the warm inner
 * light, and [shadow] the soft cast colour.
 */
data class GlassPalette(
    val base: Color,
    val lightTop: Color,
    val lightBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val glow: Color,
    val shadow: Color,
    val scrim: Color
)

@Composable
@ReadOnlyComposable
fun glassPalette(): GlassPalette =
    if (isGlassDark()) {
        GlassPalette(
            base = GlassNight.copy(alpha = 0.52f),
            lightTop = GlassWhite.copy(alpha = 0.13f),
            lightBottom = GlassWhite.copy(alpha = 0.03f),
            borderTop = GlassWhite.copy(alpha = 0.34f),
            borderBottom = GlassWhite.copy(alpha = 0.05f),
            glow = AmberGlow.copy(alpha = 0.16f),
            shadow = Color.Black.copy(alpha = 0.45f),
            scrim = Color.Black.copy(alpha = 0.28f)
        )
    } else {
        GlassPalette(
            base = GlassWarm.copy(alpha = 0.55f),
            lightTop = GlassWhite.copy(alpha = 0.62f),
            lightBottom = GlassWhite.copy(alpha = 0.22f),
            borderTop = GlassWhite.copy(alpha = 0.85f),
            borderBottom = GlassWhite.copy(alpha = 0.18f),
            glow = AmberGlow.copy(alpha = 0.22f),
            shadow = PaperShadow.copy(alpha = 0.35f),
            scrim = Color(0xFF3E2C1A).copy(alpha = 0.10f)
        )
    }
