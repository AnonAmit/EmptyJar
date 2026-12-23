package com.anonamit.emptyjar.ui.wrapped

import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.JarStats
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.momentKind
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Honest, presentation-ready Wrapped data derived from the real notes.
 *
 * [JarStats] (domain) remains the source for totals, top words and mood
 * counts. This layer recomputes the pieces the story needs precisely —
 * rounded percentages with a stated denominator, the longest streak's
 * actual date range, tie-aware best months, deterministic memory
 * highlights (JarStats.memoryLane is random per recompute, which would
 * reshuffle mid-story) — straight from note timestamps. Nothing here is
 * estimated or invented; scenes that the data cannot support are omitted
 * by [WrappedModel.scenes] instead of padded.
 */
enum class WrappedScene {
    INVITATION, COVER, SINGLE, COUNT, RHYTHM, STREAK, WORDS, MOOD, MEMORIES, SEALED, FINALE
}

data class MemoryHighlight(val label: String, val note: Note)

data class WrappedModel(
    val year: Int,
    val totalNotes: Int,
    /** Slips folded as Good (legacy notes read as Good, as on home). */
    val goodCount: Int,
    /** Slips folded as Tough. goodCount + toughCount == totalNotes. */
    val toughCount: Int,
    val activeDays: Int,
    /** Days of [year] that have elapsed (full year once it is over). */
    val elapsedDays: Int,
    /** Rounded share of elapsed days with a slip, 0..100. */
    val activePercent: Int,
    val yearComplete: Boolean,
    val monthCounts: List<Int>,
    /** Month names tied at the highest count (empty when no notes). */
    val bestMonths: List<String>,
    val bestMonthCount: Int,
    val longestStreak: Int,
    val longestStreakStart: LocalDate?,
    val longestStreakEnd: LocalDate?,
    val currentStreak: Int,
    val busiestDay: LocalDate?,
    val busiestDayCount: Int,
    val firstNote: Note?,
    val lastNote: Note?,
    /** Only meaningful when unsealed; empty otherwise. */
    val topWords: List<Pair<String, Int>>,
    /** Only meaningful when unsealed; empty otherwise. */
    val moodCounts: List<Pair<String, Int>>,
    val moodTaggedCount: Int,
    val averageWords: Double,
    val highlights: List<MemoryHighlight>,
    val sealed: Boolean,
    val scenes: List<WrappedScene>
) {
    val singleNote: Note? get() = if (totalNotes == 1) firstNote else null
}

object WrappedData {

    fun build(
        notes: List<Note>,
        stats: JarStats,
        sealed: Boolean,
        today: LocalDate = LocalDate.now()
    ): WrappedModel {
        val zone = ZoneId.systemDefault()
        fun dateOf(note: Note): LocalDate =
            Instant.ofEpochMilli(note.createdAt).atZone(zone).toLocalDate()

        val sorted = notes.sortedBy { it.createdAt }
        val dates = sorted.map { dateOf(it) }.distinct().sorted()
        val activeDays = dates.size

        val daysInYear = if (LocalDate.of(stats.year, 1, 1).isLeapYear) 366 else 365
        val yearComplete = today.year > stats.year ||
            (today.year == stats.year && today.dayOfYear >= daysInYear)
        val elapsedDays = when {
            today.year > stats.year -> daysInYear
            today.year == stats.year -> today.dayOfYear.coerceIn(1, daysInYear)
            else -> 0
        }
        val activePercent = if (elapsedDays == 0) 0
        else ((activeDays * 100.0) / elapsedDays).roundToInt().coerceIn(0, 100)

        val monthCounts = IntArray(12)
        sorted.forEach { monthCounts[dateOf(it).monthValue - 1]++ }
        val bestMonthCount = monthCounts.maxOrNull() ?: 0
        val bestMonths = if (bestMonthCount == 0) emptyList()
        else monthCounts.indices
            .filter { monthCounts[it] == bestMonthCount }
            .map { Month.of(it + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH) }

        // Longest run of consecutive days, with its real date range.
        var longest = 0
        var longestStart: LocalDate? = null
        var longestEnd: LocalDate? = null
        var run = 0
        var runStart: LocalDate? = null
        var prev: LocalDate? = null
        for (d in dates) {
            if (prev != null && d == prev.plusDays(1)) {
                run++
            } else {
                run = 1
                runStart = d
            }
            if (run > longest) {
                longest = run
                longestStart = runStart
                longestEnd = d
            }
            prev = d
        }

        val byDay = sorted.groupingBy { dateOf(it) }.eachCount()
        val busiest = byDay.entries.maxWithOrNull(
            compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key }
        )

        val averageWords = if (sorted.isEmpty()) 0.0
        else sorted.sumOf { wordCount(it.text) }.toDouble() / sorted.size

