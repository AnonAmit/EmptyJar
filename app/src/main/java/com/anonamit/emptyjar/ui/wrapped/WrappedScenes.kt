package com.anonamit.emptyjar.ui.wrapped

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.util.formatNoteDate
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.math.sin

/**
 * Wrapped story scenes. Each scene is a full-screen editorial page:
 * eyebrow, serif headline, one honest visual, one quiet paragraph.
 * Staggered [Reveal]s and counters run when the scene becomes active;
 * reduced motion renders everything settled.
 */
@Composable
fun WrappedSceneContent(
    scene: WrappedScene,
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean,
    breakDateLabel: String?,
    onShare: () -> Unit,
    onReplay: () -> Unit,
    onBack: () -> Unit
) {
    when (scene) {
        WrappedScene.INVITATION ->
            InvitationScene(model, colors, active, reducedMotion, onBack)
        WrappedScene.COVER ->
            CoverScene(model, colors, active, reducedMotion)
        WrappedScene.SINGLE ->
            SingleScene(model, colors, active, reducedMotion)
        WrappedScene.COUNT ->
            CountScene(model, colors, active, reducedMotion)
        WrappedScene.RHYTHM ->
            RhythmScene(model, colors, active, reducedMotion)
        WrappedScene.STREAK ->
            StreakScene(model, colors, active, reducedMotion)
        WrappedScene.WORDS ->
            WordsScene(model, colors, active, reducedMotion)
        WrappedScene.MOOD ->
            MoodScene(model, colors, active, reducedMotion)
        WrappedScene.MEMORIES ->
            MemoriesScene(model, colors, active, reducedMotion)
        WrappedScene.SEALED ->
            SealedScene(model, colors, active, reducedMotion, breakDateLabel)
        WrappedScene.FINALE ->
            FinaleScene(model, colors, active, reducedMotion, onShare, onReplay)
    }
}

@Composable
private fun SceneColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center
    ) { content() }
}

@Composable
private fun Headline(text: String, colors: CeremonyColors, size: Int = 42) {
    Text(
        text,
        style = TextStyle(
            fontFamily = CeremonySerif,
            fontWeight = FontWeight.Bold,
            fontSize = size.sp,
            lineHeight = (size * 1.18f).sp
        ),
        color = colors.text
    )
}

@Composable
private fun Body(text: String, colors: CeremonyColors) {
    Text(
        text,
        style = TextStyle(
            fontFamily = CeremonySans,
            fontSize = 16.sp,
            lineHeight = 24.sp
        ),
        color = colors.secondary
    )
}

/** Frosted-cream card grouping recap rows, like the home status card. */
@Composable
private fun RecapCard(colors: CeremonyColors, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surface.copy(alpha = 0.93f),
        border = BorderStroke(1.dp, colors.hairline),
        shadowElevation = if (colors.dark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) { content() }
    }
}

/**
 * Good/Tough split bar with labelled counts, matching the home status
 * card. Counts are the real kind totals; they always sum to the jar.
 */
