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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.PaperCard
import com.anonamit.emptyjar.ui.glass.PaperTextField
import com.anonamit.emptyjar.ui.glass.paperUnfold
import com.anonamit.emptyjar.ui.theme.EJSpace
import com.anonamit.emptyjar.util.formatNoteDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val moods = listOf("😊", "🥰", "😂", "😌", "🎉", "💪", "🌟", "❤️")

/**
 * Add a memory (v3): an ivory paper slip on the neutral background.
 * You write in serif ink, optionally pick a mood, and saving folds
 * the slip away — then Home drops it into the jar via
 * [JarViewModel.onMemorySaved]. All save behaviour matches v1/v2.
 */
@Composable
fun AddNoteScreen(
    viewModel: JarViewModel,
    onDone: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf<String?>(null) }
    var folding by remember { mutableStateOf(false) }
    val foldProgress = remember { Animatable(0f) }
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
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EJSpace.screen)
        ) {
            Spacer(Modifier.height(EJSpace.xs))
            GlassTopBar(
                title = "New memory",
                onBack = onDone,
                backIcon = Icons.Filled.Close,
                backContentDescription = "Close"
            )

            Spacer(Modifier.height(EJSpace.xl))
            Text(
                "What good happened today?",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(EJSpace.lg))

            // The paper slip: unfolds as it arrives, folds away on save.
            PaperCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .paperUnfold(reducedMotion = reducedMotion, delayMillis = 40)
                    .graphicsLayer {
                        val p = foldProgress.value
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        // Fold in half, then slip down and away.
                        scaleY = 1f - 0.72f * p
                        scaleX = 1f - 0.08f * p
                        translationY = p * 220.dp.toPx()
                        alpha = 1f - p
                        rotationZ = p * -3f
                    },
                ruled = true
            ) {
                Column {
                    Text(
                        formatNoteDate(System.currentTimeMillis()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(EJSpace.sm))
                    PaperTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = "Write it like you would on paper…",
                        minHeightDp = 168
                    )
                }
            }

            Spacer(Modifier.height(EJSpace.xl))
            Text(
                "Mood",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(EJSpace.xs))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState())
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

            Spacer(Modifier.height(EJSpace.xxl))
            GlassButton(
                text = if (folding) "Folding it in…" else "Fold it into the jar",
                enabled = text.isNotBlank() && !folding,
                onClick = {
                    if (text.isBlank() || folding) return@GlassButton
                    folding = true
                    viewModel.addNote(text, mood)
                    viewModel.onMemorySaved()
                    scope.launch {
                        if (reducedMotion) {
                            delay(80)
                        } else {
                            foldProgress.animateTo(1f, GlassMotion.gentleSpring())
                            delay(120)
                        }
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(EJSpace.xl))
        }
    }
}
