package com.anonamit.emptyjar.ui.glass

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJSpace

/**
 * Liquid Glass material tokens (v3).
 *
 * Glass is chrome only — floating nav dock, toolbars, contextual and
 * floating controls, sheets, segmented controls. Content surfaces are
 * solid and flat (see GlassCard, which is now a plain content surface).
 *
 * The material is neutral: a translucent surface tint, a specular edge
 * highlight along the top rim, a hairline separator edge, and a soft
 * neutral shadow. No glow, no colour wash, no decorative gradient.
 *
 * Spacing/radius aliases delegate to the EJ tokens in ui/theme so the
 * Wrapped/Break workstream's existing GlassSpace/GlassRadius call
 * sites keep compiling against the new system.
 */

object GlassSpace {
    val xs = EJSpace.xs
    val sm = EJSpace.sm
    val md = EJSpace.md
    val lg = EJSpace.lg
    val xl = EJSpace.xxl
    val xxl = EJSpace.xxxl
    val screen = EJSpace.screen
    val navClearance = EJSpace.navClearance
}

object GlassRadius {
    val card = EJRadius.lg
    val sheet = EJRadius.sheet
    val button = EJRadius.md
    val small = EJRadius.sm
    val paper = EJRadius.paper
    val pill = EJRadius.pill
    val chip = EJRadius.pill
    val dock = EJRadius.dock
    val group = EJRadius.group
}

/** Blur radii for the glass backdrop layer (API 31+ RenderEffect). */
object GlassBlur {
    /** Dock, toolbars, floating controls. */
    const val CHROME = 28f

    /** Sheets. */
    const val SHEET = 36f
}

/** True when the active colour scheme is a dark one. */
@Composable
@ReadOnlyComposable
fun isGlassDark(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * The layered colours that make a glass surface.
 * [base] translucent body tint, [lightTop]/[lightBottom] the faint
 * vertical light falloff, [borderTop] the specular top edge,
 * [borderBottom] the hairline lower edge, [highlight] the
 * touch-responsive sheen, [shadow] the soft cast colour, [scrim] a
 * barely-there layer under content for contrast.
 */
data class GlassPalette(
    val base: Color,
    val lightTop: Color,
    val lightBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val highlight: Color,
    val shadow: Color,
    val scrim: Color
) {
    /** Legacy v2 field name (was the amber inner glow). Now neutral. */
    val glow: Color get() = highlight
}

@Composable
@ReadOnlyComposable
fun glassPalette(): GlassPalette {
    val palette = com.anonamit.emptyjar.ui.moment.LocalUiPalette.current
    return if (isGlassDark()) {
        GlassPalette(
            base = palette.surface.copy(alpha = 0.82f),
            lightTop = Color.White.copy(alpha = 0.10f),
            lightBottom = Color.White.copy(alpha = 0.02f),
            borderTop = Color.White.copy(alpha = 0.28f),
            borderBottom = Color.White.copy(alpha = 0.06f),
            highlight = Color.White.copy(alpha = 0.10f),
            shadow = Color.Black.copy(alpha = 0.50f),
            scrim = Color.Black.copy(alpha = 0.08f)
        )
    } else {
        GlassPalette(
            base = palette.surface.copy(alpha = 0.85f),
            lightTop = Color.White.copy(alpha = 0.55f),
            lightBottom = Color.White.copy(alpha = 0.10f),
            borderTop = Color.White.copy(alpha = 0.90f),
            borderBottom = Color(0xFF3B2A20).copy(alpha = 0.10f),
            highlight = Color.White.copy(alpha = 0.45f),
            shadow = Color(0xFF3B2A20).copy(alpha = 0.20f),
            scrim = Color.White.copy(alpha = 0.10f)
        )
    }
}

/** Dock/toolbar height tokens. */
object GlassChromeSize {
    val dockHeight = 64.dp
    val dockItemHeight = 52.dp
    val toolbarHeight = 52.dp
    val floatingControl = 52.dp
}
