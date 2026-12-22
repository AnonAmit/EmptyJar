package com.anonamit.emptyjar.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.EJIconSize
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJTouchTarget

/**
 * Actions (v3). Primary = solid ice blue. Secondary = solid neutral
 * surface with a hairline edge. Danger = system red. Glass is kept
 * for floating/contextual controls (icon buttons, segmented track),
 * not for every button on the screen. All targets are 48dp+.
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(EJRadius.md)
    val scheme = MaterialTheme.colorScheme

    val background = when {
        !enabled -> scheme.onSurface.copy(alpha = 0.08f)
        danger && primary -> scheme.error
        primary -> scheme.primary
        else -> scheme.surface
    }
    val contentColor = when {
        !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
        danger && !primary -> scheme.error
        primary -> scheme.onPrimary
        else -> scheme.onSurface
    }
    val pressedOverlay = when {
        !enabled -> Color.Transparent
        primary -> Color.Black.copy(alpha = if (pressed) 0.12f else 0f)
        else -> scheme.onSurface.copy(alpha = if (pressed) 0.06f else 0f)
    }

    var buttonModifier = modifier
        .heightIn(min = 52.dp)
        .glassPressScale(interactionSource)
        .clip(shape)
        .background(background)
        .background(pressedOverlay)
    if (!primary && enabled) {
        buttonModifier = buttonModifier.border(1.dp, scheme.outlineVariant, shape)
    }

    Box(
        modifier = buttonModifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(EJIconSize.md)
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

/** Round glass icon button for toolbars and floating controls (48dp). */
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
    val pressed by interactionSource.collectIsPressedAsState()
    val tint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        selected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = modifier
            .size(EJTouchTarget.min)
            .glassPressScale(interactionSource, GlassMotion.PRESS_SCALE_STRONG)
            .shadow(
                elevation = 6.dp,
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
            .background(
                if (pressed) palette.highlight else Color.Transparent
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
 * A quiet chip: solid muted fill, ice-blue tint when selected.
 * Pass [onClick] for an actionable chip (48dp target); omit it for a
 * read-only label. Prefer plain quiet text over chips for stats.
 */
@Composable
fun GlassChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(EJRadius.pill)
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceVariant,
        animationSpec = GlassMotion.sheetSpring(),
        label = "chipBg"
    )
    val contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    val borderColor = if (selected) scheme.primary.copy(alpha = 0.45f) else Color.Transparent

    var boxModifier = modifier
        .heightIn(min = if (onClick != null) EJTouchTarget.min else 36.dp)
        .clip(shape)
        .background(bg)
        .border(1.dp, borderColor, shape)
    if (onClick != null) {
        boxModifier = boxModifier
            .glassPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.selected = selected }
    }

    Box(
        modifier = boxModifier.padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(EJIconSize.sm)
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
 * Segmented control on a glass track (appearance, jar quality).
 * The selected segment is a solid raised surface — iOS-style — with
 * the selection gliding on a spring. Labels stay readable in both
 * themes; the accent is not spent here.
 */
@Composable
fun GlassSegmentedControl(
    options: List<Pair<String, String>>, // value to label
    selectedValue: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isGlassDark()
    val scheme = MaterialTheme.colorScheme
    GlassPill(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEach { (value, label) ->
                val selected = value == selectedValue
                val segmentBg by animateColorAsState(
                    targetValue = when {
                        !selected -> Color.Transparent
                        dark -> Color(0xFF3A3A3E)
                        else -> Color.White
                    },
                    animationSpec = GlassMotion.sheetSpring(),
                    label = "segmentBg"
                )
                val segmentFg by animateColorAsState(
                    targetValue = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                    animationSpec = GlassMotion.sheetSpring(),
                    label = "segmentFg"
                )
                val interactionSource = remember(value) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = EJTouchTarget.min)
                        .glassPressScale(interactionSource)
                        .shadow(
                            elevation = if (selected) 3.dp else 0.dp,
                            shape = RoundedCornerShape(EJRadius.pill),
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.12f),
                            spotColor = Color.Black.copy(alpha = 0.12f)
                        )
                        .clip(RoundedCornerShape(EJRadius.pill))
                        .background(segmentBg)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(value) }
                        )
                        .semantics {
                            contentDescription = label
                            this.selected = selected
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

/** Ice-blue accent (legacy helper name). */
@Composable
fun glassAccent(): Color = MaterialTheme.colorScheme.primary

/** Soft ice-blue fill for selected accents (legacy helper name). */
@Composable
fun glassAccentSoft(): Color = MaterialTheme.colorScheme.primaryContainer
