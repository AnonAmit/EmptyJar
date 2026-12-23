package com.anonamit.emptyjar.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import com.anonamit.emptyjar.R
import com.anonamit.emptyjar.diagnostics.AppLog

/**
 * Background music (v4.0.2): a gentle synthesized ambient loop
 * (res/raw/ambient_jar.ogg — warm pad chords and sparse plucks,
 * generated for EmptyJar, no third-party track) played on the media
 * stream so the device volume and silent-mode expectations apply.
 *
 * Plays only while the app is in the foreground and both the master
 * sound toggle and the music toggle are on. Audio focus loss ducks,
 * then pauses; focus gain resumes if still enabled. Every failure is
 * swallowed and logged — music must never crash the jar.
 */
class AmbientMusic(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var player: MediaPlayer? = null
    private var focusRequest: AudioFocusRequest? = null

    /** Master sound + music toggles, driven from settings. */
    var enabled: Boolean = false
        set(value) {
            field = value
            if (value) maybeStart() else pause()
        }

    /** True while the app is foregrounded (lifecycle-driven). */
    var foreground: Boolean = false
        set(value) {
            field = value
            if (value) maybeStart() else pause()
        }

    private var ducked = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                ducked = true
                setVolume(DUCK_VOLUME)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                ducked = false
                setVolume(BASE_VOLUME)
                maybeStart()
            }
        }
    }

    private fun setVolume(volume: Float) {
        runCatching { player?.setVolume(volume, volume) }
    }

    private fun maybeStart() {
        if (!enabled || !foreground) return
        runCatching {
            val current = player
            if (current != null) {
                if (!current.isPlaying) current.start()
                return
            }
            val granted = requestFocus()
            if (!granted) return
            val created = MediaPlayer.create(appContext, R.raw.ambient_jar)
                ?: return
            created.isLooping = true
            created.setVolume(BASE_VOLUME, BASE_VOLUME)
            created.setOnErrorListener { _, what, extra ->
                AppLog.log("Music", "MediaPlayer error what=$what extra=$extra")
                releasePlayer()
                true
            }
            player = created
            created.start()
            AppLog.log("Music", "Ambient loop started")
        }.onFailure { AppLog.log("Music", "Start failed: ${it.message}") }
    }

    private fun requestFocus(): Boolean {
        val manager = audioManager ?: return true
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .setWillPauseWhenDucked(false)
            .build()
        focusRequest = request
        return manager.requestAudioFocus(request) ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    fun pause() {
        runCatching {
            if (player?.isPlaying == true) player?.pause()
        }
    }

    private fun releasePlayer() {
        runCatching { player?.release() }
        player = null
    }

    /** Full teardown: stop playback, abandon focus, release the player. */
    fun release() {
        releasePlayer()
        runCatching {
            val request = focusRequest
            if (request != null) audioManager?.abandonAudioFocusRequest(request)
        }
        focusRequest = null
    }

    companion object {
        /**
         * Clearly audible at default (the loop itself is mastered
         * soft), well under the jar sound effects' presence.
         */
        const val BASE_VOLUME = 0.55f
        const val DUCK_VOLUME = 0.15f
    }
}
