package com.anonamit.emptyjar.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.NoteCard
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassCard
import com.anonamit.emptyjar.ui.glass.GlassChip
import com.anonamit.emptyjar.ui.glass.GlassIconButton
import com.anonamit.emptyjar.ui.glass.GlassPill
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.util.formatMonth
import java.time.LocalDate

/**
 * My slips (Liquid Glass): a floating glass header, a glass search
 * pill, month markers, and paper slips drifting in over the ambient
 * scene. Search, sealing, and grouping behave exactly as v1.
 */
@Composable
fun NotesScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit,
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
                .padding(horizontal = GlassSpace.screen)
        ) {
            Spacer(Modifier.height(10.dp))
            GlassTopBar(
                title = "My slips",
                onBack = onBack,
                actions = {
                    GlassChip(label = "${notes.size}")
                }
            )

            Spacer(Modifier.height(16.dp))

            // Glass search pill.
            GlassPill(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (sealed) 0.55f else 1f)
                    .glassEnter(reducedMotion = reducedMotion),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(10.dp))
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
                                .heightIn(min = 44.dp)
                                .semantics {
                                    contentDescription = "Search your good moments"
                                },
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (query.isEmpty()) {
                                        Text(
                                            "Search your good moments",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme
                                                .onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                    if (query.isNotEmpty()) {
                        GlassIconButton(
                            icon = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            onClick = { query = "" }
                        )
                    }
                }
            }

            if (sealed) {
                Spacer(Modifier.height(12.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            "Your jar is sealed. Slips open when you break it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassEnter(reducedMotion = reducedMotion)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.StickyNote2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (notes.isEmpty()) {
                                "The jar is empty for now. Today's good moment is waiting."
                            } else {
                                "Nothing matches that search."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = GlassSpace.navClearance),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    grouped.forEach { (month, monthNotes) ->
                        item(key = "header-$month") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                            ) {
                                Text(
                                    month,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.size(8.dp))
                                GlassChip(label = "${monthNotes.size}")
                            }
                        }
                        items(monthNotes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                sealed = sealed && note.year == viewModel.currentYear,
                                tiltDegrees = ((note.id % 5) - 2) * 0.35f,
                                onClick = { onOpenNote(note.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
