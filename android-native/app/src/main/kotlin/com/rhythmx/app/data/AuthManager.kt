package com.rhythmx.app.data

import android.app.Activity
import android.content.Context
import android.net.Uri
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import com.rhythmx.app.R
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AuthUserSnapshot(
  val uid: String,
  val email: String,
  val displayName: String,
  val photoUrl: String?,
)

/**
 * Manages Firebase Email/Password authentication, Google Credential Manager sign-in,
 * Bearer ID tokens for protected RhythmX endpoints, and account lifecycle actions.
 */
class AuthManager(private val context: Context) {
  private val auth: FirebaseAuth = FirebaseAuth.getInstance()
  private val credentialManager: CredentialManager by lazy { CredentialManager.create(context) }

  val currentUserFlow: Flow<AuthUserSnapshot?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      trySend(firebaseAuth.currentUser?.toSnapshot())
    }
    auth.addAuthStateListener(listener)
    trySend(auth.currentUser?.toSnapshot())
    awaitClose { auth.removeAuthStateListener(listener) }
  }

  fun currentSnapshot(): AuthUserSnapshot? = auth.currentUser?.toSnapshot()

  suspend fun getIdToken(forceRefresh: Boolean = false): String? {
    val user = auth.currentUser ?: return null
    return runCatching { user.getIdToken(forceRefresh).awaitResult().token }.getOrNull()
  }

  suspend fun signInWithEmail(email: String, password: String): AuthUserSnapshot {
    val result = auth.signInWithEmailAndPassword(email.trim(), password).awaitResult()
    return result.user?.toSnapshot() ?: error("Sign in failed to return a user.")
  }

  suspend fun signUpWithEmail(email: String, password: String, displayName: String): AuthUserSnapshot {
    val result = auth.createUserWithEmailAndPassword(email.trim(), password).awaitResult()
    val user = result.user ?: error("Account creation failed.")
    val cleanName = displayName.trim().ifBlank { email.substringBefore('@') }
    user.updateProfile(userProfileChangeRequest { this.displayName = cleanName }).awaitResult()
    user.reload().awaitResult()
    return (auth.currentUser ?: user).toSnapshot()
  }

  suspend fun sendPasswordReset(email: String) {
    auth.sendPasswordResetEmail(email.trim()).awaitResult()
  }

  /**
   * Launches Jetpack Credential Manager with cryptographic SHA-256 nonce replay protection
   * and signs into FirebaseAuth cleanly.
   */
  suspend fun signInWithGoogle(activity: Activity): AuthUserSnapshot {
    val clientId = activity.getString(R.string.server_client_id).trim()
    require(clientId.isNotBlank()) { "Google Sign-In server_client_id is not configured." }

    val rawBytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
    val rawNonce = rawBytes.joinToString("") { "%02x".format(it) }
    val hashedNonce = MessageDigest.getInstance("SHA-256")
      .digest(rawNonce.toByteArray(Charsets.UTF_8))
      .joinToString("") { "%02x".format(it) }

    val googleIdOption = GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(false)
      .setServerClientId(clientId)
      .setNonce(hashedNonce)
      .setAutoSelectEnabled(false)
      .build()

    val request = GetCredentialRequest.Builder()
      .addCredentialOption(googleIdOption)
      .build()

    val response = credentialManager.getCredential(activity, request)
    val credential = response.credential
    if (credential !is CustomCredential ||
      credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
      error("Unexpected Google credential response type.")
    }

    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
    val firebaseCred = OAuthProvider.newCredentialBuilder(GoogleAuthProvider.PROVIDER_ID)
      .setIdTokenWithRawNonce(googleCred.idToken, rawNonce)
      .build()
    val authResult = auth.signInWithCredential(firebaseCred).awaitResult()
    return authResult.user?.toSnapshot() ?: error("Firebase Google Sign-In returned null user.")
  }

  suspend fun updateProfile(displayName: String, photoUrl: String? = null): AuthUserSnapshot {
    val user = auth.currentUser ?: error("Not signed in.")
    val updates = userProfileChangeRequest {
      if (displayName.isNotBlank()) this.displayName = displayName.trim()
      if (!photoUrl.isNullOrBlank()) this.photoUri = Uri.parse(photoUrl.trim())
    }
    user.updateProfile(updates).awaitResult()
    user.reload().awaitResult()
    return (auth.currentUser ?: user).toSnapshot()
  }

  suspend fun signOut() {
    auth.signOut()
    runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
  }

  suspend fun deleteAccountFromBackendAndFirebase(api: RhythmXApi) {
    val user = auth.currentUser ?: error("Please sign in again before deleting.")
    val tokenResult = user.getIdToken(true).awaitResult()
    val authAgeMs = System.currentTimeMillis() - (tokenResult.authTimestamp * 1000L)
    if (tokenResult.authTimestamp > 0L && authAgeMs > 270_000L) {
      auth.signOut()
      error("Recent sign-in required for account security. Please sign back in and try again.")
    }
    val token = tokenResult.token ?: error("Please sign in again before deleting.")
    api.deleteAccount(token)
    runCatching { user.delete().awaitResult() }.onFailure {
      auth.signOut()
      throw it
    }
    runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
  }

  private fun FirebaseUser.toSnapshot(): AuthUserSnapshot = AuthUserSnapshot(
    uid = uid,
    email = email.orEmpty(),
    displayName = displayName?.takeIf { it.isNotBlank() }
      ?: email?.substringBefore('@')?.takeIf { it.isNotBlank() }
      ?: "RhythmX Listener",
    photoUrl = photoUrl?.toString(),
  )
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { result ->
    if (cont.isActive) cont.resume(result)
  }
  addOnFailureListener { exc ->
    if (cont.isActive) cont.resumeWithException(exc)
  }
  addOnCanceledListener {
    if (cont.isActive) cont.cancel()
  }
}
