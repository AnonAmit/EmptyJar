package com.anonamit.emptyjar.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJShadow
import com.anonamit.emptyjar.ui.theme.MemoryTextStyle
import com.anonamit.emptyjar.ui.theme.PaperDark
import com.anonamit.emptyjar.ui.theme.PaperEdgeDark
import com.anonamit.emptyjar.ui.theme.PaperEdgeLight
import com.anonamit.emptyjar.ui.theme.PaperInkDark
import com.anonamit.emptyjar.ui.theme.PaperInkLight
import com.anonamit.emptyjar.ui.theme.PaperLight
import com.anonamit.emptyjar.ui.theme.PaperLineDark
import com.anonamit.emptyjar.ui.theme.PaperLineLight

/**
 * Paper-slip surfaces (v3): the memory itself is paper — ivory in
 * light mode, soft charcoal stock in dark mode — on the neutral
 * studio background. Flat solid fill, hairline edge, faint ruled
 * lines, a soft neutral shadow. No tilt, no warm gradient.
 */

@Composable
fun paperColor(): Color = if (isGlassDark()) PaperDark else PaperLight

@Composable
fun paperInkColor(): Color = if (isGlassDark()) PaperInkDark else PaperInkLight

@Composable
fun paperLineColor(): Color =
    if (isGlassDark()) PaperLineDark else PaperLineLight

@Composable
private fun paperEdgeColor(): Color =
    if (isGlassDark()) PaperEdgeDark else PaperEdgeLight

/**
 * A paper slip surface. [tiltDegrees] is kept for API compatibility
 * and intentionally ignored — v3 slips sit straight. Pass [onClick]
 * to make it tappable with press feedback.
 */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    tiltDegrees: Float = 0f,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ruled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(EJRadius.paper)
    val lineColor = paperLineColor()
    val interactionSource = remember { MutableInteractionSource() }

    var cardModifier = modifier
        .shadow(
            elevation = EJShadow.paper,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.10f),
            spotColor = Color.Black.copy(alpha = 0.10f)
        )
        .clip(shape)
        .background(paperColor())
        .drawBehind {
            if (ruled) {
                // Faint ruled lines, like notebook paper.
                val step = 28.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += step
                }
            }
        }
        .border(width = 1.dp, color = paperEdgeColor(), shape = shape)

    if (onClick != null) {
        cardModifier = cardModifier
            .glassPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    }

    Box(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * A sealed slip: folded paper. A diagonal fold with a crease line and
 * a turned-down corner, no text and no preview of any kind — the
 * caller supplies only date/lock labelling as [content].
 */
@Composable
fun FoldedPaperCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(EJRadius.paper)
    val lineColor = paperLineColor()
    val edgeColor = paperEdgeColor()
    val dark = isGlassDark()
    val interactionSource = remember { MutableInteractionSource() }

    var cardModifier = modifier
        .shadow(
            elevation = EJShadow.paper,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.10f),
            spotColor = Color.Black.copy(alpha = 0.10f)
        )
        .clip(shape)
        .background(paperColor())
        .drawBehind {
            val fold = 34.dp.toPx()
            // Crease: diagonal line across the folded corner.
            drawLine(
                color = lineColor,
                start = Offset(size.width - fold, 0f),
                end = Offset(size.width, fold),
                strokeWidth = 1.5f
            )
            // Turned-down corner triangle, a shade darker than the slip.
            val corner = Path().apply {
                moveTo(size.width - fold, 0f)
                lineTo(size.width - fold, fold)
                lineTo(size.width, fold)
                close()
            }
            drawPath(
                path = corner,
                color = if (dark) Color.White.copy(alpha = 0.06f)
                else Color.Black.copy(alpha = 0.05f)
            )
            drawLine(
                color = lineColor,
                start = Offset(size.width - fold, 0f),
                end = Offset(size.width - fold, fold),
                strokeWidth = 1f
            )
            drawLine(
                color = lineColor,
                start = Offset(size.width - fold, fold),
                end = Offset(size.width, fold),
                strokeWidth = 1f
            )
        }
        .border(width = 1.dp, color = edgeColor, shape = shape)

    if (onClick != null) {
        cardModifier = cardModifier
            .glassPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    }

    Box(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Serif writing field on paper: no outline box, just ink on the slip
 * with an ice-blue cursor and a quiet placeholder.
 */
@Composable
fun PaperTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minHeightDp: Int = 120
) {
    val textStyle = MemoryTextStyle.copy(color = paperInkColor())
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeightDp.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        )
                    )
                }
                inner()
            }
        }
    )
}
