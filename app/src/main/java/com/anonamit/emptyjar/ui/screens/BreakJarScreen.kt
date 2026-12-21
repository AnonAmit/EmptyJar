package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.anonamit.emptyjar.feedback.rememberFeedbackEngine
import com.anonamit.emptyjar.feedback.rememberMotionState
import com.anonamit.emptyjar.jar3d.JarExperience
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.NoteCard
import com.anonamit.emptyjar.ui.glass.AmbientBackground
import com.anonamit.emptyjar.ui.glass.GlassButton
import com.anonamit.emptyjar.ui.glass.GlassMotion
import com.anonamit.emptyjar.ui.glass.GlassSheet
import com.anonamit.emptyjar.ui.glass.GlassSpace
import com.anonamit.emptyjar.ui.glass.GlassTopBar
import com.anonamit.emptyjar.ui.glass.glassEnter
import com.anonamit.emptyjar.util.daysUntil
import com.anonamit.emptyjar.util.formatShortDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Break the jar (Liquid Glass): a small ceremony. The ambient light
 * dims, the jar engine plays the break on [breakSignal], and when it
 * reports finished the year spills out slip by slip into a glass sheet
 * of actions. Break eligibility matches v1 exactly.
 */
@Composable
fun BreakJarScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit,
    onOpenWrapped: () -> Unit
) {
    val yearNotes by viewModel.yearNotes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val reducedMotion = settings?.reducedMotion ?: false
    val quality = jarQualityFor(settings?.qualityMode ?: "AUTO")

    // --- Jar engine wiring (engine + feedback workstreams) ---
    val motion = rememberMotionState()
    val feedback = rememberFeedbackEngine()
    val lidOpenSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val newSlipSignal = remember { MutableSharedFlow<Long>(extraBufferCapacity = 1) }
    val breakSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    var breaking by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val breakDate = settings?.breakDate
    val alreadyOpened = settings?.openedYear == viewModel.currentYear
    val dateReached = breakDate != null && !LocalDate.now().isBefore(breakDate)
    val canBreak = alreadyOpened || dateReached

    fun finishBreak() {
        if (finished) return
        finished = true
        viewModel.breakJar()
        scope.launch {
            if (!reducedMotion) delay(300)
            revealed = true
        }
    }

    // Safety net: if the engine never reports back, still reveal the year.
    LaunchedEffect(breaking) {
        if (breaking) {
            delay(4_500)
            finishBreak()
        }
    }

    val dim by animateFloatAsState(
        targetValue = when {
            revealed -> 0.25f
            breaking -> 0.65f
            else -> 0.3f
        },
        animationSpec = GlassMotion.gentleSpring(),
        label = "breakDim"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(
            modifier = Modifier.fillMaxSize(),
            reducedMotion = reducedMotion,
            dim = dim
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = GlassSpace.screen),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(10.dp))
            GlassTopBar(title = "Break the jar", onBack = onBack)

            if (!revealed) {
                JarExperience(
                    notes = yearNotes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    gravity = motion.gravity,
                    shakeEvents = motion.shakeEvents,
                    quality = quality,
                    reducedMotion = reducedMotion,
                    feedback = feedback,
                    onSlipSelected = { /* Slips open after the break. */ },
                    lidOpenSignal = lidOpenSignal,
                    newSlipSignal = newSlipSignal,
                    breakSignal = breakSignal,
                    onBreakFinished = { finishBreak() }
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when {
                        yearNotes.isEmpty() ->
                            "The jar is empty. Fill it first, then breaking it will feel like something."
                        breaking -> "There it goes…"
                        alreadyOpened -> "This jar is already open. Break it again for the fun of it."
                        dateReached -> "The day is here. ${yearNotes.size} good moments are waiting inside."
                        else -> "Not yet. You break this jar on " +
                            (breakDate?.let { formatShortDate(it) } ?: "January 1") +
                            " — ${breakDate?.let { daysUntil(it) } ?: 0} days to go."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.glassEnter(reducedMotion = reducedMotion)
                )
                Spacer(Modifier.height(22.dp))
                GlassButton(
                    text = if (breaking) "Breaking…" else "Break the jar",
                    icon = Icons.Filled.Celebration,
                    enabled = canBreak && yearNotes.isNotEmpty() && !breaking,
                    onClick = {
                        breaking = true
                        finished = false
                        scope.launch { breakSignal.emit(Unit) }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!canBreak) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Want a preview? Settings has a test break.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(28.dp))
            } else {
                Spacer(Modifier.height(20.dp))
                Text(
                    "Your year, slip by slip",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.glassEnter(reducedMotion = reducedMotion)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${yearNotes.size} good moments. Read them slowly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(yearNotes.reversed(), key = { _, n -> n.id }) { index, note ->
                        Box(
                            modifier = Modifier.glassEnter(
                                delayMillis = (index * 90).coerceAtMost(900),
                                reducedMotion = reducedMotion
                            )
                        ) {
                            NoteCard(
                                note = note,
                                sealed = false,
                                tiltDegrees = ((note.id % 5) - 2) * 0.4f
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                GlassSheet(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        GlassButton(
                            text = "See your Wrapped",
                            icon = Icons.Filled.AutoAwesome,
                            onClick = onOpenWrapped,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        GlassButton(
                            text = "Back to the jar",
                            primary = false,
                            onClick = onBack,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
