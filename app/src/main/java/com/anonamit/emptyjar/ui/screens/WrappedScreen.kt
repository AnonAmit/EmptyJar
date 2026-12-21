package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassCard
import com.anonamit.emptyjar.ui.glass.GlassMotion
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.glassAccent
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.ui.glass.isGlassDark
import com.anonamit.emptyjar.ui.theme.AmberGlow
import com.anonamit.emptyjar.util.ShareUtils
import com.anonamit.emptyjar.util.formatNoteDate

/**
 * Your Wrapped (Liquid Glass): the same seven stat cards, now as glass
 * panels floating over the ambient scene with a warm light pooled
 * inside each card. The share card bitmap rendering in
 * [ShareUtils.shareWrappedCard] is untouched.
 */
@Composable
fun WrappedScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reducedMotion = settings?.reducedMotion ?: false
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = reducedMotion
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = GlassSpace.screen)
        ) {
            Spacer(Modifier.height(10.dp))
            GlassTopBar(title = "Your Wrapped", onBack = onBack)

            if (stats.totalNotes == 0) {
                Spacer(Modifier.height(24.dp))
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassEnter(reducedMotion = reducedMotion)
                ) {
                    Column {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Nothing to wrap yet.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Drop a few slips in the jar first. Your Wrapped grows with every good day you write down.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return@Column
            }

            val pagerState = rememberPagerState(pageCount = { 7 })
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 16.dp)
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
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(7) { i ->
                    val selected = pagerState.currentPage == i
                    val dotWidth by animateDpAsState(
                        targetValue = if (selected) 22.dp else 8.dp,
                        animationSpec = GlassMotion.sheetSpring(),
                        label = "wrappedDot"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) {
                            glassAccent()
                        } else {
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        },
                        animationSpec = GlassMotion.sheetSpring(),
                        label = "wrappedDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = dotWidth, height = 8.dp)
                            .background(color = dotColor, shape = CircleShape)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            GlassButton(
                text = "Share your Wrapped",
                icon = Icons.Filled.Share,
                onClick = { ShareUtils.shareWrappedCard(context, stats) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(GlassSpace.navClearance))
        }
    }
}

@Composable
private fun WrappedCard(content: @Composable () -> Unit) {
    val dark = isGlassDark()
    GlassCard(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            AmberGlow.copy(alpha = if (dark) 0.16f else 0.28f),
                            Color.Transparent
                        ),
                        radius = 900f
                    )
                )
                .padding(26.dp),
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
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(
            big,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TitleCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "EMPTYJAR WRAPPED",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Your ${stats.year} in\ngood moments",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Swipe through the year you saved, one slip at a time.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        Text(
            "YOUR BEST MONTH",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(
            stats.bestMonthName,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "${stats.bestMonthCount} slips landed in the jar that month.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    val accent = glassAccent()
    val soft = accent.copy(alpha = 0.35f)
    Column {
        Canvas(
            modifier = Modifier.fillMaxWidth().height(120.dp)
        ) {
            val barW = size.width / 12f
            counts.forEachIndexed { i, count ->
                val barH = (count.toFloat() / max) * size.height
                drawRoundRect(
                    color = if (count == max) accent else soft,
                    topLeft = Offset(i * barW + barW * 0.18f, size.height - barH),
                    size = Size(barW * 0.64f, barH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        Text(
            "YOUR YEAR IN WORDS",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(20.dp))
        if (stats.topWords.isEmpty()) {
            Text(
                "Write a little more and your favourite words will show up here.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        } else {
            stats.topWords.take(5).forEach { (word, count) ->
                Text(
                    "$word  ·  $count",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = FontFamily.Serif
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "The words you kept coming back to.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MoodCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "HOW THE YEAR FELT",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(20.dp))
        if (stats.moodCounts.isEmpty()) {
            Text(
                "No moods picked yet. Tap an emoji next time you add a slip.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Average slip: ${stats.averageWords} words. Short and sweet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MemoryLaneCard(stats: JarStats) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "MEMORY LANE",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "One slip, picked at random:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        val memory = stats.memoryLane
        if (memory != null) {
            NoteCard(note = memory, sealed = false, tiltDegrees = -1f)
            Spacer(Modifier.height(16.dp))
            Text(
                "From ${formatNoteDate(memory.createdAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val first = stats.firstNote
        if (first != null && first.id != memory?.id) {
            Spacer(Modifier.height(20.dp))
            Text(
                "And the very first slip of the year:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            NoteCard(note = first, sealed = false, tiltDegrees = 0.8f)
        }
    }
}