@Composable
private fun KindSplit(model: WrappedModel, colors: CeremonyColors) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(colors.barTrack, RoundedCornerShape(5.dp))
        ) {
            if (model.goodCount > 0) {
                Box(
                    Modifier
                        .weight(model.goodCount.toFloat())
                        .height(10.dp)
                        .background(colors.butter, RoundedCornerShape(5.dp))
                )
            }
            if (model.toughCount > 0) {
                Box(
                    Modifier
                        .weight(model.toughCount.toFloat())
                        .height(10.dp)
                        .background(colors.lavender, RoundedCornerShape(5.dp))
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(colors.butter, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(
                "${model.goodCount} Good",
                style = TextStyle(
                    fontFamily = CeremonySerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = colors.text
            )
            Spacer(Modifier.width(22.dp))
            Box(Modifier.size(9.dp).background(colors.lavender, CircleShape))
            Spacer(Modifier.width(7.dp))
            Text(
                "${model.toughCount} Tough",
                style = TextStyle(
                    fontFamily = CeremonySerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                ),
                color = colors.text
            )
        }
    }
}

/**
 * The jar as a quiet line drawing with one dot per slip (capped), filled
 * from the bottom. Deterministic dot placement — no randomness between
 * recompositions. Dots are butter for Good slips and lavender for
 * Tough ones, in the jar's real proportion.
 */
@Composable
fun JarGlyph(
    slipCount: Int,
    colors: CeremonyColors,
    toughCount: Int = 0,
    modifier: Modifier = Modifier,
    active: Boolean = true,
    reducedMotion: Boolean = false
) {
    val fill = remember(slipCount) {
        Animatable(if (reducedMotion) 1f else 0f)
    }
    LaunchedEffect(active, reducedMotion) {
        if (active && fill.value < 1f) {
            if (reducedMotion) fill.snapTo(1f)
            else {
                delay(200)
                fill.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
            }
        }
    }
    val dots = slipCount.coerceIn(0, 72)
    Canvas(modifier = modifier.size(width = 150.dp, height = 190.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 3.5f, cap = StrokeCap.Round)
        // Cork lid
        drawLine(
            if (colors.dark) colors.butter else Color(0xFFA67C52),
            Offset(w * 0.30f, h * 0.055f),
            Offset(w * 0.70f, h * 0.055f),
            strokeWidth = 7f,
            cap = StrokeCap.Round
        )
        // Neck + shoulders + body as one rounded outline
        drawRoundRect(
            color = colors.text,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.80f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            style = stroke
        )
        // Slips: dots settle in the lower jar, level rises with count.
        val level = (slipCount.coerceAtMost(180) / 180f).coerceAtLeast(
            if (slipCount > 0) 0.10f else 0f
        )
        val innerLeft = w * 0.22f
        val innerRight = w * 0.78f
        val innerBottom = h * 0.88f
        val innerTop = innerBottom - (h * 0.66f) * level
        for (i in 0 until dots) {
            val fx = frac(sin(i * 12.9898) * 43758.5453)
            val fy = frac(sin(i * 78.233) * 12543.123)
            val shown = fill.value * dots > i
            if (!shown) continue
            val x = innerLeft + fx * (innerRight - innerLeft)
            val y = innerBottom - fy * (innerBottom - innerTop)
            val toughDots = if (slipCount > 0) {
                (dots * toughCount / slipCount)
            } else 0
            drawCircle(
                color = if (i < toughDots) colors.lavender else colors.butter,
                radius = 4.2f,
                center = Offset(x, y)
            )
        }
    }
}

private fun frac(v: Double): Float = (v - kotlin.math.floor(v)).toFloat()

@Composable
private fun InvitationScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean,
    onBack: () -> Unit
) {
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("EmptyJar Wrapped · ${model.year}", colors) }
        Spacer(Modifier.height(28.dp))
        Reveal(active, 90, reducedMotion) {
            JarGlyph(0, colors, active = active, reducedMotion = reducedMotion)
        }
        Spacer(Modifier.height(30.dp))
        Reveal(active, 180, reducedMotion) {
            Headline("Your jar is empty —\nfor now.", colors)
        }
        Spacer(Modifier.height(16.dp))
        Reveal(active, 270, reducedMotion) {
            Body(
                "Wrapped is the story of the moments you fold away. " +
                    "Drop in your first slip today, and by the end of ${model.year} " +
                    "this page will have a year to tell.",
                colors
            )
        }
        Spacer(Modifier.height(32.dp))
        Reveal(active, 360, reducedMotion) {
            CeremonyPrimaryButton(
                text = "Back to the jar",
                onClick = onBack,
                colors = colors,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CoverScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    val first = model.firstNote
    val last = model.lastNote
    val range = if (first != null && last != null) {
        val zone = ZoneId.systemDefault()
        WrappedData.dateRange(
            Instant.ofEpochMilli(first.createdAt).atZone(zone).toLocalDate(),
            Instant.ofEpochMilli(last.createdAt).atZone(zone).toLocalDate()
        )
    } else ""
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("EmptyJar Wrapped", colors) }
        Spacer(Modifier.height(26.dp))
        Reveal(active, 90, reducedMotion) {
            JarGlyph(model.totalNotes, colors, toughCount = model.toughCount, active = active, reducedMotion = reducedMotion)
        }
        Spacer(Modifier.height(30.dp))
        Reveal(active, 200, reducedMotion) {
            Headline("Your ${model.year},\nfolded slip by slip.", colors, size = 46)
        }
        Spacer(Modifier.height(16.dp))
        Reveal(active, 300, reducedMotion) {
            Body(
                buildString {
                    append(plural(model.totalNotes, "slip"))
                    append(" saved — ${model.goodCount} good, ${model.toughCount} tough")
                    if (range.isNotEmpty()) append(", $range")
                    append(".")
                    if (model.sealed) {
                        append(" The slips are still sealed — this story is told in counts and dates.")
                    }
                },
                colors
            )
        }
    }
}

