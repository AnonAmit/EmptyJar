package com.anonamit.emptyjar.jar3d.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.anonamit.emptyjar.diagnostics.EngineGuard
import com.google.android.filament.Engine
import com.google.android.filament.Texture
import com.google.android.filament.android.TextureHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural bitmaps for the jar scene (paper, ground shadow/reflection,
 * cracks, dust motes, neutral studio environment cubemaps) plus the
 * Filament texture upload helpers. Everything is drawn in code at startup;
 * no image assets are shipped.
 *
 * v3 palette rule: NEUTRAL ONLY. Every colour here has B >= G >= R (white /
 * gray with at most a whisper of ice blue). v2's warm studio cubemap
 * (horizon #FFE3B0, floor #8A6A42 / #6E5434), cream paper, brass lid and
 * brown contact shadow stacked into the muddy amber cast Amit rejected.
 * The shared UI palette is light bg #F5F5F7 / dark bg #0B0B0D with ice-blue
 * accent (#007AFF / #0A84FF); the skybox cubemap is built around exactly
 * those background colours so the 3D rect blends into the screen.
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

/**
 * Upload sources retained for the process lifetime.
 *
 * v3.0.3 device crash: died natively at the first texture step
 * ("materials: paper textures") seconds after buildJarMaterials
 * started. The upload used a bare PixelBufferDescriptor wrapping a
 * direct ByteBuffer with NO callback — Filament uploads are async
 * (driver thread), and without a callback/handler nothing guarantees
 * the buffer stays alive until the upload reads it; GC freeing the
 * direct buffer mid-upload is a native use-after-free. SceneView's
 * own bitmap path (ImageTexture.setBitmap) goes through Filament's
 * TextureHelper, which manages descriptor lifetime correctly.
 *
 * v3.0.4: 2D uploads use TextureHelper.setBitmap (the textbook
 * SceneView/Filament path), cubemap descriptors carry a callback
 * retaining their buffer, and every source bitmap/buffer is also
 * retained here as belt-and-braces (a few MB, process-lifetime
 * materials anyway).
 */
private val retainedUploadSources = mutableListOf<Any>()

/** Uploads a 2D texture; power-of-two bitmaps get a full mip chain. */
fun createTexture2D(
    engine: Engine,
    bitmap: Bitmap,
    mipmaps: Boolean = true,
    label: String? = null
): Texture {
    retainedUploadSources.add(bitmap)
    val levels = if (mipmaps) mipLevels(bitmap.width, bitmap.height) else 1
    if (label != null) EngineGuard.step("texture $label: build ${bitmap.width}x${bitmap.height} levels=$levels")
    val texture = Texture.Builder()
        .width(bitmap.width)
        .height(bitmap.height)
        .levels(levels)
        .sampler(Texture.Sampler.SAMPLER_2D)
        .format(Texture.InternalFormat.RGBA8)
        .build(engine)
    if (label != null) EngineGuard.step("texture $label: upload (TextureHelper.setBitmap)")
    TextureHelper.setBitmap(engine, texture, 0, bitmap)
    if (mipmaps) {
        if (label != null) EngineGuard.step("texture $label: generateMipmaps")
        texture.generateMipmaps(engine)
    }
    return texture
}

/**
 * Uploads a cubemap from 6 face bitmaps in Filament face order:
 * +X, -X, +Y, -Y, +Z, -Z.
 */
fun createCubemap(engine: Engine, faces: List<Bitmap>, label: String? = null): Texture {
    require(faces.size == 6)
    val size = faces[0].width
    if (label != null) EngineGuard.step("cubemap $label: build ${size}x$size")
    val texture = Texture.Builder()
        .width(size)
        .height(size)
        .levels(mipLevels(size, size))
        .sampler(Texture.Sampler.SAMPLER_CUBEMAP)
        .format(Texture.InternalFormat.RGBA8)
        .build(engine)
    for (face in 0 until 6) {
        if (label != null) EngineGuard.step("cubemap $label: upload face $face")
        // Cubemap faces upload through the z-offset form: level, x/y/z
        // offsets (z = face index), then width/height/depth. The
        // descriptor callback retains the buffer until Filament's
        // async upload has consumed it (see retainedUploadSources).
        val buffer = bitmapToRgbaBuffer(faces[face])
        retainedUploadSources.add(buffer)
        retainedUploadSources.add(faces[face])
        val descriptor = Texture.PixelBufferDescriptor(
            buffer,
            Texture.Format.RGBA,
            Texture.Type.UBYTE
        )
        descriptor.setCallback(buffer) { /* upload consumed; buffer stays retained */ }
        texture.setImage(engine, 0, 0, 0, face, size, size, 1, descriptor)
    }
    if (label != null) EngineGuard.step("cubemap $label: generateMipmaps")
    texture.generateMipmaps(engine)
    return texture
}

// ---------------------------------------------------------------------------
// Paper slips (ivory / neutral, never yellow)
// ---------------------------------------------------------------------------

private val paperTints = intArrayOf(
    Color.rgb(252, 250, 246), // ivory
    Color.rgb(255, 255, 255), // white
    Color.rgb(249, 248, 245), // warm-neutral (still B~R, no yellow cast)
    Color.rgb(246, 248, 251)  // cool white
)

/** Ivory paper with fibre noise and faint handwriting lines. [variant] 0..3. */
fun paperBitmap(variant: Int): Bitmap {
    val size = 256
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val random = Random(7000 + variant * 131)
    canvas.drawColor(paperTints[variant % paperTints.size])

    // Fibre noise (neutral gray fibres).
    val fibrePaint = Paint().apply { strokeWidth = 1f }
    repeat(1100) {
        val x = random.nextFloat() * size
        val y = random.nextFloat() * size
        val shade = if (random.nextBoolean()) 255 else 198
        fibrePaint.color = Color.argb(12 + random.nextInt(18), shade, shade, shade)
        canvas.drawLine(x, y, x + random.nextFloat() * 5f - 2.5f, y + random.nextFloat() * 2f - 1f, fibrePaint)
    }

    // Handwriting: wavy ruled lines of uneven length, slate-gray ink.
    val inkPaint = Paint().apply {
        color = Color.argb(115, 66, 72, 84)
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

    // Soft edge shading + a fold crease (neutral gray).
    val edgePaint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.72f,
            Color.argb(0, 90, 96, 108),
            Color.argb(40, 90, 96, 108),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), edgePaint)
    val creasePaint = Paint().apply {
        color = Color.argb(26, 96, 102, 114)
        strokeWidth = 5f
    }
    val creaseX = size * (0.3f + variant * 0.12f)
    canvas.drawLine(creaseX, 0f, creaseX + 8f, size.toFloat(), creasePaint)
    return bitmap
}

// ---------------------------------------------------------------------------
// Ground: soft contact shadow + subtle reflective sheen
// ---------------------------------------------------------------------------

/**
 * Radial disc texture: a tight neutral contact-shadow core under the jar
 * base, a wide soft falloff, and a faint bright sheen ring that reads as a
 * polished studio surface reflecting the glass. Alpha does the work; the
 * RGB stays neutral slate so it works on both #F5F5F7 and #0B0B0D.
 */
fun groundBitmap(): Bitmap {
    val size = 512
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Wide soft shadow.
    val shadowPaint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.5f,
            intArrayOf(
                Color.argb(96, 18, 22, 30),
                Color.argb(58, 18, 22, 30),
                Color.argb(20, 18, 22, 30),
                Color.argb(0, 18, 22, 30)
            ),
            floatArrayOf(0f, 0.40f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), shadowPaint)

    // Tight contact core (grounds the thick base).
    val corePaint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.30f,
            intArrayOf(
                Color.argb(110, 12, 15, 22),
                Color.argb(46, 12, 15, 22),
                Color.argb(0, 12, 15, 22)
            ),
            floatArrayOf(0f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), corePaint)

    // Reflective sheen ring just outside the base footprint.
    val sheenPaint = Paint().apply {
        shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.5f,
            intArrayOf(
                Color.argb(0, 235, 242, 252),
                Color.argb(0, 235, 242, 252),
                Color.argb(34, 235, 242, 252),
                Color.argb(0, 235, 242, 252)
            ),
            floatArrayOf(0f, 0.30f, 0.44f, 0.72f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), sheenPaint)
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
// Dust motes (neutral white, faint)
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
                Color.argb(150, 250, 252, 255),
                Color.argb(64, 240, 246, 252),
                Color.argb(0, 240, 246, 252)
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    return bitmap
}

