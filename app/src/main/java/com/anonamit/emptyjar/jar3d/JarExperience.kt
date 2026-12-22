package com.anonamit.emptyjar.jar3d

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.diagnostics.AppLog
import com.anonamit.emptyjar.diagnostics.EngineGuard
import com.anonamit.emptyjar.jar3d.render.JAR_LOG_TAG
import com.anonamit.emptyjar.jar3d.render.JarMaterials
import com.anonamit.emptyjar.jar3d.render.ResolvedTier
import com.anonamit.emptyjar.jar3d.render.buildJarMaterials
import com.anonamit.emptyjar.jar3d.render.resolveTier
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.View
import com.google.android.filament.utils.Utils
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
 * The EmptyJar 3D experience (v3.0.0): a real-time Filament glass jar with
 * physics-driven paper slips in a neutral white/gray studio, rendered
 * through SceneView. Scene background matches the shared palette
 * (#F5F5F7 light / #0B0B0D dark) so it blends into the screen.
 *
 * Contract (other workstreams code against this; v2 signature preserved,
 * v3 params all have defaults):
 * - [notes] drives the slips; new ids drop in, removed ids disappear.
 * - [gravity] is jar-local gravity in m/s^2 (device tilt tilts the pile).
 *   Camera orbit never changes gravity.
 * - [shakeEvents] bursts the slips upward.
 * - Tap a slip (or long-press) to extract it: it unfolds out of the mouth
 *   and [onSlipSelected] fires with the note id. Tap the lid to open/close.
 * - [sealed]: sealed slips never extract and never reveal text; taps fire
 *   [JarFeedbackSink.onSealedSlipTap] instead.
 * - [lidOpenSignal] opens the lid; [newSlipSignal] runs the add ritual for
 *   the given note; [breakSignal] runs the crack/shatter/spill ceremony,
 *   ending with [onBreakFinished].
 * - [controller]: optional externally-owned [JarController] so UI can call
 *   `playAddRitual(id)`, `openLid()`, `breakJar()`, `focusCamera()`, …
 *   directly (works on the Canvas fallback too). When null, one is
 *   remembered internally and the signals above drive it.
 * - [darkTheme]: null = follow system. Selects the neutral studio variant.
 * - [onRendererState]: notified with the live [JarRendererState]
 *   (Filament vs simple glass vs Canvas + failure reason). The same state
 *   is always readable via [JarRendererDiagnostics] for Developer settings.
 * - If Filament cannot initialise, a neutral pseudo-3D Canvas fallback
 *   renders instead and the reason is logged + published, never swallowed.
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
    onBreakFinished: () -> Unit,
    sealed: Boolean = false,
    darkTheme: Boolean? = null,
    controller: JarController? = null,
    onRendererState: ((JarRendererState) -> Unit)? = null
) {
    val context = LocalContext.current
    val dark = darkTheme ?: isSystemInDarkTheme()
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

    val jarController = controller ?: remember { JarController() }

    // Engine + compiled materials are shared process-wide (like SceneView's
    // default engine) so navigating between jar screens never recompiles
    // shaders. Per-instance scenes/nodes are still created and destroyed
    // with each composition. Materials are cached per (tier, theme).
    //
    // v3.0.2: acquisition is deferred to a LaunchedEffect after the first
    // frame (Canvas jar shows meanwhile) instead of running inside
    // remember{} during composition. v3.0.1 crashed on launch the first
    // time the real engine started on device; a native crash there must
    // never take the whole app down with it — EngineGuard breadcrumbs
    // each init step and latches safe mode if the process dies mid-init.
    var shared by remember(tier, dark) {
        mutableStateOf<JarSharedResources.Shared?>(JarSharedResources.peek(tier, dark))
    }
    var acquireAttempted by remember(tier, dark) {
        mutableStateOf(JarSharedResources.peek(tier, dark) != null || JarSharedResources.engineFailed)
    }
    LaunchedEffect(tier, dark) {
        if (!acquireAttempted) {
            // Let the first frame (Canvas fallback) draw before touching
            // native code, so the app is visibly alive whatever happens.
            kotlinx.coroutines.delay(350)
            shared = JarSharedResources.acquire(context.applicationContext, tier, dark)
            acquireAttempted = true
        }
    }

    var attachFailure by remember(tier, dark) { mutableStateOf<String?>(null) }

    val currentOnRendererState by rememberUpdatedState(onRendererState)
    LaunchedEffect(Unit) {
        JarRendererDiagnostics.state.collect { state ->
            currentOnRendererState?.invoke(state)
        }
    }

    if (shared == null || attachFailure != null) {
        val reason = attachFailure ?: JarSharedResources.lastFailureReason
        LaunchedEffect(reason, acquireAttempted) {
            if (acquireAttempted || attachFailure != null) {
                JarRendererDiagnostics.update(
                    JarRendererState(
                        kind = JarRendererKind.CANVAS_FALLBACK,
                        failureReason = reason,
                        qualityTier = tier.name
                    )
                )
            }
        }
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
            onBreakFinished = onBreakFinished,
            sealed = sealed,
            darkTheme = dark,
            controller = jarController
        )
        return
    }

    val readyShared = shared ?: return
    key(tier, dark) {
        JarScene(
            shared = readyShared,
            tier = tier,
            darkTheme = dark,
            controller = jarController,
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
            onBreakFinished = onBreakFinished,
            sealed = sealed,
            onAttachFailed = { reason -> attachFailure = reason }
        )
    }
}

