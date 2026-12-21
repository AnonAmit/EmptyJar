package com.anonamit.emptyjar.jar3d.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.google.android.filament.Engine
import com.google.android.filament.Texture
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural bitmaps for the jar scene (paper, ground shadow, cracks, dust
 * motes, environment cubemap) plus the Filament texture upload helpers.
 * Everything is drawn in code at startup; no image assets are shipped.
 */

// ---------------------------------------------------------------------------
// Filament upload helpers
// ---------------------------------------------------------------------------

private fun bitmapToRgbaBuffer(bitmap: Bitmap): ByteBuffer {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val buffer = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
    for (pixel in pixels) {
        buffer.put(((pixel shr 16) and 0xFF).toByte())
        buffer.put(((pixel shr 8) and 0xFF).toByte())
        buffer.put((pixel and 0xFF).toByte())
        buffer.put(((pixel shr 24) and 0xFF).toByte())
    }
    buffer.rewind()
    return buffer
}

private fun mipLevels(width: Int, height: Int): Int {
    val maxDim = maxOf(width, height)
    return (ln(maxDim.toDouble()) / ln(2.0)).toInt() + 1
}

/** Uploads a 2D texture; power-of-two bitmaps get a full mip chain. */
fun createTexture2D(engine: Engine, bitmap: Bitmap, mipmaps: Boolean = true): Texture {
    val levels = if (mipmaps) mipLevels(bitmap.width, bitmap.height) else 1
    val texture = Texture.Builder()
        .width(bitmap.width)
        .height(bitmap.height)
        .levels(levels)
        .sampler(Texture.Sampler.SAMPLER_2D)
        .format(Texture.InternalFormat.RGBA8)
        .build(engine)
    texture.setImage(
        engine,
        0,
        Texture.PixelBufferDescriptor(
            bitmapToRgbaBuffer(bitmap),
            Texture.Format.RGBA,
            Texture.Type.UBYTE
        )
    )
    if (mipmaps) texture.generateMipmaps(engine)
    return texture
}

/**
 * Uploads a cubemap from 6 face bitmaps in Filament face order:
 * +X, -X, +Y, -Y, +Z, -Z.
 */
fun createCubemap(engine: Engine, faces: List<Bitmap>): Texture {
    require(faces.size == 6)
    val size = faces[0].width
    val texture = Texture.Builder()
        .width(size)
        .height(size)
        .levels(mipLevels(size, size))
        .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
        .format(Texture.InternalFormat.RGBA8)
        .build(engine)
    for (face in 0 until 6) {
        // Cubemap faces upload through the z-offset form: level, x/y/z
        // offsets (z = face index), then width/height/depth.
        texture.setImage(
            engine,
            0,
            0,
            0,
            face,
            size,
            size,
            1,
            Texture.PixelBufferDescriptor(
                bitmapToRgbaBuffer(faces[face]),
                Texture.Format.RGBA,
                Texture.Type.UBYTE
            )
        )
    }
    texture.generateMipmaps(engine)
    return texture
}

// ---------------------------------------------------------------------------
// Paper slips
// ---------------------------------------------------------------------------

private val paperTints = intArrayOf(
    Color.rgb(255, 248, 231),
    Color.rgb(255, 255, 255),
    Color.rgb(255, 240, 244),
    Color.rgb(240, 248, 238)
)

/** Cream paper with fibre noise and faint handwriting lines. [variant] 0..3. */
fun paperBitmap(variant: Int): Bitmap {
    val size = 256
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val random = Random(7000 + variant * 131)
    canvas.drawColor(paperTints[variant % paperTints.size])

    // Fibre noise.
    val fibrePaint = Paint().apply { strokeWidth = 1f }
    repeat(900) {
        val x = random.nextFloat() * size
        val y = random.nextFloat() * size
        val shade = if (random.nextBoolean()) 255 else 190
        fibrePaint.color = Color.argb(14 + random.nextInt(20), shade, shade - 12, shade - 30)
        canvas.drawLine(x, y, x + random.nextFloat() * 5f - 2.5f, y + random.nextFloat() * 2f - 1f, fibrePaint)
    }

    // Handwriting: wavy ruled lines of uneven length.
    val inkPaint = Paint().apply {
        color = Color.argb(120, 92, 70, 48)
        strokeWidth = 2.1f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }
    val lineCount = 3 + variant % 2
    for (line in 0 until lineCount) {
        val yBase = 58f + line * 44f + random.nextFloat() * 8f
        val xStart = 30f + random.nextFloat() * 10f
        val xEnd = size - 26f - random.nextFloat() * 70f
        val path = Path()
        path.moveTo(xStart, yBase)
        var x = xStart
        while (x < xEnd) {
            val step = 9f + random.nextFloat() * 10f
            val wobble = (random.nextFloat() - 0.5f) * 5f
            path.quadTo(x + step * 0.5f, yBase + wobble - 3f, x + step, yBase + wobble * 0.4f)
            x += step
        }
        canvas.drawPath(path, inkPaint)
    }

    // Soft edge shading + a fold crease.
    val edgePaint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.72f,
            Color.argb(0, 120, 90, 50),
            Color.argb(46, 120, 90, 50),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), edgePaint)
    val creasePaint = Paint().apply {
        color = Color.argb(28, 110, 84, 52)
        strokeWidth = 5f
    }
    val creaseX = size * (0.3f + variant * 0.12f)
    canvas.drawLine(creaseX, 0f, creaseX + 8f, size.toFloat(), creasePaint)
    return bitmap
}

