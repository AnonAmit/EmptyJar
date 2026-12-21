package com.anonamit.emptyjar.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.anonamit.emptyjar.domain.JarStats
import java.io.File
import java.io.FileOutputStream

/** Renders the Wrapped share card as a bitmap and shares it. */
object ShareUtils {

    fun shareWrappedCard(context: Context, stats: JarStats) {
        val bitmap = renderWrappedBitmap(stats)
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "emptyjar-wrapped-${stats.year}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "My ${stats.year} in good moments — ${stats.totalNotes} slips in my EmptyJar."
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

    private fun renderWrappedBitmap(stats: JarStats): Bitmap {
        val w = 1080
        val h = 1350
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(0xFFFFF3D6.toInt(), 0xFFFFD98A.toInt(), 0xFFF5A623.toInt()),
                null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)

        val ink = 0xFF3E2C1A.toInt()
        fun textPaint(size: Float, bold: Boolean = false, color: Int = ink) = Paint().apply {
            this.color = color
            textSize = size
            isAntiAlias = true
            typeface = if (bold) Typeface.create(Typeface.SERIF, Typeface.BOLD)
            else Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        var y = 190f
        canvas.drawText("EMPTYJAR", w / 2f, y, textPaint(44f, bold = true)); y += 120f
        canvas.drawText("My ${stats.year} in", w / 2f, y, textPaint(84f, bold = true)); y += 100f
        canvas.drawText("good moments", w / 2f, y, textPaint(84f, bold = true)); y += 170f

        canvas.drawText("${stats.totalNotes}", w / 2f, y, textPaint(190f, bold = true)); y += 70f
        canvas.drawText("slips in the jar", w / 2f, y, textPaint(46f)); y += 150f

        val lines = listOf(
            "Longest streak: ${stats.longestStreak} days",
            "Best month: ${stats.bestMonthName}",
            "Good days: ${stats.activeDays} (${stats.activePercent}% of the year so far)"
        )
        for (line in lines) {
            canvas.drawText(line, w / 2f, y, textPaint(48f)); y += 84f
        }
        y += 40f
        if (stats.topWords.isNotEmpty()) {
            canvas.drawText(
                "My year in words: " + stats.topWords.take(3).joinToString(", ") { it.first },
                w / 2f, y, textPaint(44f)
            ); y += 110f
        }
        canvas.drawText("One good moment a day. One jar a year.", w / 2f, h - 110f, textPaint(40f))

        return bitmap
    }
}
