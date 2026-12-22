package com.anonamit.emptyjar.jar3d

import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.jar3d.math.Quat
import com.anonamit.emptyjar.jar3d.math.clamp
import com.anonamit.emptyjar.jar3d.math.cross
import com.anonamit.emptyjar.jar3d.math.dot
import com.anonamit.emptyjar.jar3d.math.easeInOutCubic
import com.anonamit.emptyjar.jar3d.math.easeOutCubic
import com.anonamit.emptyjar.jar3d.math.integrateAngularVelocity
import com.anonamit.emptyjar.jar3d.math.lerp
import com.anonamit.emptyjar.jar3d.math.length
import com.anonamit.emptyjar.jar3d.math.minus
import com.anonamit.emptyjar.jar3d.math.normalized
import com.anonamit.emptyjar.jar3d.math.plus
import com.anonamit.emptyjar.jar3d.math.times
import com.anonamit.emptyjar.jar3d.math.unaryMinus
import com.anonamit.emptyjar.jar3d.mesh.FilamentGeometry
import com.anonamit.emptyjar.jar3d.mesh.createFilamentGeometry
import com.anonamit.emptyjar.jar3d.mesh.createMeshNode
import com.anonamit.emptyjar.jar3d.mesh.destroyMeshNode
import com.anonamit.emptyjar.jar3d.mesh.groundGeometry
import com.anonamit.emptyjar.jar3d.mesh.jarGeometry
import com.anonamit.emptyjar.jar3d.mesh.jarOuterRadius
import com.anonamit.emptyjar.jar3d.mesh.lidGeometry
import com.anonamit.emptyjar.jar3d.mesh.quadGeometry
import com.anonamit.emptyjar.jar3d.mesh.shardGeometry
import com.anonamit.emptyjar.jar3d.mesh.slipGeometry
import com.anonamit.emptyjar.jar3d.mesh.updateFilamentGeometry
import com.anonamit.emptyjar.jar3d.physics.JarDims
import com.anonamit.emptyjar.jar3d.physics.PhysicsStepper
import com.anonamit.emptyjar.jar3d.physics.PhysicsWorld
import com.anonamit.emptyjar.jar3d.physics.SlipBody
import com.anonamit.emptyjar.jar3d.render.CRACK_STEPS
import com.anonamit.emptyjar.jar3d.render.JarMaterials
import com.anonamit.emptyjar.jar3d.render.ResolvedTier
import android.util.Log
import com.anonamit.emptyjar.jar3d.render.JAR_LOG_TAG
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.LightManager
import com.google.android.filament.Scene as FilamentScene
import dev.romainguy.kotlin.math.Quaternion
import io.github.sceneview.math.Position
import io.github.sceneview.math.Scale
import io.github.sceneview.node.CameraNode
import io.github.sceneview.node.LightNode
import io.github.sceneview.node.Node
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

/**
 * Owns all mutable jar-scene state and advances it once per rendered frame:
 * camera orbit, lid spring, slip physics, extraction animation, the break
 * ceremony, dust motes and light shimmer. Node transforms are written here;
 * Compose only wires inputs (gestures, flows) into the controller.
 *
 * v3 public API (UI workstreams code against this; see BUILD-NOTES.md):
 * - Add ritual: [playAddRitual] (lid opens, camera focuses, slip spawns
 *   above the rim, tumbles in, settles; [JarFeedbackSink.onSlipDrop] /
 *   [JarFeedbackSink.onSlipSettled] fire at the beats).
 * - Lid: [openLid], [closeLid], [toggleLid], [isLidOpen].
 * - Slips: [extractSlip], [shakeJar], [slipCount]. Sealed jars never
 *   extract: taps fire [JarFeedbackSink.onSealedSlipTap] instead and
 *   `onSlipSelected` is not called.
 * - Break ceremony: [breakJar] (alias of [startBreak]), [resetJar],
 *   [isBroken]; cinematic camera move is built in.
 * - Camera: [focusCamera]; orbit/pinch gestures never change gravity
 *   (gravity comes only from the sensor flow passed to [bind]).
 * - Lifecycle/perf: [setPaused]; renderer state via [JarRendererDiagnostics].
 *
 * The same API works when the Canvas fallback is showing: the fallback
 * registers [JarFallbackActions] and calls delegate to it.
 *
 * All methods run on the main thread (Filament requirement).
 */

/** Actions the Canvas fallback implements so [JarController] API still works. */
internal interface JarFallbackActions {
    fun openLid()
    fun closeLid()
    fun toggleLid()
    fun playAddRitual(noteId: Long)
    fun extractSlip(noteId: Long)
    fun shakeJar(strength: Float)
    fun breakJar()
    fun resetJar()
}
class JarController {

    // --- Bound inputs (updated from Compose via bind) -----------------------
    private var gravityFlow: StateFlow<Float3>? = null
    private var feedback: JarFeedbackSink = NoOpJarFeedbackSink
    private var onSlipSelected: (Long) -> Unit = {}
    private var onBreakFinished: () -> Unit = {}
    private var reducedMotion: Boolean = false

    /** When true, slips stay shut: no extraction, no text reveal, ever. */
    private var sealed: Boolean = false

    fun bind(
        gravity: StateFlow<Float3>,
        feedback: JarFeedbackSink,
        reducedMotion: Boolean,
        onSlipSelected: (Long) -> Unit,
        onBreakFinished: () -> Unit,
        sealed: Boolean = false
    ) {
        gravityFlow = gravity
        this.feedback = feedback
        this.reducedMotion = reducedMotion
        this.onSlipSelected = onSlipSelected
        this.onBreakFinished = onBreakFinished
        this.sealed = sealed
    }

    // --- Scene resources -----------------------------------------------------
    private var engine: Engine? = null
    private var materials: JarMaterials? = null
    private var tier: ResolvedTier = ResolvedTier.BALANCED
    private var filamentScene: FilamentScene? = null
    private var cameraNode: CameraNode? = null
    private var childNodes: MutableList<Node>? = null

    private var jarGeo: FilamentGeometry? = null
    private var lidGeo: FilamentGeometry? = null
    private var groundGeo: FilamentGeometry? = null
    private var slipGeometries: List<FilamentGeometry> = emptyList()
    private var moteGeometry: FilamentGeometry? = null
    private var shardGeometries: List<FilamentGeometry> = emptyList()
    private var extractionGeometry: FilamentGeometry? = null

    private var jarNode: Node? = null
    private var crackNode: Node? = null
    private var lidNode: Node? = null
    private var groundNode: Node? = null
    private val slipNodes: MutableMap<Long, Node> = mutableMapOf()
    private val shardNodes: MutableList<Node> = mutableListOf()
    private val moteNodes: MutableList<Node> = mutableListOf()
    private var fillLightNode: Node? = null
    private var rimLightNode: Node? = null
    private var keyLightEntity: Int = 0

    // --- Simulation ----------------------------------------------------------
    private val world = PhysicsWorld()
    private val stepper = PhysicsStepper(world)
    private var notesInitialised: Boolean = false
    private var lastFrameNanos: Long = 0L
    private var lastGravity: Float3 = Float3.EARTH_GRAVITY
    private var elapsedSeconds: Float = 0f
    private var lastCollisionFeedbackAt: Float = -1f

