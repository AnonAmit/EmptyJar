package com.anonamit.emptyjar.ui.moment

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.domain.MomentKind
import com.anonamit.emptyjar.domain.momentKind
import com.anonamit.emptyjar.domain.paperIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The painted apothecary jar (v4): clear glass with edge speculars,
 * speckled domed cork, twine + hanging sun/moon tag, woven coaster,
 * and a pile of pastel folded slips — one per real note. Pure Canvas,
 * so the Filament native-crash class cannot happen here.
 */

data class JarGeometry(
    val cx: Float,
    val baseY: Float,
    val jarW: Float,
    val jarH: Float,
    val mouthY: Float,
    val neckHalfW: Float
)

fun jarGeometry(size: Size, preset: JarViewPreset, parallaxX: Float): JarGeometry {
    val (scale, squash, yShift) = when (preset) {
        JarViewPreset.FRONT -> Triple(1f, 1f, 0f)
        JarViewPreset.TOP -> Triple(1.14f, 0.80f, size.height * 0.045f)
        JarViewPreset.SIDE -> Triple(0.84f, 1.03f, -size.height * 0.01f)
    }
    val jarW = minOf(size.width * 0.60f, size.height * 0.62f) * scale
    val jarH = jarW * 1.28f * squash
    val baseY = size.height * 0.805f + yShift
    return JarGeometry(
        cx = size.width * 0.5f + parallaxX * size.width * 0.02f,
        baseY = baseY,
        jarW = jarW,
        jarH = jarH,
        mouthY = baseY - jarH,
        neckHalfW = jarW * 0.30f
    )
}

data class SlipPlacement(
    val note: Note,
    val center: Offset,
    val rotation: Float,
    val width: Float,
    val height: Float
)

private fun hashOf(seed: Long, salt: Int): Float {
    val v = sin((seed * 31 + salt * 7919).toDouble() * 0.0137) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat()
}

/** Deterministic pile layout: same note always rests in the same place. */
fun slipPlacements(notes: List<Note>, geo: JarGeometry): List<SlipPlacement> {
    if (notes.isEmpty()) return emptyList()
    val visible = notes.take(90)
    val slipW = geo.jarW * 0.34f
    val slipH = slipW * 0.60f
    val pileBottom = geo.baseY - geo.jarH * 0.07f
    val pileTop = geo.mouthY + geo.jarH * 0.30f
    val perRow = 3
    val rows = (visible.size + perRow - 1) / perRow
    val rowStep = if (rows <= 1) 0f else
        minOf(slipH * 0.52f, (pileBottom - pileTop) / rows)
    return visible.mapIndexed { index, note ->
        val seed = note.id * 1000003L + note.createdAt
        val row = index / perRow
        val col = index % perRow
        val colX = geo.cx + (col - 1) * geo.jarW * 0.24f +
            (hashOf(seed, 1) - 0.5f) * geo.jarW * 0.10f
        val y = pileBottom - slipH / 2f - row * rowStep +
            (hashOf(seed, 2) - 0.5f) * slipH * 0.35f
        SlipPlacement(
            note = note,
            center = Offset(colX, y),
            rotation = (hashOf(seed, 3) - 0.5f) * 56f,
            width = slipW * (0.9f + hashOf(seed, 4) * 0.2f),
            height = slipH
        )
    }
}