@Composable
private fun SingleScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    val note = model.singleNote
    SceneColumn {
        Reveal(active, 0, reducedMotion) {
            Eyebrow(
                if (note?.momentKind == MomentKind.TOUGH) {
                    "One tough moment"
                } else {
                    "One good moment"
                },
                colors
            )
        }
        Spacer(Modifier.height(20.dp))
        Reveal(active, 90, reducedMotion) {
            Headline("It starts with\none slip.", colors)
        }
        Spacer(Modifier.height(24.dp))
        if (note != null) {
            Reveal(active, 200, reducedMotion) {
                MemorySlipCard(
                    note = note,
                    colors = colors,
                    excerpt = WrappedData.excerpt(note.text, 320)
                )
            }
            Spacer(Modifier.height(18.dp))
            Reveal(active, 300, reducedMotion) {
                val words = WrappedData.wordCount(note.text)
                Body(
                    "${plural(words, "word")} on ${formatNoteDate(note.createdAt)}. " +
                        "Every full jar in the world started exactly like this.",
                    colors
                )
            }
        }
    }
}

@Composable
private fun CountScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("Moments saved", colors) }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 80, reducedMotion) {
            AnimatedCount(
                target = model.totalNotes,
                active = active,
                reducedMotion = reducedMotion,
                style = TextStyle(
                    fontFamily = CeremonySerif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 104.sp,
                    letterSpacing = (-2).sp
                ),
                color = colors.text
            )
        }
        Reveal(active, 160, reducedMotion) {
            Headline(
                if (model.totalNotes == 1) "slip in the jar" else "slips in the jar",
                colors,
                size = 30
            )
        }
        Spacer(Modifier.height(24.dp))
        Reveal(active, 220, reducedMotion) { KindSplit(model, colors) }
        Spacer(Modifier.height(24.dp))
        Reveal(active, 260, reducedMotion) {
            RecapCard(colors) {
                RecapRow(
                    label = "Days you wrote",
                    value = plural(model.activeDays, "day"),
                    colors = colors
                )
                RecapRow(
                    label = if (model.yearComplete) {
                        "Share of ${model.year}"
                    } else {
                        "Share of the year so far"
                    },
                    value = "${model.activePercent}%",
                    colors = colors
                )
                if (model.busiestDayCount > 1 && model.busiestDay != null) {
                    RecapRow(
                        label = "Busiest day",
                        value = "${plural(model.busiestDayCount, "slip")} · " +
                            WrappedData.dateRange(model.busiestDay, model.busiestDay),
                        colors = colors
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Reveal(active, 360, reducedMotion) {
            Body(
                "On ${model.activePercent}% of " +
                    (if (model.yearComplete) "${model.year}" else "the days so far this year") +
                    ", you found a moment worth writing down.",
                colors
            )
        }
    }
}

@Composable
private fun RhythmScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    val progress = remember(model.monthCounts) {
        Animatable(if (reducedMotion) 1f else 0f)
    }
    LaunchedEffect(active, reducedMotion) {
        if (active && progress.value < 1f) {
            if (reducedMotion) progress.snapTo(1f)
            else {
                delay(220)
                progress.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
            }
        }
    }
    val bestLabel = when (model.bestMonths.size) {
        0 -> ""
        1 -> model.bestMonths.first()
        2 -> "${model.bestMonths[0]} and ${model.bestMonths[1]}"
        else -> model.bestMonths.dropLast(1).joinToString(", ") +
            " and ${model.bestMonths.last()}"
    }
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("The rhythm of your year", colors) }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 90, reducedMotion) {
            Headline(
                if (model.bestMonths.size > 1) "$bestLabel\nshared the lead."
                else "$bestLabel was\nyour fullest month.",
                colors,
                size = 38
            )
        }
        Spacer(Modifier.height(12.dp))
        Reveal(active, 180, reducedMotion) {
            Body(
                "${plural(model.bestMonthCount, "slip")} landed in the jar " +
                    if (model.bestMonths.size > 1) "in each of those months."
                    else "that month.",
                colors
            )
        }
        Spacer(Modifier.height(36.dp))
        Reveal(active, 260, reducedMotion) {
            MonthBars(model, colors, progress.value)
        }
        Spacer(Modifier.height(22.dp))
        Reveal(active, 360, reducedMotion) {
            val quiet = model.monthCounts.count { it == 0 }
            Body(
                when {
                    quiet == 0 -> "Every month of ${model.year} has at least one slip in it."
                    quiet == 1 -> "One month stayed quiet. The jar does not mind."
                    else -> "$quiet months stayed quiet. The jar does not mind."
                },
                colors
            )
        }
    }
}