    // --- Camera --------------------------------------------------------------
    private var azimuth: Float = REST_AZIMUTH
    private var polar: Float = REST_POLAR
    private var distance: Float = REST_DISTANCE
    private var azimuthVel: Float = 0f
    private var polarVel: Float = 0f
    private var distanceVel: Float = 0f
    private var orbiting: Boolean = false
    private var lastOrbitAtNanos: Long = 0L
    private var viewportWidth: Int = 1
    private var viewportHeight: Int = 1
    private var cameraPosition: Float3 = Float3(0f, 1.4f, 2.9f)
    private var cameraForward: Float3 = Float3(0f, -0.3f, -1f).normalized()
    private var cameraRight: Float3 = Float3(1f, 0f, 0f)
    private var cameraUp: Float3 = Float3.UP

    // --- Lid -----------------------------------------------------------------
    private var lidOpenAmount: Float = 0f
    private var lidVelocity: Float = 0f
    private var lidTargetOpen: Boolean = false
    private var lidAutoCloseAt: Float = -1f
    private var lidFlying: Boolean = false
    private var lidPosition: Float3 = Float3.ZERO
    private var lidOrientation: Quat = Quat.IDENTITY
    private var lidFlyVelocity: Float3 = Float3.ZERO
    private var lidFlyAngular: Float3 = Float3.ZERO
    private var lidSettled: Boolean = false

    // --- Extraction ----------------------------------------------------------
    private enum class ExtractionPhase { NONE, OUT, HOLD, RETURN }

    private var extractionPhase: ExtractionPhase = ExtractionPhase.NONE
    private var extractionBody: SlipBody? = null
    private var extractionT: Float = 0f
    private var extractionFromPos: Float3 = Float3.ZERO
    private var extractionFromQuat: Quat = Quat.IDENTITY
    private var extractionHoldUntil: Float = 0f
    private var extractionNotified: Boolean = false

    // --- Break ceremony --------------------------------------------------------
    private enum class BreakPhase { IDLE, CRACKING, SHATTERED, DONE }

    private var breakPhase: BreakPhase = BreakPhase.IDLE
    private var breakT: Float = 0f
    private var breakNotified: Boolean = false
    private var crackStepShown: Int = -1

    private class ShardState(
        val node: Node,
        var position: Float3,
        var velocity: Float3,
        var orientation: Quat,
        var angularVelocity: Float3,
        var age: Float = 0f,
        var settled: Boolean = false,
        val baseScale: Float = 1f
    )

    private val shards: MutableList<ShardState> = mutableListOf()

    private class MoteState(
        val node: Node,
        var position: Float3,
        val phase: Float,
        val driftSpeed: Float
    )

    private val motes: MutableList<MoteState> = mutableListOf()
    private val random = Random(987654)

    // --- Queued one-shot inputs ------------------------------------------------
    private var shakeQueued: Boolean = false

    // --- v3: pause, camera tween, add-ritual tracking, adaptive quality ------
    private var paused: Boolean = false
    private var fallbackActions: JarFallbackActions? = null

    private class CameraTween(
        val fromAzimuth: Float,
        val fromPolar: Float,
        val fromDistance: Float,
        val toAzimuth: Float,
        val toPolar: Float,
        val toDistance: Float,
        val durationSeconds: Float,
        var t: Float = 0f
    )

    private var cameraTween: CameraTween? = null
    private var pendingDropNoteId: Long? = null
    private var pendingDropAt: Float = -1f
    private var droppingNoteId: Long? = null
    private var queuedRitualNoteId: Long? = null
    private var frameTimeEmaMs: Float = 16f
    private var slowFrameStreak: Int = 0
    private var adaptiveStepDownDone: Boolean = false
    private var filamentView: com.google.android.filament.View? = null

    /** True while the lid is open (or opening). */
    val isLidOpen: Boolean get() = lidTargetOpen && !lidFlying

    /** True after the break ceremony has shattered the jar. */
    val isBroken: Boolean
        get() = breakPhase == BreakPhase.SHATTERED || breakPhase == BreakPhase.DONE

    /** Number of slips currently simulated in the jar. */
    val slipCount: Int get() = world.bodies.size

    /** Pauses physics/animation (e.g. lifecycle ON_PAUSE). Rendering continues. */
    fun setPaused(value: Boolean) {
        paused = value
        if (!value) lastFrameNanos = 0L
    }

    internal fun registerFallbackActions(actions: JarFallbackActions?) {
        fallbackActions = actions
        val queued = queuedRitualNoteId
        if (actions != null && queued != null) {
            queuedRitualNoteId = null
            actions.playAddRitual(queued)
        }
    }

    internal fun setFilamentView(view: com.google.android.filament.View?) {
        filamentView = view
    }

    // =========================================================================
    // Lifecycle
    // =========================================================================

    fun attach(
        engine: Engine,
        materials: JarMaterials,
        tier: ResolvedTier,
        filamentScene: FilamentScene,
        cameraNode: CameraNode,
        keyLightNode: LightNode,
        childNodes: MutableList<Node>
    ) {
        this.engine = engine
        this.materials = materials
        this.tier = tier
        this.filamentScene = filamentScene
        this.cameraNode = cameraNode
        this.childNodes = childNodes
        keyLightEntity = keyLightNode.entity

        jarGeo = createFilamentGeometry(engine, jarGeometry(tier.latheSegments))
        lidGeo = createFilamentGeometry(engine, lidGeometry(tier.latheSegments))
        groundGeo = createFilamentGeometry(engine, groundGeometry(GROUND_RADIUS))
        slipGeometries = listOf(
            createFilamentGeometry(engine, slipGeometry(curl = 0.7f, twist = 0.4f)),
            createFilamentGeometry(engine, slipGeometry(curl = 1.0f, twist = -0.6f)),
            createFilamentGeometry(engine, slipGeometry(curl = 1.3f, twist = 0.9f)),
            createFilamentGeometry(engine, slipGeometry(curl = 0.5f, twist = -0.2f))
        )
        extractionGeometry = createFilamentGeometry(engine, slipGeometry(curl = 1f, twist = 0f))
        moteGeometry = createFilamentGeometry(engine, quadGeometry(0.035f))
        shardGeometries = listOf(
            createFilamentGeometry(engine, shardGeometry(0.16f, 0.02f)),
            createFilamentGeometry(engine, shardGeometry(0.22f, 0.03f)),
            createFilamentGeometry(engine, shardGeometry(0.12f, 0.015f)),
            createFilamentGeometry(engine, shardGeometry(0.19f, 0.045f)),
            createFilamentGeometry(engine, shardGeometry(0.10f, 0.01f))
        )

        jarNode = createMeshNode(engine, jarGeo!!, materials.glassInstance, castShadows = false, receiveShadows = false)
        // Crack overlay (v3.0.3): same jar geometry a hair larger, with
        // the transparent crack texture; replaces the old in-shader
        // crack sampler now that glass is a precompiled material.
        crackNode = createMeshNode(engine, jarGeo!!, materials.crackInstance, castShadows = false, receiveShadows = false)
        crackNode?.let { syncNodeTransform(it, Float3(0f, 0f, 0f), Quat.IDENTITY, CRACK_OVERLAY_SCALE) }
        lidNode = createMeshNode(engine, lidGeo!!, materials.lidInstance, castShadows = tier != ResolvedTier.LITE, receiveShadows = true)
        groundNode = createMeshNode(engine, groundGeo!!, materials.groundInstance, castShadows = false, receiveShadows = true)
        childNodes.add(groundNode!!)
        childNodes.add(jarNode!!)
        childNodes.add(crackNode!!)
        childNodes.add(lidNode!!)

        configureLights(engine, keyLightNode)
        createMotes(engine, materials)
        for (body in world.bodies) createSlipNode(body)
        updateLidTransform()
        queuedRitualNoteId?.let { queued ->
            queuedRitualNoteId = null
            playAddRitual(queued)
        }
        JarRendererDiagnostics.update(
            JarRendererState(
                // v3.0.3: glass is SceneView's precompiled transparent
                // PBR material (no custom shader, no refraction).
                kind = JarRendererKind.FILAMENT,
                failureReason = listOfNotNull(
                    materials.glassFailureReason,
                    JarSharedResources.lastFailureReason
                ).joinToString("; ").ifBlank { null },
                qualityTier = tier.name,
                glassShaderActive = false,
                refractionActive = false
            )
        )
    }

