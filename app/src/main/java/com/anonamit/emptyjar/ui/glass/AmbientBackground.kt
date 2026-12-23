package com.anonamit.emptyjar.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.sin

/**
 * The parchment room background (v4): warm cream gradient with a soft
 * light pool and faint paper grain. [dim] darkens for cinematic
 * moments (break ceremony). Static by design — the jar scene carries
 * the motion.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    azimuth: Float = 0f,
    reducedMotion: Boolean = false,
    dim: Float = 0f
) {
    val palette = com.anonamit.emptyjar.ui.moment.LocalUiPalette.current
    val dark = palette.dark

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    palette.backgroundTop,
                    palette.background,
                    palette.backgroundBottom
                )
            )
        )

        val shift = azimuth.coerceIn(-1f, 1f) * w * 0.04f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF3D6).copy(alpha = if (dark) 0.10f else 0.65f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f + shift, h * 0.36f),
                radius = maxOf(w, h) * 0.72f
            )
        )

        // Paper grain: deterministic faint speckles.
        val grain = if (dark) {
            Color.White.copy(alpha = 0.05f)
        } else {
            Color(0xFF8A6A4A).copy(alpha = 0.07f)
        }
        for (i in 0..140) {
            val gx = ((sin(i * 127.1) * 43758.5453) % 1.0).let {
                (if (it < 0) it + 1 else it).toFloat()
            } * w
            val gy = ((sin(i * 311.7) * 12543.123) % 1.0).let {
                (if (it < 0) it + 1 else it).toFloat()
            } * h
            drawCircle(grain, 1.4f, Offset(gx, gy))
        }

        if (dim > 0f) {
            drawRect(color = Color(0xFF2A1D15).copy(alpha = (dim * 0.62f).coerceIn(0f, 0.85f)))
        }
    }
}
