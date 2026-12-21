package com.anonamit.emptyjar.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import com.anonamit.emptyjar.R
import java.util.Collections
import kotlin.random.Random

/** The synthesized jar sounds (see tools/gen_sounds.py). */
enum class JarSound {
    PAPER_RUSTLE,
    GLASS_TAP,
    PAPER_THUD,
    LID_OPEN,
    LID_CLOSE,
    UNFOLD,
    SHATTER,
    SLIP_DROP
}

/**
 * [SoundPool]-based playback for the jar sounds.
 *
 * All raws are preloaded at construction (loading is asynchronous;
 * plays before a sound has loaded are dropped). Playback uses
 * `USAGE_ASSISTANCE_SONIFICATION`, a slight random rate (0.95–1.05)
 * to avoid repetition fatigue, and per-sound rate limiting for the
 * high-frequency collision sounds.
 *
 * [enabled] is driven by [FeedbackEngine] from
 * `JarSettings.soundEnabled`. Call [release] when done.
 */
class SoundEngine(context: Context) {

    @Volatile
    var enabled: Boolean = true

    private val pool: SoundPool
    private val soundIds = mutableMapOf<JarSound, Int>()
    private val loadedIds: MutableSet<Int> =
        Collections.synchronizedSet(mutableSetOf())
    private val lastPlayAtMs = mutableMapOf<JarSound, Long>()
    private var released = false

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(MAX_STREAMS)
            .setAudioAttributes(attributes)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) loadedIds.add(sampleId)
        }
        val appContext = context.applicationContext
        soundIds[JarSound.PAPER_RUSTLE] = pool.load(appContext, R.raw.paper_rustle, 1)
        soundIds[JarSound.GLASS_TAP] = pool.load(appContext, R.raw.glass_tap, 1)
        soundIds[JarSound.PAPER_THUD] = pool.load(appContext, R.raw.paper_thud, 1)
        soundIds[JarSound.LID_OPEN] = pool.load(appContext, R.raw.lid_open, 1)
        soundIds[JarSound.LID_CLOSE] = pool.load(appContext, R.raw.lid_close, 1)
        soundIds[JarSound.UNFOLD] = pool.load(appContext, R.raw.unfold, 1)
        soundIds[JarSound.SHATTER] = pool.load(appContext, R.raw.shatter, 1)
        soundIds[JarSound.SLIP_DROP] = pool.load(appContext, R.raw.slip_drop, 1)
    }

    /**
     * Plays [sound] at [volume] (0..1). [minGapMs] rate-limits repeats
     * of the same sound. No-op when disabled, released, or not yet
     * loaded.
     */
    fun play(
        sound: JarSound,
        volume: Float = 1f,
        priority: Int = 1,
        minGapMs: Long = 0L
    ) {
        if (!enabled || released) return
        val id = soundIds[sound] ?: return
        if (id !in loadedIds) return
        if (minGapMs > 0L) {
            val now = SystemClock.elapsedRealtime()
            val last = lastPlayAtMs[sound] ?: 0L
            if (now - last < minGapMs) return
            lastPlayAtMs[sound] = now
        }
        val v = volume.coerceIn(0f, 1f)
        if (v <= 0f) return
        val rate = 0.95f + Random.nextFloat() * 0.10f
        try {
            pool.play(id, v, v, priority, 0, rate)
        } catch (e: Exception) {
            // Pool released concurrently; drop the play.
        }
    }

    fun paperRustle(volume: Float = 1f) =
        play(JarSound.PAPER_RUSTLE, volume, priority = 1, minGapMs = 120L)

    fun glassTap(volume: Float = 1f) =
        play(JarSound.GLASS_TAP, volume, priority = 1, minGapMs = COLLISION_MIN_GAP_MS)

    fun paperThud(volume: Float = 1f) =
        play(JarSound.PAPER_THUD, volume, priority = 1, minGapMs = COLLISION_MIN_GAP_MS)

    fun lidOpen() = play(JarSound.LID_OPEN, 1f, priority = 2)

    fun lidClose() = play(JarSound.LID_CLOSE, 1f, priority = 2)

    fun unfold() = play(JarSound.UNFOLD, 1f, priority = 2)

    fun shatter() = play(JarSound.SHATTER, 1f, priority = 3)

    fun slipDrop(volume: Float = 1f) =
        play(JarSound.SLIP_DROP, volume, priority = 1, minGapMs = 80L)

    fun release() {
        if (released) return
        released = true
        try {
            pool.release()
        } catch (e: Exception) {
            // Already gone; nothing to release.
        }
    }

    private companion object {
        const val MAX_STREAMS = 6
        const val COLLISION_MIN_GAP_MS = 55L
    }
}
