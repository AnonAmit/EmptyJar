package com.anonamit.emptyjar.ui.glass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJShadow

/**
 * Liquid Glass material (v3) — chrome only.
 *
 * Layers, back to front:
 * 1. Soft neutral shadow cast beneath the shape.
 * 2. Translucent neutral tint with a faint vertical light falloff,
 *    blurred with a RenderEffect on API 31+; below that, the same tint
 *    at higher opacity (solid fallback, still readable).
 * 3. Specular edge: a 1dp highlight along the top rim plus a hairline
 *    border that is brightest at the top, like light catching glass.
 * 4. Touch-responsive sheen when [pressed].
 * 5. Content, un-blurred, above a barely-there scrim for contrast.
 *
 * Use for: floating nav dock, toolbars, floating/contextual controls,
 * sheets, segmented controls. Never for content cards — those are
 * solid ([GlassCard] / [ContentSurface]).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(EJRadius.lg),
    blurRadius: Float = GlassBlur.CHROME,
    shadowElevation: Dp = EJShadow.floating,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    pressed: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = glassPalette()
    val sheen by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = GlassMotion.pressSpring(),
        label = "glassSheen"
    )
    Box(
        modifier = modifier
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                clip = false,
                ambientColor = palette.shadow,
                spotColor = palette.shadow
            )
            .clip(shape)
    ) {
        // Backdrop layer (blurred on API 31+, more opaque below).
        val baseAlphaBoost = if (Build.VERSION.SDK_INT >= 31) 0f else 0.22f
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    clip = true
                    this.shape = shape
                    renderEffect = if (Build.VERSION.SDK_INT >= 31) {
                        android.graphics.RenderEffect.createBlurEffect(
                            blurRadius,
                            blurRadius,
                            android.graphics.Shader.TileMode.CLAMP
                        ).asComposeRenderEffect()
                    } else {
                        null
                    }
                }
                .background(palette.base.copy(alpha = (palette.base.alpha + baseAlphaBoost).coerceAtMost(1f)))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.lightTop, palette.lightBottom)
                    )
                )
        )
        // Touch-responsive sheen.
        if (sheen > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(palette.highlight.copy(alpha = palette.highlight.alpha * sheen))
            )
        }
        // Specular top-edge highlight.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.borderTop,
                            Color.Transparent
                        )
                    )
                )
        )
        // Hairline edge, brightest at the top.
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.borderTop, palette.borderBottom)
                    ),
                    shape = shape
                )
        )
        // Content above a faint scrim so text stays contrast-safe.
        Box(
            modifier = Modifier
                .background(palette.scrim)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * A solid, flat content surface — clean neutral fill, hairline
 * separator edge, no shadow, no glass. This is what content sits on.
 */
@Composable
fun ContentSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(EJRadius.group),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    var surfaceModifier = modifier
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    if (onClick != null) {
        surfaceModifier = surfaceModifier
            .glassPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    }
    Box(
        modifier = surfaceModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Legacy name kept for Wrapped/Break call sites. In v3 this is NOT
 * glass: it is the solid flat [ContentSurface], because content must
 * stay clean and readable. Chrome uses [GlassSurface] directly.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(EJRadius.lg),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    ContentSurface(
        modifier = modifier,
        shape = shape,
        onClick = onClick,
        contentPadding = contentPadding,
        content = content
    )
}

/** A fully rounded glass pill — dock, search, segmented track. */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    pressed: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(EJRadius.pill),
        shadowElevation = EJShadow.floating,
        contentPadding = contentPadding,
        pressed = pressed,
        content = content
    )
}

/**
 * A glass sheet: large top corners, a grab handle, roomier padding.
 * Used for bottom action panels (e.g. the break-jar reveal).
 */
@Composable
fun GlassSheet(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = 8.dp,
        bottom = 20.dp
    ),
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(
            topStart = EJRadius.sheet,
            topEnd = EJRadius.sheet,
            bottomStart = EJRadius.lg,
            bottomEnd = EJRadius.lg
        ),
        blurRadius = GlassBlur.SHEET,
        shadowElevation = EJShadow.sheet,
        contentPadding = contentPadding
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp)
                    .width(36.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                content = content
            )
        }
    }
}