/** Process-wide Filament engine + per-(tier, theme) materials, built lazily once. */
internal object JarSharedResources {

    class Shared(
        val engine: Engine,
        val materialLoader: MaterialLoader,
        val materials: JarMaterials
    )

    private var engine: Engine? = null
    private var materialLoader: MaterialLoader? = null
    private val materialsByKey = mutableMapOf<Pair<ResolvedTier, Boolean>, JarMaterials>()

    var engineFailed: Boolean = false
        private set

    /** Last initialisation failure, for diagnostics (never swallowed). */
    var lastFailureReason: String? = null
        private set

    /** Already-built resources for this tier/theme, without initialising. */
    @Synchronized
    fun peek(tier: ResolvedTier, darkTheme: Boolean): Shared? {
        val eng = engine ?: return null
        val loader = materialLoader ?: return null
        val materials = materialsByKey[tier to darkTheme] ?: return null
        return Shared(eng, loader, materials)
    }

    @Synchronized
    fun acquire(context: Context, tier: ResolvedTier, darkTheme: Boolean): Shared? {
        if (engineFailed) return null
        if (EngineGuard.safeMode) {
            // A previous launch died natively during engine init (or the
            // user disabled the engine): never touch Filament again
            // until re-enabled in Settings → Developer.
            engineFailed = true
            lastFailureReason =
                "3D engine safe mode is on (previous crash during engine init). " +
                    "Re-enable in Settings → Developer → 3D engine."
            AppLog.log("Jar3D", "safe mode: skipping Filament init")
            return null
        }
        // Breadcrumb every native step: if the process dies natively,
        // the marker names the step and next launch latches safe mode
        // + writes a crash report (see EngineGuard).
        val firstInit = engine == null
        if (firstInit) EngineGuard.beginInit("Filament.init")
        return try {
            val eng = engine ?: run {
                // Native library init order (verified against the 1.68.2
                // bytecode): Utils.init() = Filament.init() (loads
                // filament-jni) + loadLibrary("filament-utils-jni").
                // SceneView's MaterialLoader creates a gltfio
                // UbershaderProvider whose JNI lives in gltfio-jni
                // (DT_NEEDED: libfilament-jni.so), so it is loaded
                // explicitly after filament-jni is present.
                EngineGuard.step("Utils.init (filament-jni + filament-utils-jni)")
                Utils.init()
                EngineGuard.step("loadLibrary gltfio-jni")
                System.loadLibrary("gltfio-jni")
                // Explicit OpenGL ES backend (v3.0.4): removes any
                // doubt about DEFAULT backend selection on Mali —
                // Filament's Vulkan path on Mali-G615 is far less
                // exercised than GLES, and the jar needs nothing
                // Vulkan-only. All engine calls stay on the main
                // thread (LaunchedEffect acquire, SceneView renders
                // via Choreographer on main), as Filament requires.
                EngineGuard.step("Engine.create (OPENGL)")
                Engine.create(Engine.Backend.OPENGL).also {
                    engine = it
                    AppLog.log("Jar3D", "engine backend=${it.backend}")
                }
            }
            if (materialLoader == null) EngineGuard.step("MaterialLoader (UbershaderProvider)")
            val loader = materialLoader ?: MaterialLoader(eng, context).also { materialLoader = it }
            if (!materialsByKey.containsKey(tier to darkTheme)) {
                EngineGuard.step("buildJarMaterials tier=$tier dark=$darkTheme")
            }
            val materials = materialsByKey.getOrPut(tier to darkTheme) {
                try {
                    buildJarMaterials(eng, loader, tier, darkTheme)
                } catch (t: Throwable) {
                    // Materials for this tier/theme failed but the engine is
                    // alive: step down to LITE materials instead of Canvas.
                    Log.w(JAR_LOG_TAG, "Material build failed for $tier dark=$darkTheme; retrying LITE", t)
                    lastFailureReason = "Material build failed (${t.javaClass.simpleName}: ${t.message}); using LITE materials"
                    buildJarMaterials(eng, loader, ResolvedTier.LITE, darkTheme)
                }
            }
            AppLog.log("Jar3D", "acquire ok tier=$tier dark=$darkTheme (awaiting first frame)")
            Shared(eng, loader, materials)
        } catch (t: Throwable) {
            // Engine-level failure (native lib / GPU context): Canvas
            // fallback, with the reason logged and published. v2 set a
            // silent `failed` flag here — that is how a flat 2D jar could
            // ship with no trace of why.
            engineFailed = true
            lastFailureReason = "Filament init failed (${t.javaClass.simpleName}: ${t.message})"
            Log.e(JAR_LOG_TAG, lastFailureReason, t)
            AppLog.log("Jar3D", "init failed, Canvas fallback", t)
            // Java-level failure was handled — not a native crash, so
            // clear the breadcrumb instead of latching safe mode.
            EngineGuard.initComplete()
            null
        }
    }
}

