package com.anonamit.emptyjar.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One paper slip in the jar: a good moment from one day.
 */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val text: String,
    /** Optional mood emoji, e.g. "😊". */
    val mood: String? = null,
    /** Epoch millis when the note was written. */
    val createdAt: Long,
    /** Jar year this note belongs to (the year of [createdAt]). */
    val year: Int
)
