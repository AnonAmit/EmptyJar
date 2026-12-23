package com.anonamit.emptyjar.ui.wrapped

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.util.formatNoteDate
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Ceremony palette for Wrapped + Break the jar (v4): the same warm
 * Moment Jar room as the home screen — cream / parchment ground, dark
 * chocolate ink and primary, butter yellow for Good moments, lavender
 * for Tough ones, frosted-cream cards, serif display type.
 *
 * The dark variant is a deep warm chocolate room (never blue, never
 * pure black) so the ceremony still matches the jar when the device
 * is in dark mode. Values mirror ui/moment/MomentPalette.kt.
 */
data class CeremonyColors(
    val dark: Boolean,
    val background: Color,
    val surface: Color,
    val text: Color,
    val secondary: Color,
    val hairline: Color,
    /** Primary action fill: dark chocolate (light) / butter (dark). */
    val accent: Color,
    val onAccent: Color,
    val barTrack: Color,
    /** Paper slip stock (parchment light / warm cocoa dark). */
    val paper: Color,
    /** Good-moment accent. */
    val butter: Color,
    /** Tough-moment accent. */
    val lavender: Color
)

object CeremonyPalette {
    val light = CeremonyColors(
        dark = false,
        background = Color(0xFFF6EEDD),
        surface = Color(0xFFFFFBF0),
        text = Color(0xFF3B2A20),
        secondary = Color(0xFF6B4F3A),
        hairline = Color(0xFFE3D5BE),
        accent = Color(0xFF3B2A20),
        onAccent = Color(0xFFF6EEDD),
        barTrack = Color(0xFFFBE7A1),
        paper = Color(0xFFFBF5E6),
        butter = Color(0xFFF2C94C),
        lavender = Color(0xFFB7A6E3)
    )
    val dark = CeremonyColors(
        dark = true,
        background = Color(0xFF2A1D15),
        surface = Color(0xFF3B2A20),
        text = Color(0xFFF6EEDD),
        secondary = Color(0xFFD8C3A5),
        hairline = Color(0xFF54402F),
        accent = Color(0xFFF2C94C),
        onAccent = Color(0xFF3B2A20),
        barTrack = Color(0xFF4A3626),
        paper = Color(0xFF453122),
        butter = Color(0xFFF2C94C),
        lavender = Color(0xFFB7A6E3)
    )

    fun colors(dark: Boolean): CeremonyColors = if (dark) this.dark else light
}

/**
 * Ceremony colours from the active UI theme, so Wrapped and Break
 * the jar recolour with the rest of the chrome. Tea Cream (default)
 * gives the cream room; Night Library the deep chocolate one.
 */
@Composable
fun rememberCeremonyColors(): CeremonyColors {
    val palette = com.anonamit.emptyjar.ui.moment.LocalUiPalette.current
    return CeremonyColors(
        dark = palette.dark,
        background = palette.background,
        surface = palette.surface,
        text = palette.ink,
        secondary = palette.secondary,
        hairline = palette.hairline,
        accent = palette.primary,
        onAccent = palette.onPrimary,
        barTrack = palette.butterSoft,
        paper = palette.parchment,
        butter = palette.butter,
        lavender = palette.lavender
    )
}

/** Editorial serif for Wrapped / memory storytelling. */
val CeremonySerif: FontFamily = FontFamily.Serif

/** System sans for all UI chrome. */
val CeremonySans: FontFamily = FontFamily.SansSerif

fun groupedNumber(value: Int): String =
    String.format(Locale.US, "%,d", value)

/** "1 slip" / "2 slips" — never "1 slips". */
fun plural(count: Int, singular: String, plural: String = singular + "s"): String =
    "${groupedNumber(count)} ${if (count == 1) singular else plural}"

@Composable
fun Eyebrow(text: String, colors: CeremonyColors, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(Locale.ENGLISH),
        style = TextStyle(
            fontFamily = CeremonySans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 2.2.sp
        ),
        color = colors.secondary,
        modifier = modifier
    )
}

/**
 * One staggered reveal step. Animates in the first time its scene becomes
 * active; with reduced motion it is simply present. Never re-hides, so
 * swiping back to a scene shows it settled rather than replaying blank.
 */
