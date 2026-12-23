package com.anonamit.emptyjar.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.ui.glass.FoldedPaperCard
import com.anonamit.emptyjar.ui.glass.PaperCard
import com.anonamit.emptyjar.ui.glass.paperInkColor
import com.anonamit.emptyjar.ui.theme.EJIconSize
import com.anonamit.emptyjar.ui.theme.MemoryTextStyle
import com.anonamit.emptyjar.util.formatNoteDate

/**
 * One memory in the archive (v3): a straight paper slip — quiet date
 * line, serif memory text. Sealed slips are folded paper with a lock
 * and date only; the text and mood never render, so nothing leaks.
 *
 * [tiltDegrees] is kept for API compatibility (Wrapped) and ignored.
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
    val cardModifier = modifier
        .fillMaxWidth()
        .semantics {
            contentDescription = if (sealed) {
                "Sealed slip from $dateLabel"
            } else {
                "Memory from $dateLabel: ${note.text.take(80)}"
            }
        }

    if (sealed) {
        FoldedPaperCard(modifier = cardModifier, onClick = onClick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(EJIconSize.sm)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Sealed",
                        style = MaterialTheme.typography.titleSmall,
                        color = paperInkColor()
                    )
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    PaperCard(modifier = cardModifier, onClick = onClick) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "· ${note.momentKind.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = note.text,
                style = MemoryTextStyle.copy(color = paperInkColor()),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
