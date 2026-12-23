package com.anonamit.emptyjar.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import com.anonamit.emptyjar.R
import com.anonamit.emptyjar.diagnostics.AppLog
import com.anonamit.emptyjar.ui.moment.WeatherMood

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
 *
 * v4.0.4 adds a weather layer: a synthesized loop per mood (rain,
 * storm, wind, sunny birds, snow hush — generated for EmptyJar, no
 * third-party tracks) under the music. The music ducks while
 * weather plays. The home speaker (master sound) controls both.
 */
class AmbientMusic(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var player: MediaPlayer? = null
    private var weatherPlayer: MediaPlayer? = null
    private var weatherRes: Int = 0
    private var focusRequest: AudioFocusRequest? = null

    /** Master sound toggle (home speaker), driven from settings. */
    var enabled: Boolean = false
        set(value) {
            field = value
            if (value) maybeStart() else pause()
        }

    /** Music toggle; weather can still play with music off. */
    var musicEnabled: Boolean = true
        set(value) {
            field = value
            if (value) maybeStart() else pauseMusic()
            applyVolumes()
        }

    /** Weather-sound toggle from Settings. */
    var weatherSoundEnabled: Boolean = true
        set(value) {
            field = value
            if (value) maybeStart() else pauseWeather()
            applyVolumes()
        }

    /** Current weather mood, or null for no weather layer. */
    var weather: WeatherMood? = null
        set(value) {
            if (field == value) return
            field = value
            // Mood changed: drop the old loop, start the new one.
            releaseWeatherPlayer()
            maybeStart()
            applyVolumes()
        }

    /** True while the app is foregrounded (lifecycle-driven). */
    var foreground: Boolean = false
        set(value) {
            field = value
            if (value) maybeStart() else pause()
        }

    private var ducked = false
    private var hasFocus = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasFocus = false
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                ducked = true
                applyVolumes()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                ducked = false
                applyVolumes()
                maybeStart()
            }
        }
    }

    private fun setVolume(volume: Float) {
        runCatching { player?.setVolume(volume, volume) }
    }

    private fun weatherVolume(): Float = when (weather) {
        WeatherMood.STORM -> 0.50f
        WeatherMood.RAINY -> 0.46f
        WeatherMood.CLOUDY, WeatherMood.FOG -> 0.34f
        WeatherMood.SNOW -> 0.30f
        WeatherMood.SUNNY -> 0.36f
        null -> 0f
    }

    private fun weatherPlaying(): Boolean =
        enabled && weatherSoundEnabled && weather != null &&
            runCatching { weatherPlayer?.isPlaying == true }.getOrDefault(false)

    /** Music ducks under the weather layer; both duck on focus loss. */
    private fun applyVolumes() {
        val musicVol = when {
            ducked -> DUCK_VOLUME
            weatherPlaying() -> MUSIC_UNDER_WEATHER
            else -> BASE_VOLUME
        }
        setVolume(musicVol)
        val wVol = if (ducked) weatherVolume() * 0.35f else weatherVolume()
        runCatching { weatherPlayer?.setVolume(wVol, wVol) }
    }

    private fun maybeStart() {
        if (!enabled || !foreground) return
        if (!musicEnabled && !(weatherSoundEnabled && weather != null)) return
        runCatching {
            if (!hasFocus && !requestFocus()) return
            if (musicEnabled) {
                val current = player
                if (current != null) {
                    if (!current.isPlaying) current.start()
                } else {
                    val created = MediaPlayer.create(appContext, R.raw.ambient_jar)
                    if (created != null) {
                        created.isLooping = true
                        created.setOnErrorListener { _, what, extra ->
                            AppLog.log("Music", "MediaPlayer error what=$what extra=$extra")
                            releasePlayer()
                            true
                        }
                        player = created
                        created.start()
                        AppLog.log("Music", "Ambient loop started")
                    }
                }
            }
            if (weatherSoundEnabled) startWeather()
            applyVolumes()
        }.onFailure { AppLog.log("Music", "Start failed: ${it.message}") }
    }

    private fun startWeather() {
        val mood = weather ?: return
        val res = when (mood) {
            WeatherMood.RAINY -> R.raw.weather_rain
            WeatherMood.STORM -> R.raw.weather_storm
            WeatherMood.CLOUDY, WeatherMood.FOG -> R.raw.weather_wind
            WeatherMood.SUNNY -> R.raw.weather_sunny
            WeatherMood.SNOW -> R.raw.weather_snow
        }
        val current = weatherPlayer
        if (current != null && weatherRes == res) {
            if (!current.isPlaying) current.start()
            return
        }
        releaseWeatherPlayer()
        val created = MediaPlayer.create(appContext, res) ?: return
        created.isLooping = true
        created.setOnErrorListener { _, what, extra ->
            AppLog.log("Music", "Weather player error what=$what extra=$extra")
            releaseWeatherPlayer()
            true
        }
        weatherPlayer = created
        weatherRes = res
        created.start()
        AppLog.log("Music", "Weather loop started: ${mood.label}")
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
        hasFocus = manager.requestAudioFocus(request) ==
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    fun pause() {
        pauseMusic()
        pauseWeather()
    }

    private fun pauseMusic() {
        runCatching {
            if (player?.isPlaying == true) player?.pause()
        }
    }

    private fun pauseWeather() {
        runCatching {
            if (weatherPlayer?.isPlaying == true) weatherPlayer?.pause()
        }
    }

    private fun releasePlayer() {
        runCatching { player?.release() }
        player = null
    }

    private fun releaseWeatherPlayer() {
        runCatching { weatherPlayer?.release() }
        weatherPlayer = null
        weatherRes = 0
    }

    /** Full teardown: stop playback, abandon focus, release the player. */
    fun release() {
        releasePlayer()
        releaseWeatherPlayer()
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
        /** Music level while a weather loop plays over it. */
        const val MUSIC_UNDER_WEATHER = 0.30f
    }
}
