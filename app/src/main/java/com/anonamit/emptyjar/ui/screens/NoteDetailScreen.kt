package com.anonamit.emptyjar.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.domain.fontIndex
import com.anonamit.emptyjar.domain.inkIndex
import com.anonamit.emptyjar.domain.paperIndex
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.FoldedPaperCard
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassChip
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.PaperCard
import com.anonamit.emptyjar.ui.glass.PaperTextField
import com.anonamit.emptyjar.ui.glass.paperInkColor
import com.anonamit.emptyjar.ui.glass.paperUnfold
import com.anonamit.emptyjar.ui.theme.EJIconSize
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJSpace
import com.anonamit.emptyjar.util.formatNoteDate
import java.time.LocalDate


/**
 * One moment, unfolded (v4): the paper slip opens from its top edge
 * as if just pulled from the jar, editable in place. Sealed slips
 * stay folded — no text renders. Edit/delete/seal behaviour matches
 * v1/v2; deletion always confirms.
 */
@Composable
fun NoteDetailScreen(
    viewModel: JarViewModel,
    noteId: Long,
    onBack: () -> Unit
) {
    var note by remember { mutableStateOf<Note?>(null) }
    var text by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(com.anonamit.emptyjar.domain.MomentKind.GOOD) }
    var paper by remember { mutableStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reducedMotion = settings?.reducedMotion ?: false

    LaunchedEffect(noteId) {
        note = viewModel.noteById(noteId)
        note?.let {
            text = it.text
            kind = it.momentKind
            paper = it.paperIndex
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
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = EJSpace.screen)
        ) {
            Spacer(Modifier.height(EJSpace.xs))
            GlassTopBar(title = "Moment", onBack = onBack)
            Spacer(Modifier.height(EJSpace.lg))

            val current = note
            if (current == null) {
                Text(
                    "This slip could not be found.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatNoteDate(current.createdAt),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!sealed) {
                    Spacer(Modifier.size(EJSpace.xs))
                    Text(
                        text = "· ${kind.label}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(EJSpace.sm))

            if (sealed) {
                // Folded paper: date and lock only, nothing leaks.
                FoldedPaperCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .paperUnfold(reducedMotion = reducedMotion, delayMillis = 40)
                ) {
                    Column {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(EJIconSize.lg)
                        )
                        Spacer(Modifier.height(EJSpace.sm))
                        Text(
                            "Sealed in the jar",
                            style = MaterialTheme.typography.headlineSmall,
                            color = paperInkColor()
                        )
                        Spacer(Modifier.height(EJSpace.xxs))
                        Text(
                            "You will read this when you break the jar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                PaperCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .paperUnfold(reducedMotion = reducedMotion, delayMillis = 40)
                ) {
                    PaperTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = "Write it like you would on paper…",
                        minHeightDp = 180
                    )
                }

                Spacer(Modifier.height(EJSpace.xl))
                Text(
                    "Moment",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(EJSpace.xs))
                Row {
                    com.anonamit.emptyjar.domain.MomentKind.entries.forEach { entry ->
                        GlassChip(
                            label = entry.label,
                            selected = kind == entry,
                            onClick = { kind = entry }
                        )
                        Spacer(Modifier.padding(horizontal = 4.dp))
                    }
                }
                Spacer(Modifier.height(EJSpace.md))
                Text(
                    "Paper",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(EJSpace.xs))
                Row {
                    repeat(3) { index ->
                        GlassChip(
                            label = "Paper ${index + 1}",
                            selected = paper == index,
                            onClick = { paper = index }
                        )
                        Spacer(Modifier.padding(horizontal = 4.dp))
                    }
                }
                Spacer(Modifier.height(EJSpace.xxl))
                GlassButton(
                    text = "Save changes",
                    icon = Icons.Filled.Check,
                    enabled = text.isNotBlank(),
                    onClick = {
                        viewModel.updateNote(current, text, com.anonamit.emptyjar.domain.encodeMoment(kind, paper, current.fontIndex, current.inkIndex))
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(EJSpace.sm))
                GlassButton(
                    text = "Remove this slip",
                    primary = false,
                    danger = true,
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(EJSpace.xl))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            shape = RoundedCornerShape(EJRadius.lg),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Remove this slip?") },
            text = { Text("It will be gone from the jar for good.") },
            confirmButton = {
                TextButton(onClick = {
                    note?.let { viewModel.deleteNote(it) }
                    confirmDelete = false
                    onBack()
                }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Keep it") }
            }
        )
    }
}
