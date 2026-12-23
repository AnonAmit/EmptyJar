package com.anonamit.emptyjar.domain

import com.anonamit.emptyjar.data.Note
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/** Everything the Wrapped recap needs, computed from real notes. */
data class JarStats(
    val year: Int,
    val totalNotes: Int,
    val activeDays: Int,
    val activePercent: Int,
    val longestStreak: Int,
    val currentStreak: Int,
    val bestMonthName: String,
    val bestMonthCount: Int,
    val monthCounts: List<Int>, // Jan..Dec
    val topWords: List<Pair<String, Int>>,
    val moodCounts: List<Pair<String, Int>>,
    val memoryLane: Note?,
    val firstNote: Note?,
    val busiestDayCount: Int,
    val averageWords: Int
)

object StatsCalculator {

    private val stopWords = setOf(
        "the", "a", "an", "and", "or", "to", "of", "in", "on", "at", "i", "my", "me",
        "we", "it", "is", "was", "were", "for", "with", "very", "so", "today", "got",
        "had", "have", "has", "been", "this", "that", "from", "by", "as", "be", "are",
        "am", "but", "not", "just", "also", "one", "day", "good", "really", "went",
        // common Hinglish filler
        "aaj", "bahut", "tha", "thi", "hai", "mein", "ne", "ka", "ki", "ke", "aur",
        "bhi", "gaya", "gayi", "kiya", "hua", "hui", "mujhe", "mere", "mera"
    )

    fun compute(notes: List<Note>, year: Int): JarStats {
        val zone = ZoneId.systemDefault()
        fun dateOf(note: Note): LocalDate =
            Instant.ofEpochMilli(note.createdAt).atZone(zone).toLocalDate()

        val dates = notes.map { dateOf(it) }.distinct().sorted()
        val activeDays = dates.size
        val daysInYear = if (LocalDate.of(year, 1, 1).isLeapYear) 366 else 365
        val elapsed = minOf(daysInYear, LocalDate.now().dayOfYear.coerceAtLeast(1))
        val activePercent = if (elapsed == 0) 0 else (activeDays * 100 / elapsed)

        // Streaks over consecutive calendar days.
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in dates) {
            run = if (prev != null && d == prev.plusDays(1)) run + 1 else 1
            if (run > longest) longest = run
            prev = d
        }
        val today = LocalDate.now()
        var current = 0
        var cursor = when {
            dates.lastOrNull() == today -> today
            dates.lastOrNull() == today.minusDays(1) -> today.minusDays(1)
            else -> null
        }
        val dateSet = dates.toSet()
        while (cursor != null && cursor in dateSet) {
            current++
            cursor = cursor.minusDays(1)
        }

        val monthCounts = IntArray(12)
        notes.forEach { monthCounts[dateOf(it).monthValue - 1]++ }
        val bestIdx = monthCounts.indices.maxByOrNull { monthCounts[it] } ?: 0
        val bestMonthName = Month.of(bestIdx + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH)

        val wordCounts = mutableMapOf<String, Int>()
        notes.forEach { note ->
            note.text.lowercase()
                .split(Regex("[^\\p{L}\\p{N}]+"))
                .filter { it.length >= 3 && it !in stopWords }
                .forEach { wordCounts[it] = (wordCounts[it] ?: 0) + 1 }
        }
        val topWords = wordCounts.entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key to it.value }

        val moodCounts = notes.mapNotNull { it.mood }
            .filter { !com.anonamit.emptyjar.domain.isEncodedMoment(it) }
            .groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val busiest = notes.groupingBy { dateOf(it) }.eachCount().values.maxOrNull() ?: 0
        val avgWords = if (notes.isEmpty()) 0
        else notes.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } } / notes.size

        return JarStats(
            year = year,
            totalNotes = notes.size,
            activeDays = activeDays,
            activePercent = activePercent,
            longestStreak = longest,
            currentStreak = current,
            bestMonthName = bestMonthName,
            bestMonthCount = monthCounts[bestIdx],
            monthCounts = monthCounts.toList(),
            topWords = topWords,
            moodCounts = moodCounts,
            memoryLane = notes.randomOrNull(),
            firstNote = notes.minByOrNull { it.createdAt },
            busiestDayCount = busiest,
            averageWords = avgWords
        )
    }
}