private fun jarBodyPath(geo: JarGeometry): Path {
    val halfW = geo.jarW / 2f
    val neck = geo.neckHalfW
    val top = geo.mouthY
    val shoulderY = top + geo.jarH * 0.16f
    val base = geo.baseY
    val corner = geo.jarW * 0.10f
    return Path().apply {
        moveTo(geo.cx - neck, top)
        lineTo(geo.cx - neck, top + geo.jarH * 0.05f)
        quadraticBezierTo(
            geo.cx - halfW, top + geo.jarH * 0.07f,
            geo.cx - halfW, shoulderY + geo.jarH * 0.10f
        )
        lineTo(geo.cx - halfW, base - corner)
        quadraticBezierTo(geo.cx - halfW, base, geo.cx - halfW + corner, base)
        lineTo(geo.cx + halfW - corner, base)
        quadraticBezierTo(geo.cx + halfW, base, geo.cx + halfW, base - corner)
        lineTo(geo.cx + halfW, shoulderY + geo.jarH * 0.10f)
        quadraticBezierTo(
            geo.cx + halfW, top + geo.jarH * 0.07f,
            geo.cx + neck, top + geo.jarH * 0.05f
        )
        lineTo(geo.cx + neck, top)
        close()
    }
}

fun DrawScope.drawMomentJar(
    notes: List<Note>,
    preset: JarViewPreset,
    parallaxX: Float,
    tiltY: Float,
    timeMs: Long,
    highlightKind: MomentKind?,
    replayNoteId: Long?,
    sealed: Boolean,
    corkLift: Float,
    dropProgress: Float?,
    dropKind: MomentKind,
    dropPaper: Int,
    stirPhase: Float,
    breakProgress: Float,
    reducedMotion: Boolean
) {
    val geo = jarGeometry(size, preset, parallaxX)
    val w = size.width
    val h = size.height

    // Dust motes drifting in the light.
    if (!reducedMotion) {
        for (i in 0..16) {
            val mx = w * (0.12f + hashOf(i.toLong(), 5) * 0.76f) +
                sin(timeMs / 2600f + i * 1.3f) * w * 0.012f
            val my = h * (0.10f + hashOf(i.toLong(), 6) * 0.62f) +
                cos(timeMs / 3100f + i) * h * 0.012f
            drawCircle(
                Color.White.copy(alpha = 0.28f),
                1.8f + hashOf(i.toLong(), 7) * 2.4f, Offset(mx, my)
            )
        }
    }

    // Contact shadow + woven coaster.
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent),
            center = Offset(geo.cx, geo.baseY + geo.jarH * 0.035f),
            radius = geo.jarW * 0.72f
        ),
        topLeft = Offset(geo.cx - geo.jarW * 0.72f, geo.baseY - geo.jarH * 0.015f),
        size = Size(geo.jarW * 1.44f, geo.jarH * 0.10f)
    )
    val coasterW = geo.jarW * 1.18f
    val coasterH = geo.jarH * 0.075f
    drawOval(
        Color(0xFFB98A5E),
        topLeft = Offset(geo.cx - coasterW / 2f, geo.baseY - coasterH * 0.28f),
        size = Size(coasterW, coasterH)
    )
    for (ring in 1..3) {
        val rw = coasterW * (1f - ring * 0.16f)
        val rh = coasterH * (1f - ring * 0.16f)
        drawOval(
            Color(0xFF8A5A3B).copy(alpha = 0.55f),
            topLeft = Offset(geo.cx - rw / 2f, geo.baseY - coasterH * 0.28f + (coasterH - rh) / 2f),
            size = Size(rw, rh),
            style = Stroke(2.5f)
        )
    }

    val body = jarBodyPath(geo)

    // Back glass tint.
    drawPath(
        body,
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.20f),
                Color(0xFFEAF2F0).copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.16f)
            ),
            startY = geo.mouthY, endY = geo.baseY
        )
    )

    // Paper slips, clipped inside the glass.
    val placements = slipPlacements(notes, geo)
    clipPath(body) {
        placements.forEach { slip ->
            val isReplay = slip.note.id == replayNoteId
            val dimmed = highlightKind != null &&
                slip.note.momentKind != highlightKind && !isReplay
            val stir = if (stirPhase > 0f) {
                sin(stirPhase * PI.toFloat() * 3f + slip.note.id) * stirPhase
            } else 0f
            val spillX = breakProgress *
                (slip.center.x - geo.cx) * 1.6f
            val spillY = breakProgress * geo.jarH * 0.22f *
                (0.5f + hashOf(slip.note.id, 9))
            val lift = if (isReplay) geo.jarH * 0.05f else 0f
            drawSlip(
                center = Offset(
                    slip.center.x + stir * geo.jarW * 0.03f + spillX,
                    slip.center.y - lift + spillY -
                        kotlin.math.abs(stir) * geo.jarH * 0.02f
                ),
                width = slip.width * if (isReplay) 1.18f else 1f,
                height = slip.height * if (isReplay) 1.18f else 1f,
                rotation = slip.rotation + stir * 14f,
                color = if (sealed) Color(0xFFF3EAD2)
                else paperColor(slip.note.momentKind, slip.note.paperIndex),
                alpha = if (dimmed) 0.32f else 1f,
                glow = isReplay || (highlightKind != null && !dimmed)
            )
        }

        // Falling slip during the add ritual.
        if (dropProgress != null) {
            val p = dropProgress.coerceIn(0f, 1f)
            val eased = 1f - (1f - p) * (1f - p)
            val pileY = geo.baseY - geo.jarH * 0.16f -
                minOf(notes.size, 24) * geo.jarH * 0.006f
            val y = geo.mouthY - geo.jarH * 0.20f +
                (pileY - (geo.mouthY - geo.jarH * 0.20f)) * eased
            val flutter = sin(p * PI.toFloat() * 4f) * geo.jarW * 0.10f * (1f - p)
            drawSlip(
                center = Offset(geo.cx + flutter, y),
                width = geo.jarW * 0.34f,
                height = geo.jarW * 0.20f,
                rotation = sin(p * PI.toFloat() * 3f) * 24f * (1f - p),
                color = paperColor(dropKind, dropPaper),
                alpha = 1f,
                glow = true
            )
        }

        // Thick glass base.
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.38f)),
                startY = geo.baseY - geo.jarH * 0.075f, endY = geo.baseY
            ),
            topLeft = Offset(geo.cx - geo.jarW / 2f, geo.baseY - geo.jarH * 0.075f),
            size = Size(geo.jarW, geo.jarH * 0.075f)
        )
    }

    // Front glass: edge speculars + outline.
    val glassAlpha = 1f - breakProgress * 0.55f
    drawPath(
        body,
        Color(0xFF7A6A55).copy(alpha = 0.55f * glassAlpha),
        style = Stroke(3f)
    )
    val spec = Path().apply {
        moveTo(geo.cx - geo.jarW * 0.40f, geo.mouthY + geo.jarH * 0.24f)
        quadraticBezierTo(
            geo.cx - geo.jarW * 0.45f, geo.mouthY + geo.jarH * 0.55f,
            geo.cx - geo.jarW * 0.39f, geo.baseY - geo.jarH * 0.10f
        )
    }
    drawPath(
        spec, Color.White.copy(alpha = 0.75f * glassAlpha),
        style = Stroke(geo.jarW * 0.028f, cap = StrokeCap.Round)
    )
    val spec2 = Path().apply {
        moveTo(geo.cx + geo.jarW * 0.41f, geo.mouthY + geo.jarH * 0.30f)
        quadraticBezierTo(
            geo.cx + geo.jarW * 0.45f, geo.mouthY + geo.jarH * 0.55f,
            geo.cx + geo.jarW * 0.40f, geo.baseY - geo.jarH * 0.16f
        )
    }
    drawPath(
        spec2, Color.White.copy(alpha = 0.40f * glassAlpha),
        style = Stroke(geo.jarW * 0.016f, cap = StrokeCap.Round)
    )
    // Shoulder sheen.
    drawArc(
        Color.White.copy(alpha = 0.5f * glassAlpha),
        startAngle = 195f, sweepAngle = 70f, useCenter = false,
        topLeft = Offset(geo.cx - geo.jarW * 0.46f, geo.mouthY + geo.jarH * 0.02f),
        size = Size(geo.jarW * 0.92f, geo.jarH * 0.30f),
        style = Stroke(geo.jarW * 0.018f, cap = StrokeCap.Round)
    )

    // Crack lines during the break ceremony.
    if (breakProgress > 0f) {
        val impact = Offset(geo.cx - geo.jarW * 0.10f, geo.mouthY + geo.jarH * 0.42f)
        for (i in 0..8) {
            val angle = i / 9f * 2f * PI.toFloat() + 0.3f
            val len = geo.jarW * (0.22f + hashOf(i.toLong(), 11) * 0.30f) *
                minOf(1f, breakProgress * 2.2f)
            val mid = Offset(
                impact.x + cos(angle) * len * 0.55f,
                impact.y + sin(angle) * len * 0.40f
            )
            val end = Offset(
                impact.x + cos(angle + 0.25f) * len,
                impact.y + sin(angle + 0.25f) * len * 0.72f
            )
            val crack = Path().apply {
                moveTo(impact.x, impact.y)
                lineTo(mid.x, mid.y)
                lineTo(end.x, end.y)
            }
            drawPath(
                crack, Color.White.copy(alpha = 0.85f),
                style = Stroke(2.2f, cap = StrokeCap.Round)
            )
        }
        // Flying shards.
        for (i in 0..7) {
            val angle = hashOf(i.toLong(), 13) * 2f * PI.toFloat()
            val dist = breakProgress * geo.jarW * (0.5f + hashOf(i.toLong(), 14) * 0.5f)
            val sx = geo.cx + cos(angle) * dist
            val sy = geo.mouthY + geo.jarH * 0.45f + sin(angle) * dist * 0.6f +
                breakProgress * breakProgress * geo.jarH * 0.25f
            val shard = Path().apply {
                moveTo(sx, sy)
                lineTo(sx + geo.jarW * 0.05f, sy + geo.jarH * 0.02f)
                lineTo(sx + geo.jarW * 0.01f, sy + geo.jarH * 0.055f)
                close()
            }
            drawPath(shard, Color.White.copy(alpha = 0.55f * (1f - breakProgress * 0.5f)))
            drawPath(shard, Color(0xFF7A6A55).copy(alpha = 0.4f), style = Stroke(1.5f))
        }
    }

    // Mouth rim.
    drawOval(
        Color.White.copy(alpha = 0.35f * glassAlpha),
        topLeft = Offset(geo.cx - geo.neckHalfW, geo.mouthY - geo.jarH * 0.018f),
        size = Size(geo.neckHalfW * 2f, geo.jarH * 0.036f)
    )
    drawOval(
        Color(0xFF7A6A55).copy(alpha = 0.5f * glassAlpha),
        topLeft = Offset(geo.cx - geo.neckHalfW, geo.mouthY - geo.jarH * 0.018f),
        size = Size(geo.neckHalfW * 2f, geo.jarH * 0.036f),
        style = Stroke(2.5f)
    )

    drawTwineAndTag(geo, notes, tiltY, breakProgress)
    drawCork(geo, corkLift, breakProgress)
}

