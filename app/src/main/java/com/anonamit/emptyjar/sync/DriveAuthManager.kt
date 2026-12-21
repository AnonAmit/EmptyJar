package com.anonamit.emptyjar.sync

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Google Sign-In + access-token handling for Drive backup.
 *
 * Least privilege: only the `drive.appdata` scope, so EmptyJar can see
 * nothing in the user's Drive except its own hidden app folder.
 */
class DriveAuthManager(private val context: Context) {

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        private const val TOKEN_SCOPE = "oauth2:$DRIVE_APPDATA_SCOPE"
    }

    private val signInClient: GoogleSignInClient by lazy {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DRIVE_APPDATA_SCOPE))
            .build()
        GoogleSignIn.getClient(context, options)
    }

    fun lastSignedInAccount(): GoogleSignInAccount? =
        GoogleSignIn.getLastSignedInAccount(context)

    fun signInIntent(): Intent = signInClient.signInIntent

    fun signOut(onDone: () -> Unit) {
        signInClient.signOut().addOnCompleteListener { onDone() }
    }

    /**
     * Fetches a Drive access token for [account]. Blocks on network, so it
     * runs on IO. Throws [com.google.android.gms.auth.UserRecoverableAuthException]
     * when the user must approve something (its intent should be launched),
     * [com.google.android.gms.auth.GoogleAuthException] for other auth
     * failures, and [java.io.IOException] when offline.
     */
    suspend fun accessToken(account: GoogleSignInAccount): String =
        withContext(Dispatchers.IO) {
            val androidAccount = account.account
                ?: throw IllegalStateException("Signed-in account has no Android account")
            GoogleAuthUtil.getToken(context, androidAccount, TOKEN_SCOPE)
        }

    suspend fun invalidateToken(token: String) {
        withContext(Dispatchers.IO) {
            GoogleAuthUtil.invalidateToken(context, token)
        }
    }
}
