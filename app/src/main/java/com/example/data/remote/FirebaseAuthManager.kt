package com.example.data.remote

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

data class AuthUserProfile(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?
)

data class GoogleAuthUiState(
    val isSignedIn: Boolean = false,
    val isSigningIn: Boolean = false,
    val isSyncing: Boolean = false,
    val isDeletingCloudData: Boolean = false,
    val user: AuthUserProfile? = null,
    val cloudRecapCount: Int = 0,
    val lastSyncedAtMs: Long? = null,
    val errorMessage: String? = null
)

sealed interface GoogleSignInOutcome {
    data class Success(val user: AuthUserProfile) : GoogleSignInOutcome
    data class Cancelled(val diagnosticMessage: String) : GoogleSignInOutcome
    data class Failure(val message: String) : GoogleSignInOutcome
}

sealed interface AccountDeletionOutcome {
    data object AccountDeleted : AccountDeletionOutcome
    data object SignedOutAfterCloudWipe : AccountDeletionOutcome
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseUser.toAuthUserProfile(): AuthUserProfile = AuthUserProfile(
    uid = uid,
    displayName = displayName?.takeIf { it.isNotBlank() },
    email = email?.takeIf { it.isNotBlank() },
    photoUrl = photoUrl?.toString()?.takeIf { it.isNotBlank() }
)

class FirebaseAuthManager {

    private val auth: FirebaseAuth
        get() = Firebase.auth

    fun currentUserProfile(): AuthUserProfile? = auth.currentUser?.toAuthUserProfile()

    fun observeAuthUser(): Flow<AuthUserProfile?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toAuthUserProfile())
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser?.toAuthUserProfile())
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    @SuppressLint("DiscouragedApi")
    private fun resolveDefaultWebClientId(context: Context): String? {
        // Look up dynamically so clean CI builds without google-services.json still compile;
        // res/raw/keep.xml retains @string/default_web_client_id during R8 resource shrinking.
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching {
            context.getString(resId).trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    suspend fun attemptAutoSignIn(context: Context): AuthUserProfile? {
        auth.currentUser?.let { return it.toAuthUserProfile() }
        val activity = context.findActivity() ?: return null
        val serverClientId = resolveDefaultWebClientId(activity) ?: return null
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleToken.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                authResult.user?.toAuthUserProfile()
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (e: Exception) {
            Log.w(TAG, "Silent Google auto sign-in skipped", e)
            null
        }
    }

    suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
        val activity = context.findActivity()
            ?: return GoogleSignInOutcome.Failure("Unable to locate foreground Activity for Google Sign-In.")
        val serverClientId = resolveDefaultWebClientId(activity)
            ?: return GoogleSignInOutcome.Failure(
                "Google Sign-In is not configured in this build (missing google-services.json)."
            )
        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleToken = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleToken.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val profile = authResult.user?.toAuthUserProfile()
                if (profile != null) {
                    GoogleSignInOutcome.Success(profile)
                } else {
                    GoogleSignInOutcome.Failure("Firebase sign-in returned no user.")
                }
            } else {
                GoogleSignInOutcome.Failure("Unsupported credential type returned.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user or config", e)
            GoogleSignInOutcome.Cancelled("Sign-in was cancelled. Please select a Google account to continue.")
        } catch (e: Exception) {
            Log.e(TAG, "Google sign-in failed", e)
            GoogleSignInOutcome.Failure(e.localizedMessage ?: "Google Sign-In failed.")
        }
    }

    suspend fun signOut(
        context: Context,
        onBeforeFirebaseSignOut: suspend () -> Unit = {}
    ) {
        withContext(NonCancellable) {
            runCatching { onBeforeFirebaseSignOut() }
            runCatching {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            }
            auth.signOut()
        }
    }

    suspend fun deleteCurrentUserAndClearSession(
        context: Context,
        onBeforeFirebaseSignOut: suspend () -> Unit = {}
    ): AccountDeletionOutcome = withContext(NonCancellable) {
        runCatching { onBeforeFirebaseSignOut() }
        var deletedCompletely = false
        val user = auth.currentUser
        if (user != null) {
            try {
                user.delete().await()
                deletedCompletely = true
            } catch (e: FirebaseAuthRecentLoginRequiredException) {
                Log.w(TAG, "Firebase account delete requires recent sign-in; signing out cleanly after cloud wipe", e)
            } catch (e: Exception) {
                Log.w(TAG, "Firebase account delete fell back to session sign-out after cloud wipe", e)
            }
        }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
        auth.signOut()
        if (deletedCompletely) {
            AccountDeletionOutcome.AccountDeleted
        } else {
            AccountDeletionOutcome.SignedOutAfterCloudWipe
        }
    }
}