private fun DrawScope.drawSlip(
    center: Offset,
    width: Float,
    height: Float,
    rotation: Float,
    color: Color,
    alpha: Float,
    glow: Boolean
) {
    withTransform({ rotate(rotation, center) }) {
        if (glow) {
            drawRoundRect(
                Color.White.copy(alpha = 0.55f * alpha),
                topLeft = Offset(center.x - width / 2f - 5f, center.y - height / 2f - 5f),
                size = Size(width + 10f, height + 10f),
                cornerRadius = CornerRadius(8f, 8f)
            )
        }
        // Soft shadow, paper body, folded corner, crease + ink lines.
        drawRoundRect(
            Color.Black.copy(alpha = 0.16f * alpha),
            topLeft = Offset(center.x - width / 2f + 3f, center.y - height / 2f + 5f),
            size = Size(width, height),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color.copy(alpha = alpha),
            topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
            size = Size(width, height),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            Color.Black.copy(alpha = 0.10f * alpha),
            topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
            size = Size(width, height),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(1.6f)
        )
        val fold = width * 0.20f
        val foldPath = Path().apply {
            moveTo(center.x + width / 2f - fold, center.y - height / 2f)
            lineTo(center.x + width / 2f, center.y - height / 2f + fold)
            lineTo(center.x + width / 2f - fold, center.y - height / 2f + fold)
            close()
        }
        drawPath(foldPath, Color.Black.copy(alpha = 0.13f * alpha))
        drawLine(
            Color.Black.copy(alpha = 0.10f * alpha),
            Offset(center.x, center.y - height / 2f + 4f),
            Offset(center.x, center.y + height / 2f - 4f),
            strokeWidth = 2f
        )
        for (line in 0..1) {
            val ly = center.y - height * 0.14f + line * height * 0.30f
            drawLine(
                Color(0xFF6B4F3A).copy(alpha = 0.35f * alpha),
                Offset(center.x - width * 0.34f, ly),
                Offset(center.x + width * (0.10f + line * 0.14f), ly),
                strokeWidth = 2.4f, cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawCork(geo: JarGeometry, lift: Float, breakProgress: Float) {
    if (breakProgress > 0.4f) return
    val liftX = lift * geo.jarW * 0.42f
    val liftY = -lift * geo.jarH * 0.16f
    val cx = geo.cx + liftX
    val corkW = geo.neckHalfW * 2.06f
    val corkH = geo.jarH * 0.13f
    val topY = geo.mouthY - corkH * 0.72f + liftY
    withTransform({ rotate(lift * 18f, Offset(cx, topY + corkH / 2f)) }) {
        val cork = Path().apply {
            moveTo(cx - corkW * 0.44f, topY + corkH)
            lineTo(cx - corkW * 0.50f, topY + corkH * 0.34f)
            quadraticBezierTo(cx, topY - corkH * 0.30f, cx + corkW * 0.50f, topY + corkH * 0.34f)
            lineTo(cx + corkW * 0.44f, topY + corkH)
            close()
        }
        drawPath(
            cork,
            Brush.horizontalGradient(
                listOf(
                    MomentColors.CorkDark, MomentColors.Cork,
                    Color(0xFFE0BC8E), MomentColors.Cork, MomentColors.CorkDark
                ),
                startX = cx - corkW / 2f, endX = cx + corkW / 2f
            )
        )
        drawPath(cork, Color(0xFF7A5638).copy(alpha = 0.6f), style = Stroke(2.5f))
        // Speckles.
        for (i in 0..42) {
            val sx = cx + (hashOf(i.toLong(), 21) - 0.5f) * corkW * 0.86f
            val sy = topY + corkH * (0.08f + hashOf(i.toLong(), 22) * 0.84f)
            drawCircle(
                Color(0xFF8A5F3C).copy(alpha = 0.35f + hashOf(i.toLong(), 23) * 0.3f),
                1.6f + hashOf(i.toLong(), 24) * 2.6f, Offset(sx, sy)
            )
        }
        // Domed top highlight.
        drawArc(
            Color.White.copy(alpha = 0.35f),
            startAngle = 200f, sweepAngle = 110f, useCenter = false,
            topLeft = Offset(cx - corkW * 0.42f, topY - corkH * 0.18f),
            size = Size(corkW * 0.84f, corkH * 0.85f),
            style = Stroke(4f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawTwineAndTag(
    geo: JarGeometry,
    notes: List<Note>,
    tiltY: Float,
    breakProgress: Float
) {
    if (breakProgress > 0.4f) return
    val neckY = geo.mouthY + geo.jarH * 0.055f
    val twine = Color(0xFFA67C52)
    for (i in 0..1) {
        drawArc(
            twine,
            startAngle = 8f, sweepAngle = 164f, useCenter = false,
            topLeft = Offset(
                geo.cx - geo.neckHalfW * 1.04f,
                neckY - geo.jarH * 0.028f + i * geo.jarH * 0.020f
            ),
            size = Size(geo.neckHalfW * 2.08f, geo.jarH * 0.056f),
            style = Stroke(3.2f)
        )
    }
    // Bow on the left of the neck.
    val bowC = Offset(geo.cx - geo.neckHalfW * 0.92f, neckY + geo.jarH * 0.012f)
    drawOval(
        twine, topLeft = Offset(bowC.x - geo.jarW * 0.055f, bowC.y - geo.jarH * 0.020f),
        size = Size(geo.jarW * 0.06f, geo.jarH * 0.032f), style = Stroke(3f)
    )
    drawOval(
        twine, topLeft = Offset(bowC.x + geo.jarW * 0.002f, bowC.y - geo.jarH * 0.024f),
        size = Size(geo.jarW * 0.06f, geo.jarH * 0.032f), style = Stroke(3f)
    )
    drawCircle(Color(0xFF8A5F3C), 4f, bowC)

    // Hanging tag with sun (more good) or moon (more tough).
    val good = notes.count { it.momentKind == MomentKind.GOOD }
    val tough = notes.size - good
    val swing = tiltY.coerceIn(-1f, 1f) * 8f
    val anchor = Offset(geo.cx + geo.neckHalfW * 0.80f, neckY + geo.jarH * 0.01f)
    val tagW = geo.jarW * 0.17f
    val tagH = geo.jarH * 0.13f
    val tagC = Offset(
        anchor.x + geo.jarW * 0.05f + swing * 1.4f,
        anchor.y + geo.jarH * 0.115f
    )
    drawLine(twine, anchor, Offset(tagC.x, tagC.y - tagH / 2f), 2.6f, StrokeCap.Round)
    withTransform({ rotate(9f + swing, tagC) }) {
        drawRoundRect(
            Color.Black.copy(alpha = 0.15f),
            topLeft = Offset(tagC.x - tagW / 2f + 3f, tagC.y - tagH / 2f + 4f),
            size = Size(tagW, tagH), cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            Color(0xFFFBF3DF),
            topLeft = Offset(tagC.x - tagW / 2f, tagC.y - tagH / 2f),
            size = Size(tagW, tagH), cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            Color(0xFFB08D5F).copy(alpha = 0.7f),
            topLeft = Offset(tagC.x - tagW / 2f, tagC.y - tagH / 2f),
            size = Size(tagW, tagH), cornerRadius = CornerRadius(8f, 8f),
            style = Stroke(2f)
        )
        drawCircle(
            Color(0xFF8A5F3C), 3.5f,
            Offset(tagC.x, tagC.y - tagH / 2f + tagH * 0.14f)
        )
        val emblemC = Offset(tagC.x, tagC.y + tagH * 0.10f)
        if (good >= tough) {
            // Sun.
            for (i in 0..7) {
                val a = i / 8f * 2f * PI.toFloat()
                drawLine(
                    Color(0xFFE8A93C),
                    Offset(
                        emblemC.x + cos(a) * tagW * 0.20f,
                        emblemC.y + sin(a) * tagW * 0.20f
                    ),
                    Offset(
                        emblemC.x + cos(a) * tagW * 0.30f,
                        emblemC.y + sin(a) * tagW * 0.30f
                    ),
                    strokeWidth = 3f, cap = StrokeCap.Round
                )
            }
            drawCircle(MomentColors.Butter, tagW * 0.17f, emblemC)
            drawCircle(Color(0xFFE8A93C), tagW * 0.17f, emblemC, style = Stroke(2f))
        } else {
            // Crescent moon.
            drawCircle(MomentColors.Lavender, tagW * 0.20f, emblemC)
            drawCircle(
                Color(0xFFFBF3DF), tagW * 0.17f,
                Offset(emblemC.x + tagW * 0.11f, emblemC.y - tagW * 0.05f)
            )
        }
    }
}
