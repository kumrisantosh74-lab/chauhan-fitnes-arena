package com.example

import android.app.Application
import com.example.data.GymRepository
import com.example.data.SessionManager
import com.example.data.cloud.CloudSyncManager
import com.example.data.cloud.FirebaseConfig
import com.example.data.local.ArenaDatabase
import com.google.firebase.firestore.FirebaseFirestore

class ChauhanFitnessApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseConfig.ensureInitialized(this)
    }

    val database: ArenaDatabase by lazy { ArenaDatabase.getInstance(this) }
    val firestore: FirebaseFirestore by lazy { FirebaseConfig.getFirestore(this) }
    val cloudSyncManager: CloudSyncManager by lazy {
        CloudSyncManager(this, database)
    }
    val repository: GymRepository by lazy {
        GymRepository(database, cloudSyncManager)
    }
    val sessionManager: SessionManager by lazy { SessionManager(this) }
}
