package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.feedback.rememberFeedbackEngine
import com.anonamit.emptyjar.feedback.rememberMotionState
import com.anonamit.emptyjar.jar3d.JarExperience
import com.anonamit.emptyjar.jar3d.JarQuality
import com.anonamit.emptyjar.sync.SyncUiState
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.theme.EJIconSize
import com.anonamit.emptyjar.ui.theme.EJSpace
import com.anonamit.emptyjar.ui.theme.dayCountLabel
import com.anonamit.emptyjar.ui.theme.slipCountLabel
import com.anonamit.emptyjar.ui.theme.streakLabel
import com.anonamit.emptyjar.util.daysUntil
import com.anonamit.emptyjar.util.formatShortDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Maps the persisted quality-mode string to the jar engine's quality.
 * Resolved by entry name so the UI compiles against any enum spelling
 * the engine ships; unknown values fall back to the first entry.
 */
internal fun jarQualityFor(mode: String): JarQuality =
    JarQuality.entries.firstOrNull { it.name.equals(mode, ignoreCase = true) }
        ?: JarQuality.entries.first()

/**
 * Jar home (v3): the 3D jar is the hero on a neutral studio
 * background that blends with the scene. Around it, almost nothing —
 * a minimal header, one quiet stats line, a refined break-day
 * countdown, and one prioritised add-memory action. Everything else
 * lives in the floating dock. Gesture hints show once, then fade
 * away for good (persisted via SettingsStore.hasSeenJarHints).
 */
@Composable
fun JarHomeScreen(
    viewModel: JarViewModel,
    onAddNote: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenBreak: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNote: (Long) -> Unit = {},
    externalLidSignal: SharedFlow<Unit>? = null
) {
    val yearNotes by viewModel.yearNotes.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val pendingJarDrop by viewModel.pendingJarDrop.collectAsStateWithLifecycle()

    val reducedMotion = settings?.reducedMotion ?: false
    val quality = jarQualityFor(settings?.qualityMode ?: "AUTO")

    // --- Jar engine wiring ---
    val motion = rememberMotionState()
    val feedback = rememberFeedbackEngine()
    val lidOpenSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val newSlipSignal = remember { MutableSharedFlow<Long>(extraBufferCapacity = 1) }
    val breakSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val scope = rememberCoroutineScope()

    // The dock's centre action (owned by MainActivity) pops the lid too.
    LaunchedEffect(externalLidSignal) {
        externalLidSignal?.collect { lidOpenSignal.emit(Unit) }
    }

    // A memory was just saved in the editor: drop its slip into the jar.
    LaunchedEffect(pendingJarDrop, yearNotes) {
        if (pendingJarDrop && yearNotes.isNotEmpty()) {
            yearNotes.maxByOrNull { it.createdAt }?.let { newest ->
                newSlipSignal.emit(newest.id)
            }
            viewModel.consumeJarDrop()
        }
    }

    val gravity by motion.gravity.collectAsStateWithLifecycle()
    val azimuth = gravity.x.coerceIn(-1f, 1f) * 0.6f

    val today = LocalDate.now()
    val notedToday = yearNotes.any {
        Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate() == today
    }
    val breakDate = settings?.breakDate
    val daysLeft = breakDate?.let { daysUntil(it) } ?: 0L
    val jarOpened = settings?.openedYear == viewModel.currentYear
    val breakDue = !jarOpened && breakDate != null && daysLeft <= 0L

    // Gesture hints: shown on first visits, fade after a few seconds,
    // and never come back once seen.
    var hintsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(settings?.hasSeenJarHints) {
        if (settings != null && settings?.hasSeenJarHints == false) {
            hintsVisible = true
            delay(6_000)
            hintsVisible = false
            viewModel.markJarHintsSeen()
        }
    }

    fun addSlipWithLid() {
        if (hintsVisible) {
            hintsVisible = false
            viewModel.markJarHintsSeen()
        }
        scope.launch {
            lidOpenSignal.emit(Unit)
            if (!reducedMotion) delay(180)
            onAddNote()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            azimuth = azimuth,
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = EJSpace.screen)
                .padding(bottom = EJSpace.navClearance),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(EJSpace.xs))

            // Minimal header: wordmark + year. Settings lives in the dock.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "EmptyJar",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${viewModel.currentYear}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // The jar, centre-stage, taking all the room it can.
            JarExperience(
                notes = yearNotes,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                gravity = motion.gravity,
                shakeEvents = motion.shakeEvents,
                quality = quality,
                reducedMotion = reducedMotion,
                feedback = feedback,
                onSlipSelected = { noteId -> onOpenNote(noteId) },
                lidOpenSignal = lidOpenSignal,
                newSlipSignal = newSlipSignal,
                breakSignal = breakSignal,
                onBreakFinished = { /* Breaking happens on the break screen. */ },
                // Sealed jar: slips in the scene never reveal their text.
                sealed = settings?.sealNotes == true && !jarOpened,
                // Follow the in-app appearance, not just the system theme,
                // so the studio backdrop matches the screen behind it.
                darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
            )

            // One-time gesture hints, fading away.
            AnimatedVisibility(
                visible = hintsVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    "Drag to spin · Tap a slip to read it · Shake to stir",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = EJSpace.xs)
                )
            }

            // Quiet stats — plain text, no pills.
            Text(
                text = buildString {
                    append(slipCountLabel(yearNotes.size))
                    if (stats.currentStreak > 0) {
                        append("  ·  ")
                        append(streakLabel(stats.currentStreak))
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(EJSpace.xxs))

            // Refined break-day countdown.
            when {
                jarOpened -> QuietAction(
                    text = "Your jar is open · See your Wrapped",
                    onClick = onOpenWrapped
                )
                breakDue -> QuietAction(
                    text = "Break day is here · Break the jar",
                    accent = true,
                    onClick = onOpenBreak
                )
                breakDate != null -> Text(
                    text = "Break day ${formatShortDate(breakDate)} · in ${dayCountLabel(daysLeft)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Drive sync status, whisper-quiet, only when signed in.
            if (syncState.isSignedIn) {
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
                        Icons.Filled.CloudDone to "Synced"
                    else -> Icons.Filled.Sync to "Not synced yet"
                }
                Spacer(Modifier.height(EJSpace.xxs))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onOpenSettings
                        )
                        .padding(horizontal = EJSpace.xs)
                ) {
                    Icon(
                        imageVector = syncIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(EJIconSize.sm)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = syncLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(EJSpace.lg))

            // The one prioritised action.
            Text(
                text = if (notedToday) "Today's memory is in." else "What good happened today?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(EJSpace.sm))
            GlassButton(
                text = if (notedToday) "Add another memory" else "Add today's memory",
                icon = Icons.Filled.Add,
                onClick = { addSlipWithLid() },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** A quiet centred text action (break day / Wrapped), 48dp target. */
@Composable
private fun QuietAction(
    text: String,
    onClick: () -> Unit,
    accent: Boolean = false
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = EJSpace.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (accent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center
        )
    }
}
