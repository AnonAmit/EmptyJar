package com.anonamit.emptyjar.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** One paper slip living inside the jar, in cylindrical jar space. */
private data class Slip(
    val angle: Float,      // position around the jar, radians
    val radiusFrac: Float, // 0 = centre, 1 = against the glass
    val pileFrac: Float,   // 0 = bottom of pile, 1 = top of pile
    val tilt: Float,       // paper rotation, degrees
    val widthFrac: Float,
    val color: Color,
    val phase: Float       // jiggle phase
)

private val slipColors = listOf(
    Color(0xFFFFFFFF), Color(0xFFFFF3D6), Color(0xFFFFE3EC),
    Color(0xFFE3F2E1), Color(0xFFE1EEFF), Color(0xFFFFE9C9)
)

private fun buildSlips(count: Int): List<Slip> {
    val rendered = min(count, 120)
    return (0 until rendered).map { i ->
        val r = Random(9_001 + i * 37)
        Slip(
            angle = r.nextFloat() * (2f * PI).toFloat(),
            radiusFrac = 0.25f + r.nextFloat() * 0.65f,
            pileFrac = if (rendered <= 1) 0f else i.toFloat() / (rendered - 1),
            tilt = -24f + r.nextFloat() * 48f,
            widthFrac = 0.20f + r.nextFloat() * 0.14f,
            color = slipColors[i % slipColors.size],
            phase = r.nextFloat() * (2f * PI).toFloat()
        )
    }
}

/**
 * The EmptyJar itself: a pseudo-3D glass jar you can spin.
 *
 * - Drag sideways to rotate around the Y axis; slips parallax with real
 *   depth (back slips dimmer and smaller, front slips bright), and the
 *   glass highlight drifts the other way. Vertical drag tilts a little.
 * - Release and it keeps spinning with inertia, easing to a stop.
 * - Tap the jar to shake it: slips jiggle and resettle on a spring.
 * - When [noteCount] grows, a fresh slip drops in from the rim and
 *   bounces onto the pile.
 * - [breakProgress] 0..1 drives the break: cracks spread, shards burst,
 *   slips spill out.
 */
@Composable
fun Jar3D(
    noteCount: Int,
    modifier: Modifier = Modifier,
    breakProgress: Float = 0f,
    interactive: Boolean = true
) {
    val slips = remember(noteCount) { buildSlips(noteCount) }
    val fillLevel = (noteCount / 180f).coerceIn(0f, 1f)

    var rotation by remember { mutableFloatStateOf(0.6f) }
    var velocity by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var tilt by remember { mutableFloatStateOf(0f) }
    var sensorTilt by remember { mutableFloatStateOf(0f) }

    val jiggle = remember { Animatable(0f) }
    val drop = remember { Animatable(1f) } // 1 = settled, 0 = just released
    var firstCount by remember { mutableStateOf(true) }

    // A new note arrived: drop a slip in.
    LaunchedEffect(noteCount) {
        if (firstCount) {
            firstCount = false
        } else if (noteCount > 0) {
            drop.snapTo(0f)
            drop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
            jiggle.snapTo(0.5f)
            jiggle.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
    }

    // Inertia + gentle idle sway.
    LaunchedEffect(Unit) {
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val dt = ((now - last) / 1000f).coerceIn(0f, 0.05f)
            last = now
            if (!dragging && abs(velocity) > 0.001f) {
                rotation += velocity * dt
                velocity *= exp(-2.4f * dt)
            }
        }
    }

    // Subtle accelerometer parallax (drag still does the real work).
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val target = (-event.values[0] * 0.02f).coerceIn(-0.18f, 0.18f)
                sensorTilt += (target - sensorTilt) * 0.08f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { manager?.unregisterListener(listener) }
    }

    val scope = androidx.compose.runtime.rememberCoroutineScope()

    Canvas(
        modifier = modifier
            .then(
                if (interactive) Modifier
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { dragging = true; velocity = 0f },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false }
                        ) { change, dragAmount ->
                            change.consume()
                            rotation += dragAmount.x * 0.012f
                            velocity = dragAmount.x * 0.55f
                            tilt = (tilt + dragAmount.y * 0.0015f).coerceIn(-0.16f, 0.16f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures {
                            scope.launch {
                                jiggle.snapTo(1f)
                                jiggle.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    }
                else Modifier
            )
    ) {
        drawJar(
            slips = slips,
            fillLevel = fillLevel,
            rotation = rotation + sensorTilt,
            tilt = tilt,
            jiggleAmp = jiggle.value,
            dropProgress = drop.value,
            breakProgress = breakProgress,
            timeMs = System.currentTimeMillis()
        )
    }
}

