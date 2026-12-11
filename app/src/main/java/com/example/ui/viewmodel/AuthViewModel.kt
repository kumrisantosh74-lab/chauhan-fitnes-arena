package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GymRepository
import com.example.data.OtpChallengeResult
import com.example.data.SessionManager
import com.example.data.UserSession
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.StaffAccountEntity
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class Authenticated(val session: UserSession) : AuthSessionState
}

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val otpChallenge: OtpChallengeResult? = null
)

class AuthViewModel(
    private val repository: GymRepository,
    private val sessionManager: SessionManager
) : ViewModel() {

    val sessionState: StateFlow<AuthSessionState> = sessionManager.sessionFlow
        .map { session ->
            if (session == null) AuthSessionState.Unauthenticated
            else AuthSessionState.Authenticated(session)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AuthSessionState.Loading
        )

    val syncStatus: StateFlow<CloudSyncStatus> = repository.observeSyncStatus()

    fun retryCloudSync() {
        repository.retryCloudSync()
    }

    val activePlans: StateFlow<List<MembershipPlanEntity>> = repository.observeActivePlans()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val staffAccounts: StateFlow<List<StaffAccountEntity>> = repository.observeStaffAccounts()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    fun observeLinkedMember(uid: String?, email: String?): Flow<MemberEntity?> {
        val cleanUid = uid.orEmpty()
        val cleanEmail = email?.trim()?.lowercase().orEmpty()
        return repository.observeAllMembers().map { list ->
            list.firstOrNull { m ->
                (cleanUid.isNotBlank() && m.memberUid == cleanUid) ||
                    (cleanEmail.isNotBlank() && m.memberEmail.equals(cleanEmail, ignoreCase = true))
            }
        }
    }

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    fun clearOtpChallenge() {
        _uiState.update { it.copy(otpChallenge = null) }
    }

    fun loginStaff(role: UserRole, username: String, pin: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusBanner = null) }
            val result = repository.loginStaff(role, username, pin)
            result.fold(
                onSuccess = { session ->
                    sessionManager.saveSession(session)
                    repository.recordCloudRole(session.role)
                    _uiState.update { it.copy(isLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Sign-in failed") }
                }
            )
        }
    }

    fun loginMemberWithId(memberId: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusBanner = null) }
            val result = repository.loginMemberWithId(memberId, password)
            result.fold(
                onSuccess = { session ->
                    sessionManager.saveSession(session)
                    repository.recordCloudRole(session.role)
                    _uiState.update { it.copy(isLoading = false) }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Sign-in failed") }
                }
            )
        }
    }

    fun signInWithLinkedMember(member: MemberEntity) {
        viewModelScope.launch {
            val session = UserSession(
                role = UserRole.MEMBER,
                displayName = member.fullName,
                accountId = member.memberId,
                memberId = member.memberId
            )
            sessionManager.saveSession(session)
            repository.recordCloudRole(UserRole.MEMBER)
        }
    }

    fun requestOtp(mobile: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, statusBanner = null) }
            val result = repository.requestMemberOtp(mobile)
            result.fold(
                onSuccess = { challenge ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            otpChallenge = challenge,
                            statusBanner = "OTP sent to +91 ${challenge.normalizedPhone} for ${challenge.memberName}"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Failed to send OTP") }
                }
            )
        }
    }

    fun verifyOtp(mobile: String, otp: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.verifyMemberOtp(mobile, otp)
            result.fold(
                onSuccess = { session ->
                    sessionManager.saveSession(session)
                    repository.recordCloudRole(session.role)
                    _uiState.update { it.copy(isLoading = false, otpChallenge = null) }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.message ?: "Invalid OTP") }
                }
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            sessionManager.clearSession()
            _uiState.value = AuthUiState()
        }
    }

    class Factory(
        private val repository: GymRepository,
        private val sessionManager: SessionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(repository, sessionManager) as T
        }
    }
}
