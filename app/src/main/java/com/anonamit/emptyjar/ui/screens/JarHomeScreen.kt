package com.anonamit.emptyjar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.sync.SyncUiState
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.Jar3D
import com.anonamit.emptyjar.util.daysUntil
import com.anonamit.emptyjar.util.formatShortDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun JarHomeScreen(
    viewModel: JarViewModel,
    onAddNote: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenBreak: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val yearNotes by viewModel.yearNotes.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    val today = LocalDate.now()
    val notedToday = yearNotes.any {
        Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate() == today
    }
    val breakDate = settings?.breakDate
    val daysLeft = breakDate?.let { daysUntil(it) } ?: 0L
    val jarOpened = settings?.openedYear == viewModel.currentYear

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("EmptyJar", style = MaterialTheme.typography.headlineMedium)
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings")
                }
            }
            Text(
                "One good moment a day. One jar a year.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Jar3D(
                noteCount = yearNotes.size,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            )
            Text(
                "Drag to spin the jar. Tap it to give it a shake.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = onOpenNotes,
                    label = { Text("${yearNotes.size} slips") }
                )
                AssistChip(
                    onClick = {},
                    label = { Text("${stats.currentStreak}-day streak") }
                )
                AssistChip(
                    onClick = onOpenBreak,
                    label = {
                        Text(
                            when {
                                jarOpened -> "Jar opened"
                                daysLeft > 0 -> "Breaks in $daysLeft days"
                                else -> "Time to break it"
                            }
                        )
                    }
                )
            }

            if (syncState.isSignedIn) {
                Spacer(Modifier.height(8.dp))
                val (syncIcon, syncLabel) = when {
                    syncState.phase == SyncUiState.Phase.Syncing ->
                        Icons.Filled.Sync to "Syncing…"
                    syncState.offline ->
                        Icons.Filled.CloudOff to "Offline — will sync later"
                    syncState.phase == SyncUiState.Phase.NeedsAuth ->
                        Icons.Filled.CloudOff to "Drive needs your OK"
                    syncState.phase == SyncUiState.Phase.Error ->
                        Icons.Filled.CloudOff to "Sync issue"
                    syncState.lastSyncAt != null ->
                        Icons.Filled.CloudDone to "Synced ✓"
                    else -> Icons.Filled.Sync to "Not synced yet"
                }
                AssistChip(
                    onClick = onOpenSettings,
                    leadingIcon = {
                        Icon(
                            syncIcon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text(syncLabel) }
                )
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = if (notedToday) "Today's slip is in. Add another?"
                else "What good happened today?",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Even a small thing counts. A good chai counts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onAddNote,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Drop a slip in the jar")
            }

            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                HomeAction(Icons.Filled.List, "My slips", onOpenNotes)
                HomeAction(Icons.Filled.Celebration, "Break jar", onOpenBreak)
                HomeAction(Icons.Filled.AutoAwesome, "Wrapped", onOpenWrapped)
            }

            if (breakDate != null && !jarOpened) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "You break this jar on ${formatShortDate(breakDate)}.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun HomeAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, modifier = Modifier.size(52.dp)) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(28.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
