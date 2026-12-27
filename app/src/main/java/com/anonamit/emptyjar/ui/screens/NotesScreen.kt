package com.anonamit.emptyjar.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.domain.paperIndex
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.domain.fontIndex
import com.anonamit.emptyjar.domain.inkIndex
import com.anonamit.emptyjar.ui.moment.PaperInkMuted
import com.anonamit.emptyjar.ui.moment.inkColor
import com.anonamit.emptyjar.ui.moment.noteFontStyle
import com.anonamit.emptyjar.ui.moment.LocalUiPalette
import com.anonamit.emptyjar.ui.moment.SerifDisplay
import com.anonamit.emptyjar.ui.moment.SerifHeading
import com.anonamit.emptyjar.ui.moment.TinyCaps
import com.anonamit.emptyjar.ui.moment.UnfoldOverlay
import com.anonamit.emptyjar.ui.moment.accent
import com.anonamit.emptyjar.ui.moment.dayPartLabel
import com.anonamit.emptyjar.ui.moment.formatMomentDay
import com.anonamit.emptyjar.ui.moment.formatMomentTime
import com.anonamit.emptyjar.ui.moment.paperColor
import com.anonamit.emptyjar.ui.theme.EJSpace
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class LedgerFilter(val label: String) {
    ALL("All"), GOOD("Good"), TOUGH("Tough")
}