    fun detach() {
        val eng = engine ?: return
        // Materials are shared across screens; never leave cracks behind.
        materials?.setCrackStep(-1)
        val nodes = childNodes
        for ((_, node) in slipNodes) {
            nodes?.remove(node)
            destroyMeshNode(eng, node)
        }
        slipNodes.clear()
        for (shard in shards) {
            nodes?.remove(shard.node)
            destroyMeshNode(eng, shard.node)
        }
        shards.clear()
        shardNodes.clear()
        for (mote in motes) {
            nodes?.remove(mote.node)
            destroyMeshNode(eng, mote.node)
        }
        motes.clear()
        moteNodes.clear()
        listOfNotNull(jarNode, crackNode, lidNode, groundNode).forEach { node ->
            nodes?.remove(node)
            destroyMeshNode(eng, node)
        }
        jarNode = null
        crackNode = null
        lidNode = null
        groundNode = null
        listOfNotNull(fillLightNode, rimLightNode).forEach { node ->
            nodes?.remove(node)
            eng.lightManager.destroy(node.entity)
            com.google.android.filament.EntityManager.get().destroy(node.entity)
        }
        fillLightNode = null
        rimLightNode = null
        jarGeo?.destroy(eng)
        lidGeo?.destroy(eng)
        groundGeo?.destroy(eng)
        slipGeometries.forEach { it.destroy(eng) }
        extractionGeometry?.destroy(eng)
        moteGeometry?.destroy(eng)
        shardGeometries.forEach { it.destroy(eng) }
        jarGeo = null
        lidGeo = null
        groundGeo = null
        slipGeometries = emptyList()
        extractionGeometry = null
        moteGeometry = null
        shardGeometries = emptyList()
        engine = null
        filamentView = null
        materials = null
        filamentScene = null
        cameraNode = null
        childNodes = null
    }

    private fun configureLights(engine: Engine, keyLightNode: LightNode) {
        val lightManager = engine.lightManager

        // Key light: neutral-white directional with shadows (except LITE).
        // v2's warm key (1.0, 0.94, 0.84) + amber rim (1.0, 0.88, 0.70)
        // were core ingredients of the brown cast; v3 studio light is
        // white/ice only.
        // Filament 1.68's Java LightManager has no setShadowOptions(); shadow
        // options are build-time only, so rebuild SceneView's default light
        // component on the same entity with our shadow map size.
        lightManager.destroy(keyLightNode.entity)
        val keyBuilder = LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 1.0f, 1.0f)
            .intensity(KEY_INTENSITY)
            .direction(-0.50f, -0.80f, -0.30f)
        if (tier == ResolvedTier.LITE) {
            keyBuilder.castShadows(false)
        } else {
            keyBuilder.castShadows(true)
            keyBuilder.shadowOptions(
                LightManager.ShadowOptions().apply { mapSize = tier.shadowMapSize }
            )
        }
        keyBuilder.build(engine, keyLightNode.entity)

