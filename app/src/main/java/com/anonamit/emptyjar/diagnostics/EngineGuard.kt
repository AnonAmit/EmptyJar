package com.anonamit.emptyjar.diagnostics

import android.content.Context
import java.io.File

/**
 * Native-crash guard for the Filament engine (v3.0.2).
 *
 * v3.0.1 crashed on launch on the CMF Phone 2 Pro the first time the
 * real engine actually started. A native SIGSEGV inside Filament
 * cannot be caught by try/catch or an uncaught-exception handler, so
 * this guard uses breadcrumbs instead:
 *
 * - Before engine init, [beginInit] writes a marker file naming the
 *   current step; [step] updates it as init progresses; [initComplete]
 *   deletes it once the first frame has rendered.
 * - On the next launch, [checkPreviousCrash] finds a leftover marker
 *   => the previous process died during that step. It synthesises a
 *   crash report (with the persisted log tail) and latches SAFE MODE:
 *   the jar renders with the Canvas fallback and Filament is not
 *   touched again until the user re-enables it in
 *   Settings → Developer → "3D engine (Filament)".
 *
 * This guarantees no crash loop: worst case the app opens with the
 * fallback jar and a report the user can copy/share.
 */
object EngineGuard {

    private const val MARKER = "engine-init.marker"
    private const val SAFE_MODE = "engine-safe-mode.flag"

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun markerFile(): File? = appContext?.let { File(it.filesDir, MARKER) }
    private fun safeModeFile(): File? = appContext?.let { File(it.filesDir, SAFE_MODE) }

    val safeMode: Boolean get() = safeModeFile()?.exists() == true

    /**
     * Call once at startup. If a previous init never completed, latch
     * safe mode and write a crash report naming the step it died on.
     * Returns the step name if a crash was detected, else null.
     */
    fun checkPreviousCrash(): String? {
        return try {
            val marker = markerFile() ?: return null
            if (!marker.exists()) return null
            val step = marker.readText().trim().ifEmpty { "unknown step" }
            marker.delete()
            safeModeFile()?.writeText("latched after crash during: $step")
            AppLog.log("EngineGuard", "Previous launch died during engine init step: $step — safe mode latched")
            CrashReports.writeReport(
                title = "Native crash during 3D engine init (inferred)",
                body = buildString {
                    appendLine("The app died during Filament initialisation step: $step")
                    appendLine("No Java stack trace exists for a native crash; the recent")
                    appendLine("app log below shows the exact init sequence reached.")
                    appendLine("Safe mode is now ON: the jar uses the Canvas fallback")
                    appendLine("until the 3D engine is re-enabled in Settings → Developer.")
                }
            )
            step
        } catch (_: Throwable) {
            null
        }
    }

    /** Record that engine init is starting (step = first step name). */
    fun beginInit(step: String) = writeMarker(step)

    /** Update the breadcrumb as init progresses. */
    fun step(name: String) {
        AppLog.log("Jar3D", "init step: $name")
        writeMarker(name)
    }

    /** Init + first frame succeeded: clear the breadcrumb. */
    fun initComplete() {
        try {
            markerFile()?.delete()
            AppLog.log("Jar3D", "engine init complete, first frame rendered")
        } catch (_: Throwable) {
        }
    }

    /** User re-enabled the engine from Developer settings. */
    fun clearSafeMode() {
        try {
            safeModeFile()?.delete()
            markerFile()?.delete()
            AppLog.log("EngineGuard", "Safe mode cleared by user; engine will retry next launch")
        } catch (_: Throwable) {
        }
    }

    /** User manually disabled the engine from Developer settings. */
    fun enableSafeMode(reason: String) {
        try {
            safeModeFile()?.writeText(reason)
            AppLog.log("EngineGuard", "Safe mode enabled: $reason")
        } catch (_: Throwable) {
        }
    }

    private fun writeMarker(step: String) {
        try {
            markerFile()?.writeText(step)
        } catch (_: Throwable) {
        }
    }
}
