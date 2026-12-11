package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.MigrationBackupReport
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.CloudSyncStatusBanner
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymActionButton
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.ScannableQrCanvas
import com.example.ui.components.gymTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.util.ArenaFormatters
import com.example.util.BarcodeQrEncoder

@Composable
fun OwnerAdminTab(
    plans: List<MembershipPlanEntity>,
    permissions: ManagerPermissionsEntity,
    notifications: NotificationSettingsEntity,
    auditLogs: List<AuditLogEntity>,
    onEditPlan: (MembershipPlanEntity?) -> Unit,
    onUpdatePermissions: (ManagerPermissionsEntity) -> Unit,
    onUpdateNotifications: (NotificationSettingsEntity) -> Unit,
    onUpdateStaffPin: (staffKey: String, newPin: String) -> Unit,
    onOpenAppQr: () -> Unit = {},
    syncStatus: CloudSyncStatus = CloudSyncStatus.Disconnected,
    migrationReport: MigrationBackupReport = MigrationBackupReport(),
    onBackupAndMigrate: () -> Unit = {},
    onVerifyCloud: () -> Unit = {},
    onRetrySync: () -> Unit = {}
) {
    val arenaColors = LocalArenaColors.current
    var newOwnerPin by remember { mutableStateOf("") }
    var newManagerPin by remember { mutableStateOf("") }
    var managerEmailInput by remember(permissions.managerEmail) { mutableStateOf(permissions.managerEmail) }
    val appQrPreview = remember { BarcodeQrEncoder.encodeQr(BarcodeQrEncoder.ARENA_APP_URL) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. App Link QR Code Poster Card
            item {
                GymPremiumCard(
                    highlightBorder = true,
                    showDumbbellWatermark = true,
                    modifier = Modifier.testTag("owner_app_qr_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.65f))
                        ) {
                            Box(modifier = Modifier.padding(8.dp).size(68.dp)) {
                                ScannableQrCanvas(
                                    matrix = appQrPreview,
                                    modifier = Modifier.fillMaxSize(),
                                    darkColor = Color.Black
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("APP LINK QR CODE", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Text(
                                text = "Share scannable QR for Chauhan Fitness Arena link with staff & members.",
                                style = MaterialTheme.typography.bodySmall,
                                color = arenaColors.textMuted
                            )
                            GymActionButton(
                                onClick = onOpenAppQr,
                                modifier = Modifier.testTag("owner_open_app_qr_button")
                            ) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("View & Share QR")
                            }
                        }
                    }
                }
            }

            // 1. Membership Plans Configurator
            item {
                GymPremiumCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                DumbbellSectionHeader(
                                    title = "Membership Plans",
                                    subtitle = "Configure pricing in INR (₹)"
                                )
                            }
                            GymActionButton(
                                onClick = { onEditPlan(null) },
                                isBlackRedOutlineStyle = true
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = arenaColors.gymRedBright)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Plan")
                            }
                        }

                        plans.forEach { plan ->
                            Surface(
                                color = arenaColors.matteBlack,
                                border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.35f)),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(plan.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                        Text(
                                            "${plan.durationMonths}M · ${ArenaFormatters.formatInr(plan.feeInr)} · ${if (plan.isActive) "Active" else "Inactive"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = arenaColors.gymRedBright
                                        )
                                    }
                                    IconButton(onClick = { onEditPlan(plan) }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit ${plan.name}", tint = arenaColors.gymRedBright)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Manager Permissions Matrix (Kartik Sharma)
            item {
                GymPremiumCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArenaAvatar(
                                fullName = "Kartik Sharma",
                                photoPath = null,
                                size = 48.dp,
                                fallbackDrawableRes = null,
                                modifier = Modifier.testTag("owner_admin_manager_avatar")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("MANAGER PERMISSIONS", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "Control operational access for Kartik Sharma",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = arenaColors.textMuted
                                )
                            }
                            DumbbellStickerBadge(size = 36.dp)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        PermissionToggleRow("Register New Members", permissions.canRegisterMembers) {
                            onUpdatePermissions(permissions.copy(canRegisterMembers = it))
                        }
                        PermissionToggleRow("Update Member Info", permissions.canUpdateMembers) {
                            onUpdatePermissions(permissions.copy(canUpdateMembers = it))
                        }
                        PermissionToggleRow("Upload Member Photos", permissions.canUploadPhotos) {
                            onUpdatePermissions(permissions.copy(canUploadPhotos = it))
                        }
                        PermissionToggleRow("Record Cash & UPI Payments", permissions.canRecordCashUpi) {
                            onUpdatePermissions(permissions.copy(canRecordCashUpi = it))
                        }
                        PermissionToggleRow("Process Authorized Online Payments", permissions.canProcessOnlinePayments) {
                            onUpdatePermissions(permissions.copy(canProcessOnlinePayments = it))
                        }
                        PermissionToggleRow("Generate Payment Receipts", permissions.canGenerateReceipts) {
                            onUpdatePermissions(permissions.copy(canGenerateReceipts = it))
                        }
                        PermissionToggleRow("Manage Attendance", permissions.canManageAttendance) {
                            onUpdatePermissions(permissions.copy(canManageAttendance = it))
                        }
                        PermissionToggleRow("Deactivate / Reactivate Members", permissions.canDeactivateMembers) {
                            onUpdatePermissions(permissions.copy(canDeactivateMembers = it))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "MANAGER CLOUD GOOGLE EMAIL",
                            style = MaterialTheme.typography.labelMedium,
                            color = arenaColors.gymRedBright
                        )
                        Text(
                            text = "Authorize Kartik Sharma's Google email so the Manager phone syncs live with the cloud database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = arenaColors.textMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = managerEmailInput,
                                onValueChange = { managerEmailInput = it },
                                label = { Text("Manager Google Email") },
                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                colors = gymTextFieldColors(),
                                modifier = Modifier.weight(1f).testTag("owner_manager_email_input")
                            )
                            GymActionButton(
                                onClick = {
                                    onUpdatePermissions(permissions.copy(managerEmail = managerEmailInput.trim().lowercase()))
                                },
                                modifier = Modifier.testTag("owner_save_manager_email_button")
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // 3. Notification Settings
            item {
                GymPremiumCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DumbbellSectionHeader(title = "Notification Settings")
                        Spacer(modifier = Modifier.height(4.dp))
                        PermissionToggleRow("Fee Expiry Reminders", notifications.feeReminderEnabled) {
                            onUpdateNotifications(notifications.copy(feeReminderEnabled = it))
                        }
                        Text(
                            text = "Remind ${notifications.reminderDaysBeforeDue} days before due date",
                            style = MaterialTheme.typography.bodySmall,
                            color = arenaColors.gymRedBright
                        )
                        Slider(
                            value = notifications.reminderDaysBeforeDue.toFloat(),
                            onValueChange = {
                                onUpdateNotifications(notifications.copy(reminderDaysBeforeDue = it.toInt()))
                            },
                            valueRange = 1f..14f,
                            steps = 12,
                            colors = SliderDefaults.colors(
                                thumbColor = arenaColors.gymRedBright,
                                activeTrackColor = arenaColors.gymRed,
                                inactiveTrackColor = arenaColors.cardHigh
                            )
                        )
                        PermissionToggleRow("Overdue Fee Alerts", notifications.overdueAlertEnabled) {
                            onUpdateNotifications(notifications.copy(overdueAlertEnabled = it))
                        }
                        PermissionToggleRow("Payment Receipt Confirmation Alerts", notifications.paymentReceiptAlertEnabled) {
                            onUpdateNotifications(notifications.copy(paymentReceiptAlertEnabled = it))
                        }
                        PermissionToggleRow("Daily Collection Summary", notifications.dailyCollectionSummaryEnabled) {
                            onUpdateNotifications(notifications.copy(dailyCollectionSummaryEnabled = it))
                        }
                    }
                }
            }

            // 4. Staff Security PIN Management
            item {
                GymPremiumCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArenaAvatar(
                                fullName = "Mr. Anku Chauhan",
                                photoPath = null,
                                size = 48.dp,
                                fallbackDrawableRes = R.drawable.img_owner_anku,
                                modifier = Modifier.testTag("owner_admin_owner_avatar")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("STAFF SECURITY CREDENTIALS", style = MaterialTheme.typography.titleMedium, color = Color.White)
                                Text(
                                    "Owner: Mr. Anku Chauhan · Security PINs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = arenaColors.textMuted
                                )
                            }
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = arenaColors.gymRedBright)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newOwnerPin,
                                onValueChange = { newOwnerPin = it },
                                label = { Text("New Owner PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                colors = gymTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            GymActionButton(
                                onClick = {
                                    onUpdateStaffPin("OWNER", newOwnerPin)
                                    newOwnerPin = ""
                                },
                                enabled = newOwnerPin.length >= 4
                            ) {
                                Text("Update")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newManagerPin,
                                onValueChange = { newManagerPin = it },
                                label = { Text("New Manager PIN") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                colors = gymTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            GymActionButton(
                                onClick = {
                                    onUpdateStaffPin("MANAGER", newManagerPin)
                                    newManagerPin = ""
                                },
                                enabled = newManagerPin.length >= 4
                            ) {
                                Text("Update")
                            }
                        }
                    }
                }
            }

            // 4b. Cloud Sync Backup & Migration Verification
            item {
                GymPremiumCard(
                    highlightBorder = true,
                    modifier = Modifier.testTag("owner_cloud_backup_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = arenaColors.gymRedBright)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("CLOUD BACKUP & SYNC VERIFICATION", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        CloudSyncStatusBanner(status = syncStatus, onRetryClick = onRetrySync)
                        Text(
                            text = migrationReport.summaryMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = arenaColors.textMuted
                        )
                        if (migrationReport.lastBackupAt > 0L) {
                            Text(
                                text = "Last local backup: ${ArenaFormatters.formatDateTime(migrationReport.lastBackupAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.gymRedBright
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            GymActionButton(
                                onClick = onVerifyCloud,
                                isBlackRedOutlineStyle = true,
                                modifier = Modifier.weight(1f).testTag("owner_verify_cloud_button")
                            ) {
                                Text("Verify Cloud")
                            }
                            GymActionButton(
                                onClick = onBackupAndMigrate,
                                modifier = Modifier.weight(1.2f).testTag("owner_backup_migrate_button")
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Backup & Sync")
                            }
                        }
                    }
                }
            }

            // 5. Staff Activity & Audit Logs
            item {
                DumbbellSectionHeader(
                    title = "Staff Activity & Audit Logs (${auditLogs.size})",
                    modifier = Modifier.testTag("owner_audit_logs_header")
                )
            }

            items(auditLogs.take(40), key = { it.id }) { log ->
                GymPremiumCard {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${log.action} · ${log.targetId}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = arenaColors.gymRedBright
                            )
                            Text(
                                text = ArenaFormatters.formatDateTime(log.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(log.details, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text(
                            text = "Actor: ${log.actorName} (${log.actorRole})",
                            style = MaterialTheme.typography.labelSmall,
                            color = arenaColors.textSubtle
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = arenaColors.gymRed,
                    uncheckedThumbColor = arenaColors.textMuted,
                    uncheckedTrackColor = arenaColors.matteBlack,
                    uncheckedBorderColor = arenaColors.border
                )
            )
        }
        HorizontalDivider(color = arenaColors.border.copy(alpha = 0.45f))
    }
}
