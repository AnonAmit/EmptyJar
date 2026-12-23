package com.anonamit.emptyjar.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.jar3d.Float3
import com.anonamit.emptyjar.jar3d.JarExperience
import com.anonamit.emptyjar.jar3d.JarQuality
import com.anonamit.emptyjar.jar3d.NoOpJarFeedbackSink
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate

/**
 * Legacy jar composable (Canvas scene) kept for the existing screens.
 *
 * The painted jar scene lives in `com.anonamit.emptyjar.jar3d.JarExperience`
 * (EmptyJar v3.0.0). This wrapper preserves the old
 * `Jar3D(noteCount, breakProgress, interactive)` signature so JarHomeScreen
 * and BreakJarScreen keep compiling until they are rewired to the full
 * [JarExperience] contract (real notes, sensor gravity, haptics, slip
 * selection navigation).
 *
 * Mapping:
 * - [noteCount] becomes synthetic notes (ids 1..noteCount); growth drops a slip.
 * - [breakProgress] crossing 0.02 fires the break ceremony once.
 * - [interactive] is accepted for compatibility; the scene is always
 *   interactive (orbiting during the break ceremony is harmless).
 */
@Composable
fun Jar3D(
    noteCount: Int,
    modifier: Modifier = Modifier,
    breakProgress: Float = 0f,
    interactive: Boolean = true,
    sealed: Boolean = false,
    darkTheme: Boolean? = null
) {
    val notes = remember(noteCount) {
        val year = LocalDate.now().year
        (0 until noteCount).map { index ->
            Note(
                id = index + 1L,
                text = "",
                mood = null,
                createdAt = index.toLong(),
                year = year
            )
        }
    }

    val gravity = remember { MutableStateFlow(Float3.EARTH_GRAVITY) }
    val shakeEvents = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 4) }
    val lidOpenSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 4) }
    val newSlipSignal = remember { MutableSharedFlow<Long>(extraBufferCapacity = 4) }
    val breakSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 4) }

    var breakFired by remember { mutableStateOf(false) }
    LaunchedEffect(breakProgress) {
        if (breakProgress > 0.02f && !breakFired) {
            breakFired = true
            breakSignal.tryEmit(Unit)
        }
        if (breakProgress == 0f) breakFired = false
    }

    var previousCount by remember { mutableStateOf(noteCount) }
    LaunchedEffect(noteCount) {
        if (noteCount > previousCount) {
            newSlipSignal.tryEmit(noteCount.toLong())
        }
        previousCount = noteCount
    }

    JarExperience(
        notes = notes,
        modifier = modifier,
        gravity = gravity,
        shakeEvents = shakeEvents,
        quality = JarQuality.AUTO,
        reducedMotion = false,
        feedback = NoOpJarFeedbackSink,
        onSlipSelected = {},
        lidOpenSignal = lidOpenSignal,
        newSlipSignal = newSlipSignal,
        breakSignal = breakSignal,
        onBreakFinished = {},
        sealed = sealed,
        darkTheme = darkTheme
    )
}
