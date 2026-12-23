package com.anonamit.emptyjar.ui.moment

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/**
 * Weather painted over the room (v4.0.4): drifting clouds, rain
 * streaks, storm glow, snow, fog bands, sun rays and dust motes —
 * pure Compose Canvas, modest particle counts, deterministic
 * placement so nothing pops between frames.
 *
 * Two layers: [drawWeatherBack] behind the jar (veils, clouds,
 * rays) and [drawWeatherFront] in front (sparse rain/snow/fog) so
 * the weather feels like it is in the room, not on a poster.
 *
 * Storm lightning is a slow, faint glow at most once every ~11
 * seconds — never a strobe — and is disabled entirely with reduced
 * motion. Reduced motion also freezes particles in place.
 */

private fun wHash(i: Int, salt: Int = 0): Float {
    val v = sin(i * 127.1 + salt * 311.7) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat()
}

fun DrawScope.drawWeatherBack(
    weather: WeatherMood,
    timeMs: Long,
    reducedMotion: Boolean,
    dark: Boolean
) {
    val w = size.width
    val h = size.height
    val t = if (reducedMotion) 4000L else timeMs
    when (weather) {
        WeatherMood.SUNNY -> {
            // Sun rays slanting in from the top corner.
            val ray = Color(0xFFFFE9A8)
            for (i in 0..4) {
                val x0 = w * (0.45f + i * 0.16f)
                val sway = sin(t / 5200.0 + i * 1.3).toFloat() * w * 0.012f
                drawLine(
                    ray.copy(alpha = 0.10f - i * 0.012f),
                    Offset(x0 + sway, -h * 0.05f),
                    Offset(x0 - w * 0.34f + sway, h * 0.72f),
                    strokeWidth = w * (0.055f - i * 0.007f)
                )
            }
            drawRect(
                brush = Brush.radialGradient(
                    listOf(
                        Color(0xFFFFF0BE).copy(alpha = if (dark) 0.16f else 0.34f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.92f, h * 0.02f),
                    radius = w * 0.85f
                )
            )
        }
        WeatherMood.CLOUDY, WeatherMood.STORM -> {
            val storm = weather == WeatherMood.STORM
            // Grey veil over the room light.
            drawRect(
                Color(if (storm) 0xFF46505E else 0xFF9AA39B)
                    .copy(alpha = if (storm) 0.20f else 0.12f)
            )
            // Drifting cloud banks across the top.
            val cloud = if (dark || storm) Color(0xFF8B96A4) else Color(0xFFFFFFFF)
            val speed = if (storm) 26000f else 46000f
            for (i in 0..5) {
                val drift = ((t / speed) + wHash(i, 3)) % 1.35f - 0.18f
                val cx = drift * w
                val cy = h * (0.045f + wHash(i, 4) * 0.13f)
                val cw = w * (0.34f + wHash(i, 5) * 0.30f)
                val alpha = (if (storm) 0.20f else 0.30f) *
                    (0.65f + wHash(i, 6) * 0.35f)
                for (puff in 0..3) {
                    drawOval(
                        cloud.copy(alpha = alpha * (1f - puff * 0.16f)),
                        topLeft = Offset(
                            cx - cw / 2 + puff * cw * 0.18f,
                            cy - cw * 0.10f + puff * cw * 0.035f
                        ),
                        size = Size(cw * (0.72f - puff * 0.10f), cw * 0.30f)
                    )
                }
            }
            if (storm && !reducedMotion) {
                // Far-off lightning: a slow, faint glow, at most once
                // per ~11s cycle, eased in and out. No strobe.
                val cycleMs = 11_000L
                val cycle = t / cycleMs
                val phase = (t % cycleMs) / cycleMs.toFloat()
                // Only some cycles glow, at a hashed moment.
                if (wHash(cycle.toInt(), 9) > 0.35f) {
                    val at = 0.25f + wHash(cycle.toInt(), 10) * 0.5f
                    val dist = kotlin.math.abs(phase - at)
                    if (dist < 0.045f) {
                        val glow = (1f - dist / 0.045f)
                        val eased = glow * glow * (3f - 2f * glow)
                        drawRect(
                            brush = Brush.radialGradient(
                                listOf(
                                    Color(0xFFDCE6FF).copy(alpha = 0.13f * eased),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.78f, h * 0.08f),
                                radius = w * 1.05f
                            )
                        )
                    }
                }
            }
        }
        WeatherMood.RAINY -> {
            drawRect(Color(0xFF7E97A3).copy(alpha = 0.12f))
            drawRain(timeMs = t, count = 70, slant = 0.16f, alpha = 0.34f)
        }
        WeatherMood.SNOW -> {
            drawRect(Color(0xFFE9F0F6).copy(alpha = if (dark) 0.07f else 0.14f))
            drawSnow(timeMs = t, count = 46, alpha = 0.75f)
            // Settled snow along the desk line.
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.35f)),
                    startY = h * 0.90f, endY = h
                ),
                topLeft = Offset(0f, h * 0.90f),
                size = Size(w, h * 0.10f)
            )
        }
        WeatherMood.FOG -> {
            drawRect(Color(0xFFDDE2DA).copy(alpha = if (dark) 0.10f else 0.20f))
            drawFogBands(timeMs = t, alpha = if (dark) 0.13f else 0.22f)
        }
    }
}

