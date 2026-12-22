package com.anonamit.emptyjar

import android.app.Application
import com.anonamit.emptyjar.diagnostics.AppLog
import com.anonamit.emptyjar.diagnostics.CrashReports
import com.anonamit.emptyjar.diagnostics.EngineGuard
import com.anonamit.emptyjar.jar3d.JarRendererDiagnostics
import com.anonamit.emptyjar.notifications.NotificationHelper

class EmptyJarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Crash logging first, before anything that could fail (v3.0.2):
        // in-app log buffer + uncaught-exception reports on disk, and
        // the native-engine breadcrumb check that latches safe mode if
        // the previous launch died inside Filament init.
        AppLog.init(this)
        CrashReports.install(this)
        CrashReports.extraDiagnosticsProvider = {
            val renderer = JarRendererDiagnostics.current
            buildString {
                appendLine(
                    "Renderer: ${renderer.kind}" +
                        (renderer.qualityTier?.let { " · $it" } ?: "") +
                        if (renderer.refractionActive) " · refraction on" else ""
                )
                renderer.failureReason?.let { appendLine("Renderer failure: $it") }
                append("Engine safe mode: ${EngineGuard.safeMode}")
            }
        }
        EngineGuard.init(this)
        val crashedStep = EngineGuard.checkPreviousCrash()
        AppLog.log(
            "App",
            "onCreate (safeMode=${EngineGuard.safeMode}" +
                (crashedStep?.let { ", previous crash at step: $it" } ?: "") + ")"
        )
        NotificationHelper.createChannel(this)
    }
}
