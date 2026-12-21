package com.anonamit.emptyjar.jar3d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import com.anonamit.emptyjar.data.Note
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Canvas fallback for the jar, used only when Filament cannot initialise.
 * Keeps the same interaction contract as the 3D engine (orbit, tap-to-extract,
 * lid toggle, shake, break ceremony) with simple 2.5D drawing.
 */

private data class FallbackSlip(
    val noteId: Long,
    val angle: Float,
    val radiusFrac: Float,
    val pileFrac: Float,
    val tilt: Float,
    val widthFrac: Float,
    val color: Color,
    val phase: Float
)

private val fallbackSlipColors = listOf(
    Color(0xFFFFFFFF), Color(0xFFFFF3D6), Color(0xFFFFE3EC),
    Color(0xFFE3F2E1), Color(0xFFE1EEFF), Color(0xFFFFE9C9)
)

@Composable
fun JarCanvasFallback(
    notes: List<Note>,
    modifier: Modifier = Modifier,
    gravity: StateFlow<Float3>,
    shakeEvents: SharedFlow<Unit>,
    reducedMotion: Boolean,
    feedback: JarFeedbackSink,
    onSlipSelected: (Long) -> Unit,
    lidOpenSignal: SharedFlow<Unit>,
    newSlipSignal: SharedFlow<Long>,
    breakSignal: SharedFlow<Unit>,
    onBreakFinished: () -> Unit
) {
    val rendered = notes.take(90)
    val slips = remember(rendered.map { it.id }) {
        rendered.mapIndexed { index, note ->
            val r = Random(9001 + index * 37)
            FallbackSlip(
                noteId = note.id,
                angle = r.nextFloat() * (2f * PI).toFloat(),
                radiusFrac = 0.25f + r.nextFloat() * 0.65f,
                pileFrac = if (rendered.size <= 1) 0f else index.toFloat() / (rendered.size - 1),
                tilt = -24f + r.nextFloat() * 48f,
                widthFrac = 0.20f + r.nextFloat() * 0.14f,
                color = fallbackSlipColors[index % fallbackSlipColors.size],
                phase = r.nextFloat() * (2f * PI).toFloat()
            )
        }
    }
    val fillLevel = (notes.size / 180f).coerceIn(0f, 1f)

    var rotation by remember { mutableFloatStateOf(0.6f) }
    var velocity by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var lidOpen by remember { mutableStateOf(false) }
    var broken by remember { mutableStateOf(false) }
    val jiggle = remember { Animatable(0f) }
    val drop = remember { Animatable(1f) }
    val breakProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentRotation by rememberUpdatedState(rotation)
    val currentSlips by rememberUpdatedState(slips)
    val currentLidOpen by rememberUpdatedState(lidOpen)

    fun shake() {
        feedback.onShake()
        scope.launch {
            jiggle.snapTo(1f)
            jiggle.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium))
        }
    }

    LaunchedEffect(shakeEvents) {
        shakeEvents.collect { shake() }
    }
    LaunchedEffect(lidOpenSignal) {
        lidOpenSignal.collect {
            if (!lidOpen) {
                lidOpen = true
                feedback.onLidToggle(true)
            }
        }
    }
    LaunchedEffect(newSlipSignal) {
        newSlipSignal.collect {
            lidOpen = true
            drop.snapTo(0f)
            drop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
            scope.launch {
                delay(900)
                lidOpen = false
                feedback.onLidToggle(false)
            }
        }
    }
    LaunchedEffect(breakSignal) {
        breakSignal.collect {
            if (!broken) {
                broken = true
                feedback.onSlipCollision(1f)
                breakProgress.animateTo(1f, tween(durationMillis = if (reducedMotion) 500 else 1500))
                onBreakFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val dt = ((now - last) / 1000f).coerceIn(0f, 0.05f)
            last = now
            if (!dragging && abs(velocity) > 0.001f && !reducedMotion) {
                rotation += velocity * dt
                velocity *= exp(-2.4f * dt)
            }
        }
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { dragging = true; velocity = 0f },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, dragAmount ->
                    change.consume()
                    rotation += dragAmount.x * 0.012f
                    velocity = dragAmount.x * 0.55f
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val cx = w / 2f
                        val jarW = w * 0.62f
                        val rimRx = jarW * 0.36f
                        val top = h * 0.10f
                        val lidCentre = Offset(cx + rimRx * 0.4f, top - 6f)
                        val lidDist = (offset - lidCentre).getDistance()
                        if (lidDist < rimRx * 0.8f) {
                            lidOpen = !currentLidOpen
                            feedback.onLidToggle(lidOpen)
                            return@detectTapGestures
                        }
                        val bellyRx = jarW / 2f
                        val pileBottom = top + h * 0.78f - bellyRx * 0.22f
                        val pileTop = pileBottom - fillLevel * h * 0.48f
                        var best: FallbackSlip? = null
                        var bestDist = Float.MAX_VALUE
                        for (slip in currentSlips) {
                            val rel = slip.angle + currentRotation
                            val x = cx + sin(rel) * bellyRx * 0.82f * slip.radiusFrac
                            val y = pileBottom - slip.pileFrac * (pileBottom - pileTop)
                            val d = (offset - Offset(x, y)).getDistance()
                            if (d < bestDist) {
                                bestDist = d
                                best = slip
                            }
                        }
                        val threshold = min(w, h) * 0.12f
                        if (best != null && bestDist < threshold) {
                            feedback.onSlipExtracted()
                            onSlipSelected(best.noteId)
                        } else {
                            shake()
                        }
                    },
                    onLongPress = { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val cx = w / 2f
                        val jarW = w * 0.62f
                        val bellyRx = jarW / 2f
                        val top = h * 0.10f
                        val pileBottom = top + h * 0.78f - bellyRx * 0.22f
                        val pileTop = pileBottom - fillLevel * h * 0.48f
                        var best: FallbackSlip? = null
                        var bestDist = Float.MAX_VALUE
                        for (slip in currentSlips) {
                            val rel = slip.angle + currentRotation
                            val x = cx + sin(rel) * bellyRx * 0.82f * slip.radiusFrac
                            val y = pileBottom - slip.pileFrac * (pileBottom - pileTop)
                            val d = (offset - Offset(x, y)).getDistance()
                            if (d < bestDist) {
                                bestDist = d
                                best = slip
                            }
                        }
                        if (best != null && bestDist < min(w, h) * 0.12f) {
                            feedback.onSlipExtracted()
                            onSlipSelected(best.noteId)
                        }
                    }
                )
            }
    ) {
        drawFallbackJar(
            slips = slips,
            fillLevel = fillLevel,
            rotation = rotation,
            jiggleAmp = jiggle.value,
            dropProgress = drop.value,
            breakProgress = breakProgress.value,
            lidOpen = lidOpen,
            timeMs = System.currentTimeMillis()
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFallbackJar(
    slips: List<FallbackSlip>,
    fillLevel: Float,
    rotation: Float,
    jiggleAmp: Float,
    dropProgress: Float,
    breakProgress: Float,
    lidOpen: Boolean,
    timeMs: Long
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val jarW = w * 0.62f
    val jarH = h * 0.78f
    val top = h * 0.10f
    val bottom = top + jarH
    val rimRx = jarW * 0.36f
    val rimRy = rimRx * 0.20f
    val bellyRx = jarW / 2f
    val baseRy = bellyRx * 0.16f

    drawOval(
        color = Color(0xFF3E2C1A).copy(alpha = 0.16f),
        topLeft = Offset(cx - bellyRx * 1.05f, bottom - baseRy * 0.4f),
        size = Size(bellyRx * 2.1f, baseRy * 2.2f)
    )

    fun bodyPath(): Path = Path().apply {
        moveTo(cx - rimRx, top + rimRy)
        lineTo(cx - rimRx, top + jarH * 0.16f)
        cubicTo(
            cx - bellyRx, top + jarH * 0.30f,
            cx - bellyRx, top + jarH * 0.55f,
            cx - bellyRx * 0.96f, bottom - baseRy
        )
        quadraticTo(cx, bottom + baseRy * 0.9f, cx + bellyRx * 0.96f, bottom - baseRy)
        cubicTo(
            cx + bellyRx, top + jarH * 0.55f,
            cx + bellyRx, top + jarH * 0.30f,
            cx + rimRx, top + jarH * 0.16f
        )
        lineTo(cx + rimRx, top + rimRy)
        quadraticTo(cx, top + rimRy * 2.6f, cx - rimRx, top + rimRy)
        close()
    }

    val glass = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFF6E0).copy(alpha = 0.55f),
            Color(0xFFFFE9BE).copy(alpha = 0.35f),
            Color(0xFFFFD98A).copy(alpha = 0.45f)
        ),
        startY = top,
        endY = bottom
    )

    val broken = breakProgress > 0f
    val pileBottom = bottom - baseRy * 1.4f
    val pileTop = pileBottom - fillLevel * jarH * 0.62f

    fun drawSlips() {
        val projected = slips.map { slip ->
            val rel = slip.angle + rotation
            val depth = cos(rel)
            val x = cx + sin(rel) * bellyRx * 0.82f * slip.radiusFrac
            val y = pileBottom - slip.pileFrac * (pileBottom - pileTop)
            Triple(slip, Offset(x, y), depth)
        }.sortedBy { it.third }

        for ((slip, pos, depth) in projected) {
            val frontness = (depth + 1f) / 2f
            val scale = 0.72f + 0.34f * frontness
            val alpha = (0.5f + 0.5f * frontness) * (1f - breakProgress * 0.15f)
            val jig = sin(timeMs / 90f + slip.phase) * jiggleAmp * 7f
            val spillX = (pos.x - cx) * breakProgress * 1.7f
            val spillY = breakProgress * breakProgress * (h * 0.10f) + sin(slip.phase) * breakProgress * 10f
            val sw = jarW * slip.widthFrac * scale
            val sh = sw * 0.42f
            val x = pos.x + spillX
            val y = pos.y + jig + spillY
            rotate(degrees = slip.tilt + jiggleAmp * sin(slip.phase) * 10f, pivot = Offset(x, y)) {
                drawRoundRect(
                    color = slip.color.copy(alpha = alpha),
                    topLeft = Offset(x - sw / 2, y - sh / 2),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                val lineColor = Color(0xFF8A6D4F).copy(alpha = 0.45f * alpha)
                drawLine(
                    lineColor,
                    Offset(x - sw * 0.32f, y - sh * 0.12f),
                    Offset(x + sw * 0.30f, y - sh * 0.12f),
                    strokeWidth = 1.6f, cap = StrokeCap.Round
                )
                drawLine(
                    lineColor,
                    Offset(x - sw * 0.32f, y + sh * 0.16f),
                    Offset(x + sw * 0.14f, y + sh * 0.16f),
                    strokeWidth = 1.6f, cap = StrokeCap.Round
                )
            }
        }
    }

    if (!broken) {
        clipPath(bodyPath()) { drawSlips() }
    } else {
        drawSlips()
    }

    if (dropProgress < 1f && !broken) {
        val t = dropProgress
        val startY = top - h * 0.06f
        val endY = pileTop - 6f
        val y = startY + (endY - startY) * t
        val x = cx + sin(rotation) * bellyRx * 0.2f
        val sw = jarW * 0.30f
        val sh = sw * 0.42f
        rotate(degrees = -14f + 20f * t, pivot = Offset(x, y)) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(x - sw / 2, y - sh / 2),
                size = Size(sw, sh),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }

    if (!broken) {
        drawPath(bodyPath(), brush = glass)
        drawPath(bodyPath(), color = Color(0xFF9C6B1E).copy(alpha = 0.75f), style = Stroke(width = 3.5f))
        drawArc(
            color = Color(0xFF9C6B1E).copy(alpha = 0.9f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rimRx, top),
            size = Size(rimRx * 2, rimRy * 2),
            style = Stroke(width = 4f)
        )
        // Lid: closed on the rim, or hinged open beside it.
        val lidX = if (lidOpen) cx + rimRx * 1.35f else cx
        val lidY = if (lidOpen) top - rimRy * 1.6f else top - rimRy * 0.4f
        rotate(degrees = if (lidOpen) -55f else 0f, pivot = Offset(lidX, lidY)) {
            drawRoundRect(
                color = Color(0xFFB7791F),
                topLeft = Offset(lidX - rimRx * 0.62f, lidY - 7f),
                size = Size(rimRx * 1.24f, 14f),
                cornerRadius = CornerRadius(7f, 7f)
            )
        }
    } else {
        val impact = Offset(cx - bellyRx * 0.25f, top + jarH * 0.42f)
        val crackAlpha = (1f - breakProgress * 1.4f).coerceIn(0f, 1f)
        val crackReach = min(breakProgress * 2.2f, 1f)
        val crackAngles = listOf(-2.6f, -1.9f, -1.2f, -0.5f, 0.2f, 0.9f, 1.7f, 2.5f)
        for ((i, a) in crackAngles.withIndex()) {
            val len = bellyRx * (0.5f + (i % 3) * 0.22f) * crackReach
            val end = Offset(impact.x + cos(a) * len, impact.y + sin(a) * len)
            drawLine(
                Color(0xFF6B4A12).copy(alpha = crackAlpha * 0.9f),
                impact, end, strokeWidth = 2.2f, cap = StrokeCap.Round
            )
        }
        val glassAlpha = (1f - breakProgress * 0.85f).coerceIn(0f, 1f)
        for (i in 0 until 7) {
            val r = Random(500 + i)
            val dirX = (r.nextFloat() - 0.5f) * 2f
            val spread = breakProgress * w * 0.10f
            val baseX = cx + (i - 3) * bellyRx * 0.24f + dirX * spread
            val baseY = top + jarH * (0.25f + r.nextFloat() * 0.5f) +
                breakProgress * breakProgress * jarH * 0.22f
            val sw = bellyRx * (0.3f + r.nextFloat() * 0.25f)
            val sh = jarH * (0.18f + r.nextFloat() * 0.2f)
            val shard = Path().apply {
                moveTo(baseX - sw / 2, baseY)
                lineTo(baseX + sw / 2, baseY - sh * 0.3f)
                lineTo(baseX + sw * 0.2f, baseY + sh)
                lineTo(baseX - sw * 0.35f, baseY + sh * 0.7f)
                close()
            }
            drawPath(shard, brush = glass, alpha = glassAlpha)
            drawPath(shard, color = Color(0xFF9C6B1E).copy(alpha = glassAlpha), style = Stroke(width = 2f))
        }
    }
}
