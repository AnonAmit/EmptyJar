package com.anonamit.emptyjar.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.NoteCard
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.theme.EJIconSize
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJSpace
import com.anonamit.emptyjar.ui.theme.memoryCountLabel
import com.anonamit.emptyjar.ui.theme.slipCountLabel
import com.anonamit.emptyjar.util.formatMonth
import java.time.LocalDate

/**
 * Memories (v3): an editorial archive. Large title, a quiet search
 * field, month group headers, and paper slips. Sealed slips are
 * folded paper with no text or preview. Top-level screen: no back
 * button — the dock is the way around. Search, sealing, and grouping
 * behave exactly as before.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    viewModel: JarViewModel,
    onOpenNote: (Long) -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val reducedMotion = settings?.reducedMotion ?: false

    val sealed = (settings?.sealNotes == true) &&
        settings?.openedYear != viewModel.currentYear &&
        LocalDate.now().isBefore(settings?.breakDate ?: LocalDate.MAX)

    val filtered = remember(notes, query, sealed) {
        if (query.isBlank() || sealed) notes
        else notes.filter { it.text.contains(query, ignoreCase = true) }
    }
    val grouped = remember(filtered) {
        filtered.groupBy { formatMonth(it.createdAt) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = EJSpace.screen)
        ) {
            Spacer(Modifier.height(EJSpace.md))
            Text(
                "Memories",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(EJSpace.xxs))
            Text(
                memoryCountLabel(notes.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(EJSpace.md))

            // Quiet search field: solid muted fill, iOS-style.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (sealed) 0.55f else 1f)
                    .clip(RoundedCornerShape(EJRadius.sm))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = EJSpace.sm, end = EJSpace.xxs)
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(EJIconSize.md)
                )
                Spacer(Modifier.size(EJSpace.xs))
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        enabled = !sealed,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = "Search your memories"
                            },
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text(
                                        "Search",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme
                                            .onSurfaceVariant.copy(alpha = 0.75f)
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(EJIconSize.md)
                        )
                    }
                }
            }

            if (sealed) {
                Spacer(Modifier.height(EJSpace.sm))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = EJSpace.xxs)
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(EJIconSize.sm)
                    )
                    Spacer(Modifier.size(EJSpace.xs))
                    Text(
                        "Your jar is sealed. Slips open when you break it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(EJSpace.xs))

            if (filtered.isEmpty()) {
                EmptyArchive(searching = notes.isNotEmpty())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        top = EJSpace.xs,
                        bottom = EJSpace.navClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(EJSpace.sm),
                    modifier = Modifier.fillMaxSize()
                ) {
                    grouped.forEach { (month, monthNotes) ->
                        stickyHeader(key = "header-$month") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .padding(top = EJSpace.md, bottom = EJSpace.xs)
                            ) {
                                Text(
                                    month,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    slipCountLabel(monthNotes.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(monthNotes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                sealed = sealed && note.year == viewModel.currentYear,
                                onClick = { onOpenNote(note.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Thoughtful empty state: no card, just a quiet centred message. */
@Composable
private fun EmptyArchive(searching: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp, start = EJSpace.xl, end = EJSpace.xl)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (searching) Icons.Filled.Search else Icons.Filled.StickyNote2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(EJIconSize.xl)
            )
        }
        Spacer(Modifier.height(EJSpace.md))
        Text(
            if (searching) "No results" else "Nothing in the jar yet",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(EJSpace.xxs))
        Text(
            if (searching) {
                "Nothing matches that search."
            } else {
                "Today's good moment is waiting to be written down."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
