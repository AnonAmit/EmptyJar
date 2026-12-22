package com.anonamit.emptyjar.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.feedback.FeedbackEngine
import com.anonamit.emptyjar.feedback.rememberMotionState
import com.anonamit.emptyjar.jar3d.JarController
import com.anonamit.emptyjar.jar3d.JarExperience
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.wrapped.CeremonyColors
import com.anonamit.emptyjar.ui.wrapped.CeremonyGhostButton
import com.anonamit.emptyjar.ui.wrapped.CeremonyPrimaryButton
import com.anonamit.emptyjar.ui.wrapped.CeremonySans
import com.anonamit.emptyjar.ui.wrapped.CeremonySerif
import com.anonamit.emptyjar.ui.wrapped.Eyebrow
import com.anonamit.emptyjar.ui.wrapped.MemorySlipCard
import com.anonamit.emptyjar.ui.wrapped.plural
import com.anonamit.emptyjar.ui.wrapped.rememberCeremonyColors
import com.anonamit.emptyjar.util.daysUntil
import com.anonamit.emptyjar.util.formatNoteDate
import com.anonamit.emptyjar.util.formatShortDate
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.sin

/**
 * Break the jar (v3): the ceremony as a deliberate sequence, not a button.
 *
 * Ready → destructive confirmation → press-and-hold anticipation (the room
 * dims, the jar draws closer, tension builds in the ring) → 3·2·1 with
 * glass taps → fracture/shard spill via the jar3d engine → papers out →
 * unfold-and-read list. Memories are never deleted; breaking only marks
 * the year opened (existing [JarViewModel.breakJar]) and the archive,
 * Wrapped included, stays intact.
 *
 * Eligibility is unchanged from v1/v2: breakable once the break date is
 * reached or the year is already opened (the Developer-settings test
 * break marks it opened, then routes here, so it lands in Ready).
 *
 * Jar API assumptions (defensive, against the current contract):
 * - [JarExperience] takes `breakSignal: SharedFlow<Unit>` and reports
 *   `onBreakFinished`. An externally-owned [JarController] is passed in
 *   so anticipation can call `focusCamera()` for the cinematic glide
 *   (the engine also glides closer itself once cracking starts); a
 *   subtle wrapper scale/dim layers on top and is the whole effect on
 *   the Canvas fallback, where focusCamera is a no-op.
 * - A safety timeout reveals the year if the engine never reports back
 *   (e.g. Canvas fallback failure), so the user is never stranded.
 * - [FeedbackEngine] is used concretely (not just as JarFeedbackSink) for
 *   playShatter/playGlassTap, gated by the same settings it self-gates on.
 */
private enum class BreakPhase {
    LOCKED, EMPTY, READY, HOLD, COUNTDOWN, BREAKING, SPILLED, READING
}

