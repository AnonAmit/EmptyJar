package com.anonamit.emptyjar.jar3d

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.jar3d.render.JarMaterials
import com.anonamit.emptyjar.jar3d.render.ResolvedTier
import com.anonamit.emptyjar.jar3d.render.buildJarMaterials
import com.anonamit.emptyjar.jar3d.render.resolveTier
import com.google.android.filament.Engine
import com.google.android.filament.Filament
import io.github.sceneview.Scene
import io.github.sceneview.SceneView
import io.github.sceneview.environment.Environment
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The EmptyJar 3D experience (v2.0.0): a real-time Filament glass jar with
 * physics-driven paper slips, rendered through SceneView.
 *
 * Contract (other workstreams code against this exact signature):
 * - [notes] drives the slips; new ids drop in, removed ids disappear.
 * - [gravity] is jar-local gravity in m/s^2 (device tilt tilts the pile).
 * - [shakeEvents] bursts the slips upward.
 * - Tap a slip (or long-press) to extract it: it unfolds out of the mouth
 *   and [onSlipSelected] fires with the note id. Tap the lid to open/close.
 * - [lidOpenSignal] opens the lid (e.g. when adding a note);
 *   [newSlipSignal] drops the given note's slip in;
 *   [breakSignal] runs the crack/shatter/spill ceremony, ending with
 *   [onBreakFinished].
 * - If Filament cannot initialise, a Canvas fallback renders instead.
 */
@Composable
fun JarExperience(
    notes: List<Note>,
    modifier: Modifier = Modifier,
    gravity: StateFlow<Float3>,
    shakeEvents: SharedFlow<Unit>,
    quality: JarQuality,
    reducedMotion: Boolean,
    feedback: JarFeedbackSink,
    onSlipSelected: (Long) -> Unit,
    lidOpenSignal: SharedFlow<Unit>,
    newSlipSignal: SharedFlow<Long>,
    breakSignal: SharedFlow<Unit>,
    onBreakFinished: () -> Unit
) {
    val context = LocalContext.current
    val tier = remember(quality) {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)
        resolveTier(
            quality = quality,
            totalRamBytes = memoryInfo.totalMem,
            cpuCores = Runtime.getRuntime().availableProcessors()
        )
    }

    // Engine + compiled materials are shared process-wide (like SceneView's
    // default engine) so navigating between jar screens never recompiles
    // shaders. Per-instance scenes/nodes are still created and destroyed
    // with each composition.
    val shared = remember(tier) {
        JarSharedResources.acquire(context.applicationContext, tier)
    }

    if (shared == null) {
        JarCanvasFallback(
            notes = notes,
            modifier = modifier,
            gravity = gravity,
            shakeEvents = shakeEvents,
            reducedMotion = reducedMotion,
            feedback = feedback,
            onSlipSelected = onSlipSelected,
            lidOpenSignal = lidOpenSignal,
            newSlipSignal = newSlipSignal,
            breakSignal = breakSignal,
            onBreakFinished = onBreakFinished
        )
        return
    }

    key(tier) {
        JarScene(
            shared = shared,
            tier = tier,
            notes = notes,
            modifier = modifier,
            gravity = gravity,
            shakeEvents = shakeEvents,
            reducedMotion = reducedMotion,
            feedback = feedback,
            onSlipSelected = onSlipSelected,
            lidOpenSignal = lidOpenSignal,
            newSlipSignal = newSlipSignal,
            breakSignal = breakSignal,
            onBreakFinished = onBreakFinished
        )
    }
}

/** Process-wide Filament engine + per-tier materials, built lazily once. */
internal object JarSharedResources {

    class Shared(
        val engine: Engine,
        val materialLoader: MaterialLoader,
        val materials: JarMaterials
    )

    private var engine: Engine? = null
    private var materialLoader: MaterialLoader? = null
    private val materialsByTier = mutableMapOf<ResolvedTier, JarMaterials>()
    private var failed: Boolean = false

    @Synchronized
    fun acquire(context: Context, tier: ResolvedTier): Shared? {
        if (failed) return null
        return try {
            val eng = engine ?: run {
                Filament.init()
                Engine.create().also { engine = it }
            }
            val loader = materialLoader ?: MaterialLoader(eng, context).also { materialLoader = it }
            val materials = materialsByTier.getOrPut(tier) {
                buildJarMaterials(eng, loader, tier)
            }
            Shared(eng, loader, materials)
        } catch (t: Throwable) {
            failed = true
            null
        }
    }
}