        // Deterministic highlights: first, longest (earliest on ties), latest.
        val highlights = if (sealed || sorted.isEmpty()) emptyList() else {
            val first = sorted.first()
            val last = sorted.last()
            val longestNote = sorted.maxWithOrNull(
                compareBy<Note> { it.text.trim().length }.thenBy { -it.createdAt }
            )
            val picked = mutableListOf<MemoryHighlight>()
            val seen = mutableSetOf<String>()
            fun add(label: String, note: Note?) {
                if (note != null && seen.add(note.uuid)) {
                    picked += MemoryHighlight(label, note)
                }
            }
            add("Where it began", first)
            add("The longest slip", longestNote)
            add("The most recent", last)
            picked
        }

        val topWords = if (sealed) emptyList() else stats.topWords
        val moodCounts = if (sealed) emptyList() else stats.moodCounts
        val moodTagged = moodCounts.sumOf { it.second }

        val goodCount = sorted.count { it.momentKind == MomentKind.GOOD }
        val toughCount = sorted.size - goodCount

        val scenes = buildScenes(
            total = sorted.size,
            goodCount = goodCount,
            toughCount = toughCount,
            sealed = sealed,
            longestStreak = longest,
            currentStreak = stats.currentStreak,
            topWords = topWords,
            moodTagged = moodTagged
        )

        return WrappedModel(
            year = stats.year,
            totalNotes = sorted.size,
            goodCount = goodCount,
            toughCount = toughCount,
            activeDays = activeDays,
            elapsedDays = elapsedDays,
            activePercent = activePercent,
            yearComplete = yearComplete,
            monthCounts = monthCounts.toList(),
            bestMonths = bestMonths,
            bestMonthCount = bestMonthCount,
            longestStreak = longest,
            longestStreakStart = longestStart,
            longestStreakEnd = longestEnd,
            currentStreak = stats.currentStreak,
            busiestDay = busiest?.key,
            busiestDayCount = busiest?.value ?: 0,
            firstNote = sorted.firstOrNull(),
            lastNote = sorted.lastOrNull(),
            topWords = topWords,
            moodCounts = moodCounts,
            moodTaggedCount = moodTagged,
            averageWords = averageWords,
            highlights = highlights,
            sealed = sealed,
            scenes = scenes
        )
    }

    private fun buildScenes(
        total: Int,
        goodCount: Int,
        toughCount: Int,
        sealed: Boolean,
        longestStreak: Int,
        currentStreak: Int,
        topWords: List<Pair<String, Int>>,
        moodTagged: Int
    ): List<WrappedScene> = when {
        total == 0 -> listOf(WrappedScene.INVITATION)
        total == 1 -> listOf(
            WrappedScene.COVER,
            if (sealed) WrappedScene.SEALED else WrappedScene.SINGLE,
            WrappedScene.FINALE
        )
        else -> buildList {
            add(WrappedScene.COVER)
            add(WrappedScene.COUNT)
            add(WrappedScene.RHYTHM)
            // A 1-day "streak" is not a story; COUNT already covers active days.
            if (longestStreak >= 2 || currentStreak >= 2) add(WrappedScene.STREAK)
            // "Words you kept coming back to" requires an actual repeat.
            if (!sealed && topWords.firstOrNull()?.second?.let { it >= 2 } == true) {
                add(WrappedScene.WORDS)
            }
            // A distribution needs both kinds present (or two legacy
            // mood-tagged slips) to mean anything.
            if (!sealed && (moodTagged >= 2 || (goodCount > 0 && toughCount > 0))) {
                add(WrappedScene.MOOD)
            }
            add(if (sealed) WrappedScene.SEALED else WrappedScene.MEMORIES)
            add(WrappedScene.FINALE)
        }
    }

    fun wordCount(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    /** Clean excerpt: whitespace collapsed, cut at a word boundary. */
    fun excerpt(text: String, maxChars: Int = 240): String {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.length <= maxChars) return clean
        val cut = clean.take(maxChars)
        val boundary = cut.lastIndexOf(' ')
        return (if (boundary > maxChars / 2) cut.take(boundary) else cut).trimEnd() + "…"
    }

    /** "3 Jan – 9 Jan 2026", "3 Jan 2026", or "" when unknown. */
    fun dateRange(start: LocalDate?, end: LocalDate?): String {
        if (start == null || end == null) return ""
        val dayMonth = java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        val full = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
        return when {
            start == end -> start.format(full)
            start.year == end.year ->
                "${start.format(dayMonth)} – ${end.format(full)}"
            else -> "${start.format(full)} – ${end.format(full)}"
        }
    }

    fun monthInitial(index: Int): String =
        Month.of(index + 1).getDisplayName(TextStyle.NARROW, Locale.ENGLISH)

    /** Rounded share, e.g. mood distribution percentages. */
    fun percentOf(part: Int, whole: Int): Int =
        if (whole <= 0) 0 else ((part * 100.0) / whole).roundToInt().coerceIn(0, 100)
}
