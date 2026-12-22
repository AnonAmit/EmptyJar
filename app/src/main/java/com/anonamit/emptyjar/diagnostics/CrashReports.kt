package com.anonamit.emptyjar.diagnostics

import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Built-in crash reporting (v3.0.2) — no third-party apps or SDKs.
 *
 * - [install] sets a default uncaught-exception handler in
 *   Application.onCreate that writes a plain-text report to
 *   filesDir/crash-reports/<timestamp>.txt (last [MAX_REPORTS] kept),
 *   then chains to the previous handler so the process still dies
 *   normally. The handler is fully defensive: it cannot throw.
 * - Native crashes (SIGSEGV in Filament) can't be caught by any Java
 *   handler; those are covered by [EngineGuard]'s breadcrumb marker,
 *   which synthesises a report on the next launch.
 * - Reports are surfaced in-app (launch dialog + Settings → Developer)
 *   with view / copy / share / delete.
 */
object CrashReports {

    private const val DIR_NAME = "crash-reports"
    private const val MAX_REPORTS = 5
    private const val VIEWED_SUFFIX = ".viewed"

    /** Extra diagnostics (renderer state etc.) supplied by jar3d. */
    @Volatile
    var extraDiagnosticsProvider: (() -> String)? = null

    private var appContext: Context? = null
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                writeReport(
                    title = "Uncaught exception",
                    body = buildString {
                        appendLine("Thread: ${thread.name} (id=${thread.id})")
                        appendLine()
                        append(stackTraceOf(throwable))
                    }
                )
            } catch (_: Throwable) {
                // The crash handler itself must never crash.
            }
            // Chain: let Android show its normal crash behaviour.
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** Write a report file; returns it, or null on failure. Never throws. */
    fun writeReport(title: String, body: String): File? {
        return try {
            val context = appContext ?: return null
            val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            var file = File(dir, "crash-$stamp.txt")
            var suffix = 1
            while (file.exists()) {
                file = File(dir, "crash-$stamp-${suffix++}.txt")
            }
            file.writeText(reportHeader(title) + "\n" + body + "\n\n--- Recent app log ---\n" + AppLog.tail(200) + "\n")
            prune(dir)
            file
        } catch (_: Throwable) {
            null
        }
    }

    private fun prune(dir: File) {
        try {
            val reports = reportFiles(dir)
            if (reports.size > MAX_REPORTS) {
                reports.drop(MAX_REPORTS).forEach { old ->
                    old.delete()
                    File(old.path + VIEWED_SUFFIX).delete()
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun reportFiles(dir: File): List<File> =
        (dir.listFiles { f -> f.name.startsWith("crash-") && f.name.endsWith(".txt") }
            ?: emptyArray())
            .sortedByDescending { it.lastModified() }

    /** All reports, newest first. */
    fun list(context: Context): List<File> =
        reportFiles(File(context.filesDir, DIR_NAME))

    /** Newest report the user hasn't viewed/dismissed yet, if any. */
    fun latestUnviewed(context: Context): File? =
        list(context).firstOrNull { !File(it.path + VIEWED_SUFFIX).exists() }

    fun markViewed(file: File) {
        try {
            File(file.path + VIEWED_SUFFIX).writeText("viewed")
        } catch (_: Throwable) {
        }
    }

    fun delete(file: File) {
        try {
            file.delete()
            File(file.path + VIEWED_SUFFIX).delete()
        } catch (_: Throwable) {
        }
    }

    fun read(file: File): String = try {
        file.readText()
    } catch (t: Throwable) {
        "Could not read report: ${t.message}"
    }

    /** Share intent for a report's text (user picks the destination). */
    fun shareIntent(text: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "EmptyJar crash report")
            putExtra(Intent.EXTRA_TEXT, text)
        }

    /** Diagnostics snapshot for Settings → Developer → Copy diagnostics. */
    fun diagnosticsText(context: Context): String = buildString {
        append(reportHeader("Diagnostics"))
        appendLine()
        appendLine("--- Recent app log ---")
        appendLine(AppLog.tail(200))
    }

    private fun reportHeader(title: String): String {
        val context = appContext
        val version = try {
            val info = context?.packageManager?.getPackageInfo(context.packageName, 0)
            "${info?.versionName} (${info?.longVersionCode})"
        } catch (_: Throwable) {
            "unknown"
        }
        return buildString {
            appendLine("EmptyJar $title")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("App version: $version")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            try {
                extraDiagnosticsProvider?.invoke()?.let { appendLine(it) }
            } catch (_: Throwable) {
            }
        }
    }

    private fun stackTraceOf(throwable: Throwable): String {
        val writer = StringWriter()
        throwable.printStackTrace(PrintWriter(writer))
        return writer.toString()
    }
}
