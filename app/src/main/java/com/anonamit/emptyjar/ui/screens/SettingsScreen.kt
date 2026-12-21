package com.anonamit.emptyjar.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.sync.SyncUiState
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.util.ShareUtils
import com.anonamit.emptyjar.util.formatLastSync
import com.anonamit.emptyjar.util.formatNoteDate
import com.anonamit.emptyjar.util.formatShortDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit,
    onTestBreak: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var confirmNewJar by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result handled silently; reminder still schedules */ }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> viewModel.onSignInResult(result.data) }

    val authRecoveryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result -> viewModel.onAuthRecoveryResult(result.resultCode) }

    // Google occasionally needs the user to re-approve access mid-sync.
    LaunchedEffect(syncState.pendingAuthIntent) {
        val intent = syncState.pendingAuthIntent ?: return@LaunchedEffect
        viewModel.consumePendingAuthIntent()
        authRecoveryLauncher.launch(intent)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            val s = settings
            if (s == null) {
                Text("Loading…")
                return@Column
            }

            SectionTitle("The jar")
            Text(
                "Break day: ${formatShortDate(s.breakDate)}",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "On this day you can break the jar and read the whole year.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(24.dp)
            ) {
                Text("Change break day")
            }

            Spacer(Modifier.height(16.dp))
            SettingRow(
                title = "Seal slips until break day",
                body = "Slips stay hidden until you break the jar, like the real thing.",
                checked = s.sealNotes,
                onCheckedChange = { viewModel.setSealNotes(it) }
            )

            Spacer(Modifier.height(28.dp))
            SectionTitle("Google Drive backup")
            DriveBackupCard(
                syncState = syncState,
                onSignIn = { signInLauncher.launch(viewModel.signInIntent()) },
                onSyncNow = { viewModel.syncNow() },
                onRestore = { viewModel.restoreFromDrive() },
                onSignOut = { viewModel.signOut() }
            )

            Spacer(Modifier.height(28.dp))
            SectionTitle("Daily reminder")
            SettingRow(
                title = "Remind me every day",
                body = "A small nudge: \"What good happened today?\"",
                checked = s.reminderEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    viewModel.setReminder(enabled, s.reminderHour, s.reminderMinute)
                }
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { showTimePicker = true },
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(
                    "Reminder time: %02d:%02d".format(s.reminderHour, s.reminderMinute)
                )
            }

            Spacer(Modifier.height(28.dp))
            SectionTitle("Your slips")
            OutlinedButton(
                onClick = {
                    val text = buildString {
                        appendLine("My EmptyJar slips")
                        appendLine()
                        notes.forEach { note ->
                            appendLine("${formatNoteDate(note.createdAt)} ${note.mood ?: ""}")
                            appendLine(note.text)
                            appendLine()
                        }
                    }
                    ShareUtils.shareText(context, "My EmptyJar slips", text)
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export slips as text")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val json = buildString {
                        appendLine("[")
                        notes.forEachIndexed { i, note ->
                            val escaped = note.text
                                .replace("\\", "\\\\")
                                .replace("\"", "\\\"")
                                .replace("\n", "\\n")
                            append(
                                "  {\"id\": ${note.id}, \"text\": \"$escaped\", " +
                                    "\"mood\": ${note.mood?.let { "\"$it\"" } ?: "null"}, " +
                                    "\"createdAt\": ${note.createdAt}, \"year\": ${note.year}}"
                            )
                            appendLine(if (i < notes.lastIndex) "," else "")
                        }
                        appendLine("]")
                    }
                    ShareUtils.shareText(context, "EmptyJar export (JSON)", json)
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Export slips as JSON")
            }

            Spacer(Modifier.height(28.dp))
            SectionTitle("Jar tools")
            OutlinedButton(
                onClick = {
                    viewModel.breakJar()
                    onTestBreak()
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Break the jar now (test)")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { confirmNewJar = true },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start a fresh jar")
            }
            Text(
                "A fresh jar sets the next break day to January 1. Old slips stay saved under their year.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(28.dp))
            SectionTitle("About")
            Text(
                "EmptyJar is a small jar for good days. Write one good thing every day, " +
                    "watch the jar fill, break it next year, and read your year back. " +
                    "Made by Amit Sahani. Open source from India.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = settings?.breakDate
                ?.atStartOfDay(ZoneId.of("UTC"))?.toInstant()?.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { millis ->
                        // DatePicker works in UTC; convert to local start-of-day.
                        val localDate = java.time.Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.of("UTC")).toLocalDate()
                        val localMillis = localDate.atStartOfDay(ZoneId.systemDefault())
                            .toInstant().toEpochMilli()
                        viewModel.setBreakDate(localMillis)
                    }
                    showDatePicker = false
                }) { Text("Set break day") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = settings?.reminderHour ?: 21,
            initialMinute = settings?.reminderMinute ?: 0,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Reminder time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val s = settings
                    viewModel.setReminder(
                        s?.reminderEnabled ?: true,
                        timeState.hour,
                        timeState.minute
                    )
                    showTimePicker = false
                }) { Text("Set time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmNewJar) {
        AlertDialog(
            onDismissRequest = { confirmNewJar = false },
            title = { Text("Start a fresh jar?") },
            text = {
                Text(
                    "The break day moves to next January 1 and the jar seals again. " +
                        "Your slips are not deleted."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.startNewJar()
                    confirmNewJar = false
                }) { Text("Start fresh") }
            },
            dismissButton = {
                TextButton(onClick = { confirmNewJar = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DriveBackupCard(
    syncState: SyncUiState,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onRestore: () -> Unit,
    onSignOut: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (!syncState.isSignedIn) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(
                        "Your jar, safe in your Drive",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Your slips back up to your own Google Drive. " +
                        "New phone? Sign in and everything comes back.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val signInError = syncState.errorMessage
                if (signInError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        signInError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSignIn,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign in with Google")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(
                        syncState.signedInEmail ?: "",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(6.dp))
                val statusText = when (syncState.phase) {
                    SyncUiState.Phase.Syncing -> "Syncing…"
                    SyncUiState.Phase.NeedsAuth ->
                        syncState.errorMessage ?: "Google needs your OK to finish syncing."
                    SyncUiState.Phase.Error ->
                        syncState.errorMessage ?: "Sync didn't finish."
                    else -> syncState.lastSyncAt?.let { "Last synced ${formatLastSync(it)}" }
                        ?: "Not synced yet"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (syncState.phase == SyncUiState.Phase.Syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    Text(
                        statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (syncState.phase == SyncUiState.Phase.Error)
                            MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onSyncNow,
                    enabled = syncState.phase != SyncUiState.Phase.Syncing,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sync now")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRestore,
                    enabled = syncState.phase != SyncUiState.Phase.Syncing,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Restore from Drive")
                }
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Sign out")
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SettingRow(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
