package com.anonamit.emptyjar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE year = :year AND deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeYear(year: Int): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id AND deletedAt IS NULL")
    suspend fun getById(id: Long): Note?

    @Insert
    suspend fun insert(note: Note): Long

    @Update
    suspend fun update(note: Note)

    /** Soft delete: keep a tombstone so the deletion syncs to other devices. */
    @Query("UPDATE notes SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    // --- Sync queries (include tombstones) ---

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    suspend fun getAllIncludingDeleted(): List<Note>

    @Query("SELECT * FROM notes WHERE uuid = :uuid")
    suspend fun getByUuid(uuid: String): Note?

    /** Hard-remove tombstones older than [cutoff] (epoch millis). */
    @Query("DELETE FROM notes WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun purgeTombstones(cutoff: Long)
}
