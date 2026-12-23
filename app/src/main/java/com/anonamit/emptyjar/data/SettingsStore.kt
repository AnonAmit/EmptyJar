package com.anonamit.emptyjar.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "emptyjar_settings")

data class JarSettings(
    /** Epoch millis of the day the jar may be broken. Default: Jan 1 next year. */
    val breakDateMillis: Long,
    /** When true, note text stays hidden until the jar is broken. */
    val sealNotes: Boolean,
    val reminderEnabled: Boolean,
    val reminderHour: Int,
    val reminderMinute: Int,
    /** The jar year that has been broken open (0 = none). */
    val openedYear: Int,
    /**
     * Epoch millis of the last settings change. Drive sync is
     * last-write-wins on this value; 0 means "never changed on this
     * device", so a fresh install adopts the synced settings.
     */
    val updatedAt: Long = 0,
    /** Haptic feedback for jar collisions, lid, and extraction. */
    val hapticsEnabled: Boolean = true,
    /** Synthesized jar sounds (rustle, thud, lid, unfold, …). */
    val soundEnabled: Boolean = true,
    /** Calms jar motion/animation for motion-sensitive users. */
    val reducedMotion: Boolean = false,
    /** Render quality mode name: AUTO, HIGH, BALANCED, or LITE. */
    val qualityMode: String = "AUTO",
    /**
     * Appearance preference: SYSTEM, LIGHT, or DARK (v3, additive).
     * Device-local: setters do not bump [updatedAt] and the Drive codec
     * does not carry it, so it never triggers a settings sync.
     */
    val appearanceMode: String = "SYSTEM",
    /** True once the home jar gesture hints have been shown (v3, additive, device-local). */
    val hasSeenJarHints: Boolean = false,
    /** Chosen room backdrop: TEA, LIBRARY or RAINY (v4, device-local). */
    val roomMode: String = "TEA",
    /**
     * Chosen UI theme name (v4.0.2, device-local): TEA_CREAM,
     * NIGHT_LIBRARY, RAINY_SLATE, SAKURA_BLUSH or MATCHA.
     */
    val uiTheme: String = "TEA_CREAM",
    /**
     * Background music loop (v4.0.2). Plays only while the master
     * [soundEnabled] toggle is also on, so the home speaker icon
     * controls music and effects together.
     */
    val musicEnabled: Boolean = true,
    /**
     * Ticked steps in the Drive sync setup guide (v4.0.3,
     * device-local): step ids the user has marked done.
     */
    val driveGuideSteps: Set<String> = emptySet(),
    /**
     * Theme mode (v4.0.4, device-local): AUTO or MANUAL. The key is
     * new in v4.0.4, so every install — new or upgrading, whatever
     * manual theme it had — starts in AUTO and the room changes by
     * itself with time and weather. Picking a manual theme stores
     * MANUAL; picking Auto stores AUTO again.
     */
    val themeMode: String = "AUTO",
    /**
     * Manual weather mood name (v4.0.4, device-local), or "" for
     * automatic weather (live location weather when enabled, else a
     * seasonal default). SUNNY/CLOUDY/RAINY/STORM/SNOW/FOG.
     */
    val weatherMood: String = "",
    /** Live location weather opt-in (v4.0.4, device-local). */
    val locationWeatherEnabled: Boolean = false,
    /**
     * Last live-weather mood name + fetch time (v4.0.4). Only the
     * mood and time are kept — never the location itself — and
     * neither is carried in Drive backup.
     */
    val weatherCachedMood: String = "",
    val weatherUpdatedAt: Long = 0,
    /** Weather ambience sound layer (v4.0.4), under master sound. */
    val weatherSoundEnabled: Boolean = true
) {
    val breakDate: LocalDate
        get() = java.time.Instant.ofEpochMilli(breakDateMillis)
            .atZone(ZoneId.systemDefault()).toLocalDate()
}

class SettingsStore(private val context: Context) {

    private object Keys {
        val BREAK_DATE = longPreferencesKey("break_date_millis")
        val SEAL = booleanPreferencesKey("seal_notes")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val OPENED_YEAR = intPreferencesKey("opened_year")
        val SETTINGS_UPDATED_AT = longPreferencesKey("settings_updated_at")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val QUALITY_MODE = stringPreferencesKey("quality_mode")
        val APPEARANCE_MODE = stringPreferencesKey("appearance_mode")
        val HAS_SEEN_JAR_HINTS = booleanPreferencesKey("has_seen_jar_hints")
        val ROOM_MODE = stringPreferencesKey("room_mode")
        val UI_THEME = stringPreferencesKey("ui_theme")
        val MUSIC_ENABLED = booleanPreferencesKey("music_enabled")
        val DRIVE_GUIDE_STEPS = stringSetPreferencesKey("drive_guide_steps")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WEATHER_MOOD = stringPreferencesKey("weather_mood")
        val LOCATION_WEATHER = booleanPreferencesKey("location_weather_enabled")
        val WEATHER_CACHED_MOOD = stringPreferencesKey("weather_cached_mood")
        val WEATHER_UPDATED_AT = longPreferencesKey("weather_updated_at")
        val WEATHER_SOUND = booleanPreferencesKey("weather_sound_enabled")

