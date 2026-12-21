package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.anonamit.emptyjar.ui.theme.AmberGlow
import com.anonamit.emptyjar.ui.theme.Cream
import com.anonamit.emptyjar.ui.theme.HoneyLight
import com.anonamit.emptyjar.ui.theme.NightBg
import com.anonamit.emptyjar.ui.theme.NightBgDeep
import com.anonamit.emptyjar.ui.theme.Peach
import com.anonamit.emptyjar.ui.theme.RoseSoft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The ambient light scene behind every screen: soft pools of warm light
 * drifting slowly over cream (light) or deep warm charcoal (dark).
 *
 * Deliberately GPU-cheap — a handful of large radial gradients on one
 * Canvas, animated over ~26 seconds. [azimuth] (radians, roughly the
 * jar's facing) nudges the pools sideways so the light feels tied to the
 * jar. [dim] darkens the scene for cinematic moments (break ceremony).
 * With [reducedMotion] the scene is completely still.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    azimuth: Float = 0f,
    reducedMotion: Boolean = false,
    dim: Float = 0f
) {
    val dark = isGlassDark()

    val phase: Float = if (reducedMotion) {
        0.35f
    } else {
        val transition = rememberInfiniteTransition(label = "ambient")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambientPhase"
        )
        animated
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = phase * 2f * PI.toFloat()
        val driftX = sin(t) * w * 0.05f
        val driftY = cos(t * 0.8f) * h * 0.04f
        val azShift = sin(azimuth) * w * 0.06f

        // Base wash.
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (dark) {
                    listOf(NightBg, NightBgDeep)
                } else {
                    listOf(HoneyLight, Cream)
                }
            )
        )

        fun pool(
            cx: Float,
            cy: Float,
            radius: Float,
            color: Color,
            alpha: Float
        ) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius
                )
            )
        }

        if (dark) {
            pool(w * 0.82f + driftX + azShift, h * 0.12f + driftY, w * 0.75f, AmberGlow, 0.20f)
            pool(w * 0.12f - driftX, h * 0.78f - driftY, w * 0.7f, Peach, 0.10f)
            pool(w * 0.5f + azShift * 0.5f, h * 0.42f, w * 0.55f, AmberGlow, 0.12f)
            pool(w * 0.3f + driftY, h * 0.25f, w * 0.4f, RoseSoft, 0.05f)
        } else {
            pool(w * 0.82f + driftX + azShift, h * 0.10f + driftY, w * 0.8f, AmberGlow, 0.34f)
            pool(w * 0.10f - driftX, h * 0.80f - driftY, w * 0.75f, Peach, 0.30f)
            pool(w * 0.5f + azShift * 0.5f, h * 0.40f, w * 0.6f, Color(0xFFFFE9B8), 0.40f)
            pool(w * 0.28f + driftY, h * 0.22f, w * 0.42f, RoseSoft, 0.14f)
        }

        // Gentle vignette to seat the glass.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.22f else 0.05f)),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = maxOf(w, h) * 0.85f
            )
        )

        if (dim > 0f) {
            drawRect(color = Color.Black.copy(alpha = (dim * 0.62f).coerceIn(0f, 0.85f)))
        }
    }
}
