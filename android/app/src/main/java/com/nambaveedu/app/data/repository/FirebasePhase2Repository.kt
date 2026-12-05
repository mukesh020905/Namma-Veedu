package com.nambaveedu.app.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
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
        return File(context.filesDir, "firebase_configured").exists()
    }

    fun getCurrentSyncStatus(): SyncStatus {
        return if (isFirebaseConfigured()) SyncStatus.ONLINE else SyncStatus.DEMO_ONLY
    }
}
