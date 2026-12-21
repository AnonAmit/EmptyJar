package com.anonamit.emptyjar.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.Jar3D
import com.anonamit.emptyjar.ui.components.NoteCard
import com.anonamit.emptyjar.util.daysUntil
import com.anonamit.emptyjar.util.formatShortDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreakJarScreen(
    viewModel: JarViewModel,
    onBack: () -> Unit,
    onOpenWrapped: () -> Unit
) {
    val yearNotes by viewModel.yearNotes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val breakProgress = remember { Animatable(0f) }
    var breaking by remember { mutableStateOf(false) }
    var revealed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val breakDate = settings?.breakDate
    val alreadyOpened = settings?.openedYear == viewModel.currentYear
    val dateReached = breakDate != null && !LocalDate.now().isBefore(breakDate)
    val canBreak = alreadyOpened || dateReached

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Break the jar") },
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
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!revealed) {
                Jar3D(
                    noteCount = yearNotes.size,
                    breakProgress = breakProgress.value,
                    interactive = !breaking,
                    modifier = Modifier.fillMaxWidth().height(340.dp)
                )
                Spacer(Modifier.height(10.dp))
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
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = {
                        breaking = true
                        scope.launch {
                            breakProgress.animateTo(1f, tween(durationMillis = 1600))
                            viewModel.breakJar()
                            delay(350)
                            revealed = true
                        }
                    },
                    enabled = canBreak && yearNotes.isNotEmpty() && !breaking,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Text(if (breaking) "Breaking…" else "Break the jar")
                }
                if (!canBreak) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Want a preview? Settings has a test break.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    "Your year, slip by slip",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${yearNotes.size} good moments. Read them slowly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(yearNotes.reversed(), key = { _, n -> n.id }) { index, note ->
                        var visible by remember { mutableStateOf(false) }
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            delay(index * 120L)
                            visible = true
                        }
                        AnimatedVisibility(
                            visible = visible,
                            enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 3 }
                        ) {
                            NoteCard(
                                note = note,
                                sealed = false,
                                tiltDegrees = ((note.id % 5) - 2) * 0.4f
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onOpenWrapped,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Text("See your Wrapped")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Back to the jar")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