@Composable
private fun MonthBars(model: WrappedModel, colors: CeremonyColors, progress: Float) {
    val max = model.monthCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
    val maxBarDp = 150f
    Row(
        modifier = Modifier.fillMaxWidth().height(206.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        model.monthCounts.forEachIndexed { index, count ->
            val isBest = count == model.bestMonthCount && count > 0
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                if (count > 0) {
                    Text(
                        "$count",
                        style = TextStyle(
                            fontFamily = CeremonySans,
                            fontWeight = if (isBest) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 11.sp
                        ),
                        color = if (isBest) colors.text else colors.secondary
                    )
                    Spacer(Modifier.height(5.dp))
                }
                val barHeight = if (count == 0) 3f
                else (maxBarDp * count / max * progress).coerceAtLeast(6f)
                Box(
                    Modifier
                        .width(14.dp)
                        .height(barHeight.dp)
                        .background(
                            color = when {
                                isBest -> colors.butter
                                count > 0 -> colors.secondary.copy(alpha = 0.45f)
                                else -> colors.hairline
                            },
                            shape = RoundedCornerShape(4.dp)
                        )
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    WrappedData.monthInitial(index),
                    style = TextStyle(fontFamily = CeremonySans, fontSize = 11.sp),
                    color = colors.secondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreakScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    val range = WrappedData.dateRange(model.longestStreakStart, model.longestStreakEnd)
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("Your longest run", colors) }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 80, reducedMotion) {
            Row(verticalAlignment = Alignment.Bottom) {
                AnimatedCount(
                    target = model.longestStreak,
                    active = active,
                    reducedMotion = reducedMotion,
                    style = TextStyle(
                        fontFamily = CeremonySerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 96.sp,
                        letterSpacing = (-2).sp
                    ),
                    color = colors.text
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    if (model.longestStreak == 1) "day\nin a row" else "days\nin a row",
                    style = TextStyle(
                        fontFamily = CeremonySerif,
                        fontSize = 26.sp,
                        lineHeight = 32.sp
                    ),
                    color = colors.text,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Reveal(active, 180, reducedMotion) {
            Body(
                buildString {
                    if (range.isNotEmpty()) append("$range. ")
                    append("Day after day, a moment made the jar.")
                    when {
                        model.currentStreak >= 2 ->
                            append(" You are on a ${model.currentStreak}-day run right now.")
                        model.currentStreak == 1 ->
                            append(" A new run started today.")
                    }
                },
                colors
            )
        }
        Spacer(Modifier.height(30.dp))
        Reveal(active, 280, reducedMotion) {
            val shown = model.longestStreak.coerceAtMost(42)
            Column {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    repeat(shown) {
                        Box(
                            Modifier
                                .size(11.dp)
                                .background(colors.butter, CircleShape)
                        )
                    }
                }
                if (model.longestStreak > shown) {
                    Spacer(Modifier.height(12.dp))
                    Body("+ ${model.longestStreak - shown} more days in that run.", colors)
                }
            }
        }
    }
}

@Composable
private fun WordsScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("Your year in words", colors) }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 90, reducedMotion) {
            Headline("The words you\nkept returning to.", colors, size = 38)
        }
        Spacer(Modifier.height(30.dp))
        val sizes = listOf(46, 38, 33, 29, 26)
        model.topWords.take(5).forEachIndexed { index, (word, count) ->
            Reveal(active, 200 + index * 110, reducedMotion) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(vertical = 5.dp)
                ) {
                    Text(
                        word,
                        style = TextStyle(
                            fontFamily = CeremonySerif,
                            fontSize = sizes[index].sp,
                            lineHeight = (sizes[index] * 1.15f).sp
                        ),
                        color = if (index == 0) colors.accent else colors.text
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "×$count",
                        style = TextStyle(fontFamily = CeremonySans, fontSize = 14.sp),
                        color = colors.secondary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Reveal(active, 200 + 5 * 110, reducedMotion) {
            Body("Counted across every slip in the jar.", colors)
        }
    }
}

@Composable
private fun MoodScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    val progress = remember(model.moodCounts, model.goodCount, model.toughCount) {
        Animatable(if (reducedMotion) 1f else 0f)
    }
    LaunchedEffect(active, reducedMotion) {
        if (active && progress.value < 1f) {
            if (reducedMotion) progress.snapTo(1f)
            else {
                delay(220)
                progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
            }
        }
    }
    val headline = when {
        model.goodCount > model.toughCount -> "Mostly good days,\nby the look of it."
        model.toughCount > model.goodCount -> "A tougher year,\nhonestly kept."
        model.totalNotes > 0 -> "Good and tough,\nevenly folded."
        else -> "How the year felt."
    }
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("How the year felt", colors) }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 90, reducedMotion) {
            Headline(headline, colors, size = 38)
        }
        Spacer(Modifier.height(30.dp))
        Reveal(active, 200, reducedMotion) {
            Column {
                KindBar(
                    label = "Good",
                    count = model.goodCount,
                    total = model.totalNotes,
                    barColor = colors.butter,
                    progress = progress.value,
                    colors = colors
                )
                KindBar(
                    label = "Tough",
                    count = model.toughCount,
                    total = model.totalNotes,
                    barColor = colors.lavender,
                    progress = progress.value,
                    colors = colors
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Reveal(active, 320, reducedMotion) {
            Body(
                "Share of all ${plural(model.totalNotes, "slip")} in the jar — " +
                    "${model.goodCount} good, ${model.toughCount} tough.",
                colors
            )
        }
        if (model.moodCounts.isNotEmpty()) {
            Spacer(Modifier.height(26.dp))
            Reveal(active, 400, reducedMotion) {
                Column {
                    Eyebrow("Moods you picked", colors)
                    Spacer(Modifier.height(12.dp))
                    model.moodCounts.take(6).forEach { (mood, count) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Text(mood, fontSize = 24.sp, modifier = Modifier.width(44.dp))
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .background(colors.barTrack, RoundedCornerShape(5.dp))
                            ) {
                                val fraction = if (model.moodTaggedCount == 0) 0f
                                else count.toFloat() / model.moodTaggedCount
                                Box(
                                    Modifier
                                        .fillMaxWidth(
                                            (fraction * progress.value).coerceIn(0f, 1f)
                                        )
                                        .height(10.dp)
                                        .background(colors.butter, RoundedCornerShape(5.dp))
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(
                                "${WrappedData.percentOf(count, model.moodTaggedCount)}%",
                                style = TextStyle(
                                    fontFamily = CeremonySans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = colors.text,
                                modifier = Modifier.width(48.dp),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Body(
                        "Share of the ${plural(model.moodTaggedCount, "slip")} " +
                            "where you picked a mood.",
                        colors
                    )
                }
            }
        }
    }
}

@Composable
private fun KindBar(
    label: String,
    count: Int,
    total: Int,
    barColor: Color,
    progress: Float,
    colors: CeremonyColors
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Box(Modifier.size(9.dp).background(barColor, CircleShape))
        Spacer(Modifier.width(9.dp))
        Text(
            label,
            style = TextStyle(
                fontFamily = CeremonySerif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            ),
            color = colors.text,
            modifier = Modifier.width(62.dp)
        )
        Box(
            Modifier
                .weight(1f)
                .height(12.dp)
                .background(colors.barTrack, RoundedCornerShape(6.dp))
        ) {
            val fraction = if (total == 0) 0f else count.toFloat() / total
            Box(
                Modifier
                    .fillMaxWidth((fraction * progress).coerceIn(0f, 1f))
                    .height(12.dp)
                    .background(barColor, RoundedCornerShape(6.dp))
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            "$count · ${WrappedData.percentOf(count, total)}%",
            style = TextStyle(
                fontFamily = CeremonySans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            ),
            color = colors.text,
            modifier = Modifier.width(76.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun MemoriesScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean
) {
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("Memory lane", colors) }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 90, reducedMotion) {
            Headline("A few slips,\nworth rereading.", colors, size = 38)
        }
        Spacer(Modifier.height(26.dp))
        model.highlights.forEachIndexed { index, highlight ->
            Reveal(active, 200 + index * 140, reducedMotion) {
                Column {
                    MemorySlipCard(
                        note = highlight.note,
                        colors = colors,
                        label = highlight.label,
                        excerpt = WrappedData.excerpt(highlight.note.text, 200)
                    )
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
    }
}

@Composable
private fun SealedScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean,
    breakDateLabel: String?
) {
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("Still sealed", colors) }
        Spacer(Modifier.height(24.dp))
        Reveal(active, 90, reducedMotion) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(22.dp))
        Reveal(active, 180, reducedMotion) {
            Headline("The words stay\nin the jar.", colors, size = 40)
        }
        Spacer(Modifier.height(16.dp))
        Reveal(active, 270, reducedMotion) {
            Body(
                buildString {
                    append(
                        "${plural(model.totalNotes, "slip")} " +
                            (if (model.totalNotes == 1) "is" else "are") +
                            " sealed until break day"
                    )
                    if (breakDateLabel != null) append(" — $breakDateLabel")
                    append(
                        ". Wrapped can count them and date them, " +
                            "but it will not peek. That part is yours, on the day."
                    )
                },
                colors
            )
        }
        Spacer(Modifier.height(28.dp))
        Reveal(active, 360, reducedMotion) {
            RecapCard(colors) {
                val first = model.firstNote
                val last = model.lastNote
                if (first != null) {
                    RecapRow("First slip", formatNoteDate(first.createdAt), colors)
                }
                if (last != null && last.uuid != first?.uuid) {
                    RecapRow("Most recent", formatNoteDate(last.createdAt), colors)
                }
                RecapRow("Days you wrote", plural(model.activeDays, "day"), colors)
            }
        }
    }
}

@Composable
private fun FinaleScene(
    model: WrappedModel,
    colors: CeremonyColors,
    active: Boolean,
    reducedMotion: Boolean,
    onShare: () -> Unit,
    onReplay: () -> Unit
) {
    SceneColumn {
        Reveal(active, 0, reducedMotion) { Eyebrow("EmptyJar Wrapped · ${model.year}", colors) }
        Spacer(Modifier.height(20.dp))
        Reveal(active, 90, reducedMotion) {
            Headline("Every moment,\nkept.", colors, size = 40)
        }
        Spacer(Modifier.height(26.dp))
        Reveal(active, 200, reducedMotion) {
            RecapCard(colors) {
                RecapRow("Slips saved", groupedNumber(model.totalNotes), colors)
                RecapRow("Good moments", groupedNumber(model.goodCount), colors)
                RecapRow("Tough moments", groupedNumber(model.toughCount), colors)
                RecapRow("Days you wrote", plural(model.activeDays, "day"), colors)
                if (model.longestStreak >= 2) {
                    RecapRow(
                        "Longest run",
                        plural(model.longestStreak, "day"),
                        colors
                    )
                }
                if (model.bestMonths.isNotEmpty()) {
                    RecapRow(
                        if (model.bestMonths.size > 1) "Fullest months" else "Fullest month",
                        model.bestMonths.joinToString(" · "),
                        colors
                    )
                }
                if (!model.sealed && model.averageWords > 0) {
                    RecapRow(
                        "Average slip",
                        plural(kotlin.math.round(model.averageWords).toInt().coerceAtLeast(1), "word"),
                        colors
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Reveal(active, 300, reducedMotion) {
            Body(
                if (model.sealed) {
                    "Share the card if you like — it carries counts and dates only. " +
                        "Sealed words stay sealed."
                } else {
                    "Share the card, or keep the year to yourself. Either way, " +
                        "the jar keeps every slip."
                },
                colors
            )
        }
        Spacer(Modifier.height(28.dp))
        Reveal(active, 390, reducedMotion) {
            Column {
                CeremonyPrimaryButton(
                    text = "Share your Wrapped",
                    onClick = onShare,
                    colors = colors,
                    icon = Icons.Filled.Share,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Replay,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                    CeremonyGhostButton(
                        text = "Watch again",
                        onClick = onReplay,
                        colors = colors
                    )
                }
            }
        }
    }
}