        // Drive sync metadata (not part of JarSettings itself).
        val DEVICE_ID = stringPreferencesKey("sync_device_id")
        val LAST_SYNC_AT = longPreferencesKey("sync_last_sync_at")
        val LAST_SYNCED_HASH = stringPreferencesKey("sync_last_synced_hash")
        val DRIVE_FILE_ID = stringPreferencesKey("sync_drive_file_id")
    }

    val settings: Flow<JarSettings> = context.dataStore.data.map { prefs ->
        JarSettings(
            breakDateMillis = prefs[Keys.BREAK_DATE] ?: defaultBreakDateMillis(),
            sealNotes = prefs[Keys.SEAL] ?: false,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: true,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 21,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            openedYear = prefs[Keys.OPENED_YEAR] ?: 0,
            updatedAt = prefs[Keys.SETTINGS_UPDATED_AT] ?: 0,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            qualityMode = prefs[Keys.QUALITY_MODE] ?: "AUTO",
            appearanceMode = prefs[Keys.APPEARANCE_MODE] ?: "SYSTEM",
            hasSeenJarHints = prefs[Keys.HAS_SEEN_JAR_HINTS] ?: false,
            roomMode = prefs[Keys.ROOM_MODE] ?: "TEA",
            uiTheme = prefs[Keys.UI_THEME] ?: "TEA_CREAM",
            musicEnabled = prefs[Keys.MUSIC_ENABLED] ?: true,
            driveGuideSteps = prefs[Keys.DRIVE_GUIDE_STEPS] ?: emptySet(),
            themeMode = prefs[Keys.THEME_MODE] ?: "AUTO",
            weatherMood = prefs[Keys.WEATHER_MOOD] ?: "",
            locationWeatherEnabled = prefs[Keys.LOCATION_WEATHER] ?: false,
            weatherCachedMood = prefs[Keys.WEATHER_CACHED_MOOD] ?: "",
            weatherUpdatedAt = prefs[Keys.WEATHER_UPDATED_AT] ?: 0,
            weatherSoundEnabled = prefs[Keys.WEATHER_SOUND] ?: true
        )
    }

    suspend fun currentSettings(): JarSettings = settings.first()

