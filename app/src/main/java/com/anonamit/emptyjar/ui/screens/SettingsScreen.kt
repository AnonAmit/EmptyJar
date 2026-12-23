package com.anonamit.emptyjar.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.diagnostics.CrashReports
import com.anonamit.emptyjar.sync.SyncUiState
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.CrashReportsDialog
import com.anonamit.emptyjar.ui.components.EJGroupedList
import com.anonamit.emptyjar.ui.components.EJListRow
import com.anonamit.emptyjar.ui.components.EJRowSeparator
import com.anonamit.emptyjar.ui.components.EJSectionGap
import com.anonamit.emptyjar.ui.components.EJSwitchRow
import com.anonamit.emptyjar.ui.components.JarRendererInfo
import com.anonamit.emptyjar.ui.components.copyToClipboard
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassSegmentedControl
import com.anonamit.emptyjar.data.WeatherFetcher
import com.anonamit.emptyjar.ui.moment.DayPeriod
import com.anonamit.emptyjar.ui.moment.JarThemeMode
import com.anonamit.emptyjar.ui.moment.LocalAmbience
import com.anonamit.emptyjar.ui.moment.WeatherMood
import com.anonamit.emptyjar.ui.moment.LocalUiPalette
import com.anonamit.emptyjar.ui.moment.SerifHeading
import com.anonamit.emptyjar.ui.theme.EJRadius
import com.anonamit.emptyjar.ui.theme.EJSpace
import com.anonamit.emptyjar.util.ShareUtils
import com.anonamit.emptyjar.util.formatLastSync
import com.anonamit.emptyjar.util.formatNoteDate
import com.anonamit.emptyjar.util.formatShortDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Settings (v3): compact grouped native list — section headers,
 * hairline separators, elegant switches, glass segmented controls,
 * native date/time pickers. Top-level screen: no back button.
 *
 * Every v1/v2 setting is preserved: break day, seal, haptics, sound,
 * reduced motion, room, Drive backup (all sync states),
 * daily reminder, export, fresh jar, about. New: Appearance
 * (System/Light/Dark) and a Developer section at the bottom holding
 * the renderer indicator and the test-break action. Destructive
 * actions confirm first; the archive is always preserved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: JarViewModel,
    onTestBreak: () -> Unit,
    onOpenDriveGuide: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var confirmNewJar by remember { mutableStateOf(false) }
    var confirmTestBreak by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    var showCrashReports by remember { mutableStateOf(false) }
    val crashReportCount = remember(showCrashReports) { CrashReports.list(context).size }
    val appVersion = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Throwable) {
            ""
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* result handled silently; reminder still schedules */ }

    // Coarse location, requested only when live weather is turned on.
    var locationDenied by remember { mutableStateOf(false) }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            locationDenied = false
            viewModel.setLocationWeatherEnabled(true)
        } else {
            // Stay manual/automatic gracefully — never block.
            locationDenied = true
            viewModel.setLocationWeatherEnabled(false)
        }
    }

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
                .padding(horizontal = EJSpace.screen)
        ) {
            Spacer(Modifier.height(EJSpace.md))
            Text(
                "Settings",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(EJSpace.lg))

            val s = settings
            if (s == null) {
                Text(
                    "Loading…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            // --- Theme ---
            EJGroupedList(
                title = "Theme",
                footer = "Auto changes by itself with the time of day " +
                    "and the weather. Pick a theme below to hold it " +
                    "still; tap Auto to let it live again. The room " +
                    "backdrop on home stays your separate choice."
            ) {
                val ambience = LocalAmbience.current
                val selectedTheme = JarThemeMode.fromName(s.uiTheme)
                EJListRow(
                    title = "Auto",
                    icon = Icons.Filled.AutoAwesome,
                    subtitle = if (ambience.autoTheme) {
                        "Auto · ${ambience.label} now — changes by itself"
                    } else {
                        "Dawn to night, tinted by the weather — " +
                            "changes by itself"
                    },
                    value = if (ambience.autoTheme) "On" else null,
                    chevron = !ambience.autoTheme,
                    onClick = { viewModel.setThemeMode("AUTO") }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Theme",
                    icon = Icons.Filled.Contrast,
                    subtitle = if (ambience.autoTheme) {
                        "Or hold one still: ${selectedTheme.label}"
                    } else {
                        "${selectedTheme.label} — ${selectedTheme.description}"
                    }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(
                            start = EJSpace.md,
                            end = EJSpace.md,
                            bottom = EJSpace.md
                        )
                ) {
                    JarThemeMode.entries.forEach { theme ->
                        ThemeSwatch(
                            theme = theme,
                            selected = !ambience.autoTheme &&
                                theme == selectedTheme,
                            onClick = {
                                viewModel.setUiTheme(theme.name)
                                viewModel.setThemeMode("MANUAL")
                            }
                        )
                    }
                }
            }
            EJSectionGap()

            // --- Weather ---
            EJGroupedList(
                title = "Weather",
                footer = "Weather paints the room — clouds, rain, " +
                    "storm, snow, fog, sun — and tints Auto theme. " +
                    "Live weather uses your approximate location " +
                    "only to ask Open-Meteo for the current weather; " +
                    "your location is never stored or synced."
            ) {
                val ambience = LocalAmbience.current
                val manualWeather = WeatherMood.fromName(s.weatherMood)
                EJListRow(
                    title = "Weather now",
                    icon = Icons.Filled.Cloud,
                    subtitle = when {
                        ambience.weather == null ->
                            "Automatic — pick a mood or turn on live weather"
                        ambience.weatherSource == "live" -> {
                            val updated = if (s.weatherUpdatedAt > 0) {
                                " · updated " + java.time.Instant
                                    .ofEpochMilli(s.weatherUpdatedAt)
                                    .atZone(ZoneId.systemDefault())
                                    .format(
                                        DateTimeFormatter.ofPattern(
                                            "h:mm a", Locale.ENGLISH
                                        )
                                    )
                            } else {
                                ""
                            }
                            "${ambience.weather.label}$updated · live"
                        }
                        ambience.weatherSource == "manual" ->
                            "${ambience.weather.label} · picked by you"
                        else ->
                            "${ambience.weather.label} · automatic " +
                                "(${DayPeriod.forTime(java.time.LocalTime.now()).label.lowercase()} mood)"
                    }
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(
                            start = EJSpace.md,
                            end = EJSpace.md,
                            bottom = EJSpace.md
                        )
                ) {
                    WeatherChoiceChip(
                        label = "Automatic",
                        selected = manualWeather == null,
                        onClick = { viewModel.setWeatherMood("") }
                    )
                    WeatherMood.entries.forEach { mood ->
                        WeatherChoiceChip(
                            label = mood.label,
                            selected = mood == manualWeather,
                            onClick = { viewModel.setWeatherMood(mood.name) }
                        )
                    }
                }
                EJRowSeparator()
                EJSwitchRow(
                    title = "Use my location weather",
                    icon = Icons.Filled.LocationOn,
                    subtitle = when {
                        locationDenied ->
                            "Location off — weather stays automatic. " +
                                "Turn it on anytime."
                        s.locationWeatherEnabled ->
                            "Live weather, refreshed when you return"
                        else ->
                            "Real weather where you are (approximate)"
                    },
                    checked = s.locationWeatherEnabled,
                    onCheckedChange = { enabled ->
                        if (!enabled) {
                            viewModel.setLocationWeatherEnabled(false)
                        } else if (WeatherFetcher.hasLocationPermission(context)) {
                            locationDenied = false
                            viewModel.setLocationWeatherEnabled(true)
                        } else {
                            locationPermissionLauncher.launch(
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        }
                    }
                )
                EJRowSeparator()
                EJSwitchRow(
                    title = "Weather sounds",
                    icon = Icons.Filled.Cloud,
                    subtitle = "Rain, wind and birds under the music",
                    checked = s.weatherSoundEnabled,
                    onCheckedChange = { viewModel.setWeatherSoundEnabled(it) }
                )
            }
            EJSectionGap()

            // --- The jar ---
            EJGroupedList(
                title = "The jar",
                footer = "On break day you can break the jar and read the whole year."
            ) {
                EJListRow(
                    title = "Break day",
                    icon = Icons.Filled.CalendarMonth,
                    value = formatShortDate(s.breakDate),
                    chevron = true,
                    onClick = { showDatePicker = true }
                )
                EJRowSeparator()
                EJSwitchRow(
                    title = "Seal slips until break day",
                    icon = Icons.Filled.Lock,
                    subtitle = "Slips stay hidden, like the real thing",
                    checked = s.sealNotes,
                    onCheckedChange = { viewModel.setSealNotes(it) }
                )
            }
            EJSectionGap()

            // --- Experience ---
            EJGroupedList(title = "Experience") {
                EJSwitchRow(
                    title = "Haptics",
                    icon = Icons.Filled.Vibration,
                    subtitle = "Feel slips clink and the lid pop",
                    checked = s.hapticsEnabled,
                    onCheckedChange = { viewModel.setHapticsEnabled(it) }
                )
                EJRowSeparator()
                EJSwitchRow(
                    title = "Sound",
                    icon = Icons.Filled.VolumeUp,
                    subtitle = "Music and soft glass and paper sounds",
                    checked = s.soundEnabled,
                    onCheckedChange = { viewModel.setSoundEnabled(it) }
                )
                EJRowSeparator()
                EJSwitchRow(
                    title = "Background music",
                    icon = Icons.Filled.MusicNote,
                    subtitle = "A gentle ambient loop in the jar room",
                    checked = s.musicEnabled,
                    onCheckedChange = { viewModel.setMusicEnabled(it) }
                )
                EJRowSeparator()
                EJSwitchRow(
                    title = "Reduced motion",
                    icon = Icons.Filled.Speed,
                    subtitle = "Calmer movement, gentler springs",
                    checked = s.reducedMotion,
                    onCheckedChange = { viewModel.setReducedMotion(it) }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Room",
                    icon = Icons.Filled.Tune,
                    subtitle = when (s.roomMode) {
                        "LIBRARY" -> "The night library, moon window and lamp"
                        "RAINY" -> "Rain on the window, candles lit"
                        else -> "The tea room, shoji light and incense"
                    }
                )
                Box(
                    modifier = Modifier.padding(
                        start = EJSpace.md,
                        end = EJSpace.md,
                        bottom = EJSpace.md
                    )
                ) {
                    GlassSegmentedControl(
                        options = listOf(
                            "TEA" to "Tea",
                            "LIBRARY" to "Library",
                            "RAINY" to "Rainy"
                        ),
                        selectedValue = s.roomMode,
                        onSelect = { viewModel.setRoomMode(it) }
                    )
                }
            }
            EJSectionGap()

            // --- Google Drive backup ---
            EJGroupedList(
                title = "Google Drive backup",
                footer = "Backups go to your own Drive, in a folder only " +
                    "EmptyJar can see. New phone? Sign in and everything comes back."
            ) {
                DriveBackupRows(
                    syncState = syncState,
                    onSignIn = { signInLauncher.launch(viewModel.signInIntent()) },
                    onSyncNow = { viewModel.syncNow() },
                    onRestore = { viewModel.restoreFromDrive() },
                    onSignOut = { confirmSignOut = true }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Drive sync setup guide",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    subtitle = when {
                        syncState.isSignedIn ->
                            "How Drive backup was set up, step by step"
                        syncState.errorMessage != null ->
                            "Sign-in not working? Follow the simple setup guide"
                        else ->
                            "First time? Simple steps, about 5 minutes"
                    },
                    chevron = true,
                    onClick = onOpenDriveGuide
                )
            }
            EJSectionGap()

            // --- Daily reminder ---
            EJGroupedList(title = "Daily reminder") {
                EJSwitchRow(
                    title = "Remind me every day",
                    icon = Icons.Filled.Notifications,
                    subtitle = "A small nudge: \"What good happened today?\"",
                    checked = s.reminderEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        viewModel.setReminder(enabled, s.reminderHour, s.reminderMinute)
                    }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Reminder time",
                    icon = Icons.Filled.Schedule,
                    value = LocalTime.of(s.reminderHour, s.reminderMinute)
                        .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)),
                    chevron = true,
                    onClick = { showTimePicker = true }
                )
            }
            EJSectionGap()

            // --- Your memories (export) ---
            EJGroupedList(title = "Your memories") {
                EJListRow(
                    title = "Export as text",
                    icon = Icons.Filled.Download,
                    chevron = true,
                    onClick = {
                        val text = buildString {
                            appendLine("My EmptyJar memories")
                            appendLine()
                            notes.forEach { note ->
                                appendLine("${formatNoteDate(note.createdAt)} ${com.anonamit.emptyjar.domain.momentLabel(note)}")
                                appendLine(note.text)
                                appendLine()
                            }
                        }
                        ShareUtils.shareText(context, "My EmptyJar memories", text)
                    }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Export as JSON",
                    icon = Icons.Filled.Download,
                    chevron = true,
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
                    }
                )
            }
            EJSectionGap()

            // --- Jar management ---
            EJGroupedList(
                title = "Jar management",
                footer = "A fresh jar sets the next break day to January 1 " +
                    "and seals again. Your memories are kept under their year."
            ) {
                EJListRow(
                    title = "Start a fresh jar",
                    icon = Icons.Filled.RestartAlt,
                    chevron = true,
                    onClick = { confirmNewJar = true }
                )
            }
            EJSectionGap()

            // --- About ---
            EJGroupedList(title = "About") {
                EJListRow(
                    title = "EmptyJar",
                    subtitle = "Fold your day — good and tough moments, one jar a year. " +
                        "Made by Amit Sahani. Open source from India.",
                    value = appVersion
                )
            }
            EJSectionGap()

            // --- Developer ---
            EJGroupedList(
                title = "Developer",
                footer = "Test break marks this year's jar as opened. " +
                    "Your memories are not deleted."
            ) {
                EJListRow(
                    title = "Renderer",
                    icon = Icons.Filled.Tune,
                    subtitle = JarRendererInfo.rendererLabel()
                )
                EJRowSeparator()
                EJListRow(
                    title = "Crash reports",
                    icon = Icons.Filled.BugReport,
                    subtitle = "Saved on this phone — view, copy or share",
                    value = if (crashReportCount > 0) crashReportCount.toString() else null,
                    chevron = true,
                    onClick = { showCrashReports = true }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Copy diagnostics",
                    icon = Icons.Filled.ContentCopy,
                    subtitle = "Version, device, renderer and recent log",
                    onClick = {
                        copyToClipboard(
                            context,
                            "EmptyJar diagnostics",
                            CrashReports.diagnosticsText(context)
                        )
                    }
                )
                EJRowSeparator()
                EJListRow(
                    title = "Break the jar now (test)",
                    icon = Icons.Filled.Celebration,
                    chevron = true,
                    onClick = { confirmTestBreak = true }
                )
            }

            Spacer(Modifier.height(EJSpace.navClearance))
        }
    }

    if (showCrashReports) {
        CrashReportsDialog(onDismiss = { showCrashReports = false })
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
            shape = RoundedCornerShape(EJRadius.lg),
            containerColor = MaterialTheme.colorScheme.surface,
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
            shape = RoundedCornerShape(EJRadius.lg),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Start a fresh jar?") },
            text = {
                Text(
                    "The break day moves to next January 1 and the jar seals again. " +
                        "Your memories are not deleted — they stay saved under their year."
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

    if (confirmTestBreak) {
        AlertDialog(
            onDismissRequest = { confirmTestBreak = false },
            shape = RoundedCornerShape(EJRadius.lg),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Break the jar now?") },
            text = {
                Text(
                    "This marks this year's jar as opened, like break day arrived. " +
                        "Your memories are not deleted."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmTestBreak = false
                    viewModel.breakJar()
                    onTestBreak()
                }) { Text("Break it") }
            },
            dismissButton = {
                TextButton(onClick = { confirmTestBreak = false }) { Text("Cancel") }
            }
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            shape = RoundedCornerShape(EJRadius.lg),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Sign out of Drive backup?") },
            text = {
                Text(
                    "Backups stop until you sign in again. " +
                        "Your memories stay on this phone and in your Drive."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    viewModel.signOut()
                }) {
                    Text("Sign out", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") }
            }
        )
    }
}

/** Drive backup rows for every sync state (behaviour unchanged). */
@Composable
private fun DriveBackupRows(
    syncState: SyncUiState,
    onSignIn: () -> Unit,
    onSyncNow: () -> Unit,
    onRestore: () -> Unit,
    onSignOut: () -> Unit
) {
    if (!syncState.isSignedIn) {
        EJListRow(
            title = "Sign in with Google",
            icon = Icons.Filled.CloudUpload,
            subtitle = syncState.errorMessage
                ?: "Back up your jar to your own Drive",
            chevron = true,
            onClick = onSignIn
        )
        if (syncState.errorMessage != null) {
            Text(
                syncState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(
                    start = EJSpace.md,
                    end = EJSpace.md,
                    bottom = EJSpace.md
                )
            )
        }
        return
    }

    val syncing = syncState.phase == SyncUiState.Phase.Syncing
    val statusText = when (syncState.phase) {
        SyncUiState.Phase.Syncing -> "Syncing…"
        SyncUiState.Phase.NeedsAuth ->
            syncState.errorMessage ?: "Google needs your OK to finish syncing."
        SyncUiState.Phase.Error ->
            syncState.errorMessage ?: "Sync didn't finish."
        else -> syncState.lastSyncAt?.let { "Last synced ${formatLastSync(it)}" }
            ?: "Not synced yet"
    }
    EJListRow(
        title = syncState.signedInEmail ?: "",
        icon = Icons.Filled.CloudDone,
        subtitle = statusText,
        trailing = {
            if (syncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    )
    EJRowSeparator()
    EJListRow(
        title = "Sync now",
        icon = Icons.Filled.Sync,
        chevron = true,
        enabled = !syncing,
        onClick = onSyncNow
    )
    EJRowSeparator()
    EJListRow(
        title = "Restore from Drive",
        icon = Icons.Filled.Refresh,
        chevron = true,
        enabled = !syncing,
        onClick = onRestore
    )
    EJRowSeparator()
    EJListRow(
        title = "Sign out",
        destructive = true,
        onClick = onSignOut
    )
}

/** One theme choice: mini room preview (ground, card, primary, accents). */
@Composable
private fun ThemeSwatch(
    theme: JarThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = theme.palette
    val ring = LocalUiPalette.current.ink
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(76.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 92.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.background)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) ring else palette.hairline,
                    shape = RoundedCornerShape(18.dp)
                )
                .clickable(role = Role.Button, onClick = onClick)
                .padding(8.dp)
        ) {
            Column {
                Box(
                    Modifier
                        .size(width = 56.dp, height = 26.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.hairline, RoundedCornerShape(9.dp))
                )
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.butter)
                    )
                    Box(
                        Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.lavender)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .size(width = 56.dp, height = 16.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.primary)
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            theme.label,
            style = SerifHeading.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = LocalUiPalette.current.ink,
            textAlign = TextAlign.Center
        )
    }
}

/** One weather choice pill in Settings → Weather. */
@Composable
private fun WeatherChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalUiPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) palette.primary else palette.background
            )
            .border(
                1.dp,
                if (selected) palette.primary else palette.hairline,
                RoundedCornerShape(999.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            label,
            style = SerifHeading.copy(fontSize = 13.sp),
            color = if (selected) palette.onPrimary else palette.secondary
        )
    }
}