/**
 * Day Ledger (v4): search, All/Good/Tough pills, day groups with
 * pastel folded-corner cards. Tapping a card unfolds it over the
 * scene. Sealed slips stay folded — no text, no kind, no preview.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    viewModel: JarViewModel,
    onOpenNote: (Long) -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LedgerFilter.ALL) }
    var unfoldIndex by remember { mutableStateOf<Int?>(null) }
    val reducedMotion = settings?.reducedMotion ?: false

    val sealed = (settings?.sealNotes == true) &&
        settings?.openedYear != viewModel.currentYear &&
        LocalDate.now().isBefore(settings?.breakDate ?: LocalDate.MAX)

    fun isSealed(note: Note): Boolean = sealed && note.year == viewModel.currentYear

    val filtered = remember(notes, query, filter, sealed) {
        notes.filter { note ->
            val kindOk = sealed || when (filter) {
                LedgerFilter.ALL -> true
                LedgerFilter.GOOD -> note.momentKind == MomentKind.GOOD
                LedgerFilter.TOUGH -> note.momentKind == MomentKind.TOUGH
            }
            val queryOk = query.isBlank() || sealed ||
                note.text.contains(query, ignoreCase = true)
            kindOk && queryOk
        }
    }

    val today = LocalDate.now()
    val grouped = remember(filtered) {
        filtered.groupBy { note ->
            val day = Instant.ofEpochMilli(note.createdAt)
                .atZone(ZoneId.systemDefault()).toLocalDate()
            when (day) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> formatMomentDay(note.createdAt)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = EJSpace.screen)
        ) {
            Spacer(Modifier.height(14.dp))
            Text(
                "Day Ledger",
                style = SerifDisplay.copy(fontSize = 34.sp),
                color = LocalUiPalette.current.ink
            )
            Text(
                "${notes.size} " + if (notes.size == 1) "moment folded in" else "moments folded in",
                style = SerifHeading.copy(fontSize = 14.sp),
                color = LocalUiPalette.current.muted
            )

            Spacer(Modifier.height(16.dp))

            // Search.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (sealed) 0.55f else 1f)
                    .shadow(4.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(LocalUiPalette.current.surface.copy(alpha = 0.92f))
                    .padding(start = 16.dp, end = 6.dp)
            ) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = null,
                    tint = LocalUiPalette.current.muted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        enabled = !sealed,
                        textStyle = SerifHeading.copy(
                            fontSize = 16.sp,
                            color = LocalUiPalette.current.ink
                        ),
                        cursorBrush = SolidColor(LocalUiPalette.current.ink),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = "Search your moments" },
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text(
                                        "Search moments…",
                                        style = SerifHeading.copy(fontSize = 16.sp),
                                        color = LocalUiPalette.current.muted.copy(alpha = 0.8f)
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = LocalUiPalette.current.muted
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // All / Good / Tough filter pills.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerFilter.entries.forEach { entry ->
                    val selected = filter == entry
                    val dot = when (entry) {
                        LedgerFilter.ALL -> null
                        LedgerFilter.GOOD -> MomentKind.GOOD
                        LedgerFilter.TOUGH -> MomentKind.TOUGH
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) LocalUiPalette.current.primary
                                else LocalUiPalette.current.surface.copy(alpha = 0.9f)
                            )
                            .clickable(role = Role.Button) { filter = entry }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        if (dot != null) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(dot.accent())
                            )
                            Spacer(Modifier.width(7.dp))
                        }
                        Text(
                            entry.label,
                            style = SerifHeading.copy(fontSize = 14.sp),
                            color = if (selected) {
                                LocalUiPalette.current.onPrimary
                            } else {
                                LocalUiPalette.current.secondary
                            }
                        )
                    }
                }
            }

            if (sealed) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        tint = LocalUiPalette.current.muted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Your jar is sealed. Slips unfold when you break it.",
                        style = SerifHeading.copy(fontSize = 13.sp),
                        color = LocalUiPalette.current.muted
                    )
                }
            }

            if (filtered.isEmpty()) {
                EmptyLedger(searching = notes.isNotEmpty())
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        top = 14.dp,
                        bottom = EJSpace.navClearance
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    grouped.forEach { (day, dayNotes) ->
                        stickyHeader(key = "header-$day") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LocalUiPalette.current.background.copy(alpha = 0.92f))
                                    .padding(top = 12.dp, bottom = 6.dp)
                            ) {
                                Text(
                                    day,
                                    style = SerifHeading.copy(fontSize = 19.sp),
                                    color = LocalUiPalette.current.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${dayNotes.size}",
                                    style = TinyCaps,
                                    color = LocalUiPalette.current.muted
                                )
                            }
                        }
                        items(dayNotes, key = { it.id }) { note ->
                            LedgerCard(
                                note = note,
                                sealed = isSealed(note),
                                modifier = Modifier.animateItem(),
                                onClick = {
                                    if (!isSealed(note)) {
                                        unfoldIndex = filtered.indexOfFirst {
                                            it.id == note.id
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        UnfoldOverlay(
            notes = filtered,
            index = unfoldIndex ?: 0,
            visible = unfoldIndex != null,
            onIndexChange = { unfoldIndex = it },
            onRefold = { unfoldIndex = null },
            onOpenDetail = { id ->
                unfoldIndex = null
                onOpenNote(id)
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun LedgerCard(
    note: Note,
    sealed: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val kind = note.momentKind
    val tilt = remember(note.id) { ((note.id % 5) - 2) * 0.35f }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .rotate(tilt)
            .shadow(6.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(
                paperColor(kind, note.paperIndex)
                    .let { if (sealed) it.copy(alpha = 0.82f) else it }
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp)
    ) {
        Canvas(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(26.dp)
        ) {
            val fold = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(fold, Color.Black.copy(alpha = 0.12f))
            drawLine(
                Color.Black.copy(alpha = 0.15f),
                Offset(0f, 0f), Offset(size.width, size.height),
                strokeWidth = 2f
            )
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (sealed) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        tint = PaperInkMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "SEALED",
                        style = TinyCaps,
                        color = PaperInkMuted
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(kind.accent())
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        kind.label.uppercase(),
                        style = TinyCaps,
                        color = PaperInkMuted
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "${formatMomentTime(note.createdAt)} · ${dayPartLabel(note.createdAt)}",
                    style = SerifHeading.copy(fontSize = 12.sp),
                    color = PaperInkMuted
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (sealed) "Folded away until break day." else note.text,
                style = noteFontStyle(note.fontIndex)
                    .copy(fontSize = 20.sp, lineHeight = 27.sp),
                color = inkColor(note.inkIndex),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyLedger(searching: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 72.dp, start = 32.dp, end = 32.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(LocalUiPalette.current.surface.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (searching) Icons.Filled.Search else Icons.Filled.StickyNote2,
                contentDescription = null,
                tint = LocalUiPalette.current.muted,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (searching) "No moments match" else "Nothing in the jar yet",
            style = SerifHeading,
            color = LocalUiPalette.current.ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (searching) {
                "Try a different word or filter."
            } else {
                "Fold your first moment in from the jar."
            },
            style = SerifHeading.copy(fontSize = 14.sp),
            color = LocalUiPalette.current.muted,
            textAlign = TextAlign.Center
        )
    }
}
