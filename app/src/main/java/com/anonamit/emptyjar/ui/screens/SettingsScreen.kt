package com.anonamit.emptyjar.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.sync.SyncUiState
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassCard
import com.anonamit.emptyjar.ui.glass.GlassSegmentedControl
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.glassAccentSoft
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.util.ShareUtils
import com.anonamit.emptyjar.util.formatLastSync
import com.anonamit.emptyjar.util.formatNoteDate
import com.anonamit.emptyjar.util.formatShortDate
import java.time.ZoneId

/**
 * Settings (Liquid Glass): grouped glass sections over the ambient
 * scene — the jar, the new Experience controls (haptics, sound,
 * reduced motion, jar quality), Drive backup with every sync state,
 * the daily reminder, export, jar tools, and about. All behaviour
 * matches v1; Experience binds to the new settings fields.
 */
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GlassSpace.screen)
        ) {
            Spacer(Modifier.height(10.dp))
            GlassTopBar(title = "Settings", onBack = onBack)
            Spacer(Modifier.height(20.dp))

            val s = settings
            if (s == null) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Loading…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                return@Column
            }

            // --- The jar ---
            SettingsSection(
                title = "The jar",
                reducedMotion = reducedMotion
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Filled.CalendarMonth)
                    Spacer(Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Break day: ${formatShortDate(s.breakDate)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "On this day you can break the jar and read the whole year.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    text = "Change break day",
                    primary = false,
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                SettingRow(
                    icon = Icons.Filled.Lock,
                    title = "Seal slips until break day",
                    body = "Slips stay hidden until you break the jar, like the real thing.",
                    checked = s.sealNotes,
                    onCheckedChange = { viewModel.setSealNotes(it) }
                )
            }

            // --- Experience (new in v2.0.0) ---
            SettingsSection(
                title = "Experience",
                delayMillis = 60,
                reducedMotion = reducedMotion
            ) {
                SettingRow(
                    icon = Icons.Filled.Vibration,
                    title = "Haptics",
                    body = "Feel slips clink, the lid pop, and the jar stir.",
                    checked = s.hapticsEnabled,
                    onCheckedChange = { viewModel.setHapticsEnabled(it) }
                )
                SettingRow(
                    icon = Icons.Filled.VolumeUp,
                    title = "Sound",
                    body = "Soft glass and paper sounds as you play with the jar.",
                    checked = s.soundEnabled,
                    onCheckedChange = { viewModel.setSoundEnabled(it) }
                )
                SettingRow(
                    icon = Icons.Filled.Speed,
                    title = "Reduced motion",
                    body = "Calmer glass: less drift, gentler springs, a still jar.",
                    checked = s.reducedMotion,
                    onCheckedChange = { viewModel.setReducedMotion(it) }
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Filled.Tune)
                    Spacer(Modifier.size(12.dp))
                    Column {
                        Text(
                            "Jar quality",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            when (s.qualityMode) {
                                "HIGH" -> "Richest glass, light, and physics."
                                "BALANCED" -> "A smooth middle ground."
                                "LITE" -> "Kindest to battery and older phones."
                                else -> "The jar picks what your phone handles best."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassSegmentedControl(
                    options = listOf(
                        "AUTO" to "Auto",
                        "HIGH" to "High",
                        "BALANCED" to "Balanced",
                        "LITE" to "Lite"
                    ),
                    selectedValue = s.qualityMode,
                    onSelect = { viewModel.setQualityMode(it) }
                )
            }

            // --- Google Drive backup ---
            SettingsSection(
                title = "Google Drive backup",
                delayMillis = 120,
                reducedMotion = reducedMotion
            ) {
                DriveBackupContent(
                    syncState = syncState,
                    onSignIn = { signInLauncher.launch(viewModel.signInIntent()) },
                    onSyncNow = { viewModel.syncNow() },
                    onRestore = { viewModel.restoreFromDrive() },
                    onSignOut = { viewModel.signOut() }
                )
            }

            // --- Daily reminder ---
            SettingsSection(
                title = "Daily reminder",
                delayMillis = 180,
                reducedMotion = reducedMotion
            ) {
                SettingRow(
                    icon = Icons.Filled.Notifications,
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
                Spacer(Modifier.height(12.dp))
                GlassButton(
                    text = "Reminder time: %02d:%02d".format(s.reminderHour, s.reminderMinute),
                    icon = Icons.Filled.Schedule,
                    primary = false,
                    onClick = { showTimePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // --- Your slips (export) ---
            SettingsSection(
                title = "Your slips",
                delayMillis = 240,
                reducedMotion = reducedMotion
            ) {
                GlassButton(
                    text = "Export slips as text",
                    icon = Icons.Filled.Download,
                    primary = false,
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
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    text = "Export slips as JSON",
                    icon = Icons.Filled.Download,
                    primary = false,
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
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // --- Jar tools ---
            SettingsSection(
                title = "Jar tools",
                delayMillis = 300,
                reducedMotion = reducedMotion
            ) {
                GlassButton(
                    text = "Break the jar now (test)",
                    icon = Icons.Filled.Celebration,
                    primary = false,
                    onClick = {
                        viewModel.breakJar()
                        onTestBreak()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                GlassButton(
                    text = "Start a fresh jar",
                    icon = Icons.Filled.RestartAlt,
                    primary = false,
                    onClick = { confirmNewJar = true },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "A fresh jar sets the next break day to January 1. Old slips stay saved under their year.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // --- About ---
            SettingsSection(
                title = "About",
                delayMillis = 360,
                reducedMotion = reducedMotion
            ) {
                Text(
                    "EmptyJar is a small jar for good days. Write one good thing every day, " +
                        "watch the jar fill, break it next year, and read your year back. " +
                        "Made by Amit Sahani. Open source from India.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(GlassSpace.navClearance))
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
            shape = RoundedCornerShape(28.dp),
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
            shape = RoundedCornerShape(28.dp),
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
private fun SettingsSection(
    title: String,
    delayMillis: Int = 0,
    reducedMotion: Boolean = false,
    content: @Composable ColumnScopeContent.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassEnter(delayMillis = delayMillis, reducedMotion = reducedMotion)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(content = content)
        }
        Spacer(Modifier.height(26.dp))
    }
}

/** Alias so section content reads like a plain Column. */
private typealias ColumnScopeContent = androidx.compose.foundation.layout.ColumnScope

@Composable
private fun SettingIcon(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(glassAccentSoft()),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingIcon(icon)
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary
            )
        )
    }
}

@Composable
private fun DriveBackupContent(
    syncState: SyncUiState,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onRestore: () -> Unit,
    onSignOut: () -> Unit
) {
    Column {
        if (!syncState.isSignedIn) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingIcon(Icons.Filled.CloudUpload)
                Spacer(Modifier.size(12.dp))
                Text(
                    "Your jar, safe in your Drive",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.height(14.dp))
            GlassButton(
                text = "Sign in with Google",
                icon = Icons.Filled.CloudDone,
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SettingIcon(Icons.Filled.CloudDone)
                Spacer(Modifier.size(12.dp))
                Text(
                    syncState.signedInEmail ?: "",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(8.dp))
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
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (syncState.phase == SyncUiState.Phase.Error) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
            GlassButton(
                text = "Sync now",
                icon = Icons.Filled.Sync,
                enabled = syncState.phase != SyncUiState.Phase.Syncing,
                onClick = onSyncNow,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            GlassButton(
                text = "Restore from Drive",
                icon = Icons.Filled.Refresh,
                primary = false,
                enabled = syncState.phase != SyncUiState.Phase.Syncing,
                onClick = onRestore,
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("Sign out")
            }
        }
    }
}
