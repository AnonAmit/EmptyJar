package com.anonamit.emptyjar.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.anonamit.emptyjar.domain.JarStats
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Renders the Wrapped share card (1080×1350) and shares it.
 *
 * Card: fixed Moment Jar palette (cream ground, frosted-cream card,
 * dark chocolate ink, cocoa secondary, butter accent) regardless of
 * device theme, so the shared image always looks like the product.
 * Editorial serif headline, system sans for stats, left-aligned grid,
 * real month bars. All text is measured/shrunk/wrapped before drawing —
 * nothing is clipped or garbled, and singular/plural is exact.
 *
 * Sealed jars: callers pass [includeWords] = false so no slip text (top
 * words) can leak onto the card; counts and dates only.
 */
object ShareUtils {

    fun shareWrappedCard(
        context: Context,
        stats: JarStats,
        includeWords: Boolean = true,
        activePercent: Int = stats.activePercent
    ) {
        val bitmap = renderWrappedBitmap(stats, includeWords, activePercent)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "emptyjar-wrapped-${stats.year}.png")
        FileOutputStream(file).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val slipLabel = if (stats.totalNotes == 1) "1 slip" else "${stats.totalNotes} slips"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "My ${stats.year}, folded slip by slip — $slipLabel in my EmptyJar."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share your Wrapped"))
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    // -- Card rendering -------------------------------------------------------

    private val ground = 0xFFF6EEDD.toInt()
    private val cardWhite = 0xFFFFFBF0.toInt()
    private val ink = 0xFF3B2A20.toInt()
    private val secondary = 0xFF6B4F3A.toInt()
    private val hairline = 0xFFE3D5BE.toInt()
    private val accent = 0xFFF2C94C.toInt()
    private val barSoft = 0xFFDDD3F5.toInt()

