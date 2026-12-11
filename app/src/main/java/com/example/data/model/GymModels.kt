package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class UserRole(val label: String) {
    OWNER("Owner"),
    MANAGER("Manager"),
    MEMBER("Member")
}

enum class MembershipStatus(val label: String) {
    ACTIVE("Active"),
    EXPIRING_SOON("Expiring Soon"),
    OVERDUE("Overdue"),
    DEACTIVATED("Deactivated")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    ONLINE_CARD("Online Card"),
    ONLINE_NETBANKING("Net Banking")
}

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING("Pending"),
    UNPAID("Unpaid"),
    AUTHORIZED_ONLINE("Authorized Online")
}

@Entity(tableName = "membership_plans")
data class MembershipPlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val durationMonths: Int,
    val feeInr: Int,
    val description: String,
    val isActive: Boolean = true,
    val isFeatured: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "members",
    indices = [
        Index(value = ["memberId"], unique = true),
        Index(value = ["contactNumber"], unique = true)
    ]
)
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val memberId: String,
    val fullName: String,
    val contactNumber: String,
    val photoPath: String? = null,
    val photoThumbBase64: String? = null,
    val passwordHash: String,
    val registrationDate: Long,
    val planId: String,
    val planName: String,
    val planFeeInr: Int,
    val membershipStartDate: Long,
    val lastPaymentDate: Long,
    val nextFeeDueDate: Long,
    val isDeactivated: Boolean = false,
    val notes: String = "",
    val memberUid: String = "",
    val memberEmail: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun computeStatus(nowMillis: Long = System.currentTimeMillis()): MembershipStatus {
        if (isDeactivated) return MembershipStatus.DEACTIVATED
        if (nowMillis > nextFeeDueDate) return MembershipStatus.OVERDUE
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        if (nextFeeDueDate - nowMillis <= sevenDaysMs) return MembershipStatus.EXPIRING_SOON
        return MembershipStatus.ACTIVE
    }
}

@Entity(
    tableName = "payments",
    indices = [
        Index(value = ["receiptNumber"], unique = true),
        Index(value = ["memberId"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val receiptNumber: String,
    val memberId: String,
    val memberName: String,
    val planId: String,
    val planName: String,
    val amountInr: Int,
    val paymentMethod: String,
    val paymentStatus: String,
    val transactionRef: String,
    val paymentDate: Long,
    val periodStartDate: Long,
    val periodEndDate: Long,
    val recordedByRole: String,
    val recordedByName: String,
    val notes: String = ""
)

@Entity(
    tableName = "attendance",
    indices = [Index(value = ["memberId", "dateKey"], unique = true)]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val memberId: String,
    val memberName: String,
    val dateKey: String,
    val checkInTime: Long,
    val checkOutTime: Long? = null,
    val markedByName: String
)

@Entity(tableName = "staff_accounts")
data class StaffAccountEntity(
    @PrimaryKey val staffKey: String, // "OWNER" or "MANAGER"
    val fullName: String,
    val username: String,
    val pinHash: String,
    val isDefaultPin: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "manager_permissions")
data class ManagerPermissionsEntity(
    @PrimaryKey val id: Int = 1,
    val canRegisterMembers: Boolean = true,
    val canUpdateMembers: Boolean = true,
    val canUploadPhotos: Boolean = true,
    val canRecordCashUpi: Boolean = true,
    val canProcessOnlinePayments: Boolean = true,
    val canGenerateReceipts: Boolean = true,
    val canManageAttendance: Boolean = true,
    val canDeactivateMembers: Boolean = true,
    val managerEmail: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notification_settings")
data class NotificationSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val feeReminderEnabled: Boolean = true,
    val reminderDaysBeforeDue: Int = 5,
    val overdueAlertEnabled: Boolean = true,
    val paymentReceiptAlertEnabled: Boolean = true,
    val dailyCollectionSummaryEnabled: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val actorRole: String,
    val actorName: String,
    val action: String,
    val targetId: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis(),
    val cloudDocId: String = ""
)

@Entity(tableName = "member_counters")
data class MemberCounterEntity(
    @PrimaryKey val id: Int = 1,
    val nextMemberNumber: Int = 1,
    val nextReceiptNumber: Int = 1
)
