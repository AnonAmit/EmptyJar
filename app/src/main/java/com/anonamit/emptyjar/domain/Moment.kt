package com.anonamit.emptyjar.domain

import com.anonamit.emptyjar.data.Note

/**
 * Moment kind + paper choice (v4), stored inside the existing
 * [Note.mood] column so no Room migration is needed and old backups
 * keep restoring: `"good:0"`, `"tough:2"`, … where the number is the
 * paper colour index (0..7 since v4.0.2; indices 0..2 keep their
 * original colours, so old notes and Drive backups read unchanged).
 * Legacy notes (null mood or an emoji mood
 * from v3) read as Good moments, which is what they were.
 */
enum class MomentKind(val label: String) {
    GOOD("Good"),
    TOUGH("Tough")
}

const val PAPER_CHOICES = 8

fun encodeMoment(kind: MomentKind, paperIndex: Int): String =
    "${kind.name.lowercase()}:${paperIndex.coerceIn(0, PAPER_CHOICES - 1)}"

val Note.momentKind: MomentKind
    get() = if (mood?.startsWith("tough") == true) MomentKind.TOUGH else MomentKind.GOOD

val Note.paperIndex: Int
    get() {
        val encoded = mood?.substringAfter(':', "")?.toIntOrNull()
        if (encoded != null) return encoded.coerceIn(0, PAPER_CHOICES - 1)
        // Legacy slip: derive a stable paper from its identity.
        // Kept at the original three so pre-v4 slips keep their colour.
        return ((uuid.hashCode() % 3) + 3) % 3
    }

/** True when [mood] is a v4 encoded moment rather than a legacy emoji. */
fun isEncodedMoment(mood: String?): Boolean =
    mood != null && (mood.startsWith("good") || mood.startsWith("tough"))

/** Human label for exports: "Good", "Tough", or the legacy emoji. */
fun momentLabel(note: Note): String =
    if (isEncodedMoment(note.mood)) note.momentKind.label else note.mood.orEmpty()
