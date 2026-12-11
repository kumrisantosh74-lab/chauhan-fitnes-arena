package com.example.data

import androidx.room.withTransaction
import com.example.data.cloud.CloudSyncManager
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.CloudVerificationSummary
import com.example.data.cloud.MigrationBackupReport
import com.example.data.local.ArenaDatabase
import com.example.data.model.AttendanceEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberCounterEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.StaffAccountEntity
import com.example.data.model.UserRole
import com.example.util.ArenaFormatters
import com.example.util.PhotoStorageHelper
import com.example.util.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class OtpChallengeResult(
    val normalizedPhone: String,
    val memberId: String,
    val memberName: String,
    val demoOtpCode: String,
    val expiresInMinutes: Int = 5
)

private data class OtpChallenge(
    val code: String,
    val memberId: String,
    val expiresAtMillis: Long,
    var failedAttempts: Int = 0
)

class GymRepository(
    private val db: ArenaDatabase,
    private val cloudSyncManager: CloudSyncManager? = null
) {
    private val dao = db.arenaDao()
    private val seedMutex = Mutex()
    private val otpStore = ConcurrentHashMap<String, OtpChallenge>()
    private val fallbackSyncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Disconnected)
    private val fallbackMigrationReport = MutableStateFlow(MigrationBackupReport())

    private fun newAuditId(now: Long): String = "log_${now}_${UUID.randomUUID().toString().take(8)}"

    @Volatile
    private var seeded = false

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            val existingOwner = dao.getStaffAccount("OWNER")
            if (existingOwner != null) {
                seeded = true
                return
            }

            val now = System.currentTimeMillis()
            val dayMs = 24L * 60L * 60L * 1000L

            db.withTransaction {
                // 1. Seed Staff Accounts (Owner: Mr. Anku Chauhan, Manager: Kartik Sharma)
                dao.upsertStaffAccount(
                    StaffAccountEntity(
                        staffKey = "OWNER",
                        fullName = "Mr. Anku Chauhan",
                        username = "anku.chauhan",
                        pinHash = SecurityUtils.hashSecret("9001"),
                        isDefaultPin = true,
                        updatedAt = now
                    )
                )
                dao.upsertStaffAccount(
                    StaffAccountEntity(
                        staffKey = "MANAGER",
                        fullName = "Kartik Sharma",
                        username = "kartik.sharma",
                        pinHash = SecurityUtils.hashSecret("8001"),
                        isDefaultPin = true,
                        updatedAt = now
                    )
                )

                // 2. Seed Manager Permissions & Notification Settings
                dao.upsertManagerPermissions(ManagerPermissionsEntity(id = 1, updatedAt = now))
                dao.upsertNotificationSettings(NotificationSettingsEntity(id = 1, updatedAt = now))

                // 3. Seed Official Membership Plans
                val monthlyPlan = MembershipPlanEntity(
                    id = "plan_monthly",
                    name = "Monthly Membership",
                    durationMonths = 1,
                    feeInr = 900,
                    description = "Full gym floor, cardio zone, and locker access for 1 month.",
                    isActive = true,
                    isFeatured = false,
                    updatedAt = now
                )
                val threeMonthPlan = MembershipPlanEntity(
                    id = "plan_3month",
                    name = "Three-Month Offer",
                    durationMonths = 3,
                    feeInr = 2500,
                    description = "90-day transformation pass with priority coach check-ins (Save ₹200).",
                    isActive = true,
                    isFeatured = true,
                    updatedAt = now
                )
                dao.upsertPlan(monthlyPlan)
                dao.upsertPlan(threeMonthPlan)

                // 4. Seed Starter Roster (CFA001 - CFA004)
                val starterMembers = listOf(
                    MemberEntity(
                        memberId = "CFA001",
                        fullName = "Rohit Verma",
                        contactNumber = "9811223344",
                        photoPath = null,
                        passwordHash = SecurityUtils.hashSecret("123456"),
                        registrationDate = now - 62 * dayMs,
                        planId = threeMonthPlan.id,
                        planName = threeMonthPlan.name,
                        planFeeInr = threeMonthPlan.feeInr,
                        membershipStartDate = now - 32 * dayMs,
                        lastPaymentDate = now - 32 * dayMs,
                        nextFeeDueDate = now + 58 * dayMs,
                        isDeactivated = false,
                        notes = "Morning strength batch (6:30 AM)",
                        updatedAt = now - 32 * dayMs
                    ),
                    MemberEntity(
                        memberId = "CFA002",
                        fullName = "Priya Nair",
                        contactNumber = "9876543210",
                        photoPath = null,
                        passwordHash = SecurityUtils.hashSecret("123456"),
                        registrationDate = now - 55 * dayMs,
                        planId = monthlyPlan.id,
                        planName = monthlyPlan.name,
                        planFeeInr = monthlyPlan.feeInr,
                        membershipStartDate = now - 26 * dayMs,
                        lastPaymentDate = now - 26 * dayMs,
                        nextFeeDueDate = now + 4 * dayMs,
                        isDeactivated = false,
                        notes = "Expiring within 5 days",
                        updatedAt = now - 26 * dayMs
                    ),
                    MemberEntity(
                        memberId = "CFA003",
                        fullName = "Vikram Rathore",
                        contactNumber = "9910445566",
                        photoPath = null,
                        passwordHash = SecurityUtils.hashSecret("123456"),
                        registrationDate = now - 40 * dayMs,
                        planId = monthlyPlan.id,
                        planName = monthlyPlan.name,
                        planFeeInr = monthlyPlan.feeInr,
                        membershipStartDate = now - 35 * dayMs,
                        lastPaymentDate = now - 35 * dayMs,
                        nextFeeDueDate = now - 5 * dayMs,
                        isDeactivated = false,
                        notes = "Overdue renewal follow-up",
                        updatedAt = now - 35 * dayMs
                    ),
                    MemberEntity(
                        memberId = "CFA004",
                        fullName = "Sneha Kapoor",
                        contactNumber = "9717889900",
                        photoPath = null,
                        passwordHash = SecurityUtils.hashSecret("123456"),
                        registrationDate = now - 10 * dayMs,
                        planId = threeMonthPlan.id,
                        planName = threeMonthPlan.name,
                        planFeeInr = threeMonthPlan.feeInr,
                        membershipStartDate = now - 10 * dayMs,
                        lastPaymentDate = now - 10 * dayMs,
                        nextFeeDueDate = now + 80 * dayMs,
                        isDeactivated = false,
                        notes = "Evening conditioning program",
                        updatedAt = now - 10 * dayMs
                    )
                )
                starterMembers.forEach { dao.insertMember(it) }

                // 5. Seed Payments corresponding to starter roster
                val ym = ArenaFormatters.currentYearMonthKey(now)
                val starterPayments = listOf(
                    PaymentEntity(
                        receiptNumber = "CFA-RCP-$ym-0001",
                        memberId = "CFA001",
                        memberName = "Rohit Verma",
                        planId = threeMonthPlan.id,
                        planName = threeMonthPlan.name,
                        amountInr = 2500,
                        paymentMethod = PaymentMethod.UPI.name,
                        paymentStatus = PaymentStatus.PAID.name,
                        transactionRef = "UPI-434918273611",
                        paymentDate = now - 32 * dayMs,
                        periodStartDate = now - 32 * dayMs,
                        periodEndDate = now + 58 * dayMs,
                        recordedByRole = UserRole.OWNER.name,
                        recordedByName = "Mr. Anku Chauhan",
                        notes = "3-Month Transformation Pack"
                    ),
                    PaymentEntity(
                        receiptNumber = "CFA-RCP-$ym-0002",
                        memberId = "CFA002",
                        memberName = "Priya Nair",
                        planId = monthlyPlan.id,
                        planName = monthlyPlan.name,
                        amountInr = 900,
                        paymentMethod = PaymentMethod.CASH.name,
                        paymentStatus = PaymentStatus.PAID.name,
                        transactionRef = "CASH-DESK-02",
                        paymentDate = now - 26 * dayMs,
                        periodStartDate = now - 26 * dayMs,
                        periodEndDate = now + 4 * dayMs,
                        recordedByRole = UserRole.MANAGER.name,
                        recordedByName = "Kartik Sharma",
                        notes = "Monthly fee collected at front desk"
                    ),
                    PaymentEntity(
                        receiptNumber = "CFA-RCP-$ym-0003",
                        memberId = "CFA003",
                        memberName = "Vikram Rathore",
                        planId = monthlyPlan.id,
                        planName = monthlyPlan.name,
                        amountInr = 900,
                        paymentMethod = PaymentMethod.UPI.name,
                        paymentStatus = PaymentStatus.PAID.name,
                        transactionRef = "UPI-434298110234",
                        paymentDate = now - 35 * dayMs,
                        periodStartDate = now - 35 * dayMs,
                        periodEndDate = now - 5 * dayMs,
                        recordedByRole = UserRole.MANAGER.name,
                        recordedByName = "Kartik Sharma",
                        notes = "Prior month settlement"
                    ),
                    PaymentEntity(
                        receiptNumber = "CFA-RCP-$ym-0004",
                        memberId = "CFA004",
                        memberName = "Sneha Kapoor",
                        planId = threeMonthPlan.id,
                        planName = threeMonthPlan.name,
                        amountInr = 2500,
                        paymentMethod = PaymentMethod.ONLINE_CARD.name,
                        paymentStatus = PaymentStatus.AUTHORIZED_ONLINE.name,
                        transactionRef = "PAY-GW-9928417",
                        paymentDate = now - 10 * dayMs,
                        periodStartDate = now - 10 * dayMs,
                        periodEndDate = now + 80 * dayMs,
                        recordedByRole = UserRole.MANAGER.name,
                        recordedByName = "Kartik Sharma",
                        notes = "Authorized online payment"
                    ),
                    PaymentEntity(
                        receiptNumber = "CFA-RCP-$ym-0005",
                        memberId = "CFA001",
                        memberName = "Rohit Verma",
                        planId = monthlyPlan.id,
                        planName = monthlyPlan.name,
                        amountInr = 900,
                        paymentMethod = PaymentMethod.CASH.name,
                        paymentStatus = PaymentStatus.PAID.name,
                        transactionRef = "CASH-DESK-01",
                        paymentDate = now - 62 * dayMs,
                        periodStartDate = now - 62 * dayMs,
                        periodEndDate = now - 32 * dayMs,
                        recordedByRole = UserRole.OWNER.name,
                        recordedByName = "Mr. Anku Chauhan",
                        notes = "Initial registration month"
                    )
                )
                starterPayments.forEach { dao.insertPayment(it) }

                // 6. Seed Today's Attendance
                val todayKey = ArenaFormatters.todayDateKey(now)
                dao.insertAttendance(
                    AttendanceEntity(
                        memberId = "CFA001",
                        memberName = "Rohit Verma",
                        dateKey = todayKey,
                        checkInTime = now - 2 * 60 * 60 * 1000L,
                        checkOutTime = now - 45 * 60 * 1000L,
                        markedByName = "Kartik Sharma"
                    )
                )
                dao.insertAttendance(
                    AttendanceEntity(
                        memberId = "CFA004",
                        memberName = "Sneha Kapoor",
                        dateKey = todayKey,
                        checkInTime = now - 35 * 60 * 1000L,
                        checkOutTime = null,
                        markedByName = "Kartik Sharma"
                    )
                )

                // 7. Counters & Initial Audit Log
                dao.upsertCounter(
                    MemberCounterEntity(
                        id = 1,
                        nextMemberNumber = 5,
                        nextReceiptNumber = 6
                    )
                )
                dao.insertAuditLog(
                    AuditLogEntity(
                        actorRole = "SYSTEM",
                        actorName = "Arena System",
                        action = "ARENA_INITIALIZED",
                        targetId = "CFA",
                        details = "Initialized Chauhan Fitness Arena plans (₹900 / ₹2,500), Owner (Mr. Anku Chauhan), Manager (Kartik Sharma), and starter roster CFA001–CFA004.",
                        timestamp = now
                    )
                )
            }
            seeded = true
        }
    }

    // --- Reactive Observations ---
    fun observeSyncStatus(): StateFlow<CloudSyncStatus> =
        cloudSyncManager?.syncStatus ?: fallbackSyncStatus

    fun observeMigrationReport(): StateFlow<MigrationBackupReport> =
        cloudSyncManager?.migrationReport ?: fallbackMigrationReport

    fun retryCloudSync() {
        cloudSyncManager?.retrySync()
    }

    suspend fun backupAndMigrateLocalDataToCloud(): Result<MigrationBackupReport> {
        val sync = cloudSyncManager
            ?: return Result.failure(IllegalStateException("Cloud sync not configured"))
        return sync.backupAndMigrateLocalDataToCloud()
    }

    suspend fun verifyCloudSync(): Result<CloudVerificationSummary> {
        val sync = cloudSyncManager
            ?: return Result.failure(IllegalStateException("Cloud sync not configured"))
        return sync.verifyCloudConnectivityAndCounts()
    }

    suspend fun recordCloudRole(role: UserRole) {
        cloudSyncManager?.recordUserRole(role)
    }

    fun observeAllMembers(): Flow<List<MemberEntity>> = dao.observeAllMembers()
    fun observeMember(memberId: String): Flow<MemberEntity?> = dao.observeMemberByMemberId(memberId)
    fun observeAllPlans(): Flow<List<MembershipPlanEntity>> = dao.observeAllPlans()
    fun observeActivePlans(): Flow<List<MembershipPlanEntity>> = dao.observeActivePlans()
    fun observeAllPayments(): Flow<List<PaymentEntity>> = dao.observeAllPayments()
    fun observeMemberPayments(memberId: String): Flow<List<PaymentEntity>> = dao.observePaymentsForMember(memberId)
    fun observeTodayAttendance(): Flow<List<AttendanceEntity>> =
        dao.observeAttendanceForDate(ArenaFormatters.todayDateKey())
    fun observeAllAttendance(): Flow<List<AttendanceEntity>> = dao.observeAllAttendance()
    fun observeMemberAttendance(memberId: String): Flow<List<AttendanceEntity>> =
        dao.observeAttendanceForMember(memberId)
    fun observeManagerPermissions(): Flow<ManagerPermissionsEntity> =
        dao.observeManagerPermissions().map { it ?: ManagerPermissionsEntity() }
    fun observeNotificationSettings(): Flow<NotificationSettingsEntity> =
        dao.observeNotificationSettings().map { it ?: NotificationSettingsEntity() }
    fun observeStaffAccounts(): Flow<List<StaffAccountEntity>> = dao.observeStaffAccounts()
    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = dao.observeAuditLogs()

    // --- Authentication ---
    suspend fun loginStaff(role: UserRole, usernameInput: String, pinInput: String): Result<UserSession> {
        ensureSeeded()
        if (role != UserRole.OWNER && role != UserRole.MANAGER) {
            return Result.failure(IllegalArgumentException("Invalid staff role"))
        }
        val staffKey = role.name
        val staff = dao.getStaffAccount(staffKey)
            ?: return Result.failure(IllegalStateException("Staff account not configured"))

        val cleanUser = usernameInput.trim().lowercase()
        val expectedUser = staff.username.lowercase()
        if (cleanUser != expectedUser && cleanUser != staff.staffKey.lowercase()) {
            dao.insertAuditLog(
                AuditLogEntity(
                    actorRole = role.name,
                    actorName = usernameInput.ifBlank { "Unknown" },
                    action = "LOGIN_FAILED",
                    targetId = staffKey,
                    details = "Invalid staff username attempt"
                )
            )
            return Result.failure(IllegalArgumentException("Invalid staff username for ${role.label}"))
        }

        if (!SecurityUtils.verifySecret(pinInput.trim(), staff.pinHash)) {
            dao.insertAuditLog(
                AuditLogEntity(
                    actorRole = role.name,
                    actorName = staff.fullName,
                    action = "LOGIN_FAILED",
                    targetId = staffKey,
                    details = "Incorrect PIN entered"
                )
            )
            return Result.failure(IllegalArgumentException("Incorrect PIN / Password"))
        }

        dao.insertAuditLog(
            AuditLogEntity(
                actorRole = role.name,
                actorName = staff.fullName,
                action = "LOGIN_SUCCESS",
                targetId = staffKey,
                details = "${staff.fullName} signed in as ${role.label}"
            )
        )

        return Result.success(
            UserSession(
                role = role,
                displayName = staff.fullName,
                accountId = staffKey,
                memberId = null
            )
        )
    }

    suspend fun loginMemberWithId(memberIdInput: String, passwordInput: String): Result<UserSession> {
        ensureSeeded()
        val normalizedId = SecurityUtils.normalizeMemberId(memberIdInput)
        if (normalizedId.isBlank() || passwordInput.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your Member ID and password"))
        }

        val member = dao.getMemberByMemberId(normalizedId)
            ?: return Result.failure(IllegalArgumentException("No member found with ID $normalizedId"))

        if (!SecurityUtils.verifySecret(passwordInput, member.passwordHash)) {
            dao.insertAuditLog(
                AuditLogEntity(
                    actorRole = UserRole.MEMBER.name,
                    actorName = member.fullName,
                    action = "LOGIN_FAILED",
                    targetId = member.memberId,
                    details = "Invalid Member ID password attempt"
                )
            )
            return Result.failure(IllegalArgumentException("Incorrect password for ${member.memberId}"))
        }

        dao.insertAuditLog(
            AuditLogEntity(
                actorRole = UserRole.MEMBER.name,
                actorName = member.fullName,
                action = "LOGIN_SUCCESS",
                targetId = member.memberId,
                details = "Member logged in with Member ID + Password"
            )
        )

        return Result.success(
            UserSession(
                role = UserRole.MEMBER,
                displayName = member.fullName,
                accountId = member.memberId,
                memberId = member.memberId
            )
        )
    }

    suspend fun requestMemberOtp(mobileInput: String): Result<OtpChallengeResult> {
        ensureSeeded()
        val normalizedPhone = SecurityUtils.normalizePhone(mobileInput)
        if (!SecurityUtils.isValidIndianMobile(normalizedPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number"))
        }
        val member = dao.getMemberByContact(normalizedPhone)
            ?: return Result.failure(IllegalArgumentException("No member registered with $normalizedPhone"))

        val code = SecurityUtils.generateOtpCode()
        val expiresAt = System.currentTimeMillis() + 5L * 60L * 1000L
        otpStore[normalizedPhone] = OtpChallenge(
            code = code,
            memberId = member.memberId,
            expiresAtMillis = expiresAt
        )

        dao.insertAuditLog(
            AuditLogEntity(
                actorRole = UserRole.MEMBER.name,
                actorName = member.fullName,
                action = "OTP_REQUESTED",
                targetId = member.memberId,
                details = "6-digit OTP issued for mobile ending ${normalizedPhone.takeLast(4)}"
            )
        )

        return Result.success(
            OtpChallengeResult(
                normalizedPhone = normalizedPhone,
                memberId = member.memberId,
                memberName = member.fullName,
                demoOtpCode = code
            )
        )
    }

    suspend fun verifyMemberOtp(mobileInput: String, otpInput: String): Result<UserSession> {
        ensureSeeded()
        val normalizedPhone = SecurityUtils.normalizePhone(mobileInput)
        val challenge = otpStore[normalizedPhone]
            ?: return Result.failure(IllegalArgumentException("Request an OTP first"))

        if (System.currentTimeMillis() > challenge.expiresAtMillis) {
            otpStore.remove(normalizedPhone)
            return Result.failure(IllegalArgumentException("OTP expired. Request a new code."))
        }

        if (challenge.failedAttempts >= 5) {
            otpStore.remove(normalizedPhone)
            return Result.failure(IllegalStateException("Too many wrong attempts. Request a new OTP."))
        }

        val entered = otpInput.trim()
        val expectedBytes = challenge.code.toByteArray(Charsets.UTF_8)
        val enteredBytes = entered.toByteArray(Charsets.UTF_8)
        if (expectedBytes.size != enteredBytes.size ||
            !java.security.MessageDigest.isEqual(expectedBytes, enteredBytes)
        ) {
            challenge.failedAttempts += 1
            return Result.failure(IllegalArgumentException("Incorrect OTP (${5 - challenge.failedAttempts} attempts left)"))
        }

        otpStore.remove(normalizedPhone)
        val member = dao.getMemberByMemberId(challenge.memberId)
            ?: return Result.failure(IllegalStateException("Member account no longer exists"))

        dao.insertAuditLog(
            AuditLogEntity(
                actorRole = UserRole.MEMBER.name,
                actorName = member.fullName,
                action = "LOGIN_SUCCESS",
                targetId = member.memberId,
                details = "Member logged in via Mobile + OTP"
            )
        )

        return Result.success(
            UserSession(
                role = UserRole.MEMBER,
                displayName = member.fullName,
                accountId = member.memberId,
                memberId = member.memberId
            )
        )
    }

    private fun requireStaffRole(session: UserSession?, actionLabel: String): UserSession {
        if (session == null || (session.role != UserRole.OWNER && session.role != UserRole.MANAGER)) {
            throw SecurityException("Access denied: Only Owner or Manager can $actionLabel")
        }
        return session
    }

    // --- Member Registration & Admission (Owner or Manager ONLY) ---
    suspend fun registerMember(
        actorSession: UserSession?,
        fullName: String,
        contactNumber: String,
        password: String,
        planId: String,
        paymentMethod: PaymentMethod,
        transactionRef: String,
        photoPath: String?,
        notes: String = "",
        collectInitialFeeNow: Boolean = true,
        memberEmail: String = "",
        customFeeInr: Int? = null,
        joiningDateMillis: Long? = null,
        initialPaymentStatus: PaymentStatus? = null
    ): Result<MemberEntity> {
        ensureSeeded()
        val staffSession = try {
            requireStaffRole(actorSession, "register or admit gym members")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }

        val cleanName = fullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Enter full name (min 2 characters)"))
        }
        val normalizedPhone = SecurityUtils.normalizePhone(contactNumber)
        if (!SecurityUtils.isValidIndianMobile(normalizedPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit Indian mobile number"))
        }
        if (password.length < 4) {
            return Result.failure(IllegalArgumentException("Password must be at least 4 characters"))
        }
        if (dao.getMemberByContact(normalizedPhone) != null) {
            return Result.failure(IllegalArgumentException("A member with mobile $normalizedPhone already exists"))
        }
        val plan = dao.getPlanById(planId)
            ?: return Result.failure(IllegalArgumentException("Selected membership plan not found"))

        val resolvedFeeInr = customFeeInr ?: plan.feeInr
        if (resolvedFeeInr !in 1..500000) {
            return Result.failure(IllegalArgumentException("Membership fee must be between ₹1 and ₹5,00,000"))
        }

        val resolvedMemberEmail = memberEmail.trim().lowercase()
        val thumbBase64 = withContext(Dispatchers.IO) {
            PhotoStorageHelper.encodeThumbnailBase64(photoPath)
        }

        val now = System.currentTimeMillis()
        val joinedAt = joiningDateMillis?.takeIf { it >= 0L } ?: now
        val resolvedPayStatus = if (collectInitialFeeNow) {
            initialPaymentStatus ?: if (paymentMethod == PaymentMethod.ONLINE_CARD || paymentMethod == PaymentMethod.ONLINE_NETBANKING) {
                PaymentStatus.AUTHORIZED_ONLINE
            } else {
                PaymentStatus.PAID
            }
        } else {
            null
        }

        val localCounter = dao.getCounter() ?: MemberCounterEntity()
        val cloudMemberSeq = cloudSyncManager?.allocateCloudMemberNumber(localCounter.nextMemberNumber)
            ?: localCounter.nextMemberNumber
        val cloudReceiptSeq = if (collectInitialFeeNow) {
            cloudSyncManager?.allocateCloudReceiptNumber(localCounter.nextReceiptNumber)
                ?: localCounter.nextReceiptNumber
        } else {
            localCounter.nextReceiptNumber
        }

        return try {
            var createdPayment: PaymentEntity? = null
            val auditId = newAuditId(now)
            var createdAudit: AuditLogEntity? = null

            val createdMember = db.withTransaction {
                val currentCounter = dao.getCounter() ?: MemberCounterEntity()
                var candidateSeq = maxOf(currentCounter.nextMemberNumber, cloudMemberSeq)
                var candidateId = SecurityUtils.formatMemberId(candidateSeq)
                while (dao.getMemberByMemberId(candidateId) != null) {
                    candidateSeq += 1
                    candidateId = SecurityUtils.formatMemberId(candidateSeq)
                }

                val isFeeSettled = resolvedPayStatus == PaymentStatus.PAID ||
                    resolvedPayStatus == PaymentStatus.AUTHORIZED_ONLINE
                val nextDue = if (isFeeSettled) {
                    ArenaFormatters.addMonths(joinedAt, plan.durationMonths)
                } else {
                    joinedAt - 1000L
                }

                val member = MemberEntity(
                    memberId = candidateId,
                    fullName = cleanName,
                    contactNumber = normalizedPhone,
                    photoPath = photoPath,
                    photoThumbBase64 = thumbBase64,
                    passwordHash = SecurityUtils.hashSecret(password),
                    registrationDate = joinedAt,
                    planId = plan.id,
                    planName = plan.name,
                    planFeeInr = resolvedFeeInr,
                    membershipStartDate = joinedAt,
                    lastPaymentDate = if (isFeeSettled) now else 0L,
                    nextFeeDueDate = nextDue,
                    isDeactivated = false,
                    notes = notes.trim(),
                    memberUid = "",
                    memberEmail = resolvedMemberEmail,
                    updatedAt = now
                )
                dao.insertMember(member)

                var nextRcpSeq = currentCounter.nextReceiptNumber
                if (collectInitialFeeNow && resolvedPayStatus != null) {
                    var receiptSeq = maxOf(currentCounter.nextReceiptNumber, cloudReceiptSeq)
                    val ym = ArenaFormatters.currentYearMonthKey(now)
                    var receiptNumber = "CFA-RCP-$ym-${receiptSeq.toString().padStart(4, '0')}"
                    while (dao.getPaymentByReceipt(receiptNumber) != null) {
                        receiptSeq += 1
                        receiptNumber = "CFA-RCP-$ym-${receiptSeq.toString().padStart(4, '0')}"
                    }
                    nextRcpSeq = receiptSeq + 1

                    val periodEnd = ArenaFormatters.addMonths(joinedAt, plan.durationMonths)
                    val payment = PaymentEntity(
                        receiptNumber = receiptNumber,
                        memberId = candidateId,
                        memberName = cleanName,
                        planId = plan.id,
                        planName = plan.name,
                        amountInr = resolvedFeeInr,
                        paymentMethod = paymentMethod.name,
                        paymentStatus = resolvedPayStatus.name,
                        transactionRef = transactionRef.ifBlank { "${paymentMethod.name}-${System.currentTimeMillis() % 100000}" },
                        paymentDate = now,
                        periodStartDate = joinedAt,
                        periodEndDate = periodEnd,
                        recordedByRole = staffSession.role.name,
                        recordedByName = staffSession.displayName,
                        notes = "Admission & ${plan.name} (${resolvedPayStatus.label})"
                    )
                    dao.insertPayment(payment)
                    createdPayment = payment
                }

                dao.upsertCounter(
                    currentCounter.copy(
                        nextMemberNumber = candidateSeq + 1,
                        nextReceiptNumber = nextRcpSeq
                    )
                )

                val audit = AuditLogEntity(
                    actorRole = staffSession.role.name,
                    actorName = staffSession.displayName,
                    action = "MEMBER_REGISTERED",
                    targetId = candidateId,
                    details = "[${staffSession.accountId}] Admitted $cleanName ($candidateId) on ${plan.name} (${ArenaFormatters.formatInr(resolvedFeeInr)})",
                    timestamp = now,
                    cloudDocId = auditId
                )
                dao.insertAuditLog(audit)
                createdAudit = audit
                member
            }

            if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
                cloudSyncManager.addMemberWithInitialPayment(createdMember, createdPayment)
                createdAudit?.let { cloudSyncManager.logAuditEvent(it) }
            }

            Result.success(createdMember)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Member Self-Update (Restricted strictly to Name, Contact Number, Photo) ---
    suspend fun updateMemberSelfProfile(
        session: UserSession,
        memberId: String,
        newFullName: String,
        newContactNumber: String,
        newPhotoPath: String?
    ): Result<Unit> {
        if (session.role != UserRole.MEMBER || session.memberId != memberId) {
            return Result.failure(SecurityException("Unauthorized profile update"))
        }
        val cleanName = newFullName.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Name must be at least 2 characters"))
        }
        val normalizedPhone = SecurityUtils.normalizePhone(newContactNumber)
        if (!SecurityUtils.isValidIndianMobile(normalizedPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number"))
        }

        val existing = dao.getMemberByMemberId(memberId)
            ?: return Result.failure(IllegalStateException("Member not found"))

        val phoneOwner = dao.getMemberByContact(normalizedPhone)
        if (phoneOwner != null && phoneOwner.memberId != memberId) {
            return Result.failure(IllegalArgumentException("Mobile number already linked to ${phoneOwner.memberId}"))
        }

        val now = System.currentTimeMillis()
        val thumbBase64 = if (newPhotoPath != null && newPhotoPath != existing.photoPath) {
            withContext(Dispatchers.IO) { PhotoStorageHelper.encodeThumbnailBase64(newPhotoPath) }
        } else {
            existing.photoThumbBase64
        }
        val firebaseUser = cloudSyncManager?.currentUser()
        val updated = existing.copy(
            fullName = cleanName,
            contactNumber = normalizedPhone,
            photoPath = newPhotoPath ?: existing.photoPath,
            photoThumbBase64 = thumbBase64,
            memberUid = existing.memberUid.ifBlank { firebaseUser?.uid.orEmpty() },
            memberEmail = existing.memberEmail.ifBlank { firebaseUser?.email?.lowercase().orEmpty() },
            updatedAt = now
        )
        dao.updateMember(updated)
        val audit = AuditLogEntity(
            actorRole = UserRole.MEMBER.name,
            actorName = cleanName,
            action = "MEMBER_SELF_UPDATED",
            targetId = memberId,
            details = "[${session.accountId}] Updated personal name/contact/photo",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)

        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.pushMemberSelfUpdate(updated)
            cloudSyncManager.pushAuditLog(audit)
        }
        return Result.success(Unit)
    }

    // --- Staff Member Updates (Owner & Manager Equal Administrative Authority) ---
    suspend fun updateMemberByStaff(
        session: UserSession,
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
    ): Result<Unit> {
        val staffSession = try {
            requireStaffRole(session, "update gym member records, fees, plans, or dates")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }

        val existing = dao.getMemberByMemberId(memberId)
            ?: return Result.failure(IllegalStateException("Member not found"))

        val cleanName = fullName.trim()
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Invalid member name"))
        val normalizedPhone = SecurityUtils.normalizePhone(contactNumber)
        if (!SecurityUtils.isValidIndianMobile(normalizedPhone)) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number"))
        }
        val phoneOwner = dao.getMemberByContact(normalizedPhone)
        if (phoneOwner != null && phoneOwner.memberId != memberId) {
            return Result.failure(IllegalArgumentException("Mobile number already assigned to ${phoneOwner.memberId}"))
        }

        val plan = dao.getPlanById(planId)
            ?: return Result.failure(IllegalArgumentException("Plan not found"))

        val resolvedFeeInr = customFeeInr ?: if (planId != existing.planId) plan.feeInr else existing.planFeeInr
        if (resolvedFeeInr !in 1..500000) {
            return Result.failure(IllegalArgumentException("Membership fee must be between ₹1 and ₹5,00,000"))
        }

        val resolvedRegDate = registrationDateOverride ?: existing.registrationDate
        val resolvedStartDate = membershipStartDateOverride ?: existing.membershipStartDate
        val resolvedNextDue = nextFeeDueDateOverride ?: existing.nextFeeDueDate
        if (resolvedRegDate < 0L || resolvedStartDate < 0L || resolvedNextDue < 0L) {
            return Result.failure(IllegalArgumentException("Dates cannot be negative"))
        }

        val now = System.currentTimeMillis()
        val thumbBase64 = if (photoPath != null && photoPath != existing.photoPath) {
            withContext(Dispatchers.IO) { PhotoStorageHelper.encodeThumbnailBase64(photoPath) }
        } else {
            existing.photoThumbBase64
        }
        val resolvedEmail = memberEmail?.trim()?.lowercase() ?: existing.memberEmail

        val feeChanged = resolvedFeeInr != existing.planFeeInr
        val planChanged = plan.id != existing.planId
        val joiningChanged = resolvedRegDate != existing.registrationDate || resolvedStartDate != existing.membershipStartDate
        val expiryChanged = resolvedNextDue != existing.nextFeeDueDate

        val updated = existing.copy(
            fullName = cleanName,
            contactNumber = normalizedPhone,
            registrationDate = resolvedRegDate,
            planId = plan.id,
            planName = plan.name,
            planFeeInr = resolvedFeeInr,
            membershipStartDate = resolvedStartDate,
            photoPath = photoPath ?: existing.photoPath,
            photoThumbBase64 = thumbBase64,
            nextFeeDueDate = resolvedNextDue,
            notes = notes.trim(),
            memberEmail = resolvedEmail,
            updatedAt = now
        )
        dao.updateMember(updated)

        val actionName = when {
            feeChanged -> "FEE_UPDATED"
            planChanged -> "PLAN_CHANGED"
            expiryChanged -> "EXPIRY_DATE_UPDATED"
            joiningChanged -> "JOINING_DATE_UPDATED"
            else -> "MEMBER_UPDATED"
        }
        val summaryParts = buildList {
            if (planChanged) add("Plan: ${plan.name}")
            if (feeChanged) add("Fee: ${ArenaFormatters.formatInr(existing.planFeeInr)}->${ArenaFormatters.formatInr(resolvedFeeInr)}")
            if (joiningChanged) add("Start: ${ArenaFormatters.formatDate(resolvedStartDate)}")
            if (expiryChanged) add("Expiry: ${ArenaFormatters.formatDate(resolvedNextDue)}")
        }
        val detailBody = if (summaryParts.isNotEmpty()) {
            summaryParts.joinToString(" · ")
        } else {
            "Updated profile for $cleanName ($memberId)"
        }

        val audit = AuditLogEntity(
            actorRole = staffSession.role.name,
            actorName = staffSession.displayName,
            action = actionName,
            targetId = memberId,
            details = "[${staffSession.accountId}] $cleanName ($memberId): $detailBody".take(450),
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)

        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.updateMember(updated)
            cloudSyncManager.logAuditEvent(audit)
        }
        return Result.success(Unit)
    }

    suspend fun deleteMember(
        session: UserSession,
        memberId: String
    ): Result<Unit> {
        val staffSession = try {
            requireStaffRole(session, "delete gym members")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }
        val existing = dao.getMemberByMemberId(memberId)
            ?: return Result.failure(IllegalStateException("Member $memberId not found"))

        val now = System.currentTimeMillis()
        val audit = AuditLogEntity(
            actorRole = staffSession.role.name,
            actorName = staffSession.displayName,
            action = "MEMBER_DELETED",
            targetId = memberId,
            details = "[${staffSession.accountId}] Deleted member ${existing.fullName} ($memberId)",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        db.withTransaction {
            dao.deleteAttendanceForMember(memberId)
            dao.deleteMemberByMemberId(memberId)
            dao.insertAuditLog(audit)
        }

        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.deleteMember(memberId)
            cloudSyncManager.logAuditEvent(audit)
        }
        return Result.success(Unit)
    }

    suspend fun toggleMemberActiveStatus(
        session: UserSession,
        memberId: String,
        deactivate: Boolean
    ): Result<Unit> {
        val staffSession = try {
            requireStaffRole(session, "activate or deactivate gym members")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }
        val existing = dao.getMemberByMemberId(memberId)
            ?: return Result.failure(IllegalStateException("Member not found"))

        val now = System.currentTimeMillis()
        val updated = existing.copy(isDeactivated = deactivate, updatedAt = now)
        dao.updateMember(updated)
        val audit = AuditLogEntity(
            actorRole = staffSession.role.name,
            actorName = staffSession.displayName,
            action = if (deactivate) "MEMBER_DEACTIVATED" else "MEMBER_REACTIVATED",
            targetId = memberId,
            details = "[${staffSession.accountId}] ${existing.fullName} ($memberId) marked as ${if (deactivate) "Deactivated" else "Active"}",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)

        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.pushMemberStaffUpdate(updated)
            cloudSyncManager.pushAuditLog(audit)
        }
        return Result.success(Unit)
    }

    // --- Payments & Renewal (Owner & Manager ONLY) ---
    suspend fun recordPayment(
        session: UserSession,
        memberId: String,
        planId: String,
        amountInr: Int,
        paymentMethod: PaymentMethod,
        transactionRef: String,
        notes: String,
        paymentStatus: PaymentStatus? = null,
        customRenewalEndDate: Long? = null
    ): Result<PaymentEntity> {
        val staffSession = try {
            requireStaffRole(session, "record payments or renew memberships")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }
        if (amountInr !in 1..500000) {
            return Result.failure(IllegalArgumentException("Amount must be between ₹1 and ₹5,00,000"))
        }

        val member = dao.getMemberByMemberId(memberId)
            ?: return Result.failure(IllegalStateException("Member $memberId not found"))
        val plan = dao.getPlanById(planId)
            ?: return Result.failure(IllegalStateException("Membership plan not found"))

        val now = System.currentTimeMillis()
        val periodStart = if (member.nextFeeDueDate > now && !member.isDeactivated) {
            member.nextFeeDueDate
        } else {
            now
        }
        val periodEnd = customRenewalEndDate?.takeIf { it >= periodStart }
            ?: ArenaFormatters.addMonths(periodStart, plan.durationMonths)
        val resolvedStatus = paymentStatus ?: if (
            paymentMethod == PaymentMethod.ONLINE_CARD || paymentMethod == PaymentMethod.ONLINE_NETBANKING
        ) {
            PaymentStatus.AUTHORIZED_ONLINE
        } else {
            PaymentStatus.PAID
        }
        val isSettled = resolvedStatus == PaymentStatus.PAID || resolvedStatus == PaymentStatus.AUTHORIZED_ONLINE

        val localCounter = dao.getCounter() ?: MemberCounterEntity()
        val cloudReceiptSeq = cloudSyncManager?.allocateCloudReceiptNumber(localCounter.nextReceiptNumber)
            ?: localCounter.nextReceiptNumber

        var updatedMember: MemberEntity? = null
        var createdAudit: AuditLogEntity? = null

        val paymentResult = db.withTransaction {
            val currentCounter = dao.getCounter() ?: MemberCounterEntity()
            var receiptSeq = maxOf(currentCounter.nextReceiptNumber, cloudReceiptSeq)
            val ym = ArenaFormatters.currentYearMonthKey(now)
            var receiptNumber = "CFA-RCP-$ym-${receiptSeq.toString().padStart(4, '0')}"
            while (dao.getPaymentByReceipt(receiptNumber) != null) {
                receiptSeq += 1
                receiptNumber = "CFA-RCP-$ym-${receiptSeq.toString().padStart(4, '0')}"
            }
            dao.upsertCounter(currentCounter.copy(nextReceiptNumber = receiptSeq + 1))

            val payment = PaymentEntity(
                receiptNumber = receiptNumber,
                memberId = member.memberId,
                memberName = member.fullName,
                planId = plan.id,
                planName = plan.name,
                amountInr = amountInr,
                paymentMethod = paymentMethod.name,
                paymentStatus = resolvedStatus.name,
                transactionRef = transactionRef.ifBlank { "${paymentMethod.name}-${now % 1000000}" },
                paymentDate = now,
                periodStartDate = periodStart,
                periodEndDate = periodEnd,
                recordedByRole = staffSession.role.name,
                recordedByName = staffSession.displayName,
                notes = notes.trim()
            )
            dao.insertPayment(payment)

            val savedMember = member.copy(
                planId = plan.id,
                planName = plan.name,
                planFeeInr = amountInr,
                membershipStartDate = if (member.lastPaymentDate == 0L) now else member.membershipStartDate,
                lastPaymentDate = if (isSettled) now else member.lastPaymentDate,
                nextFeeDueDate = if (isSettled) periodEnd else member.nextFeeDueDate,
                isDeactivated = if (isSettled) false else member.isDeactivated,
                updatedAt = now
            )
            dao.updateMember(savedMember)
            updatedMember = savedMember

            val audit = AuditLogEntity(
                actorRole = staffSession.role.name,
                actorName = staffSession.displayName,
                action = if (isSettled) "PAYMENT_RECORDED" else "PAYMENT_INVOICE_LOGGED",
                targetId = receiptNumber,
                details = "[${staffSession.accountId}] ${resolvedStatus.label} ${ArenaFormatters.formatInr(amountInr)} (${paymentMethod.label}) for ${member.fullName} (${member.memberId})",
                timestamp = now,
                cloudDocId = newAuditId(now)
            )
            dao.insertAuditLog(audit)
            createdAudit = audit
            payment
        }

        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            val savedMember = updatedMember
            if (savedMember != null) {
                cloudSyncManager.addPaymentAndRenewMember(paymentResult, savedMember)
            } else {
                cloudSyncManager.pushPaymentCreate(
                    payment = paymentResult,
                    memberUidOverride = member.memberUid,
                    memberEmailOverride = member.memberEmail
                )
            }
            createdAudit?.let { cloudSyncManager.logAuditEvent(it) }
        }

        return Result.success(paymentResult)
    }

    suspend fun updatePaymentStatus(
        session: UserSession,
        receiptNumber: String,
        newStatus: PaymentStatus,
        notes: String? = null
    ): Result<PaymentEntity> {
        val staffSession = try {
            requireStaffRole(session, "update payment status")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }
        val existing = dao.getPaymentByReceipt(receiptNumber)
            ?: return Result.failure(IllegalStateException("Payment receipt $receiptNumber not found"))

        val now = System.currentTimeMillis()
        val resolvedNotes = notes?.trim() ?: existing.notes
        val updatedPayment = existing.copy(
            paymentStatus = newStatus.name,
            notes = resolvedNotes
        )
        dao.updatePayment(updatedPayment)

        var renewedMember: MemberEntity? = null
        val isNowSettled = newStatus == PaymentStatus.PAID || newStatus == PaymentStatus.AUTHORIZED_ONLINE
        if (isNowSettled) {
            val member = dao.getMemberByMemberId(existing.memberId)
            if (member != null && existing.periodEndDate > member.nextFeeDueDate) {
                val updatedMember = member.copy(
                    lastPaymentDate = now,
                    nextFeeDueDate = existing.periodEndDate,
                    isDeactivated = false,
                    updatedAt = now
                )
                dao.updateMember(updatedMember)
                renewedMember = updatedMember
            }
        }

        val audit = AuditLogEntity(
            actorRole = staffSession.role.name,
            actorName = staffSession.displayName,
            action = "PAYMENT_STATUS_UPDATED",
            targetId = receiptNumber,
            details = "[${staffSession.accountId}] ${existing.memberId} ($receiptNumber): ${existing.paymentStatus} -> ${newStatus.name}",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)

        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.updatePaymentStatus(receiptNumber, newStatus.name, resolvedNotes)
            renewedMember?.let { cloudSyncManager.pushMemberStaffUpdate(it) }
            cloudSyncManager.logAuditEvent(audit)
        }
        return Result.success(updatedPayment)
    }

    // --- Attendance (Owner & Manager ONLY) ---
    suspend fun toggleAttendanceToday(session: UserSession, memberId: String): Result<String> {
        val staffSession = try {
            requireStaffRole(session, "mark gym attendance registers")
        } catch (se: SecurityException) {
            return Result.failure(se)
        }

        val member = dao.getMemberByMemberId(memberId)
            ?: return Result.failure(IllegalStateException("Member not found"))
        if (member.isDeactivated) {
            return Result.failure(IllegalStateException("Cannot check in deactivated member ${member.memberId}"))
        }

        val now = System.currentTimeMillis()
        val todayKey = ArenaFormatters.todayDateKey(now)
        val existing = dao.getAttendanceByMemberAndDate(memberId, todayKey)

        return if (existing == null) {
            val att = AttendanceEntity(
                memberId = member.memberId,
                memberName = member.fullName,
                dateKey = todayKey,
                checkInTime = now,
                checkOutTime = null,
                markedByName = staffSession.displayName
            )
            dao.insertAttendance(att)
            val audit = AuditLogEntity(
                actorRole = staffSession.role.name,
                actorName = staffSession.displayName,
                action = "ATTENDANCE_CHECKIN",
                targetId = member.memberId,
                details = "[${staffSession.accountId}] Checked in ${member.fullName} (${member.memberId})",
                timestamp = now,
                cloudDocId = newAuditId(now)
            )
            dao.insertAuditLog(audit)
            if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
                cloudSyncManager.pushAttendanceUpsert(att, member.memberUid, member.memberEmail)
                cloudSyncManager.pushAuditLog(audit)
            }
            Result.success("${member.fullName} checked in")
        } else if (existing.checkOutTime == null) {
            val updatedAtt = existing.copy(checkOutTime = now)
            dao.updateAttendance(updatedAtt)
            val audit = AuditLogEntity(
                actorRole = staffSession.role.name,
                actorName = staffSession.displayName,
                action = "ATTENDANCE_CHECKOUT",
                targetId = member.memberId,
                details = "[${staffSession.accountId}] Checked out ${member.fullName} (${member.memberId})",
                timestamp = now,
                cloudDocId = newAuditId(now)
            )
            dao.insertAuditLog(audit)
            if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
                cloudSyncManager.pushAttendanceUpsert(updatedAtt, member.memberUid, member.memberEmail)
                cloudSyncManager.pushAuditLog(audit)
            }
            Result.success("${member.fullName} checked out")
        } else {
            Result.success("${member.fullName} already completed today's session")
        }
    }

    // --- Owner-Only Administrative Controls ---
    suspend fun updateManagerPermissions(
        session: UserSession,
        permissions: ManagerPermissionsEntity
    ): Result<Unit> {
        if (session.role != UserRole.OWNER) {
            return Result.failure(SecurityException("Only Owner Mr. Anku Chauhan can manage Manager permissions"))
        }
        val now = System.currentTimeMillis()
        val saved = permissions.copy(
            id = 1,
            managerEmail = permissions.managerEmail.trim().lowercase(),
            updatedAt = now
        )
        dao.upsertManagerPermissions(saved)
        val audit = AuditLogEntity(
            actorRole = UserRole.OWNER.name,
            actorName = session.displayName,
            action = "PERMISSIONS_UPDATED",
            targetId = "MANAGER",
            details = "Updated operational permissions for Kartik Sharma",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)
        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.pushPermissionsUpdate(saved)
            cloudSyncManager.pushAuditLog(audit)
        }
        return Result.success(Unit)
    }

    suspend fun upsertMembershipPlan(
        session: UserSession,
        planId: String?,
        name: String,
        durationMonths: Int,
        feeInr: Int,
        description: String,
        isActive: Boolean,
        isFeatured: Boolean
    ): Result<Unit> {
        if (session.role != UserRole.OWNER) {
            return Result.failure(SecurityException("Only Owner Mr. Anku Chauhan can configure membership plans"))
        }
        val cleanName = name.trim()
        if (cleanName.length < 3) return Result.failure(IllegalArgumentException("Plan name too short"))
        if (durationMonths < 1 || durationMonths > 24) {
            return Result.failure(IllegalArgumentException("Duration must be between 1 and 24 months"))
        }
        if (feeInr < 100) return Result.failure(IllegalArgumentException("Fee must be at least ₹100"))

        val now = System.currentTimeMillis()
        val id = planId?.takeIf { it.isNotBlank() } ?: "plan_${now}"
        val savedPlan = MembershipPlanEntity(
            id = id,
            name = cleanName,
            durationMonths = durationMonths,
            feeInr = feeInr,
            description = description.trim(),
            isActive = isActive,
            isFeatured = isFeatured,
            updatedAt = now
        )
        dao.upsertPlan(savedPlan)
        val audit = AuditLogEntity(
            actorRole = UserRole.OWNER.name,
            actorName = session.displayName,
            action = "PLAN_UPDATED",
            targetId = id,
            details = "Saved plan '$cleanName' (${durationMonths}M · ${ArenaFormatters.formatInr(feeInr)})",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)
        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.pushPlanUpsert(savedPlan)
            cloudSyncManager.pushAuditLog(audit)
        }
        return Result.success(Unit)
    }

    suspend fun deleteMembershipPlan(
        session: UserSession,
        planId: String
    ): Result<Unit> {
        if (session.role != UserRole.OWNER) {
            return Result.failure(SecurityException("Only Owner Mr. Anku Chauhan can delete membership plans"))
        }
        val existing = dao.getPlanById(planId)
            ?: return Result.failure(IllegalStateException("Plan not found"))
        val now = System.currentTimeMillis()
        dao.deletePlanById(planId)
        val audit = AuditLogEntity(
            actorRole = UserRole.OWNER.name,
            actorName = session.displayName,
            action = "PLAN_DELETED",
            targetId = planId,
            details = "Deleted membership plan '${existing.name}'",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)
        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.deletePlan(planId)
            cloudSyncManager.logAuditEvent(audit)
        }
        return Result.success(Unit)
    }

    suspend fun updateNotificationSettings(
        session: UserSession,
        settings: NotificationSettingsEntity
    ): Result<Unit> {
        if (session.role != UserRole.OWNER) {
            return Result.failure(SecurityException("Only Owner Mr. Anku Chauhan can edit notification settings"))
        }
        val now = System.currentTimeMillis()
        val saved = settings.copy(id = 1, updatedAt = now)
        dao.upsertNotificationSettings(saved)
        val audit = AuditLogEntity(
            actorRole = UserRole.OWNER.name,
            actorName = session.displayName,
            action = "NOTIFICATIONS_UPDATED",
            targetId = "SETTINGS",
            details = "Updated fee reminders (${settings.reminderDaysBeforeDue}d ahead) & alerts",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)
        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.pushNotificationSettingsUpdate(saved)
            cloudSyncManager.pushAuditLog(audit)
        }
        return Result.success(Unit)
    }

    suspend fun updateStaffPin(
        session: UserSession,
        targetStaffKey: String,
        newPin: String
    ): Result<Unit> {
        if (session.role != UserRole.OWNER) {
            return Result.failure(SecurityException("Only Owner Mr. Anku Chauhan can update staff credentials"))
        }
        val cleanPin = newPin.trim()
        if (cleanPin.length < 4) {
            return Result.failure(IllegalArgumentException("PIN must be at least 4 characters"))
        }
        val staff = dao.getStaffAccount(targetStaffKey)
            ?: return Result.failure(IllegalStateException("Staff account not found"))
        val now = System.currentTimeMillis()
        val savedStaff = staff.copy(
            pinHash = SecurityUtils.hashSecret(cleanPin),
            isDefaultPin = false,
            updatedAt = now
        )
        dao.upsertStaffAccount(savedStaff)
        val audit = AuditLogEntity(
            actorRole = UserRole.OWNER.name,
            actorName = session.displayName,
            action = "STAFF_PIN_CHANGED",
            targetId = targetStaffKey,
            details = "Updated security PIN for ${staff.fullName}",
            timestamp = now,
            cloudDocId = newAuditId(now)
        )
        dao.insertAuditLog(audit)
        if (cloudSyncManager != null && cloudSyncManager.currentUser() != null) {
            cloudSyncManager.pushStaffAccountUpsert(savedStaff)
            cloudSyncManager.pushAuditLog(audit)
        }
        return Result.success(Unit)
    }
}
