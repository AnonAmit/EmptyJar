package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.encodeMoment
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassMotion
import com.anonamit.emptyjar.ui.moment.HandwrittenStyle
import com.anonamit.emptyjar.ui.moment.MomentColors
import com.anonamit.emptyjar.ui.moment.PillButton
import com.anonamit.emptyjar.ui.moment.SerifDisplay
import com.anonamit.emptyjar.ui.moment.SerifHeading
import com.anonamit.emptyjar.ui.moment.TinyCaps
import com.anonamit.emptyjar.ui.moment.accent
import com.anonamit.emptyjar.ui.moment.dayPartLabel
import com.anonamit.emptyjar.ui.moment.formatMomentDay
import com.anonamit.emptyjar.ui.moment.formatMomentTime
import com.anonamit.emptyjar.ui.moment.paperColor
import com.anonamit.emptyjar.ui.moment.soft
import com.anonamit.emptyjar.ui.theme.EJSpace
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MAX_CHARS = 240

/**
 * Composer (v4): "Fold your day" — a sticky-note card with Good/Tough
 * folder tabs, three paper colours, handwritten text and a 240-char
 * counter. Saving folds the card away; back home the cork lifts and
 * the slip flutters into the jar.
 */
@Composable
fun AddNoteScreen(
    viewModel: JarViewModel,
    onDone: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(MomentKind.GOOD) }
    var paper by remember { mutableIntStateOf(0) }
    var folding by remember { mutableStateOf(false) }
    val foldProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reducedMotion = settings?.reducedMotion ?: false
    val now = remember { System.currentTimeMillis() }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EJSpace.screen)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Fold your day",
                        style = SerifDisplay,
                        color = MomentColors.Chocolate
                    )
                    Text(
                        "${formatMomentDay(now)} · ${formatMomentTime(now)} · " +
                            dayPartLabel(now),
                        style = TinyCaps,
                        color = MomentColors.SoftBrown
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MomentColors.FrostedCream.copy(alpha = 0.9f))
                        .clickable(role = Role.Button, onClick = onDone),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = MomentColors.Chocolate
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // Folder tabs.
            Row(modifier = Modifier.padding(start = 14.dp)) {
                MomentKind.entries.forEach { entry ->
                    val selected = kind == entry
                    Box(
                        modifier = Modifier
                            .clip(
                                RoundedCornerShape(
                                    topStart = 14.dp, topEnd = 14.dp
                                )
                            )
                            .background(
                                if (selected) entry.soft()
                                else entry.soft().copy(alpha = 0.45f)
                            )
                            .clickable(role = Role.Button) { kind = entry }
                            .padding(horizontal = 26.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(entry.accent())
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                entry.label,
                                style = SerifHeading.copy(fontSize = 17.sp),
                                color = MomentColors.Chocolate
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
            }

            // Sticky-note card.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .rotate(-0.6f)
                    .graphicsLayer {
                        val p = foldProgress.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        scaleY = 1f - 0.72f * p
                        scaleX = 1f - 0.10f * p
                        translationY = p * 260.dp.toPx()
                        alpha = 1f - p
                        rotationZ = p * -4f
                    }
                    .shadow(14.dp, RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp))
                    .clip(RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp))
                    .background(paperColor(kind, paper))
                    .padding(22.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (kind == MomentKind.GOOD) {
                                "A good moment"
                            } else {
                                "A tough moment"
                            },
                            style = TinyCaps,
                            color = MomentColors.Cocoa,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${text.length} / $MAX_CHARS",
                            style = SerifHeading.copy(fontSize = 13.sp),
                            color = if (text.length >= MAX_CHARS) {
                                Color(0xFFB03A2E)
                            } else {
                                MomentColors.SoftBrown
                            }
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it.take(MAX_CHARS) },
                        textStyle = HandwrittenStyle.copy(
                            color = MomentColors.Chocolate,
                            fontSize = 23.sp,
                            lineHeight = 33.sp
                        ),
                        cursorBrush = SolidColor(MomentColors.Chocolate),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 190.dp),
                        decorationBox = { inner ->
                            Box {
                                if (text.isEmpty()) {
                                    Text(
                                        if (kind == MomentKind.GOOD) {
                                            "What made today a little brighter…"
                                        } else {
                                            "What felt heavy today? Fold it in, " +
                                                "you don't have to carry it…"
                                        },
                                        style = HandwrittenStyle.copy(
                                            fontSize = 23.sp,
                                            lineHeight = 33.sp
                                        ),
                                        color = MomentColors.Cocoa.copy(alpha = 0.55f)
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Paper colour choices.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "PAPER",
                    style = TinyCaps,
                    color = MomentColors.SoftBrown
                )
                Spacer(Modifier.width(14.dp))
                repeat(3) { index ->
                    val selected = paper == index
                    Box(
                        modifier = Modifier
                            .size(if (selected) 46.dp else 40.dp)
                            .shadow(if (selected) 6.dp else 2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(paperColor(kind, index))
                            .clickable(role = Role.Button) { paper = index },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(MomentColors.Chocolate)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                }
            }

            Spacer(Modifier.height(34.dp))

            PillButton(
                text = if (folding) "Folding it in…" else "Fold it into the jar",
                filled = true,
                enabled = text.isNotBlank() && !folding,
                onClick = {
                    if (text.isBlank() || folding) return@PillButton
                    folding = true
                    viewModel.addNote(text.trim(), encodeMoment(kind, paper))
                    viewModel.onMemorySaved()
                    scope.launch {
                        if (reducedMotion) {
                            delay(80)
                        } else {
                            foldProgress.animateTo(1f, GlassMotion.gentleSpring())
                            delay(100)
                        }
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}