    suspend fun setBreakDate(millis: Long) =
        context.dataStore.edit {
            it[Keys.BREAK_DATE] = millis
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    suspend fun setSealNotes(value: Boolean) =
        context.dataStore.edit {
            it[Keys.SEAL] = value
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) =
        context.dataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour
            it[Keys.REMINDER_MINUTE] = minute
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    suspend fun setOpenedYear(year: Int) =
        context.dataStore.edit {
            it[Keys.OPENED_YEAR] = year
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    suspend fun setHapticsEnabled(value: Boolean) =
        context.dataStore.edit {
            it[Keys.HAPTICS_ENABLED] = value
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    suspend fun setSoundEnabled(value: Boolean) =
        context.dataStore.edit {
            it[Keys.SOUND_ENABLED] = value
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    suspend fun setReducedMotion(value: Boolean) =
        context.dataStore.edit {
            it[Keys.REDUCED_MOTION] = value
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    /** [mode] is a quality mode name (AUTO/HIGH/BALANCED/LITE); stored normalised. */
    suspend fun setQualityMode(mode: String) =
        context.dataStore.edit {
            it[Keys.QUALITY_MODE] = mode.trim().uppercase().ifBlank { "AUTO" }
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    /** [mode] is SYSTEM, LIGHT, or DARK. Device-local: no sync bump. */
    suspend fun setAppearanceMode(mode: String) =
        context.dataStore.edit {
            it[Keys.APPEARANCE_MODE] =
                mode.trim().uppercase().takeIf { m -> m in setOf("SYSTEM", "LIGHT", "DARK") }
                    ?: "SYSTEM"
        }

    /** [mode] is TEA, LIBRARY or RAINY. Device-local: no sync bump. */
    suspend fun setRoomMode(mode: String) =
        context.dataStore.edit {
            it[Keys.ROOM_MODE] =
                mode.trim().uppercase().takeIf { m -> m in setOf("TEA", "LIBRARY", "RAINY") }
                    ?: "TEA"
        }

    /** [mode] is a JarThemeMode name. Device-local: no sync bump. */
    suspend fun setUiTheme(mode: String) =
        context.dataStore.edit {
            it[Keys.UI_THEME] =
                mode.trim().uppercase().takeIf { m ->
                    m in setOf(
                        "TEA_CREAM", "NIGHT_LIBRARY", "RAINY_SLATE",
                        "SAKURA_BLUSH", "MATCHA"
                    )
                } ?: "TEA_CREAM"
        }

    suspend fun setMusicEnabled(value: Boolean) =
        context.dataStore.edit {
            it[Keys.MUSIC_ENABLED] = value
            it[Keys.SETTINGS_UPDATED_AT] = System.currentTimeMillis()
        }

    /** Ticks/unticks one Drive setup guide step. Device-local: no sync bump. */
    suspend fun setDriveGuideStep(stepId: String, done: Boolean) =
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DRIVE_GUIDE_STEPS] ?: emptySet()
            prefs[Keys.DRIVE_GUIDE_STEPS] =
                if (done) current + stepId else current - stepId
        }

    /** Clears all Drive setup guide ticks. Device-local: no sync bump. */
    suspend fun resetDriveGuideSteps() =
        context.dataStore.edit { it[Keys.DRIVE_GUIDE_STEPS] = emptySet() }

    /** [mode] is AUTO or MANUAL. Device-local: no sync bump. */
    suspend fun setThemeMode(mode: String) =
        context.dataStore.edit {
            it[Keys.THEME_MODE] =
                if (mode.trim().uppercase() == "MANUAL") "MANUAL" else "AUTO"
        }

    /**
     * Manual weather mood name, or "" to hand weather back to
     * automatic. Device-local: no sync bump.
     */
    suspend fun setWeatherMood(mode: String) =
        context.dataStore.edit {
            it[Keys.WEATHER_MOOD] =
                mode.trim().uppercase().takeIf { m ->
                    m in setOf("SUNNY", "CLOUDY", "RAINY", "STORM", "SNOW", "FOG")
                } ?: ""
        }

    suspend fun setLocationWeatherEnabled(value: Boolean) =
        context.dataStore.edit { it[Keys.LOCATION_WEATHER] = value }

    /** Caches a live-weather result: mood + time only, no location. */
    suspend fun cacheWeather(mood: String, at: Long) =
        context.dataStore.edit {
            it[Keys.WEATHER_CACHED_MOOD] = mood
            it[Keys.WEATHER_UPDATED_AT] = at
        }

    suspend fun setWeatherSoundEnabled(value: Boolean) =
        context.dataStore.edit { it[Keys.WEATHER_SOUND] = value }

    /** Device-local: no sync bump. */
    suspend fun setHasSeenJarHints(value: Boolean) =
        context.dataStore.edit { it[Keys.HAS_SEEN_JAR_HINTS] = value }

    /**
     * Applies settings that won the sync merge. Keeps the remote
     * [JarSettings.updatedAt] so the same settings don't bounce back and
     * forth between devices.
     */
    suspend fun applyRemoteSettings(remote: JarSettings) =
        context.dataStore.edit {
            it[Keys.BREAK_DATE] = remote.breakDateMillis
            it[Keys.SEAL] = remote.sealNotes
            it[Keys.REMINDER_ENABLED] = remote.reminderEnabled
            it[Keys.REMINDER_HOUR] = remote.reminderHour
            it[Keys.REMINDER_MINUTE] = remote.reminderMinute
            it[Keys.OPENED_YEAR] = remote.openedYear
            it[Keys.SETTINGS_UPDATED_AT] = remote.updatedAt
            it[Keys.HAPTICS_ENABLED] = remote.hapticsEnabled
            it[Keys.SOUND_ENABLED] = remote.soundEnabled
            it[Keys.REDUCED_MOTION] = remote.reducedMotion
            it[Keys.QUALITY_MODE] = remote.qualityMode
            // appearanceMode / hasSeenJarHints are device-local: untouched.
        }

    // --- Drive sync metadata ---

    /** Stable per-install id, written into every backup. */
    suspend fun deviceId(): String {
        val existing = context.dataStore.data.first()[Keys.DEVICE_ID]
        if (existing != null) return existing
        val created = UUID.randomUUID().toString()
        context.dataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun lastSyncAt(): Long? =
        context.dataStore.data.first()[Keys.LAST_SYNC_AT]

    suspend fun lastSyncedHash(): String? =
        context.dataStore.data.first()[Keys.LAST_SYNCED_HASH]

    suspend fun driveFileId(): String? =
        context.dataStore.data.first()[Keys.DRIVE_FILE_ID]

    suspend fun recordSyncSuccess(hash: String, fileId: String?, at: Long) =
        context.dataStore.edit {
            it[Keys.LAST_SYNCED_HASH] = hash
            it[Keys.LAST_SYNC_AT] = at
            if (fileId != null) it[Keys.DRIVE_FILE_ID] = fileId
        }

    companion object {
        fun defaultBreakDateMillis(): Long {
            val nextJan1 = LocalDate.of(LocalDate.now().year + 1, 1, 1)
            return nextJan1.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
    }
}
