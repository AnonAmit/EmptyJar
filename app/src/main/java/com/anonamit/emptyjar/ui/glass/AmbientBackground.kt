package com.anonamit.emptyjar.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The studio background (v3): flat neutral, matching the jar scene
 * background (#F5F5F7 light / #0B0B0D dark) so the 3D jar blends into
 * the screen with no visible seam. One barely-there neutral light
 * pool behind the hero gives depth; there is no colour wash, no
 * drifting gradient, and nothing animates.
 *
 * [azimuth] is accepted for API compatibility and shifts the light
 * pool a few percent with the jar's facing. [dim] darkens the scene
 * for cinematic moments (break ceremony). [reducedMotion] is accepted
 * for compatibility; the background is already still.
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    azimuth: Float = 0f,
    reducedMotion: Boolean = false,
    dim: Float = 0f
) {
    val dark = isGlassDark()
    val background = MaterialTheme.colorScheme.background

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(color = background)

        // Subtle neutral studio light, centred a little above middle.
        val shift = azimuth.coerceIn(-1f, 1f) * w * 0.04f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (dark) 0.05f else 0.55f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f + shift, h * 0.38f),
                radius = maxOf(w, h) * 0.72f
            )
        )

        if (dim > 0f) {
            drawRect(color = Color.Black.copy(alpha = (dim * 0.62f).coerceIn(0f, 0.85f)))
        }
    }
}
