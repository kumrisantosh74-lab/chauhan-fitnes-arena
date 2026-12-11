package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.GymRepository
import com.example.data.UserSession
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.MigrationBackupReport
import com.example.data.model.AttendanceEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.MembershipStatus
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.StaffAccountEntity
import com.example.data.model.UserRole
import com.example.util.ArenaFormatters
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DailyCollectionPoint(
    val label: String,
    val amountInr: Int
)

data class ArenaAnalytics(
    val totalMembers: Int = 0,
    val activeMembers: Int = 0,
    val expiringSoonMembers: Int = 0,
    val overdueMembers: Int = 0,
    val deactivatedMembers: Int = 0,
    val todayCollectionInr: Int = 0,
    val monthCollectionInr: Int = 0,
    val totalRevenueInr: Int = 0,
    val pendingEstimatedInr: Int = 0,
    val cashTotalInr: Int = 0,
    val upiTotalInr: Int = 0,
    val onlineTotalInr: Int = 0,
    val todayCheckInsCount: Int = 0,
    val currentlyInsideCount: Int = 0,
    val last7DaysCollections: List<DailyCollectionPoint> = emptyList()
)

sealed interface StaffUiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : StaffUiEvent
    data class PaymentRecorded(val payment: PaymentEntity) : StaffUiEvent
}

