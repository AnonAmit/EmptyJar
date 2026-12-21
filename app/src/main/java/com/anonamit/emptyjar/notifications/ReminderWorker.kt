package com.anonamit.emptyjar.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.anonamit.emptyjar.data.SettingsStore
import kotlinx.coroutines.flow.first

/** Shows the daily reminder, then books tomorrow's. */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        NotificationHelper.showReminder(applicationContext)
        val settings = SettingsStore(applicationContext).settings.first()
        if (settings.reminderEnabled) {
            ReminderScheduler.schedule(
                applicationContext, settings.reminderHour, settings.reminderMinute
            )
        }
        return Result.success()
    }
}
