package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.EJMotion
import kotlinx.coroutines.delay

/**
 * Motion for the glass system (v3). Springs come from [EJMotion];
 * this object keeps the v2 names so Wrapped/Break call sites compile.
 * Movement is calmer than v2: short rises, no bounce for its own sake.
 * Reduced motion collapses entrances to a brief fade or nothing.
 */
object GlassMotion {
    fun <T> enterSpring(): FiniteAnimationSpec<T> = EJMotion.enterSpring()
    fun <T> pressSpring(): FiniteAnimationSpec<T> = EJMotion.pressSpring()
    fun <T> gentleSpring(): FiniteAnimationSpec<T> = EJMotion.gentleSpring()
    fun <T> sheetSpring(): FiniteAnimationSpec<T> = EJMotion.sheetSpring()
    fun <T> screenSpring(): FiniteAnimationSpec<T> = EJMotion.screenSpring()
    fun <T> reducedFade(): FiniteAnimationSpec<T> = EJMotion.reducedFade()

    const val PRESS_SCALE = EJMotion.PRESS_SCALE
    const val PRESS_SCALE_STRONG = EJMotion.PRESS_SCALE_STRONG
}

/**
 * Press-scale microinteraction: compresses slightly while pressed and
 * springs back on release. Drive it with the same [interactionSource]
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
 * Staggered entrance: fade + short rise on a spring.
 * With [reducedMotion] the element simply appears.
 */
fun Modifier.glassEnter(
    delayMillis: Int = 0,
    reducedMotion: Boolean = false,
    riseDp: Float = 10f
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
    }
}

/**
 * Paper unfold: the slip opens from its top edge — scaleY grows from a
 * folded state with a slight rotation settle. Used by the editor and
 * note detail so opening a memory feels like unfolding the slip.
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
        scaleX = 0.97f + 0.03f * p
        alpha = p.coerceIn(0f, 1f)
        rotationZ = (1f - p) * -1.2f
    }
}
