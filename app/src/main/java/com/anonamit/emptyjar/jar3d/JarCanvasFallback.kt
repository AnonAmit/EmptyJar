package com.anonamit.emptyjar.jar3d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 *
 * v3: a shaded pseudo-3D jar in the neutral palette (light #F5F5F7 /
 * dark #0B0B0D, ice-blue rim accents) — horizontal softbox shading across
 * the glass, fresnel edge strokes, a specular streak, elliptical opening
 * with interior, thick base band, brushed-silver lid, ivory slips with
 * depth sorting and soft shadows. It must never again be the flat amber
 * gradient illustration v2 shipped (that look is exactly what Amit
 * rejected, whether he saw this fallback or the degraded glass shader).
 *
 * Same interaction contract as the 3D engine: orbit with inertia,
 * tap-to-extract (sealed slips stay shut), lid toggle, shake, add ritual,
 * break ceremony. Registers [JarFallbackActions] on [controller] so the
 * public [JarController] API works identically here.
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
    Color(0xFFFFFFFF), Color(0xFFFCFAF6), Color(0xFFF6F8FB),
    Color(0xFFF9F8F5), Color(0xFFFFFFFF), Color(0xFFF4F6F9)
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
    onBreakFinished: () -> Unit,
    sealed: Boolean = false,
    darkTheme: Boolean = false,
    controller: JarController? = null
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
    val gravityNow by gravity.collectAsState()

    var rotation by remember { mutableFloatStateOf(0.6f) }
    var velocity by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var lidOpen by remember { mutableStateOf(false) }
    var broken by remember { mutableStateOf(false) }
    val jiggle = remember { Animatable(0f) }
    val drop = remember { Animatable(1f) }
    val lidAmount = remember { Animatable(0f) }
    val breakProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentRotation by rememberUpdatedState(rotation)
    val currentSlips by rememberUpdatedState(slips)
    val currentLidOpen by rememberUpdatedState(lidOpen)
    val currentSealed by rememberUpdatedState(sealed)
    val currentFeedback by rememberUpdatedState(feedback)
    val currentOnSlipSelected by rememberUpdatedState(onSlipSelected)
    val currentOnBreakFinished by rememberUpdatedState(onBreakFinished)

    fun setLid(open: Boolean, announce: Boolean = true) {
        if (lidOpen != open) {
            lidOpen = open
            if (announce) currentFeedback.onLidToggle(open)
            scope.launch {
                lidAmount.animateTo(
                    if (open) 1f else 0f,
                    spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
                )
            }
        }
    }

    fun shake(strength: Float = 1f, announce: Boolean = true) {
        if (announce) currentFeedback.onShake()
        scope.launch {
            jiggle.snapTo(strength.coerceIn(0.2f, 1f))
            jiggle.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMedium))
        }
    }

    fun playAddRitual() {
        setLid(true)
        scope.launch {
            if (!reducedMotion) delay(320)
            currentFeedback.onSlipDrop()
            drop.snapTo(0f)
            drop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
            currentFeedback.onSlipSettled()
            delay(650)
            setLid(false)
        }
    }

    fun extract(noteId: Long) {
        if (currentSealed) {
            currentFeedback.onSealedSlipTap()
            shake(0.5f, announce = false)
            return
        }
        setLid(true)
        currentFeedback.onSlipExtracted()
        currentOnSlipSelected(noteId)
    }

    fun breakJar() {
        if (broken) return
        broken = true
        currentFeedback.onShatter()
        currentFeedback.onSlipCollision(1f)
        scope.launch {
            breakProgress.animateTo(1f, tween(durationMillis = if (reducedMotion) 500 else 1500))
            currentOnBreakFinished()
        }
    }

    fun resetJar() {
        broken = false
        scope.launch { breakProgress.snapTo(0f) }
        setLid(false, announce = false)
    }

    // Let JarController's public API drive this fallback identically.
    val actions = object : JarFallbackActions {
        override fun openLid() = setLid(true)
        override fun closeLid() = setLid(false)
        override fun toggleLid() = setLid(!currentLidOpen)
        override fun playAddRitual(noteId: Long) = playAddRitual()
        override fun extractSlip(noteId: Long) = extract(noteId)
        override fun shakeJar(strength: Float) = shake(strength)
        override fun breakJar() = breakJar()
        override fun resetJar() = resetJar()
    }
    SideEffect { controller?.registerFallbackActions(actions) }
    DisposableEffect(controller) {
        onDispose { controller?.registerFallbackActions(null) }
    }

    LaunchedEffect(shakeEvents) {
        shakeEvents.collect { shake() }
    }
    LaunchedEffect(lidOpenSignal) {
        lidOpenSignal.collect { setLid(true) }
    }
    LaunchedEffect(newSlipSignal) {
        newSlipSignal.collect { playAddRitual() }
    }
    LaunchedEffect(breakSignal) {
        breakSignal.collect { breakJar() }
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
                        val jarW = min(w * 0.64f, h * 0.78f)
                        val rimRx = jarW * 0.34f
                        val top = h * 0.14f
                        val lidCentre = Offset(cx + rimRx * 0.4f, top - 6f)
                        val lidDist = (offset - lidCentre).getDistance()
                        if (lidDist < rimRx * 0.85f) {
                            setLid(!currentLidOpen)
                            return@detectTapGestures
                        }
                        val bellyRx = jarW / 2f
                        val pileBottom = top + h * 0.76f - bellyRx * 0.22f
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
                            extract(best.noteId)
                        } else {
                            shake()
                        }
                    },
                    onLongPress = { offset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val cx = w / 2f
                        val jarW = min(w * 0.64f, h * 0.78f)
                        val bellyRx = jarW / 2f
                        val top = h * 0.14f
                        val pileBottom = top + h * 0.76f - bellyRx * 0.22f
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
                            extract(best.noteId)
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
            lidAmount = lidAmount.value,
            darkTheme = darkTheme,
            gravityX = (gravityNow.x / 9.8f).coerceIn(-1f, 1f),
            timeMs = System.currentTimeMillis()
        )
    }
}

