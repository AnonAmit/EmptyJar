package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Spring motion language for the Liquid Glass system.
 *
 * Everything moves on springs — entrances settle with a soft overshoot,
 * presses compress like real glass under a fingertip, and sheets rise
 * with weight. When reduced motion is on, entrances collapse to a short
 * fade (or nothing) and ambient drift stops.
 */
object GlassMotion {
    // Specs are generic factories so the same spring drives Float,
    // Color, Dp, and IntOffset animations with correct typing.

    /** Cards and content settling in. */
    fun <T> enterSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    /** Press compression. */
    fun <T> pressSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)

    /** Slow, calm movements (ambient, paper unfold). */
    fun <T> gentleSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessLow)

    /** Sheets and the nav pill. */
    fun <T> sheetSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    /** Screen-to-screen travel. */
    fun <T> screenSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    /** Reduced-motion fallback: a brief, still fade. */
    fun <T> reducedFade(): FiniteAnimationSpec<T> = tween(durationMillis = 140)

    const val PRESS_SCALE = 0.97f
    const val PRESS_SCALE_STRONG = 0.94f
}

/**
 * Press-scale microinteraction: scales the element down while pressed,
 * springing back on release. Drive it with the same [interactionSource]
 * passed to clickable.
 */
fun Modifier.glassPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = GlassMotion.PRESS_SCALE
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        scale.animateTo(
            targetValue = if (pressed) pressedScale else 1f,
            animationSpec = GlassMotion.pressSpring()
        )
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Staggered entrance: fade + rise + gentle scale-in on a spring.
 * With [reducedMotion] the element simply appears (short fade only).
 */
fun Modifier.glassEnter(
    delayMillis: Int = 0,
    reducedMotion: Boolean = false,
    riseDp: Float = 18f
): Modifier = composed {
    val density = LocalDensity.current
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(1f, GlassMotion.enterSpring())
        }
    }
    val risePx = with(density) { riseDp.dp.toPx() }
    graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * risePx
        val s = 0.97f + 0.03f * p
        scaleX = s
        scaleY = s
    }
}

/**
 * Paper unfold: the slip opens from its top edge — scaleY grows from a
 * folded state with a slight rotation settle. Used by the note editor
 * and note detail for a shared-element feel from card to page.
 */
fun Modifier.paperUnfold(
    reducedMotion: Boolean = false,
    delayMillis: Int = 0
): Modifier = composed {
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(1f, GlassMotion.gentleSpring())
        }
    }
    graphicsLayer {
        val p = progress.value
        transformOrigin = TransformOrigin(0.5f, 0f)
        scaleY = 0.45f + 0.55f * p
        scaleX = 0.96f + 0.04f * p
        alpha = p.coerceIn(0f, 1f)
        rotationZ = (1f - p) * -1.6f
    }
}
