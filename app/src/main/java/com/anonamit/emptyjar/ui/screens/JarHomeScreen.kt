package com.anonamit.emptyjar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.anonamit.emptyjar.ui.glass.GlassCard
import com.anonamit.emptyjar.ui.glass.GlassChip
import com.anonamit.emptyjar.ui.glass.GlassIconButton
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.glassEnter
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
 * Jar home (Liquid Glass): the jar sits centre-stage over the ambient
 * light scene, with glass stat chips, a countdown pill, and the Drive
 * sync chip floating around it. The floating nav pill lives in
 * MainActivity; this screen owns the jar wiring:
 * - motion sensors + feedback engine feed [JarExperience],
 * - the add-slip actions pop the lid before navigating,
 * - a rising note count drops the new slip into the jar,
 * - tapping a slip in the jar opens its detail.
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

    val reducedMotion = settings?.reducedMotion ?: false
    val quality = jarQualityFor(settings?.qualityMode ?: "AUTO")

    // --- Jar engine wiring (engine + feedback workstreams) ---
    val motion = rememberMotionState()
    val feedback = rememberFeedbackEngine()
    val lidOpenSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val newSlipSignal = remember { MutableSharedFlow<Long>(extraBufferCapacity = 1) }
    val breakSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val scope = rememberCoroutineScope()

    // The nav pill's centre action (owned by MainActivity) pops the lid too.
    LaunchedEffect(externalLidSignal) {
        externalLidSignal?.collect { lidOpenSignal.emit(Unit) }
    }

    // A rising slip count means a note was just saved: drop it in.
    var previousCount by remember { mutableIntStateOf(-1) }
    LaunchedEffect(yearNotes) {
        if (previousCount >= 0 && yearNotes.size > previousCount) {
            yearNotes.maxByOrNull { it.createdAt }?.let { newest ->
                newSlipSignal.emit(newest.id)
            }
        }
        previousCount = yearNotes.size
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

    fun addSlipWithLid() {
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GlassSpace.screen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))

            // Header: wordmark + sync/settings.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "EmptyJar",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "One good moment a day. One jar a year.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GlassIconButton(
                    icon = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    onClick = onOpenSettings
                )
            }

            // The jar, centre-stage.
            JarExperience(
                notes = yearNotes,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp),
                gravity = motion.gravity,
                shakeEvents = motion.shakeEvents,
                quality = quality,
                reducedMotion = reducedMotion,
                feedback = feedback,
                onSlipSelected = { noteId -> onOpenNote(noteId) },
                lidOpenSignal = lidOpenSignal,
                newSlipSignal = newSlipSignal,
                breakSignal = breakSignal,
                onBreakFinished = { /* Breaking happens on the break screen. */ }
            )
            Text(
                "Drag to spin the jar. Tap a slip to read it. Shake your phone to stir it.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))

            // Glass stat chips + countdown pill.
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.glassEnter(reducedMotion = reducedMotion)
            ) {
                GlassChip(
                    label = "${yearNotes.size} slips",
                    icon = Icons.Filled.StickyNote2,
                    onClick = onOpenNotes
                )
                GlassChip(
                    label = "${stats.currentStreak}-day streak",
                    icon = Icons.Filled.LocalFireDepartment
                )
                GlassChip(
                    label = when {
                        jarOpened -> "Jar opened"
                        daysLeft > 0 -> "Breaks in $daysLeft days"
                        else -> "Time to break it"
                    },
                    icon = Icons.Filled.Event,
                    selected = !jarOpened && daysLeft <= 0L,
                    onClick = onOpenBreak
                )
            }

            // Drive sync chip (only when signed in, as before).
            if (syncState.isSignedIn) {
                Spacer(Modifier.height(10.dp))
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
                GlassChip(
                    label = syncLabel,
                    icon = syncIcon,
                    onClick = onOpenSettings,
                    modifier = Modifier.glassEnter(
                        delayMillis = 60,
                        reducedMotion = reducedMotion
                    )
                )
            }

            Spacer(Modifier.height(22.dp))
            Text(
                text = if (notedToday) "Today's slip is in. Add another?"
                else "What good happened today?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Even a small thing counts. A good chai counts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            GlassButton(
                text = "Drop a slip in the jar",
                icon = Icons.Filled.Add,
                onClick = { addSlipWithLid() },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeAction(
                    icon = Icons.Filled.StickyNote2,
                    label = "My slips",
                    onClick = onOpenNotes,
                    modifier = Modifier.weight(1f)
                )
                HomeAction(
                    icon = Icons.Filled.Celebration,
                    label = "Break jar",
                    onClick = onOpenBreak,
                    modifier = Modifier.weight(1f)
                )
                HomeAction(
                    icon = Icons.Filled.AutoAwesome,
                    label = "Wrapped",
                    onClick = onOpenWrapped,
                    modifier = Modifier.weight(1f)
                )
            }

            if (breakDate != null && !jarOpened) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "You break this jar on ${formatShortDate(breakDate)}.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(GlassSpace.navClearance))
        }
    }
}

@Composable
private fun HomeAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            vertical = 16.dp,
            horizontal = 8.dp
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
