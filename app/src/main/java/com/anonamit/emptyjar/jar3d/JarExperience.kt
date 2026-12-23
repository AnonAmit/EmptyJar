package com.anonamit.emptyjar.jar3d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.domain.paperIndex
import com.anonamit.emptyjar.ui.moment.JarRoom
import com.anonamit.emptyjar.ui.moment.LocalUiPalette
import com.anonamit.emptyjar.ui.moment.WeatherMood
import com.anonamit.emptyjar.ui.moment.drawWeatherBack
import com.anonamit.emptyjar.ui.moment.drawWeatherFront
import com.anonamit.emptyjar.ui.moment.JarViewPreset
import com.anonamit.emptyjar.ui.moment.drawMomentJar
import com.anonamit.emptyjar.ui.moment.drawRoom
import com.anonamit.emptyjar.ui.moment.jarGeometry
import com.anonamit.emptyjar.ui.moment.slipPlacements
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The EmptyJar scene (v4.0.0): a painted Moment-Jar-style room with a
 * glass apothecary jar, rendered entirely with Compose Canvas. There
 * is no native engine in the startup path, so the Filament texture
 * crashes of v3.0.x cannot recur.
 *
 * The signal contract from v3 is preserved: [lidOpenSignal] lifts the
 * cork aside, [newSlipSignal] flutters the saved slip into the jar,
 * [shakeEvents] stir the pile, [breakSignal] cracks and spills it,
 * tapping a slip reports [onSlipSelected]. Dragging orbits with
 * parallax and damping.
 */