@Composable
fun BreakJarScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit,
    onOpenWrapped: () -> Unit
) {
    val yearNotes by viewModel.yearNotes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val colors = rememberCeremonyColors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val reducedMotion = settings?.reducedMotion ?: false
    val quality = jarQualityFor(settings?.qualityMode ?: "AUTO")
    val breakDate = settings?.breakDate
    val alreadyOpened = settings?.openedYear == viewModel.currentYear
    val dateReached = breakDate != null && !LocalDate.now().isBefore(breakDate)
    val canBreak = alreadyOpened || dateReached

    // One feedback engine: sink for the jar, concrete hooks for ceremony.
    val feedback = remember { FeedbackEngine(context.applicationContext) }
    SideEffect {
        feedback.hapticsEnabled = settings?.hapticsEnabled ?: true
        feedback.soundEnabled = settings?.soundEnabled ?: true
    }
    DisposableEffect(feedback) { onDispose { feedback.release() } }

    val jarController = remember { JarController() }
    val motion = rememberMotionState()
    val lidOpenSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val newSlipSignal = remember { MutableSharedFlow<Long>(extraBufferCapacity = 1) }
    val breakSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    // Null until the ceremony itself starts; before that the phase is
    // derived live from settings/notes so a slow Room emission can never
    // strand the screen on EMPTY/LOCKED.
    var ceremonyPhase by remember { mutableStateOf<BreakPhase?>(null) }
    var showConfirm by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(3) }
    val holdProgress = remember { Animatable(0f) }
    var holdJob by remember { mutableStateOf<Job?>(null) }

    val currentPhase: BreakPhase? = ceremonyPhase ?: if (settings == null) {
        null
    } else {
        when {
            yearNotes.isEmpty() -> BreakPhase.EMPTY
            canBreak -> BreakPhase.READY
            else -> BreakPhase.LOCKED
        }
    }

    fun finishBreak() {
        if (currentPhase != BreakPhase.BREAKING &&
            currentPhase != BreakPhase.COUNTDOWN
        ) return
        viewModel.breakJar()
        ceremonyPhase = BreakPhase.SPILLED
    }

    fun startBreaking() {
        if (currentPhase != BreakPhase.COUNTDOWN) return
        ceremonyPhase = BreakPhase.BREAKING
        scope.launch {
            breakSignal.emit(Unit)
            delay(140)
            feedback.playShatter()
        }
    }

    // Anticipation: glide the camera in while the ring fills.
    LaunchedEffect(currentPhase) {
        if (currentPhase == BreakPhase.HOLD) {
            jarController.focusCamera(distance = 2.35f, durationSeconds = 1.8f)
        }
    }

    // Countdown ticks, then fracture.
    LaunchedEffect(currentPhase) {
        if (currentPhase == BreakPhase.COUNTDOWN) {
            for (tick in 3 downTo 1) {
                countdown = tick
                feedback.playGlassTap(0.35f + (3 - tick) * 0.22f)
                if (!reducedMotion) {
                    jarController.shakeJar(0.30f + (3 - tick) * 0.18f)
                }
                delay(if (reducedMotion) 320 else 520)
            }
            startBreaking()
        }
    }

    // Safety net: if the engine never reports back, still reveal the year.
    LaunchedEffect(currentPhase) {
        if (currentPhase == BreakPhase.BREAKING) {
            delay(6_000)
            finishBreak()
        }
    }

    // Back is locked mid-fracture; during the hold it steps back to Ready.
    BackHandler(
        enabled = currentPhase == BreakPhase.HOLD ||
            currentPhase == BreakPhase.COUNTDOWN ||
            currentPhase == BreakPhase.BREAKING
    ) {
        if (currentPhase == BreakPhase.HOLD) {
            holdJob?.cancel()
            scope.launch { holdProgress.snapTo(0f) }
            ceremonyPhase = BreakPhase.READY
        }
        // COUNTDOWN / BREAKING: swallow back; the moment completes.
    }

    val dimTarget = when (currentPhase) {
        BreakPhase.HOLD -> 0.28f * holdProgress.value
        BreakPhase.COUNTDOWN -> 0.38f
        BreakPhase.BREAKING -> 0.30f
        BreakPhase.SPILLED -> 0.10f
        else -> 0f
    }
    val dim by animateFloatAsState(
        targetValue = dimTarget,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 120f),
        label = "breakDim"
    )
    val jarScaleTarget = when (currentPhase) {
        BreakPhase.HOLD -> 1f + 0.03f * holdProgress.value
        BreakPhase.COUNTDOWN -> 1.04f
        BreakPhase.BREAKING -> 1.05f
        BreakPhase.SPILLED -> 1.02f
        else -> 1f
    }
    val jarScale by animateFloatAsState(
        targetValue = if (reducedMotion) 1f else jarScaleTarget,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 90f),
        label = "breakJarScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (settings == null || currentPhase == null) {
            CircularProgressIndicator(
                color = colors.accent,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        val reading = currentPhase == BreakPhase.READING
        Crossfade(
            targetState = reading,
            animationSpec = tween(if (reducedMotion) 120 else 450),
            label = "breakStage"
        ) { isReading ->
            if (isReading) {
                ReadingStage(
                    notes = yearNotes.sortedBy { it.createdAt },
                    year = viewModel.currentYear,
                    colors = colors,
                    reducedMotion = reducedMotion,
                    onUnfold = { feedback.onSlipExtracted() },
                    onOpenWrapped = onOpenWrapped,
                    onBack = onBack
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val backEnabled = currentPhase != BreakPhase.COUNTDOWN &&
                            currentPhase != BreakPhase.BREAKING
                        IconButton(
                            onClick = {
                                if (currentPhase == BreakPhase.HOLD) {
                                    holdJob?.cancel()
                                    scope.launch { holdProgress.snapTo(0f) }
                                    ceremonyPhase = BreakPhase.READY
                                } else {
                                    onBack()
                                }
                            },
                            enabled = backEnabled
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = if (backEnabled) colors.text else colors.hairline
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Break the jar",
                            style = TextStyle(
                                fontFamily = CeremonySans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 17.sp
                            ),
                            color = colors.text
                        )
                    }

                    // The jar, drawing closer as tension builds. Wrapper
                    // transform stands in for a camera move (no jar3d
                    // camera API yet — see file doc).
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = jarScale
                                scaleY = jarScale
                                if (!reducedMotion) {
                                    translationX = when (currentPhase) {
                                        BreakPhase.HOLD ->
                                            sin(holdProgress.value * 46f) *
                                                5f * holdProgress.value
                                        BreakPhase.COUNTDOWN ->
                                            if (countdown % 2 == 0) 4f else -4f
                                        else -> 0f
                                    }
                                }
                            }
                    ) {
                        JarExperience(
                            notes = yearNotes,
                            modifier = Modifier.fillMaxSize(),
                            gravity = motion.gravity,
                            shakeEvents = motion.shakeEvents,
                            quality = quality,
                            reducedMotion = reducedMotion,
                            feedback = feedback,
                            onSlipSelected = { /* Slips open after the break. */ },
                            lidOpenSignal = lidOpenSignal,
                            newSlipSignal = newSlipSignal,
                            breakSignal = breakSignal,
                            onBreakFinished = { finishBreak() },
                            controller = jarController,
                            sealed = (settings?.sealNotes == true) &&
                                !alreadyOpened &&
                                currentPhase != BreakPhase.SPILLED,
                            darkTheme = colors.dark
                        )
                    }

                    CeremonyCopy(
                        phase = currentPhase,
                        noteCount = yearNotes.size,
                        year = viewModel.currentYear,
                        alreadyOpened = alreadyOpened,
                        breakDate = breakDate,
                        countdown = countdown,
                        holdProgress = holdProgress.value,
                        colors = colors
                    )
                    Spacer(Modifier.height(22.dp))

                    when (currentPhase) {
                        BreakPhase.LOCKED -> {
                            CeremonyGhostButton(
                                text = "Back to the jar",
                                onClick = onBack,
                                colors = colors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BreakPhase.EMPTY -> {
                            CeremonyPrimaryButton(
                                text = "Back to the jar",
                                onClick = onBack,
                                colors = colors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BreakPhase.READY -> {
                            CeremonyPrimaryButton(
                                text = if (alreadyOpened) {
                                    "Break it again"
                                } else {
                                    "Begin"
                                },
                                onClick = { showConfirm = true },
                                colors = colors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BreakPhase.HOLD -> {
                            HoldToBreakButton(
                                progress = holdProgress.value,
                                colors = colors,
                                onHoldStart = {
                                    holdJob?.cancel()
                                    holdJob = scope.launch {
                                        holdProgress.animateTo(
                                            1f,
                                            tween(
                                                durationMillis = 1600,
                                                easing = LinearEasing
                                            )
                                        )
                                        if (holdProgress.value >= 1f) {
                                            ceremonyPhase = BreakPhase.COUNTDOWN
                                        }
                                    }
                                },
                                onHoldEnd = {
                                    // Any press end (release or system
                                    // cancel) before the ring closes resets;
                                    // completion already moved us to COUNTDOWN.
                                    if (currentPhase == BreakPhase.HOLD) {
                                        holdJob?.cancel()
                                        scope.launch {
                                            holdProgress.animateTo(
                                                0f,
                                                spring(
                                                    dampingRatio = 0.8f,
                                                    stiffness = 220f
                                                )
                                            )
                                        }
                                    }
                                },
                                onAccessibleBreak = {
                                    ceremonyPhase = BreakPhase.COUNTDOWN
                                }
                            )
                        }
                        BreakPhase.COUNTDOWN, BreakPhase.BREAKING -> {
                            Spacer(Modifier.height(96.dp))
                        }
                        BreakPhase.SPILLED -> {
                            CeremonyPrimaryButton(
                                text = "Read your memories",
                                onClick = { ceremonyPhase = BreakPhase.READING },
                                colors = colors,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            CeremonyGhostButton(
                                text = "See your Wrapped",
                                onClick = onOpenWrapped,
                                colors = colors,
                                accent = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BreakPhase.READING -> Unit
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }

        // Cinematic dim over everything except the copy's contrast needs:
        // kept subtle and neutral — no glow, no colour wash.
        if (dim > 0.01f) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dim * 0.55f))
            )
        }

        if (showConfirm) {
            AlertDialog(
                onDismissRequest = { showConfirm = false },
                containerColor = colors.surface,
                title = {
                    Text(
                        if (alreadyOpened) "Break it again?" else "Break the jar?",
                        style = TextStyle(
                            fontFamily = CeremonySerif,
                            fontSize = 24.sp
                        ),
                        color = colors.text
                    )
                },
                text = {
                    Text(
                        if (alreadyOpened) {
                            "This jar is already open, so this just replays the " +
                                "moment. Nothing is deleted — every slip stays " +
                                "saved, and your Wrapped stays as it is."
                        } else {
                            "The glass breaks and cannot be un-broken. " +
                                "Nothing inside is deleted: all " +
                                "${plural(yearNotes.size, "slip")} stay saved " +
                                "in your archive, ready to read and wrap."
                        },
                        style = TextStyle(
                            fontFamily = CeremonySans,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        ),
                        color = colors.secondary
                    )
                },
                confirmButton = {
                    CeremonyPrimaryButton(
                        text = "Break the jar",
                        onClick = {
                            showConfirm = false
                            scope.launch { holdProgress.snapTo(0f) }
                            ceremonyPhase = BreakPhase.HOLD
                        },
                        colors = colors
                    )
                },
                dismissButton = {
                    CeremonyGhostButton(
                        text = "Not yet",
                        onClick = { showConfirm = false },
                        colors = colors
                    )
                }
            )
        }
    }
}

@Composable
private fun CeremonyCopy(
    phase: BreakPhase,
    noteCount: Int,
    year: Int,
    alreadyOpened: Boolean,
    breakDate: LocalDate?,
    countdown: Int,
    holdProgress: Float,
    colors: CeremonyColors
) {
    val eyebrow: String
    val headline: String
    val body: String
    when (phase) {
        BreakPhase.LOCKED -> {
            val days = breakDate?.let { daysUntil(it) } ?: 0
            eyebrow = "Not yet"
            headline = if (days == 1L) "One more day." else "$days days to go."
            body = "You break this jar on " +
                (breakDate?.let { formatShortDate(it) } ?: "January 1") +
                ". Until then, ${plural(noteCount, "good moment")} " +
                (if (noteCount == 1) "waits" else "wait") +
                " inside. A test break lives in Settings, under Developer."
        }
        BreakPhase.EMPTY -> {
            eyebrow = "An empty jar"
            headline = "Nothing to break yet."
            body = "Fill the jar with good moments first. " +
                "Breaking it should feel like something."
        }
        BreakPhase.READY -> {
            eyebrow = if (alreadyOpened) "Already open" else "The day is here"
            headline = if (alreadyOpened) {
                "Your $year is already out."
            } else {
                "${plural(noteCount, "good moment")}, waiting."
            }
            body = if (alreadyOpened) {
                "Break it again for the fun of it, or head straight to " +
                    "your memories and Wrapped."
            } else {
                "A year of small good things, sealed in glass. " +
                    "When you are ready, break it open and read them back."
            }
        }
        BreakPhase.HOLD -> {
            eyebrow = "No undo"
            headline = when {
                holdProgress < 0.05f -> "Press and hold."
                holdProgress < 0.65f -> "Hold…"
                else -> "Almost there."
            }
            body = "Keep holding until the ring closes. Let go and nothing happens."
        }
        BreakPhase.COUNTDOWN -> {
            eyebrow = "Ready"
            headline = "$countdown"
            body = "Here it comes."
        }
        BreakPhase.BREAKING -> {
            eyebrow = "Breaking"
            headline = "There it goes."
            body = "A year, spilling out."
        }
        BreakPhase.SPILLED -> {
            eyebrow = "It's open"
            headline = "Your year is out."
            body = "${plural(noteCount, "slip")}, all kept. " +
                "Nothing was deleted — read them slowly."
        }
        BreakPhase.READING -> {
            eyebrow = ""
            headline = ""
            body = ""
        }
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 8.dp)
    ) {
        if (eyebrow.isNotEmpty()) {
            Eyebrow(eyebrow, colors)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            headline,
            style = TextStyle(
                fontFamily = CeremonySerif,
                fontSize = if (phase == BreakPhase.COUNTDOWN) 64.sp else 32.sp,
                lineHeight = if (phase == BreakPhase.COUNTDOWN) 68.sp else 38.sp
            ),
            color = colors.text,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            body,
            style = TextStyle(
                fontFamily = CeremonySans,
                fontSize = 15.sp,
                lineHeight = 22.sp
            ),
            color = colors.secondary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Deliberate press-and-hold: the ring fills over 1.6s; releasing early
 * springs it back and nothing breaks. TalkBack users get an equivalent
 * click action (confirmation has already happened by this point).
 */
@Composable
private fun HoldToBreakButton(
    progress: Float,
    colors: CeremonyColors,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    onAccessibleBreak: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(colors.surface)
                .border(1.dp, colors.hairline, CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "Press and hold to break the jar"
                    onClick(label = "Break the jar") {
                        onAccessibleBreak()
                        true
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            onHoldStart()
                            tryAwaitRelease()
                            onHoldEnd()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                val stroke = 5.dp.toPx()
                drawArc(
                    color = colors.hairline,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(
                "Hold",
                style = TextStyle(
                    fontFamily = CeremonySans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                ),
                color = colors.text
            )
        }
    }
}

/** Post-break reading: unfold each memory, oldest first. Archive intact. */
@Composable
private fun ReadingStage(
    notes: List<Note>,
    year: Int,
    colors: CeremonyColors,
    reducedMotion: Boolean,
    onUnfold: () -> Unit,
    onOpenWrapped: () -> Unit,
    onBack: () -> Unit
) {
    val unfolded = remember { mutableStateListOf<Long>() }
    LaunchedEffect(notes.firstOrNull()?.id) {
        val first = notes.firstOrNull()
        if (first != null && unfolded.isEmpty()) unfolded += first.id
    }
    val allUnfolded = notes.isNotEmpty() && unfolded.size >= notes.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to the jar",
                    tint = colors.text
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Your $year, slip by slip",
                    style = TextStyle(
                        fontFamily = CeremonySerif,
                        fontSize = 24.sp
                    ),
                    color = colors.text
                )
                Text(
                    "${plural(notes.size, "good moment")} · nothing deleted",
                    style = TextStyle(fontFamily = CeremonySans, fontSize = 13.sp),
                    color = colors.secondary
                )
            }
            CeremonyGhostButton(
                text = if (allUnfolded) "Fold all" else "Unfold all",
                onClick = {
                    unfolded.clear()
                    if (!allUnfolded) unfolded.addAll(notes.map { it.id })
                },
                colors = colors,
                accent = true
            )
        }
        Spacer(Modifier.height(14.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(notes, key = { _, note -> note.id }) { _, note ->
                val isOpen = note.id in unfolded
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            if (isOpen) {
                                unfolded.remove(note.id)
                            } else {
                                unfolded += note.id
                                onUnfold()
                            }
                        }
                        .semantics {
                            contentDescription = if (isOpen) {
                                "Fold slip from ${formatNoteDate(note.createdAt)}"
                            } else {
                                "Unfold slip from ${formatNoteDate(note.createdAt)}"
                            }
                        }
                ) {
                    if (isOpen) {
                        AnimatedVisibility(
                            visible = true,
                            enter = if (reducedMotion) {
                                fadeIn(tween(80))
                            } else {
                                expandVertically(
                                    spring(dampingRatio = 0.85f, stiffness = 200f)
                                ) + fadeIn(tween(220))
                            },
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            MemorySlipCard(note = note, colors = colors)
                        }
                    } else {
                        FoldedSlip(note = note, colors = colors)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        CeremonyPrimaryButton(
            text = "See your Wrapped",
            onClick = onOpenWrapped,
            colors = colors,
            icon = Icons.Filled.AutoAwesome,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        CeremonyGhostButton(
            text = "Back to the jar",
            onClick = onBack,
            colors = colors,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun FoldedSlip(note: Note, colors: CeremonyColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.paper, RoundedCornerShape(20.dp))
            .border(1.dp, colors.hairline, RoundedCornerShape(20.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                formatNoteDate(note.createdAt),
                style = TextStyle(
                    fontFamily = CeremonySans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp
                ),
                color = colors.text
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "Folded — tap to unfold",
                style = TextStyle(fontFamily = CeremonySans, fontSize = 13.sp),
                color = colors.secondary
            )
        }
        Icon(
            Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(22.dp)
        )
    }
}
