package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun getDefaultWebClientId(context: Context): String? = try {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
} catch (_: Exception) {
    null
}

fun getFirestoreDatabaseId(context: Context): String? = try {
    val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
    if (resId != 0) context.getString(resId).takeIf { it.isNotBlank() } else null
} catch (_: Exception) {
    null
}

fun isFirebaseConfigured(context: Context): Boolean =
    getDefaultWebClientId(context) != null && getFirestoreDatabaseId(context) != null

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    val auth = try {
        Firebase.auth
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    auth.currentUser?.let {
        onAuthSuccess(it)
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = getDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                val user = result.user
                if (user != null) onAuthSuccess(user) else onUnauthenticated()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("स्क्रीन संदर्भ नहीं मिला। कृपया दोबारा प्रयास करें।")
        return
    }
    val clientId = getDefaultWebClientId(context) ?: run {
        onAuthError("Google साइन इन कॉन्फ़िगरेशन नहीं मिला। आप मेहमान मोड में सीख सकते हैं।")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val user = result.user
                if (user != null) onAuthSuccess(user)
                else onAuthError("Google साइन इन पूरा नहीं हो सका।")
            } else {
                onAuthError("अमान्य साइन इन विवरण।")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "साइन इन नहीं हो सका।")
        }
    }
}

suspend fun signOutCleanly(credentialManager: CredentialManager) {
    withContext(NonCancellable) {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w("Auth", "Failed to clear credential state: ${e.message}")
        } finally {
            try {
                Firebase.auth.signOut()
            } catch (_: Exception) {
            }
        }
    }
}

sealed interface ReauthResult {
    data object Success : ReauthResult
    data object Cancelled : ReauthResult
    data class Error(val message: String) : ReauthResult
}

suspend fun reauthenticateWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    user: FirebaseUser,
): ReauthResult {
    val activity = context.findActivity()
        ?: return ReauthResult.Error("स्क्रीन संदर्भ नहीं मिला। कृपया दोबारा प्रयास करें।")
    val clientId = getDefaultWebClientId(context)
        ?: return ReauthResult.Error("Google साइन इन कॉन्फ़िगरेशन नहीं मिला।")
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    return try {
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
            ReauthResult.Success
        } else {
            ReauthResult.Error("अमान्य साइन इन विवरण।")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Google re-authentication cancelled: ${e.message}", e)
        ReauthResult.Cancelled
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("Auth", "Google re-authentication failed", e)
        ReauthResult.Error(e.localizedMessage ?: "दोबारा साइन इन नहीं हो सका।")
    }
}

suspend fun deleteAuthAccountSafely(): Result<Unit> =
    withContext(NonCancellable) {
        try {
            val user = Firebase.auth.currentUser
            if (user != null) {
                user.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Account delete failed: ${e.message}")
            Result.failure(e)
        }
    }

