package com.anonamit.emptyjar.jar3d

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Public types for the EmptyJar 3D engine (EmptyJar v3.0.0).
 *
 * These types are the contract other workstreams code against:
 * - [Float3] is the jar-local vector type used for gravity input.
 * - [JarQuality] selects the rendering quality tier.
 * - [JarFeedbackSink] receives haptic/sound-worthy events from the engine.
 * - [JarRendererDiagnostics] exposes which renderer actually came up
 *   (Filament vs simple glass vs Canvas fallback) plus the failure reason,
 *   for a Developer section in Settings. v2 swallowed these failures
 *   silently; v3 never does.
 */

/** A plain 3-component float vector (jar-local space, Y up). */
data class Float3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    companion object {
        val ZERO = Float3(0f, 0f, 0f)
        val UP = Float3(0f, 1f, 0f)
        /** Earth gravity pointing down, m/s^2. */
        val EARTH_GRAVITY = Float3(0f, -9.8f, 0f)
    }
}

/** Rendering quality selection for [JarExperience]. */
enum class JarQuality {
    /** Pick a tier from device RAM / core count. */
    AUTO,

    /** 2048 shadow map, up to 140 slips, dust motes, screen-space refraction. */
    HIGH,

    /** 1024 shadow map, up to 90 slips, fewer motes, refraction. */
    BALANCED,

    /** No shadow map (fake contact shadow), up to 50 slips, no motes, simple glass. */
    LITE
}

/** Which renderer path is actually on screen right now. */
enum class JarRendererKind {
    /** Nothing has initialised yet (or the jar is not composed). */
    UNKNOWN,

    /** Full Filament PBR glass (custom shader, refraction on HIGH/BALANCED). */
    FILAMENT,

    /**
     * Filament is running but the custom glass shader failed to compile, so
     * glass is the fresnel / colour-instance fallback. Still real 3D.
     */
    FILAMENT_SIMPLE_GLASS,

    /** Filament could not initialise at all; the Canvas pseudo-3D jar shows. */
    CANVAS_FALLBACK
}

/**
 * Snapshot of the live renderer, for a Developer settings section.
 *
 * [failureReason] is null on the happy path; on any degraded path it carries
 * the exception class + message that caused the downgrade (also logged to
 * logcat under tag `EmptyJarJar`).
 */
data class JarRendererState(
    val kind: JarRendererKind = JarRendererKind.UNKNOWN,
    val failureReason: String? = null,
    /** Resolved quality tier name: HIGH / BALANCED / LITE. */
    val qualityTier: String? = null,
    /** True when the custom glass shader (with crack sampler) is active. */
    val glassShaderActive: Boolean = false,
    /** True when screen-space refraction is enabled for this tier/device. */
    val refractionActive: Boolean = false,
    /** True when adaptive quality had to step down (refraction/motes off). */
    val adaptiveStepDown: Boolean = false
)

/**
 * Process-wide, readable renderer diagnostics.
 *
 * Settings (Developer section) can simply collect [state]:
 * ```
 * val renderer by JarRendererDiagnostics.state.collectAsState()
 * Text("Renderer: ${renderer.kind}")
 * renderer.failureReason?.let { Text(it) }
 * ```
 */
object JarRendererDiagnostics {
    private val mutableState = MutableStateFlow(JarRendererState())

    /** Live renderer state; updates whenever a jar (re)initialises. */
    val state: StateFlow<JarRendererState> = mutableState.asStateFlow()

    /** Synchronous snapshot of [state]. */
    val current: JarRendererState get() = mutableState.value

    internal fun update(newState: JarRendererState) {
        mutableState.value = newState
    }

    internal fun updateAdaptiveStepDown() {
        mutableState.value = mutableState.value.copy(
            adaptiveStepDown = true,
            refractionActive = false
        )
    }
}

/**
 * Receives tactile/audio-worthy events from the jar engine.
 * Implemented by the haptics/sound workstream; all calls happen on the main thread.
 *
 * v3 added default-method hooks ([onSlipDrop], [onSlipSettled], [onShatter],
 * [onSealedSlipTap]) so existing implementations keep compiling unchanged.
 */
interface JarFeedbackSink {
    /** A slip collided with something. [strength] is normalised to 0..1. */
    fun onSlipCollision(strength: Float)

    /** The lid started opening ([open] = true) or closing ([open] = false). */
    fun onLidToggle(open: Boolean)

    /** A slip finished animating out of the jar and was handed to the UI. */
    fun onSlipExtracted()

    /** The jar was shaken (device shake event or tap-shake). */
    fun onShake()

    /** A new slip was released above the rim and is falling in (add ritual). */
    fun onSlipDrop() {}

    /** A dropped slip came to rest in the pile (add ritual settle beat). */
    fun onSlipSettled() {}

    /** The glass shattered (break ceremony impact moment). */
    fun onShatter() {}

    /** A sealed slip was tapped; it stays shut, so this is a soft "locked" cue. */
    fun onSealedSlipTap() {}
}

/** A sink that ignores every event; handy for previews and the legacy wrapper. */
object NoOpJarFeedbackSink : JarFeedbackSink {
    override fun onSlipCollision(strength: Float) = Unit
    override fun onLidToggle(open: Boolean) = Unit
    override fun onSlipExtracted() = Unit
    override fun onShake() = Unit
}
