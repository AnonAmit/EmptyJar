package com.anonamit.emptyjar.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anonamit.emptyjar.data.AppDatabase
import com.anonamit.emptyjar.data.JarSettings
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.data.NoteRepository
import com.anonamit.emptyjar.data.SettingsStore
import com.anonamit.emptyjar.domain.JarStats
import com.anonamit.emptyjar.domain.StatsCalculator
import com.anonamit.emptyjar.notifications.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class JarViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NoteRepository(AppDatabase.get(application).noteDao())
    private val settingsStore = SettingsStore(application)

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

    fun addNote(text: String, mood: String?) {
        if (text.isBlank()) return
        viewModelScope.launch { repository.addNote(text, mood) }
    }

    fun updateNote(note: Note, text: String, mood: String?) {
        if (text.isBlank()) return
        viewModelScope.launch { repository.updateNote(note, text, mood) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { repository.deleteNote(note) }
    }

    suspend fun noteById(id: Long): Note? = repository.getById(id)

    fun setBreakDate(millis: Long) {
        viewModelScope.launch { settingsStore.setBreakDate(millis) }
    }

    fun setSealNotes(value: Boolean) {
        viewModelScope.launch { settingsStore.setSealNotes(value) }
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsStore.setReminder(enabled, hour, minute)
            val ctx = getApplication<Application>()
            if (enabled) ReminderScheduler.schedule(ctx, hour, minute)
            else ReminderScheduler.cancel(ctx)
        }
    }

    /** Marks this year's jar as broken open (also used by the test button). */
    fun breakJar() {
        viewModelScope.launch { settingsStore.setOpenedYear(currentYear) }
    }

    /** Starts a fresh jar: next break date, jar sealed again. Notes are kept by year. */
    fun startNewJar() {
        viewModelScope.launch {
            settingsStore.setOpenedYear(0)
            settingsStore.setBreakDate(SettingsStore.defaultBreakDateMillis())
        }
    }
}
