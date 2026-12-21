package com.anonamit.emptyjar.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassCard
import com.anonamit.emptyjar.ui.glass.GlassChip
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.PaperCard
import com.anonamit.emptyjar.ui.glass.PaperTextField
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.ui.glass.paperUnfold
import com.anonamit.emptyjar.util.formatNoteDate
import java.time.LocalDate

private val moods = listOf("😊", "🥰", "😂", "😌", "🎉", "💪", "🌟", "❤️")

/**
 * One slip, unfolded (Liquid Glass): the paper opens from its top edge
 * as if just pulled from the jar, editable in place, with glass mood
 * chips and actions below. Edit/delete/seal behaviour matches v1.
 */
@Composable
fun NoteDetailScreen(
    viewModel: JarViewModel,
    noteId: Long,
    onBack: () -> Unit
) {
    var note by remember { mutableStateOf<Note?>(null) }
    var text by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reducedMotion = settings?.reducedMotion ?: false

    LaunchedEffect(noteId) {
        note = viewModel.noteById(noteId)
        note?.let {
            text = it.text
            mood = it.mood
        }
    }

    val sealed = (settings?.sealNotes == true) &&
        settings?.openedYear != viewModel.currentYear &&
        LocalDate.now().isBefore(settings?.breakDate ?: LocalDate.MAX) &&
        note?.year == viewModel.currentYear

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
            GlassTopBar(title = "Your slip", onBack = onBack)
            Spacer(Modifier.height(20.dp))

            val current = note
            if (current == null) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "This slip could not be found.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                return@Column
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.glassEnter(reducedMotion = reducedMotion)
            ) {
                Text(
                    formatNoteDate(current.createdAt),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!current.mood.isNullOrBlank() && !sealed) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = current.mood,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            // The unfolded slip.
            PaperCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .paperUnfold(reducedMotion = reducedMotion, delayMillis = 50),
                tiltDegrees = -0.5f
            ) {
                if (sealed) {
                    Column {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Sealed in the jar. You will read this when you break it.",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = FontFamily.Serif
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    PaperTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = "Write it like you would on paper…",
                        minHeightDp = 150
                    )
                }
            }

            if (!sealed) {
                Spacer(Modifier.height(22.dp))
                Text(
                    "How did it feel?",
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

                Spacer(Modifier.height(28.dp))
                GlassButton(
                    text = "Save changes",
                    icon = Icons.Filled.Check,
                    enabled = text.isNotBlank(),
                    onClick = {
                        viewModel.updateNote(current, text, mood)
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    text = "Remove this slip",
                    icon = Icons.Filled.Delete,
                    primary = false,
                    danger = false,
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Remove this slip?") },
            text = { Text("It will be gone from the jar for good.") },
            confirmButton = {
                TextButton(onClick = {
                    note?.let { viewModel.deleteNote(it) }
                    confirmDelete = false
                    onBack()
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Keep it") }
            }
        )
    }
}
