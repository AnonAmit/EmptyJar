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
 *
 * v3.0.3: a crash-latched safe mode auto-clears once after an app
 * update (versionCode change), so a fix release retries the engine
 * without the user hunting for the Developer toggle. A safe mode the
 * user enabled manually is never auto-cleared. If the retry crashes
 * again, safe mode re-latches on the new version as usual.
 */
object EngineGuard {

    private const val MARKER = "engine-init.marker"
    private const val SAFE_MODE = "engine-safe-mode.flag"
    private const val VERSION_FILE = "engine-version.txt"
    private const val CRASH_LATCH_PREFIX = "latched after crash"

    private var appContext: Context? = null

    /** True when this launch is the first on a new versionCode. */
    private var versionChangedThisLaunch: Boolean = false

    fun init(context: Context) {
        appContext = context.applicationContext
        try {
            val current = currentVersionCode(context)
            val versionFile = File(context.filesDir, VERSION_FILE)
            val stored = versionFile.takeIf { it.exists() }
                ?.readText()?.trim()?.toLongOrNull()
            versionChangedThisLaunch = stored != current
            if (versionChangedThisLaunch) {
                val safeMode = safeModeFile()
                val latch = safeMode?.takeIf { it.exists() }?.readText().orEmpty()
                if (latch.startsWith(CRASH_LATCH_PREFIX)) {
                    safeMode?.delete()
                    AppLog.log(
                        "EngineGuard",
                        "App updated (versionCode $stored -> $current): " +
                            "clearing crash safe-mode latch for one engine retry"
                    )
                }
                versionFile.writeText(current.toString())
            }
        } catch (_: Throwable) {
            // Version tracking must never break startup.
        }
    }

    private fun currentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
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
            if (versionChangedThisLaunch) {
                // Crash was on the previous version and this build has
                // not retried yet: report it, but do not latch — the
                // updated engine gets one automatic retry.
                AppLog.log(
                    "EngineGuard",
                    "Previous version died during engine init step: $step — " +
                        "app updated since, retrying engine once (no safe-mode latch)"
                )
            } else {
                safeModeFile()?.writeText("$CRASH_LATCH_PREFIX during: $step")
                AppLog.log("EngineGuard", "Previous launch died during engine init step: $step — safe mode latched")
            }
            CrashReports.writeReport(
                title = "Native crash during 3D engine init (inferred)",
                body = buildString {
                    appendLine("The app died during Filament initialisation step: $step")
                    appendLine("No Java stack trace exists for a native crash; the recent")
                    appendLine("app log below shows the exact init sequence reached.")
                    if (versionChangedThisLaunch) {
                        appendLine("The app has been updated since that crash, so the")
                        appendLine("3D engine will retry automatically on this launch.")
                    } else {
                        appendLine("Safe mode is now ON: the jar uses the Canvas fallback")
                        appendLine("until the 3D engine is re-enabled in Settings → Developer.")
                    }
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
