package com.anonamit.emptyjar.ui.moment

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anonamit.emptyjar.domain.MomentKind
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Moment Jar palette (v4): warm cream / parchment room, dark chocolate
 * brown ink and primary, butter yellow for Good moments, lavender for
 * Tough ones, pastel paper slips. Serif display type throughout.
 */
object MomentColors {
    val Cream = Color(0xFFF6EEDD)
    val Parchment = Color(0xFFFBF5E6)
    val FrostedCream = Color(0xFFFFFBF0)
    val Chocolate = Color(0xFF3B2A20)
    val Cocoa = Color(0xFF6B4F3A)
    val SoftBrown = Color(0xFF9A7B63)
    val Hairline = Color(0xFFE3D5BE)
    val Butter = Color(0xFFF2C94C)
    val ButterSoft = Color(0xFFFBE7A1)
    val Lavender = Color(0xFFB7A6E3)
    val LavenderSoft = Color(0xFFDDD3F5)
    val Cork = Color(0xFFC89B6D)
    val CorkDark = Color(0xFFA67C52)
    val Wood = Color(0xFF8A5A3B)
    val WoodDark = Color(0xFF5F3D27)
}

/** Kind accent in the active UI theme (butter Good / lavender Tough). */
@androidx.compose.runtime.Composable
fun MomentKind.accent(): Color =
    if (this == MomentKind.GOOD) LocalUiPalette.current.butter
    else LocalUiPalette.current.lavender

@androidx.compose.runtime.Composable
fun MomentKind.soft(): Color =
    if (this == MomentKind.GOOD) LocalUiPalette.current.butterSoft
    else LocalUiPalette.current.lavenderSoft

/**
 * The eight paper colours offered in the composer, per kind.
 * Indices 0..2 are the original v4.0.0 colours (unchanged meaning for
 * existing notes/backups); 3..7 are the v4.0.2 additions.
 */
fun paperColor(kind: MomentKind, index: Int): Color = when (kind) {
    MomentKind.GOOD -> listOf(
        Color(0xFFFBE7A1), // 0 butter
        Color(0xFFF6D8B8), // 1 peach cream
        Color(0xFFDCE8C8), // 2 sage cream
        Color(0xFFCDEBDD), // 3 mint
        Color(0xFFD6E6F2), // 4 sky
        Color(0xFFF6DCE3), // 5 rose
        Color(0xFFE3DBF7), // 6 lavender mist
        Color(0xFFFDF3D8)  // 7 cream
    )[index.coerceIn(0, 7)]
    MomentKind.TOUGH -> listOf(
        Color(0xFFDDD3F5), // 0 lavender
        Color(0xFFC9D6EE), // 1 dusk sky
        Color(0xFFF0D3DC), // 2 muted rose
        Color(0xFFCDEBDD), // 3 mint
        Color(0xFFF6D8B8), // 4 peach cream
        Color(0xFFFBE7A1), // 5 butter
        Color(0xFFDCE8C8), // 6 sage cream
        Color(0xFFFDF3D8)  // 7 cream
    )[index.coerceIn(0, 7)]
}

/** Display name for a paper swatch, matching [paperColor] indices. */
fun paperName(kind: MomentKind, index: Int): String = when (kind) {
    MomentKind.GOOD -> listOf(
        "Butter", "Peach", "Sage", "Mint", "Sky", "Rose", "Lavender", "Cream"
    )
    MomentKind.TOUGH -> listOf(
        "Lavender", "Sky", "Rose", "Mint", "Peach", "Butter", "Sage", "Cream"
    )
}[index.coerceIn(0, 7)]

val SerifDisplay = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Bold,
    fontSize = 30.sp,
    lineHeight = 36.sp
)

val SerifHeading = TextStyle(
    fontFamily = FontFamily.Serif,
    fontWeight = FontWeight.Bold,
    fontSize = 22.sp,
    lineHeight = 28.sp
)

/** Handwritten feel without bundling a font: cursive family, warm ink. */
val HandwrittenStyle = TextStyle(
    fontFamily = FontFamily.Cursive,
    fontWeight = FontWeight.Normal,
    fontSize = 21.sp,
    lineHeight = 30.sp
)

val TinyCaps = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Bold,
    fontSize = 10.sp,
    letterSpacing = 2.sp
)

private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

fun formatMomentTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(timeFormat)

fun formatMomentDay(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(dayFormat)

fun dayPartLabel(epochMillis: Long): String {
    val hour = Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault()).hour
    return when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..20 -> "Evening"
        else -> "Night"
    }
}

enum class JarRoom(val label: String, val roomName: String) {
    TEA("Tea", "THE TEA ROOM"),
    LIBRARY("Library", "THE NIGHT LIBRARY"),
    RAINY("Rainy", "THE RAINY WINDOW");

    companion object {
        fun fromName(name: String?): JarRoom =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: TEA
    }
}

enum class JarViewPreset(val label: String) {
    FRONT("Front"), TOP("Top"), SIDE("Side")
}
