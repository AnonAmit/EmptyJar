package com.anonamit.emptyjar.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val noteDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
private val monthFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
private val shortFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

fun formatNoteDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        .format(noteDateFormat)

fun formatMonth(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        .format(monthFormat)

fun formatShortDate(date: LocalDate): String = date.format(shortFormat)

fun daysUntil(date: LocalDate): Long =
    ChronoUnit.DAYS.between(LocalDate.now(), date)

private val syncTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

/** Friendly "last synced" label: "just now", "5 min ago", or a date. */
fun formatLastSync(epochMillis: Long): String {
    val diffMs = System.currentTimeMillis() - epochMillis
    val minutes = diffMs / 60_000
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 60 * 24 -> "${minutes / 60} hr ago"
        else -> Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault()).format(syncTimeFormat)
    }
}
