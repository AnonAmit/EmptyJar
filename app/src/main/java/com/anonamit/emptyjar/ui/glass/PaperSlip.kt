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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.ui.theme.HoneyLight
import com.anonamit.emptyjar.ui.theme.NightCard
import com.anonamit.emptyjar.ui.theme.Paper
import com.anonamit.emptyjar.ui.theme.PaperLine
import com.anonamit.emptyjar.ui.theme.PaperShadow

/**
 * Paper-slip surfaces: the warm counterpart to glass. Slips are paper —
 * cream gradient, faint ruled lines, a soft cast shadow, and a whisper
 * of tilt — while the chrome around them is glass. In dark mode the
 * paper becomes warm lamplit card stock, never grey.
 */

@Composable
fun paperBrush(): Brush =
    if (isGlassDark()) {
        Brush.verticalGradient(listOf(Color(0xFF41321F), NightCard))
    } else {
        Brush.verticalGradient(listOf(Paper, HoneyLight))
    }

@Composable
fun paperLineColor(): Color =
    if (isGlassDark()) PaperLine.copy(alpha = 0.16f) else PaperLine.copy(alpha = 0.38f)

/**
 * A paper slip card. [tiltDegrees] gives the hand-placed feel; pass
 * [onClick] to make it tappable with press feedback.
 */
@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    tiltDegrees: Float = 0f,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(GlassRadius.paper)
    val lineColor = paperLineColor()
    val interactionSource = remember { MutableInteractionSource() }

    var cardModifier = modifier
        .rotate(tiltDegrees)
        .shadow(
            elevation = 6.dp,
            shape = shape,
            clip = false,
            ambientColor = PaperShadow.copy(alpha = 0.35f),
            spotColor = PaperShadow.copy(alpha = 0.35f)
        )
        .clip(shape)
        .background(paperBrush())
        .drawBehind {
            // Faint ruled lines, like notebook paper.
            val step = 30.dp.toPx()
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
            // Fold highlight along the top edge.
            drawLine(
                color = Color.White.copy(alpha = 0.5f),
                start = Offset(0f, 0.5f),
                end = Offset(size.width, 0.5f),
                strokeWidth = 1f
            )
        }
        .border(
            width = 1.dp,
            color = PaperLine.copy(alpha = 0.35f),
            shape = shape
        )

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
 * with a warm amber cursor and a quiet placeholder.
 */
@Composable
fun PaperTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minHeightDp: Int = 120
) {
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = FontFamily.Serif,
        color = MaterialTheme.colorScheme.onSurface
    )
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    )
                }
                inner()
            }
        }
    )
}
