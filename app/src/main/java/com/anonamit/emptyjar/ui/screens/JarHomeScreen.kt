package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.feedback.rememberFeedbackEngine
import com.anonamit.emptyjar.feedback.rememberMotionState
import com.anonamit.emptyjar.jar3d.JarExperience
import com.anonamit.emptyjar.jar3d.JarQuality
import com.anonamit.emptyjar.sync.SyncUiState
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.moment.JarRoom
import com.anonamit.emptyjar.ui.moment.LocalAmbience
import com.anonamit.emptyjar.ui.moment.WeatherMood
import com.anonamit.emptyjar.ui.moment.JarViewPreset
import com.anonamit.emptyjar.ui.moment.LocalUiPalette
import com.anonamit.emptyjar.ui.moment.PillButton
import com.anonamit.emptyjar.ui.moment.SerifDisplay
import com.anonamit.emptyjar.ui.moment.SerifHeading
import com.anonamit.emptyjar.ui.moment.TinyCaps
import com.anonamit.emptyjar.ui.moment.UnfoldOverlay
import com.anonamit.emptyjar.ui.moment.accent
import com.anonamit.emptyjar.ui.theme.EJSpace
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

/** Maps the persisted quality-mode string (legacy) to the jar quality. */
internal fun jarQualityFor(mode: String): JarQuality =
    JarQuality.entries.firstOrNull { it.name.equals(mode, ignoreCase = true) }
        ?: JarQuality.AUTO

