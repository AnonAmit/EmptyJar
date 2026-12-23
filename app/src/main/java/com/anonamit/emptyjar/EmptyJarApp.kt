package com.anonamit.emptyjar

import android.app.Application
import com.anonamit.emptyjar.diagnostics.AppLog
import com.anonamit.emptyjar.diagnostics.CrashReports
import com.anonamit.emptyjar.notifications.NotificationHelper

class EmptyJarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Crash logging first, before anything that could fail:
        // in-app log buffer + uncaught-exception reports on disk.
        // v4 has no native engine, so there is no safe-mode latch.
        AppLog.init(this)
        CrashReports.install(this)
        CrashReports.extraDiagnosticsProvider = {
            "Renderer: Compose Canvas (painted jar, no native engine)"
        }
        AppLog.log("App", "onCreate")
        NotificationHelper.createChannel(this)
    }
}
