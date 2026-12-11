package com.example.data.cloud

import com.example.data.model.AttendanceEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.StaffAccountEntity
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.StateFlow

/**
 * Centralized synchronization contract for CHAUHAN FITNESS ARENA.
 * Connects all authorized devices to the single Firebase Firestore database.
 */
interface GymSyncService {
    val syncStatus: StateFlow<CloudSyncStatus>
    val isOnline: StateFlow<Boolean>

    fun startSyncForUser(user: FirebaseUser)
    fun stopSync()
    fun currentUser(): FirebaseUser?
    fun retrySync()

    // Members
    suspend fun addMember(member: MemberEntity): Result<Unit>
    suspend fun addMemberWithInitialPayment(member: MemberEntity, payment: PaymentEntity?): Result<Unit>
    suspend fun updateMember(member: MemberEntity): Result<Unit>
    suspend fun updateMemberSelf(member: MemberEntity): Result<Unit>
    suspend fun deleteMember(memberId: String): Result<Unit>

    // Payments
    suspend fun addPaymentAndRenewMember(
        payment: PaymentEntity,
        updatedMember: MemberEntity
    ): Result<Unit>
    suspend fun updatePaymentStatus(
        receiptNumber: String,
        paymentStatus: String,
        notes: String
    ): Result<Unit>

    // Attendance
    suspend fun upsertAttendance(
        attendance: AttendanceEntity,
        memberUidOverride: String,
        memberEmailOverride: String
    ): Result<Unit>
    suspend fun deleteAttendance(memberId: String, dateKey: String): Result<Unit>

    // Membership Plans
    suspend fun upsertPlan(plan: MembershipPlanEntity): Result<Unit>
    suspend fun deletePlan(planId: String): Result<Unit>

    // Staff, Permissions, Notifications, Audit Logs
    suspend fun upsertStaffAccount(staff: StaffAccountEntity): Result<Unit>
    suspend fun updatePermissions(permissions: ManagerPermissionsEntity): Result<Unit>
    suspend fun updateNotificationSettings(settings: NotificationSettingsEntity): Result<Unit>
    suspend fun logAuditEvent(log: AuditLogEntity)

    // Migration & Server Verification
    suspend fun backupAndMigrateLocalDataToCloud(): Result<MigrationBackupReport>
    suspend fun verifyCloudConnectivityAndCounts(): Result<CloudVerificationSummary>
}
