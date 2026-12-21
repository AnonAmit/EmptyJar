package com.anonamit.emptyjar

import android.app.Application
import com.anonamit.emptyjar.notifications.NotificationHelper

class EmptyJarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
    }
}
