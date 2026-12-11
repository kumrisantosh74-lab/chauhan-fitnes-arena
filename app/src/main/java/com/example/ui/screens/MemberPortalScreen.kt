package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.AttendanceEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.MembershipStatus
import com.example.data.model.PaymentEntity
import com.example.ui.components.AppQrShareDialog
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.CloudSyncStatusBanner
import com.example.ui.components.CloudSyncStatusPill
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymActionButton
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.LocalSyncNoticeBanner
import com.example.ui.components.MemberIdChip
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.StatusBadge
import com.example.ui.components.gymTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.ui.viewmodel.MemberPortalViewModel
import com.example.ui.viewmodel.MemberUiEvent
import com.example.util.ArenaFormatters
import com.example.util.PhotoStorageHelper
import com.example.util.ReceiptPdfGenerator
import kotlinx.coroutines.launch

private enum class MemberTab(val label: String, val icon: ImageVector) {
    PASS("My Pass", Icons.Rounded.CreditCard),
    ID_CARD("ID Card", Icons.Rounded.QrCode2),
    PAYMENTS("Payments", Icons.AutoMirrored.Rounded.ReceiptLong),
    PROFILE("Profile", Icons.Rounded.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberPortalScreen(
    viewModel: MemberPortalViewModel,
    onSignOut: () -> Unit
) {
    val arenaColors = LocalArenaColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val member by viewModel.member.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val attendance by viewModel.attendance.collectAsStateWithLifecycle()
    val plans by viewModel.activePlans.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(MemberTab.PASS) }
    var receiptPreview by remember { mutableStateOf<PaymentEntity?>(null) }
    var showAppQrDialog by remember { mutableStateOf(false) }

    if (selectedTab != MemberTab.PASS) {
        BackHandler { selectedTab = MemberTab.PASS }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MemberUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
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
                                modifier = Modifier.testTag("member_app_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "Share App QR",
                                    tint = arenaColors.gymRedBright
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("member_sign_out_button")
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
                            MemberTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("member_nav_${tab.name.lowercase()}"),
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
                        MemberTab.entries.forEach { tab ->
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
                    val currentMember = member
                    if (currentMember == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Loading member pass...", color = arenaColors.textMuted)
                        }
                    } else {
                        when (selectedTab) {
                            MemberTab.PASS -> MemberPassTab(
                                member = currentMember,
                                attendance = attendance,
                                plans = plans,
                                syncStatus = syncStatus,
                                onOpenIdCard = { selectedTab = MemberTab.ID_CARD },
                                onRetrySync = { viewModel.retryCloudSync() }
                            )
                            MemberTab.ID_CARD -> DigitalIdCardContent(
                                member = currentMember
                            )
                            MemberTab.PAYMENTS -> MemberPaymentsTab(
                                payments = payments,
                                onViewReceipt = { receiptPreview = it },
                                onDownloadReceipt = { pay ->
                                    scope.launch {
                                        ReceiptPdfGenerator.generateAndSaveReceipt(context, pay).fold(
                                            onSuccess = { res ->
                                                snackbarHostState.showSnackbar("Receipt saved: ${res.savedDisplayLocation}")
                                            },
                                            onFailure = { e ->
                                                snackbarHostState.showSnackbar(e.message ?: "Failed to save PDF")
                                            }
                                        )
                                    }
                                }
                            )
                            MemberTab.PROFILE -> MemberSelfProfileTab(
                                member = currentMember,
                                onSaveProfile = { name, contact, photoPath ->
                                    viewModel.updateSelfProfile(name, contact, photoPath)
                                }
                            )
                        }
                    }
                }
            }
        }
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

@Composable
private fun MemberPassTab(
    member: MemberEntity,
    attendance: List<AttendanceEntity>,
    plans: List<MembershipPlanEntity>,
    syncStatus: CloudSyncStatus,
    onOpenIdCard: () -> Unit,
    onRetrySync: () -> Unit = {}
) {
    val arenaColors = LocalArenaColors.current
    val status = member.computeStatus()
    val days = ArenaFormatters.daysUntil(member.nextFeeDueDate)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Digital Arena Membership Hero Card with Dumbbell Stickers & Red Glow
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, arenaColors.gymRed.copy(alpha = 0.72f))
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_arena_card_bg),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.28f,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xEB0B0B0B),
                                            Color(0xE8171717),
                                            Color(0xED240606)
                                        )
                                    )
                                )
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(
                                                arenaColors.gymRed.copy(alpha = 0.28f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.88f, size.height * 0.16f),
                                            radius = size.maxDimension * 0.52f
                                        ),
                                        center = Offset(size.width * 0.88f, size.height * 0.16f),
                                        radius = size.maxDimension * 0.52f
                                    )
                                }
                        )
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    DumbbellStickerBadge(size = 38.dp, useHexCrest = true)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "CHAUHAN FITNESS ARENA",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                                StatusBadge(status)
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ArenaAvatar(
                                    fullName = member.fullName,
                                    photoPath = member.photoPath,
                                    photoThumbBase64 = member.photoThumbBase64,
                                    size = 66.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    MemberIdChip(member.memberId)
                                }
                                DumbbellStickerBadge(size = 42.dp)
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = arenaColors.gymRed.copy(alpha = 0.35f))
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("ACTIVE PLAN", style = MaterialTheme.typography.labelSmall, color = arenaColors.textMuted)
                                    Text(
                                        "${member.planName} (${ArenaFormatters.formatInr(member.planFeeInr)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = arenaColors.gymRedBright
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("NEXT FEE DUE", style = MaterialTheme.typography.labelSmall, color = arenaColors.textMuted)
                                    Text(
                                        text = ArenaFormatters.formatDate(member.nextFeeDueDate),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = when (status) {
                                            MembershipStatus.OVERDUE -> arenaColors.gymRedBright
                                            MembershipStatus.EXPIRING_SOON -> arenaColors.amber
                                            else -> arenaColors.emerald
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            val countdownText = when {
                                member.isDeactivated -> "Account deactivated · Contact gym desk"
                                days < 0 -> "Fee overdue by ${-days} day(s) · Please renew at desk"
                                days == 0L -> "Fee due today"
                                else -> "$days day(s) remaining in current cycle"
                            }
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.bodySmall,
                                color = arenaColors.textMuted
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            GymActionButton(
                                onClick = onOpenIdCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("member_open_id_card_button")
                            ) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Open Digital ID Card & QR")
                            }
                        }
                    }
                }
            }

            // Membership Dates Card
            item {
                GymPremiumCard(showDumbbellWatermark = true) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DumbbellSectionHeader(title = "Membership Timeline")
                        Spacer(modifier = Modifier.height(4.dp))
                        TimelineRow("Registration Date", ArenaFormatters.formatDate(member.registrationDate))
                        TimelineRow("Membership Start", ArenaFormatters.formatDate(member.membershipStartDate))
                        TimelineRow(
                            "Last Payment",
                            if (member.lastPaymentDate > 0L) ArenaFormatters.formatDate(member.lastPaymentDate) else "Pending"
                        )
                        TimelineRow("Next Fee Due Date", ArenaFormatters.formatDate(member.nextFeeDueDate))
                    }
                }
            }

            // Available Gym Plans (Read-Only)
            item {
                DumbbellSectionHeader(
                    title = "Arena Membership Plans",
                    subtitle = "Active training packages in INR"
                )
            }
            items(plans, key = { it.id }) { plan ->
                val isCurrent = plan.id == member.planId
                GymPremiumCard(highlightBorder = isCurrent) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(plan.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(plan.description, style = MaterialTheme.typography.bodySmall, color = arenaColors.textMuted)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            ArenaFormatters.formatInr(plan.feeInr),
                            style = MaterialTheme.typography.headlineSmall,
                            color = arenaColors.gymRedBright
                        )
                    }
                }
            }

            // Recent Attendance
            if (attendance.isNotEmpty()) {
                item {
                    DumbbellSectionHeader(title = "Recent Check-Ins")
                }
                items(attendance.take(5), key = { it.id }) { att ->
                    GymPremiumCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(att.dateKey, style = MaterialTheme.typography.labelLarge, color = Color.White)
                            Text(
                                text = if (att.checkOutTime == null) {
                                    "In: ${ArenaFormatters.formatTime(att.checkInTime)}"
                                } else {
                                    "${ArenaFormatters.formatTime(att.checkInTime)} – ${ArenaFormatters.formatTime(att.checkOutTime)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = arenaColors.emerald
                            )
                        }
                    }
                }
            }

            item {
                CloudSyncStatusBanner(status = syncStatus, onRetryClick = onRetrySync)
            }
        }
    }
}

