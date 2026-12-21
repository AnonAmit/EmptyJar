package com.anonamit.emptyjar.ui.glass

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The core Liquid Glass surface: a translucent multilayer panel.
 *
 * Layers, back to front:
 * 1. Soft warm shadow cast beneath the shape.
 * 2. Backdrop layer — translucent tint + vertical light gradient, blurred
 *    with a RenderEffect on API 31+ (translucent gradient fallback below).
 * 3. Inner glow — a warm radial light pooled toward the top-left.
 * 4. Specular edge — a 1px luminous line along the top edge plus a
 *    gradient border that is brightest at the top, like light catching
 *    the rim of real glass.
 * 5. Content, kept un-blurred and contrast-safe above a faint scrim.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(GlassRadius.card),
    blurRadius: Float = 26f,
    shadowElevation: Dp = 10.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val palette = glassPalette()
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
        // Backdrop layer (blurred on API 31+, translucent gradient below).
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
                .background(palette.base)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.lightTop, palette.lightBottom)
                    )
                )
        )
        // Inner glow pooled toward the top-left.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(palette.glow, Color.Transparent),
                        center = Offset(0f, 0f),
                        radius = 420f
                    )
                )
        )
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
        // Luminous gradient border.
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
 * A glass card. When [onClick] is set it gains press-scale feedback and
 * button semantics; otherwise it is a plain container.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(GlassRadius.card),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(GlassSpace.lg),
    content: @Composable BoxScope.() -> Unit
) {
    if (onClick == null) {
        GlassSurface(
            modifier = modifier,
            shape = shape,
            contentPadding = contentPadding,
            content = content
        )
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        GlassSurface(
            modifier = modifier
                .glassPressScale(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            shape = shape,
            contentPadding = contentPadding,
            content = content
        )
    }
}

/** A fully rounded glass pill — floating bars, chips, the nav. */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(GlassRadius.pill),
        shadowElevation = 14.dp,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * A glass sheet: large top corners, a grab handle, and roomier padding.
 * Used for bottom action panels (e.g. the break-jar reveal).
 */
@Composable
fun GlassSheet(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(
        start = GlassSpace.lg,
        end = GlassSpace.lg,
        top = GlassSpace.sm,
        bottom = GlassSpace.lg
    ),
    content: @Composable BoxScope.() -> Unit
) {
    val palette = glassPalette()
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(
            topStart = GlassRadius.sheet,
            topEnd = GlassRadius.sheet,
            bottomStart = GlassRadius.card,
            bottomEnd = GlassRadius.card
        ),
        shadowElevation = 16.dp,
        contentPadding = contentPadding
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 2.dp)
                    .width(44.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(palette.borderTop)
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
