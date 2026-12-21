package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.Amber
import com.anonamit.emptyjar.ui.theme.AmberDark
import com.anonamit.emptyjar.ui.theme.AmberDarker
import com.anonamit.emptyjar.ui.theme.AmberSoft
import com.anonamit.emptyjar.ui.theme.InkDeep
import com.anonamit.emptyjar.ui.theme.NightAmber

/**
 * Glass actions: primary buttons carry a warm amber gradient under a
 * glass rim; secondary buttons are clear glass. All press with a spring
 * scale, keep 48dp+ touch targets, and expose proper semantics.
 */

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
    danger: Boolean = false
) {
    val dark = isGlassDark()
    val palette = glassPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(GlassRadius.button)

    val backgroundBrush: Brush = when {
        !enabled -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            )
        )
        danger -> Brush.verticalGradient(
            listOf(Color(0xFFC2452F), Color(0xFF9E3524))
        )
        primary && dark -> Brush.verticalGradient(listOf(NightAmber, Amber))
        primary -> Brush.verticalGradient(listOf(AmberDark, AmberDarker))
        else -> Brush.verticalGradient(listOf(palette.lightTop, palette.lightBottom))
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        danger -> Color.White
        primary && dark -> InkDeep
        primary -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .glassPressScale(interactionSource)
            .shadow(
                elevation = if (enabled) 10.dp else 2.dp,
                shape = shape,
                clip = false,
                ambientColor = palette.shadow,
                spotColor = palette.shadow
            )
            .clip(shape)
            .background(backgroundBrush)
            .background(if (primary || danger) Color.Transparent else palette.base)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.borderTop, palette.borderBottom)
                ),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

/** Round glass icon button (48dp target). */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    val palette = glassPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .size(48.dp)
            .glassPressScale(interactionSource, GlassMotion.PRESS_SCALE_STRONG)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = palette.shadow,
                spotColor = palette.shadow
            )
            .clip(CircleShape)
            .background(palette.base)
            .background(
                Brush.verticalGradient(listOf(palette.lightTop, palette.lightBottom))
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.borderTop, palette.borderBottom)
                ),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * A glass chip. Pass [onClick] for an actionable chip; omit it for a
 * read-only stat chip. [selected] tints it amber (mood picker, filters).
 */
@Composable
fun GlassChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = glassPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(GlassRadius.chip)
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        } else {
            palette.base
        },
        animationSpec = GlassMotion.enterSpring(),
        label = "chipBg"
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    var boxModifier = modifier
        .heightIn(min = if (onClick != null) 48.dp else 38.dp)
        .shadow(
            elevation = 6.dp,
            shape = shape,
            clip = false,
            ambientColor = palette.shadow,
            spotColor = palette.shadow
        )
        .clip(shape)
        .background(bg)
        .background(
            Brush.verticalGradient(listOf(palette.lightTop, palette.lightBottom))
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(palette.borderTop, palette.borderBottom)
            ),
            shape = shape
        )
    if (onClick != null) {
        boxModifier = boxModifier
            .glassPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    }

    Box(
        modifier = boxModifier.padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor
            )
        }
    }
}

/**
 * Segmented glass control (quality mode in Settings). The selected
 * segment fills with warm amber; labels stay readable in both themes.
 */
@Composable
fun GlassSegmentedControl(
    options: List<Pair<String, String>>, // value to label
    selectedValue: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isGlassDark()
    GlassPill(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(5.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, label) ->
                val selected = value == selectedValue
                val segmentBg by animateColorAsState(
                    targetValue = if (selected) {
                        if (dark) NightAmber else AmberDark
                    } else {
                        Color.Transparent
                    },
                    animationSpec = GlassMotion.sheetSpring(),
                    label = "segmentBg"
                )
                val segmentFg by animateColorAsState(
                    targetValue = if (selected) {
                        if (dark) InkDeep else Color.White
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = GlassMotion.sheetSpring(),
                    label = "segmentFg"
                )
                val interactionSource = remember(value) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .glassPressScale(interactionSource)
                        .clip(RoundedCornerShape(GlassRadius.pill))
                        .background(segmentBg)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(value) }
                        )
                        .semantics {
                            contentDescription = "$label quality" +
                                if (selected) ", selected" else ""
                        }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = segmentFg
                    )
                }
            }
        }
    }
}

/** Amber tint used for small selected accents (dots, highlights). */
@Composable
fun glassAccent(): Color =
    if (isGlassDark()) NightAmber else AmberDark

/** Soft amber fill for highlights behind icons. */
@Composable
fun glassAccentSoft(): Color =
    if (isGlassDark()) AmberSoft.copy(alpha = 0.22f) else AmberSoft.copy(alpha = 0.45f)