    private fun paint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        serif: Boolean = false,
        letterSpacing: Float = 0f
    ): Paint = Paint().apply {
        this.color = color
        textSize = size
        isAntiAlias = true
        typeface = Typeface.create(
            if (serif) Typeface.SERIF else Typeface.SANS_SERIF,
            if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        this.letterSpacing = letterSpacing
    }

    /** Shrinks [paint]'s text size until [text] fits [maxWidth]. */
    private fun fit(paint: Paint, text: String, maxWidth: Float): Paint {
        while (paint.textSize > 20f && paint.measureText(text) > maxWidth) {
            paint.textSize -= 4f
        }
        return paint
    }

    private fun renderWrappedBitmap(
        stats: JarStats,
        includeWords: Boolean,
        activePercent: Int
    ): Bitmap {
        val w = 1080
        val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(ground)

        // White card with hairline border and a soft, neutral shadow.
        val card = RectF(56f, 56f, w - 56f, h - 56f)
        val shadow = Paint().apply {
            color = 0x1A000000
            isAntiAlias = true
            maskFilter = BlurMaskFilter(28f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(
            RectF(card.left, card.top + 14f, card.right, card.bottom + 14f),
            44f, 44f, shadow
        )
        canvas.drawRoundRect(card, 44f, 44f, Paint().apply {
            color = cardWhite
            isAntiAlias = true
        })
        canvas.drawRoundRect(card, 44f, 44f, Paint().apply {
            color = hairline
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        })

        val left = 128f
        val right = w - 128f
        val contentWidth = right - left
        var y = 140f

        // Eyebrow with accent dot.
        canvas.drawCircle(left + 9f, y - 12f, 9f, Paint().apply {
            color = accent
            isAntiAlias = true
        })
        canvas.drawText(
            "EMPTYJAR · WRAPPED",
            left + 36f, y,
            paint(34f, secondary, bold = true, letterSpacing = 0.16f)
        )
        y += 92f

        // Serif headline.
        val headline = paint(82f, ink, serif = true)
        canvas.drawText(
            "Your ${stats.year} in", left, y,
            fit(headline, "Your ${stats.year} in", contentWidth)
        )
        y += 96f
        canvas.drawText("folded slip by slip.", left, y, fit(headline, "folded slip by slip.", contentWidth))
        y += 66f

        if (stats.totalNotes == 0) {
            canvas.drawText(
                "The jar is waiting.",
                left, y + 60f,
                fit(paint(56f, ink, serif = true), "The jar is waiting.", contentWidth)
            )
            drawFooter(canvas, left, right, h)
            return bitmap
        }

        // Big count + label on one baseline row.
        val countPaint = fit(
            paint(176f, ink, bold = true),
            stats.totalNotes.toString(),
            contentWidth * 0.62f
        )
        y += 124f
        canvas.drawText(stats.totalNotes.toString(), left, y, countPaint)
        val countWidth = countPaint.measureText(stats.totalNotes.toString())
        val slipWord = if (stats.totalNotes == 1) "slip\nsaved" else "slips\nsaved"
        val slipPaint = paint(52f, secondary, serif = true)
        slipWord.split("\n").forEachIndexed { i, line ->
            canvas.drawText(line, left + countWidth + 36f, y - 58f + i * 62f, slipPaint)
        }
        y += 52f

        // Hairline, then a 2×2 stat grid.
        canvas.drawLine(left, y, right, y, Paint().apply {
            color = hairline
            strokeWidth = 2f
        })
        y += 72f
        val colWidth = contentWidth / 2f
        val grid = listOf(
            plural(stats.activeDays, "day") to "days you wrote",
            plural(stats.longestStreak, "day") to "longest run",
            stats.bestMonthName to
                "fullest month · ${plural(stats.bestMonthCount, "slip")}",
            "${activePercent.coerceIn(0, 100)}%" to "of the year so far"
        )
        grid.forEachIndexed { i, (value, label) ->
            val x = left + (i % 2) * colWidth
            val rowY = y + (i / 2) * 124f
            canvas.drawText(
                value, x, rowY,
                fit(paint(56f, ink, bold = true), value, colWidth - 28f)
            )
            canvas.drawText(
                label, x, rowY + 46f,
                fit(paint(36f, secondary), label, colWidth - 28f)
            )
        }
        y += 124f + 46f + 40f

        // Month bars (real counts; fullest month in accent).
        val counts = stats.monthCounts
        val maxCount = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
        val barAreaHeight = 96f
        val baseline = y + barAreaHeight
        val slot = contentWidth / 12f
        val initials = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
        val initialPaint = paint(30f, secondary).apply {
            textAlign = Paint.Align.CENTER
        }
        counts.forEachIndexed { i, count ->
            val barHeight = if (count == 0) 6f
            else (barAreaHeight * count / maxCount).coerceAtLeast(14f)
            val barLeft = left + i * slot + slot * 0.22f
            val barRight = left + (i + 1) * slot - slot * 0.22f
            canvas.drawRoundRect(
                RectF(barLeft, baseline - barHeight, barRight, baseline),
                7f, 7f,
                Paint().apply {
                    color = if (count == maxCount) accent else barSoft
                    isAntiAlias = true
                }
            )
            canvas.drawText(
                initials[i],
                left + i * slot + slot / 2f,
                baseline + 42f,
                initialPaint
            )
        }
        y = baseline + 82f

        // Words line — only when unsealed and a word genuinely repeats.
        val words = if (includeWords) {
            stats.topWords.filter { it.second >= 2 }.take(3)
        } else {
            emptyList()
        }
        if (words.isNotEmpty()) {
            val text = "Words you returned to: " +
                words.joinToString(" · ") { it.first }
            val textPaint = TextPaint(paint(40f, ink, serif = true))
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, textPaint, contentWidth.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.15f)
                .setMaxLines(2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(left, y)
            layout.draw(canvas)
            canvas.restore()
        }

        drawFooter(canvas, left, right, h)
        return bitmap
    }

    private fun drawFooter(canvas: Canvas, left: Float, right: Float, h: Int) {
        val footerY = h - 150f
        canvas.drawLine(left, footerY - 56f, right, footerY - 56f, Paint().apply {
            color = hairline
            strokeWidth = 2f
        })
        canvas.drawText(
            "One moment a day. One jar a year.",
            left, footerY,
            paint(36f, secondary)
        )
        val brand = paint(36f, ink, bold = true)
        val label = "EmptyJar"
        canvas.drawText(label, right - brand.measureText(label), footerY, brand)
    }

    private fun plural(count: Int, singular: String): String =
        String.format(Locale.US, "%,d %s", count, if (count == 1) singular else singular + "s")
}
