package com.anonamit.emptyjar.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.ui.glass.PaperCard
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.util.formatNoteDate

/**
 * A note rendered like a paper slip pulled from the jar (Liquid Glass
 * redesign): warm paper with ruled lines, a slight hand-placed tilt,
 * serif ink, and a soft staggered entrance. Sealed slips stay frosted
 * behind a lock until break day.
 */
@Composable
fun NoteCard(
    note: Note,
    sealed: Boolean,
    modifier: Modifier = Modifier,
    tiltDegrees: Float = 0f,
    onClick: () -> Unit = {}
) {
    val dateLabel = formatNoteDate(note.createdAt)
    PaperCard(
        modifier = modifier
            .fillMaxWidth()
            .glassEnter(delayMillis = ((note.id % 6).toInt()) * 45)
            .semantics {
                contentDescription = if (sealed) {
                    "Sealed slip from $dateLabel"
                } else {
                    "Slip from $dateLabel: ${note.text.take(80)}"
                }
            },
        tiltDegrees = tiltDegrees,
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 18.dp,
            vertical = 14.dp
        )
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!note.mood.isNullOrBlank() && !sealed) {
                    Text(text = note.mood, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sealed) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Sealed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = if (sealed) {
                    "Sealed in the jar. You will read this when you break it."
                } else {
                    note.text
                },
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                color = if (sealed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}
