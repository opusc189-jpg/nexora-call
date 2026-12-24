package com.example

import android.content.Context
import com.example.data.AuthRepository
import com.example.data.NexoraRepository
import com.example.data.SettingsDataStore
import com.example.data.local.NexoraDatabase
import com.example.notifications.CallNotificationManager
import com.example.webrtc.WebRtcCallManager
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseId = appContext.getString(R.string.firestore_database_id)
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)
    val roomDb: NexoraDatabase = NexoraDatabase.getInstance(appContext)
    val settingsStore: SettingsDataStore = SettingsDataStore(appContext)
    val authRepository: AuthRepository = AuthRepository(firestore)
    val repository: NexoraRepository = NexoraRepository(firestore, roomDb.cacheDao())
    val notificationManager: CallNotificationManager = CallNotificationManager(appContext)
    val webRtcCallManager: WebRtcCallManager = WebRtcCallManager(appContext, repository)
}
