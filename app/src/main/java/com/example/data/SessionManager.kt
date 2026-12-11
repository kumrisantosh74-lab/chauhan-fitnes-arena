package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.arenaDataStore by preferencesDataStore(name = "arena_session")

data class UserSession(
    val role: UserRole,
    val displayName: String,
    val accountId: String, // "OWNER", "MANAGER", or "CFA001"
    val memberId: String? = null
)

class SessionManager(private val context: Context) {
    private object Keys {
        val ROLE = stringPreferencesKey("session_role")
        val DISPLAY_NAME = stringPreferencesKey("session_display_name")
        val ACCOUNT_ID = stringPreferencesKey("session_account_id")
        val MEMBER_ID = stringPreferencesKey("session_member_id")
    }

    val sessionFlow: Flow<UserSession?> = context.arenaDataStore.data.map { prefs ->
        val roleName = prefs[Keys.ROLE] ?: return@map null
        val role = UserRole.entries.firstOrNull { it.name == roleName } ?: return@map null
        val displayName = prefs[Keys.DISPLAY_NAME] ?: role.label
        val accountId = prefs[Keys.ACCOUNT_ID] ?: return@map null
        val memberId = prefs[Keys.MEMBER_ID]?.takeIf { it.isNotBlank() }
        UserSession(
            role = role,
            displayName = displayName,
            accountId = accountId,
            memberId = memberId
        )
    }

    suspend fun saveSession(session: UserSession) {
        context.arenaDataStore.edit { prefs ->
            prefs[Keys.ROLE] = session.role.name
            prefs[Keys.DISPLAY_NAME] = session.displayName
            prefs[Keys.ACCOUNT_ID] = session.accountId
            if (session.memberId != null) {
                prefs[Keys.MEMBER_ID] = session.memberId
            } else {
                prefs.remove(Keys.MEMBER_ID)
            }
        }
    }

    suspend fun clearSession() {
        context.arenaDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