@Composable
fun JarExperience(
    notes: List<Note>,
    modifier: Modifier = Modifier,
    gravity: StateFlow<Float3>,
    shakeEvents: SharedFlow<Unit>,
    quality: JarQuality = JarQuality.AUTO,
    reducedMotion: Boolean = false,
    feedback: JarFeedbackSink = NoOpJarFeedbackSink,
    onSlipSelected: (Long) -> Unit = {},
    lidOpenSignal: SharedFlow<Unit>,
    newSlipSignal: SharedFlow<Long>,
    breakSignal: SharedFlow<Unit>,
    onBreakFinished: () -> Unit = {},
    sealed: Boolean = false,
    darkTheme: Boolean? = null,
    onRendererState: ((JarRendererState) -> Unit)? = null,
    room: JarRoom = JarRoom.TEA,
    viewPreset: JarViewPreset = JarViewPreset.FRONT,
    highlightKind: MomentKind? = null,
    replayNoteId: Long? = null,
    showRoomBackdrop: Boolean = true,
    weather: WeatherMood? = null
) {
    val scope = rememberCoroutineScope()
    val currentNotes by rememberUpdatedState(notes)
    val currentSealed by rememberUpdatedState(sealed)
    val gravityState by gravity.collectAsState()

    var canvasSize by remember { mutableStateOf(Size.Zero) }
    var timeMs by remember { mutableLongStateOf(0L) }
    var orbitX by remember { mutableFloatStateOf(0f) }
    var orbitVelocity by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    val corkLift = remember { Animatable(0f) }
    val dropProgress = remember { Animatable(0f) }
    var dropping by remember { mutableStateOf(false) }
    var dropKind by remember { mutableStateOf(MomentKind.GOOD) }
    var dropPaper by remember { mutableStateOf(0) }
    val stir = remember { Animatable(0f) }
    val breakProgress = remember { Animatable(0f) }
    var ritualJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(Unit) {
        JarRendererDiagnostics.update(
            JarRendererState(kind = JarRendererKind.CANVAS, qualityTier = quality.name)
        )
        onRendererState?.invoke(JarRendererDiagnostics.current)
    }

    // Frame ticker for rain / steam / motes + orbit damping.
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            timeMs = 1200L
            return@LaunchedEffect
        }
        while (true) {
            withFrameMillis { frame ->
                timeMs = frame
                if (abs(orbitVelocity) > 0.0004f) {
                    orbitX = (orbitX + orbitVelocity).coerceIn(-1f, 1f)
                    orbitVelocity *= 0.92f
                    if (abs(orbitX) >= 1f) orbitVelocity = 0f
                } else {
                    // Ease back toward centre when released.
                    orbitX *= 0.985f
                    tiltY *= 0.985f
                }
            }
        }
    }

    fun stirPile(strength: Float = 1f) {
        scope.launch {
            stir.snapTo(strength)
            stir.animateTo(0f, tween(durationMillis = 900))
        }
    }

    LaunchedEffect(shakeEvents) {
        shakeEvents.collect {
            feedback.onShake()
            if (!reducedMotion) stirPile(1f)
        }
    }

    LaunchedEffect(lidOpenSignal) {
        lidOpenSignal.collect {
            if (dropping) return@collect
            feedback.onLidToggle(true)
            scope.launch {
                corkLift.animateTo(
                    1f,
                    spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
                )
                delay(if (reducedMotion) 60 else 420)
                corkLift.animateTo(
                    0f,
                    spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)
                )
                feedback.onLidToggle(false)
            }
        }
    }

    LaunchedEffect(newSlipSignal) {
        newSlipSignal.collect { noteId ->
            val note = currentNotes.firstOrNull { it.id == noteId }
                ?: currentNotes.maxByOrNull { it.createdAt }
            dropKind = note?.momentKind ?: MomentKind.GOOD
            dropPaper = note?.paperIndex ?: 0
            ritualJob?.cancel()
            ritualJob = scope.launch {
                // Fold-in ritual: cork lifts aside while the slip is
                // already flying in from above the jar, drops through
                // the mouth, settles on the pile, then the cork
                // reseats. The note itself was saved before this runs;
                // the whole sequence is visual and never blocks data.
                feedback.onLidToggle(true)
                dropping = true
                dropProgress.snapTo(0f)
                launch {
                    corkLift.animateTo(
                        1f,
                        spring(
                            dampingRatio = 0.62f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                if (!reducedMotion) delay(160)
                feedback.onSlipDrop()
                dropProgress.animateTo(
                    1f,
                    tween(durationMillis = if (reducedMotion) 150 else 1150)
                )
                dropping = false
                feedback.onSlipSettled()
                feedback.onSlipCollision(0.5f)
                if (!reducedMotion) stirPile(0.45f)
                corkLift.animateTo(
                    0f,
                    spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow)
                )
                feedback.onLidToggle(false)
            }
        }
    }

    LaunchedEffect(breakSignal) {
        breakSignal.collect {
            scope.launch {
                feedback.onShatter()
                breakProgress.snapTo(0f)
                breakProgress.animateTo(
                    1f,
                    tween(durationMillis = if (reducedMotion) 250 else 1700)
                )
                onBreakFinished()
            }
        }
    }

    val parallax = (orbitX + gravityState.x.coerceIn(-1f, 1f) * 0.18f)
        .coerceIn(-1.2f, 1.2f)
    val paletteDark = LocalUiPalette.current.dark

    Canvas(
        modifier = modifier
            .onSizeChanged { canvasSize = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(notes, sealed, viewPreset) {
                detectTapGestures { tap ->
                    if (canvasSize == Size.Zero) return@detectTapGestures
                    val geo = jarGeometry(canvasSize, viewPreset, parallax)
                    val placements = slipPlacements(currentNotes, geo)
                    val hit = placements
                        .filter {
                            abs(it.center.x - tap.x) < it.width * 0.62f &&
                                abs(it.center.y - tap.y) < it.height * 0.85f
                        }
                        .minByOrNull {
                            val dx = it.center.x - tap.x
                            val dy = it.center.y - tap.y
                            dx * dx + dy * dy
                        }
                    when {
                        hit != null && currentSealed -> feedback.onSealedSlipTap()
                        hit != null -> {
                            feedback.onSlipExtracted()
                            onSlipSelected(hit.note.id)
                        }
                        abs(tap.x - geo.cx) < geo.jarW * 0.55f &&
                            tap.y > geo.mouthY && tap.y < geo.baseY -> {
                            feedback.onSlipCollision(0.35f)
                            if (!reducedMotion) stirPile(0.6f)
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { /* velocity carries into the frame loop */ },
                    onDragCancel = { orbitVelocity = 0f }
                ) { change, drag ->
                    change.consume()
                    val dx = drag.x / size.width.coerceAtLeast(1)
                    orbitX = (orbitX + dx * 2.4f).coerceIn(-1f, 1f)
                    orbitVelocity = dx * 0.55f
                    tiltY = (tiltY + drag.y / size.height.coerceAtLeast(1) * 1.6f)
                        .coerceIn(-1f, 1f)
                }
            }
    ) {
        if (showRoomBackdrop) {
            drawRoom(room, if (reducedMotion) 1200L else timeMs, parallax)
        }
        // Weather in the room: veil/clouds/rays behind the jar,
        // sparse rain/snow/fog in front of it. The frame ticker
        // only runs while composed/foregrounded, and reduced
        // motion freezes particles (no lightning glow at all).
        if (weather != null) {
            drawWeatherBack(weather, timeMs, reducedMotion, paletteDark)
        }
        drawMomentJar(
            notes = notes,
            preset = viewPreset,
            parallaxX = parallax,
            tiltY = tiltY,
            timeMs = if (reducedMotion) 1200L else timeMs,
            highlightKind = highlightKind,
            replayNoteId = replayNoteId,
            sealed = sealed,
            corkLift = corkLift.value,
            dropProgress = if (dropping) dropProgress.value else null,
            dropKind = dropKind,
            dropPaper = dropPaper,
            stirPhase = stir.value,
            breakProgress = breakProgress.value,
            reducedMotion = reducedMotion
        )
        if (weather != null) {
            drawWeatherFront(weather, timeMs, reducedMotion)
        }
    }
}
