package com.anonamit.emptyjar.data

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

class NoteRepository(private val dao: NoteDao) {

    fun observeAll(): Flow<List<Note>> = dao.observeAll()

    fun observeYear(year: Int): Flow<List<Note>> = dao.observeYear(year)

    suspend fun getById(id: Long): Note? = dao.getById(id)

    suspend fun addNote(text: String, mood: String?): Long {
        val now = System.currentTimeMillis()
        val year = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).year
        return dao.insert(
            Note(
                uuid = UUID.randomUUID().toString(),
                text = text.trim(),
                mood = mood,
                createdAt = now,
                updatedAt = now,
                year = year
            )
        )
    }

    suspend fun updateNote(note: Note, text: String, mood: String?) {
        dao.update(
            note.copy(
                text = text.trim(),
                mood = mood,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /** Soft delete: the tombstone syncs the deletion to other devices. */
    suspend fun deleteNote(note: Note) {
        dao.softDelete(note.id, System.currentTimeMillis())
    }

    // --- Sync support ---

    /** Every note including tombstones, for backup/merge. */
    suspend fun allForSync(): List<Note> = dao.getAllIncludingDeleted()

    suspend fun getByUuid(uuid: String): Note? = dao.getByUuid(uuid)

    /**
     * Writes a merged sync winner: updates the local row with the same uuid
     * (keeping its local id) or inserts a new row.
     */
    suspend fun upsertFromSync(note: Note) {
        val existing = dao.getByUuid(note.uuid)
        if (existing == null) {
            dao.insert(note.copy(id = 0))
        } else {
            dao.update(note.copy(id = existing.id))
        }
    }

    /** Hard-remove tombstones older than [cutoff] (epoch millis). */
    suspend fun purgeTombstones(cutoff: Long) = dao.purgeTombstones(cutoff)
}
