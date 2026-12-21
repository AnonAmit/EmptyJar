package com.anonamit.emptyjar.data

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

class NoteRepository(private val dao: NoteDao) {

    fun observeAll(): Flow<List<Note>> = dao.observeAll()

    fun observeYear(year: Int): Flow<List<Note>> = dao.observeYear(year)

    suspend fun getById(id: Long): Note? = dao.getById(id)

    suspend fun addNote(text: String, mood: String?): Long {
        val now = System.currentTimeMillis()
        val year = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).year
        return dao.insert(Note(text = text.trim(), mood = mood, createdAt = now, year = year))
    }

    suspend fun updateNote(note: Note, text: String, mood: String?) {
        dao.update(note.copy(text = text.trim(), mood = mood))
    }

    suspend fun deleteNote(note: Note) = dao.delete(note)
}