/**
 * Jar home (v4): a painted room, the jar centre-stage, a frosted
 * status card with the good/tough split, room + view selectors, and
 * one dark pill — "Write a moment". Tapping a slip unfolds it over
 * the scene; counters highlight that kind inside the jar.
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
    val room = JarRoom.fromName(settings?.roomMode)
    val ambience = LocalAmbience.current
    var viewPreset by remember { mutableStateOf(JarViewPreset.FRONT) }
    var highlight by remember { mutableStateOf<MomentKind?>(null) }
    var unfoldIndex by remember { mutableStateOf<Int?>(null) }

    val motion = rememberMotionState()
    val feedback = rememberFeedbackEngine()
    val lidOpenSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val newSlipSignal = remember { MutableSharedFlow<Long>(extraBufferCapacity = 1) }
    val breakSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(externalLidSignal) {
        externalLidSignal?.collect { lidOpenSignal.emit(Unit) }
    }

    LaunchedEffect(pendingJarDrop, yearNotes) {
        if (pendingJarDrop && yearNotes.isNotEmpty()) {
            yearNotes.maxByOrNull { it.createdAt }?.let { newest ->
                newSlipSignal.emit(newest.id)
            }
            viewModel.consumeJarDrop()
        }
    }

    val today = LocalDate.now()
    fun dayOf(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    val notedToday = yearNotes.any { dayOf(it.createdAt) == today }
    val breakDate = settings?.breakDate
    val daysLeft = breakDate?.let { daysUntil(it) } ?: 0L
    val jarOpened = settings?.openedYear == viewModel.currentYear
    val breakDue = !jarOpened && breakDate != null && daysLeft <= 0L
    val sealed = settings?.sealNotes == true && !jarOpened

    val goodCount = yearNotes.count { it.momentKind == MomentKind.GOOD }
    val toughCount = yearNotes.size - goodCount

    // Replay: cycle the most recent day's slips, highlighting each.
    val replayDay = remember(yearNotes) {
        yearNotes.maxByOrNull { it.createdAt }?.let { dayOf(it.createdAt) }
    }
    val replayNotes = remember(yearNotes, replayDay) {
        yearNotes.filter { dayOf(it.createdAt) == replayDay }
            .sortedBy { it.createdAt }
    }
    var replaying by remember { mutableStateOf(false) }
    var replayIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(replaying, replayNotes) {
        if (!replaying || replayNotes.isEmpty()) return@LaunchedEffect
        replayIndex = 0
        while (replaying) {
            delay(if (reducedMotion) 900 else 1600)
            if (replayIndex >= replayNotes.lastIndex) {
                replaying = false
            } else {
                replayIndex++
            }
        }
    }

    var hintsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(settings?.hasSeenJarHints) {
        if (settings != null && settings?.hasSeenJarHints == false) {
            hintsVisible = true
            delay(6_000)
            hintsVisible = false
            viewModel.markJarHintsSeen()
        }
    }

    fun writeMoment() {
        if (hintsVisible) {
            hintsVisible = false
            viewModel.markJarHintsSeen()
        }
        scope.launch {
            lidOpenSignal.emit(Unit)
            if (!reducedMotion) delay(200)
            onAddNote()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        JarExperience(
            notes = yearNotes,
            modifier = Modifier.fillMaxSize(),
            gravity = motion.gravity,
            shakeEvents = motion.shakeEvents,
            quality = jarQualityFor(settings?.qualityMode ?: "AUTO"),
            reducedMotion = reducedMotion,
            feedback = feedback,
            onSlipSelected = { noteId ->
                val idx = yearNotes.indexOfFirst { it.id == noteId }
                if (idx >= 0 && !sealed) unfoldIndex = idx
            },
            lidOpenSignal = lidOpenSignal,
            newSlipSignal = newSlipSignal,
            breakSignal = breakSignal,
            onBreakFinished = {},
            sealed = sealed,
            room = room,
            weather = ambience.weather,
            viewPreset = viewPreset,
            highlightKind = if (sealed) null else highlight,
            replayNoteId = if (replaying) {
                replayNotes.getOrNull(replayIndex)?.id
            } else null
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = EJSpace.navClearance - 28.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // --- Status card ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
                    .background(LocalUiPalette.current.surface.copy(alpha = 0.93f))
                    .border(
                        1.dp, LocalUiPalette.current.hairline.copy(alpha = 0.8f),
                        RoundedCornerShape(24.dp)
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "EmptyJar",
                            style = SerifDisplay.copy(fontSize = 27.sp, lineHeight = 31.sp),
                            color = LocalUiPalette.current.ink
                        )
                        Text(
                            // Room + living ambience, e.g.
                            // "THE TEA ROOM · GOLDEN HOUR · RAINY".
                            if (ambience.autoTheme) {
                                "${room.roomName} · ${ambience.label.uppercase()}"
                            } else {
                                "${room.roomName} · ${viewModel.currentYear}"
                            },
                            style = TinyCaps,
                            color = LocalUiPalette.current.muted
                        )
                    }
                    // Sound mute toggle.
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(LocalUiPalette.current.background)
                            .clickable(role = Role.Button) {
                                viewModel.setSoundEnabled(!(settings?.soundEnabled ?: true))
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (settings?.soundEnabled == false) {
                                Icons.Filled.VolumeOff
                            } else {
                                Icons.Filled.VolumeUp
                            },
                            contentDescription = if (settings?.soundEnabled == false) {
                                "Unmute sounds"
                            } else {
                                "Mute sounds"
                            },
                            tint = LocalUiPalette.current.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (sealed) {
                    Text(
                        "${yearNotes.size} sealed " +
                            if (yearNotes.size == 1) "moment" else "moments",
                        style = SerifHeading.copy(fontSize = 16.sp),
                        color = LocalUiPalette.current.secondary
                    )
                } else {
                    // Split good/tough bar.
                    val total = (goodCount + toughCount).coerceAtLeast(1)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(LocalUiPalette.current.hairline)
                    ) {
                        if (goodCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(goodCount.toFloat() / total)
                                    .height(10.dp)
                                    .background(MomentKind.GOOD.accent())
                            )
                        }
                        if (toughCount > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(toughCount.toFloat() / total)
                                    .height(10.dp)
                                    .background(MomentKind.TOUGH.accent())
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CounterPill(
                            kind = MomentKind.GOOD,
                            count = goodCount,
                            selected = highlight == MomentKind.GOOD,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                highlight = if (highlight == MomentKind.GOOD) {
                                    null
                                } else {
                                    MomentKind.GOOD
                                }
                            }
                        )
                        CounterPill(
                            kind = MomentKind.TOUGH,
                            count = toughCount,
                            selected = highlight == MomentKind.TOUGH,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                highlight = if (highlight == MomentKind.TOUGH) {
                                    null
                                } else {
                                    MomentKind.TOUGH
                                }
                            }
                        )
                    }
                }

                val subline = buildString {
                    if (stats.currentStreak > 0) append(streakLabel(stats.currentStreak))
                    if (breakDate != null && !jarOpened && !breakDue) {
                        if (isNotEmpty()) append("  ·  ")
                        append("Break day ${formatShortDate(breakDate)} · in ${daysLeft}d")
                    }
                }
                if (subline.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        subline,
                        style = SerifHeading.copy(fontSize = 13.sp),
                        color = LocalUiPalette.current.muted
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // --- Room + view selectors ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // (SpaceBetween + tighter pill padding keeps both groups
                // unclipped with a clear gap on tall narrow phones.)
                SegmentedPills(
                    options = JarRoom.entries.map { it.label },
                    selectedIndex = room.ordinal,
                    onSelect = { viewModel.setRoomMode(JarRoom.entries[it].name) }
                )
                SegmentedPills(
                    options = JarViewPreset.entries.map { it.label },
                    selectedIndex = viewPreset.ordinal,
                    onSelect = { viewPreset = JarViewPreset.entries[it] }
                )
            }

            // Weather quick chip: shows the living weather; tap to
            // pick a mood by hand or hand it back to automatic.
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                WeatherChip(
                    ambienceWeather = ambience.weather,
                    manualWeather = WeatherMood.fromName(settings?.weatherMood),
                    liveWeather = settings?.locationWeatherEnabled == true,
                    onPick = { mood -> viewModel.setWeatherMood(mood?.name ?: "") }
                )
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(
                visible = hintsVisible,
                enter = fadeIn(), exit = fadeOut()
            ) {
                Text(
                    "Drag to look around · Tap a slip to unfold it · Shake to stir",
                    style = SerifHeading.copy(fontSize = 13.sp),
                    color = LocalUiPalette.current.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(LocalUiPalette.current.surface.copy(alpha = 0.93f))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            // Replay progress pill.
            if (replaying && replayNotes.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .shadow(8.dp, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(LocalUiPalette.current.primary)
                        .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        "Replaying ${replayIndex + 1} of ${replayNotes.size}",
                        style = SerifHeading.copy(fontSize = 14.sp),
                        color = LocalUiPalette.current.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(LocalUiPalette.current.onPrimary.copy(alpha = 0.18f))
                            .clickable(role = Role.Button) { replaying = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Stop,
                            contentDescription = "Stop replay",
                            tint = LocalUiPalette.current.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Break / Wrapped / sync quiet actions.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    jarOpened -> QuietPill("Jar open · See Wrapped", onOpenWrapped)
                    breakDue -> QuietPill("Break day is here · Break the jar", onOpenBreak)
                }
                if (syncState.isSignedIn) {
                    if (jarOpened || breakDue) Spacer(Modifier.width(8.dp))
                    val (icon, label) = when {
                        syncState.phase == SyncUiState.Phase.Syncing ->
                            Icons.Filled.Sync to "Syncing…"
                        syncState.offline -> Icons.Filled.CloudOff to "Offline"
                        syncState.phase == SyncUiState.Phase.NeedsAuth ->
                            Icons.Filled.CloudOff to "Drive needs your OK"
                        syncState.phase == SyncUiState.Phase.Error ->
                            Icons.Filled.CloudOff to "Sync issue"
                        syncState.lastSyncAt != null ->
                            Icons.Filled.CloudDone to "Synced"
                        else -> Icons.Filled.Sync to "Not synced yet"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(LocalUiPalette.current.surface.copy(alpha = 0.93f))
                            .clickable(role = Role.Button, onClick = onOpenSettings)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            icon, contentDescription = null,
                            tint = LocalUiPalette.current.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            label,
                            style = SerifHeading.copy(fontSize = 12.sp),
                            color = LocalUiPalette.current.secondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (replayNotes.isNotEmpty() && !sealed) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 54.dp)
                            .shadow(6.dp, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .background(LocalUiPalette.current.surface.copy(alpha = 0.94f))
                            .clickable(role = Role.Button) {
                                replaying = !replaying
                                if (replaying) replayIndex = 0
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (replaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = LocalUiPalette.current.ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (replayDay == today) "Replay today" else "Replay day",
                                style = SerifHeading.copy(fontSize = 15.sp),
                                color = LocalUiPalette.current.ink
                            )
                        }
                    }
                }
                PillButton(
                    text = if (notedToday) "Write another moment" else "Write a moment",
                    filled = true,
                    onClick = { writeMoment() },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        UnfoldOverlay(
            notes = yearNotes,
            index = unfoldIndex ?: 0,
            visible = unfoldIndex != null && !sealed,
            onIndexChange = { unfoldIndex = it },
            onRefold = { unfoldIndex = null },
            onOpenDetail = { id ->
                unfoldIndex = null
                onOpenNote(id)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun CounterPill(
    kind: MomentKind,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) kind.accent().copy(alpha = 0.55f)
                else LocalUiPalette.current.background.copy(alpha = 0.92f)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(kind.accent())
        )
        Spacer(Modifier.width(7.dp))
        Text(
            "$count ${kind.label}",
            style = SerifHeading.copy(fontSize = 15.sp),
            color = LocalUiPalette.current.ink
        )
    }
}

@Composable
private fun SegmentedPills(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .shadow(6.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(LocalUiPalette.current.surface.copy(alpha = 0.93f))
            .border(
                1.dp, LocalUiPalette.current.hairline.copy(alpha = 0.8f),
                RoundedCornerShape(999.dp)
            )
            .padding(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (selected) LocalUiPalette.current.primary else Color.Transparent
                    )
                    .clickable(role = Role.Button) { onSelect(index) }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = SerifHeading.copy(fontSize = 13.sp),
                    color = if (selected) {
                        LocalUiPalette.current.onPrimary
                    } else {
                        LocalUiPalette.current.secondary
                    }
                )
            }
        }
    }
}

@Composable
private fun QuietPill(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(LocalUiPalette.current.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = SerifHeading.copy(fontSize = 13.sp),
            color = LocalUiPalette.current.onPrimary
        )
    }
}

/** Icon for a weather mood, shared by the home chip. */
private fun weatherIcon(mood: WeatherMood?) = when (mood) {
    WeatherMood.SUNNY -> Icons.Filled.WbSunny
    WeatherMood.CLOUDY -> Icons.Filled.Cloud
    WeatherMood.RAINY -> Icons.Filled.WaterDrop
    WeatherMood.STORM -> Icons.Filled.Bolt
    WeatherMood.SNOW -> Icons.Filled.AcUnit
    WeatherMood.FOG -> Icons.Filled.CloudQueue
    null -> Icons.Filled.CloudQueue
}