private fun DrawScope.drawFallbackJar(
    slips: List<FallbackSlip>,
    fillLevel: Float,
    rotation: Float,
    jiggleAmp: Float,
    dropProgress: Float,
    breakProgress: Float,
    lidAmount: Float,
    darkTheme: Boolean,
    gravityX: Float,
    timeMs: Long
) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val jarW = min(w * 0.64f, h * 0.78f)
    val jarH = h * 0.76f
    val top = h * 0.14f
    val bottom = top + jarH
    val rimRx = jarW * 0.34f
    val rimRy = rimRx * 0.24f
    val bellyRx = jarW / 2f
    val baseRy = bellyRx * 0.17f

    // Neutral palette (shared UI contract).
    val shadowColor = if (darkTheme) Color.Black else Color(0xFF14181F)
    val glassEdge = if (darkTheme) Color(0xFF9FB4C8) else Color(0xFF7E8CA0)
    val glassRim = if (darkTheme) Color(0xFFD6E6F5) else Color(0xFF5B6B80)
    val interior = if (darkTheme) Color(0xFF23262D) else Color(0xFFE3E6EB)
    val accent = if (darkTheme) Color(0xFF0A84FF) else Color(0xFF007AFF)

    // Contact shadow + reflective sheen under the jar.
    drawOval(
        color = shadowColor.copy(alpha = if (darkTheme) 0.55f else 0.20f),
        topLeft = Offset(cx - bellyRx * 1.12f, bottom - baseRy * 0.35f),
        size = Size(bellyRx * 2.24f, baseRy * 2.3f)
    )
    drawOval(
        color = Color.White.copy(alpha = if (darkTheme) 0.10f else 0.35f),
        topLeft = Offset(cx - bellyRx * 0.92f, bottom + baseRy * 0.55f),
        size = Size(bellyRx * 1.84f, baseRy * 0.9f)
    )

    fun bodyPath(inset: Float = 0f): Path = Path().apply {
        val rX = rimRx - inset
        val bX = bellyRx - inset
        moveTo(cx - rX, top + rimRy)
        lineTo(cx - rX, top + jarH * 0.15f)
        cubicTo(
            cx - bX, top + jarH * 0.28f,
            cx - bX, top + jarH * 0.55f,
            cx - bX * 0.97f, bottom - baseRy
        )
        quadraticTo(cx, bottom + baseRy * 0.95f, cx + bX * 0.97f, bottom - baseRy)
        cubicTo(
            cx + bX, top + jarH * 0.55f,
            cx + bX, top + jarH * 0.28f,
            cx + rX, top + jarH * 0.15f
        )
        lineTo(cx + rX, top + rimRy)
        quadraticTo(cx, top + rimRy * 2.7f, cx - rX, top + rimRy)
        close()
    }

    // Horizontal softbox shading: dark fresnel edges, bright key stripe
    // left of centre, clear middle, softer fill on the right. This gradient
    // direction (across the form, not down it) is what makes it read round.
    val glassShading = Brush.horizontalGradient(
        colorStops = arrayOf(
            0.00f to glassEdge.copy(alpha = 0.42f),
            0.10f to Color.White.copy(alpha = if (darkTheme) 0.20f else 0.34f),
            0.24f to Color.White.copy(alpha = 0.05f),
            0.55f to Color.White.copy(alpha = 0.02f),
            0.82f to glassEdge.copy(alpha = 0.16f),
            1.00f to glassEdge.copy(alpha = 0.46f)
        ),
        startX = cx - bellyRx,
        endX = cx + bellyRx
    )

    val broken = breakProgress > 0f
    val pileBottom = bottom - baseRy * 1.55f
    val pileTop = pileBottom - fillLevel * jarH * 0.60f
    val tiltShift = gravityX * bellyRx * 0.14f

    fun drawSlips() {
        val projected = slips.map { slip ->
            val rel = slip.angle + rotation
            val depth = cos(rel)
            val x = cx + tiltShift + sin(rel) * bellyRx * 0.80f * slip.radiusFrac
            val y = pileBottom - slip.pileFrac * (pileBottom - pileTop)
            Triple(slip, Offset(x, y), depth)
        }.sortedBy { it.third }

        for ((slip, pos, depth) in projected) {
            val frontness = (depth + 1f) / 2f
            val scale = 0.70f + 0.36f * frontness
            val alpha = (0.55f + 0.45f * frontness) * (1f - breakProgress * 0.15f)
            val jig = sin(timeMs / 90f + slip.phase) * jiggleAmp * 7f
            val spillX = (pos.x - cx) * breakProgress * 1.7f
            val spillY = breakProgress * breakProgress * (h * 0.10f) + sin(slip.phase) * breakProgress * 10f
            val sw = jarW * slip.widthFrac * scale
            val sh = sw * 0.44f
            val x = pos.x + spillX
            val y = pos.y + jig + spillY
            rotate(degrees = slip.tilt + jiggleAmp * sin(slip.phase) * 10f, pivot = Offset(x, y)) {
                // Soft shadow, then the ivory slip with a fold crease.
                drawRoundRect(
                    color = shadowColor.copy(alpha = 0.16f * alpha),
                    topLeft = Offset(x - sw / 2 + 2f, y - sh / 2 + 3f),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(slip.color, slip.color.copy(alpha = 0.92f)),
                        startY = y - sh / 2,
                        endY = y + sh / 2
                    ),
                    topLeft = Offset(x - sw / 2, y - sh / 2),
                    size = Size(sw, sh),
                    cornerRadius = CornerRadius(4f, 4f),
                    alpha = alpha
                )
                val lineColor = Color(0xFF5A6474).copy(alpha = 0.50f * alpha)
                drawLine(
                    lineColor,
                    Offset(x - sw * 0.32f, y - sh * 0.14f),
                    Offset(x + sw * 0.30f, y - sh * 0.14f),
                    strokeWidth = 1.6f, cap = StrokeCap.Round
                )
                drawLine(
                    lineColor,
                    Offset(x - sw * 0.32f, y + sh * 0.14f),
                    Offset(x + sw * 0.14f, y + sh * 0.14f),
                    strokeWidth = 1.6f, cap = StrokeCap.Round
                )
                drawLine(
                    Color(0xFF8A94A4).copy(alpha = 0.35f * alpha),
                    Offset(x + sw * 0.08f, y - sh / 2),
                    Offset(x + sw * 0.08f, y + sh / 2),
                    strokeWidth = 2f
                )
            }
        }
    }

    if (!broken) {
        // Interior back wall first (slightly darker than the backdrop),
        // then slips, then the front glass shading over both.
        drawPath(bodyPath(inset = jarW * 0.035f), color = interior.copy(alpha = 0.55f))
        clipPath(bodyPath()) { drawSlips() }
    } else {
        drawSlips()
    }

    if (dropProgress < 1f && !broken) {
        val t = dropProgress
        val startY = top - h * 0.08f
        val endY = pileTop - 6f
        val y = startY + (endY - startY) * t
        val x = cx + sin(rotation) * bellyRx * 0.2f
        val sw = jarW * 0.30f
        val sh = sw * 0.44f
        rotate(degrees = -16f + 24f * t, pivot = Offset(x, y)) {
            drawRoundRect(
                color = shadowColor.copy(alpha = 0.18f),
                topLeft = Offset(x - sw / 2 + 2f, y - sh / 2 + 4f),
                size = Size(sw, sh),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(x - sw / 2, y - sh / 2),
                size = Size(sw, sh),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }

    if (!broken) {
        // Front glass shading + silhouette fresnel strokes.
        drawPath(bodyPath(), brush = glassShading)
        drawPath(bodyPath(), color = glassRim.copy(alpha = 0.55f), style = Stroke(width = 2.2f))

        // Specular streak down the left wall (softbox reflection).
        val streak = Path().apply {
            moveTo(cx - bellyRx * 0.78f, top + jarH * 0.30f)
            quadraticTo(
                cx - bellyRx * 0.88f, top + jarH * 0.58f,
                cx - bellyRx * 0.74f, bottom - baseRy * 1.7f
            )
            lineTo(cx - bellyRx * 0.58f, bottom - baseRy * 1.7f)
            quadraticTo(
                cx - bellyRx * 0.68f, top + jarH * 0.56f,
                cx - bellyRx * 0.56f, top + jarH * 0.32f
            )
            close()
        }
        drawPath(streak, color = Color.White.copy(alpha = if (darkTheme) 0.16f else 0.30f))

        // Thick base band with punt line.
        val baseTop = bottom - baseRy * 1.55f
        clipPath(bodyPath()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        glassEdge.copy(alpha = 0.10f),
                        glassEdge.copy(alpha = 0.34f),
                        glassEdge.copy(alpha = 0.18f)
                    ),
                    startY = baseTop,
                    endY = bottom + baseRy
                ),
                topLeft = Offset(cx - bellyRx, baseTop),
                size = Size(bellyRx * 2, baseRy * 2.6f)
            )
            drawArc(
                color = glassRim.copy(alpha = 0.45f),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - bellyRx * 0.62f, baseTop - baseRy * 0.4f),
                size = Size(bellyRx * 1.24f, baseRy * 1.5f),
                style = Stroke(width = 2f)
            )
        }
        drawLine(
            glassRim.copy(alpha = 0.40f),
            Offset(cx - bellyRx * 0.94f, baseTop),
            Offset(cx + bellyRx * 0.94f, baseTop),
            strokeWidth = 2f
        )

        // Neck thread arcs.
        for (i in 0 until 2) {
            val threadY = top + jarH * (0.075f + i * 0.045f)
            drawArc(
                color = glassRim.copy(alpha = 0.35f),
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - rimRx, threadY - rimRy * 0.55f),
                size = Size(rimRx * 2, rimRy * 1.1f),
                style = Stroke(width = 1.8f)
            )
        }

        // Circular opening: interior ellipse + rolled rim (double stroke).
        drawOval(
            color = interior.copy(alpha = 0.90f),
            topLeft = Offset(cx - rimRx * 0.88f, top + rimRy * 0.14f),
            size = Size(rimRx * 1.76f, rimRy * 1.72f)
        )
        drawArc(
            color = glassRim.copy(alpha = 0.85f),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rimRx, top),
            size = Size(rimRx * 2, rimRy * 2),
            style = Stroke(width = 3.2f)
        )
        drawArc(
            color = accent.copy(alpha = 0.35f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rimRx, top),
            size = Size(rimRx * 2, rimRy * 2),
            style = Stroke(width = 2f)
        )

        // Brushed-silver lid, hinged open by lidAmount.
        val hinge = Offset(cx + rimRx * 0.98f, top + rimRy * 0.4f)
        rotate(degrees = -108f * lidAmount, pivot = hinge) {
            val lidW = rimRx * 2.14f
            val lidH = rimRy * 1.55f + 10f
            val lidLeft = cx - lidW / 2
            val lidTop = top - lidH + rimRy * 0.55f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF8E959E),
                        0.22f to Color(0xFFE8EBEE),
                        0.48f to Color(0xFFB9BFC7),
                        0.78f to Color(0xFFDDE1E6),
                        1.00f to Color(0xFF7E858F)
                    ),
                    startX = lidLeft,
                    endX = lidLeft + lidW
                ),
                topLeft = Offset(lidLeft, lidTop),
                size = Size(lidW, lidH),
                cornerRadius = CornerRadius(9f, 9f)
            )
            // Recessed top panel + knurl ticks on the skirt.
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(lidLeft + lidW * 0.14f, lidTop + 3f),
                size = Size(lidW * 0.72f, lidH * 0.30f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            val tickColor = Color(0xFF6E757F).copy(alpha = 0.55f)
            var tickX = lidLeft + 6f
            while (tickX < lidLeft + lidW - 6f) {
                drawLine(
                    tickColor,
                    Offset(tickX, lidTop + lidH * 0.55f),
                    Offset(tickX, lidTop + lidH - 4f),
                    strokeWidth = 1.6f
                )
                tickX += 7f
            }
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
                glassRim.copy(alpha = crackAlpha * 0.9f),
                impact, end, strokeWidth = 2.2f, cap = StrokeCap.Round
            )
        }
        val glassAlpha = (1f - breakProgress * 0.85f).coerceIn(0f, 1f)
        for (i in 0 until 8) {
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
            drawPath(shard, brush = glassShading, alpha = glassAlpha)
            drawPath(shard, color = glassRim.copy(alpha = glassAlpha * 0.8f), style = Stroke(width = 2f))
        }
    }
}
