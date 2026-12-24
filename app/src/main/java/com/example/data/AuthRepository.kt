package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    val currentUser: FirebaseUser? get() = auth.currentUser

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun attemptAutoSignIn(context: Context): Result<FirebaseUser?> {
        auth.currentUser?.let {
            ensureUserProfileExists(it)
            return Result.success(it)
        }
        val activity = context.findActivity() ?: return Result.success(null)
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: return Result.success(null)
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        return try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                authResult.user?.let { ensureUserProfileExists(it) }
                Result.success(authResult.user)
            } else {
                Result.success(null)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(null)
        }
    }

    suspend fun signInWithGoogle(context: Context): Result<FirebaseUser?> {
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to launch Google Sign-In without an Activity context."))
        val clientId = runCatching { context.getString(R.string.default_web_client_id) }
            .getOrNull()?.takeIf { it.isNotBlank() }
            ?: return Result.failure(
                IllegalStateException("Google Sign-In configuration missing: add google-services.json (with SHA-1 registered) to enable sign-in.")
            )
        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        return try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                val user = authResult.user
                if (user != null) {
                    ensureUserProfileExists(user)
                }
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type received."))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(context: Context) {
        val uid = auth.currentUser?.uid
        withContext(NonCancellable) {
            if (!uid.isNullOrBlank()) {
                runCatching {
                    db.collection("public_profiles").document(uid)
                        .update(
                            mapOf(
                                "online" to false,
                                "lastSeenAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                }
            }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    suspend fun switchGoogleAccount(context: Context): Result<FirebaseUser?> {
        signOut(context)
        return signInWithGoogle(context)
    }

    suspend fun deleteCurrentAccount(context: Context): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val publicDoc = db.collection("public_profiles").document(uid).get().await()
            val username = publicDoc.getString("username").orEmpty()
            withContext(NonCancellable) {
                if (username.isNotBlank()) {
                    runCatching { db.collection("usernames").document(username).delete().await() }
                }
                runCatching { db.collection("public_profiles").document(uid).delete().await() }
                runCatching { db.collection("users").document(uid).delete().await() }
                try {
                    CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
                } catch (_: Exception) {
                }
                user.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfileExists(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userPath = "users/$uid"
        val publicPath = "public_profiles/$uid"
        return try {
            val existingPublic = db.collection("public_profiles").document(uid).get().await()
            if (existingPublic.exists()) {
                db.collection("public_profiles").document(uid).update(
                    mapOf(
                        "online" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                return Result.success(Unit)
            }

            val baseDisplayName = user.displayName?.trim().takeUnless { it.isNullOrBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Nexora User"
            val sanitizedName = baseDisplayName.take(80)
            val baseHandle = sanitizedName.lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(14)
                .ifBlank { "nexora" }
            val uniqueSuffix = uid.takeLast(5).lowercase().replace(Regex("[^a-z0-9]"), "x")
            val username = "${baseHandle}_$uniqueSuffix".take(24)
            val photoUrl = user.photoUrl?.toString().orEmpty().take(1000)
            val email = user.email.orEmpty().take(160)

            val privatePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to sanitizedName,
                "username" to username,
                "about" to "Available on Nexora Call",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).apply {
                if (email.isNotBlank()) put("email", email)
                if (photoUrl.isNotBlank()) put("photoUrl", photoUrl)
            }

            val publicPayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to sanitizedName,
                "username" to username,
                "about" to "Available on Nexora Call",
                "online" to true,
                "lastSeenVisibility" to "everyone",
                "onlineVisibility" to true,
                "photoVisibility" to "everyone",
                "aboutVisibility" to "everyone",
                "readReceiptsEnabled" to true,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).apply {
                if (photoUrl.isNotBlank()) put("photoUrl", photoUrl)
            }

            val usernameClaim = mapOf(
                "userId" to uid,
                "username" to username,
                "createdAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(db.collection("users").document(uid), privatePayload)
            batch.set(db.collection("public_profiles").document(uid), publicPayload)
            batch.set(db.collection("usernames").document(username), usernameClaim)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | $publicPath")
            Result.failure(e)
        }
    }

    private companion object {
        const val TAG = "Auth"
    }
}
