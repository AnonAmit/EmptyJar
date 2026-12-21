package com.anonamit.emptyjar.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.domain.JarStats
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.NoteCard
import com.anonamit.emptyjar.ui.theme.Amber
import com.anonamit.emptyjar.ui.theme.AmberSoft
import com.anonamit.emptyjar.ui.theme.Cream
import com.anonamit.emptyjar.ui.theme.Ink
import com.anonamit.emptyjar.util.ShareUtils
import com.anonamit.emptyjar.util.formatNoteDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WrappedScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your Wrapped") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            if (stats.totalNotes == 0) {
                Spacer(Modifier.height(40.dp))
                Text(
                    "Nothing to wrap yet.",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Drop a few slips in the jar first. Your Wrapped grows with every good day you write down.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            val pagerState = rememberPagerState(pageCount = { 7 })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp)
            ) { page ->
                WrappedCard {
                    when (page) {
                        0 -> TitleCard(stats)
                        1 -> MomentsCard(stats)
                        2 -> StreakCard(stats)
                        3 -> BestMonthCard(stats)
                        4 -> WordsCard(stats)
                        5 -> MoodCard(stats)
                        else -> MemoryLaneCard(stats)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(7) { i ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (pagerState.currentPage == i) 10.dp else 7.dp)
                            .background(
                                color = if (pagerState.currentPage == i) Amber
                                else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { ShareUtils.shareWrappedCard(context, stats) },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share your Wrapped")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun WrappedCard(content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Cream),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Cream, Color(0xFFFFEFC4), AmberSoft)
                    )
                )
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
private fun CardText(
    title: String,
    big: String,
    body: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(Modifier.height(16.dp))
        Text(
            big,
            style = MaterialTheme.typography.displaySmall,
            color = Ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TitleCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("EMPTYJAR WRAPPED", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(Modifier.height(20.dp))
        Text(
            "Your ${stats.year} in\ngood moments",
            style = MaterialTheme.typography.displaySmall,
            color = Ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Swipe through the year you saved, one slip at a time.",
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MomentsCard(stats: JarStats) {
    CardText(
        title = "GOOD MOMENTS SAVED",
        big = "${stats.totalNotes} slips",
        body = "You wrote on ${stats.activeDays} different days — " +
            "${stats.activePercent}% of the year so far. " +
            "Your busiest day had ${stats.busiestDayCount} good things in it."
    )
}

@Composable
private fun StreakCard(stats: JarStats) {
    CardText(
        title = "YOUR LONGEST RUN",
        big = "${stats.longestStreak} days",
        body = "That is how long you kept finding something good, day after day. " +
            "Right now you are on a ${stats.currentStreak}-day streak."
    )
}

@Composable
private fun BestMonthCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("YOUR BEST MONTH", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(Modifier.height(16.dp))
        Text(stats.bestMonthName, style = MaterialTheme.typography.displaySmall, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(
            "${stats.bestMonthCount} slips landed in the jar that month.",
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        MonthBars(stats.monthCounts)
    }
}

@Composable
private fun MonthBars(counts: List<Int>) {
    val max = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
    val labels = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
    Column {
        Canvas(
            modifier = Modifier.fillMaxWidth().height(120.dp)
        ) {
            val barW = size.width / 12f
            counts.forEachIndexed { i, count ->
                val barH = (count.toFloat() / max) * size.height
                drawRoundRect(
                    color = if (count == max) Amber else AmberSoft,
                    topLeft = Offset(i * barW + barW * 0.18f, size.height - barH),
                    size = Size(barW * 0.64f, barH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun WordsCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("YOUR YEAR IN WORDS", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(Modifier.height(20.dp))
        if (stats.topWords.isEmpty()) {
            Text(
                "Write a little more and your favourite words will show up here.",
                style = MaterialTheme.typography.bodyLarge,
                color = Ink,
                textAlign = TextAlign.Center
            )
        } else {
            stats.topWords.take(5).forEach { (word, count) ->
                Text(
                    "$word  ·  $count",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Serif
                    ),
                    color = Ink
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "The words you kept coming back to.",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink
            )
        }
    }
}

@Composable
private fun MoodCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("HOW THE YEAR FELT", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(Modifier.height(20.dp))
        if (stats.moodCounts.isEmpty()) {
            Text(
                "No moods picked yet. Tap an emoji next time you add a slip.",
                style = MaterialTheme.typography.bodyLarge,
                color = Ink,
                textAlign = TextAlign.Center
            )
        } else {
            val total = stats.moodCounts.sumOf { it.second }.coerceAtLeast(1)
            stats.moodCounts.take(5).forEach { (mood, count) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mood, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "${count * 100 / total}%  ·  $count slips",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Ink
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Average slip: ${stats.averageWords} words. Short and sweet.",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink
        )
    }
}

@Composable
private fun MemoryLaneCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("MEMORY LANE", style = MaterialTheme.typography.labelLarge, color = Ink)
        Spacer(Modifier.height(16.dp))
        Text(
            "One slip, picked at random:",
            style = MaterialTheme.typography.bodyMedium,
            color = Ink
        )
        Spacer(Modifier.height(16.dp))
        val memory = stats.memoryLane
        if (memory != null) {
            NoteCard(note = memory, sealed = false, tiltDegrees = -1f)
            Spacer(Modifier.height(16.dp))
            Text(
                "From ${formatNoteDate(memory.createdAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = Ink
            )
        }
        val first = stats.firstNote
        if (first != null && first.id != memory?.id) {
            Spacer(Modifier.height(20.dp))
            Text(
                "And the very first slip of the year:",
                style = MaterialTheme.typography.bodyMedium,
                color = Ink
            )
            Spacer(Modifier.height(10.dp))
            NoteCard(note = first, sealed = false, tiltDegrees = 0.8f)
        }
    }
}
