package com.nambaveedu.app.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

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
    fun isFirebaseConfigured(): Boolean {
        return FirebaseApp.getApps(context).isNotEmpty()
    }

    fun getCurrentSyncStatus(): SyncStatus {
        return if (isFirebaseConfigured()) SyncStatus.ONLINE else SyncStatus.DEMO_ONLY
    }

    fun auth(): FirebaseAuth = FirebaseAuth.getInstance()

    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    fun messaging(): FirebaseMessaging = FirebaseMessaging.getInstance()
}
