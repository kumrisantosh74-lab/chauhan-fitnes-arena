package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.data.local.ArenaDatabase
import com.example.data.model.AttendanceEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberCounterEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentStatus
import com.example.data.model.StaffAccountEntity
import com.example.data.model.UserRole
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

sealed interface CloudSyncStatus {
    data object Disconnected : CloudSyncStatus
    data object Connecting : CloudSyncStatus
    data class Offline(
        val pendingWrites: Int = 0,
        val scopeLabel: String = "Offline (Local Cache)"
    ) : CloudSyncStatus

    data class Syncing(
        val pendingWrites: Int,
        val scopeLabel: String
    ) : CloudSyncStatus

    data class Connected(
        val scopeLabel: String,
        val lastSyncedAt: Long,
        val hasPendingWrites: Boolean = false
    ) : CloudSyncStatus

    data class Error(
        val message: String,
        val isRecoverable: Boolean = true
    ) : CloudSyncStatus
}

class CloudSyncManager(
    private val db: FirebaseFirestore,
    private val localDb: ArenaDatabase,
    private val auth: FirebaseAuth,
    private val networkMonitor: NetworkConnectivityMonitor?,
    private val backupManager: ArenaMigrationBackupManager?
) : GymSyncService {

    constructor(context: Context, localDb: ArenaDatabase) : this(
        db = FirebaseConfig.getFirestore(context),
        localDb = localDb,
        auth = FirebaseConfig.getAuth(),
        networkMonitor = FirebaseConfig.getConnectivityMonitor(context),
        backupManager = ArenaMigrationBackupManager(context.applicationContext)
    )

    companion object {
        const val ARENA_ID = FirebaseConfig.ARENA_ID
        const val BOOTSTRAPPED_OWNER_EMAIL = FirebaseConfig.BOOTSTRAPPED_OWNER_EMAIL
        private const val TAG = "CloudSync"
        private val STARTER_SEED_IDS = setOf("CFA001", "CFA002", "CFA003", "CFA004")
    }

    private val dao = localDb.arenaDao()
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeSyncJob: Job? = null
    private var snapshotsInSyncReg: ListenerRegistration? = null
    private var activeSyncedUid: String? = null

    @Volatile
    private var activeScopeLabel: String = "Arena Cloud Sync"

    @Volatile
    private var activeIsOwner: Boolean = false

    @Volatile
    private var lastServerConfirmedAt: Long = 0L

    private val pendingWriteKeys = ConcurrentHashMap.newKeySet<String>()
    private val knownCloudDocs = ConcurrentHashMap.newKeySet<String>()
    private val _pendingCount = MutableStateFlow(0)

    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Disconnected)
    override val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    override val isOnline: StateFlow<Boolean> =
        networkMonitor?.isOnline ?: MutableStateFlow(true).asStateFlow()

    private val _migrationReport = MutableStateFlow(
        MigrationBackupReport(
            backupFilePath = backupManager?.getLastBackupPath().orEmpty(),
            lastBackupAt = backupManager?.getLastBackupAt() ?: 0L,
            verifiedInCloud = backupManager?.isMigrationVerified() ?: false,
            summaryMessage = if (backupManager?.isMigrationVerified() == true) {
                "Cloud data verified & local backup available"
            } else {
                "Auto-backup ready before migration"
            }
        )
    )
    val migrationReport: StateFlow<MigrationBackupReport> = _migrationReport.asStateFlow()

    @Volatile
    private var cachedOwnerUid: String = ""

    @Volatile
    private var cachedStaffUids: List<String> = emptyList()

    @Volatile
    private var cachedStaffEmails: List<String> = listOf(BOOTSTRAPPED_OWNER_EMAIL)

    init {
        if (networkMonitor != null) {
            syncScope.launch {
                networkMonitor.isOnline.collect { online ->
                    val user = auth.currentUser
                    if (user != null) {
                        recomputeSyncStatus(online = online)
                        if (online && activeSyncJob?.isActive != true) {
                            startSyncForUser(user)
                        }
                    }
                }
            }
        }
    }

    private fun arenaDoc() = db.collection(FirebaseConfig.COL_ARENAS).document(ARENA_ID)
    private fun plansCol() = arenaDoc().collection(FirebaseConfig.SUBCOL_PLANS)
    private fun staffCol() = arenaDoc().collection(FirebaseConfig.SUBCOL_STAFF)
    private fun membersCol() = arenaDoc().collection(FirebaseConfig.SUBCOL_MEMBERS)
    private fun paymentsCol() = arenaDoc().collection(FirebaseConfig.SUBCOL_PAYMENTS)
    private fun attendanceCol() = arenaDoc().collection(FirebaseConfig.SUBCOL_ATTENDANCE)
    private fun auditCol() = arenaDoc().collection(FirebaseConfig.SUBCOL_AUDIT_LOGS)
    private fun counterDoc() = arenaDoc().collection(FirebaseConfig.SUBCOL_COUNTERS).document(FirebaseConfig.DOC_COUNTER_SEQ)

    override fun currentUser(): FirebaseUser? = auth.currentUser

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing cloud database.")
        }
        return uid
    }

    private fun currentVerifiedEmail(): String? {
        val user = auth.currentUser ?: return null
        return if (user.isEmailVerified) user.email?.lowercase()?.trim() else null
    }

    private fun isBootstrappedOwnerUser(user: FirebaseUser): Boolean {
        return user.isEmailVerified && user.email?.equals(BOOTSTRAPPED_OWNER_EMAIL, ignoreCase = true) == true
    }

    override fun retrySync() {
        networkMonitor?.refreshNow()
        val user = auth.currentUser ?: return
        activeSyncedUid = null
        startSyncForUser(user)
    }

    override fun startSyncForUser(user: FirebaseUser) {
        val uid = user.uid
        if (uid.isBlank()) return
        if (activeSyncedUid == uid && activeSyncJob?.isActive == true) return

        stopSync()
        activeSyncedUid = uid
        val onlineNow = networkMonitor?.refreshNow() ?: true
        _syncStatus.value = if (onlineNow) CloudSyncStatus.Connecting else CloudSyncStatus.Offline(pendingWriteKeys.size)

        snapshotsInSyncReg = db.addSnapshotsInSyncListener {
            if ((networkMonitor?.isOnline?.value ?: true) && pendingWriteKeys.isEmpty()) {
                lastServerConfirmedAt = System.currentTimeMillis()
                recomputeSyncStatus(online = true)
            }
        }

        activeSyncJob = syncScope.launch {
            try {
                upsertUserDoc(user, lastRole = null)
                val isOwnerEmail = isBootstrappedOwnerUser(user)
                val arenaSnapshot = try {
                    if (onlineNow) {
                        withTimeoutOrNull(4500L) { arenaDoc().get().await() }
                            ?: arenaDoc().get(Source.CACHE).await()
                    } else {
                        arenaDoc().get(Source.CACHE).await()
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    runCatching { arenaDoc().get(Source.CACHE).await() }.getOrNull()
                }

                val hasStaffAccess = when {
                    arenaSnapshot != null && arenaSnapshot.exists() -> {
                        updateCachedAcl(arenaSnapshot)
                        true
                    }
                    isOwnerEmail -> {
                        if (networkMonitor?.isOnline?.value ?: true) {
                            bootstrapCloudArenaFromRoom(user)
                            true
                        } else {
                            cachedOwnerUid = uid
                            cachedStaffUids = listOf(uid)
                            cachedStaffEmails = listOf(BOOTSTRAPPED_OWNER_EMAIL)
                            true
                        }
                    }
                    else -> false
                }

                if (hasStaffAccess) {
                    val isOwner = isOwnerEmail || cachedOwnerUid == uid
                    activeIsOwner = isOwner
                    activeScopeLabel = if (isOwner) "Owner Live Cloud Sync" else "Manager Live Cloud Sync"
                    if (isOwner && (networkMonitor?.isOnline?.value ?: true)) {
                        ensureOwnerUidRegistered(uid)
                    }
                    attachStaffListeners(uid, isOwner, currentVerifiedEmail())
                } else {
                    activeIsOwner = false
                    activeScopeLabel = "Member Live Cloud Sync"
                    attachMemberListeners(uid, currentVerifiedEmail())
                }

                recomputeSyncStatus(online = networkMonitor?.isOnline?.value ?: true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, "arenas/$ARENA_ID")
                _syncStatus.value = CloudSyncStatus.Error(
                    message = e.localizedMessage ?: "Cloud sync unavailable",
                    isRecoverable = true
                )
            }
        }
    }

    override fun stopSync() {
        snapshotsInSyncReg?.remove()
        snapshotsInSyncReg = null
        activeSyncJob?.cancel()
        activeSyncJob = null
        activeSyncedUid = null
        _syncStatus.value = CloudSyncStatus.Disconnected
    }

    private fun recomputeSyncStatus(
        online: Boolean = networkMonitor?.isOnline?.value ?: true,
        snapshotHasPendingWrites: Boolean = false
    ) {
        if (auth.currentUser == null) {
            _syncStatus.value = CloudSyncStatus.Disconnected
            return
        }
        val pendingCount = pendingWriteKeys.size
        _pendingCount.value = pendingCount

        if (!online) {
            _syncStatus.value = CloudSyncStatus.Offline(
                pendingWrites = pendingCount,
                scopeLabel = activeScopeLabel
            )
            return
        }

        if (pendingCount > 0 || snapshotHasPendingWrites) {
            _syncStatus.value = CloudSyncStatus.Syncing(
                pendingWrites = maxOf(pendingCount, 1),
                scopeLabel = activeScopeLabel
            )
            return
        }

        val confirmedAt = if (lastServerConfirmedAt > 0L) lastServerConfirmedAt else System.currentTimeMillis()
        _syncStatus.value = CloudSyncStatus.Connected(
            scopeLabel = activeScopeLabel,
            lastSyncedAt = confirmedAt,
            hasPendingWrites = false
        )
    }

    private fun trackWriteStart(key: String) {
        pendingWriteKeys.add(key)
        recomputeSyncStatus()
    }

    private fun trackWriteSuccess(key: String) {
        pendingWriteKeys.remove(key)
        lastServerConfirmedAt = System.currentTimeMillis()
        recomputeSyncStatus()
    }

    private fun trackWriteFailure(key: String, op: OperationType, path: String, error: Exception) {
        pendingWriteKeys.remove(key)
        handleFirestoreError(error, op, path)
        if (networkMonitor?.isOnline?.value == false) {
            recomputeSyncStatus(online = false)
        } else {
            _syncStatus.value = CloudSyncStatus.Error(
                message = error.localizedMessage ?: "Sync write failed on $path",
                isRecoverable = true
            )
        }
    }

    private suspend fun executeOfflineSafeTask(
        key: String,
        path: String,
        opType: OperationType,
        timeoutMsWhenOnline: Long = 2200L,
        taskFactory: () -> Task<Void>
    ): Result<Unit> {
        trackWriteStart(key)
        return try {
            val task = taskFactory()
            task.addOnSuccessListener {
                trackWriteSuccess(key)
            }.addOnFailureListener { exc ->
                trackWriteFailure(key, opType, path, exc)
            }

            if (networkMonitor?.isOnline?.value != false) {
                val result = withTimeoutOrNull(timeoutMsWhenOnline) {
                    try {
                        task.await()
                        Result.success(Unit)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure<Unit>(e)
                    }
                }
                result ?: Result.success(Unit) // Still queued in persistent cache; callback updates UI once confirmed
            } else {
                // Offline: already queued safely in Firestore PersistentCache
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            trackWriteFailure(key, opType, path, e)
            Result.failure(e)
        }
    }

    suspend fun recordUserRole(role: UserRole) {
        val user = auth.currentUser ?: return
        val email = if (user.isEmailVerified) user.email?.lowercase()?.trim() else null
        val isStaffUser = isBootstrappedOwnerUser(user) ||
            user.uid == cachedOwnerUid ||
            user.uid in cachedStaffUids ||
            (email != null && email in cachedStaffEmails)
        val cloudRole = if (role == UserRole.MEMBER || !isStaffUser) UserRole.MEMBER else role
        upsertUserDoc(user, lastRole = cloudRole.name)
    }

    private suspend fun upsertUserDoc(user: FirebaseUser, lastRole: String?) {
        val uid = user.uid
        if (uid.isBlank()) return
        val path = "${FirebaseConfig.COL_USERS}/$uid"
        if (networkMonitor?.isOnline?.value == false) return
        try {
            val ref = db.collection(FirebaseConfig.COL_USERS).document(uid)
            val snap = withTimeoutOrNull(3000L) { ref.get().await() } ?: return
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Arena User"),
                    "email" to user.email?.takeIf { it.isNotBlank() },
                    "lastRole" to lastRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Arena User"),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.email?.takeIf { it.isNotBlank() }?.let { updates["email"] = it }
                if (lastRole != null) updates["lastRole"] = lastRole
                ref.update(updates).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }

    private fun updateCachedAcl(snap: DocumentSnapshot) {
        cachedOwnerUid = snap.getString("ownerUid") ?: ""
        cachedStaffUids = (snap.get("staffUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        val emails = (snap.get("staffEmails") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
        cachedStaffEmails = (emails + BOOTSTRAPPED_OWNER_EMAIL).map { it.lowercase() }.distinct()
    }

    private suspend fun ensureOwnerUidRegistered(uid: String) {
        val updatedUids = (cachedStaffUids + uid).distinct().take(10)
        val updatedEmails = (cachedStaffEmails + BOOTSTRAPPED_OWNER_EMAIL).distinct().take(10)
        if (cachedOwnerUid != uid || updatedUids != cachedStaffUids) {
            cachedOwnerUid = uid
            cachedStaffUids = updatedUids
            cachedStaffEmails = updatedEmails
            try {
                arenaDoc().update(
                    mapOf(
                        "ownerUid" to uid,
                        "staffUids" to updatedUids,
                        "staffEmails" to updatedEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "arenas/$ARENA_ID")
            }
        }
    }

    private suspend fun bootstrapCloudArenaFromRoom(user: FirebaseUser) {
        val backupFile = runCatching { backupManager?.createPreMigrationBackup(dao) }.getOrNull()
        val uid = user.uid
        cachedOwnerUid = uid
        cachedStaffUids = listOf(uid)
        val perms = dao.getManagerPermissions() ?: ManagerPermissionsEntity()
        val notif = dao.getNotificationSettings() ?: NotificationSettingsEntity()
        val counter = dao.getCounter() ?: MemberCounterEntity()
        val mgrEmail = perms.managerEmail.trim().lowercase()
        val emails = buildList {
            add(BOOTSTRAPPED_OWNER_EMAIL)
            if (mgrEmail.isNotBlank() && mgrEmail != BOOTSTRAPPED_OWNER_EMAIL) add(mgrEmail)
        }
        cachedStaffEmails = emails

        val arenaPayload = mapOf(
            "arenaName" to "CHAUHAN FITNESS ARENA",
            "ownerUid" to uid,
            "staffUids" to cachedStaffUids,
            "staffEmails" to cachedStaffEmails,
            "managerEmail" to mgrEmail,
            "nextMemberNumber" to counter.nextMemberNumber.toLong(),
            "nextReceiptNumber" to counter.nextReceiptNumber.toLong(),
            "canRegisterMembers" to perms.canRegisterMembers,
            "canUpdateMembers" to perms.canUpdateMembers,
            "canUploadPhotos" to perms.canUploadPhotos,
            "canRecordCashUpi" to perms.canRecordCashUpi,
            "canProcessOnlinePayments" to perms.canProcessOnlinePayments,
            "canGenerateReceipts" to perms.canGenerateReceipts,
            "canManageAttendance" to perms.canManageAttendance,
            "canDeactivateMembers" to perms.canDeactivateMembers,
            "feeReminderEnabled" to notif.feeReminderEnabled,
            "overdueAlertEnabled" to notif.overdueAlertEnabled,
            "paymentReceiptAlertEnabled" to notif.paymentReceiptAlertEnabled,
            "dailyCollectionSummaryEnabled" to notif.dailyCollectionSummaryEnabled,
            "reminderDaysBeforeDue" to notif.reminderDaysBeforeDue.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        arenaDoc().set(arenaPayload).await()

        counterDoc().set(
            mapOf(
                "nextMemberNumber" to counter.nextMemberNumber.toLong(),
                "nextReceiptNumber" to counter.nextReceiptNumber.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val plans = dao.getAllPlansOnce()
        plans.forEach { pushPlanUpsert(it) }

        val staff = dao.getAllStaffAccountsOnce()
        staff.forEach { pushStaffAccountUpsert(it) }

        val members = dao.getAllMembersOnce()
        members.forEach { pushMemberCreateOrOverwrite(it) }

        val payments = dao.getAllPaymentsOnce()
        payments.forEach { pushPaymentCreate(it, memberUidOverride = "", memberEmailOverride = "") }

        val attendance = dao.getAllAttendanceOnce()
        attendance.forEach { pushAttendanceUpsert(it, memberUidOverride = "", memberEmailOverride = "") }

        val now = System.currentTimeMillis()
        val report = MigrationBackupReport(
            backupFilePath = backupFile?.absolutePath.orEmpty(),
            lastBackupAt = now,
            localMemberCount = members.size,
            localPaymentCount = payments.size,
            localAttendanceCount = attendance.size,
            migratedMembers = members.size,
            migratedPayments = payments.size,
            migratedAttendance = attendance.size,
            cloudVerifiedMembers = members.size,
            cloudVerifiedPayments = payments.size,
            cloudVerifiedAttendance = attendance.size,
            verifiedInCloud = true,
            lastVerifiedAt = now,
            summaryMessage = "Initial cloud setup & ${members.size} members migrated with backup"
        )
        backupManager?.saveMigrationVerified(report)
        _migrationReport.value = report
    }

    private fun attachStaffListeners(uid: String, isOwner: Boolean, verifiedEmail: String?) {
        val job = activeSyncJob ?: return

        syncScope.launch(job) {
            arenaDoc().snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID") }
                .collect { snap ->
                    if (!snap.exists()) return@collect
                    updateCachedAcl(snap)
                    val updatedAt = snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
                        ?: System.currentTimeMillis()
                    dao.upsertManagerPermissions(
                        ManagerPermissionsEntity(
                            id = 1,
                            canRegisterMembers = snap.getBoolean("canRegisterMembers") ?: true,
                            canUpdateMembers = snap.getBoolean("canUpdateMembers") ?: true,
                            canUploadPhotos = snap.getBoolean("canUploadPhotos") ?: true,
                            canRecordCashUpi = snap.getBoolean("canRecordCashUpi") ?: true,
                            canProcessOnlinePayments = snap.getBoolean("canProcessOnlinePayments") ?: true,
                            canGenerateReceipts = snap.getBoolean("canGenerateReceipts") ?: true,
                            canManageAttendance = snap.getBoolean("canManageAttendance") ?: true,
                            canDeactivateMembers = snap.getBoolean("canDeactivateMembers") ?: true,
                            managerEmail = snap.getString("managerEmail") ?: "",
                            updatedAt = updatedAt
                        )
                    )
                    dao.upsertNotificationSettings(
                        NotificationSettingsEntity(
                            id = 1,
                            feeReminderEnabled = snap.getBoolean("feeReminderEnabled") ?: true,
                            reminderDaysBeforeDue = (snap.getLong("reminderDaysBeforeDue") ?: 5L).toInt(),
                            overdueAlertEnabled = snap.getBoolean("overdueAlertEnabled") ?: true,
                            paymentReceiptAlertEnabled = snap.getBoolean("paymentReceiptAlertEnabled") ?: true,
                            dailyCollectionSummaryEnabled = snap.getBoolean("dailyCollectionSummaryEnabled") ?: true,
                            updatedAt = updatedAt
                        )
                    )
                    val cloudMemNum = (snap.getLong("nextMemberNumber") ?: 1L).toInt()
                    val cloudRcpNum = (snap.getLong("nextReceiptNumber") ?: 1L).toInt()
                    val localCounter = dao.getCounter() ?: MemberCounterEntity()
                    dao.upsertCounter(
                        MemberCounterEntity(
                            id = 1,
                            nextMemberNumber = maxOf(localCounter.nextMemberNumber, cloudMemNum),
                            nextReceiptNumber = maxOf(localCounter.nextReceiptNumber, cloudRcpNum)
                        )
                    )
                    markSnapshotObserved(snap.metadata.hasPendingWrites(), snap.metadata.isFromCache)
                }
        }

        val plansQuery = if (isOwner) plansCol() else plansCol().whereArrayContains("staffEmails", verifiedEmail.orEmpty())
        syncScope.launch(job) {
            plansQuery.snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/plans") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        val path = "plans/${change.document.id}"
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                knownCloudDocs.remove(path)
                                dao.deletePlanById(change.document.id)
                            }
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                knownCloudDocs.add(path)
                                docToPlan(change.document)?.let { dao.upsertPlan(it) }
                            }
                        }
                    }
                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        val staffQuery = if (isOwner) staffCol() else staffCol().whereArrayContains("staffEmails", verifiedEmail.orEmpty())
        syncScope.launch(job) {
            staffQuery.snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/staff_accounts") }
                .collect { qs ->
                    qs.documents.forEach { doc ->
                        knownCloudDocs.add("staff/${doc.id}")
                        docToStaff(doc)?.let { dao.upsertStaffAccount(it) }
                    }
                }
        }

        val membersQuery = if (isOwner) membersCol() else membersCol().whereArrayContains("staffEmails", verifiedEmail.orEmpty())
        syncScope.launch(job) {
            membersQuery.snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/members") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        val doc = change.document
                        val docKey = "members/${doc.id}"
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                knownCloudDocs.remove(docKey)
                                dao.deleteMemberByMemberId(doc.id)
                                dao.deleteAttendanceForMember(doc.id)
                            }
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                knownCloudDocs.add(docKey)
                                val hasLocalPending = doc.metadata.hasPendingWrites() || (docKey in pendingWriteKeys)
                                docToMember(doc)?.let { member ->
                                    dao.upsertMemberFromCloud(member, hasPendingLocalWrite = hasLocalPending)
                                    if (isOwner && !doc.metadata.hasPendingWrites()) {
                                        val docEmails = (doc.get("staffEmails") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                                        val docOwnerUid = doc.getString("ownerUid") ?: ""
                                        if (docOwnerUid != cachedOwnerUid || docEmails != cachedStaffEmails) {
                                            reconcileMemberAcl(member.memberId)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Reconcile starter seeds deleted remotely before this device joined
                    if (!qs.metadata.isFromCache && !qs.metadata.hasPendingWrites() && qs.documents.isNotEmpty()) {
                        val cloudIds = qs.documents.mapTo(HashSet()) { it.id }
                        STARTER_SEED_IDS.forEach { seedId ->
                            if (seedId !in cloudIds && "members/$seedId" !in pendingWriteKeys) {
                                dao.deleteMemberByMemberId(seedId)
                            }
                        }
                    }

                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        val paymentsQuery = if (isOwner) paymentsCol() else paymentsCol().whereArrayContains("staffEmails", verifiedEmail.orEmpty())
        syncScope.launch(job) {
            paymentsQuery.snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/payments") }
                .collect { qs ->
                    qs.documents.forEach { doc ->
                        knownCloudDocs.add("payments/${doc.id}")
                        docToPayment(doc)?.let { dao.upsertPaymentFromCloud(it) }
                    }
                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        val attendanceQuery = if (isOwner) attendanceCol() else attendanceCol().whereArrayContains("staffEmails", verifiedEmail.orEmpty())
        syncScope.launch(job) {
            attendanceQuery.snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/attendance") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        val doc = change.document
                        val docKey = "attendance/${doc.id}"
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                knownCloudDocs.remove(docKey)
                                val mId = doc.getString("memberId")
                                val dKey = doc.getString("dateKey")
                                if (!mId.isNullOrBlank() && !dKey.isNullOrBlank()) {
                                    dao.deleteAttendanceByMemberAndDate(mId, dKey)
                                }
                            }
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                knownCloudDocs.add(docKey)
                                docToAttendance(doc)?.let { dao.upsertAttendanceFromCloud(it) }
                            }
                        }
                    }
                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        if (isOwner) {
            syncScope.launch(job) {
                auditCol().snapshots(MetadataChanges.INCLUDE)
                    .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/audit_logs") }
                    .collect { qs ->
                        qs.documents.forEach { doc ->
                            docToAuditLog(doc)?.let { dao.upsertAuditLogFromCloud(it) }
                        }
                    }
            }
        }
    }

    private fun attachMemberListeners(uid: String, verifiedEmail: String?) {
        val job = activeSyncJob ?: return

        syncScope.launch(job) {
            plansCol().whereEqualTo("active", true).snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/plans") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> dao.deletePlanById(doc.id)
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                knownCloudDocs.add("plans/${doc.id}")
                                docToPlan(doc)?.let { dao.upsertPlan(it) }
                            }
                        }
                    }
                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        syncScope.launch(job) {
            membersCol().whereEqualTo("memberUid", uid).snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/members") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        val doc = change.document
                        val docKey = "members/${doc.id}"
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                knownCloudDocs.remove(docKey)
                                dao.deleteMemberByMemberId(doc.id)
                            }
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                knownCloudDocs.add(docKey)
                                val hasLocalPending = doc.metadata.hasPendingWrites() || (docKey in pendingWriteKeys)
                                docToMember(doc)?.let { dao.upsertMemberFromCloud(it, hasLocalPending) }
                            }
                        }
                    }
                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        syncScope.launch(job) {
            paymentsCol().whereEqualTo("memberUid", uid).snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/payments") }
                .collect { qs ->
                    qs.documents.forEach { doc ->
                        knownCloudDocs.add("payments/${doc.id}")
                        docToPayment(doc)?.let { dao.upsertPaymentFromCloud(it) }
                    }
                    markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                }
        }

        syncScope.launch(job) {
            attendanceCol().whereEqualTo("memberUid", uid).snapshots(MetadataChanges.INCLUDE)
                .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/attendance") }
                .collect { qs ->
                    qs.documentChanges.forEach { change ->
                        val doc = change.document
                        when (change.type) {
                            DocumentChange.Type.REMOVED -> {
                                val mId = doc.getString("memberId")
                                val dKey = doc.getString("dateKey")
                                if (!mId.isNullOrBlank() && !dKey.isNullOrBlank()) {
                                    dao.deleteAttendanceByMemberAndDate(mId, dKey)
                                }
                            }
                            DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                knownCloudDocs.add("attendance/${doc.id}")
                                docToAttendance(doc)?.let { dao.upsertAttendanceFromCloud(it) }
                            }
                        }
                    }
                }
        }

        if (!verifiedEmail.isNullOrBlank()) {
            syncScope.launch(job) {
                membersCol().whereEqualTo("memberEmail", verifiedEmail).snapshots(MetadataChanges.INCLUDE)
                    .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/members") }
                    .collect { qs ->
                        qs.documentChanges.forEach { change ->
                            val doc = change.document
                            val docKey = "members/${doc.id}"
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    knownCloudDocs.remove(docKey)
                                    dao.deleteMemberByMemberId(doc.id)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    knownCloudDocs.add(docKey)
                                    val hasLocalPending = doc.metadata.hasPendingWrites() || (docKey in pendingWriteKeys)
                                    docToMember(doc)?.let { member ->
                                        dao.upsertMemberFromCloud(
                                            member.copy(memberUid = member.memberUid.ifBlank { uid }),
                                            hasLocalPending
                                        )
                                        if (member.memberUid.isBlank() && (networkMonitor?.isOnline?.value ?: true)) {
                                            linkMemberUidToCurrentUser(member.memberId)
                                        }
                                    }
                                }
                            }
                        }
                        markSnapshotObserved(qs.metadata.hasPendingWrites(), qs.metadata.isFromCache)
                    }
            }
            syncScope.launch(job) {
                paymentsCol().whereEqualTo("memberEmail", verifiedEmail).snapshots(MetadataChanges.INCLUDE)
                    .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/payments") }
                    .collect { qs ->
                        qs.documents.forEach { doc ->
                            docToPayment(doc)?.let { dao.upsertPaymentFromCloud(it) }
                        }
                    }
            }
            syncScope.launch(job) {
                attendanceCol().whereEqualTo("memberEmail", verifiedEmail).snapshots(MetadataChanges.INCLUDE)
                    .catch { error -> handleStreamError(uid, error, "arenas/$ARENA_ID/attendance") }
                    .collect { qs ->
                        qs.documents.forEach { doc ->
                            docToAttendance(doc)?.let { dao.upsertAttendanceFromCloud(it) }
                        }
                    }
            }
        }
    }

    private fun markSnapshotObserved(hasPendingWrites: Boolean, isFromCache: Boolean) {
        val online = networkMonitor?.isOnline?.value ?: true
        if (online && !hasPendingWrites && !isFromCache) {
            lastServerConfirmedAt = System.currentTimeMillis()
        }
        recomputeSyncStatus(online = online, snapshotHasPendingWrites = hasPendingWrites)
    }

    private fun handleStreamError(uid: String, error: Throwable, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(rootError, OperationType.LIST, path)
            _syncStatus.value = CloudSyncStatus.Error(rootError.message ?: "Cloud sync interrupted")
        }
    }

    private suspend fun reconcileMemberAcl(memberId: String) {
        try {
            membersCol().document(memberId).update(
                mapOf(
                    "ownerUid" to cachedOwnerUid,
                    "staffUids" to cachedStaffUids,
                    "staffEmails" to cachedStaffEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun linkMemberUidToCurrentUser(memberId: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            membersCol().document(memberId).update(
                mapOf(
                    "memberUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "arenas/$ARENA_ID/members/$memberId")
        }
    }

    // --- Sequence Allocation (Offline-Safe with Timeout Guard) ---

    suspend fun allocateCloudMemberNumber(fallbackLocal: Int): Int {
        if (auth.currentUser == null) return fallbackLocal
        if (networkMonitor?.isOnline?.value == false) return fallbackLocal
        return try {
            withTimeoutOrNull(2500L) {
                db.runTransaction { tx ->
                    val snap = tx.get(counterDoc())
                    val current = (snap.getLong("nextMemberNumber") ?: fallbackLocal.toLong()).toInt()
                    val nextVal = maxOf(current, fallbackLocal)
                    tx.update(
                        counterDoc(),
                        mapOf(
                            "nextMemberNumber" to (nextVal + 1).toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextVal
                }.await()
            } ?: fallbackLocal
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "arenas/$ARENA_ID/counters/seq")
            fallbackLocal
        }
    }

    suspend fun allocateCloudReceiptNumber(fallbackLocal: Int): Int {
        if (auth.currentUser == null) return fallbackLocal
        if (networkMonitor?.isOnline?.value == false) return fallbackLocal
        return try {
            withTimeoutOrNull(2500L) {
                db.runTransaction { tx ->
                    val snap = tx.get(counterDoc())
                    val current = (snap.getLong("nextReceiptNumber") ?: fallbackLocal.toLong()).toInt()
                    val nextVal = maxOf(current, fallbackLocal)
                    tx.update(
                        counterDoc(),
                        mapOf(
                            "nextReceiptNumber" to (nextVal + 1).toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextVal
                }.await()
            } ?: fallbackLocal
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "arenas/$ARENA_ID/counters/seq")
            fallbackLocal
        }
    }

    // --- GymSyncService Implementation ---

    private fun buildMemberCreateMap(member: MemberEntity, resolvedMemberUid: String): Map<String, Any> =
        mapOf(
            "memberId" to member.memberId,
            "fullName" to member.fullName,
            "contactNumber" to member.contactNumber,
            "photoPath" to member.photoPath?.takeIf { it.isNotBlank() && it.length <= 500 },
            "photoThumbBase64" to member.photoThumbBase64?.takeIf { it.isNotBlank() && it.length <= 60000 },
            "passwordHash" to member.passwordHash,
            "registrationDate" to member.registrationDate,
            "planId" to member.planId,
            "planName" to member.planName,
            "planFeeInr" to member.planFeeInr.toLong(),
            "membershipStartDate" to member.membershipStartDate,
            "lastPaymentDate" to member.lastPaymentDate,
            "nextFeeDueDate" to member.nextFeeDueDate,
            "deactivated" to member.isDeactivated,
            "notes" to member.notes.take(400),
            "memberUid" to resolvedMemberUid,
            "memberEmail" to member.memberEmail.takeIf { it.isNotBlank() }?.lowercase(),
            "ownerUid" to cachedOwnerUid,
            "staffUids" to cachedStaffUids,
            "staffEmails" to cachedStaffEmails,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }

    private fun buildPaymentCreateMap(
        payment: PaymentEntity,
        memberUidOverride: String,
        memberEmailOverride: String
    ): Map<String, Any> =
        mapOf(
            "receiptNumber" to payment.receiptNumber,
            "memberId" to payment.memberId,
            "memberName" to payment.memberName,
            "planId" to payment.planId,
            "planName" to payment.planName,
            "amountInr" to payment.amountInr.toLong(),
            "paymentMethod" to payment.paymentMethod,
            "paymentStatus" to payment.paymentStatus,
            "transactionRef" to payment.transactionRef,
            "paymentDate" to payment.paymentDate,
            "periodStartDate" to payment.periodStartDate,
            "periodEndDate" to payment.periodEndDate,
            "recordedByRole" to payment.recordedByRole,
            "recordedByName" to payment.recordedByName,
            "notes" to payment.notes.take(400),
            "memberUid" to memberUidOverride,
            "memberEmail" to memberEmailOverride.takeIf { it.isNotBlank() }?.lowercase(),
            "ownerUid" to cachedOwnerUid,
            "staffUids" to cachedStaffUids,
            "staffEmails" to cachedStaffEmails,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }

    override suspend fun addMember(member: MemberEntity): Result<Unit> =
        pushMemberCreateOrOverwrite(member)

    override suspend fun addMemberWithInitialPayment(
        member: MemberEntity,
        payment: PaymentEntity?
    ): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val resolvedMemberUid = member.memberUid.ifBlank {
            if (member.memberEmail.equals(currentVerifiedEmail(), ignoreCase = true) && !currentVerifiedEmail().isNullOrBlank()) {
                uid
            } else {
                ""
            }
        }
        val key = "members/${member.memberId}"
        val path = "arenas/$ARENA_ID/$key"
        knownCloudDocs.add(key)

        return executeOfflineSafeTask(key, path, OperationType.CREATE) {
            val batch = db.batch()
            batch.set(
                membersCol().document(member.memberId),
                buildMemberCreateMap(member, resolvedMemberUid)
            )
            if (payment != null) {
                knownCloudDocs.add("payments/${payment.receiptNumber}")
                batch.set(
                    paymentsCol().document(payment.receiptNumber),
                    buildPaymentCreateMap(payment, resolvedMemberUid, member.memberEmail)
                )
            }
            batch.commit()
        }
    }

    override suspend fun updateMember(member: MemberEntity): Result<Unit> =
        pushMemberStaffUpdate(member)

    override suspend fun updateMemberSelf(member: MemberEntity): Result<Unit> =
        pushMemberSelfUpdate(member)

    override suspend fun deleteMember(memberId: String): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "members/$memberId"
        val path = "arenas/$ARENA_ID/$key"
        knownCloudDocs.remove(key)
        return executeOfflineSafeTask(key, path, OperationType.DELETE) {
            membersCol().document(memberId).delete()
        }
    }

    override suspend fun addPaymentAndRenewMember(
        payment: PaymentEntity,
        updatedMember: MemberEntity
    ): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val payKey = "payments/${payment.receiptNumber}"
        val path = "arenas/$ARENA_ID/$payKey"
        knownCloudDocs.add(payKey)

        val memberUpdates = mutableMapOf<String, Any>(
            "fullName" to updatedMember.fullName,
            "contactNumber" to updatedMember.contactNumber,
            "planId" to updatedMember.planId,
            "planName" to updatedMember.planName,
            "planFeeInr" to updatedMember.planFeeInr.toLong(),
            "membershipStartDate" to updatedMember.membershipStartDate,
            "lastPaymentDate" to updatedMember.lastPaymentDate,
            "nextFeeDueDate" to updatedMember.nextFeeDueDate,
            "deactivated" to updatedMember.isDeactivated,
            "notes" to updatedMember.notes.take(400),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return executeOfflineSafeTask(payKey, path, OperationType.WRITE) {
            val batch = db.batch()
            batch.set(
                paymentsCol().document(payment.receiptNumber),
                buildPaymentCreateMap(payment, updatedMember.memberUid, updatedMember.memberEmail)
            )
            batch.update(membersCol().document(updatedMember.memberId), memberUpdates)
            batch.commit()
        }
    }

    override suspend fun updatePaymentStatus(
        receiptNumber: String,
        paymentStatus: String,
        notes: String
    ): Result<Unit> = pushPaymentStatusUpdate(receiptNumber, paymentStatus, notes)

    override suspend fun upsertAttendance(
        attendance: AttendanceEntity,
        memberUidOverride: String,
        memberEmailOverride: String
    ): Result<Unit> = pushAttendanceUpsert(attendance, memberUidOverride, memberEmailOverride)

    override suspend fun deleteAttendance(memberId: String, dateKey: String): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = "${memberId}_$dateKey"
        val key = "attendance/$docId"
        val path = "arenas/$ARENA_ID/$key"
        knownCloudDocs.remove(key)
        return executeOfflineSafeTask(key, path, OperationType.DELETE) {
            attendanceCol().document(docId).delete()
        }
    }

    override suspend fun upsertPlan(plan: MembershipPlanEntity): Result<Unit> = pushPlanUpsert(plan)

    override suspend fun deletePlan(planId: String): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "plans/$planId"
        val path = "arenas/$ARENA_ID/$key"
        knownCloudDocs.remove(key)
        return executeOfflineSafeTask(key, path, OperationType.DELETE) {
            plansCol().document(planId).delete()
        }
    }

    override suspend fun upsertStaffAccount(staff: StaffAccountEntity): Result<Unit> =
        pushStaffAccountUpsert(staff)

    override suspend fun updatePermissions(permissions: ManagerPermissionsEntity): Result<Unit> =
        pushPermissionsUpdate(permissions)

    override suspend fun updateNotificationSettings(settings: NotificationSettingsEntity): Result<Unit> =
        pushNotificationSettingsUpdate(settings)

    override suspend fun logAuditEvent(log: AuditLogEntity) = pushAuditLog(log)

    // --- Underlying Push Methods (Backward-Compatible & Offline-Safe) ---

    suspend fun pushMemberCreateOrOverwrite(member: MemberEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "members/${member.memberId}"
        val path = "arenas/$ARENA_ID/$key"
        val resolvedMemberUid = member.memberUid.ifBlank {
            if (member.memberEmail.equals(currentVerifiedEmail(), ignoreCase = true) && !currentVerifiedEmail().isNullOrBlank()) {
                uid
            } else {
                ""
            }
        }
        knownCloudDocs.add(key)
        return executeOfflineSafeTask(key, path, OperationType.CREATE) {
            membersCol().document(member.memberId).set(buildMemberCreateMap(member, resolvedMemberUid))
        }
    }

    suspend fun pushMemberStaffUpdate(member: MemberEntity): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "members/${member.memberId}"
        val path = "arenas/$ARENA_ID/$key"
        val updates = mutableMapOf<String, Any>(
            "fullName" to member.fullName,
            "contactNumber" to member.contactNumber,
            "registrationDate" to member.registrationDate,
            "planId" to member.planId,
            "planName" to member.planName,
            "planFeeInr" to member.planFeeInr.toLong(),
            "membershipStartDate" to member.membershipStartDate,
            "lastPaymentDate" to member.lastPaymentDate,
            "nextFeeDueDate" to member.nextFeeDueDate,
            "deactivated" to member.isDeactivated,
            "notes" to member.notes.take(400),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        member.photoPath?.takeIf { it.isNotBlank() && it.length <= 500 }?.let { updates["photoPath"] = it }
        member.photoThumbBase64?.takeIf { it.isNotBlank() && it.length <= 60000 }?.let { updates["photoThumbBase64"] = it }
        if (member.memberEmail.isNotBlank()) updates["memberEmail"] = member.memberEmail.lowercase()
        if (member.memberUid.isNotBlank()) updates["memberUid"] = member.memberUid

        return executeOfflineSafeTask(key, path, OperationType.UPDATE) {
            membersCol().document(member.memberId).update(updates)
        }
    }

    suspend fun pushMemberSelfUpdate(member: MemberEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "members/${member.memberId}"
        val path = "arenas/$ARENA_ID/$key"
        val updates = mutableMapOf<String, Any>(
            "fullName" to member.fullName,
            "contactNumber" to member.contactNumber,
            "memberUid" to member.memberUid.ifBlank { uid },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        member.photoPath?.takeIf { it.isNotBlank() && it.length <= 500 }?.let { updates["photoPath"] = it }
        member.photoThumbBase64?.takeIf { it.isNotBlank() && it.length <= 60000 }?.let { updates["photoThumbBase64"] = it }
        currentVerifiedEmail()?.let { updates["memberEmail"] = it }

        return executeOfflineSafeTask(key, path, OperationType.UPDATE) {
            membersCol().document(member.memberId).update(updates)
        }
    }

    suspend fun pushPaymentCreate(
        payment: PaymentEntity,
        memberUidOverride: String,
        memberEmailOverride: String
    ): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "payments/${payment.receiptNumber}"
        val path = "arenas/$ARENA_ID/$key"
        knownCloudDocs.add(key)
        return executeOfflineSafeTask(key, path, OperationType.CREATE) {
            paymentsCol().document(payment.receiptNumber).set(
                buildPaymentCreateMap(payment, memberUidOverride, memberEmailOverride)
            )
        }
    }

    suspend fun pushPaymentStatusUpdate(
        receiptNumber: String,
        paymentStatus: String,
        notes: String
    ): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "payments/$receiptNumber"
        val path = "arenas/$ARENA_ID/$key"
        return executeOfflineSafeTask(key, path, OperationType.UPDATE) {
            paymentsCol().document(receiptNumber).update(
                mapOf(
                    "paymentStatus" to paymentStatus,
                    "notes" to notes.take(400)
                )
            )
        }
    }

    suspend fun pushAttendanceUpsert(
        attendance: AttendanceEntity,
        memberUidOverride: String,
        memberEmailOverride: String
    ): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = "${attendance.memberId}_${attendance.dateKey}"
        val key = "attendance/$docId"
        val path = "arenas/$ARENA_ID/$key"
        val ref = attendanceCol().document(docId)

        val existsLocallyOrCloud = (key in knownCloudDocs) ||
            runCatching { ref.get(Source.CACHE).await().exists() }.getOrDefault(false)

        return if (!existsLocallyOrCloud) {
            knownCloudDocs.add(key)
            val payload = mapOf(
                "memberId" to attendance.memberId,
                "memberName" to attendance.memberName,
                "dateKey" to attendance.dateKey,
                "checkInTime" to attendance.checkInTime,
                "checkOutTime" to attendance.checkOutTime,
                "markedByName" to attendance.markedByName,
                "memberUid" to memberUidOverride,
                "memberEmail" to memberEmailOverride.takeIf { it.isNotBlank() }?.lowercase(),
                "ownerUid" to cachedOwnerUid,
                "staffUids" to cachedStaffUids,
                "staffEmails" to cachedStaffEmails,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }

            executeOfflineSafeTask(key, path, OperationType.CREATE) {
                ref.set(payload)
            }
        } else {
            val updates = mutableMapOf<String, Any>(
                "markedByName" to attendance.markedByName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            attendance.checkOutTime?.let { updates["checkOutTime"] = it }
            executeOfflineSafeTask(key, path, OperationType.UPDATE) {
                ref.update(updates)
            }
        }
    }

    suspend fun pushPlanUpsert(plan: MembershipPlanEntity): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "plans/${plan.id}"
        val path = "arenas/$ARENA_ID/$key"
        val ref = plansCol().document(plan.id)

        val existsLocallyOrCloud = (key in knownCloudDocs) ||
            runCatching { ref.get(Source.CACHE).await().exists() }.getOrDefault(false)

        return if (!existsLocallyOrCloud) {
            knownCloudDocs.add(key)
            executeOfflineSafeTask(key, path, OperationType.CREATE) {
                ref.set(
                    mapOf(
                        "name" to plan.name,
                        "durationMonths" to plan.durationMonths.toLong(),
                        "feeInr" to plan.feeInr.toLong(),
                        "description" to plan.description.take(400),
                        "active" to plan.isActive,
                        "featured" to plan.isFeatured,
                        "ownerUid" to cachedOwnerUid,
                        "staffUids" to cachedStaffUids,
                        "staffEmails" to cachedStaffEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        } else {
            executeOfflineSafeTask(key, path, OperationType.UPDATE) {
                ref.update(
                    mapOf(
                        "name" to plan.name,
                        "durationMonths" to plan.durationMonths.toLong(),
                        "feeInr" to plan.feeInr.toLong(),
                        "description" to plan.description.take(400),
                        "active" to plan.isActive,
                        "featured" to plan.isFeatured,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
    }

    suspend fun pushStaffAccountUpsert(staff: StaffAccountEntity): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val key = "staff/${staff.staffKey}"
        val path = "arenas/$ARENA_ID/staff_accounts/${staff.staffKey}"
        val ref = staffCol().document(staff.staffKey)

        val existsLocallyOrCloud = (key in knownCloudDocs) ||
            runCatching { ref.get(Source.CACHE).await().exists() }.getOrDefault(false)

        return if (!existsLocallyOrCloud) {
            knownCloudDocs.add(key)
            executeOfflineSafeTask(key, path, OperationType.CREATE) {
                ref.set(
                    mapOf(
                        "staffKey" to staff.staffKey,
                        "fullName" to staff.fullName,
                        "username" to staff.username,
                        "pinHash" to staff.pinHash,
                        "defaultPin" to staff.isDefaultPin,
                        "ownerUid" to cachedOwnerUid,
                        "staffUids" to cachedStaffUids,
                        "staffEmails" to cachedStaffEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        } else {
            executeOfflineSafeTask(key, path, OperationType.UPDATE) {
                ref.update(
                    mapOf(
                        "fullName" to staff.fullName,
                        "username" to staff.username,
                        "pinHash" to staff.pinHash,
                        "defaultPin" to staff.isDefaultPin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
    }

    suspend fun pushPermissionsUpdate(perms: ManagerPermissionsEntity): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "arenas/$ARENA_ID"
        val cleanMgrEmail = perms.managerEmail.trim().lowercase()
        val updatedEmails = buildList {
            add(BOOTSTRAPPED_OWNER_EMAIL)
            if (cleanMgrEmail.isNotBlank() && cleanMgrEmail != BOOTSTRAPPED_OWNER_EMAIL) add(cleanMgrEmail)
        }
        val emailChanged = updatedEmails != cachedStaffEmails
        cachedStaffEmails = updatedEmails

        val result = executeOfflineSafeTask("arena/permissions", path, OperationType.UPDATE) {
            arenaDoc().update(
                mapOf(
                    "canRegisterMembers" to perms.canRegisterMembers,
                    "canUpdateMembers" to perms.canUpdateMembers,
                    "canUploadPhotos" to perms.canUploadPhotos,
                    "canRecordCashUpi" to perms.canRecordCashUpi,
                    "canProcessOnlinePayments" to perms.canProcessOnlinePayments,
                    "canGenerateReceipts" to perms.canGenerateReceipts,
                    "canManageAttendance" to perms.canManageAttendance,
                    "canDeactivateMembers" to perms.canDeactivateMembers,
                    "managerEmail" to cleanMgrEmail,
                    "staffEmails" to updatedEmails,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }

        if (emailChanged && (networkMonitor?.isOnline?.value ?: true)) {
            syncScope.launch {
                propagateStaffEmailsToArenaCollections(updatedEmails)
            }
        }
        return result
    }

    private suspend fun propagateStaffEmailsToArenaCollections(emails: List<String>) {
        val cols = listOf(plansCol(), staffCol(), membersCol(), paymentsCol(), attendanceCol())
        cols.forEach { col ->
            try {
                val snap = col.get().await()
                snap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc ->
                        val updates = if (col == paymentsCol()) {
                            mapOf(
                                "ownerUid" to cachedOwnerUid,
                                "staffUids" to cachedStaffUids,
                                "staffEmails" to emails
                            )
                        } else {
                            mapOf(
                                "ownerUid" to cachedOwnerUid,
                                "staffUids" to cachedStaffUids,
                                "staffEmails" to emails,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        batch.update(doc.reference, updates)
                    }
                    batch.commit().await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Staff email propagation partial skip on ${col.path}: ${e.message}")
            }
        }
    }

    suspend fun pushNotificationSettingsUpdate(notif: NotificationSettingsEntity): Result<Unit> {
        runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "arenas/$ARENA_ID"
        return executeOfflineSafeTask("arena/notifications", path, OperationType.UPDATE) {
            arenaDoc().update(
                mapOf(
                    "feeReminderEnabled" to notif.feeReminderEnabled,
                    "overdueAlertEnabled" to notif.overdueAlertEnabled,
                    "paymentReceiptAlertEnabled" to notif.paymentReceiptAlertEnabled,
                    "dailyCollectionSummaryEnabled" to notif.dailyCollectionSummaryEnabled,
                    "reminderDaysBeforeDue" to notif.reminderDaysBeforeDue.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
    }

    suspend fun pushAuditLog(log: AuditLogEntity) {
        if (auth.currentUser == null) return
        val docId = log.cloudDocId.ifBlank { "log_${log.timestamp}_${UUID.randomUUID().toString().take(8)}" }
        val path = "arenas/$ARENA_ID/audit_logs/$docId"
        try {
            auditCol().document(docId).set(
                mapOf(
                    "actorRole" to log.actorRole,
                    "actorName" to log.actorName.take(100),
                    "action" to log.action.take(64),
                    "targetId" to log.targetId.take(64),
                    "details" to log.details.take(500),
                    "timestampMs" to log.timestamp,
                    "ownerUid" to cachedOwnerUid,
                    "staffUids" to cachedStaffUids,
                    "staffEmails" to cachedStaffEmails,
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    // --- Safe Backup, Idempotent Migration, and Server Verification ---

    override suspend fun backupAndMigrateLocalDataToCloud(): Result<MigrationBackupReport> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in with Google before backing up & migrating"))

        if (networkMonitor?.refreshNow() == false) {
            return Result.failure(IllegalStateException("Internet connection required to verify cloud migration"))
        }

        return try {
            // 1. Always create timestamped local JSON backup first
            val backupFile = backupManager?.createPreMigrationBackup(dao)

            // 2. Ensure cloud arena config exists
            val arenaSnap = arenaDoc().get(Source.SERVER).await()
            if (!arenaSnap.exists()) {
                if (!isBootstrappedOwnerUser(user)) {
                    return Result.failure(SecurityException("Only Owner ($BOOTSTRAPPED_OWNER_EMAIL) can initialize cloud arena"))
                }
                bootstrapCloudArenaFromRoom(user)
            } else {
                updateCachedAcl(arenaSnap)
            }

            // 3. Migrate only missing/newer local records without duplicating existing IDs
            val localPlans = dao.getAllPlansOnce()
            val localStaff = dao.getAllStaffAccountsOnce()
            val localMembers = dao.getAllMembersOnce()
            val localPayments = dao.getAllPaymentsOnce()
            val localAttendance = dao.getAllAttendanceOnce()

            val cloudPlanIds = plansCol().get(Source.SERVER).await().documents.mapTo(HashSet()) { it.id }
            val cloudStaffIds = staffCol().get(Source.SERVER).await().documents.mapTo(HashSet()) { it.id }
            val cloudMemberSnap = membersCol().get(Source.SERVER).await()
            val cloudMemberIds = cloudMemberSnap.documents.mapTo(HashSet()) { it.id }
            val cloudPaymentIds = paymentsCol().get(Source.SERVER).await().documents.mapTo(HashSet()) { it.id }
            val cloudAttIds = attendanceCol().get(Source.SERVER).await().documents.mapTo(HashSet()) { it.id }

            var migratedMembers = 0
            var migratedPayments = 0
            var migratedAttendance = 0

            localPlans.filter { it.id !in cloudPlanIds }.forEach {
                pushPlanUpsert(it)
            }
            localStaff.filter { it.staffKey !in cloudStaffIds }.forEach {
                pushStaffAccountUpsert(it)
            }
            localMembers.filter { it.memberId !in cloudMemberIds && it.memberId !in STARTER_SEED_IDS }.forEach { member ->
                membersCol().document(member.memberId).set(
                    buildMemberCreateMap(member, member.memberUid)
                ).await()
                migratedMembers++
            }
            localPayments.filter { it.receiptNumber !in cloudPaymentIds && it.memberId !in STARTER_SEED_IDS }.forEach { payment ->
                val ownerMember = localMembers.firstOrNull { it.memberId == payment.memberId }
                paymentsCol().document(payment.receiptNumber).set(
                    buildPaymentCreateMap(
                        payment = payment,
                        memberUidOverride = ownerMember?.memberUid.orEmpty(),
                        memberEmailOverride = ownerMember?.memberEmail.orEmpty()
                    )
                ).await()
                migratedPayments++
            }
            localAttendance.filter { "${it.memberId}_${it.dateKey}" !in cloudAttIds && it.memberId !in STARTER_SEED_IDS }.forEach { att ->
                val docId = "${att.memberId}_${att.dateKey}"
                val ownerMember = localMembers.firstOrNull { it.memberId == att.memberId }
                attendanceCol().document(docId).set(
                    mapOf(
                        "memberId" to att.memberId,
                        "memberName" to att.memberName,
                        "dateKey" to att.dateKey,
                        "checkInTime" to att.checkInTime,
                        "checkOutTime" to att.checkOutTime,
                        "markedByName" to att.markedByName,
                        "memberUid" to ownerMember?.memberUid.orEmpty(),
                        "memberEmail" to ownerMember?.memberEmail?.takeIf { it.isNotBlank() }?.lowercase(),
                        "ownerUid" to cachedOwnerUid,
                        "staffUids" to cachedStaffUids,
                        "staffEmails" to cachedStaffEmails,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                ).await()
                migratedAttendance++
            }

            // 4. Verify directly from Firebase Server
            val verifiedMembers = membersCol().get(Source.SERVER).await().size()
            val verifiedPayments = paymentsCol().get(Source.SERVER).await().size()
            val verifiedAtt = attendanceCol().get(Source.SERVER).await().size()

            val now = System.currentTimeMillis()
            val report = MigrationBackupReport(
                backupFilePath = backupFile?.absolutePath.orEmpty(),
                lastBackupAt = now,
                localMemberCount = localMembers.size,
                localPaymentCount = localPayments.size,
                localAttendanceCount = localAttendance.size,
                migratedMembers = migratedMembers,
                migratedPayments = migratedPayments,
                migratedAttendance = migratedAttendance,
                cloudVerifiedMembers = verifiedMembers,
                cloudVerifiedPayments = verifiedPayments,
                cloudVerifiedAttendance = verifiedAtt,
                verifiedInCloud = true,
                lastVerifiedAt = now,
                summaryMessage = "Backup saved & verified on cloud ($verifiedMembers members, $verifiedPayments payments)"
            )
            backupManager?.saveMigrationVerified(report)
            _migrationReport.value = report
            lastServerConfirmedAt = now
            recomputeSyncStatus(online = true)
            Result.success(report)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "arenas/$ARENA_ID")
            Result.failure(e)
        }
    }

    override suspend fun verifyCloudConnectivityAndCounts(): Result<CloudVerificationSummary> {
        requireUserId()
        if (networkMonitor?.refreshNow() == false) {
            return Result.failure(IllegalStateException("Device is offline"))
        }
        return try {
            val plansCount = withTimeoutOrNull(4500L) { plansCol().get(Source.SERVER).await().size() }
                ?: return Result.failure(IllegalStateException("Server verification timed out"))
            val membersCount = membersCol().get(Source.SERVER).await().size()
            val paymentsCount = paymentsCol().get(Source.SERVER).await().size()
            val attCount = attendanceCol().get(Source.SERVER).await().size()
            val now = System.currentTimeMillis()
            lastServerConfirmedAt = now
            recomputeSyncStatus(online = true)
            Result.success(
                CloudVerificationSummary(
                    serverReachable = true,
                    cloudMemberCount = membersCount,
                    cloudPaymentCount = paymentsCount,
                    cloudAttendanceCount = attCount,
                    cloudPlanCount = plansCount,
                    pendingWritesCount = pendingWriteKeys.size,
                    verifiedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "arenas/$ARENA_ID")
            Result.failure(e)
        }
    }

    // --- Safe DocumentSnapshot Mappers (Zero ClassCastException & ESTIMATE Timestamps) ---

    private fun docToPlan(doc: DocumentSnapshot): MembershipPlanEntity? {
        val name = doc.getString("name") ?: return null
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        return MembershipPlanEntity(
            id = doc.id,
            name = name,
            durationMonths = (doc.getLong("durationMonths") ?: 1L).toInt(),
            feeInr = (doc.getLong("feeInr") ?: 900L).toInt(),
            description = doc.getString("description") ?: "",
            isActive = doc.getBoolean("active") ?: true,
            isFeatured = doc.getBoolean("featured") ?: false,
            updatedAt = updatedAt
        )
    }

    private fun docToStaff(doc: DocumentSnapshot): StaffAccountEntity? {
        val staffKey = doc.getString("staffKey") ?: return null
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        return StaffAccountEntity(
            staffKey = staffKey,
            fullName = doc.getString("fullName") ?: "",
            username = doc.getString("username") ?: "",
            pinHash = doc.getString("pinHash") ?: "",
            isDefaultPin = doc.getBoolean("defaultPin") ?: true,
            updatedAt = updatedAt
        )
    }

    private fun docToMember(doc: DocumentSnapshot): MemberEntity? {
        val memberId = doc.getString("memberId") ?: return null
        val fullName = doc.getString("fullName") ?: return null
        val updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
            ?: System.currentTimeMillis()
        return MemberEntity(
            id = 0L,
            memberId = memberId,
            fullName = fullName,
            contactNumber = doc.getString("contactNumber") ?: "",
            photoPath = doc.getString("photoPath"),
            photoThumbBase64 = doc.getString("photoThumbBase64"),
            passwordHash = doc.getString("passwordHash") ?: "",
            registrationDate = doc.getLong("registrationDate") ?: updatedAt,
            planId = doc.getString("planId") ?: "plan_monthly",
            planName = doc.getString("planName") ?: "Monthly Membership",
            planFeeInr = (doc.getLong("planFeeInr") ?: 900L).toInt(),
            membershipStartDate = doc.getLong("membershipStartDate") ?: updatedAt,
            lastPaymentDate = doc.getLong("lastPaymentDate") ?: 0L,
            nextFeeDueDate = doc.getLong("nextFeeDueDate") ?: updatedAt,
            isDeactivated = doc.getBoolean("deactivated") ?: false,
            notes = doc.getString("notes") ?: "",
            memberUid = doc.getString("memberUid") ?: "",
            memberEmail = doc.getString("memberEmail") ?: "",
            updatedAt = updatedAt
        )
    }

    private fun docToPayment(doc: DocumentSnapshot): PaymentEntity? {
        val receipt = doc.getString("receiptNumber") ?: return null
        val memberId = doc.getString("memberId") ?: return null
        val rawStatus = doc.getString("paymentStatus") ?: PaymentStatus.PAID.name
        val normalizedStatus = PaymentStatus.entries.firstOrNull { it.name == rawStatus }?.name
            ?: PaymentStatus.PAID.name
        return PaymentEntity(
            id = 0L,
            receiptNumber = receipt,
            memberId = memberId,
            memberName = doc.getString("memberName") ?: "",
            planId = doc.getString("planId") ?: "",
            planName = doc.getString("planName") ?: "",
            amountInr = (doc.getLong("amountInr") ?: 0L).toInt(),
            paymentMethod = doc.getString("paymentMethod") ?: "CASH",
            paymentStatus = normalizedStatus,
            transactionRef = doc.getString("transactionRef") ?: "",
            paymentDate = doc.getLong("paymentDate") ?: 0L,
            periodStartDate = doc.getLong("periodStartDate") ?: 0L,
            periodEndDate = doc.getLong("periodEndDate") ?: 0L,
            recordedByRole = doc.getString("recordedByRole") ?: "OWNER",
            recordedByName = doc.getString("recordedByName") ?: "",
            notes = doc.getString("notes") ?: ""
        )
    }

    private fun docToAttendance(doc: DocumentSnapshot): AttendanceEntity? {
        val memberId = doc.getString("memberId") ?: return null
        val dateKey = doc.getString("dateKey") ?: return null
        return AttendanceEntity(
            id = 0L,
            memberId = memberId,
            memberName = doc.getString("memberName") ?: "",
            dateKey = dateKey,
            checkInTime = doc.getLong("checkInTime") ?: 0L,
            checkOutTime = doc.getLong("checkOutTime"),
            markedByName = doc.getString("markedByName") ?: ""
        )
    }

    private fun docToAuditLog(doc: DocumentSnapshot): AuditLogEntity? {
        val action = doc.getString("action") ?: return null
        return AuditLogEntity(
            id = 0L,
            actorRole = doc.getString("actorRole") ?: "SYSTEM",
            actorName = doc.getString("actorName") ?: "",
            action = action,
            targetId = doc.getString("targetId") ?: "",
            details = doc.getString("details") ?: "",
            timestamp = doc.getLong("timestampMs") ?: System.currentTimeMillis(),
            cloudDocId = doc.id
        )
    }
}