class StaffPortalViewModel(
    private val repository: GymRepository,
    val session: UserSession
) : ViewModel() {

    private val _events = MutableSharedFlow<StaffUiEvent>()
    val events = _events.asSharedFlow()

    val syncStatus: StateFlow<CloudSyncStatus> = repository.observeSyncStatus()
    val migrationReport: StateFlow<MigrationBackupReport> = repository.observeMigrationReport()

    fun retryCloudSync() {
        repository.retryCloudSync()
    }

    val members: StateFlow<List<MemberEntity>> = repository.observeAllMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val plans: StateFlow<List<MembershipPlanEntity>> = repository.observeAllPlans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repository.observeAllPayments()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val todayAttendance: StateFlow<List<AttendanceEntity>> = repository.observeTodayAttendance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allAttendance: StateFlow<List<AttendanceEntity>> = repository.observeAllAttendance()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val managerPermissions: StateFlow<ManagerPermissionsEntity> = repository.observeManagerPermissions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ManagerPermissionsEntity())

    val notificationSettings: StateFlow<NotificationSettingsEntity> = repository.observeNotificationSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationSettingsEntity())

    val staffAccounts: StateFlow<List<StaffAccountEntity>> = if (session.role == UserRole.OWNER) {
        repository.observeStaffAccounts()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<StaffAccountEntity>())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val auditLogs: StateFlow<List<AuditLogEntity>> = if (session.role == UserRole.OWNER) {
        repository.observeAuditLogs()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        flowOf(emptyList<AuditLogEntity>())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    }

    val analytics: StateFlow<ArenaAnalytics> = combine(
        members,
        payments,
        todayAttendance
    ) { memberList, paymentList, todayAtt ->
        computeAnalytics(memberList, paymentList, todayAtt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ArenaAnalytics())

    private fun computeAnalytics(
        memberList: List<MemberEntity>,
        paymentList: List<PaymentEntity>,
        todayAtt: List<AttendanceEntity>
    ): ArenaAnalytics {
        val now = System.currentTimeMillis()
        val startOfToday = ArenaFormatters.startOfTodayMillis(now)
        val startOfMonth = ArenaFormatters.startOfMonthMillis(now)

        var active = 0
        var expiring = 0
        var overdue = 0
        var deactivated = 0
        var pendingInr = 0

        memberList.forEach { m ->
            when (m.computeStatus(now)) {
                MembershipStatus.ACTIVE -> active++
                MembershipStatus.EXPIRING_SOON -> {
                    expiring++
                    pendingInr += m.planFeeInr
                }
                MembershipStatus.OVERDUE -> {
                    overdue++
                    pendingInr += m.planFeeInr
                }
                MembershipStatus.DEACTIVATED -> deactivated++
            }
        }

        var todayTotal = 0
        var monthTotal = 0
        var allTotal = 0
        var cashTotal = 0
        var upiTotal = 0
        var onlineTotal = 0

        paymentList.forEach { p ->
            val isSettled = p.paymentStatus == PaymentStatus.PAID.name ||
                p.paymentStatus == PaymentStatus.AUTHORIZED_ONLINE.name
            if (isSettled) {
                allTotal += p.amountInr
                if (p.paymentDate >= startOfToday) todayTotal += p.amountInr
                if (p.paymentDate >= startOfMonth) monthTotal += p.amountInr
                when (p.paymentMethod) {
                    PaymentMethod.CASH.name -> cashTotal += p.amountInr
                    PaymentMethod.UPI.name -> upiTotal += p.amountInr
                    PaymentMethod.ONLINE_CARD.name, PaymentMethod.ONLINE_NETBANKING.name -> onlineTotal += p.amountInr
                }
            }
        }

        val dayFormat = SimpleDateFormat("dd MMM", Locale.ENGLISH)
        val dayMs = 24L * 60L * 60L * 1000L
        val last7Days = (6 downTo 0).map { offset ->
            val dayStart = startOfToday - offset * dayMs
            val dayEnd = dayStart + dayMs
            val daySum = paymentList
                .filter {
                    (it.paymentStatus == PaymentStatus.PAID.name ||
                        it.paymentStatus == PaymentStatus.AUTHORIZED_ONLINE.name) &&
                        it.paymentDate in dayStart until dayEnd
                }
                .sumOf { it.amountInr }
            DailyCollectionPoint(label = dayFormat.format(Date(dayStart)), amountInr = daySum)
        }

        return ArenaAnalytics(
            totalMembers = memberList.size,
            activeMembers = active,
            expiringSoonMembers = expiring,
            overdueMembers = overdue,
            deactivatedMembers = deactivated,
            todayCollectionInr = todayTotal,
            monthCollectionInr = monthTotal,
            totalRevenueInr = allTotal,
            pendingEstimatedInr = pendingInr,
            cashTotalInr = cashTotal,
            upiTotalInr = upiTotal,
            onlineTotalInr = onlineTotal,
            todayCheckInsCount = todayAtt.size,
            currentlyInsideCount = todayAtt.count { it.checkOutTime == null },
            last7DaysCollections = last7Days
        )
    }

    fun registerMember(
        fullName: String,
        contactNumber: String,
        password: String,
        planId: String,
        paymentMethod: PaymentMethod,
        transactionRef: String,
        photoPath: String?,
        notes: String,
        collectInitialFeeNow: Boolean,
        memberEmail: String = "",
        customFeeInr: Int? = null,
        joiningDateMillis: Long? = null,
        initialPaymentStatus: PaymentStatus? = null
    ) {
        viewModelScope.launch {
            repository.registerMember(
                actorSession = session,
                fullName = fullName,
                contactNumber = contactNumber,
                password = password,
                planId = planId,
                paymentMethod = paymentMethod,
                transactionRef = transactionRef,
                photoPath = photoPath,
                notes = notes,
                collectInitialFeeNow = collectInitialFeeNow,
                memberEmail = memberEmail,
                customFeeInr = customFeeInr,
                joiningDateMillis = joiningDateMillis,
                initialPaymentStatus = initialPaymentStatus
            ).fold(
                onSuccess = { member ->
                    _events.emit(StaffUiEvent.ShowMessage("Registered ${member.fullName} with ID ${member.memberId}"))
                },
                onFailure = { e ->
                    _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Registration failed", isError = true))
                }
            )
        }
    }

    fun updateMember(
        memberId: String,
        fullName: String,
        contactNumber: String,
        planId: String,
        photoPath: String?,
        notes: String,
        memberEmail: String? = null,
        nextFeeDueDateOverride: Long? = null,
        customFeeInr: Int? = null,
        registrationDateOverride: Long? = null,
        membershipStartDateOverride: Long? = null
    ) {
        viewModelScope.launch {
            repository.updateMemberByStaff(
                session = session,
                memberId = memberId,
                fullName = fullName,
                contactNumber = contactNumber,
                planId = planId,
                photoPath = photoPath,
                notes = notes,
                memberEmail = memberEmail,
                nextFeeDueDateOverride = nextFeeDueDateOverride,
                customFeeInr = customFeeInr,
                registrationDateOverride = registrationDateOverride,
                membershipStartDateOverride = membershipStartDateOverride
            ).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Updated profile for $memberId")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Update failed", isError = true)) }
            )
        }
    }

    fun deleteMember(memberId: String) {
        viewModelScope.launch {
            repository.deleteMember(session, memberId).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Member $memberId deleted across synced devices")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Delete failed", isError = true)) }
            )
        }
    }

    fun toggleMemberActive(memberId: String, deactivate: Boolean) {
        viewModelScope.launch {
            repository.toggleMemberActiveStatus(session, memberId, deactivate).fold(
                onSuccess = {
                    val label = if (deactivate) "deactivated" else "reactivated"
                    _events.emit(StaffUiEvent.ShowMessage("$memberId $label"))
                },
                onFailure = { e ->
                    _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Action denied", isError = true))
                }
            )
        }
    }

    fun recordPayment(
        memberId: String,
        planId: String,
        amountInr: Int,
        paymentMethod: PaymentMethod,
        transactionRef: String,
        notes: String,
        paymentStatus: PaymentStatus? = null
    ) {
        viewModelScope.launch {
            repository.recordPayment(
                session = session,
                memberId = memberId,
                planId = planId,
                amountInr = amountInr,
                paymentMethod = paymentMethod,
                transactionRef = transactionRef,
                notes = notes,
                paymentStatus = paymentStatus
            ).fold(
                onSuccess = { payment ->
                    _events.emit(StaffUiEvent.PaymentRecorded(payment))
                    _events.emit(
                        StaffUiEvent.ShowMessage(
                            "Payment ${ArenaFormatters.formatInr(payment.amountInr)} (${payment.paymentStatus}) saved (${payment.receiptNumber})"
                        )
                    )
                },
                onFailure = { e ->
                    _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Payment failed", isError = true))
                }
            )
        }
    }

    fun updatePaymentStatus(
        receiptNumber: String,
        newStatus: PaymentStatus,
        notes: String? = null
    ) {
        viewModelScope.launch {
            repository.updatePaymentStatus(
                session = session,
                receiptNumber = receiptNumber,
                newStatus = newStatus,
                notes = notes
            ).fold(
                onSuccess = { payment ->
                    _events.emit(
                        StaffUiEvent.ShowMessage(
                            "Receipt ${payment.receiptNumber} marked as ${newStatus.label}"
                        )
                    )
                },
                onFailure = { e ->
                    _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Status update failed", isError = true))
                }
            )
        }
    }

    fun toggleAttendanceToday(memberId: String) {
        viewModelScope.launch {
            repository.toggleAttendanceToday(session, memberId).fold(
                onSuccess = { msg -> _events.emit(StaffUiEvent.ShowMessage(msg)) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Attendance failed", isError = true)) }
            )
        }
    }

    fun updateManagerPermissions(permissions: ManagerPermissionsEntity) {
        viewModelScope.launch {
            repository.updateManagerPermissions(session, permissions).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Manager permissions saved")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Failed to save", isError = true)) }
            )
        }
    }

    fun upsertMembershipPlan(
        planId: String?,
        name: String,
        durationMonths: Int,
        feeInr: Int,
        description: String,
        isActive: Boolean,
        isFeatured: Boolean
    ) {
        viewModelScope.launch {
            repository.upsertMembershipPlan(
                session = session,
                planId = planId,
                name = name,
                durationMonths = durationMonths,
                feeInr = feeInr,
                description = description,
                isActive = isActive,
                isFeatured = isFeatured
            ).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Membership plan '$name' saved")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Save failed", isError = true)) }
            )
        }
    }

    fun updateNotificationSettings(settings: NotificationSettingsEntity) {
        viewModelScope.launch {
            repository.updateNotificationSettings(session, settings).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Notification preferences saved")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Save failed", isError = true)) }
            )
        }
    }

    fun updateStaffPin(staffKey: String, newPin: String) {
        viewModelScope.launch {
            repository.updateStaffPin(session, staffKey, newPin).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Security PIN updated for $staffKey")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "PIN update failed", isError = true)) }
            )
        }
    }

    fun deleteMembershipPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteMembershipPlan(session, planId).fold(
                onSuccess = { _events.emit(StaffUiEvent.ShowMessage("Membership plan deleted")) },
                onFailure = { e -> _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Delete failed", isError = true)) }
            )
        }
    }

    fun backupAndMigrateToCloud() {
        viewModelScope.launch {
            repository.backupAndMigrateLocalDataToCloud().fold(
                onSuccess = { report ->
                    _events.emit(StaffUiEvent.ShowMessage(report.summaryMessage))
                },
                onFailure = { e ->
                    _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Backup & migration failed", isError = true))
                }
            )
        }
    }

    fun verifyCloudSync() {
        viewModelScope.launch {
            repository.verifyCloudSync().fold(
                onSuccess = { summary ->
                    _events.emit(
                        StaffUiEvent.ShowMessage(
                            "Cloud verified: ${summary.cloudMemberCount} members, ${summary.cloudPaymentCount} payments, ${summary.pendingWritesCount} pending"
                        )
                    )
                },
                onFailure = { e ->
                    _events.emit(StaffUiEvent.ShowMessage(e.message ?: "Cloud verification failed", isError = true))
                }
            )
        }
    }

    class Factory(
        private val repository: GymRepository,
        private val session: UserSession
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return StaffPortalViewModel(repository, session) as T
        }
    }
}