@Composable
fun Reveal(
    active: Boolean,
    delayMillis: Int = 0,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(active, reducedMotion) {
        if (active && progress.value < 1f) {
            if (reducedMotion) {
                progress.snapTo(1f)
            } else {
                if (delayMillis > 0) delay(delayMillis.toLong())
                progress.animateTo(
                    1f,
                    spring(dampingRatio = 0.85f, stiffness = 170f)
                )
            }
        }
    }
    androidx.compose.foundation.layout.Box(
        modifier = modifier.graphicsLayer {
            val v = progress.value
            alpha = v
            translationY = (1f - v) * 56f
            val s = 0.985f + 0.015f * v
            scaleX = s
            scaleY = s
        }
    ) { content() }
}

/** Animated number counter; snaps instantly under reduced motion. */
@Composable
fun AnimatedCount(
    target: Int,
    active: Boolean,
    reducedMotion: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val value = remember(target) { Animatable(if (reducedMotion) target.toFloat() else 0f) }
    LaunchedEffect(active, target, reducedMotion) {
        if (active) {
            if (reducedMotion) {
                value.snapTo(target.toFloat())
            } else if (value.value != target.toFloat()) {
                value.animateTo(
                    target.toFloat(),
                    tween(durationMillis = 1000, easing = FastOutSlowInEasing)
                )
            }
        }
    }
    Text(
        text = groupedNumber(value.value.roundToInt()),
        style = style,
        color = color,
        modifier = modifier
    )
}

@Composable
fun CeremonyPrimaryButton(
    text: String,
    onClick: () -> Unit,
    colors: CeremonyColors,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.hairline,
            disabledContentColor = colors.secondary
        ),
        modifier = modifier.height(56.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(9.dp))
        }
        Text(
            text,
            style = TextStyle(
                fontFamily = CeremonySerif,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        )
    }
}

@Composable
fun CeremonyGhostButton(
    text: String,
    onClick: () -> Unit,
    colors: CeremonyColors,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (accent) colors.text else colors.secondary,
            disabledContentColor = colors.secondary
        ),
        modifier = modifier.height(52.dp)
    ) {
        Text(
            text,
            style = TextStyle(
                fontFamily = CeremonySans,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp
            )
        )
    }
}

/**
 * A memory slip as a parchment paper card: frosted surface, hairline
 * border, serif text, butter/lavender kind dot. When [excerpt] is null the
 * card shows date only (sealed) — sealed text is never rendered.
 */
@Composable
fun MemorySlipCard(
    note: Note,
    colors: CeremonyColors,
    modifier: Modifier = Modifier,
    label: String? = null,
    excerpt: String? = note.text.trim(),
    showMood: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.paper,
        border = BorderStroke(1.dp, colors.hairline),
        shadowElevation = if (colors.dark) 0.dp else 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            if (label != null) {
                Eyebrow(label, colors)
                Spacer(Modifier.height(10.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showMood && excerpt != null) {
                    val kind = note.momentKind
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .size(9.dp)
                            .background(
                                if (kind == com.anonamit.emptyjar.domain.MomentKind.GOOD) {
                                    colors.butter
                                } else {
                                    colors.lavender
                                },
                                androidx.compose.foundation.shape.CircleShape
                            )
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        com.anonamit.emptyjar.domain.momentLabel(note),
                        style = TextStyle(
                            fontFamily = CeremonySans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        ),
                        color = colors.text
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    formatNoteDate(note.createdAt),
                    style = TextStyle(
                        fontFamily = CeremonySans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp
                    ),
                    color = colors.secondary
                )
            }
            if (excerpt != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    excerpt,
                    style = TextStyle(
                        fontFamily = CeremonySerif,
                        fontSize = 19.sp,
                        lineHeight = 27.sp
                    ),
                    color = colors.text
                )
            }
        }
    }
}

/** Hairline-separated label/value row used in recap summaries. */
@Composable
fun RecapRow(label: String, value: String, colors: CeremonyColors) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = TextStyle(fontFamily = CeremonySans, fontSize = 15.sp),
                color = colors.secondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                value,
                style = TextStyle(
                    fontFamily = CeremonySans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = colors.text
            )
        }
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.hairline)
        )
    }
}
