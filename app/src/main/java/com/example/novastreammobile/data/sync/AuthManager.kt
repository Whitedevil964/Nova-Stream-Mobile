@file:Suppress("DEPRECATION")

package com.example.novastreammobile.data.sync

import android.accounts.Account
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AuthUserState(
    val isSignedIn: Boolean = false,
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val hasDriveScope: Boolean = false
)

class DriveConsentRequiredException(
    val recoveryIntent: Intent?,
    message: String = "Google Drive permission is required for cloud backup"
) : Exception(message)

/**
 * Manages Firebase Authentication + Google Sign-In identity and OAuth2 tokens
 * for app-private Google Drive backups (`drive.appdata`).
 */
object AuthManager {
    private const val TAG = "AuthManager"
    const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val FALLBACK_WEB_CLIENT_ID =
        "785709469944-nsubcl1fbkn32eii1u7ttbenrnlgkbrc.apps.googleusercontent.com"

    private val _userState = MutableStateFlow(AuthUserState())
    val userState: StateFlow<AuthUserState> = _userState.asStateFlow()

    fun init(context: Context) {
        refreshState(context.applicationContext)
    }

    fun refreshState(context: Context): AuthUserState {
        val appCtx = context.applicationContext
        val firebaseUser = try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
        val googleAcc = try {
            GoogleSignIn.getLastSignedInAccount(appCtx)
        } catch (_: Exception) {
            null
        }
        val hasDrive = try {
            googleAcc != null && GoogleSignIn.hasPermissions(googleAcc, Scope(DRIVE_APPDATA_SCOPE))
        } catch (_: Exception) {
            false
        }

        val state = if (firebaseUser != null) {
            AuthUserState(
                isSignedIn = true,
                uid = firebaseUser.uid,
                displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: googleAcc?.displayName?.takeIf { it.isNotBlank() }
                    ?: firebaseUser.email?.substringBefore("@")
                    ?: "Otaku Watcher",
                email = firebaseUser.email ?: googleAcc?.email.orEmpty(),
                photoUrl = firebaseUser.photoUrl?.toString() ?: googleAcc?.photoUrl?.toString(),
                hasDriveScope = hasDrive
            )
        } else {
            AuthUserState()
        }
        _userState.value = state
        return state
    }

    private fun resolveWebClientId(context: Context): String {
        return try {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId != 0) context.getString(resId).ifBlank { FALLBACK_WEB_CLIENT_ID } else FALLBACK_WEB_CLIENT_ID
        } catch (_: Exception) {
            FALLBACK_WEB_CLIENT_ID
        }
    }

    private fun buildClient(context: Context, requestDriveScope: Boolean = true): GoogleSignInClient {
        val builder = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(resolveWebClientId(context))
            .requestEmail()
            .requestProfile()
        if (requestDriveScope) {
            builder.requestScopes(Scope(DRIVE_APPDATA_SCOPE))
        }
        return GoogleSignIn.getClient(context, builder.build())
    }

    fun buildSignInIntent(context: Context, requestDriveScope: Boolean = true): Intent {
        return buildClient(context, requestDriveScope).signInIntent
    }

    suspend fun handleSignInResult(context: Context, data: Intent?): Result<AuthUserState> = withContext(Dispatchers.IO) {
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
                ?: return@withContext Result.failure(Exception("Google Sign-In did not return an ID token"))

            val credential = GoogleAuthProvider.getCredential(idToken, null)
            FirebaseAuth.getInstance().signInWithCredential(credential).awaitResult()

            val updated = refreshState(context)
            RealtimeCloudSyncManager.startListening(context.applicationContext)
            Result.success(updated)
        } catch (e: ApiException) {
            Log.w(TAG, "Google Sign-In ApiException status=${e.statusCode}: ${e.message}")
            val hint = when (e.statusCode) {
                12501 -> "Sign-In cancelled"
                10 -> "Developer configuration mismatch (check SHA-1 / OAuth client)"
                7 -> "Network error while signing in"
                else -> "Google Sign-In failed (code ${e.statusCode})"
            }
            Result.failure(Exception(hint, e))
        } catch (e: Exception) {
            Log.e(TAG, "Sign-In failed", e)
            Result.failure(Exception(e.message ?: "Sign-In failed", e))
        }
    }

    suspend fun getDriveAccessToken(context: Context): Result<String> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val state = refreshState(appCtx)
            if (!state.isSignedIn) {
                return@withContext Result.failure(Exception("Sign in with Google first"))
            }

            val googleAcc = GoogleSignIn.getLastSignedInAccount(appCtx)
            val targetAccount: Account = googleAcc?.account
                ?: state.email.takeIf { it.isNotBlank() }?.let { Account(it, "com.google") }
                ?: return@withContext Result.failure(Exception("Google account not found; please sign in again"))

            val token = GoogleAuthUtil.getToken(appCtx, targetAccount, "oauth2:$DRIVE_APPDATA_SCOPE")
            Result.success(token)
        } catch (e: UserRecoverableAuthException) {
            Log.w(TAG, "Drive permission consent required: ${e.message}")
            Result.failure(DriveConsentRequiredException(e.intent))
        } catch (e: Exception) {
            Log.e(TAG, "Failed obtaining Drive access token", e)
            Result.failure(Exception(e.message ?: "Could not access Google Drive token", e))
        }
    }

    suspend fun invalidateToken(context: Context, token: String) = withContext(Dispatchers.IO) {
        try {
            GoogleAuthUtil.clearToken(context.applicationContext, token)
        } catch (_: Exception) {}
    }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        RealtimeCloudSyncManager.stopListening()
        try {
            FirebaseAuth.getInstance().signOut()
        } catch (_: Exception) {}
        try {
            buildClient(context.applicationContext, requestDriveScope = true).signOut().awaitResult()
        } catch (_: Exception) {}
        refreshState(context.applicationContext)
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { res ->
            if (cont.isActive) cont.resume(res)
        }
        addOnFailureListener { err ->
            if (cont.isActive) cont.resumeWithException(err)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}
