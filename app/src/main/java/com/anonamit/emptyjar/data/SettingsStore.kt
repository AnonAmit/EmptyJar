package com.anonamit.emptyjar.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId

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
    val openedYear: Int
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
    }

    val settings: Flow<JarSettings> = context.dataStore.data.map { prefs ->
        JarSettings(
            breakDateMillis = prefs[Keys.BREAK_DATE] ?: defaultBreakDateMillis(),
            sealNotes = prefs[Keys.SEAL] ?: false,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: true,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 21,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            openedYear = prefs[Keys.OPENED_YEAR] ?: 0
        )
    }

    suspend fun setBreakDate(millis: Long) =
        context.dataStore.edit { it[Keys.BREAK_DATE] = millis }

    suspend fun setSealNotes(value: Boolean) =
        context.dataStore.edit { it[Keys.SEAL] = value }

    suspend fun setReminder(enabled: Boolean, hour: Int, minute: Int) =
        context.dataStore.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour
            it[Keys.REMINDER_MINUTE] = minute
        }

    suspend fun setOpenedYear(year: Int) =
        context.dataStore.edit { it[Keys.OPENED_YEAR] = year }

    companion object {
        fun defaultBreakDateMillis(): Long {
            val nextJan1 = LocalDate.of(LocalDate.now().year + 1, 1, 1)
            return nextJan1.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }
    }
}
