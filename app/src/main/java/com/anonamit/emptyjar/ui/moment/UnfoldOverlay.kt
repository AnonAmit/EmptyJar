package com.anonamit.emptyjar.ui.moment

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.fontIndex
import com.anonamit.emptyjar.domain.inkIndex
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.domain.paperIndex

/**
 * Unfold view (v4): the slip rises as a large pastel card over the
 * dimmed scene. Prev/Next walk the list it was opened from; Refold
 * reverses the animation. Edit/remove stay on the note detail screen.
 */
@Composable
fun UnfoldOverlay(
    notes: List<Note>,
    index: Int,
    visible: Boolean,
    onIndexChange: (Int) -> Unit,
    onRefold: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val note = notes.getOrNull(index)
    AnimatedVisibility(
        visible = visible && note != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (note == null) return@AnimatedVisibility
        val kind = note.momentKind
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF2A1D14).copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onRefold
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedVisibility(
                    visible = visible,
                    enter = slideInVertically { it / 3 } + scaleIn(initialScale = 0.85f),
                    exit = slideOutVertically { it / 3 } + scaleOut(targetScale = 0.85f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .rotate(-1.2f)
                            .shadow(18.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(paperColor(kind, note.paperIndex))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(24.dp)
                    ) {
                        // Folded corner.
                        Canvas(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(34.dp)
                        ) {
                            val fold = Path().apply {
                                moveTo(0f, 0f)
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            drawPath(fold, Color.Black.copy(alpha = 0.12f))
                            drawLine(
                                Color.Black.copy(alpha = 0.15f),
                                Offset(0f, 0f), Offset(size.width, size.height),
                                strokeWidth = 2f
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(kind.accent())
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    kind.label.uppercase(),
                                    style = TinyCaps,
                                    color = LocalUiPalette.current.secondary
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "${formatMomentDay(note.createdAt)} · " +
                                    "${formatMomentTime(note.createdAt)} · " +
                                    dayPartLabel(note.createdAt),
                                style = SerifHeading.copy(fontSize = 15.sp),
                                color = PaperInkMuted
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                note.text,
                                style = noteFontStyle(note.fontIndex)
                                    .copy(fontSize = 24.sp, lineHeight = 34.sp),
                                color = inkColor(note.inkIndex)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Prev / position / Next
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LocalUiPalette.current.surface.copy(alpha = 0.94f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    OverlayNavButton(
                        enabled = index > 0,
                        label = "Previous moment",
                        onClick = { onIndexChange(index - 1) }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous moment",
                            tint = LocalUiPalette.current.ink
                        )
                    }
                    Text(
                        "${index + 1} of ${notes.size}",
                        style = SerifHeading.copy(fontSize = 15.sp),
                        color = LocalUiPalette.current.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(76.dp)
                    )
                    OverlayNavButton(
                        enabled = index < notes.lastIndex,
                        label = "Next moment",
                        onClick = { onIndexChange(index + 1) }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next moment",
                            tint = LocalUiPalette.current.ink
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PillButton(
                        text = "Refold",
                        filled = true,
                        onClick = onRefold
                    )
                    PillButton(
                        text = "Edit / remove",
                        filled = false,
                        onClick = { onOpenDetail(note.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayNavButton(
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.then(if (enabled) Modifier else Modifier)) {
            content()
        }
    }
}

@Composable
fun PillButton(
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .shadow(if (filled) 8.dp else 2.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(
                when {
                    !enabled -> LocalUiPalette.current.muted.copy(alpha = 0.5f)
                    filled -> LocalUiPalette.current.primary
                    else -> LocalUiPalette.current.surface.copy(alpha = 0.95f)
                }
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 26.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = SerifHeading.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (filled) LocalUiPalette.current.onPrimary else LocalUiPalette.current.ink
        )
    }
}
