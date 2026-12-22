package com.anonamit.emptyjar.diagnostics

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight in-app log (v3.0.2): a ring buffer in memory plus a
 * persisted tail on disk, so the last moments before a crash — Java or
 * native — survive the process dying and can be attached to a crash
 * report the user copies/shares from the phone. No third-party SDK.
 *
 * Every entry is appended to filesDir/app-log.txt synchronously (small
 * writes, key events only — not a hot path) and the file is trimmed to
 * the last [MAX_FILE_LINES] lines on init.
 */
object AppLog {

    private const val MAX_BUFFER = 300
    private const val MAX_FILE_LINES = 400
    private const val FILE_NAME = "app-log.txt"

    private val buffer = ArrayDeque<String>()
    private var logFile: File? = null
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    @Synchronized
    fun init(context: Context) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            logFile = file
            if (file.exists()) {
                val lines = file.readLines()
                if (lines.size > MAX_FILE_LINES) {
                    file.writeText(lines.takeLast(MAX_FILE_LINES).joinToString("\n") + "\n")
                }
                // Seed the buffer with the previous session's tail so a
                // crash report written this session still shows context.
                lines.takeLast(60).forEach { buffer.addLast(it) }
            }
        } catch (_: Throwable) {
            // Logging must never break startup.
        }
    }

    @Synchronized
    fun log(tag: String, message: String, throwable: Throwable? = null) {
        try {
            val line = buildString {
                append(timeFormat.format(Date()))
                append(" [").append(tag).append("] ").append(message)
                if (throwable != null) {
                    append(" — ").append(throwable.javaClass.name)
                    throwable.message?.let { append(": ").append(it) }
                }
            }
            buffer.addLast(line)
            while (buffer.size > MAX_BUFFER) buffer.removeFirst()
            logFile?.appendText(line + "\n")
            Log.i("EmptyJar", line)
        } catch (_: Throwable) {
            // Never let logging crash the app.
        }
    }

    /** Last [count] log lines, oldest first. */
    @Synchronized
    fun tail(count: Int = 200): String =
        buffer.takeLast(count).joinToString("\n")
}
