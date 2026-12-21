package com.anonamit.emptyjar.feedback

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.roundToInt

/**
 * Haptic patterns for jar events.
 *
 * API guards: [VibrationEffect] exists since API 26 (= minSdk), so
 * one-shots and waveforms are used unguarded; composition primitives
 * (`PRIMITIVE_TICK` etc.) need API 30+ and [VibratorManager] API 31+,
 * both guarded. Every pattern is a no-op when [enabled] is false or
 * the device has no vibrator.
 *
 * [enabled] is driven by [FeedbackEngine] from
 * `JarSettings.hapticsEnabled`.
 */
class HapticsEngine(context: Context) {

    private val vibrator: Vibrator? = obtainVibrator(context.applicationContext)

    @Volatile
    var enabled: Boolean = true

    private var lastCollisionAtMs = 0L
    private var lastCollisionStrength = 0f

    /**
     * Short tick scaled by collision [strength] (0..1): 8–25 ms,
     * amplitude scaled when the hardware supports it. API 30+ uses
     * `PRIMITIVE_LOW_TICK` (soft) / `PRIMITIVE_TICK` (firm).
     *
     * Rate-limited to one tick per 60 ms; a stronger collision inside
     * the window overrides (coalescing weaker ones away).
     */
    fun slipCollision(strength: Float) {
        val s = strength.coerceIn(0f, 1f)
        val now = SystemClock.elapsedRealtime()
        if (now - lastCollisionAtMs < COLLISION_MIN_GAP_MS && s <= lastCollisionStrength) {
            return
        }
        lastCollisionAtMs = now
        lastCollisionStrength = s

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val primitive = if (s < 0.5f) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                VibrationEffect.Composition.PRIMITIVE_TICK
            }
            if (primitiveSupported(primitive)) {
                vibrate(
                    VibrationEffect.startComposition()
                        .addPrimitive(primitive, 0.3f + 0.7f * s)
                        .compose()
                )
                return
            }
        }
        val durationMs = (8f + 17f * s).roundToInt().coerceIn(8, 25).toLong()
        vibrate(VibrationEffect.createOneShot(durationMs, amplitudeFor(s)))
    }

    /** Lid opening: crisp click with a slight rising follow-up. */
    fun lidOpen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            primitiveSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)
        ) {
            val composition = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f)
            if (primitiveSupported(VibrationEffect.Composition.PRIMITIVE_TICK)) {
                composition.addPrimitive(
                    VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f, 45
                )
            }
            vibrate(composition.compose())
            return
        }
        vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 14, 35, 20),
                intArrayOf(0, 190, 0, 130),
                -1
            )
        )
    }

    /** Lid closing: deeper thud. */
    fun lidClose() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            primitiveSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
        ) {
            vibrate(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f)
                    .compose()
            )
            return
        }
        vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 40, 25, 55),
                intArrayOf(0, 255, 0, 170),
                -1
            )
        )
    }

    /** Slip extracted: success tick-tick. */
    fun slipExtracted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            primitiveSupported(VibrationEffect.Composition.PRIMITIVE_TICK)
        ) {
            vibrate(
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.7f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 1.0f, 70)
                    .compose()
            )
            return
        }
        vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 10, 65, 12),
                intArrayOf(0, 160, 0, 200),
                -1
            )
        )
    }

    /** Shake: soft rumble burst. */
    fun shake() {
        vibrate(
            VibrationEffect.createWaveform(
                longArrayOf(0, 45, 30, 45, 30, 70),
                intArrayOf(0, 130, 0, 170, 0, 110),
                -1
            )
        )
    }

    fun cancel() {
        try {
            vibrator?.cancel()
        } catch (e: Exception) {
            // Vibrator gone (service died); nothing to cancel.
        }
    }

    private fun vibrate(effect: VibrationEffect) {
        if (!enabled) return
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            v.vibrate(effect)
        } catch (e: Exception) {
            // Missing VIBRATE permission or dead service: stay silent.
        }
    }

    private fun primitiveSupported(primitiveId: Int): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            vibrator?.areAllPrimitivesSupported(primitiveId) == true

    private fun amplitudeFor(strength: Float): Int {
        val v = vibrator ?: return VibrationEffect.DEFAULT_AMPLITUDE
        return if (v.hasAmplitudeControl()) {
            (60f + 195f * strength).roundToInt().coerceIn(1, 255)
        } else {
            VibrationEffect.DEFAULT_AMPLITUDE
        }
    }

    private companion object {
        const val COLLISION_MIN_GAP_MS = 60L

        fun obtainVibrator(context: Context): Vibrator? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (e: Exception) {
            null
        }
    }
}