/**
 * Home weather chip (v4.0.4): the room's current weather at a
 * glance. Tapping opens a small picker — Automatic (live location
 * weather when on, else the seasonal default) or any mood by hand.
 */
@Composable
private fun WeatherChip(
    ambienceWeather: WeatherMood?,
    manualWeather: WeatherMood?,
    liveWeather: Boolean,
    onPick: (WeatherMood?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(LocalUiPalette.current.surface.copy(alpha = 0.93f))
                .border(
                    1.dp, LocalUiPalette.current.hairline.copy(alpha = 0.8f),
                    RoundedCornerShape(999.dp)
                )
                .clickable(role = Role.Button) { open = true }
                .padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            Icon(
                weatherIcon(ambienceWeather),
                contentDescription = null,
                tint = LocalUiPalette.current.secondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    ambienceWeather == null -> "Weather: automatic"
                    manualWeather != null -> ambienceWeather.label
                    liveWeather -> "${ambienceWeather.label} · live"
                    else -> "${ambienceWeather.label} · auto"
                },
                style = SerifHeading.copy(fontSize = 13.sp),
                color = LocalUiPalette.current.ink
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (manualWeather == null) {
                            "Automatic weather ✓"
                        } else {
                            "Automatic weather"
                        }
                    )
                },
                onClick = {
                    open = false
                    onPick(null)
                }
            )
            WeatherMood.entries.forEach { mood ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (mood == manualWeather) {
                                "${mood.label} ✓"
                            } else {
                                mood.label
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(weatherIcon(mood), contentDescription = null)
                    },
                    onClick = {
                        open = false
                        onPick(mood)
                    }
                )
            }
        }
    }
}
