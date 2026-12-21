package com.anonamit.emptyjar.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * One paper slip in the jar: a good moment from one day.
 *
 * [uuid] is the note's stable identity across devices (Drive sync merges by
 * uuid, never by the local auto-increment [id]). [updatedAt] drives
 * last-write-wins conflict resolution. A non-null [deletedAt] is a tombstone:
 * the slip is hidden everywhere but kept for a while so the deletion can
 * propagate to other devices.
 */
@Entity(
    tableName = "notes",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(defaultValue = "")
    val uuid: String = UUID.randomUUID().toString(),
    val text: String,
    /** Optional mood emoji, e.g. "😊". */
    val mood: String? = null,
    /** Epoch millis when the note was written. */
    val createdAt: Long,
    /** Epoch millis of the last edit (or deletion). Sync conflict key. */
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = 0,
    /** Epoch millis when the note was deleted, null while it is alive. */
    val deletedAt: Long? = null,
    /** Jar year this note belongs to (the year of [createdAt]). */
    val year: Int
) {
    val isDeleted: Boolean get() = deletedAt != null

    /** The timestamp sync compares: a deletion counts as the latest write. */
    val syncTimestamp: Long get() = maxOf(updatedAt, deletedAt ?: 0L)
}
