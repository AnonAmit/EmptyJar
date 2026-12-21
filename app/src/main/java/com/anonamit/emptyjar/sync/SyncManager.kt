package com.anonamit.emptyjar.sync

import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.anonamit.emptyjar.data.AppDatabase
import com.anonamit.emptyjar.data.Note
import com.anonamit.emptyjar.data.NoteRepository
import com.anonamit.emptyjar.data.SettingsStore
import com.google.android.gms.auth.GoogleAuthException
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.TimeUnit

/** What the UI shows about Drive backup. */
data class SyncUiState(
    val signedInEmail: String? = null,
    val phase: Phase = Phase.SignedOut,
    val lastSyncAt: Long? = null,
    val errorMessage: String? = null,
    val offline: Boolean = false,
    /** Recovery intent from Google (e.g. re-consent); UI launches it once. */
    val pendingAuthIntent: Intent? = null
) {
    enum class Phase { SignedOut, Idle, Syncing, Error, NeedsAuth }

    val isSignedIn: Boolean get() = signedInEmail != null
}

enum class SyncOutcome { SUCCESS, NOT_SIGNED_IN, NEEDS_AUTH, NETWORK_ERROR, FAILED }

/**
 * Owns Drive backup/sync: download → merge → upload.
 *
 * Merge rules:
 * - Notes union by uuid; the copy with the newer [Note.syncTimestamp]
 *   (edit or deletion time) wins, so edits and deletions both propagate.
 * - Settings: the side with the newer `updatedAt` wins.
 * - Tombstones older than 90 days are purged and never re-imported.
 * - Local data is never wiped: first sign-in merges, it does not replace.
 *
 * Uploads are skipped when the merged content hash matches the last
 * synced hash. All failures land in [state]; the UI never blocks.
 */
class SyncManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val repository = NoteRepository(AppDatabase.get(appContext).noteDao())
    private val settingsStore = SettingsStore(appContext)
    private val auth = DriveAuthManager(appContext)
    private val drive = DriveClient()
    private val syncMutex = Mutex()

    private val _state = MutableStateFlow(SyncUiState())
    val state: StateFlow<SyncUiState> = _state.asStateFlow()

    init {
        refreshAccountState()
    }

    fun refreshAccountState() {
        val account = auth.lastSignedInAccount()
        _state.value = _state.value.copy(
            signedInEmail = account?.email,
            phase = when {
                account == null -> SyncUiState.Phase.SignedOut
                _state.value.phase == SyncUiState.Phase.Syncing -> SyncUiState.Phase.Syncing
                else -> SyncUiState.Phase.Idle
            }
        )
    }

    /** Loads the persisted last-sync time so the UI is right on cold start. */
    suspend fun loadPersistedState() {
        _state.value = _state.value.copy(lastSyncAt = settingsStore.lastSyncAt())
    }

    fun signInIntent(): Intent = auth.signInIntent()

    fun signOut() {
        auth.signOut {
            WorkManager.getInstance(appContext).cancelUniqueWork(SYNC_WORK_NAME)
            _state.value = SyncUiState()
        }
    }

    /** Called after the UI launches [SyncUiState.pendingAuthIntent]. */
    fun consumePendingAuthIntent() {
        _state.value = _state.value.copy(pendingAuthIntent = null)
    }

    fun reportSignInError(message: String?) {
        _state.value = _state.value.copy(
            phase = SyncUiState.Phase.Error,
            errorMessage = message,
            offline = false
        )
    }

    /**
     * Runs one full sync. [force] (Restore from Drive) always re-downloads
     * and re-uploads the merged snapshot instead of taking the hash shortcut.
     */
    suspend fun syncNow(force: Boolean = false): SyncOutcome = syncMutex.withLock {
        val account = auth.lastSignedInAccount()
        if (account == null) {
            _state.value = SyncUiState(phase = SyncUiState.Phase.SignedOut)
            return SyncOutcome.NOT_SIGNED_IN
        }
        _state.value = _state.value.copy(
            signedInEmail = account.email,
            phase = SyncUiState.Phase.Syncing,
            errorMessage = null,
            offline = false
        )
        try {
            val outcome = doSync(account, force)
            val lastSync = settingsStore.lastSyncAt()
            _state.value = _state.value.copy(
                phase = SyncUiState.Phase.Idle,
                lastSyncAt = lastSync,
                errorMessage = null,
                offline = false
            )
            outcome
        } catch (e: UserRecoverableAuthException) {
            _state.value = _state.value.copy(
                phase = SyncUiState.Phase.NeedsAuth,
                errorMessage = "Google needs your OK to finish syncing.",
                pendingAuthIntent = e.intent
            )
            SyncOutcome.NEEDS_AUTH
        } catch (e: IOException) {
            _state.value = _state.value.copy(
                phase = SyncUiState.Phase.Error,
                errorMessage = "Couldn't reach Google Drive. Your slips are safe on this phone and will sync when you're back online.",
                offline = true
            )
            SyncOutcome.NETWORK_ERROR
        } catch (e: GoogleAuthException) {
            _state.value = _state.value.copy(
                phase = SyncUiState.Phase.Error,
                errorMessage = "Google sign-in hit a problem. Try Sync now, or sign out and back in.",
                offline = false
            )
            SyncOutcome.FAILED
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                phase = SyncUiState.Phase.Error,
                errorMessage = "Sync didn't finish. Your slips are safe on this phone; try Sync now in a bit.",
                offline = false
            )
            SyncOutcome.FAILED
        }
    }

    private suspend fun doSync(
        account: GoogleSignInAccount,
        force: Boolean
    ): SyncOutcome {
        // 1) Find + download the remote backup (if any).
        var fileId = withToken(account) { drive.findBackupFileId(it) }
            ?: settingsStore.driveFileId()?.takeIf { cached ->
                // Trust the cached id only if the file still downloads.
                withToken(account) { drive.downloadBackup(it, cached) } != null
            }
        val remoteJson = fileId?.let { id -> withToken(account) { drive.downloadBackup(it, id) } }
        val remote = remoteJson?.let { BackupCodec.decode(it) }

        // 2) Merge notes: union by uuid, newer syncTimestamp wins.
        val now = System.currentTimeMillis()
        val tombstoneCutoff = now - TOMBSTONE_RETENTION_MS
        val localByUuid = repository.allForSync().associateBy { it.uuid }
        val remoteByUuid = remote?.notes?.associateBy { it.uuid } ?: emptyMap()
        val merged = mutableMapOf<String, Note>()
        for (uuid in localByUuid.keys + remoteByUuid.keys) {
            val local = localByUuid[uuid]
            val remoteNote = remoteByUuid[uuid]
            val winner = when {
                local == null -> remoteNote
                remoteNote == null -> local
                remoteNote.syncTimestamp > local.syncTimestamp -> remoteNote
                remoteNote.syncTimestamp < local.syncTimestamp -> local
                // Tie: a deletion wins over a live copy, else keep local.
                remoteNote.isDeleted && !local.isDeleted -> remoteNote
                else -> local
            } ?: continue
            // Never resurrect long-dead tombstones from another device.
            val deletedAt = winner.deletedAt
            if (local == null && deletedAt != null && deletedAt < tombstoneCutoff) continue
            merged[uuid] = winner
        }
        for (winner in merged.values) {
            val local = localByUuid[winner.uuid]
            if (local == null || !sameContent(local, winner)) {
                repository.upsertFromSync(winner)
            }
        }
        repository.purgeTombstones(tombstoneCutoff)
        val mergedNotes = merged.values.filter { note ->
            val deletedAt = note.deletedAt
            deletedAt == null || deletedAt >= tombstoneCutoff
        }

        // 3) Merge settings: newer updatedAt wins.
        val localSettings = settingsStore.currentSettings()
        val mergedSettings = if (remote != null && remote.settings.updatedAt > localSettings.updatedAt) {
            settingsStore.applyRemoteSettings(remote.settings)
            remote.settings
        } else {
            localSettings
        }

        // 4) Upload the merged snapshot unless nothing changed.
        val hash = BackupCodec.contentHash(mergedNotes, mergedSettings)
        val unchanged = !force && hash == settingsStore.lastSyncedHash() && fileId != null
        if (!unchanged) {
            val json = BackupCodec.encode(mergedNotes, mergedSettings, settingsStore.deviceId())
            fileId = if (fileId == null) {
                withToken(account) { drive.createBackup(it, json) }
            } else {
                val id = fileId
                withToken(account) { drive.updateBackup(it, id, json) }
                id
            }
        }
        settingsStore.recordSyncSuccess(hash, fileId, System.currentTimeMillis())
        return SyncOutcome.SUCCESS
    }

    private fun sameContent(a: Note, b: Note): Boolean =
        a.text == b.text && a.mood == b.mood && a.createdAt == b.createdAt &&
            a.updatedAt == b.updatedAt && a.deletedAt == b.deletedAt && a.year == b.year

    /** Runs [block] with a fresh token, retrying once after a 401. */
    private suspend fun <T> withToken(
        account: GoogleSignInAccount,
        block: suspend (String) -> T
    ): T {
        val token = auth.accessToken(account)
        return try {
            block(token)
        } catch (e: DriveUnauthorizedException) {
            auth.invalidateToken(token)
            block(auth.accessToken(account))
        }
    }

    companion object {
        private const val SYNC_WORK_NAME = "emptyjar_drive_sync"
        private const val TOMBSTONE_RETENTION_MS = 90L * 24 * 60 * 60 * 1000

        @Volatile
        private var instance: SyncManager? = null

        fun get(context: Context): SyncManager =
            instance ?: synchronized(this) {
                instance ?: SyncManager(context).also { instance = it }
            }

        /**
         * Debounced auto-sync: every local change replaces the pending
         * work, so a burst of edits becomes one upload ~30s after the
         * last change. No-op when signed out (the worker also checks).
         */
        fun scheduleAutoSync(context: Context) {
            val appContext = context.applicationContext
            if (DriveAuthManager(appContext).lastSignedInAccount() == null) return
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setInitialDelay(30, TimeUnit.SECONDS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(appContext).enqueueUniqueWork(
                SYNC_WORK_NAME, ExistingWorkPolicy.REPLACE, request
            )
        }
    }
}