// ---------------------------------------------------------------------------
// Environment cubemaps — neutral white/gray studio, zero warm cast
// ---------------------------------------------------------------------------
//
// Two cubemaps (v2 used one warm cubemap for both jobs, which is why the
// whole 3D rect was a brown gradient):
//  - IBL cubemap: a photographic studio — bright softbox key, dimmer fill,
//    narrow rim strip, gray floor. This is what the glass reflects; the
//    contrast between softboxes and gray walls is what gives the jar its
//    specular streaks and silhouette definition.
//  - Skybox cubemap: near-flat neutral matching the screen background
//    (#F5F5F7 light / #0B0B0D dark) with only a faint vertical falloff, so
//    the SceneView rect blends into the surrounding UI instead of reading
//    as a pasted illustration panel.

private fun cubemapFace(size: Int, draw: (Canvas, Paint) -> Unit): Bitmap {
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    draw(canvas, paint)
    return bitmap
}

private fun verticalGradient(
    canvas: Canvas,
    paint: Paint,
    size: Int,
    top: Int,
    horizon: Int,
    bottom: Int
) {
    paint.shader = android.graphics.LinearGradient(
        0f, 0f, 0f, size.toFloat(),
        intArrayOf(top, horizon, bottom),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    paint.shader = null
}

/** Soft-edged bright rectangle (a studio softbox) on a cubemap face. */
private fun softbox(
    canvas: Canvas,
    paint: Paint,
    size: Int,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    alpha: Int
) {
    val rect = RectF(left * size, top * size, right * size, bottom * size)
    // Halo first, then the bright core, so reflections have a soft edge.
    paint.shader = RadialGradient(
        rect.centerX(), rect.centerY(), rect.width() * 0.85f,
        intArrayOf(
            Color.argb(alpha, 255, 255, 255),
            Color.argb(alpha / 3, 248, 250, 252),
            Color.argb(0, 248, 250, 252)
        ),
        floatArrayOf(0f, 0.55f, 1f),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
    paint.shader = null
    paint.color = Color.argb(alpha, 255, 255, 255)
    canvas.drawRoundRect(rect, size * 0.05f, size * 0.05f, paint)
}

/**
 * IBL studio cubemap (128px faces). Light studio for light theme, dark
 * studio (bright strips on near-black) for dark theme — the glass keeps
 * crisp rim/specular definition in both.
 */
fun iblCubemapFaceBitmaps(darkTheme: Boolean): List<Bitmap> {
    val size = 128
    val top: Int
    val horizon: Int
    val bottom: Int
    val ceiling: Int
    val floor: Int
    if (darkTheme) {
        top = Color.rgb(52, 56, 64)
        horizon = Color.rgb(26, 28, 33)
        bottom = Color.rgb(10, 10, 13)
        ceiling = Color.rgb(70, 76, 86)
        floor = Color.rgb(8, 8, 10)
    } else {
        top = Color.rgb(250, 251, 252)
        horizon = Color.rgb(216, 220, 226)
        bottom = Color.rgb(150, 156, 164)
        ceiling = Color.rgb(255, 255, 255)
        floor = Color.rgb(128, 134, 142)
    }

    // +X: key softbox, upper area — the main specular streak on the glass.
    val px = cubemapFace(size) { canvas, paint ->
        verticalGradient(canvas, paint, size, top, horizon, bottom)
        softbox(canvas, paint, size, 0.16f, 0.10f, 0.58f, 0.52f, 255)
    }
    // -X: fill softbox, dimmer and lower.
    val nx = cubemapFace(size) { canvas, paint ->
        verticalGradient(canvas, paint, size, top, horizon, bottom)
        softbox(canvas, paint, size, 0.34f, 0.22f, 0.72f, 0.58f, if (darkTheme) 150 else 170)
    }
    // +Y: ceiling with a bright centre panel (lights the lid top + rim).
    val py = cubemapFace(size) { canvas, paint ->
        canvas.drawColor(ceiling)
        paint.shader = RadialGradient(
            size * 0.5f, size * 0.5f, size * 0.55f,
            Color.argb(140, 255, 255, 255),
            Color.argb(0, 255, 255, 255),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.shader = null
    }
    // -Y: studio floor.
    val ny = cubemapFace(size) { canvas, _ ->
        canvas.drawColor(floor)
    }
    // +Z (behind camera at rest): broad, dim frontal fill so the front
    // glass wall picks up a gentle sheen instead of going dead.
    val pz = cubemapFace(size) { canvas, paint ->
        verticalGradient(canvas, paint, size, top, horizon, bottom)
        softbox(canvas, paint, size, 0.24f, 0.14f, 0.76f, 0.46f, if (darkTheme) 110 else 130)
    }
    // -Z (behind the jar): narrow vertical rim strip for edge definition.
    val nz = cubemapFace(size) { canvas, paint ->
        verticalGradient(canvas, paint, size, top, horizon, bottom)
        softbox(canvas, paint, size, 0.42f, 0.06f, 0.58f, 0.72f, 235)
    }
    return listOf(px, nx, py, ny, pz, nz)
}

/**
 * Skybox cubemap: near-flat neutral studio backdrop whose horizon colour is
 * exactly the shared screen background, so the 3D view blends seamlessly.
 * Only a faint vertical falloff (slightly lighter above, slightly darker
 * below) keeps it from looking like a flat fill.
 */
fun skyboxCubemapFaceBitmaps(darkTheme: Boolean): List<Bitmap> {
    val size = 64
    val top: Int
    val horizon: Int
    val bottom: Int
    if (darkTheme) {
        top = Color.rgb(19, 19, 22)      // a hair above #0B0B0D
        horizon = Color.rgb(11, 11, 13)  // #0B0B0D exactly
        bottom = Color.rgb(7, 7, 9)
    } else {
        top = Color.rgb(252, 252, 253)
        horizon = Color.rgb(245, 245, 247) // #F5F5F7 exactly
        bottom = Color.rgb(232, 233, 237)
    }
    val side = cubemapFace(size) { canvas, paint ->
        verticalGradient(canvas, paint, size, top, horizon, bottom)
    }
    val up = cubemapFace(size) { canvas, _ -> canvas.drawColor(top) }
    val down = cubemapFace(size) { canvas, _ -> canvas.drawColor(bottom) }
    // Each face needs its own bitmap instance (upload reads them all).
    fun copyOf(source: Bitmap): Bitmap = source.copy(Bitmap.Config.ARGB_8888, false)
    return listOf(copyOf(side), copyOf(side), up, down, copyOf(side), copyOf(side))
}

/** Back-compat: the neutral light-studio IBL cubemap. */
fun cubemapFaceBitmaps(): List<Bitmap> = iblCubemapFaceBitmaps(darkTheme = false)
