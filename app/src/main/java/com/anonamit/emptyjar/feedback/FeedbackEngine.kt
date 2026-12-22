package com.anonamit.emptyjar.feedback

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.anonamit.emptyjar.data.SettingsStore
import com.anonamit.emptyjar.jar3d.JarFeedbackSink

/**
 * Combines haptics + sound behind [JarFeedbackSink]:
 *
 * - slip collision → paper thud at volume = strength, plus a tick
 *   haptic when strength > 0.25
 * - lid toggle → lid open/close sound + its distinct haptic
 * - slip extracted → unfold sound + success tick-tick
 * - shake → paper rustle burst + rumble
 *
 * Gating comes from [hapticsEnabled]/[soundEnabled], driven by
 * [rememberFeedbackEngine] straight from [SettingsStore] (the engine
 * self-gates; callers never check settings themselves).
 */
class FeedbackEngine(context: Context) : JarFeedbackSink {

    private val haptics = HapticsEngine(context)
    private val sounds = SoundEngine(context)

    var hapticsEnabled: Boolean
        get() = haptics.enabled
        set(value) {
            haptics.enabled = value
        }

    var soundEnabled: Boolean
        get() = sounds.enabled
        set(value) {
            sounds.enabled = value
        }

    override fun onSlipCollision(strength: Float) {
        val s = strength.coerceIn(0f, 1f)
        sounds.paperThud(s)
        if (s > 0.25f) haptics.slipCollision(s)
    }

    override fun onLidToggle(open: Boolean) {
        if (open) {
            sounds.lidOpen()
            haptics.lidOpen()
        } else {
            sounds.lidClose()
            haptics.lidClose()
        }
    }

    override fun onSlipExtracted() {
        sounds.unfold()
        haptics.slipExtracted()
    }

    override fun onShake() {
        sounds.paperRustle(0.9f)
        haptics.shake()
    }

    override fun onSlipDrop() {
        playSlipDrop(0.7f)
    }

    override fun onSlipSettled() {
        sounds.paperThud(0.35f)
        haptics.slipCollision(0.3f)
    }

    override fun onShatter() {
        playShatter()
    }

    override fun onSealedSlipTap() {
        // Soft locked cue: light glass tap, no unfold.
        sounds.glassTap(0.45f)
        haptics.slipCollision(0.3f)
    }

    // --- Extras beyond JarFeedbackSink (concrete-type callers only) ---

    /** Break-the-jar ceremony: shatter + rumble. */
    fun playShatter() {
        sounds.shatter()
        haptics.shake()
    }

    /** A slip dropping into the jar: whoosh-tick + soft tick. */
    fun playSlipDrop(strength: Float = 0.7f) {
        val s = strength.coerceIn(0f, 1f)
        sounds.slipDrop(0.4f + 0.6f * s)
        if (s > 0.25f) haptics.slipCollision(s * 0.7f)
    }

    /** Slip tapping the glass (lighter than a pile collision). */
    fun playGlassTap(strength: Float) {
        val s = strength.coerceIn(0f, 1f)
        sounds.glassTap(s)
        if (s > 0.25f) haptics.slipCollision(s * 0.7f)
    }

    fun release() {
        sounds.release()
        haptics.cancel()
    }
}

/**
 * Remembers a [FeedbackEngine] as a [JarFeedbackSink], self-gating on
 * `JarSettings.hapticsEnabled` / `soundEnabled` read directly from
 * [SettingsStore]. Construction is cheap (SoundPool loads async);
 * the pool is released when the composition leaves.
 */
@Composable
fun rememberFeedbackEngine(): JarFeedbackSink {
    val context = LocalContext.current
    val engine = remember { FeedbackEngine(context.applicationContext) }
    val settingsStore = remember { SettingsStore(context.applicationContext) }
    val settings by settingsStore.settings.collectAsState(initial = null)

    SideEffect {
        engine.hapticsEnabled = settings?.hapticsEnabled ?: true
        engine.soundEnabled = settings?.soundEnabled ?: true
    }

    DisposableEffect(engine) {
        onDispose { engine.release() }
    }

    return engine
}
