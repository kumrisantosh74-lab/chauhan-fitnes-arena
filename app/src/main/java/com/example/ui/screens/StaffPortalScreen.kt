package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.UserRole
import com.example.ui.components.AppQrShareDialog
import com.example.ui.components.CloudSyncStatusPill
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.theme.LocalArenaColors
import com.example.ui.viewmodel.StaffPortalViewModel
import com.example.ui.viewmodel.StaffUiEvent
import com.example.util.ReceiptPdfGenerator
import kotlinx.coroutines.launch

private enum class StaffTab(val label: String, val icon: ImageVector) {
    OVERVIEW("Dashboard", Icons.Rounded.Dashboard),
    MEMBERS("Members", Icons.Rounded.Groups),
    PAYMENTS("Payments", Icons.Rounded.Payments),
    ATTENDANCE("Attendance", Icons.Rounded.HowToReg),
    ADMIN("Admin", Icons.Rounded.AdminPanelSettings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffPortalScreen(
    viewModel: StaffPortalViewModel,
    onSignOut: () -> Unit
) {
    val arenaColors = LocalArenaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val members by viewModel.members.collectAsStateWithLifecycle()
    val plans by viewModel.plans.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val todayAttendance by viewModel.todayAttendance.collectAsStateWithLifecycle()
    val permissions by viewModel.managerPermissions.collectAsStateWithLifecycle()
    val notifications by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val migrationReport by viewModel.migrationReport.collectAsStateWithLifecycle()

    val isOwner = viewModel.session.role == UserRole.OWNER
    val visibleTabs = remember(isOwner) {
        if (isOwner) StaffTab.entries else StaffTab.entries.filter { it != StaffTab.ADMIN }
    }
    var selectedTab by rememberSaveable { mutableStateOf(StaffTab.OVERVIEW) }

    // Modal state
    var showRegisterDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var paymentMemberId by remember { mutableStateOf<String?>(null) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var receiptPreview by remember { mutableStateOf<PaymentEntity?>(null) }
    var editingPlan by remember { mutableStateOf<MembershipPlanEntity?>(null) }
    var showPlanEditor by remember { mutableStateOf(false) }
    var idCardMember by remember { mutableStateOf<MemberEntity?>(null) }
    var showAppQrDialog by remember { mutableStateOf(false) }

    if (idCardMember != null) {
        BackHandler { idCardMember = null }
        DigitalIdCardFullScreen(
            member = idCardMember!!,
            onBack = { idCardMember = null }
        )
        return
    }

    if (selectedTab != StaffTab.OVERVIEW) {
        BackHandler { selectedTab = StaffTab.OVERVIEW }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is StaffUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is StaffUiEvent.PaymentRecorded -> {
                    if (isOwner || permissions.canGenerateReceipts) {
                        receiptPreview = event.payment
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = arenaColors.matteBlack,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                DumbbellStickerBadge(size = 34.dp, useHexCrest = true)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "CHAUHAN FITNESS",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        },
                        actions = {
                            CloudSyncStatusPill(
                                status = syncStatus,
                                onClick = { viewModel.retryCloudSync() }
                            )
                            IconButton(
                                onClick = { showAppQrDialog = true },
                                modifier = Modifier.testTag("staff_app_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "Share App QR",
                                    tint = arenaColors.gymRedBright
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("staff_sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = "Sign Out",
                                    tint = arenaColors.textMuted
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = arenaColors.charcoal
                        )
                    )
                    HorizontalDivider(color = arenaColors.gymRed.copy(alpha = 0.45f), thickness = 1.dp)
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(color = arenaColors.gymRed.copy(alpha = 0.45f), thickness = 1.dp)
                        NavigationBar(
                            containerColor = arenaColors.charcoal,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            visibleTabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    modifier = Modifier.testTag("staff_nav_${tab.name.lowercase()}"),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = arenaColors.gymRedBright,
                                        unselectedIconColor = arenaColors.textMuted,
                                        unselectedTextColor = arenaColors.textMuted,
                                        indicatorColor = arenaColors.gymRed
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(arenaColors.matteBlack)
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = arenaColors.charcoal) {
                        Spacer(modifier = Modifier.height(8.dp))
                        visibleTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = arenaColors.gymRedBright,
                                    unselectedIconColor = arenaColors.textMuted,
                                    unselectedTextColor = arenaColors.textMuted,
                                    indicatorColor = arenaColors.gymRed
                                )
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxSize()
                            .background(arenaColors.gymRed.copy(alpha = 0.35f))
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        StaffTab.OVERVIEW -> StaffOverviewTab(
                            role = viewModel.session.role,
                            displayName = viewModel.session.displayName,
                            analytics = analytics,
                            members = members,
                            permissions = permissions,
                            syncStatus = syncStatus,
                            onAddMemberClick = { showRegisterDialog = true },
                            onCollectPaymentClick = { mId ->
                                paymentMemberId = mId
                                showPaymentDialog = true
                            },
                            onCheckInTabClick = { selectedTab = StaffTab.ATTENDANCE },
                            onOpenMemberDetail = { editingMember = it },
                            onRetrySync = { viewModel.retryCloudSync() }
                        )

                        StaffTab.MEMBERS -> MembersManagementTab(
                            role = viewModel.session.role,
                            members = members,
                            permissions = permissions,
                            onAddMemberClick = { showRegisterDialog = true },
                            onSelectMember = { editingMember = it },
                            onCollectFeeClick = { member ->
                                paymentMemberId = member.memberId
                                showPaymentDialog = true
                            },
                            onQuickCheckInClick = { member ->
                                viewModel.toggleAttendanceToday(member.memberId)
                            }
                        )

                        StaffTab.PAYMENTS -> PaymentsAndDuesTab(
                            role = viewModel.session.role,
                            analytics = analytics,
                            payments = payments,
                            permissions = permissions,
                            onRecordPaymentClick = {
                                paymentMemberId = null
                                showPaymentDialog = true
                            },
                            onViewReceipt = { receiptPreview = it }
                        )

                        StaffTab.ATTENDANCE -> AttendanceTab(
                            role = viewModel.session.role,
                            members = members,
                            todayAttendance = todayAttendance,
                            permissions = permissions,
                            onToggleAttendance = { memberId ->
                                viewModel.toggleAttendanceToday(memberId)
                            }
                        )

                        StaffTab.ADMIN -> {
                            if (isOwner) {
                                OwnerAdminTab(
                                    plans = plans,
                                    permissions = permissions,
                                    notifications = notifications,
                                    auditLogs = auditLogs,
                                    onEditPlan = { plan ->
                                        editingPlan = plan
                                        showPlanEditor = true
                                    },
                                    onUpdatePermissions = { viewModel.updateManagerPermissions(it) },
                                    onUpdateNotifications = { viewModel.updateNotificationSettings(it) },
                                    onUpdateStaffPin = { staffKey, newPin ->
                                        viewModel.updateStaffPin(staffKey, newPin)
                                    },
                                    onOpenAppQr = { showAppQrDialog = true },
                                    syncStatus = syncStatus,
                                    migrationReport = migrationReport,
                                    onBackupAndMigrate = { viewModel.backupAndMigrateToCloud() },
                                    onVerifyCloud = { viewModel.verifyCloudSync() },
                                    onRetrySync = { viewModel.retryCloudSync() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        RegisterMemberDialog(
            plans = plans,
            canUploadPhotos = isOwner || permissions.canUploadPhotos,
            canRecordCashUpi = isOwner || permissions.canRecordCashUpi,
            canProcessOnline = isOwner || permissions.canProcessOnlinePayments,
            onDismiss = { showRegisterDialog = false },
            onConfirm = { name, contact, email, pass, planId, method, ref, photoPath, notes, collectNow ->
                viewModel.registerMember(name, contact, pass, planId, method, ref, photoPath, notes, collectNow, email)
                showRegisterDialog = false
            }
        )
    }

    editingMember?.let { member ->
        MemberDetailEditDialog(
            member = member,
            plans = plans,
            canEdit = isOwner || permissions.canUpdateMembers,
            canUploadPhotos = isOwner || permissions.canUploadPhotos,
            canDeactivate = isOwner || permissions.canDeactivateMembers,
            canCollectFee = isOwner || permissions.canRecordCashUpi || permissions.canProcessOnlinePayments,
            canDelete = isOwner,
            onDismiss = { editingMember = null },
            onSaveChanges = { name, contact, email, planId, photoPath, notes, nextDue ->
                viewModel.updateMember(member.memberId, name, contact, planId, photoPath, notes, email, nextDue)
                editingMember = null
            },
            onToggleActive = { deactivate ->
                viewModel.toggleMemberActive(member.memberId, deactivate)
                editingMember = null
            },
            onDeleteMember = if (isOwner) {
                {
                    viewModel.deleteMember(member.memberId)
                    editingMember = null
                }
            } else null,
            onOpenPayment = {
                paymentMemberId = member.memberId
                editingMember = null
                showPaymentDialog = true
            },
            onViewIdCard = {
                editingMember = null
                idCardMember = member
            }
        )
    }

    if (showPaymentDialog) {
        RecordPaymentDialog(
            members = members,
            initialMemberId = paymentMemberId,
            plans = plans,
            canCashUpi = isOwner || permissions.canRecordCashUpi,
            canOnline = isOwner || permissions.canProcessOnlinePayments,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { mId, planId, amt, method, ref, notes ->
                viewModel.recordPayment(mId, planId, amt, method, ref, notes)
                showPaymentDialog = false
            }
        )
    }

    if (showPlanEditor && isOwner) {
        PlanEditorDialog(
            existingPlan = editingPlan,
            onDismiss = { showPlanEditor = false },
            onSave = { id, name, months, fee, desc, active, featured ->
                viewModel.upsertMembershipPlan(id, name, months, fee, desc, active, featured)
                showPlanEditor = false
            },
            onDeletePlan = { planId ->
                viewModel.deleteMembershipPlan(planId)
                showPlanEditor = false
            }
        )
    }

    receiptPreview?.let { payment ->
        ReceiptPreviewDialog(
            payment = payment,
            onDismiss = { receiptPreview = null },
            onDownloadPdf = { pay ->
                scope.launch {
                    ReceiptPdfGenerator.generateAndSaveReceipt(context, pay).fold(
                        onSuccess = { res ->
                            receiptPreview = null
                            snackbarHostState.showSnackbar("Receipt saved: ${res.savedDisplayLocation}")
                        },
                        onFailure = { e ->
                            snackbarHostState.showSnackbar(e.message ?: "Failed to save PDF")
                        }
                    )
                }
            },
            onSharePdf = { pay ->
                scope.launch {
                    ReceiptPdfGenerator.generateAndSaveReceipt(context, pay).fold(
                        onSuccess = { res ->
                            ReceiptPdfGenerator.launchShareReceipt(context, res.fileUri, pay.receiptNumber)
                        },
                        onFailure = { e ->
                            snackbarHostState.showSnackbar(e.message ?: "Failed to share PDF")
                        }
                    )
                }
            }
        )
    }

    if (showAppQrDialog) {
        AppQrShareDialog(
            onDismiss = { showAppQrDialog = false },
            onStatusMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }
}
