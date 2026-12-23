package com.anonamit.emptyjar.ui

import android.app.Activity
import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anonamit.emptyjar.data.AppDatabase
import com.anonamit.emptyjar.data.JarSettings
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.data.NoteRepository
import com.anonamit.emptyjar.data.SettingsStore
import com.anonamit.emptyjar.data.WeatherFetcher
import com.anonamit.emptyjar.domain.JarStats
import com.anonamit.emptyjar.domain.StatsCalculator
import com.anonamit.emptyjar.notifications.ReminderScheduler
import com.anonamit.emptyjar.sync.SyncManager
import com.anonamit.emptyjar.sync.SyncUiState
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class JarViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NoteRepository(AppDatabase.get(application).noteDao())
    private val settingsStore = SettingsStore(application)
    private val syncManager = SyncManager.get(application)

    val currentYear: Int = LocalDate.now().year

    val notes: StateFlow<List<Note>> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val yearNotes: StateFlow<List<Note>> = repository.observeYear(currentYear)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<JarSettings?> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val stats: StateFlow<JarStats> = yearNotes
        .map { StatsCalculator.compute(it, currentYear) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            StatsCalculator.compute(emptyList(), currentYear)
        )

    /**
     * Set when a memory was just saved from the editor; JarHome collects
     * it and drops the new slip into the jar, then calls [consumeJarDrop].
     * (The old count-rise detection missed drops because Home is disposed
     * while the editor is on top.)
     */
    private val _pendingJarDrop = MutableStateFlow(false)
    val pendingJarDrop: StateFlow<Boolean> = _pendingJarDrop

    fun onMemorySaved() {
        _pendingJarDrop.value = true
    }

    fun consumeJarDrop() {
        _pendingJarDrop.value = false
    }

    /** Google Drive backup state for Settings + the home sync chip. */
    val syncState: StateFlow<SyncUiState> = syncManager.state

    init {
        viewModelScope.launch { syncManager.loadPersistedState() }
        // Seamless sync: refresh from Drive whenever the app opens signed in.
        if (syncManager.state.value.isSignedIn) {
            syncNow()
        }
    }

    fun addNote(text: String, mood: String?) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addNote(text, mood)
            scheduleAutoSync()
        }
    }

    fun updateNote(note: Note, text: String, mood: String?) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.updateNote(note, text, mood)
            scheduleAutoSync()
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            repository.deleteNote(note)
            scheduleAutoSync()
        }
    }

    suspend fun noteById(id: Long): Note? = repository.getById(id)

    fun setBreakDate(millis: Long) {
        viewModelScope.launch {
            settingsStore.setBreakDate(millis)
            scheduleAutoSync()
        }
    }

    fun setSealNotes(value: Boolean) {
        viewModelScope.launch {
            settingsStore.setSealNotes(value)
            scheduleAutoSync()
        }
    }

    fun setHapticsEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsStore.setHapticsEnabled(value)
            scheduleAutoSync()
        }
    }

    fun setSoundEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsStore.setSoundEnabled(value)
            scheduleAutoSync()
        }
    }

    fun setReducedMotion(value: Boolean) {
        viewModelScope.launch {
            settingsStore.setReducedMotion(value)
            scheduleAutoSync()
        }
    }

    /** [mode] is a quality mode name: AUTO, HIGH, BALANCED, or LITE. */
    fun setQualityMode(mode: String) {
        viewModelScope.launch {
            settingsStore.setQualityMode(mode)
            scheduleAutoSync()
        }
    }

    /** Appearance (SYSTEM/LIGHT/DARK). Device-local: no Drive sync. */
    fun setAppearanceMode(mode: String) {
        viewModelScope.launch { settingsStore.setAppearanceMode(mode) }
    }

    /** Room backdrop (TEA/LIBRARY/RAINY). Device-local: no Drive sync. */
    fun setRoomMode(mode: String) {
        viewModelScope.launch { settingsStore.setRoomMode(mode) }
    }

    fun setMusicEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsStore.setMusicEnabled(value)
            scheduleAutoSync()
        }
    }

    /** UI theme (JarThemeMode name). Device-local: no Drive sync. */
    fun setUiTheme(mode: String) {
        viewModelScope.launch { settingsStore.setUiTheme(mode) }
    }

    /** Theme mode AUTO/MANUAL (v4.0.4). Device-local: no Drive sync. */
    fun setThemeMode(mode: String) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    /** Manual weather mood, or "" for automatic. Device-local. */
    fun setWeatherMood(mode: String) {
        viewModelScope.launch { settingsStore.setWeatherMood(mode) }
    }

    fun setWeatherSoundEnabled(value: Boolean) {
        viewModelScope.launch { settingsStore.setWeatherSoundEnabled(value) }
    }

    /**
     * Live location weather opt-in. Enabling fetches right away;
     * disabling just stops future fetches (cached mood is ignored
     * while off). Permission is requested by Settings before this.
     */
    fun setLocationWeatherEnabled(value: Boolean) {
        viewModelScope.launch {
            settingsStore.setLocationWeatherEnabled(value)
            if (value) refreshWeather(force = true)
        }
    }

    /**
     * Refreshes live weather if enabled and stale (>30 min), or
     * [force] after opt-in. Called on every resume; throttled so
     * reopening the app never hammers the network. Any failure
     * keeps the cached/manual/automatic mood — silent by design.
     */
    fun refreshWeather(force: Boolean = false) {
        viewModelScope.launch {
            val s = settingsStore.currentSettings()
            if (!s.locationWeatherEnabled) return@launch
            val stale = System.currentTimeMillis() - s.weatherUpdatedAt >
                30 * 60 * 1000L
            if (!force && !stale) return@launch
            val mood = WeatherFetcher.fetchMood(getApplication())
                ?: return@launch
            settingsStore.cacheWeather(mood.name, System.currentTimeMillis())
        }
    }

    /** Drive setup guide checklist tick. Device-local: no Drive sync. */
    fun setDriveGuideStep(stepId: String, done: Boolean) {
        viewModelScope.launch { settingsStore.setDriveGuideStep(stepId, done) }
    }

    fun resetDriveGuideSteps() {
        viewModelScope.launch { settingsStore.resetDriveGuideSteps() }
    }

    fun markJarHintsSeen() {
        viewModelScope.launch { settingsStore.setHasSeenJarHints(true) }
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.setReminder(enabled, hour, minute)
            applyReminder(enabled, hour, minute)
            scheduleAutoSync()
        }
    }

    /** Marks this year's jar as broken open (also used by the test button). */
    fun breakJar() {
        viewModelScope.launch {
            settingsStore.setOpenedYear(currentYear)
            scheduleAutoSync()
        }
    }

    /** Starts a fresh jar: next break date, jar sealed again. Notes are kept by year. */
    fun startNewJar() {
        viewModelScope.launch {
            settingsStore.setOpenedYear(0)
            settingsStore.setBreakDate(SettingsStore.defaultBreakDateMillis())
            scheduleAutoSync()
        }
    }

    // --- Google Drive backup ---

    fun signInIntent(): Intent = syncManager.signInIntent()

    /** Handles the Google Sign-In activity result. */
    fun onSignInResult(data: Intent?) {
        try {
            GoogleSignIn.getSignedInAccountFromIntent(data)
                .getResult(ApiException::class.java)
            syncManager.refreshAccountState()
            // First sync merges Drive into local data (never wipes it),
            // which is what restores everything on a new phone.
            syncNow()
        } catch (e: ApiException) {
            syncManager.reportSignInError(
                when (e.statusCode) {
                    // DEVELOPER_ERROR: no OAuth client matches this build's
                    // package + signing certificate yet.
                    10 -> "Google Sign-In isn't configured for this build yet."
                    // SIGN_IN_CANCELLED: user backed out; stay quiet.
                    12501 -> null
                    else -> "Sign-in didn't finish (code ${e.statusCode}). Please try again."
                }
            )
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            syncManager.syncNow()
            refreshReminderFromSettings()
        }
    }

    /** Restore from Drive: force a download + merge, ignoring the hash shortcut. */
    fun restoreFromDrive() {
        viewModelScope.launch {
            syncManager.syncNow(force = true)
            refreshReminderFromSettings()
        }
    }

    fun signOut() {
        syncManager.signOut()
    }

    fun consumePendingAuthIntent() {
        syncManager.consumePendingAuthIntent()
    }

    /** After the Google recovery screen (e.g. re-consent) returns. */
    fun onAuthRecoveryResult(resultCode: Int) {
        if (resultCode == Activity.RESULT_OK) syncNow()
    }

    private fun scheduleAutoSync() {
        SyncManager.scheduleAutoSync(getApplication())
    }

    private fun applyReminder(enabled: Boolean, hour: Int, minute: Int) {
        val ctx = getApplication<Application>()
        if (enabled) ReminderScheduler.schedule(ctx, hour, minute)
        else ReminderScheduler.cancel(ctx)
    }

    /** Synced settings may have changed the reminder; re-apply them. */
    private suspend fun refreshReminderFromSettings() {
        val s = settingsStore.settings.first()
        applyReminder(s.reminderEnabled, s.reminderHour, s.reminderMinute)
    }
}
