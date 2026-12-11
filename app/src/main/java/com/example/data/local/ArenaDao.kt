package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.AttendanceEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberCounterEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.StaffAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ArenaDao {
    // --- Members ---
    @Query("SELECT * FROM members ORDER BY memberId ASC")
    fun observeAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE memberId = :memberId LIMIT 1")
    fun observeMemberByMemberId(memberId: String): Flow<MemberEntity?>

    @Query("SELECT * FROM members WHERE memberId = :memberId LIMIT 1")
    suspend fun getMemberByMemberId(memberId: String): MemberEntity?

    @Query("SELECT * FROM members WHERE contactNumber = :contactNumber LIMIT 1")
    suspend fun getMemberByContact(contactNumber: String): MemberEntity?

    @Query("SELECT COUNT(*) FROM members")
    suspend fun getMemberCount(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMember(member: MemberEntity): Long

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Query("DELETE FROM members WHERE memberId = :memberId")
    suspend fun deleteMemberByMemberId(memberId: String): Int

    // --- Plans ---
    @Query("SELECT * FROM membership_plans ORDER BY durationMonths ASC, feeInr ASC")
    fun observeAllPlans(): Flow<List<MembershipPlanEntity>>

    @Query("SELECT * FROM membership_plans WHERE isActive = 1 ORDER BY durationMonths ASC, feeInr ASC")
    fun observeActivePlans(): Flow<List<MembershipPlanEntity>>

    @Query("SELECT * FROM membership_plans WHERE id = :planId LIMIT 1")
    suspend fun getPlanById(planId: String): MembershipPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: MembershipPlanEntity)

    @Query("DELETE FROM membership_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: String): Int

    // --- Payments ---
    @Query("SELECT * FROM payments ORDER BY paymentDate DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE memberId = :memberId ORDER BY paymentDate DESC")
    fun observePaymentsForMember(memberId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE receiptNumber = :receiptNumber LIMIT 1")
    suspend fun getPaymentByReceipt(receiptNumber: String): PaymentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Update
    suspend fun updatePayment(payment: PaymentEntity)

    // --- Attendance ---
    @Query("SELECT * FROM attendance ORDER BY checkInTime DESC")
    fun observeAllAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE dateKey = :dateKey ORDER BY checkInTime DESC")
    fun observeAttendanceForDate(dateKey: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE memberId = :memberId ORDER BY checkInTime DESC")
    fun observeAttendanceForMember(memberId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE memberId = :memberId AND dateKey = :dateKey LIMIT 1")
    suspend fun getAttendanceByMemberAndDate(memberId: String, dateKey: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttendance(attendance: AttendanceEntity): Long

    @Update
    suspend fun updateAttendance(attendance: AttendanceEntity)

    @Query("DELETE FROM attendance WHERE memberId = :memberId AND dateKey = :dateKey")
    suspend fun deleteAttendanceByMemberAndDate(memberId: String, dateKey: String): Int

    @Query("DELETE FROM attendance WHERE memberId = :memberId")
    suspend fun deleteAttendanceForMember(memberId: String): Int

    // --- Staff Accounts ---
    @Query("SELECT * FROM staff_accounts WHERE staffKey = :staffKey LIMIT 1")
    suspend fun getStaffAccount(staffKey: String): StaffAccountEntity?

    @Query("SELECT * FROM staff_accounts")
    fun observeStaffAccounts(): Flow<List<StaffAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStaffAccount(staff: StaffAccountEntity)

    // --- Manager Permissions ---
    @Query("SELECT * FROM manager_permissions WHERE id = 1 LIMIT 1")
    fun observeManagerPermissions(): Flow<ManagerPermissionsEntity?>

    @Query("SELECT * FROM manager_permissions WHERE id = 1 LIMIT 1")
    suspend fun getManagerPermissions(): ManagerPermissionsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManagerPermissions(permissions: ManagerPermissionsEntity)

    // --- Notification Settings ---
    @Query("SELECT * FROM notification_settings WHERE id = 1 LIMIT 1")
    fun observeNotificationSettings(): Flow<NotificationSettingsEntity?>

    @Query("SELECT * FROM notification_settings WHERE id = 1 LIMIT 1")
    suspend fun getNotificationSettings(): NotificationSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotificationSettings(settings: NotificationSettingsEntity)

    // --- Audit Logs ---
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 200")
    suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>

    @Query("SELECT * FROM audit_logs WHERE cloudDocId = :cloudDocId LIMIT 1")
    suspend fun getAuditLogByCloudId(cloudDocId: String): AuditLogEntity?

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Update
    suspend fun updateAuditLog(log: AuditLogEntity)

    // --- One-shot reads for Cloud Sync ---
    @Query("SELECT * FROM members ORDER BY memberId ASC")
    suspend fun getAllMembersOnce(): List<MemberEntity>

    @Query("SELECT * FROM membership_plans ORDER BY durationMonths ASC, feeInr ASC")
    suspend fun getAllPlansOnce(): List<MembershipPlanEntity>

    @Query("SELECT * FROM payments ORDER BY paymentDate DESC")
    suspend fun getAllPaymentsOnce(): List<PaymentEntity>

    @Query("SELECT * FROM attendance ORDER BY checkInTime DESC")
    suspend fun getAllAttendanceOnce(): List<AttendanceEntity>

    @Query("SELECT * FROM staff_accounts")
    suspend fun getAllStaffAccountsOnce(): List<StaffAccountEntity>

    // --- Natural-key Upserts for Firestore Snapshot Sync ---
    @Transaction
    suspend fun upsertMemberFromCloud(
        cloudMember: MemberEntity,
        hasPendingLocalWrite: Boolean = false
    ) {
        val existing = getMemberByMemberId(cloudMember.memberId)
        if (existing == null) {
            insertMember(cloudMember.copy(id = 0L))
        } else {
            if (hasPendingLocalWrite && existing.updatedAt > cloudMember.updatedAt) {
                return
            }
            val localFileValid = existing.photoPath?.let { java.io.File(it).exists() } == true
            val resolvedPhotoPath = when {
                !cloudMember.photoPath.isNullOrBlank() && java.io.File(cloudMember.photoPath).exists() -> cloudMember.photoPath
                localFileValid -> existing.photoPath
                else -> cloudMember.photoPath
            }
            updateMember(
                cloudMember.copy(
                    id = existing.id,
                    photoPath = resolvedPhotoPath,
                    photoThumbBase64 = cloudMember.photoThumbBase64 ?: existing.photoThumbBase64
                )
            )
        }
    }

    @Transaction
    suspend fun upsertPaymentFromCloud(cloudPayment: PaymentEntity) {
        val existing = getPaymentByReceipt(cloudPayment.receiptNumber)
        if (existing == null) {
            insertPayment(cloudPayment.copy(id = 0L))
        } else if (existing.paymentStatus != cloudPayment.paymentStatus || existing.notes != cloudPayment.notes) {
            updatePayment(
                existing.copy(
                    paymentStatus = cloudPayment.paymentStatus,
                    notes = cloudPayment.notes
                )
            )
        }
    }

    @Transaction
    suspend fun upsertAttendanceFromCloud(cloudAttendance: AttendanceEntity) {
        val existing = getAttendanceByMemberAndDate(cloudAttendance.memberId, cloudAttendance.dateKey)
        if (existing == null) {
            insertAttendance(cloudAttendance.copy(id = 0L))
        } else {
            updateAttendance(cloudAttendance.copy(id = existing.id))
        }
    }

    @Transaction
    suspend fun upsertAuditLogFromCloud(cloudLog: AuditLogEntity) {
        if (cloudLog.cloudDocId.isNotBlank()) {
            val existing = getAuditLogByCloudId(cloudLog.cloudDocId)
            if (existing == null) {
                insertAuditLog(cloudLog.copy(id = 0L))
            }
        }
    }

    // --- Atomic Counters ---
    @Query("SELECT * FROM member_counters WHERE id = 1 LIMIT 1")
    suspend fun getCounter(): MemberCounterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCounter(counter: MemberCounterEntity)

    @Transaction
    suspend fun allocateNextMemberNumber(): Int {
        val current = getCounter() ?: MemberCounterEntity(id = 1, nextMemberNumber = 1, nextReceiptNumber = 1)
        val allocated = current.nextMemberNumber
        upsertCounter(current.copy(nextMemberNumber = allocated + 1))
        return allocated
    }

    @Transaction
    suspend fun allocateNextReceiptNumber(): Int {
        val current = getCounter() ?: MemberCounterEntity(id = 1, nextMemberNumber = 1, nextReceiptNumber = 1)
        val allocated = current.nextReceiptNumber
        upsertCounter(current.copy(nextReceiptNumber = allocated + 1))
        return allocated
    }
}
