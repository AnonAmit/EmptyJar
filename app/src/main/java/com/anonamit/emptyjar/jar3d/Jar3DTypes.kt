package com.anonamit.emptyjar.jar3d

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Public types for the jar scene. Since v4.0.0 the jar is a native
 * Jetpack Compose Canvas painting (2.5D room scene) — the Filament /
 * SceneView engine was removed after repeated native crashes during
 * texture initialisation on Mali GPUs. These types keep the contract
 * the screens and feedback layer already code against.
 */

/** A plain 3-component float vector (device gravity input). */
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

/** Legacy quality selection, kept for stored-settings compatibility. */
enum class JarQuality { AUTO, HIGH, BALANCED, LITE }

/** Which renderer path is actually on screen. */
enum class JarRendererKind {
    /** Compose Canvas painted jar (v4+, the only renderer). */
    CANVAS
}

data class JarRendererState(
    val kind: JarRendererKind = JarRendererKind.CANVAS,
    val failureReason: String? = null,
    val qualityTier: String? = null
)

/** Process-wide renderer diagnostics for Settings → Developer. */
object JarRendererDiagnostics {
    private val mutableState = MutableStateFlow(JarRendererState())
    val state: StateFlow<JarRendererState> = mutableState.asStateFlow()
    val current: JarRendererState get() = mutableState.value

    internal fun update(newState: JarRendererState) {
        mutableState.value = newState
    }
}

/** Receives tactile/audio-worthy events from the jar scene. */
interface JarFeedbackSink {
    fun onSlipCollision(strength: Float)
    fun onLidToggle(open: Boolean)
    fun onSlipExtracted()
    fun onShake()
    fun onSlipDrop() {}
    fun onSlipSettled() {}
    fun onShatter() {}
    fun onSealedSlipTap() {}
}

/** A sink that ignores every event; handy for previews. */
object NoOpJarFeedbackSink : JarFeedbackSink {
    override fun onSlipCollision(strength: Float) = Unit
    override fun onLidToggle(open: Boolean) = Unit
    override fun onSlipExtracted() = Unit
    override fun onShake() = Unit
}
