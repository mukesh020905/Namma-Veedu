package com.nambaveedu.app.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.nambaveedu.app.data.remote.NambaApiClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

enum class SyncStatus(val label: String) {
    ONLINE("Online • Synced"),
    OFFLINE("Offline • Cached"),
    PENDING_SYNC("Syncing changes..."),
    DEMO_ONLY("Demo Mode • Add google-services.json")
}

@Singleton
class FirebasePhase2Repository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val apiClient = NambaApiClient()

    fun isFirebaseConfigured(): Boolean {
        return runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }

    fun hasSignedInUser(): Boolean {
        return isFirebaseConfigured() && runCatching { auth().currentUser != null }.getOrDefault(false)
    }

    fun currentUid(): String? = if (isFirebaseConfigured()) auth().currentUser?.uid else null

    fun currentEmail(): String? = if (isFirebaseConfigured()) auth().currentUser?.email else null

    suspend fun getFreshIdToken(): Result<String> {
        if (!isFirebaseConfigured()) return Result.failure(IllegalStateException("Firebase not initialized"))
        val user = auth().currentUser ?: return Result.failure(IllegalStateException("No signed-in user"))
        return suspendCancellableCoroutine { cont ->
            user.getIdToken(false)
                .addOnSuccessListener { res ->
                    val tok = res.token
                    if (tok.isNullOrBlank()) cont.resume(Result.failure(IllegalStateException("Empty ID token")))
                    else cont.resume(Result.success(tok))
                }
                .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
        }
    }

    val api: NambaApiClient get() = apiClient

    fun getCurrentSyncStatus(): SyncStatus {
        return if (isFirebaseConfigured()) SyncStatus.ONLINE else SyncStatus.DEMO_ONLY
    }

    fun auth(): FirebaseAuth = FirebaseAuth.getInstance()

    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    fun messaging(): FirebaseMessaging = FirebaseMessaging.getInstance()

    suspend fun signInAndSyncBackend(email: String, password: String): Result<String> {
        if (!isFirebaseConfigured()) {
            return Result.failure(IllegalStateException("Firebase is not initialized."))
        }
        val signInRes = suspendCancellableCoroutine { cont ->
            auth().signInWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user == null) {
                        cont.resume(Result.failure(IllegalStateException("Firebase user missing.")))
                        return@addOnSuccessListener
                    }
                    user.getIdToken(true)
                        .addOnSuccessListener { tok ->
                            val idToken = tok.token
                            if (idToken.isNullOrBlank()) {
                                cont.resume(Result.failure(IllegalStateException("Empty Firebase ID token.")))
                            } else {
                                cont.resume(Result.success(idToken))
                            }
                        }
                        .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
                }
                .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
        }
        val idToken = signInRes.getOrElse { return Result.failure(it) }
        val syncRes = apiClient.postJson("/api/v1/auth/session", idToken, JSONObject())
        return syncRes.fold(
            onSuccess = { Result.success(idToken) },
            onFailure = { err -> Result.failure(IllegalStateException("Firebase OK, Backend sync failed: ${err.message}")) }
        )
    }

    suspend fun registerAndSyncBackend(
        email: String,
        password: String,
        fullName: String = "",
        phone: String = ""
    ): Result<String> {
        if (!isFirebaseConfigured()) {
            return Result.failure(IllegalStateException("Firebase is not initialized."))
        }
        val regRes = suspendCancellableCoroutine { cont ->
            auth().createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user == null) {
                        cont.resume(Result.failure(IllegalStateException("Firebase user missing.")))
                        return@addOnSuccessListener
                    }
                    user.getIdToken(true)
                        .addOnSuccessListener { tok ->
                            val idToken = tok.token
                            if (idToken.isNullOrBlank()) {
                                cont.resume(Result.failure(IllegalStateException("Empty Firebase ID token.")))
                            } else {
                                cont.resume(Result.success(idToken))
                            }
                        }
                        .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
                }
                .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
        }
        val idToken = regRes.getOrElse { return Result.failure(it) }
        val syncRes = apiClient.postJson("/api/v1/auth/session", idToken, JSONObject())
        if (syncRes.isFailure) {
            return Result.failure(IllegalStateException("Firebase OK, Backend sync failed: ${syncRes.exceptionOrNull()?.message}"))
        }
        if (fullName.isNotBlank() || phone.isNotBlank()) {
            val profileBody = JSONObject().apply {
                if (fullName.isNotBlank()) put("display_name", fullName.trim())
                if (phone.isNotBlank()) put("phone", phone.trim())
            }
            apiClient.requestJson("PATCH", "/api/v1/users/me", idToken, bodyJson = profileBody)
        }
        return Result.success(idToken)
    }

    suspend fun signInWithGoogleIdToken(googleIdToken: String): Result<String> {
        if (!isFirebaseConfigured()) {
            return Result.failure(IllegalStateException("Firebase is not initialized."))
        }
        val credential = GoogleAuthProvider.getCredential(googleIdToken, null)
        val signInRes = suspendCancellableCoroutine { cont ->
            auth().signInWithCredential(credential)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user == null) {
                        cont.resume(Result.failure(IllegalStateException("Firebase user missing.")))
                        return@addOnSuccessListener
                    }
                    user.getIdToken(true)
                        .addOnSuccessListener { tok ->
                            val idToken = tok.token
                            if (idToken.isNullOrBlank()) {
                                cont.resume(Result.failure(IllegalStateException("Empty Firebase ID token.")))
                            } else {
                                cont.resume(Result.success(idToken))
                            }
                        }
                        .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
                }
                .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
        }
        val idToken = signInRes.getOrElse { return Result.failure(it) }
        val syncRes = apiClient.postJson("/api/v1/auth/session", idToken, JSONObject())
        return syncRes.fold(
            onSuccess = { Result.success(idToken) },
            onFailure = { err -> Result.failure(IllegalStateException("Google Sign-In OK, Backend sync failed: ${err.message}")) }
        )
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        if (!isFirebaseConfigured()) {
            return Result.failure(IllegalStateException("Firebase is not initialized."))
        }
        return suspendCancellableCoroutine { cont ->
            auth().sendPasswordResetEmail(email)
                .addOnSuccessListener { cont.resume(Result.success(Unit)) }
                .addOnFailureListener { e -> cont.resume(Result.failure(e)) }
        }
    }

    fun signOut() {
        if (isFirebaseConfigured()) {
            auth().signOut()
        }
    }
}
