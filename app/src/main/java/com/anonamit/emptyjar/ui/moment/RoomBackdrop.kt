package com.anonamit.emptyjar.ui.moment

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Painted room backdrops for the jar (v4). Pure Compose Canvas: no
 * native engine, no image assets. [timeMs] drives rain, candle flicker
 * and steam; [parallaxX] (-1..1) shifts background layers against the
 * jar when the user drags to orbit.
 */
fun DrawScope.drawRoom(room: JarRoom, timeMs: Long, parallaxX: Float) {
    when (room) {
        JarRoom.TEA -> drawTeaRoom(timeMs, parallaxX)
        JarRoom.LIBRARY -> drawLibrary(timeMs, parallaxX)
        JarRoom.RAINY -> drawRainyWindow(timeMs, parallaxX)
    }
}

private fun hash(i: Int): Float {
    val v = sin(i * 127.1) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat()
}

private fun DrawScope.desk(top: Float, wood: Color, woodDark: Color) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(wood, woodDark),
            startY = top, endY = size.height
        ),
        topLeft = Offset(0f, top),
        size = Size(size.width, size.height - top)
    )
    // Plank seams + a soft sheen under the jar.
    var x = size.width * 0.08f
    while (x < size.width) {
        drawLine(
            woodDark.copy(alpha = 0.35f),
            Offset(x, top), Offset(x - size.width * 0.03f, size.height),
            strokeWidth = 2f
        )
        x += size.width * 0.18f
    }
    drawRect(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(size.width * 0.5f, top + (size.height - top) * 0.25f),
            radius = size.width * 0.55f
        ),
        topLeft = Offset(0f, top),
        size = Size(size.width, size.height - top)
    )
    drawLine(
        Color.White.copy(alpha = 0.25f),
        Offset(0f, top), Offset(size.width, top), strokeWidth = 2f
    )
}

// ---------------------------------------------------------------------------
// Tea room: shoji screen, wooden desk, tea cup, incense, sticky pad + pen
// ---------------------------------------------------------------------------

