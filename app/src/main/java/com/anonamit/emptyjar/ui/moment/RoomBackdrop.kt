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
    // Gentle vignette: edges fall away, jar stays the brightest thing.
    drawRect(
        brush = Brush.radialGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.13f)),
            center = Offset(size.width * 0.5f, size.height * 0.52f),
            radius = size.width * 0.95f
        )
    )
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
            woodDark.copy(alpha = 0.16f),
            Offset(x, top), Offset(x - size.width * 0.03f, size.height),
            strokeWidth = 1.6f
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
        Color.White.copy(alpha = 0.18f),
        Offset(0f, top), Offset(size.width, top), strokeWidth = 2f
    )
    // Front-edge falloff so the desk grounds the jar instead of ending flat.
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.20f)),
            startY = top + (size.height - top) * 0.45f, endY = size.height
        ),
        topLeft = Offset(0f, top),
        size = Size(size.width, size.height - top)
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
    // Shoji screen: warm translucent paper in a softened wood lattice.
    // Shorter and lower than v4.0.0 so it frames the jar instead of
    // towering over it; bamboo shadows drift behind the paper.
    val sx = w * 0.055f + shift
    val sy = h * 0.15f
    val sw = w * 0.60f
    val sh = h * 0.575f
    // Soft drop shadow on the wall.
    drawRoundRect(
        Color(0xFF8A6A4A).copy(alpha = 0.18f),
        topLeft = Offset(sx + w * 0.012f, sy + h * 0.008f), size = Size(sw, sh),
        cornerRadius = CornerRadius(8f, 8f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFFFFFBEC).copy(alpha = 0.92f),
                Color(0xFFF7E8C8).copy(alpha = 0.88f),
                Color(0xFFEFDCB4).copy(alpha = 0.90f)
            ),
            startY = sy, endY = sy + sh
        ),
        topLeft = Offset(sx, sy), size = Size(sw, sh),
        cornerRadius = CornerRadius(8f, 8f)
    )
    // Sunlit glow upper-left of the paper.
    drawRect(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF6DC).copy(alpha = 0.85f), Color.Transparent),
            center = Offset(sx + sw * 0.30f, sy + sh * 0.22f),
            radius = sw * 0.62f
        ),
        topLeft = Offset(sx, sy), size = Size(sw, sh)
    )
    // Bamboo silhouettes behind the paper (very soft sage).
    val bamboo = Color(0xFF7D8C6F).copy(alpha = 0.20f)
    for (stalk in 0..3) {
        val bx = sx + sw * (0.16f + stalk * 0.24f) + shift * 0.4f
        drawLine(
            bamboo, Offset(bx, sy + sh), Offset(bx + sw * 0.03f, sy + sh * 0.10f),
            strokeWidth = w * 0.012f, cap = StrokeCap.Round
        )
        for (node in 1..3) {
            val ny = sy + sh * (1f - node * 0.24f)
            drawLine(
                bamboo, Offset(bx - w * 0.010f, ny + (bx - sx) * 0.02f),
                Offset(bx + w * 0.014f, ny + (bx - sx) * 0.02f),
                strokeWidth = 2.2f, cap = StrokeCap.Round
            )
        }
        for (leaf in 0..5) {
            val ly = sy + sh * (0.16f + hash(stalk * 17 + leaf * 5) * 0.55f)
            val dir = if (leaf % 2 == 0) 1f else -1f
            val leafPath = Path().apply {
                moveTo(bx, ly)
                quadraticTo(
                    bx + dir * sw * 0.10f, ly - sh * 0.045f,
                    bx + dir * sw * 0.17f, ly - sh * 0.015f
                )
                quadraticTo(
                    bx + dir * sw * 0.09f, ly + sh * 0.012f, bx, ly
                )
                close()
            }
            drawPath(leafPath, bamboo)
        }
    }
    val frame = Color(0xFF8A6A4A)
    drawRoundRect(
        frame.copy(alpha = 0.55f), topLeft = Offset(sx, sy), size = Size(sw, sh),
        cornerRadius = CornerRadius(8f, 8f), style = Stroke(5f)
    )
    for (i in 1..2) {
        val gx = sx + sw * i / 3f
        drawLine(frame.copy(alpha = 0.34f), Offset(gx, sy), Offset(gx, sy + sh), 3f)
    }
    for (i in 1..3) {
        val gy = sy + sh * i / 4f
        drawLine(frame.copy(alpha = 0.34f), Offset(sx, gy), Offset(sx + sw, gy), 3f)
    }
    // Hanging scroll on the right: ink plum branch with blossom clusters.
    val scrollX = w * 0.755f + shift * 0.6f
    val scrollY = h * 0.145f
    val scrollW = w * 0.165f
    val scrollH = h * 0.44f
    drawRoundRect(
        Color(0xFF8A6A4A).copy(alpha = 0.16f),
        topLeft = Offset(scrollX + w * 0.010f, scrollY + h * 0.007f),
        size = Size(scrollW, scrollH), cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFFFCF4E0), Color(0xFFF5E7C9)),
            startY = scrollY, endY = scrollY + scrollH
        ),
        topLeft = Offset(scrollX, scrollY), size = Size(scrollW, scrollH),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        Color(0xFFB08D5F).copy(alpha = 0.55f),
        topLeft = Offset(scrollX + scrollW * 0.07f, scrollY + scrollH * 0.035f),
        size = Size(scrollW * 0.86f, scrollH * 0.93f),
        cornerRadius = CornerRadius(4f, 4f), style = Stroke(1.8f)
    )
    // Top + bottom rollers.
    drawRoundRect(
        Color(0xFF7A5638),
        topLeft = Offset(scrollX - scrollW * 0.06f, scrollY - h * 0.006f),
        size = Size(scrollW * 1.12f, h * 0.013f), cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        Color(0xFF7A5638),
        topLeft = Offset(scrollX - scrollW * 0.06f, scrollY + scrollH - h * 0.007f),
        size = Size(scrollW * 1.12f, h * 0.013f), cornerRadius = CornerRadius(6f, 6f)
    )
    // Branch: tapered main limb + two offshoots, ink-soft.
    val ink = Color(0xFF5A4433).copy(alpha = 0.82f)
    val branch = Path().apply {
        moveTo(scrollX + scrollW * 0.22f, scrollY + scrollH * 0.90f)
        quadraticTo(
            scrollX + scrollW * 0.38f, scrollY + scrollH * 0.62f,
            scrollX + scrollW * 0.58f, scrollY + scrollH * 0.40f
        )
        quadraticTo(
            scrollX + scrollW * 0.72f, scrollY + scrollH * 0.26f,
            scrollX + scrollW * 0.66f, scrollY + scrollH * 0.13f
        )
    }
    drawPath(branch, ink, style = Stroke(w * 0.009f, cap = StrokeCap.Round))
    val offshoot1 = Path().apply {
        moveTo(scrollX + scrollW * 0.50f, scrollY + scrollH * 0.50f)
        quadraticTo(
            scrollX + scrollW * 0.30f, scrollY + scrollH * 0.42f,
            scrollX + scrollW * 0.24f, scrollY + scrollH * 0.30f
        )
    }
    drawPath(offshoot1, ink, style = Stroke(w * 0.0055f, cap = StrokeCap.Round))
    val offshoot2 = Path().apply {
        moveTo(scrollX + scrollW * 0.62f, scrollY + scrollH * 0.34f)
        quadraticTo(
            scrollX + scrollW * 0.80f, scrollY + scrollH * 0.34f,
            scrollX + scrollW * 0.84f, scrollY + scrollH * 0.24f
        )
    }
    drawPath(offshoot2, ink, style = Stroke(w * 0.005f, cap = StrokeCap.Round))
    // Blossom clusters anchored on the branch (5 petals + heart).
    val blossoms = listOf(
        0.66f to 0.14f, 0.58f to 0.30f, 0.80f to 0.26f, 0.26f to 0.31f,
        0.44f to 0.46f, 0.64f to 0.44f, 0.34f to 0.62f, 0.50f to 0.68f
    )
    blossoms.forEachIndexed { i, (fx, fy) ->
        val cx = scrollX + scrollW * fx
        val cy = scrollY + scrollH * fy
        val r = scrollW * (0.075f + hash(i + 40) * 0.035f)
        for (petal in 0..4) {
            val a = petal / 5f * 2f * PI.toFloat() + i * 0.7f
            drawCircle(
                Color(0xFFF0B9C9).copy(alpha = 0.92f), r * 0.62f,
                Offset(cx + cos(a).toFloat() * r * 0.55f, cy + sin(a).toFloat() * r * 0.55f)
            )
        }
        drawCircle(Color(0xFFE58CA8), r * 0.34f, Offset(cx, cy))
        drawCircle(Color(0xFFC95F83), r * 0.15f, Offset(cx, cy))
    }
    // A few drifting petals below the branch.
    for (i in 0..4) {
        val px = scrollX + scrollW * (0.30f + hash(i + 90) * 0.45f)
        val py = scrollY + scrollH * (0.72f + hash(i + 95) * 0.18f)
        withTransform({ rotate(hash(i + 99) * 70f - 35f, Offset(px, py)) }) {
            drawOval(
                Color(0xFFF0B9C9).copy(alpha = 0.75f),
                topLeft = Offset(px - scrollW * 0.035f, py - scrollH * 0.012f),
                size = Size(scrollW * 0.07f, scrollH * 0.024f)
            )
        }
    }
    desk(h * 0.76f, Color(0xFF9A6A42), Color(0xFF6E4A2C))

    // Tea cup with steam, left of the jar.
    val cupX = w * 0.128f - shift
    val cupY = h * 0.828f
    drawOval(
        Color.Black.copy(alpha = 0.18f),
        topLeft = Offset(cupX - w * 0.075f, cupY + h * 0.018f),
        size = Size(w * 0.15f, h * 0.02f)
    )
    val cup = Path().apply {
        moveTo(cupX - w * 0.062f, cupY - h * 0.035f)
        quadraticTo(cupX, cupY + h * 0.035f, cupX + w * 0.062f, cupY - h * 0.035f)
        close()
    }
    drawPath(
        cup,
        Brush.horizontalGradient(
            listOf(Color(0xFF66755A), Color(0xFF8FA07E), Color(0xFF71826A)),
            startX = cupX - w * 0.062f, endX = cupX + w * 0.062f
        )
    )
    // Saucer.
    drawOval(
        Color(0xFF5F3D27).copy(alpha = 0.35f),
        topLeft = Offset(cupX - w * 0.072f, cupY + h * 0.020f),
        size = Size(w * 0.144f, h * 0.016f)
    )
    drawOval(
        Color(0xFFC98F4E),
        topLeft = Offset(cupX - w * 0.062f, cupY - h * 0.045f),
        size = Size(w * 0.124f, h * 0.02f)
    )
    drawSteam(cupX, cupY - h * 0.055f, w * 0.012f, timeMs, Color.White.copy(alpha = 0.55f))

    // Incense stick + smoke wisp.
    val incX = w * 0.222f - shift
    val incY = h * 0.856f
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
    val padX = w * 0.852f - shift
    val padY = h * 0.820f
    withTransform({ rotate(-6f, Offset(padX, padY)) }) {
        drawRoundRect(
            Color.Black.copy(alpha = 0.20f),
            topLeft = Offset(padX - w * 0.052f, padY - h * 0.022f),
            size = Size(w * 0.11f, h * 0.056f),
            cornerRadius = CornerRadius(4f, 4f)
        )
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
    // Pen resting diagonally across the pad, tip toward the jar.
    drawLine(
        Color.Black.copy(alpha = 0.18f),
        Offset(padX - w * 0.062f, padY + h * 0.034f),
        Offset(padX + w * 0.052f, padY - h * 0.004f),
        5f, StrokeCap.Round
    )
    drawLine(
        Color(0xFF6E4A2C),
        Offset(padX - w * 0.065f, padY + h * 0.030f),
        Offset(padX + w * 0.050f, padY - h * 0.008f),
        5f, StrokeCap.Round
    )
    drawCircle(Color(0xFFF2C94C), 4f, Offset(padX + w * 0.050f, padY - h * 0.008f))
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
    // Window frame + mullions (softened walnut, not near-black).
    drawPath(arch, Color(0xFF4A3423).copy(alpha = 0.92f), style = Stroke(7f))
    drawPath(arch, Color(0xFFF2C94C).copy(alpha = 0.14f), style = Stroke(2f))
    drawLine(
        Color(0xFF4A3423).copy(alpha = 0.70f),
        Offset(winX + winW / 2f, winTop + h * 0.02f),
        Offset(winX + winW / 2f, winBottom), 4f
    )
    drawLine(
        Color(0xFF4A3423).copy(alpha = 0.70f),
        Offset(winX, h * 0.38f), Offset(winX + winW, h * 0.38f), 4f
    )
    // Cool moonlight spill below the window.
    drawRect(
        brush = Brush.radialGradient(
            listOf(Color(0xFFB9C8E8).copy(alpha = 0.20f), Color.Transparent),
            center = Offset(w * 0.5f + shift, h * 0.66f), radius = w * 0.55f
        ),
        topLeft = Offset(0f, h * 0.40f), size = Size(w, h * 0.38f)
    )

    // Bookshelves flanking the window.
    drawBookshelf(w * 0.015f + shift * 0.5f, h * 0.08f, w * 0.20f, h * 0.66f, seed = 3)
    drawBookshelf(w * 0.785f + shift * 0.5f, h * 0.08f, w * 0.20f, h * 0.66f, seed = 17)

    desk(h * 0.76f, Color(0xFF6E4A2C), Color(0xFF4A2F1C))

    // Glowing lamp, right.
    val lampX = w * 0.845f - shift
    val lampBaseY = h * 0.850f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFD98A).copy(alpha = 0.55f), Color.Transparent),
            center = Offset(lampX, lampBaseY - h * 0.16f), radius = w * 0.30f
        ),
        radius = w * 0.30f, center = Offset(lampX, lampBaseY - h * 0.16f)
    )
    // Warm light cone pooling on the desk.
    val cone = Path().apply {
        moveTo(lampX - w * 0.055f, lampBaseY - h * 0.145f)
        lineTo(lampX + w * 0.055f, lampBaseY - h * 0.145f)
        lineTo(lampX + w * 0.16f, lampBaseY + h * 0.012f)
        lineTo(lampX - w * 0.16f, lampBaseY + h * 0.012f)
        close()
    }
    drawPath(
        cone,
        Brush.verticalGradient(
            listOf(Color(0xFFFFD98A).copy(alpha = 0.30f), Color.Transparent),
            startY = lampBaseY - h * 0.145f, endY = lampBaseY + h * 0.012f
        )
    )
    drawOval(
        Color.Black.copy(alpha = 0.30f),
        topLeft = Offset(lampX - w * 0.065f, lampBaseY - h * 0.004f),
        size = Size(w * 0.13f, h * 0.018f)
    )
    drawLine(
        Color(0xFF4A3423), Offset(lampX, lampBaseY),
        Offset(lampX, lampBaseY - h * 0.13f), 6f, StrokeCap.Round
    )
    drawOval(
        Color(0xFF4A3423),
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
    drawPath(
        shade,
        Brush.verticalGradient(
            listOf(Color(0xFFFFE3A3), Color(0xFFF2C94C), Color(0xFFD9A83C)),
            startY = lampBaseY - h * 0.20f, endY = lampBaseY - h * 0.13f
        )
    )
    drawPath(shade, Color(0xFFB8862B).copy(alpha = 0.45f), style = Stroke(2.5f))
    // Bright underside of the shade.
    drawOval(
        Color(0xFFFFF0C4).copy(alpha = 0.95f),
        topLeft = Offset(lampX - w * 0.072f, lampBaseY - h * 0.140f),
        size = Size(w * 0.144f, h * 0.020f)
    )

    // Stack of books + mug, left.
    val bookColors = listOf(Color(0xFF8C4A3C), Color(0xFF4A5E7D), Color(0xFF7D8C6F))
    var by = h * 0.852f
    bookColors.forEachIndexed { i, c ->
        val bw = w * (0.17f - i * 0.018f)
        drawRoundRect(
            Color.Black.copy(alpha = 0.28f),
            topLeft = Offset(w * 0.058f + i * w * 0.008f - shift, by - h * 0.021f),
            size = Size(bw, h * 0.026f),
            cornerRadius = CornerRadius(4f, 4f)
        )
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
    val mugX = w * 0.262f - shift
    val mugY = h * 0.848f
    drawOval(
        Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(mugX - w * 0.045f, mugY + h * 0.006f),
        size = Size(w * 0.09f, h * 0.016f)
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFF9B87CC), Color(0xFFC4B4EC), Color(0xFFA892D8)),
            startX = mugX - w * 0.032f, endX = mugX + w * 0.032f
        ),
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
        Color.Black.copy(alpha = 0.28f),
        topLeft = Offset(x + 3f, y + 5f), size = Size(w, h),
        cornerRadius = CornerRadius(5f, 5f)
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF453022), Color(0xFF38271B)),
            startY = y, endY = y + h
        ),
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
                    spineColors[(seed + row * 3 + i) % spineColors.size]
                        .copy(alpha = 0.94f),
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
            Color(0xFF5A4030),
            topLeft = Offset(x + w * 0.03f, shelfY),
            size = Size(w * 0.94f, rowH * 0.07f)
        )
        drawLine(
            Color(0xFFF2C94C).copy(alpha = 0.16f),
            Offset(x + w * 0.03f, shelfY),
            Offset(x + w * 0.97f, shelfY), 1.8f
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
    val winY = h * 0.055f
    val winW = w * 0.88f
    val winH = h * 0.685f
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
    val rainColor = Color.White.copy(alpha = 0.38f)
    for (i in 0..70) {
        val speed = 0.55f + hash(i + 9) * 0.7f
        val rx = winX + hash(i + 3) * winW
        val fall = ((timeMs * speed + hash(i + 17) * 4000f) % 1600f) / 1600f
        val ry = winY + fall * winH
        val len = winH * (0.035f + hash(i + 27) * 0.04f)
        drawLine(
            if (i % 9 == 0) Color.White.copy(alpha = 0.62f) else rainColor,
            Offset(rx, ry), Offset(rx - len * 0.18f, ry + len),
            strokeWidth = 1.9f, cap = StrokeCap.Round
        )
    }
    // Droplets clinging to the glass.
    for (i in 0..26) {
        val dx = winX + hash(i + 61) * winW
        val dy = winY + hash(i + 71) * winH
        drawCircle(Color.White.copy(alpha = 0.28f), 2.5f + hash(i) * 3f, Offset(dx, dy))
        drawCircle(Color.White.copy(alpha = 0.7f), 1.2f, Offset(dx - 1f, dy - 1f))
    }
    // Frame + cross bars + sill.
    val frame = Color(0xFF6E5744)
    drawRoundRect(
        frame.copy(alpha = 0.88f), topLeft = Offset(winX, winY), size = Size(winW, winH),
        cornerRadius = CornerRadius(10f, 10f), style = Stroke(8f)
    )
    drawRoundRect(
        Color.White.copy(alpha = 0.20f),
        topLeft = Offset(winX + 5f, winY + 5f), size = Size(winW - 10f, winH - 10f),
        cornerRadius = CornerRadius(8f, 8f), style = Stroke(1.8f)
    )
    drawLine(
        frame.copy(alpha = 0.72f),
        Offset(winX + winW / 2f, winY), Offset(winX + winW / 2f, winY + winH), 5f
    )
    drawLine(
        frame.copy(alpha = 0.72f),
        Offset(winX, winY + winH * 0.42f), Offset(winX + winW, winY + winH * 0.42f), 5f
    )
    // Condensation haze low on the glass.
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.22f)),
            startY = winY + winH * 0.62f, endY = winY + winH
        ),
        topLeft = Offset(winX, winY + winH * 0.62f),
        size = Size(winW, winH * 0.38f)
    )

    desk(h * 0.76f, Color(0xFF7A5638), Color(0xFF543A24))
    drawRoundRect(
        Color(0xFF6B4A2F),
        topLeft = Offset(winX - w * 0.02f, winY + winH),
        size = Size(winW + w * 0.04f, h * 0.018f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Lit candles either side.
    drawCandle(w * 0.135f - shift, h * 0.852f, h * 0.085f, timeMs)
    drawCandle(w * 0.212f - shift, h * 0.860f, h * 0.055f, timeMs + 500)

    // Potted plant, right.
    val potX = w * 0.848f - shift
    val potY = h * 0.852f
    val pot = Path().apply {
        moveTo(potX - w * 0.05f, potY - h * 0.055f)
        lineTo(potX + w * 0.05f, potY - h * 0.055f)
        lineTo(potX + w * 0.038f, potY)
        lineTo(potX - w * 0.038f, potY)
        close()
    }
    drawOval(
        Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(potX - w * 0.062f, potY - h * 0.004f),
        size = Size(w * 0.124f, h * 0.018f)
    )
    drawPath(
        pot,
        Brush.horizontalGradient(
            listOf(Color(0xFF9A5B3C), Color(0xFFC07A56), Color(0xFFA86648)),
            startX = potX - w * 0.05f, endX = potX + w * 0.05f
        )
    )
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
    drawOval(
        Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(x - w * 0.045f, baseY - size.height * 0.004f),
        size = Size(w * 0.09f, size.height * 0.016f)
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(
            listOf(Color(0xFFEADFC6), Color(0xFFFFF8E8), Color(0xFFE3D5BE)),
            startX = x - w * 0.026f, endX = x + w * 0.026f
        ),
        topLeft = Offset(x - w * 0.026f, baseY - height),
        size = Size(w * 0.052f, height),
        cornerRadius = CornerRadius(5f, 5f)
    )
    // Glass holder rim + base.
    drawRoundRect(
        Color.White.copy(alpha = 0.35f),
        topLeft = Offset(x - w * 0.033f, baseY - height * 0.98f),
        size = Size(w * 0.066f, height * 0.98f),
        cornerRadius = CornerRadius(6f, 6f), style = Stroke(2f)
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
        quadraticTo(
            x + w * 0.014f, baseY - height - flameH * 0.4f,
            x, baseY - height + 2f
        )
        quadraticTo(
            x - w * 0.014f, baseY - height - flameH * 0.4f,
            x, baseY - height - flameH
        )
        close()
    }
    drawPath(flame, Color(0xFFFFB84D))
    drawCircle(Color(0xFFFFE3A3), w * 0.007f, Offset(x, baseY - height - flameH * 0.32f))
}
