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
        Color(0xFFFDF3D8), // 7 cream
        Color(0xFFF9C6B8), // 8 coral
        Color(0xFFF3E5AB), // 9 lemon
        Color(0xFFC8E6C9), // 10 pistachio
        Color(0xFFB2DFDB), // 11 aqua
        Color(0xFFBBDEFB), // 12 periwinkle
        Color(0xFFF8BBD0), // 13 blush
        Color(0xFFD1C4E9), // 14 lilac
        Color(0xFFEAD9C2)  // 15 sand
    )[index.coerceIn(0, 15)]
    MomentKind.TOUGH -> listOf(
        Color(0xFFDDD3F5), // 0 lavender
        Color(0xFFC9D6EE), // 1 dusk sky
        Color(0xFFF0D3DC), // 2 muted rose
        Color(0xFFCDEBDD), // 3 mint
        Color(0xFFF6D8B8), // 4 peach cream
        Color(0xFFFBE7A1), // 5 butter
        Color(0xFFDCE8C8), // 6 sage cream
        Color(0xFFFDF3D8), // 7 cream
        Color(0xFFD1C4E9), // 8 lilac
        Color(0xFFBBDEFB), // 9 periwinkle
        Color(0xFFB2DFDB), // 10 aqua
        Color(0xFFF8BBD0), // 11 blush
        Color(0xFFF9C6B8), // 12 coral
        Color(0xFFC8E6C9), // 13 pistachio
        Color(0xFFF3E5AB), // 14 lemon
        Color(0xFFEAD9C2)  // 15 sand
    )[index.coerceIn(0, 15)]
}

/** Display name for a paper swatch, matching [paperColor] indices. */
fun paperName(kind: MomentKind, index: Int): String = when (kind) {
    MomentKind.GOOD -> listOf(
        "Butter", "Peach", "Sage", "Mint", "Sky", "Rose", "Lavender", "Cream",
        "Coral", "Lemon", "Pistachio", "Aqua", "Periwinkle", "Blush", "Lilac", "Sand"
    )
    MomentKind.TOUGH -> listOf(
        "Lavender", "Sky", "Rose", "Mint", "Peach", "Butter", "Sage", "Cream",
        "Lilac", "Periwinkle", "Aqua", "Blush", "Coral", "Pistachio", "Lemon", "Sand"
    )
}[index.coerceIn(0, 15)]

/**
 * Ink on paper is ALWAYS dark, in every theme and at every hour.
 * Paper slips are light pastel in day and night rooms alike, so
 * theme ink (cream at night) must never be used on them — that made
 * typed text invisible on butter paper after dark (v4.0.4 bug).
 */
val PaperInk = Color(0xFF3B2A20)
val PaperInkMuted = Color(0xFF7A5C44)

/** Ink colours offered in the composer; all dark enough for pastel paper. */
fun inkColor(index: Int): Color = listOf(
    Color(0xFF3B2A20), // 0 chocolate
    Color(0xFF1A1A2E), // 1 ink black
    Color(0xFF4A2545), // 2 deep plum
    Color(0xFF1E4634), // 3 forest
    Color(0xFF1B3A5C), // 4 navy
    Color(0xFF6E1423), // 5 burgundy
    Color(0xFF0F4C4C), // 6 teal
    Color(0xFF8A3B12)  // 7 rust
)[index.coerceIn(0, 7)]

fun inkName(index: Int): String = listOf(
    "Chocolate", "Ink", "Plum", "Forest", "Navy", "Burgundy", "Teal", "Rust"
)[index.coerceIn(0, 7)]

/** Font styles offered in the composer, by index. */
fun noteFontStyle(index: Int): TextStyle = when (index.coerceIn(0, 4)) {
    1 -> TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 21.sp, lineHeight = 30.sp
    )
    2 -> TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp, lineHeight = 29.sp
    )
    3 -> TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp, lineHeight = 28.sp
    )
    4 -> TextStyle(
        fontFamily = FontFamily.Serif,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp, lineHeight = 31.sp
    )
    else -> HandwrittenStyle
}

fun fontName(index: Int): String = listOf(
    "Handwritten", "Classic", "Clean", "Typewriter", "Italic"
)[index.coerceIn(0, 4)]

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