private fun DrawScope.drawJar(
    slips: List<Slip>,
    fillLevel: Float,
    rotation: Float,
    tilt: Float,
    jiggleAmp: Float,
    dropProgress: Float,
    breakProgress: Float,
    timeMs: Long
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f

    // Jar geometry (perspective ellipses top & base).
    val jarW = w * 0.62f
    val jarH = h * 0.78f
    val top = h * 0.10f + tilt * h * 0.4f
    val bottom = top + jarH
    val rimRx = jarW * 0.36f
    val rimRy = rimRx * 0.20f
    val bellyRx = jarW / 2f
    val baseRy = bellyRx * 0.16f

    // Ground shadow.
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
    val shardSpread = breakProgress * w * 0.10f

    // ---- Back rim (inside of the mouth) ----
    drawArc(
        color = Color(0xFFB7791F).copy(alpha = 0.55f * (1f - breakProgress)),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - rimRx, top),
        size = Size(rimRx * 2, rimRy * 2),
        style = Stroke(width = 3f)
    )

    // ---- Slips inside (clipped to the glass while intact) ----
    val pileBottom = bottom - baseRy * 1.4f
    val pileTop = pileBottom - fillLevel * jarH * 0.62f

    fun drawSlips() {
        val projected = slips.map { slip ->
            val rel = slip.angle + rotation
            val depth = cos(rel) // -1 back .. 1 front
            val x = cx + sin(rel) * bellyRx * 0.82f * slip.radiusFrac
            val y = pileBottom - slip.pileFrac * (pileBottom - pileTop)
            Triple(slip, x to y, depth)
        }.sortedBy { it.third }

        for ((slip, pos, depth) in projected) {
            val (baseX, baseY) = pos
            val frontness = (depth + 1f) / 2f
            val scale = 0.72f + 0.34f * frontness
            val alpha = (0.5f + 0.5f * frontness) * (1f - breakProgress * 0.15f)

            // Jiggle + spill offsets.
            val jig = sin(timeMs / 90f + slip.phase) * jiggleAmp * 7f
            val spillX = (baseX - cx) * breakProgress * 1.7f
            val spillY = breakProgress * breakProgress * (h * 0.10f) +
                sin(slip.phase) * breakProgress * 10f

            val sw = jarW * slip.widthFrac * scale
            val sh = sw * 0.42f
            val x = baseX + spillX
            val y = baseY + jig + spillY

            rotate(degrees = slip.tilt + jiggleAmp * sin(slip.phase) * 10f, pivot = Offset(x, y)) {
                // soft shadow
                drawRoundRect(
                    color = Color(0xFF3E2C1A).copy(alpha = 0.14f * alpha),
                    topLeft = Offset(x - sw / 2 + 2f, y - sh / 2 + 3f),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                // paper
                drawRoundRect(
                    color = slip.color.copy(alpha = alpha),
                    topLeft = Offset(x - sw / 2, y - sh / 2),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                // hint of handwriting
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

    // ---- Falling slip for a fresh note ----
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
            drawLine(
                Color(0xFF8A6D4F).copy(alpha = 0.5f),
                Offset(x - sw * 0.3f, y),
                Offset(x + sw * 0.28f, y),
                strokeWidth = 1.8f, cap = StrokeCap.Round
            )
        }
    }

    // ---- Glass body ----
    if (!broken) {
        drawPath(bodyPath(), brush = glass)
        drawPath(
            bodyPath(),
            color = Color(0xFF9C6B1E).copy(alpha = 0.75f),
            style = Stroke(width = 3.5f)
        )
        // Moving glass highlight (drifts against the spin).
        val hlX = cx - sin(rotation) * bellyRx * 0.45f - bellyRx * 0.38f
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0f),
                    Color.White.copy(alpha = 0.5f),
                    Color.White.copy(alpha = 0f)
                ),
                startX = hlX,
                endX = hlX + bellyRx * 0.34f
            ),
            topLeft = Offset(hlX, top + jarH * 0.22f),
            size = Size(bellyRx * 0.34f, jarH * 0.58f),
            cornerRadius = CornerRadius(bellyRx * 0.17f, bellyRx * 0.17f)
        )
        // Rim front.
        drawArc(
            color = Color(0xFF9C6B1E).copy(alpha = 0.9f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rimRx, top),
            size = Size(rimRx * 2, rimRy * 2),
            style = Stroke(width = 4f)
        )
        // Lid resting beside the mouth (jar is open, waiting for slips).
        val lidX = cx + rimRx * 1.15f
        val lidY = top - rimRy * 1.1f
        rotate(degrees = -18f, pivot = Offset(lidX, lidY)) {
            drawRoundRect(
                color = Color(0xFFB7791F),
                topLeft = Offset(lidX - rimRx * 0.55f, lidY - 7f),
                size = Size(rimRx * 1.1f, 14f),
                cornerRadius = CornerRadius(7f, 7f)
            )
        }
    } else {
        drawBreak(
            cx = cx, top = top, bottom = bottom,
            rimRx = rimRx, bellyRx = bellyRx, baseRy = baseRy,
            progress = breakProgress, spread = shardSpread, glass = glass
        )
    }
}