private fun DrawScope.drawTeaRoom(timeMs: Long, parallaxX: Float) {
    val w = size.width
    val h = size.height
    val shift = parallaxX * w * 0.015f
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFF3E4C8), Color(0xFFEAD9B8), Color(0xFFDEC49C))
        )
    )
    // Warm light pool behind the jar.
    drawRect(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF3D6).copy(alpha = 0.9f), Color.Transparent),
            center = Offset(w * 0.5f + shift, h * 0.42f),
            radius = w * 0.75f
        )
    )
    // Shoji screen: translucent panels in a dark wood lattice.
    val sx = w * 0.07f + shift
    val sy = h * 0.05f
    val sw = w * 0.62f
    val sh = h * 0.68f
    drawRoundRect(
        Color(0xFFFFF8E8).copy(alpha = 0.75f),
        topLeft = Offset(sx, sy), size = Size(sw, sh),
        cornerRadius = CornerRadius(6f, 6f)
    )
    val frame = Color(0xFF6B4A2F)
    drawRoundRect(
        frame, topLeft = Offset(sx, sy), size = Size(sw, sh),
        cornerRadius = CornerRadius(6f, 6f), style = Stroke(7f)
    )
    for (i in 1..2) {
        val gx = sx + sw * i / 3f
        drawLine(frame.copy(alpha = 0.8f), Offset(gx, sy), Offset(gx, sy + sh), 4f)
    }
    for (i in 1..4) {
        val gy = sy + sh * i / 5f
        drawLine(frame.copy(alpha = 0.8f), Offset(sx, gy), Offset(sx + sw, gy), 4f)
    }
    // Hanging scroll on the right with a simple ink branch.
    val scrollX = w * 0.78f + shift * 0.6f
    drawRoundRect(
        Color(0xFFFBF3DF),
        topLeft = Offset(scrollX, h * 0.08f),
        size = Size(w * 0.15f, h * 0.42f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        Color(0xFFB08D5F),
        topLeft = Offset(scrollX, h * 0.08f),
        size = Size(w * 0.15f, h * 0.42f),
        cornerRadius = CornerRadius(4f, 4f), style = Stroke(3f)
    )
    val ink = Color(0xFF4A3828)
    val branch = Path().apply {
        moveTo(scrollX + w * 0.03f, h * 0.42f)
        quadraticBezierTo(
            scrollX + w * 0.08f, h * 0.30f,
            scrollX + w * 0.11f, h * 0.18f
        )
    }
    drawPath(branch, ink, style = Stroke(3.5f, cap = StrokeCap.Round))
    for (i in 0..5) {
        val bx = scrollX + w * (0.05f + hash(i + 40) * 0.07f)
        val by = h * (0.16f + hash(i + 80) * 0.24f)
        drawCircle(Color(0xFFE8A7B8).copy(alpha = 0.85f), w * 0.011f, Offset(bx, by))
    }
    desk(h * 0.76f, Color(0xFF9A6A42), Color(0xFF6E4A2C))

    // Tea cup with steam, left of the jar.
    val cupX = w * 0.16f - shift
    val cupY = h * 0.815f
    drawOval(
        Color.Black.copy(alpha = 0.18f),
        topLeft = Offset(cupX - w * 0.075f, cupY + h * 0.018f),
        size = Size(w * 0.15f, h * 0.02f)
    )
    val cup = Path().apply {
        moveTo(cupX - w * 0.062f, cupY - h * 0.035f)
        quadraticBezierTo(cupX, cupY + h * 0.035f, cupX + w * 0.062f, cupY - h * 0.035f)
        close()
    }
    drawPath(cup, Color(0xFF7D8C6F))
    drawOval(
        Color(0xFFC98F4E),
        topLeft = Offset(cupX - w * 0.062f, cupY - h * 0.045f),
        size = Size(w * 0.124f, h * 0.02f)
    )
    drawSteam(cupX, cupY - h * 0.055f, w * 0.012f, timeMs, Color.White.copy(alpha = 0.55f))

    // Incense stick + smoke wisp.
    val incX = w * 0.30f - shift
    val incY = h * 0.845f
    drawOval(
        Color(0xFF5F3D27),
        topLeft = Offset(incX - w * 0.035f, incY - h * 0.008f),
        size = Size(w * 0.07f, h * 0.016f)
    )
    drawLine(
        Color(0xFF8A5A3B), Offset(incX, incY),
        Offset(incX + w * 0.02f, incY - h * 0.075f), 3f, StrokeCap.Round
    )
    drawCircle(Color(0xFFFF9A3C), 3.5f, Offset(incX + w * 0.02f, incY - h * 0.075f))
    drawSteam(
        incX + w * 0.02f, incY - h * 0.085f, w * 0.008f,
        timeMs + 700, Color.White.copy(alpha = 0.4f)
    )

    // Sticky pad + pen, right of the jar.
    val padX = w * 0.80f - shift
    val padY = h * 0.83f
    withTransform({ rotate(-6f, Offset(padX, padY)) }) {
        drawRoundRect(
            Color(0xFFFBE7A1),
            topLeft = Offset(padX - w * 0.055f, padY - h * 0.028f),
            size = Size(w * 0.11f, h * 0.056f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            Color(0xFFF2C94C).copy(alpha = 0.6f),
            topLeft = Offset(padX - w * 0.055f, padY - h * 0.028f),
            size = Size(w * 0.11f, h * 0.012f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
    drawLine(
        Color(0xFF3B2A20),
        Offset(padX - w * 0.02f, padY + h * 0.045f),
        Offset(padX + w * 0.075f, padY + h * 0.02f),
        5f, StrokeCap.Round
    )
    drawCircle(Color(0xFFF2C94C), 4f, Offset(padX + w * 0.075f, padY + h * 0.02f))
}

private fun DrawScope.drawSteam(
    x: Float, baseY: Float, amp: Float, timeMs: Long, color: Color
) {
    val phase = (timeMs % 2400) / 2400f * (2f * PI.toFloat())
    val path = Path()
    val height = size.height * 0.07f
    path.moveTo(x, baseY)
    for (i in 1..12) {
        val t = i / 12f
        path.lineTo(
            x + sin(phase + t * 5f) * amp * (0.4f + t),
            baseY - height * t
        )
    }
    drawPath(path, color, style = Stroke(3f, cap = StrokeCap.Round))
}

// ---------------------------------------------------------------------------
// Library: night study, bookshelves, arched moon window, glowing lamp
// ---------------------------------------------------------------------------

private fun DrawScope.drawLibrary(timeMs: Long, parallaxX: Float) {
    val w = size.width
    val h = size.height
    val shift = parallaxX * w * 0.015f
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF2E2438), Color(0xFF3A2C33), Color(0xFF4A3428))
        )
    )
    // Arched window with moon + stars, centre behind the jar.
    val winW = w * 0.44f
    val winX = w * 0.5f - winW / 2f + shift
    val winTop = h * 0.04f
    val winBottom = h * 0.62f
    val arch = Path().apply {
        moveTo(winX, winBottom)
        lineTo(winX, winTop + winW / 2f)
        arcTo(
            Rect(winX, winTop, winX + winW, winTop + winW),
            180f, 180f, false
        )
        lineTo(winX + winW, winBottom)
        close()
    }
    drawPath(
        arch,
        Brush.verticalGradient(listOf(Color(0xFF1B2340), Color(0xFF2C3A5E)))
    )
    for (i in 0..36) {
        val sx = winX + hash(i + 7) * winW
        val sy = winTop + hash(i + 31) * (winBottom - winTop) * 0.85f
        val twinkle = 0.35f + 0.65f * kotlin.math.abs(
            sin(timeMs / 900f + i * 1.7f)
        )
        drawCircle(
            Color.White.copy(alpha = 0.75f * twinkle),
            1.6f + hash(i) * 1.8f, Offset(sx, sy)
        )
    }
    // Moon with halo + crater shading.
    val moonC = Offset(winX + winW * 0.68f, winTop + h * 0.13f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFF7E8B8).copy(alpha = 0.5f), Color.Transparent),
            center = moonC, radius = w * 0.16f
        ),
        radius = w * 0.16f, center = moonC
    )
    drawCircle(Color(0xFFF7EBC0), w * 0.045f, moonC)
    drawCircle(
        Color(0xFFE4D29A), w * 0.010f,
        Offset(moonC.x - w * 0.015f, moonC.y + w * 0.008f)
    )
    drawCircle(
        Color(0xFFE4D29A), w * 0.007f,
        Offset(moonC.x + w * 0.018f, moonC.y - w * 0.014f)
    )
    // Window frame + mullions.
    drawPath(arch, Color(0xFF241A14), style = Stroke(9f))
    drawLine(
        Color(0xFF241A14).copy(alpha = 0.85f),
        Offset(winX + winW / 2f, winTop + h * 0.02f),
        Offset(winX + winW / 2f, winBottom), 5f
    )
    drawLine(
        Color(0xFF241A14).copy(alpha = 0.85f),
        Offset(winX, h * 0.38f), Offset(winX + winW, h * 0.38f), 5f
    )

    // Bookshelves flanking the window.
    drawBookshelf(w * 0.015f + shift * 0.5f, h * 0.08f, w * 0.20f, h * 0.66f, seed = 3)
    drawBookshelf(w * 0.785f + shift * 0.5f, h * 0.08f, w * 0.20f, h * 0.66f, seed = 17)

    desk(h * 0.76f, Color(0xFF6E4A2C), Color(0xFF4A2F1C))

    // Glowing lamp, right.
    val lampX = w * 0.84f - shift
    val lampBaseY = h * 0.845f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFD98A).copy(alpha = 0.55f), Color.Transparent),
            center = Offset(lampX, lampBaseY - h * 0.16f), radius = w * 0.30f
        ),
        radius = w * 0.30f, center = Offset(lampX, lampBaseY - h * 0.16f)
    )
    drawLine(
        Color(0xFF2E2018), Offset(lampX, lampBaseY),
        Offset(lampX, lampBaseY - h * 0.13f), 6f, StrokeCap.Round
    )
    drawOval(
        Color(0xFF2E2018),
        topLeft = Offset(lampX - w * 0.045f, lampBaseY - h * 0.008f),
        size = Size(w * 0.09f, h * 0.018f)
    )
    val shade = Path().apply {
        moveTo(lampX - w * 0.075f, lampBaseY - h * 0.13f)
        lineTo(lampX - w * 0.045f, lampBaseY - h * 0.20f)
        lineTo(lampX + w * 0.045f, lampBaseY - h * 0.20f)
        lineTo(lampX + w * 0.075f, lampBaseY - h * 0.13f)
        close()
    }
    drawPath(shade, Color(0xFFF2C94C))
    drawPath(shade, Color(0xFFB8862B).copy(alpha = 0.5f), style = Stroke(2.5f))

    // Stack of books + mug, left.
    val bookColors = listOf(Color(0xFF8C4A3C), Color(0xFF4A5E7D), Color(0xFF7D8C6F))
    var by = h * 0.855f
    bookColors.forEachIndexed { i, c ->
        val bw = w * (0.17f - i * 0.018f)
        drawRoundRect(
            c,
            topLeft = Offset(w * 0.055f + i * w * 0.008f - shift, by - h * 0.026f),
            size = Size(bw, h * 0.026f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRect(
            Color(0xFFF6EEDD),
            topLeft = Offset(w * 0.055f + i * w * 0.008f + bw - w * 0.02f - shift, by - h * 0.022f),
            size = Size(w * 0.016f, h * 0.018f)
        )
        by -= h * 0.027f
    }
    val mugX = w * 0.27f - shift
    val mugY = h * 0.835f
    drawRoundRect(
        Color(0xFFB7A6E3),
        topLeft = Offset(mugX - w * 0.032f, mugY - h * 0.04f),
        size = Size(w * 0.064f, h * 0.05f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawArc(
        Color(0xFFB7A6E3),
        startAngle = -70f, sweepAngle = 140f, useCenter = false,
        topLeft = Offset(mugX + w * 0.018f, mugY - h * 0.032f),
        size = Size(w * 0.04f, h * 0.034f),
        style = Stroke(5f)
    )
    drawSteam(mugX, mugY - h * 0.05f, w * 0.008f, timeMs + 400, Color.White.copy(alpha = 0.45f))
}

private fun DrawScope.drawBookshelf(
    x: Float, y: Float, w: Float, h: Float, seed: Int
) {
    drawRoundRect(
        Color(0xFF33241A),
        topLeft = Offset(x, y), size = Size(w, h),
        cornerRadius = CornerRadius(5f, 5f)
    )
    val spineColors = listOf(
        Color(0xFF8C4A3C), Color(0xFF4A5E7D), Color(0xFF7D8C6F),
        Color(0xFFB8862B), Color(0xFF6E4A6B), Color(0xFF9A5B3C),
        Color(0xFF546E7A), Color(0xFFA85751)
    )
    val rows = 4
    val rowH = h / rows
    for (row in 0 until rows) {
        var bx = x + w * 0.06f
        val shelfY = y + rowH * (row + 1) - rowH * 0.10f
        var i = 0
        while (bx < x + w * 0.88f) {
            val bw = w * (0.07f + hash(seed + row * 31 + i * 7) * 0.07f)
            val bh = rowH * (0.62f + hash(seed + row * 13 + i * 11) * 0.24f)
            val lean = if (hash(seed + i + row * 3) > 0.88f) 7f else 0f
            withTransform({ rotate(lean, Offset(bx + bw / 2f, shelfY)) }) {
                drawRoundRect(
                    spineColors[(seed + row * 3 + i) % spineColors.size],
                    topLeft = Offset(bx, shelfY - bh),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawLine(
                    Color(0xFFF6EEDD).copy(alpha = 0.55f),
                    Offset(bx + bw * 0.2f, shelfY - bh + bh * 0.14f),
                    Offset(bx + bw * 0.8f, shelfY - bh + bh * 0.14f),
                    2f
                )
            }
            bx += bw + w * 0.015f
            i++
        }
        drawRect(
            Color(0xFF241A14),
            topLeft = Offset(x + w * 0.03f, shelfY),
            size = Size(w * 0.94f, rowH * 0.07f)
        )
    }
}

// ---------------------------------------------------------------------------
// Rainy window: misty mountains, pines, animated rain, candles, plant
// ---------------------------------------------------------------------------

private fun DrawScope.drawRainyWindow(timeMs: Long, parallaxX: Float) {
    val w = size.width
    val h = size.height
    val shift = parallaxX * w * 0.015f
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFD8DEE2), Color(0xFFC3CED2), Color(0xFFA9B8BC))
        )
    )
    // Window opening.
    val winX = w * 0.06f + shift
    val winY = h * 0.04f
    val winW = w * 0.88f
    val winH = h * 0.70f
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFE8EEF0), Color(0xFFCBD8DC), Color(0xFFB4C4C6)),
            startY = winY, endY = winY + winH
        ),
        topLeft = Offset(winX, winY), size = Size(winW, winH),
        cornerRadius = CornerRadius(10f, 10f)
    )
    // Misty mountain layers.
    val layers = listOf(
        Color(0xFF9FB4B8) to 0.34f,
        Color(0xFF7E9AA0) to 0.46f,
        Color(0xFF5F7F85) to 0.58f
    )
    layers.forEachIndexed { li, (color, baseFrac) ->
        val path = Path()
        path.moveTo(winX, winY + winH)
        var x = winX
        var i = 0
        while (x < winX + winW) {
            val peakY = winY + winH * (baseFrac - hash(li * 40 + i * 3) * 0.20f)
            path.lineTo(x + winW * 0.09f, peakY)
            path.lineTo(x + winW * 0.18f, winY + winH * (baseFrac + 0.05f))
            x += winW * 0.18f
            i++
        }
        path.lineTo(winX + winW, winY + winH)
        path.close()
        drawPath(path, color.copy(alpha = 0.75f))
        // Mist band over each ridge.
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                startY = winY + winH * (baseFrac - 0.04f),
                endY = winY + winH * (baseFrac + 0.10f)
            ),
            topLeft = Offset(winX, winY + winH * (baseFrac - 0.04f)),
            size = Size(winW, winH * 0.14f)
        )
    }
    // Pine silhouettes along the bottom of the window.
    for (i in 0..9) {
        val px = winX + winW * (0.04f + hash(i + 55) * 0.92f)
        val ph = winH * (0.13f + hash(i + 21) * 0.13f)
        val pw = ph * 0.42f
        val pine = Color(0xFF3E5C58).copy(alpha = 0.9f)
        for (tier in 0..2) {
            val ty = winY + winH - ph * (0.35f + tier * 0.30f)
            val tw = pw * (1f - tier * 0.26f)
            val tri = Path().apply {
                moveTo(px - tw / 2f, ty)
                lineTo(px, ty - ph * 0.42f)
                lineTo(px + tw / 2f, ty)
                close()
            }
            drawPath(tri, pine)
        }
        drawRect(
            Color(0xFF4A3828),
            topLeft = Offset(px - 2.5f, winY + winH - ph * 0.36f),
            size = Size(5f, ph * 0.36f)
        )
    }
    // Animated rain streaks on the glass.
    val rainColor = Color.White.copy(alpha = 0.5f)
    for (i in 0..70) {
        val speed = 0.55f + hash(i + 9) * 0.7f
        val rx = winX + hash(i + 3) * winW
        val fall = ((timeMs * speed + hash(i + 17) * 4000f) % 1600f) / 1600f
        val ry = winY + fall * winH
        val len = winH * (0.035f + hash(i + 27) * 0.04f)
        drawLine(
            rainColor,
            Offset(rx, ry), Offset(rx - len * 0.18f, ry + len),
            strokeWidth = 2.2f, cap = StrokeCap.Round
        )
    }
    // Droplets clinging to the glass.
    for (i in 0..26) {
        val dx = winX + hash(i + 61) * winW
        val dy = winY + hash(i + 71) * winH
        drawCircle(Color.White.copy(alpha = 0.35f), 2.5f + hash(i) * 3f, Offset(dx, dy))
        drawCircle(Color.White.copy(alpha = 0.7f), 1.2f, Offset(dx - 1f, dy - 1f))
    }
    // Frame + cross bars + sill.
    val frame = Color(0xFF5F4A38)
    drawRoundRect(
        frame, topLeft = Offset(winX, winY), size = Size(winW, winH),
        cornerRadius = CornerRadius(10f, 10f), style = Stroke(10f)
    )
    drawLine(frame, Offset(winX + winW / 2f, winY), Offset(winX + winW / 2f, winY + winH), 7f)
    drawLine(frame, Offset(winX, winY + winH * 0.42f), Offset(winX + winW, winY + winH * 0.42f), 7f)

    desk(h * 0.76f, Color(0xFF7A5638), Color(0xFF543A24))
    drawRoundRect(
        Color(0xFF6B4A2F),
        topLeft = Offset(winX - w * 0.02f, winY + winH),
        size = Size(winW + w * 0.04f, h * 0.018f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Lit candles either side.
    drawCandle(w * 0.14f - shift, h * 0.855f, h * 0.085f, timeMs)
    drawCandle(w * 0.22f - shift, h * 0.865f, h * 0.055f, timeMs + 500)

    // Potted plant, right.
    val potX = w * 0.85f - shift
    val potY = h * 0.855f
    val pot = Path().apply {
        moveTo(potX - w * 0.05f, potY - h * 0.055f)
        lineTo(potX + w * 0.05f, potY - h * 0.055f)
        lineTo(potX + w * 0.038f, potY)
        lineTo(potX - w * 0.038f, potY)
        close()
    }
    drawPath(pot, Color(0xFFB06A4A))
    drawRoundRect(
        Color(0xFF9A5B3C),
        topLeft = Offset(potX - w * 0.055f, potY - h * 0.065f),
        size = Size(w * 0.11f, h * 0.016f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    for (i in 0..7) {
        val angle = -PI / 2 + (i - 3.5f) * 0.34f +
            sin(timeMs / 1400f + i) * 0.03f
        val len = h * (0.07f + hash(i + 91) * 0.05f)
        val tipX = potX + (cos(angle) * len).toFloat()
        val tipY = potY - h * 0.06f + (sin(angle) * len).toFloat()
        drawLine(
            Color(0xFF4E7A52), Offset(potX, potY - h * 0.06f),
            Offset(tipX, tipY), 4f, StrokeCap.Round
        )
        withTransform({ rotate((angle * 180f / PI).toFloat() + 90f, Offset(tipX, tipY)) }) {
            drawOval(
                Color(0xFF5E8C62),
                topLeft = Offset(tipX - w * 0.014f, tipY - h * 0.035f),
                size = Size(w * 0.028f, h * 0.04f)
            )
        }
    }
}

private fun DrawScope.drawCandle(x: Float, baseY: Float, height: Float, timeMs: Long) {
    val w = size.width
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFC46B).copy(alpha = 0.45f), Color.Transparent),
            center = Offset(x, baseY - height - size.height * 0.02f),
            radius = w * 0.16f
        ),
        radius = w * 0.16f,
        center = Offset(x, baseY - height - size.height * 0.02f)
    )
    drawRoundRect(
        Color(0xFFF6EEDD),
        topLeft = Offset(x - w * 0.026f, baseY - height),
        size = Size(w * 0.052f, height),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        Color(0xFFE3D5BE),
        topLeft = Offset(x - w * 0.026f, baseY - height),
        size = Size(w * 0.052f, height * 0.16f),
        cornerRadius = CornerRadius(5f, 5f)
    )
    val flicker = sin(timeMs / 130f) * 0.16f + sin(timeMs / 57f) * 0.08f
    val flameH = size.height * 0.032f * (1f + flicker)
    val flame = Path().apply {
        moveTo(x, baseY - height - flameH)
        quadraticBezierTo(
            x + w * 0.014f, baseY - height - flameH * 0.4f,
            x, baseY - height + 2f
        )
        quadraticBezierTo(
            x - w * 0.014f, baseY - height - flameH * 0.4f,
            x, baseY - height - flameH
        )
        close()
    }
    drawPath(flame, Color(0xFFFFB84D))
    drawCircle(Color(0xFFFFE3A3), w * 0.007f, Offset(x, baseY - height - flameH * 0.32f))
}
