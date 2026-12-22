package com.anonamit.emptyjar.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * EmptyJar v3 design tokens — the single source of truth every screen
 * (including Wrapped and Break, owned by another workstream) builds on.
 *
 * Rules of the system:
 * - Colour comes from [androidx.compose.material3.MaterialTheme.colorScheme]
 *   (see Color.kt / Theme.kt); never hard-code hex in a screen.
 * - Glass material is chrome only: floating nav dock, toolbars,
 *   contextual/floating controls, sheets, segmented controls.
 *   Content surfaces are solid, flat, and neutral.
 * - UI type is the system sans. The editorial serif ([MemoryTextStyle])
 *   is reserved for the words of a memory itself.
 * - 4pt spacing grid, touch targets at least [EJTouchTarget.min].
 */

/** 4pt spacing grid. */
object EJSpace {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val xxxl = 48.dp

    /** Horizontal screen gutter. */
    val screen = 20.dp

    /** Bottom clearance so scroll content clears the floating dock. */
    val navClearance = 104.dp
}

/** Corner radii. Content is gently rounded; only the dock is a pill. */
object EJRadius {
    val xs = 8.dp
    val sm = 10.dp
    val md = 14.dp
    val lg = 20.dp
    val xl = 28.dp

    /** Grouped list / content surface. */
    val group = 14.dp

    /** Paper slip. */
    val paper = 14.dp

    /** Bottom sheet top corners. */
    val sheet = 28.dp

    /** Floating nav dock. */
    val dock = 32.dp

    val pill = 999.dp
}

/** Icon sizes. */
object EJIconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val xl = 28.dp
}

/** Minimum touch target (Material / HIG agree: 48dp). */
object EJTouchTarget {
    val min = 48.dp
}

/** Shadow elevations. Content is flat; only floating chrome casts. */
object EJShadow {
    val none = 0.dp
    val paper = 2.dp
    val raised = 4.dp
    val floating = 12.dp
    val sheet = 16.dp
}

/**
 * Motion: springs for anything physical (press, dock indicator, sheet),
 * short tweens for fades. Durations are for tween-based transitions.
 */
object EJMotion {
    const val DURATION_FAST_MS = 150
    const val DURATION_STANDARD_MS = 250
    const val DURATION_SLOW_MS = 400

    const val PRESS_SCALE = 0.97f
    const val PRESS_SCALE_STRONG = 0.94f

    /** Content settling in. */
    fun <T> enterSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

    /** Press compression under a fingertip. */
    fun <T> pressSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)

    /** Slow, calm movement (paper fold/unfold). */
    fun <T> gentleSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessLow)

    /** Sheets, dock indicator, segmented selection. */
    fun <T> sheetSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)

    /** Screen-to-screen travel. */
    fun <T> screenSpring(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.95f, stiffness = Spring.StiffnessMediumLow)

    /** Reduced-motion fallback: a brief, still fade. */
    fun <T> reducedFade(): FiniteAnimationSpec<T> =
        tween(durationMillis = DURATION_FAST_MS)
}

/**
 * Editorial serif for memory text display ONLY (slip body, editor,
 * detail). Everything else uses the system sans from the theme.
 */
val MemoryTextStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Normal,
    fontSize = 17.sp,
    lineHeight = 26.sp
)

/** Larger serif for a single memory shown on its own. */
val MemoryLargeTextStyle = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Normal,
    fontSize = 20.sp,
    lineHeight = 30.sp
)

// --- Count labels (singular/plural done right, everywhere) ---

/** "1 slip" / "12 slips". */
fun slipCountLabel(count: Int): String =
    if (count == 1) "1 slip" else "$count slips"

/** "1 memory" / "12 memories". */
fun memoryCountLabel(count: Int): String =
    if (count == 1) "1 memory" else "$count memories"

/** "1 day" / "12 days". */
fun dayCountLabel(count: Long): String =
    if (count == 1L) "1 day" else "$count days"

/** "1-day streak" / "12-day streak" (adjectival, always hyphenated). */
fun streakLabel(days: Int): String = "$days-day streak"
