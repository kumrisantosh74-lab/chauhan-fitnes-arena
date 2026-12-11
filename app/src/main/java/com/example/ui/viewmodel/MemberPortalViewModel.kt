package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GymRepository
import com.example.data.UserSession
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.AttendanceEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.PaymentEntity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MemberUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : MemberUiEvent
}

class MemberPortalViewModel(
    private val repository: GymRepository,
    val session: UserSession,
    private val memberId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<MemberUiEvent>()
    val events = _events.asSharedFlow()

    val syncStatus: StateFlow<CloudSyncStatus> = repository.observeSyncStatus()

    fun retryCloudSync() {
        repository.retryCloudSync()
    }

    val member: StateFlow<MemberEntity?> = repository.observeMember(memberId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val payments: StateFlow<List<PaymentEntity>> = repository.observeMemberPayments(memberId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val attendance: StateFlow<List<AttendanceEntity>> = repository.observeMemberAttendance(memberId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activePlans: StateFlow<List<MembershipPlanEntity>> = repository.observeActivePlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun updateSelfProfile(fullName: String, contactNumber: String, photoPath: String?) {
        viewModelScope.launch {
            repository.updateMemberSelfProfile(
                session = session,
                memberId = memberId,
                newFullName = fullName,
                newContactNumber = contactNumber,
                newPhotoPath = photoPath
            ).fold(
                onSuccess = { _events.emit(MemberUiEvent.ShowMessage("Profile updated")) },
                onFailure = { e -> _events.emit(MemberUiEvent.ShowMessage(e.message ?: "Update failed", isError = true)) }
            )
        }
    }

    class Factory(
        private val repository: GymRepository,
        private val session: UserSession,
        private val memberId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MemberPortalViewModel(repository, session, memberId) as T
        }
    }
}