@Composable
private fun MemberPaymentsTab(
    payments: List<PaymentEntity>,
    onViewReceipt: (PaymentEntity) -> Unit,
    onDownloadReceipt: (PaymentEntity) -> Unit
) {
    val arenaColors = LocalArenaColors.current

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 860.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LocalSyncNoticeBanner(
                    text = "Payment records and due dates are verified by Chauhan Fitness Arena staff and cannot be edited by members."
                )
            }

            if (payments.isEmpty()) {
                item {
                    GymPremiumCard {
                        Text(
                            text = "No payment receipts recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = arenaColors.textMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(payments, key = { it.receiptNumber }) { payment ->
                    GymPremiumCard(onClick = { onViewReceipt(payment) }) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(payment.planName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Text(
                                        text = payment.receiptNumber,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = arenaColors.gymRedBright
                                    )
                                }
                                Text(
                                    text = ArenaFormatters.formatInr(payment.amountInr),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = arenaColors.emerald
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${ArenaFormatters.formatDate(payment.paymentDate)} · ${payment.paymentMethod.replace("_", " ")} · Recorded by ${payment.recordedByName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = arenaColors.textMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GymActionButton(
                                    onClick = { onViewReceipt(payment) },
                                    isBlackRedOutlineStyle = true,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("View Receipt")
                                }
                                GymActionButton(
                                    onClick = { onDownloadReceipt(payment) },
                                    modifier = Modifier.weight(1f).testTag("member_download_receipt_${payment.receiptNumber}")
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download PDF")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberSelfProfileTab(
    member: MemberEntity,
    onSaveProfile: (fullName: String, contactNumber: String, photoPath: String?) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var fullName by remember(member.memberId, member.fullName) { mutableStateOf(member.fullName) }
    var contact by remember(member.memberId, member.contactNumber) { mutableStateOf(member.contactNumber) }
    var photoPath by remember(member.memberId, member.photoPath) { mutableStateOf(member.photoPath) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                PhotoStorageHelper.saveMemberPhoto(context, member.memberId, uri).onSuccess { photoPath = it }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            GymPremiumCard(highlightBorder = true) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DumbbellSectionHeader(
                        title = "Personal Profile",
                        subtitle = "Update your display name, photo, and mobile contact."
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArenaAvatar(
                            fullName = fullName,
                            photoPath = photoPath,
                            photoThumbBase64 = member.photoThumbBase64,
                            size = 64.dp
                        )
                        GymActionButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            isBlackRedOutlineStyle = true,
                            modifier = Modifier.testTag("member_edit_photo_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = arenaColors.gymRedBright)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Update Photo")
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        colors = gymTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("member_edit_name_input")
                    )
                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it.filter { c -> c.isDigit() }.take(10) },
                        label = { Text("Contact Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        colors = gymTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("member_edit_phone_input")
                    )

                    GymActionButton(
                        onClick = { onSaveProfile(fullName, contact, photoPath) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("member_save_profile_button")
                    ) {
                        Text("Save Profile Changes")
                    }
                }
            }

            GymPremiumCard {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = arenaColors.gymRedBright, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("LOCKED ADMINISTRATIVE DETAILS", style = MaterialTheme.typography.labelMedium, color = arenaColors.gymRedBright)
                    }
                    TimelineRow("Unique Member ID", member.memberId)
                    TimelineRow("Membership Plan", "${member.planName} (${ArenaFormatters.formatInr(member.planFeeInr)})")
                    TimelineRow("Status", member.computeStatus().label)
                    TimelineRow("Next Fee Due Date", ArenaFormatters.formatDate(member.nextFeeDueDate))
                }
            }
        }
    }
}

@Composable
private fun TimelineRow(label: String, value: String) {
    val arenaColors = LocalArenaColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = arenaColors.textMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}