// ---------------------------------------------------------------------------
// Ground contact shadow
// ---------------------------------------------------------------------------

/** Radial-gradient soft shadow disc (dark centre fading to transparent). */
fun groundBitmap(): Bitmap {
    val size = 512
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.5f,
            intArrayOf(
                Color.argb(118, 62, 44, 24),
                Color.argb(72, 62, 44, 24),
                Color.argb(26, 62, 44, 24),
                Color.argb(0, 62, 44, 24)
            ),
            floatArrayOf(0f, 0.42f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    return bitmap
}

// ---------------------------------------------------------------------------
// Crack overlay (drawn into the glass shader)
// ---------------------------------------------------------------------------

const val CRACK_STEPS = 10

private class CrackRay(val points: List<Pair<Float, Float>>, val branches: List<List<Pair<Float, Float>>>)

private fun buildCrackRays(): List<CrackRay> {
    val random = Random(4242)
    val impactX = 0.32f
    val impactY = 0.44f
    val rays = mutableListOf<CrackRay>()
    val rayCount = 10
    for (r in 0 until rayCount) {
        var angle = r.toFloat() / rayCount * (2f * Math.PI.toFloat()) + random.nextFloat() * 0.4f
        var x = impactX
        var y = impactY
        val points = mutableListOf(Pair(x, y))
        val length = 0.22f + random.nextFloat() * 0.30f
        val segments = 6
        for (s in 0 until segments) {
            val stepLen = length / segments * (0.7f + random.nextFloat() * 0.6f)
            angle += (random.nextFloat() - 0.5f) * 0.45f
            x += cos(angle) * stepLen
            y += sin(angle) * stepLen * 0.75f
            points.add(Pair(x, y))
        }
        val branches = mutableListOf<List<Pair<Float, Float>>>()
        repeat(2) {
            val from = points[2 + random.nextInt(points.size - 3)]
            var bx = from.first
            var by = from.second
            var bAngle = angle + (if (random.nextBoolean()) 1f else -1f) * (0.5f + random.nextFloat() * 0.5f)
            val branchPoints = mutableListOf(Pair(bx, by))
            repeat(3) {
                bAngle += (random.nextFloat() - 0.5f) * 0.4f
                bx += cos(bAngle) * 0.05f
                by += sin(bAngle) * 0.04f
                branchPoints.add(Pair(bx, by))
            }
            branches.add(branchPoints)
        }
        rays.add(CrackRay(points, branches))
    }
    return rays
}

/** Crack network at reveal step [step] of [CRACK_STEPS] (0 = barely cracked). */
fun crackBitmap(step: Int): Bitmap {
    val size = 512
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val reveal = (step + 1).toFloat() / CRACK_STEPS.toFloat()
    val rays = buildCrackRays()

    val glowPaint = Paint().apply {
        color = Color.argb(90, 255, 255, 255)
        strokeWidth = 4.5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }
    val corePaint = Paint().apply {
        color = Color.argb(235, 255, 255, 255)
        strokeWidth = 1.8f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    fun drawPartial(points: List<Pair<Float, Float>>, fraction: Float) {
        if (fraction <= 0f || points.size < 2) return
        val totalSegments = points.size - 1
        val drawn = fraction * totalSegments
        val fullSegments = drawn.toInt()
        val path = Path()
        path.moveTo(points[0].first * size, points[0].second * size)
        for (i in 1..minOf(fullSegments, totalSegments)) {
            path.lineTo(points[i].first * size, points[i].second * size)
        }
        if (fullSegments < totalSegments) {
            val frac = drawn - fullSegments
            val a = points[fullSegments]
            val b = points[fullSegments + 1]
            path.lineTo(
                (a.first + (b.first - a.first) * frac) * size,
                (a.second + (b.second - a.second) * frac) * size
            )
        }
        canvas.drawPath(path, glowPaint)
        canvas.drawPath(path, corePaint)
    }

    for ((index, ray) in rays.withIndex()) {
        val rayReveal = ((reveal - index * 0.03f) / 0.75f).coerceIn(0f, 1f)
        drawPartial(ray.points, rayReveal)
        if (rayReveal > 0.45f) {
            for (branch in ray.branches) {
                drawPartial(branch, (rayReveal - 0.45f) / 0.55f)
            }
        }
    }

    // Concentric arc cracks appear midway through the reveal.
    if (reveal > 0.35f) {
        val arcPaint = Paint().apply {
            color = Color.argb(150, 255, 255, 255)
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
            isAntiAlias = true
        }
        val cx = 0.32f * size
        val cy = 0.44f * size
        for (ring in 0 until 2) {
            val radius = size * (0.10f + ring * 0.085f)
            val rect = RectF(cx - radius, cy - radius * 0.8f, cx + radius, cy + radius * 0.8f)
            val sweep = 220f * ((reveal - 0.35f) / 0.65f).coerceIn(0f, 1f)
            canvas.drawArc(rect, -40f + ring * 50f, sweep, false, arcPaint)
        }
    }
    return bitmap
}

/** Fully transparent texture used before any crack appears. */
fun emptyBitmap(): Bitmap {
    val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(Color.TRANSPARENT)
    return bitmap
}

// ---------------------------------------------------------------------------
// Dust motes
// ---------------------------------------------------------------------------

/** Soft round sprite for floating dust motes. */
fun moteBitmap(): Bitmap {
    val size = 64
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.5f,
            intArrayOf(
                Color.argb(200, 255, 246, 220),
                Color.argb(90, 255, 240, 200),
                Color.argb(0, 255, 240, 200)
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    return bitmap
}

// ---------------------------------------------------------------------------
// Environment cubemap (warm studio gradient + window light)
// ---------------------------------------------------------------------------

/** Six 64x64 faces: warm vertical gradient with a bright window on +X. */
fun cubemapFaceBitmaps(): List<Bitmap> {
    val size = 64
    fun face(draw: (Canvas, Paint) -> Unit): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        draw(canvas, paint)
        return bitmap
    }

    fun verticalGradient(canvas: Canvas, paint: Paint, top: Int, horizon: Int, bottom: Int) {
        paint.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, size.toFloat(),
            intArrayOf(top, horizon, bottom),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null
    }

    val top = Color.rgb(255, 243, 214)
    val horizon = Color.rgb(255, 227, 176)
    val bottom = Color.rgb(138, 106, 66)

    val px = face { canvas, paint ->
        verticalGradient(canvas, paint, top, horizon, bottom)
        // Window light: bright soft rectangle upper-left.
        paint.shader = RadialGradient(
            size * 0.38f, size * 0.30f, size * 0.42f,
            intArrayOf(Color.argb(255, 255, 252, 240), Color.argb(160, 255, 240, 200), Color.argb(0, 255, 240, 200)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null
        paint.color = Color.argb(235, 255, 255, 248)
        canvas.drawRoundRect(RectF(size * 0.22f, size * 0.14f, size * 0.55f, size * 0.48f), 4f, 4f, paint)
    }
    val nx = face { canvas, paint ->
        verticalGradient(canvas, paint, Color.rgb(250, 232, 196), Color.rgb(240, 208, 152), bottom)
    }
    val py = face { canvas, paint ->
        canvas.drawColor(Color.rgb(255, 246, 222))
        paint.shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.55f,
            Color.argb(120, 255, 255, 255),
            Color.argb(0, 255, 255, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    }
    val ny = face { canvas, _ ->
        canvas.drawColor(Color.rgb(110, 84, 52))
    }
    val pz = face { canvas, paint ->
        verticalGradient(canvas, paint, top, horizon, bottom)
        paint.shader = RadialGradient(
            size * 0.72f, size * 0.34f, size * 0.30f,
            Color.argb(150, 255, 248, 224),
            Color.argb(0, 255, 248, 224),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    }
    val nz = face { canvas, paint ->
        verticalGradient(canvas, paint, Color.rgb(252, 236, 202), Color.rgb(244, 214, 160), bottom)
    }
    return listOf(px, nx, py, ny, pz, nz)
}