/** Cracks first, then shards burst outward while the glass fades. */
private fun DrawScope.drawBreak(
    cx: Float,
    top: Float,
    bottom: Float,
    rimRx: Float,
    bellyRx: Float,
    baseRy: Float,
    progress: Float,
    spread: Float,
    glass: Brush
) {
    val impact = Offset(cx - bellyRx * 0.25f, top + (bottom - top) * 0.42f)
    val crackAlpha = (1f - progress * 1.4f).coerceIn(0f, 1f)
    val crackReach = min(progress * 2.2f, 1f)

    // Crack lines radiating from the impact point.
    val crackAngles = listOf(-2.6f, -1.9f, -1.2f, -0.5f, 0.2f, 0.9f, 1.7f, 2.5f)
    for ((i, a) in crackAngles.withIndex()) {
        val len = bellyRx * (0.5f + (i % 3) * 0.22f) * crackReach
        val mid = Offset(
            impact.x + cos(a) * len * 0.55f,
            impact.y + sin(a) * len * 0.55f
        )
        val end = Offset(impact.x + cos(a + 0.18f) * len, impact.y + sin(a + 0.18f) * len)
        drawLine(
            Color(0xFF6B4A12).copy(alpha = crackAlpha * 0.9f),
            impact, mid, strokeWidth = 2.4f, cap = StrokeCap.Round
        )
        drawLine(
            Color(0xFF6B4A12).copy(alpha = crackAlpha * 0.9f),
            mid, end, strokeWidth = 1.8f, cap = StrokeCap.Round
        )
    }

    // Shards: wedges of the jar flying apart.
    val shardCount = 7
    val glassAlpha = (1f - progress * 0.85f).coerceIn(0f, 1f)
    for (i in 0 until shardCount) {
        val r = Random(500 + i)
        val dirX = (r.nextFloat() - 0.5f) * 2f
        val dirY = (r.nextFloat() - 0.7f)
        val dx = dirX * spread * (0.7f + r.nextFloat())
        val dy = dirY * spread + progress * progress * (bottom - top) * 0.22f
        val baseX = cx + (i - shardCount / 2) * bellyRx * 0.24f
        val baseY = top + (bottom - top) * (0.25f + r.nextFloat() * 0.5f)
        val sw = bellyRx * (0.3f + r.nextFloat() * 0.25f)
        val sh = (bottom - top) * (0.18f + r.nextFloat() * 0.2f)

        translate(dx, dy) {
            rotate(degrees = dirX * 40f * progress, pivot = Offset(baseX, baseY)) {
                val shard = Path().apply {
                    moveTo(baseX - sw / 2, baseY)
                    lineTo(baseX + sw / 2, baseY - sh * 0.3f)
                    lineTo(baseX + sw * 0.2f, baseY + sh)
                    lineTo(baseX - sw * 0.35f, baseY + sh * 0.7f)
                    close()
                }
                drawPath(shard, brush = glass, alpha = glassAlpha)
                drawPath(
                    shard,
                    color = Color(0xFF9C6B1E).copy(alpha = glassAlpha),
                    style = Stroke(width = 2f)
                )
            }
        }
    }

    // Sparkle particles.
    for (i in 0 until 26) {
        val r = Random(900 + i)
        val px = cx + (r.nextFloat() - 0.5f) * bellyRx * 2.4f * (0.4f + progress)
        val py = impact.y + (r.nextFloat() - 0.5f) * (bottom - top) * 0.8f +
            progress * progress * (bottom - top) * 0.3f
        val rad = 2f + r.nextFloat() * 3.5f
        drawCircle(
            color = Color(0xFFFFD98A).copy(alpha = (1f - progress) * 0.9f),
            radius = rad,
            center = Offset(px, py)
        )
    }

    // What is left of the base.
    drawArc(
        color = Color(0xFF9C6B1E).copy(alpha = 0.8f),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - bellyRx * 0.9f, bottom - baseRy * 2f),
        size = Size(bellyRx * 1.8f, baseRy * 2.4f),
        style = Stroke(width = 3f)
    )
}
