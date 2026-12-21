package com.anonamit.emptyjar.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Background Drive sync, scheduled (debounced) after every local change.
 * Network failures retry a few times; auth problems finish quietly and
 * surface in the UI state instead of looping in the background.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return when (SyncManager.get(applicationContext).syncNow()) {
            SyncOutcome.SUCCESS,
            SyncOutcome.NOT_SIGNED_IN,
            SyncOutcome.NEEDS_AUTH,
            SyncOutcome.FAILED -> Result.success()
            SyncOutcome.NETWORK_ERROR ->
                if (runAttemptCount < 3) Result.retry() else Result.success()
        }
    }
}
