package com.example.data.cloud

import android.content.Context
import com.example.data.local.ArenaDao
import com.example.data.model.AttendanceEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberCounterEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.StaffAccountEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MigrationBackupReport(
    val backupFilePath: String = "",
    val lastBackupAt: Long = 0L,
    val localMemberCount: Int = 0,
    val localPaymentCount: Int = 0,
    val localAttendanceCount: Int = 0,
    val migratedMembers: Int = 0,
    val migratedPayments: Int = 0,
    val migratedAttendance: Int = 0,
    val cloudVerifiedMembers: Int = 0,
    val cloudVerifiedPayments: Int = 0,
    val cloudVerifiedAttendance: Int = 0,
    val verifiedInCloud: Boolean = false,
    val lastVerifiedAt: Long = 0L,
    val summaryMessage: String = "Not backed up yet"
)

data class CloudVerificationSummary(
    val serverReachable: Boolean,
    val cloudMemberCount: Int,
    val cloudPaymentCount: Int,
    val cloudAttendanceCount: Int,
    val cloudPlanCount: Int,
    val pendingWritesCount: Int,
    val verifiedAt: Long
)

/**
 * Pure JSON serializer + pre-migration local backup manager for CHAUHAN FITNESS ARENA.
 * Safely backs up Room data before cloud migration so no local record is ever lost.
 */
object ArenaBackupSerializer {
    private fun escapeJson(raw: String): String = buildString(raw.length + 8) {
        append('"')
        raw.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    private fun StringBuilder.appendField(key: String, value: Any?, comma: Boolean = true, indent: String = "  ") {
        append(indent).append(escapeJson(key)).append(": ")
        when (value) {
            null -> append("null")
            is String -> append(escapeJson(value))
            is Number, is Boolean -> append(value.toString())
            else -> append(escapeJson(value.toString()))
        }
        if (comma) append(',')
        append('\n')
    }

    fun buildBackupJson(
        exportedAt: Long,
        plans: List<MembershipPlanEntity>,
        staffAccounts: List<StaffAccountEntity>,
        members: List<MemberEntity>,
        payments: List<PaymentEntity>,
        attendance: List<AttendanceEntity>,
        permissions: ManagerPermissionsEntity,
        notifications: NotificationSettingsEntity,
        counter: MemberCounterEntity
    ): String = buildString {
        append("{\n")
        appendField("schemaVersion", 1)
        appendField("arenaName", "CHAUHAN FITNESS ARENA")
        appendField("exportedAtMillis", exportedAt)

        append("  \"counter\": {\n")
        appendField("nextMemberNumber", counter.nextMemberNumber, comma = true, indent = "    ")
        appendField("nextReceiptNumber", counter.nextReceiptNumber, comma = false, indent = "    ")
        append("  },\n")

        append("  \"permissions\": {\n")
        appendField("canRegisterMembers", permissions.canRegisterMembers, indent = "    ")
        appendField("canUpdateMembers", permissions.canUpdateMembers, indent = "    ")
        appendField("canUploadPhotos", permissions.canUploadPhotos, indent = "    ")
        appendField("canRecordCashUpi", permissions.canRecordCashUpi, indent = "    ")
        appendField("canProcessOnlinePayments", permissions.canProcessOnlinePayments, indent = "    ")
        appendField("canGenerateReceipts", permissions.canGenerateReceipts, indent = "    ")
        appendField("canManageAttendance", permissions.canManageAttendance, indent = "    ")
        appendField("canDeactivateMembers", permissions.canDeactivateMembers, indent = "    ")
        appendField("managerEmail", permissions.managerEmail, indent = "    ")
        appendField("updatedAt", permissions.updatedAt, comma = false, indent = "    ")
        append("  },\n")

        append("  \"notifications\": {\n")
        appendField("feeReminderEnabled", notifications.feeReminderEnabled, indent = "    ")
        appendField("reminderDaysBeforeDue", notifications.reminderDaysBeforeDue, indent = "    ")
        appendField("overdueAlertEnabled", notifications.overdueAlertEnabled, indent = "    ")
        appendField("paymentReceiptAlertEnabled", notifications.paymentReceiptAlertEnabled, indent = "    ")
        appendField("dailyCollectionSummaryEnabled", notifications.dailyCollectionSummaryEnabled, indent = "    ")
        appendField("updatedAt", notifications.updatedAt, comma = false, indent = "    ")
        append("  },\n")

        append("  \"plans\": [\n")
        plans.forEachIndexed { idx, p ->
            append("    {\n")
            appendField("id", p.id, indent = "      ")
            appendField("name", p.name, indent = "      ")
            appendField("durationMonths", p.durationMonths, indent = "      ")
            appendField("feeInr", p.feeInr, indent = "      ")
            appendField("description", p.description, indent = "      ")
            appendField("isActive", p.isActive, indent = "      ")
            appendField("isFeatured", p.isFeatured, indent = "      ")
            appendField("updatedAt", p.updatedAt, comma = false, indent = "      ")
            append("    }").append(if (idx < plans.lastIndex) "," else "").append('\n')
        }
        append("  ],\n")

        append("  \"staffAccounts\": [\n")
        staffAccounts.forEachIndexed { idx, s ->
            append("    {\n")
            appendField("staffKey", s.staffKey, indent = "      ")
            appendField("fullName", s.fullName, indent = "      ")
            appendField("username", s.username, indent = "      ")
            appendField("isDefaultPin", s.isDefaultPin, indent = "      ")
            appendField("updatedAt", s.updatedAt, comma = false, indent = "      ")
            append("    }").append(if (idx < staffAccounts.lastIndex) "," else "").append('\n')
        }
        append("  ],\n")

        append("  \"members\": [\n")
        members.forEachIndexed { idx, m ->
            append("    {\n")
            appendField("memberId", m.memberId, indent = "      ")
            appendField("fullName", m.fullName, indent = "      ")
            appendField("contactNumber", m.contactNumber, indent = "      ")
            appendField("planId", m.planId, indent = "      ")
            appendField("planName", m.planName, indent = "      ")
            appendField("planFeeInr", m.planFeeInr, indent = "      ")
            appendField("registrationDate", m.registrationDate, indent = "      ")
            appendField("membershipStartDate", m.membershipStartDate, indent = "      ")
            appendField("lastPaymentDate", m.lastPaymentDate, indent = "      ")
            appendField("nextFeeDueDate", m.nextFeeDueDate, indent = "      ")
            appendField("isDeactivated", m.isDeactivated, indent = "      ")
            appendField("notes", m.notes, indent = "      ")
            appendField("memberUid", m.memberUid, indent = "      ")
            appendField("memberEmail", m.memberEmail, indent = "      ")
            appendField("updatedAt", m.updatedAt, comma = false, indent = "      ")
            append("    }").append(if (idx < members.lastIndex) "," else "").append('\n')
        }
        append("  ],\n")

        append("  \"payments\": [\n")
        payments.forEachIndexed { idx, pay ->
            append("    {\n")
            appendField("receiptNumber", pay.receiptNumber, indent = "      ")
            appendField("memberId", pay.memberId, indent = "      ")
            appendField("memberName", pay.memberName, indent = "      ")
            appendField("planId", pay.planId, indent = "      ")
            appendField("planName", pay.planName, indent = "      ")
            appendField("amountInr", pay.amountInr, indent = "      ")
            appendField("paymentMethod", pay.paymentMethod, indent = "      ")
            appendField("paymentStatus", pay.paymentStatus, indent = "      ")
            appendField("transactionRef", pay.transactionRef, indent = "      ")
            appendField("paymentDate", pay.paymentDate, indent = "      ")
            appendField("periodStartDate", pay.periodStartDate, indent = "      ")
            appendField("periodEndDate", pay.periodEndDate, indent = "      ")
            appendField("recordedByRole", pay.recordedByRole, indent = "      ")
            appendField("recordedByName", pay.recordedByName, indent = "      ")
            appendField("notes", pay.notes, comma = false, indent = "      ")
            append("    }").append(if (idx < payments.lastIndex) "," else "").append('\n')
        }
        append("  ],\n")

        append("  \"attendance\": [\n")
        attendance.forEachIndexed { idx, att ->
            append("    {\n")
            appendField("memberId", att.memberId, indent = "      ")
            appendField("memberName", att.memberName, indent = "      ")
            appendField("dateKey", att.dateKey, indent = "      ")
            appendField("checkInTime", att.checkInTime, indent = "      ")
            appendField("checkOutTime", att.checkOutTime, indent = "      ")
            appendField("markedByName", att.markedByName, comma = false, indent = "      ")
            append("    }").append(if (idx < attendance.lastIndex) "," else "").append('\n')
        }
        append("  ]\n")
        append("}\n")
    }
}

class ArenaMigrationBackupManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("cfa_cloud_migration", Context.MODE_PRIVATE)

