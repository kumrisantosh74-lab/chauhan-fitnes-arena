package com.example.data.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Centralized single-instance Firebase configuration & network connectivity monitor
 * for CHAUHAN FITNESS ARENA.
 *
 * Ensures every screen and device connects once to the same Firebase project and
 * named Firestore database with persistent offline cache enabled.
 */
object FirebaseConfig {
    const val ARENA_ID = "chauhan_fitness_arena"
    const val BOOTSTRAPPED_OWNER_EMAIL = "kumrisantosh74@gmail.com"

    const val COL_USERS = "users"
    const val COL_ARENAS = "arenas"
    const val SUBCOL_PLANS = "plans"
    const val SUBCOL_STAFF = "staff_accounts"
    const val SUBCOL_MEMBERS = "members"
    const val SUBCOL_PAYMENTS = "payments"
    const val SUBCOL_ATTENDANCE = "attendance"
    const val SUBCOL_AUDIT_LOGS = "audit_logs"
    const val SUBCOL_COUNTERS = "counters"
    const val DOC_COUNTER_SEQ = "seq"

    @Volatile
    private var firestoreInstance: FirebaseFirestore? = null

    @Volatile
    private var connectivityMonitor: NetworkConnectivityMonitor? = null

    fun ensureInitialized(context: Context) {
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
    }

    fun getFirestore(context: Context): FirebaseFirestore {
        firestoreInstance?.let { return it }
        synchronized(this) {
            firestoreInstance?.let { return it }
            val appContext = context.applicationContext
            ensureInitialized(appContext)
            val databaseId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId).apply {
                firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(100L * 1024L * 1024L) // 100 MB persistent offline cache
                        }
                    )
                }
            }
            firestoreInstance = instance
            return instance
        }
    }

    fun getAuth(): FirebaseAuth = Firebase.auth

    fun getConnectivityMonitor(context: Context): NetworkConnectivityMonitor {
        connectivityMonitor?.let { return it }
        synchronized(this) {
            connectivityMonitor?.let { return it }
            return NetworkConnectivityMonitor(context.applicationContext).also {
                connectivityMonitor = it
            }
        }
    }
}

class NetworkConnectivityMonitor(context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (hasInternet) {
                _isOnline.value = true
            } else {
                _isOnline.value = checkCurrentConnectivity()
            }
        }
    }

    init {
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, callback)
        }
    }

    fun refreshNow(): Boolean {
        val online = checkCurrentConnectivity()
        _isOnline.value = online
        return online
    }

    private fun checkCurrentConnectivity(): Boolean {
        val cm = connectivityManager ?: return true
        return runCatching {
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }.getOrDefault(false)
    }
}