        // Fill light: soft frontal, no shadows. Built with Filament's
        // LightManager directly on plain nodes (version-proof).
        val fill = Node(engine)
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.90f, 0.94f, 1.0f)
            .intensity(FILL_INTENSITY)
            .direction(0.35f, -0.25f, -0.9f)
            .castShadows(false)
            .build(engine, fill.entity)
        fillLightNode = fill
        childNodes?.add(fill)

        // Rim light: from behind-top to edge the glass.
        val rim = Node(engine)
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.94f, 0.97f, 1.0f)
            .intensity(RIM_INTENSITY)
            .direction(0.15f, -0.55f, 0.85f)
            .castShadows(false)
            .build(engine, rim.entity)
        rimLightNode = rim
        childNodes?.add(rim)
    }

    private fun createMotes(engine: Engine, materials: JarMaterials) {
        if (tier.moteCount == 0 || reducedMotion) return
        val geometry = moteGeometry ?: return
        repeat(tier.moteCount) {
            val node = createMeshNode(engine, geometry, materials.moteInstance, castShadows = false, receiveShadows = false)
            val angle = random.nextFloat() * 6.28318f
            val radius = 0.25f + random.nextFloat() * 0.85f
            val mote = MoteState(
                node = node,
                position = Float3(cos(angle) * radius, 0.15f + random.nextFloat() * 1.5f, sin(angle) * radius),
                phase = random.nextFloat() * 6.28318f,
                driftSpeed = 0.015f + random.nextFloat() * 0.03f
            )
            motes.add(mote)
            moteNodes.add(node)
            childNodes?.add(node)
        }
    }

    private fun createSlipNode(body: SlipBody) {
        val eng = engine ?: return
        val mats = materials ?: return
        if (slipNodes.containsKey(body.noteId)) return
        val geometry = slipGeometries.getOrNull(body.variant % slipGeometries.size) ?: return
        val node = createMeshNode(
            eng,
            geometry,
            mats.paperInstances[body.variant % mats.paperInstances.size],
            castShadows = tier != ResolvedTier.LITE,
            receiveShadows = true
        )
        slipNodes[body.noteId] = node
        childNodes?.add(node)
        syncNodeTransform(node, body.position, body.orientation, 1f)
    }

    private fun destroySlipNode(noteId: Long) {
        val eng = engine ?: return
        val node = slipNodes.remove(noteId) ?: return
        childNodes?.remove(node)
        destroyMeshNode(eng, node)
    }

    // =========================================================================
    // Notes sync
    // =========================================================================

    fun syncNotes(notes: List<Note>) {
        // Notes arrive newest-first (DAO orders by createdAt DESC), so the
        // cap keeps the newest slips and a just-added slip is never culled
        // by the sync that follows its own drop-in.
        val capped = notes.take(tier.slipCap)
        val wantedIds = capped.map { it.id }.toSet()
        val existingIds = world.bodies.map { it.noteId }.toSet()

        // A new note arriving after a break starts a fresh jar.
        if (breakPhase == BreakPhase.DONE && (wantedIds - existingIds).isNotEmpty()) {
            resetJar()
        }

        for (id in existingIds - wantedIds) {
            if (extractionBody?.noteId == id) cancelExtraction()
            world.removeBody(id)
            destroySlipNode(id)
        }

        val firstSync = !notesInitialised
        capped.forEachIndexed { index, note ->
            if (note.id !in existingIds) {
                val body = SlipBody(note.id)
                world.addBody(body)
                if (firstSync) {
                    world.placeInPile(body, index)
                } else {
                    // A genuinely new slip: add ritual (lid, focus, drop).
                    openLid(autoClose = true)
                    focusCamera()
                    world.spawnFalling(body)
                    droppingNoteId = body.noteId
                    feedback.onSlipDrop()
                }
                createSlipNode(body)
            }
        }
        notesInitialised = true
    }

    // =========================================================================
    // External signals
    // =========================================================================

    fun queueShake() {
        shakeQueued = true
    }

    fun openLidSignal() {
        if (engine == null) {
            fallbackActions?.openLid()
            return
        }
        if (breakPhase == BreakPhase.DONE) resetJar()
        openLid(autoClose = true)
    }

    fun newSlipSignal(noteId: Long) {
        playAddRitual(noteId)
    }

    /**
     * The signature add ritual: lid springs open, camera glides in toward
     * the jar, then the slip spawns above the rim, tumbles through the
     * mouth and settles into the pile ([JarFeedbackSink.onSlipDrop] at
     * release, [JarFeedbackSink.onSlipSettled] when it comes to rest, lid
     * auto-closes after). Safe to call before the note syncs — the body is
     * created here and [syncNotes] will adopt it.
     */
    fun playAddRitual(noteId: Long) {
        if (engine == null) {
            val actions = fallbackActions
            if (actions != null) {
                actions.playAddRitual(noteId)
            } else {
                // Called before the jar composed: run it on attach/register.
                queuedRitualNoteId = noteId
            }
            return
        }
        if (breakPhase == BreakPhase.DONE) resetJar()
        if (breakPhase == BreakPhase.CRACKING || breakPhase == BreakPhase.SHATTERED) return
        openLid(autoClose = true)
        focusCamera()
        // Brief beat with the lid opening before the slip appears.
        pendingDropNoteId = noteId
        pendingDropAt = elapsedSeconds + if (reducedMotion) 0.05f else 0.38f
    }

    private fun releasePendingDrop() {
        val noteId = pendingDropNoteId ?: return
        pendingDropNoteId = null
        pendingDropAt = -1f
        val existing = world.bodyById(noteId)
        if (existing != null) {
            if (!existing.extracting) world.spawnFalling(existing)
        } else {
            val body = SlipBody(noteId)
            world.addBody(body)
            world.spawnFalling(body)
            createSlipNode(body)
        }
        droppingNoteId = noteId
        feedback.onSlipDrop()
    }

    /** Opens the lid with its spring (stays open until [closeLid]). */
    fun openLid() {
        if (engine == null) fallbackActions?.openLid() else openLid(autoClose = false)
    }

    /** Closes the lid with its spring. */
    fun closeLid() {
        if (engine == null) fallbackActions?.closeLid() else closeLidInternal()
    }

    /** Toggles the lid (same as tapping it). */
    fun toggleLid() {
        if (engine == null) fallbackActions?.toggleLid() else toggleLidInternal()
    }

    /** Extracts and unfolds a slip by note id. No-op (locked cue) when sealed. */
    fun extractSlip(noteId: Long) {
        if (engine == null) {
            fallbackActions?.extractSlip(noteId)
            return
        }
        if (sealed) {
            feedback.onSealedSlipTap()
            return
        }
        world.bodyById(noteId)?.let { startExtraction(it) }
    }

    /** Stirs the pile (same as a device shake). */
    fun shakeJar(strength: Float = 1f) {
        if (engine == null) {
            fallbackActions?.shakeJar(strength)
            return
        }
        if (breakPhase == BreakPhase.IDLE || breakPhase == BreakPhase.DONE) {
            world.shake(if (reducedMotion) strength * 0.45f else strength)
            feedback.onShake()
        }
    }

    /**
     * Glides the camera toward a three-quarter view of the jar (used by the
     * add ritual and break ceremony; UI may call it for a "focus" moment).
     * Camera moves never affect gravity — gravity is sensor-only.
     */
    fun focusCamera(
        azimuth: Float? = null,
        polar: Float = REST_POLAR,
        distance: Float = FOCUS_DISTANCE,
        durationSeconds: Float = 0.9f
    ) {
        if (reducedMotion) {
            this.polar = polar.clamp(MIN_POLAR, MAX_POLAR)
            this.distance = distance.clamp(MIN_DISTANCE, MAX_DISTANCE)
            if (azimuth != null) this.azimuth = azimuth
            cameraTween = null
            return
        }
        cameraTween = CameraTween(
            fromAzimuth = this.azimuth,
            fromPolar = this.polar,
            fromDistance = this.distance,
            toAzimuth = azimuth ?: this.azimuth,
            toPolar = polar.clamp(MIN_POLAR, MAX_POLAR),
            toDistance = distance.clamp(MIN_DISTANCE, MAX_DISTANCE),
            durationSeconds = durationSeconds.coerceAtLeast(0.05f)
        )
        azimuthVel = 0f
        polarVel = 0f
        distanceVel = 0f
    }

    /** Break ceremony entry point for BreakJarScreen (alias of [startBreak]). */
    fun breakJar() {
        startBreak()
    }

    fun startBreak() {
        if (engine == null) {
            fallbackActions?.breakJar()
            return
        }
        if (breakPhase != BreakPhase.IDLE) return
        cancelExtraction()
        breakPhase = BreakPhase.CRACKING
        breakT = 0f
        breakNotified = false
        crackStepShown = -1
        // Cinematic move: glide closer and slightly lower while cracks spread.
        focusCamera(polar = 1.12f, distance = 2.15f, durationSeconds = 1.4f)
        feedback.onSlipCollision(0.85f)
    }

    // =========================================================================
    // Gestures
    // =========================================================================

    fun setViewportSize(width: Int, height: Int) {
        if (width > 0) viewportWidth = width
        if (height > 0) viewportHeight = height
    }

    fun onOrbitStart() {
        orbiting = true
        cameraTween = null
        azimuthVel = 0f
        polarVel = 0f
        distanceVel = 0f
        lastOrbitAtNanos = 0L
    }

    fun onOrbitEnd() {
        orbiting = false
        if (reducedMotion) {
            azimuthVel = 0f
            polarVel = 0f
            distanceVel = 0f
        }
    }

    fun onOrbit(panX: Float, panY: Float, zoom: Float) {
        val now = System.nanoTime()
        val dt = if (lastOrbitAtNanos == 0L) 0.016f else ((now - lastOrbitAtNanos) / 1e9f).clamp(0.004f, 0.05f)
        lastOrbitAtNanos = now
        val dAzimuth = -panX * 0.0052f
        val dPolar = -panY * 0.0042f
        azimuth += dAzimuth
        polar = (polar + dPolar).clamp(MIN_POLAR, MAX_POLAR)
        if (zoom > 0f && zoom != 1f) {
            val newDistance = (distance / zoom).clamp(MIN_DISTANCE, MAX_DISTANCE)
            distanceVel = (newDistance - distance) / dt
            distance = newDistance
        }
        azimuthVel = dAzimuth / dt
        polarVel = dPolar / dt
    }

    fun onTap(x: Float, y: Float) {
        if (breakPhase == BreakPhase.CRACKING || breakPhase == BreakPhase.SHATTERED) return
        if (hitLid(x, y)) {
            toggleLidInternal()
            return
        }
        val body = pickSlip(x, y)
        if (body != null) {
            startExtraction(body)
        } else {
            // onFrame fires onShake when the queued shake runs.
            shakeQueued = true
        }
    }

    fun onLongPress(x: Float, y: Float) {
        if (breakPhase == BreakPhase.CRACKING || breakPhase == BreakPhase.SHATTERED) return
        if (hitLid(x, y)) {
            toggleLidInternal()
            return
        }
        pickSlip(x, y)?.let { startExtraction(it) }
    }

    fun onDoubleTap() {
        azimuth = REST_AZIMUTH
        polar = REST_POLAR
        distance = REST_DISTANCE
        azimuthVel = 0f
        polarVel = 0f
        distanceVel = 0f
    }

    // =========================================================================
    // Picking (screen-space nearest slip within threshold)
    // =========================================================================

    private fun project(point: Float3): Float3? {
        val rel = point - cameraPosition
        val zv = rel.dot(cameraForward)
        if (zv <= 0.05f) return null
        val xv = rel.dot(cameraRight)
        val yv = rel.dot(cameraUp)
        val tanV = tan(FOV_RADIANS * 0.5f)
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        val ndcX = xv / (zv * tanV * aspect)
        val ndcY = yv / (zv * tanV)
        return Float3(
            (ndcX * 0.5f + 0.5f) * viewportWidth,
            (0.5f - ndcY * 0.5f) * viewportHeight,
            zv
        )
    }

    private fun pickSlip(x: Float, y: Float): SlipBody? {
        val threshold = minOf(viewportWidth, viewportHeight) * 0.11f
        var best: SlipBody? = null
        var bestScore = Float.MAX_VALUE
        for (body in world.bodies) {
            if (body.extracting) continue
            val projected = project(body.position) ?: continue
            val dx = projected.x - x
            val dy = projected.y - y
            val distSq = dx * dx + dy * dy
            if (distSq > threshold * threshold) continue
            // Prefer the nearest on screen, biased toward slips closer to camera.
            val score = distSq + projected.z * projected.z * 40f
            if (score < bestScore) {
                bestScore = score
                best = body
            }
        }
        return best
    }

    private fun hitLid(x: Float, y: Float): Boolean {
        if (breakPhase == BreakPhase.DONE) return false
        val centre = if (lidFlying) lidPosition else lidCentreWorld()
        val projected = project(centre) ?: return false
        val threshold = minOf(viewportWidth, viewportHeight) * 0.13f
        val dx = projected.x - x
        val dy = projected.y - y
        return dx * dx + dy * dy <= threshold * threshold
    }

    private fun lidCentreWorld(): Float3 {
        val hinge = Float3(0f, JarDims.RIM_Y + 0.005f, -JarDims.OUTER_NECK_R - 0.01f)
        val angle = lidOpenAmount * LID_OPEN_ANGLE
        val offset = Float3(0f, LID_CENTRE_Y, JarDims.OUTER_NECK_R + 0.01f)
        val rotated = Quat.fromAxisAngle(Float3(1f, 0f, 0f), -angle).rotate(offset)
        return hinge + rotated
    }

    // =========================================================================
    // Lid
    // =========================================================================

    private fun toggleLidInternal() {
        if (lidFlying) return
        if (lidTargetOpen) closeLidInternal() else openLid(autoClose = false)
    }

    private fun openLid(autoClose: Boolean) {
        if (lidFlying) return
        if (!lidTargetOpen) {
            lidTargetOpen = true
            feedback.onLidToggle(true)
        }
        lidAutoCloseAt = if (autoClose) elapsedSeconds + 2.4f else -1f
    }

    private fun closeLidInternal() {
        if (lidFlying) return
        if (lidTargetOpen) {
            lidTargetOpen = false
            feedback.onLidToggle(false)
        }
        lidAutoCloseAt = -1f
    }

    private fun updateLid(dt: Float) {
        if (lidFlying) {
            updateFlyingLid(dt)
            return
        }
        if (lidAutoCloseAt > 0f && elapsedSeconds >= lidAutoCloseAt) {
            closeLidInternal()
        }
        val target = if (lidTargetOpen) 1f else 0f
        if (reducedMotion) {
            lidOpenAmount = target
            lidVelocity = 0f
        } else {
            // Slightly under-damped spring for a lively hinge settle.
            val stiffness = 95f
            val damping = 13f
            val accel = (target - lidOpenAmount) * stiffness - lidVelocity * damping
            lidVelocity += accel * dt
            lidOpenAmount = (lidOpenAmount + lidVelocity * dt).clamp(-0.04f, 1.08f)
        }
        world.lidClosed = lidOpenAmount < 0.35f
        updateLidTransform()
    }

    private fun updateLidTransform() {
        val node = lidNode ?: return
        val centre = lidCentreWorld()
        val angle = lidOpenAmount * LID_OPEN_ANGLE
        val quat = Quat.fromAxisAngle(Float3(1f, 0f, 0f), -angle)
        lidPosition = centre
        lidOrientation = quat
        syncNodeTransform(node, centre, quat, 1f)
    }

    private fun updateFlyingLid(dt: Float) {
        if (lidSettled) return
        lidFlyVelocity = lidFlyVelocity + Float3(0f, -9.8f, 0f) * dt
        lidPosition = lidPosition + lidFlyVelocity * dt
        lidOrientation = lidOrientation.integrateAngularVelocity(lidFlyAngular, dt)
        if (lidPosition.y < 0.05f) {
            lidPosition = Float3(lidPosition.x, 0.05f, lidPosition.z)
            if (lidFlyVelocity.y < 0f) {
                lidFlyVelocity = Float3(lidFlyVelocity.x * 0.6f, -lidFlyVelocity.y * 0.3f, lidFlyVelocity.z * 0.6f)
                lidFlyAngular = lidFlyAngular * 0.6f
                feedback.onSlipCollision(0.4f)
            }
            if (lidFlyVelocity.length() < 0.25f) {
                lidSettled = true
                lidOrientation = Quat.fromAxisAngle(Float3.UP, lidOrientation.yaw())
            }
        }
        lidNode?.let { syncNodeTransform(it, lidPosition, lidOrientation, 1f) }
    }

    // =========================================================================
    // Extraction
    // =========================================================================

    private fun startExtraction(body: SlipBody) {
        if (sealed) {
            // Sealed slips never reveal text: soft locked cue, gentle stir,
            // and onSlipSelected is never fired.
            feedback.onSealedSlipTap()
            return
        }
        if (extractionPhase != ExtractionPhase.NONE) return
        if (breakPhase == BreakPhase.CRACKING || breakPhase == BreakPhase.SHATTERED) return
        if (breakPhase == BreakPhase.IDLE && !body.escaped) openLid(autoClose = false)
        body.extracting = true
        body.wake()
        extractionBody = body
        extractionPhase = ExtractionPhase.OUT
        extractionT = 0f
        extractionNotified = false
        extractionFromPos = body.position
        extractionFromQuat = body.orientation
        swapSlipGeometry(body, useExtractionGeometry = true)
    }

    private fun cancelExtraction() {
        val body = extractionBody ?: return
        body.extracting = false
        swapSlipGeometry(body, useExtractionGeometry = false)
        val node = slipNodes[body.noteId]
        if (node != null) syncNodeTransform(node, body.position, body.orientation, 1f)
        extractionBody = null
        extractionPhase = ExtractionPhase.NONE
    }

    private fun swapSlipGeometry(body: SlipBody, useExtractionGeometry: Boolean) {
        val eng = engine ?: return
        val node = slipNodes[body.noteId] ?: return
        val geometry = if (useExtractionGeometry) {
            extractionGeometry
        } else {
            slipGeometries.getOrNull(body.variant % slipGeometries.size)
        } ?: return
        eng.renderableManager.setGeometryAt(
            eng.renderableManager.getInstance(node.entity),
            0,
            com.google.android.filament.RenderableManager.PrimitiveType.TRIANGLES,
            geometry.vertexBuffer,
            geometry.indexBuffer
        )
    }

    private fun extractionTarget(): Float3 {
        val target = Float3(0f, CAMERA_TARGET_Y, 0f)
        return target - cameraForward * 1.05f + cameraUp * 0.06f
    }

    private fun faceCameraQuat(): Quat {
        // Slip local +Y (paper normal) faces the camera, width along camera-right.
        val xAxis = cameraRight
        val yAxis = -cameraForward
        val zAxis = xAxis.cross(yAxis).normalized()
        val correctedX = yAxis.cross(zAxis).normalized()
        return Quat.fromBasis(correctedX, yAxis, zAxis)
    }

    private fun updateExtraction(dt: Float) {
        val body = extractionBody ?: return
        val node = slipNodes[body.noteId] ?: return
        val duration = if (reducedMotion) 0.3f else 0.95f
        when (extractionPhase) {
            ExtractionPhase.OUT -> {
                extractionT += dt / duration
                val t = extractionT.clamp(0f, 1f)
                val eased = easeInOutCubic(t)
                val mouth = Float3(0f, JarDims.RIM_Y + 0.28f, 0f)
                val centre = Float3(0f, maxOf(extractionFromPos.y, 0.55f), 0f)
                val pos = if (body.escaped) {
                    extractionFromPos.lerp(extractionTarget(), eased)
                } else if (eased < 0.45f) {
                    extractionFromPos.lerp(centre, easeOutCubic(eased / 0.45f))
                } else if (eased < 0.7f) {
                    centre.lerp(mouth, (eased - 0.45f) / 0.25f)
                } else {
                    mouth.lerp(extractionTarget(), easeOutCubic((eased - 0.7f) / 0.3f))
                }
                val quat = extractionFromQuat.slerp(faceCameraQuat(), eased)
                val scale = 1f + eased * 0.7f
                body.position = pos
                body.orientation = quat
                updateExtractionBend(1f - eased * 0.92f)
                syncNodeTransform(node, pos, quat, scale)
                if (extractionT >= 1f) {
                    extractionPhase = ExtractionPhase.HOLD
                    extractionHoldUntil = elapsedSeconds + (if (reducedMotion) 0.4f else 1.15f)
                    if (!extractionNotified) {
                        extractionNotified = true
                        feedback.onSlipExtracted()
                        onSlipSelected(body.noteId)
                    }
                }
            }
            ExtractionPhase.HOLD -> {
                val bob = if (reducedMotion) 0f else sin(elapsedSeconds * 2.2f) * 0.008f
                val pos = extractionTarget() + Float3(0f, bob, 0f)
                val quat = faceCameraQuat()
                body.position = pos
                body.orientation = quat
                syncNodeTransform(node, pos, quat, 1.7f)
                if (elapsedSeconds >= extractionHoldUntil) {
                    extractionPhase = ExtractionPhase.RETURN
                    extractionT = 0f
                    extractionFromPos = pos
                    extractionFromQuat = quat
                }
            }
            ExtractionPhase.RETURN -> {
                extractionT += dt / (duration * 0.8f)
                val t = extractionT.clamp(0f, 1f)
                val eased = easeInOutCubic(t)
                val mouth = Float3(0f, JarDims.RIM_Y + 0.28f, 0f)
                val pos = extractionFromPos.lerp(mouth, eased)
                val quat = extractionFromQuat.slerp(Quat.IDENTITY, eased * 0.5f)
                body.position = pos
                body.orientation = quat
                updateExtractionBend(eased)
                syncNodeTransform(node, pos, quat, 1.7f - eased * 0.7f)
                if (extractionT >= 1f) {
                    body.extracting = false
                    body.escaped = false
                    body.velocity = Float3(0f, -0.6f, 0f)
                    body.angularVelocity = Float3.ZERO
                    body.wake()
                    swapSlipGeometry(body, useExtractionGeometry = false)
                    extractionBody = null
                    extractionPhase = ExtractionPhase.NONE
                    openLid(autoClose = true)
                }
            }
            ExtractionPhase.NONE -> Unit
        }
    }

    private fun updateExtractionBend(curl: Float) {
        val eng = engine ?: return
        val geometry = extractionGeometry ?: return
        updateFilamentGeometry(eng, geometry, slipGeometry(curl = curl.clamp(0.02f, 1.4f), twist = 0f))
    }

    // =========================================================================
    // Break ceremony
    // =========================================================================

    private fun updateBreak(dt: Float) {
        when (breakPhase) {
            BreakPhase.IDLE, BreakPhase.DONE -> Unit
            BreakPhase.CRACKING -> {
                breakT += dt
                val crackDuration = if (reducedMotion) 0.25f else 0.55f
                val step = ((breakT / crackDuration) * CRACK_STEPS).toInt().coerceIn(0, CRACK_STEPS - 1)
                if (step != crackStepShown) {
                    crackStepShown = step
                    materials?.setCrackStep(step)
                }
                // Nervous rattle while cracks spread.
                val jitter = if (reducedMotion) 0f else sin(breakT * 90f) * 0.0016f * (breakT / crackDuration)
                jarNode?.let { node ->
                    syncNodeTransform(node, Float3(jitter, 0f, 0f), Quat.IDENTITY, 1f)
                }
                crackNode?.let { node ->
                    syncNodeTransform(node, Float3(jitter, 0f, 0f), Quat.IDENTITY, CRACK_OVERLAY_SCALE)
                }
                if (breakT >= crackDuration) shatter()
            }
            BreakPhase.SHATTERED -> {
                breakT += dt
                updateShards(dt)
                val finishAt = if (reducedMotion) 1.0f else 1.7f
                if (breakT >= finishAt && !breakNotified) {
                    breakNotified = true
                    breakPhase = BreakPhase.DONE
                    onBreakFinished()
                }
            }
        }
    }

    private fun shatter() {
        breakPhase = BreakPhase.SHATTERED
        breakT = 0f
        materials?.setCrackStep(-1)
        jarNode?.let { node ->
            childNodes?.remove(node)
            engine?.let { destroyMeshNode(it, node) }
        }
        jarNode = null
        crackNode?.let { node ->
            childNodes?.remove(node)
            engine?.let { destroyMeshNode(it, node) }
        }
        crackNode = null

        // Lid pops off ballistically.
        lidFlying = true
        lidSettled = false
        lidPosition = lidCentreWorld()
        lidOrientation = Quat.fromAxisAngle(Float3(1f, 0f, 0f), -lidOpenAmount * LID_OPEN_ANGLE)
        lidFlyVelocity = Float3(
            (random.nextFloat() - 0.5f) * 1.2f,
            2.2f + random.nextFloat() * 0.8f,
            -0.8f - random.nextFloat() * 0.6f
        )
        lidFlyAngular = Float3(4f + random.nextFloat() * 3f, (random.nextFloat() - 0.5f) * 4f, (random.nextFloat() - 0.5f) * 4f)
        feedback.onLidToggle(true)

        spawnShards()
        world.containmentEnabled = false
        world.spillImpulse()
        feedback.onShatter()
        feedback.onSlipCollision(1f)
    }

    private fun spawnShards() {
        val eng = engine ?: return
        val mats = materials ?: return
        val shardCount = if (tier == ResolvedTier.LITE) 16 else 34
        repeat(shardCount) { index ->
            val geometry = shardGeometries[index % shardGeometries.size]
            val node = createMeshNode(eng, geometry, mats.glassInstance, castShadows = false, receiveShadows = false)
            val theta = random.nextFloat() * 6.28318f
            val y = 0.08f + random.nextFloat() * 0.9f
            val radius = jarOuterRadius(y) + 0.003f
            val position = Float3(cos(theta) * radius, y, sin(theta) * radius)
            val radial = Float3(cos(theta), 0f, sin(theta))
            val tangent = Float3(-sin(theta), 0f, cos(theta))
            val orientation = Quat.fromBasis(
                tangent,
                radial.cross(tangent).normalized(),
                radial
            )
            val velocity = radial * (0.7f + random.nextFloat() * 1.5f) +
                Float3(0f, 0.7f + random.nextFloat() * 1.4f, 0f) +
                tangent * (random.nextFloat() - 0.5f) * 0.7f
            val shard = ShardState(
                node = node,
                position = position,
                velocity = velocity,
                orientation = orientation,
                angularVelocity = Float3(
                    (random.nextFloat() - 0.5f) * 11f,
                    (random.nextFloat() - 0.5f) * 11f,
                    (random.nextFloat() - 0.5f) * 11f
                ),
                baseScale = 0.65f + random.nextFloat() * 0.85f
            )
            shards.add(shard)
            shardNodes.add(node)
            childNodes?.add(node)
            syncNodeTransform(node, position, orientation, shard.baseScale)
        }
    }

    private fun updateShards(dt: Float) {
        val eng = engine ?: return
        val iterator = shards.iterator()
        while (iterator.hasNext()) {
            val shard = iterator.next()
            shard.age += dt
            if (!shard.settled) {
                shard.velocity = shard.velocity + Float3(0f, -9.8f, 0f) * dt
                shard.position = shard.position + shard.velocity * dt
                shard.orientation = shard.orientation.integrateAngularVelocity(shard.angularVelocity, dt)
                if (shard.position.y < 0.015f) {
                    shard.position = Float3(shard.position.x, 0.015f, shard.position.z)
                    if (shard.velocity.y < 0f) {
                        shard.velocity = Float3(
                            shard.velocity.x * 0.55f,
                            -shard.velocity.y * 0.32f,
                            shard.velocity.z * 0.55f
                        )
                        shard.angularVelocity = shard.angularVelocity * 0.55f
                        if (abs(shard.velocity.y) < 0.4f) {
                            shard.settled = true
                            shard.velocity = Float3.ZERO
                            shard.angularVelocity = Float3.ZERO
                        }
                    }
                }
            }
            // Settled shards shrink away after a beat.
            val shrinkStart = 1.9f
            val scale = shard.baseScale * if (shard.age > shrinkStart) {
                (1f - (shard.age - shrinkStart) / 0.7f).clamp(0f, 1f)
            } else {
                1f
            }
            if (scale <= 0f) {
                childNodes?.remove(shard.node)
                destroyMeshNode(eng, shard.node)
                shardNodes.remove(shard.node)
                iterator.remove()
            } else {
                syncNodeTransform(shard.node, shard.position, shard.orientation, scale)
            }
        }
    }

    /** Restores an intact jar (new jar year / first slip after a break). */
    fun resetJar() {
        if (engine == null) {
            fallbackActions?.resetJar()
            return
        }
        resetJarInternal()
    }

    private fun resetJarInternal() {
        val eng = engine ?: return
        val mats = materials ?: return
        val geometry = jarGeo ?: return
        breakPhase = BreakPhase.IDLE
        breakT = 0f
        breakNotified = false
        crackStepShown = -1
        materials?.setCrackStep(-1)
        for (shard in shards) {
            childNodes?.remove(shard.node)
            destroyMeshNode(eng, shard.node)
        }
        shards.clear()
        shardNodes.clear()
        if (jarNode == null) {
            jarNode = createMeshNode(eng, geometry, mats.glassInstance, castShadows = false, receiveShadows = false)
            childNodes?.add(jarNode!!)
        }
        if (crackNode == null) {
            crackNode = createMeshNode(eng, geometry, mats.crackInstance, castShadows = false, receiveShadows = false)
            crackNode?.let { syncNodeTransform(it, Float3(0f, 0f, 0f), Quat.IDENTITY, CRACK_OVERLAY_SCALE) }
            childNodes?.add(crackNode!!)
        }
        lidFlying = false
        lidSettled = false
        lidOpenAmount = 0f
        lidVelocity = 0f
        lidTargetOpen = false
        world.containmentEnabled = true
        world.bodies.forEachIndexed { index, body -> world.placeInPile(body, index) }
        updateLidTransform()
    }

    // =========================================================================
    // Frame loop
    // =========================================================================

    fun onFrame(frameTimeNanos: Long) {
        val eng = engine ?: return
        if (paused) {
            lastFrameNanos = frameTimeNanos
            return
        }
        val dt = if (lastFrameNanos == 0L) {
            0.016f
        } else {
            ((frameTimeNanos - lastFrameNanos) / 1e9f).clamp(0.001f, 0.05f)
        }
        lastFrameNanos = frameTimeNanos
        elapsedSeconds += dt

        val gravity = gravityFlow?.value ?: Float3.EARTH_GRAVITY
        world.gravity = gravity
        // A tilting device changes jar-local gravity; wake the pile so it slides.
        if ((gravity - lastGravity).length() > 0.6f) {
            lastGravity = gravity
            world.wakeAll()
        }

        if (shakeQueued) {
            shakeQueued = false
            if (breakPhase == BreakPhase.IDLE || breakPhase == BreakPhase.DONE) {
                world.shake(if (reducedMotion) 0.45f else 1f)
                feedback.onShake()
            }
        }

        if (pendingDropAt > 0f && elapsedSeconds >= pendingDropAt) {
            releasePendingDrop()
        }

        updateCamera(dt)
        updateLid(dt)

        val impulse = stepper.advance(dt)
        if (impulse > 0.35f && elapsedSeconds - lastCollisionFeedbackAt > 0.09f) {
            lastCollisionFeedbackAt = elapsedSeconds
            feedback.onSlipCollision((impulse / 3.2f).clamp(0.08f, 1f))
        }

        updateExtraction(dt)
        updateBreak(dt)
        updateMotes(dt)
        updateLightShimmer()
        updateDropSettle()
        updateAdaptiveQuality(dt)

        // Sync slip nodes from physics bodies.
        for (body in world.bodies) {
            if (body.extracting) continue
            val node = slipNodes[body.noteId] ?: continue
            syncNodeTransform(node, body.position, body.orientation, 1f)
        }

        // Environment + camera optics (set per frame so SceneView defaults never fight us).
        materials?.let { mats ->
            filamentScene?.setIndirectLight(mats.indirectLight)
            filamentScene?.setSkybox(mats.skybox)
        }
        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        cameraNode?.camera?.setProjection(FOV_DEGREES, aspect.toDouble(), 0.08, 40.0, Camera.Fov.VERTICAL)
        // f/13 (v2: f/16): half a stop brighter to offset the lower IBL
        // wash; contrast now comes from lighting ratios, not exposure crush.
        cameraNode?.camera?.setExposure(13f, 1f / 125f, 100f)
    }

    /** Fires the settle beat once a dropped slip comes to rest in the pile. */
    private fun updateDropSettle() {
        val noteId = droppingNoteId ?: return
        val body = world.bodyById(noteId)
        if (body == null) {
            droppingNoteId = null
            return
        }
        if (body.sleeping && !body.escaped) {
            droppingNoteId = null
            feedback.onSlipSettled()
        }
    }

    /**
     * Adaptive quality: if frames stay slow (EMA > 26 ms for ~2 s), step
     * down once — refraction off, motes hidden — rather than janking.
     * Dynamic resolution (view-level) handles the rest.
     */
    private fun updateAdaptiveQuality(dt: Float) {
        if (adaptiveStepDownDone || tier == ResolvedTier.LITE) return
        frameTimeEmaMs = frameTimeEmaMs * 0.95f + (dt * 1000f) * 0.05f
        if (frameTimeEmaMs > 26f) {
            slowFrameStreak++
        } else {
            slowFrameStreak = 0
        }
        if (slowFrameStreak > 120) {
            adaptiveStepDownDone = true
            filamentView?.setScreenSpaceRefractionEnabled(false)
            for (mote in motes) {
                childNodes?.remove(mote.node)
                engine?.let { destroyMeshNode(it, mote.node) }
            }
            motes.clear()
            moteNodes.clear()
            JarRendererDiagnostics.updateAdaptiveStepDown()
            Log.w(JAR_LOG_TAG, "Adaptive step-down: refraction off, motes hidden (EMA ${frameTimeEmaMs}ms)")
        }
    }

    private fun updateCamera(dt: Float) {
        val tween = cameraTween
        if (tween != null && !orbiting) {
            tween.t += dt / tween.durationSeconds
            val eased = easeInOutCubic(tween.t.clamp(0f, 1f))
            azimuth = tween.fromAzimuth + (tween.toAzimuth - tween.fromAzimuth) * eased
            polar = tween.fromPolar + (tween.toPolar - tween.fromPolar) * eased
            distance = tween.fromDistance + (tween.toDistance - tween.fromDistance) * eased
            if (tween.t >= 1f) cameraTween = null
        } else if (!orbiting && !reducedMotion) {
            azimuth += azimuthVel * dt
            azimuthVel *= exp(-2.1f * dt)
            // Gentle spring settle toward the rest elevation (v3: weaker
            // than v2 so the user's chosen angle mostly persists).
            val springAccel = (REST_POLAR - polar) * 2.2f
            polarVel = (polarVel + springAccel * dt) * exp(-2.6f * dt)
            polar = (polar + polarVel * dt).clamp(MIN_POLAR, MAX_POLAR)
            distance = (distance + distanceVel * dt).clamp(MIN_DISTANCE, MAX_DISTANCE)
            distanceVel *= exp(-3f * dt)
            // Cinematic slow orbit while the jar breaks.
            if (breakPhase == BreakPhase.CRACKING || breakPhase == BreakPhase.SHATTERED) {
                azimuth += dt * 0.16f
            }
        }

        val target = Float3(0f, CAMERA_TARGET_Y, 0f)
        val sinPolar = sin(polar)
        cameraPosition = Float3(
            target.x + distance * sinPolar * sin(azimuth),
            target.y + distance * cos(polar),
            target.z + distance * sinPolar * cos(azimuth)
        )
        cameraForward = (target - cameraPosition).normalized()
        cameraRight = cameraForward.cross(Float3.UP).normalized()
        cameraUp = cameraRight.cross(cameraForward).normalized()

        cameraNode?.let { node ->
            node.position = Position(cameraPosition.x, cameraPosition.y, cameraPosition.z)
            node.lookAt(Position(target.x, target.y, target.z))
        }
    }

    private fun updateMotes(dt: Float) {
        if (motes.isEmpty()) return
        val billboard = Quat.fromBasis(cameraRight, cameraUp, -cameraForward)
        for (mote in motes) {
            mote.position = mote.position + Float3(
                sin(elapsedSeconds * 0.6f + mote.phase) * 0.02f * dt * 8f,
                mote.driftSpeed * dt,
                cos(elapsedSeconds * 0.5f + mote.phase) * 0.02f * dt * 8f
            )
            if (mote.position.y > 1.8f) {
                mote.position = Float3(mote.position.x, 0.08f, mote.position.z)
            }
            syncNodeTransform(mote.node, mote.position, billboard, 1f)
        }
    }

    private fun updateLightShimmer() {
        if (reducedMotion) return
        val eng = engine ?: return
        if (keyLightEntity == 0) return
        val instance = eng.lightManager.getInstance(keyLightEntity)
        val shimmer = 1f + sin(elapsedSeconds * 0.7f) * 0.018f + sin(elapsedSeconds * 1.9f) * 0.008f
        eng.lightManager.setIntensity(instance, KEY_INTENSITY * shimmer)
        val wobble = sin(elapsedSeconds * 0.23f) * 0.008f
        eng.lightManager.setDirection(instance, -0.50f + wobble, -0.80f, -0.30f + wobble * 0.6f)
    }

    private fun syncNodeTransform(node: Node, position: Float3, orientation: Quat, scale: Float) {
        node.position = Position(position.x, position.y, position.z)
        node.quaternion = Quaternion(orientation.x, orientation.y, orientation.z, orientation.w)
        node.scale = Scale(scale, scale, scale)
    }

    companion object {
        // v3 framing: slightly longer lens (40 deg), closer, and a touch
        // higher (polar 1.02 = ~32 deg elevation) so the circular opening,
        // interior, walls and thick base read simultaneously and the jar
        // fills the frame instead of floating small in a gradient panel.
        private const val FOV_DEGREES = 40.0
        private const val FOV_RADIANS = 0.69813f
        private const val CAMERA_TARGET_Y = 0.52f
        private const val REST_AZIMUTH = 0.50f
        private const val REST_POLAR = 1.02f
        private const val REST_DISTANCE = 2.55f
        private const val FOCUS_DISTANCE = 2.30f
        private const val MIN_POLAR = 0.32f
        private const val MAX_POLAR = 1.45f
        private const val MIN_DISTANCE = 1.55f
        private const val MAX_DISTANCE = 3.6f
        private const val LID_OPEN_ANGLE = 1.85f
        // Lid origin sits 22mm below the rim top when closed (ceiling rests on the rim).
        private const val LID_CENTRE_Y = -0.022f
        private const val GROUND_RADIUS = 1.85f
        // Crack overlay sits 0.4% proud of the glass to avoid z-fighting.
        private const val CRACK_OVERLAY_SCALE = 1.004f
        // Neutral studio ratios: strong white key, weak cool fill (shadow
        // side stays readable but modelled), bright rim for glass edges.
        private const val KEY_INTENSITY = 58000f
        private const val FILL_INTENSITY = 11000f
        private const val RIM_INTENSITY = 42000f
    }
}