fun DrawScope.drawWeatherFront(
    weather: WeatherMood,
    timeMs: Long,
    reducedMotion: Boolean
) {
    val t = if (reducedMotion) 4000L else timeMs
    when (weather) {
        WeatherMood.SUNNY -> {
            // Dust motes floating in the light.
            val w = size.width
            val h = size.height
            for (i in 0..22) {
                val fx = (wHash(i, 21) +
                    sin(t / 9000.0 + i * 2.1).toFloat() * 0.012f)
                val fy = (wHash(i, 22) +
                    (t / 60000f) * (0.10f + wHash(i, 23) * 0.12f)) % 1f
                val twinkle = 0.35f + 0.65f *
                    (0.5f + 0.5f * sin(t / 1400.0 + i * 1.7).toFloat())
                drawCircle(
                    Color(0xFFFFF3C4).copy(alpha = 0.38f * twinkle),
                    radius = 1.6f + wHash(i, 24) * 2.2f,
                    center = Offset(fx * w, fy * h)
                )
            }
        }
        WeatherMood.RAINY ->
            drawRain(timeMs = t, count = 26, slant = 0.16f, alpha = 0.22f, salt = 40)
        WeatherMood.STORM ->
            drawRain(timeMs = t, count = 90, slant = 0.34f, alpha = 0.40f, salt = 60)
        WeatherMood.SNOW ->
            drawSnow(timeMs = t, count = 22, alpha = 0.9f, salt = 80)
        WeatherMood.FOG ->
            drawFogBands(timeMs = t, alpha = 0.13f, salt = 100)
        WeatherMood.CLOUDY -> Unit
    }
}

private fun DrawScope.drawRain(
    timeMs: Long,
    count: Int,
    slant: Float,
    alpha: Float,
    salt: Int = 0
) {
    val w = size.width
    val h = size.height
    val drop = Color(0xFFDCEBF2)
    for (i in 0 until count) {
        val speed = 0.55f + wHash(i, salt + 1) * 0.65f
        val fall = (wHash(i, salt + 2) + (timeMs / 1000f) * speed) % 1.12f - 0.06f
        val x = (wHash(i, salt + 3) + fall * slant * 0.35f) % 1.05f * w
        val y = fall * h
        val len = h * (0.022f + wHash(i, salt + 4) * 0.030f)
        drawLine(
            drop.copy(alpha = alpha * (0.55f + wHash(i, salt + 5) * 0.45f)),
            Offset(x, y),
            Offset(x - len * slant, y + len),
            strokeWidth = 1.7f
        )
    }
}

private fun DrawScope.drawSnow(
    timeMs: Long,
    count: Int,
    alpha: Float,
    salt: Int = 0
) {
    val w = size.width
    val h = size.height
    for (i in 0 until count) {
        val speed = 0.028f + wHash(i, salt + 1) * 0.045f
        val fall = (wHash(i, salt + 2) + (timeMs / 1000f) * speed) % 1.08f - 0.04f
        val sway = sin(timeMs / 1600.0 + i * 1.9).toFloat() * w * 0.016f
        val x = wHash(i, salt + 3) * w + sway
        drawCircle(
            Color.White.copy(alpha = alpha * (0.5f + wHash(i, salt + 4) * 0.5f)),
            radius = 2.0f + wHash(i, salt + 5) * 3.4f,
            center = Offset(x, fall * h)
        )
    }
}

private fun DrawScope.drawFogBands(timeMs: Long, alpha: Float, salt: Int = 0) {
    val w = size.width
    val h = size.height
    val mist = Color(0xFFF2F4EE)
    for (i in 0..4) {
        val drift = sin(timeMs / 14000.0 + i * 2.4 + salt).toFloat() * w * 0.06f
        val cy = h * (0.30f + i * 0.15f)
        val bandH = h * (0.10f + wHash(i, salt + 7) * 0.07f)
        drawOval(
            brush = Brush.radialGradient(
                listOf(mist.copy(alpha = alpha), Color.Transparent),
                center = Offset(w * 0.5f + drift, cy),
                radius = w * 0.72f
            ),
            topLeft = Offset(-w * 0.22f + drift, cy - bandH / 2),
            size = Size(w * 1.44f, bandH)
        )
    }
}
