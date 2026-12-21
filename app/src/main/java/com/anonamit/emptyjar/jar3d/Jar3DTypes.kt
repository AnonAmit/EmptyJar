package com.anonamit.emptyjar.jar3d

/**
 * Public types for the EmptyJar 3D engine (EmptyJar v2.0.0).
 *
 * These types are the contract other workstreams code against:
 * - [Float3] is the jar-local vector type used for gravity input.
 * - [JarQuality] selects the rendering quality tier.
 * - [JarFeedbackSink] receives haptic/sound-worthy events from the engine.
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

/**
 * Receives tactile/audio-worthy events from the jar engine.
 * Implemented by the haptics/sound workstream; all calls happen on the main thread.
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
}

/** A sink that ignores every event; handy for previews and the legacy wrapper. */
object NoOpJarFeedbackSink : JarFeedbackSink {
    override fun onSlipCollision(strength: Float) = Unit
    override fun onLidToggle(open: Boolean) = Unit
    override fun onSlipExtracted() = Unit
    override fun onShake() = Unit
}