@Composable
private fun JarScene(
    shared: JarSharedResources.Shared,
    tier: ResolvedTier,
    notes: List<Note>,
    modifier: Modifier,
    gravity: StateFlow<Float3>,
    shakeEvents: SharedFlow<Unit>,
    reducedMotion: Boolean,
    feedback: JarFeedbackSink,
    onSlipSelected: (Long) -> Unit,
    lidOpenSignal: SharedFlow<Unit>,
    newSlipSignal: SharedFlow<Long>,
    breakSignal: SharedFlow<Unit>,
    onBreakFinished: () -> Unit
) {
    val engine = shared.engine
    // SceneView's default view disables shadowing; the jar needs shadow maps
    // (except LITE) and screen-space refraction for the glass tiers.
    val filamentView = rememberView(engine) {
        SceneView.createView(engine).apply {
            setShadowingEnabled(tier != ResolvedTier.LITE)
            setScreenSpaceRefractionEnabled(tier.refraction)
        }
    }
    val filamentScene = rememberScene(engine)
    val environment = remember(shared) {
        Environment(
            indirectLight = shared.materials.indirectLight,
            skybox = shared.materials.skybox
        )
    }
    val cameraNode = rememberCameraNode(engine) {
        position = Position(0f, 1.4f, 2.9f)
    }
    val keyLightNode = rememberMainLightNode(engine) {
        intensity = 62000f
    }
    val childNodes = rememberNodes()

    val controller = remember { JarController() }
    val currentOnSlipSelected by rememberUpdatedState(onSlipSelected)
    val currentOnBreakFinished by rememberUpdatedState(onBreakFinished)
    val currentFeedback by rememberUpdatedState(feedback)

    SideEffect {
        controller.bind(
            gravity = gravity,
            feedback = currentFeedback,
            reducedMotion = reducedMotion,
            onSlipSelected = { id -> currentOnSlipSelected(id) },
            onBreakFinished = { currentOnBreakFinished() }
        )
    }

    LaunchedEffect(controller, shared) {
        controller.attach(
            engine = engine,
            materials = shared.materials,
            tier = tier,
            filamentScene = filamentScene,
            cameraNode = cameraNode,
            keyLightNode = keyLightNode,
            childNodes = childNodes
        )
    }

    LaunchedEffect(controller, notes) {
        controller.syncNotes(notes)
    }

    LaunchedEffect(controller, shakeEvents) {
        shakeEvents.collect { controller.queueShake() }
    }
    LaunchedEffect(controller, lidOpenSignal) {
        lidOpenSignal.collect { controller.openLidSignal() }
    }
    LaunchedEffect(controller, newSlipSignal) {
        newSlipSignal.collect { noteId -> controller.newSlipSignal(noteId) }
    }
    LaunchedEffect(controller, breakSignal) {
        breakSignal.collect { controller.startBreak() }
    }

    DisposableEffect(controller) {
        onDispose { controller.detach() }
    }

    Box(
        modifier = modifier.onSizeChanged { size ->
            controller.setViewportSize(size.width, size.height)
        }
    ) {
        Scene(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            materialLoader = shared.materialLoader,
            view = filamentView,
            scene = filamentScene,
            // Our own IBL/skybox, so SceneView never loads its neutral KTX
            // environment or fights the controller for the scene lighting.
            environment = environment,
            mainLightNode = keyLightNode,
            cameraNode = cameraNode,
            childNodes = childNodes,
            cameraManipulator = null,
            onFrame = { frameTimeNanos -> controller.onFrame(frameTimeNanos) }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(controller) {
                    // detectTransformGestures has no start/end callbacks on
                    // this Compose version, so track them manually: start on
                    // the first transform event, end when every pointer lifts.
                    var orbiting = false
                    coroutineScope {
                        launch {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    if (orbiting && event.changes.none { it.pressed }) {
                                        orbiting = false
                                        controller.onOrbitEnd()
                                    }
                                }
                            }
                        }
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (!orbiting) {
                                orbiting = true
                                controller.onOrbitStart()
                            }
                            controller.onOrbit(pan.x, pan.y, zoom)
                        }
                    }
                }
                .pointerInput(controller) {
                    detectTapGestures(
                        onTap = { offset -> controller.onTap(offset.x, offset.y) },
                        onLongPress = { offset -> controller.onLongPress(offset.x, offset.y) },
                        onDoubleTap = { controller.onDoubleTap() }
                    )
                }
        )
    }
}
