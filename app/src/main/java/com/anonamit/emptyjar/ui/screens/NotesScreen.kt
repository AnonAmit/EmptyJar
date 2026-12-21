package com.anonamit.emptyjar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.NoteCard
import com.anonamit.emptyjar.util.formatMonth
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My slips") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search your good moments") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                enabled = !sealed,
                modifier = Modifier.fillMaxWidth()
            )
            if (sealed) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Your jar is sealed. Slips open when you break it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Text(
                    if (notes.isEmpty()) "The jar is empty for now. Today's good moment is waiting."
                    else "Nothing matches that search.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    grouped.forEach { (month, monthNotes) ->
                        item(key = "header-$month") {
                            Text(
                                month,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                            )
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