    suspend fun createPreMigrationBackup(dao: ArenaDao): File {
        val now = System.currentTimeMillis()
        val plans = dao.getAllPlansOnce()
        val staff = dao.getAllStaffAccountsOnce()
        val members = dao.getAllMembersOnce()
        val payments = dao.getAllPaymentsOnce()
        val attendance = dao.getAllAttendanceOnce()
        val perms = dao.getManagerPermissions() ?: ManagerPermissionsEntity()
        val notif = dao.getNotificationSettings() ?: NotificationSettingsEntity()
        val counter = dao.getCounter() ?: MemberCounterEntity()

        val json = ArenaBackupSerializer.buildBackupJson(
            exportedAt = now,
            plans = plans,
            staffAccounts = staff,
            members = members,
            payments = payments,
            attendance = attendance,
            permissions = perms,
            notifications = notif,
            counter = counter
        )

        val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
        val targetFile = File(backupDir, "cfa_backup_$stamp.json")
        targetFile.writeText(json, Charsets.UTF_8)

        // Retain latest 5 backup files
        backupDir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { it.delete() }

        prefs.edit()
            .putString("last_backup_path", targetFile.absolutePath)
            .putLong("last_backup_at", now)
            .apply()

        return targetFile
    }

    fun getLastBackupPath(): String = prefs.getString("last_backup_path", "") ?: ""
    fun getLastBackupAt(): Long = prefs.getLong("last_backup_at", 0L)
    fun isMigrationVerified(): Boolean = prefs.getBoolean("migration_verified", false)

    fun saveMigrationVerified(
        report: MigrationBackupReport
    ) {
        prefs.edit()
            .putString("last_backup_path", report.backupFilePath)
            .putLong("last_backup_at", report.lastBackupAt)
            .putBoolean("migration_verified", report.verifiedInCloud)
            .putLong("last_verified_at", report.lastVerifiedAt)
            .apply()
    }
}
