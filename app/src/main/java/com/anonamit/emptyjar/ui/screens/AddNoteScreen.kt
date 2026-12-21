package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassChip
import com.anonamit.emptyjar.ui.glass.GlassMotion
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.PaperCard
import com.anonamit.emptyjar.ui.glass.PaperTextField
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.ui.glass.paperUnfold
import com.anonamit.emptyjar.util.formatNoteDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val moods = listOf("😊", "🥰", "😂", "😌", "🎉", "💪", "🌟", "❤️")

/**
 * Add a slip (Liquid Glass): a paper slip unfolds on the ambient scene,
 * you write on it in serif ink, pick a mood, and it folds itself away
 * into the jar. All save behaviour matches v1.
 */
@Composable
fun AddNoteScreen(
    viewModel: JarViewModel,
    onDone: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf<String?>(null) }
    var dropping by remember { mutableStateOf(false) }
    val dropProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reducedMotion = settings?.reducedMotion ?: false

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GlassSpace.screen)
        ) {
            Spacer(Modifier.height(10.dp))
            GlassTopBar(title = "Today's slip", onBack = onDone)

            Spacer(Modifier.height(22.dp))
            Text(
                formatNoteDate(System.currentTimeMillis()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.glassEnter(reducedMotion = reducedMotion)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "What good happened today?",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.glassEnter(
                    delayMillis = 40,
                    reducedMotion = reducedMotion
                )
            )
            Spacer(Modifier.height(18.dp))

            // The paper slip being written on — unfolds as it arrives,
            // folds and drops into the jar when saved.
            PaperCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .paperUnfold(reducedMotion = reducedMotion, delayMillis = 60)
                    .graphicsLayer {
                        val p = dropProgress.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        scaleY = 1f - 0.75f * p
                        translationY = p * 300.dp.toPx()
                        alpha = 1f - p
                        rotationZ = p * -6f
                    },
                tiltDegrees = -0.6f
            ) {
                PaperTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = "Write it like you would on paper…",
                    minHeightDp = 132
                )
            }

            Spacer(Modifier.height(22.dp))
            Text(
                "How did it feel? (optional)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.glassEnter(
                    delayMillis = 120,
                    reducedMotion = reducedMotion
                )
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .glassEnter(delayMillis = 150, reducedMotion = reducedMotion)
            ) {
                moods.forEach { m ->
                    GlassChip(
                        label = m,
                        selected = mood == m,
                        onClick = { mood = if (mood == m) null else m }
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                }
            }

            Spacer(Modifier.height(30.dp))
            GlassButton(
                text = if (dropping) "Dropping it in…" else "Drop it in the jar",
                icon = Icons.Filled.Add,
                enabled = text.isNotBlank() && !dropping,
                onClick = {
                    if (text.isBlank() || dropping) return@GlassButton
                    dropping = true
                    viewModel.addNote(text, mood)
                    scope.launch {
                        if (reducedMotion) {
                            delay(60)
                        } else {
                            dropProgress.animateTo(1f, GlassMotion.gentleSpring())
                            delay(140)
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