@Composable
private fun JarScene(
    shared: JarSharedResources.Shared,
    tier: ResolvedTier,
    darkTheme: Boolean,
    controller: JarController,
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
    onBreakFinished: () -> Unit,
    sealed: Boolean,
    onAttachFailed: (String) -> Unit
) {
    val engine = shared.engine
    // SceneView's default view disables shadowing; the jar needs shadow maps
    // (except LITE). Screen-space refraction stays off since v3.0.3:
    // glass is a precompiled transparent material, not a refraction shader.
    // v3 adds FXAA, dynamic resolution (adaptive render scale) and neutral
    // colour grading (ACES, slight contrast, slight desaturation so no
    // residual warmth can creep back in).
    val filamentView = rememberView(engine) {
        SceneView.createView(engine).apply {
            setShadowingEnabled(tier != ResolvedTier.LITE)
            setScreenSpaceRefractionEnabled(tier.refraction)
            setAntiAliasing(View.AntiAliasing.FXAA)
            if (tier != ResolvedTier.LITE) {
                setDynamicResolutionOptions(
                    View.DynamicResolutionOptions().apply {
                        enabled = true
                        homogeneousScaling = true
                        minScale = 0.6f
                        maxScale = 1.0f
                        sharpness = 0.9f
                    }
                )
            }
            setColorGrading(
                ColorGrading.Builder()
                    .toneMapping(ColorGrading.ToneMapping.ACES)
                    .contrast(1.05f)
                    .saturation(0.92f)
                    .build(engine)
            )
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
        position = Position(0f, 1.35f, 2.55f)
    }
    val keyLightNode = rememberMainLightNode(engine) {
        intensity = 58000f
    }
    val childNodes = rememberNodes()
    var firstFrameRendered by remember { mutableStateOf(false) }

    val currentOnSlipSelected by rememberUpdatedState(onSlipSelected)
    val currentOnBreakFinished by rememberUpdatedState(onBreakFinished)
    val currentFeedback by rememberUpdatedState(feedback)
    val currentOnAttachFailed by rememberUpdatedState(onAttachFailed)

    SideEffect {
        controller.bind(
            gravity = gravity,
            feedback = currentFeedback,
            reducedMotion = reducedMotion,
            onSlipSelected = { id -> currentOnSlipSelected(id) },
            onBreakFinished = { currentOnBreakFinished() },
            sealed = sealed
        )
        controller.setFilamentView(filamentView)
    }

    // Pause simulation when the app/screen is not active.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(controller, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> controller.setPaused(true)
                Lifecycle.Event.ON_RESUME -> controller.setPaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(controller, shared) {
        try {
            EngineGuard.step("controller.attach (scene construction)")
            controller.attach(
                engine = engine,
                materials = shared.materials,
                tier = tier,
                filamentScene = filamentScene,
                cameraNode = cameraNode,
                keyLightNode = keyLightNode,
                childNodes = childNodes
            )
        } catch (t: Throwable) {
            // Scene construction failed (geometry/light/node creation):
            // degrade to the Canvas jar instead of crashing or showing a
            // dead surface, and say why.
            val reason = "Jar scene attach failed (${t.javaClass.simpleName}: ${t.message})"
            Log.e(JAR_LOG_TAG, reason, t)
            currentOnAttachFailed(reason)
        }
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
            // Our own neutral IBL/skybox, so SceneView never loads its
            // default environment or fights the controller for lighting.
            environment = environment,
            mainLightNode = keyLightNode,
            cameraNode = cameraNode,
            childNodes = childNodes,
            cameraManipulator = null,
            onFrame = { frameTimeNanos ->
                if (!firstFrameRendered) {
                    firstFrameRendered = true
                    // Engine + scene + first render all survived: the
                    // native-crash breadcrumb can be cleared.
                    EngineGuard.initComplete()
                }
                controller.onFrame(frameTimeNanos)
            }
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
