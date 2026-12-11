package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.PaymentMethod
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymActionButton
import com.example.ui.components.MemberIdChip
import com.example.ui.components.StatusBadge
import com.example.ui.components.gymTextFieldColors
import com.example.ui.theme.LocalArenaColors
import com.example.util.ArenaFormatters
import com.example.util.PhotoStorageHelper
import kotlinx.coroutines.launch

@Composable
fun RegisterMemberDialog(
    plans: List<MembershipPlanEntity>,
    canUploadPhotos: Boolean,
    canRecordCashUpi: Boolean,
    canProcessOnline: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        fullName: String,
        contact: String,
        memberEmail: String,
        password: String,
        planId: String,
        method: PaymentMethod,
        txnRef: String,
        photoPath: String?,
        notes: String,
        collectNow: Boolean
    ) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var fullName by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var memberEmail by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("123456") }
    var selectedPlanId by remember { mutableStateOf(plans.firstOrNull()?.id ?: "plan_monthly") }
    val allowedMethods = buildList {
        if (canRecordCashUpi) {
            add(PaymentMethod.CASH)
            add(PaymentMethod.UPI)
        }
        if (canProcessOnline) {
            add(PaymentMethod.ONLINE_CARD)
            add(PaymentMethod.ONLINE_NETBANKING)
        }
    }.ifEmpty { listOf(PaymentMethod.CASH) }
    var method by remember { mutableStateOf(allowedMethods.first()) }
    var txnRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var collectNow by remember { mutableStateOf(true) }
    var photoPath by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                PhotoStorageHelper.saveMemberPhoto(context, "staff_reg", uri).onSuccess { photoPath = it }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.6f)),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        DumbbellStickerBadge(size = 36.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Register New Member", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(
                                "Next CFA### ID assigned automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = arenaColors.gymRedBright
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                if (canUploadPhotos) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArenaAvatar(fullName = fullName.ifBlank { "New" }, photoPath = photoPath, size = 52.dp)
                        GymActionButton(
                            onClick = {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            isBlackRedOutlineStyle = true
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = arenaColors.gymRedBright)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (photoPath == null) "Upload Photo" else "Change Photo")
                        }
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("staff_reg_name")
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("10-Digit Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("staff_reg_phone")
                )
                OutlinedTextField(
                    value = memberEmail,
                    onValueChange = { memberEmail = it },
                    label = { Text("Member Google Email (for Cloud Sync)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("staff_reg_email")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Member Portal Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Membership Plan", style = MaterialTheme.typography.labelLarge, color = Color.White)
                PlanSelectionRow(plans = plans.filter { it.isActive }, selectedPlanId = selectedPlanId, onSelect = { selectedPlanId = it })

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = collectNow,
                        onCheckedChange = { collectNow = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = arenaColors.gymRed,
                            checkmarkColor = Color.White
                        )
                    )
                    Text("Collect initial fee now & issue receipt", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }

                if (collectNow) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        allowedMethods.take(3).forEach { pm ->
                            FilterChip(
                                selected = method == pm,
                                onClick = { method = pm },
                                label = { Text(pm.label, maxLines = 1) },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = arenaColors.matteBlack,
                                    labelColor = arenaColors.textMuted,
                                    selectedContainerColor = arenaColors.gymRedSoft,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = txnRef,
                        onValueChange = { txnRef = it },
                        label = { Text("Transaction Ref / Desk Note") },
                        singleLine = true,
                        colors = gymTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Batch / Notes (Optional)") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                GymActionButton(
                    onClick = {
                        onConfirm(fullName, contact, memberEmail, password, selectedPlanId, method, txnRef, photoPath, notes, collectNow)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("staff_reg_submit")
                ) {
                    Text("Create Member Account")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDetailEditDialog(
    member: MemberEntity,
    plans: List<MembershipPlanEntity>,
    canEdit: Boolean,
    canUploadPhotos: Boolean,
    canDeactivate: Boolean,
    canCollectFee: Boolean,
    canDelete: Boolean = false,
    onDismiss: () -> Unit,
    onSaveChanges: (
        fullName: String,
        contact: String,
        memberEmail: String,
        planId: String,
        photoPath: String?,
        notes: String,
        nextFeeDueDate: Long
    ) -> Unit,
    onToggleActive: (deactivate: Boolean) -> Unit,
    onDeleteMember: (() -> Unit)? = null,
    onOpenPayment: () -> Unit,
    onViewIdCard: () -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var fullName by remember(member.memberId) { mutableStateOf(member.fullName) }
    var contact by remember(member.memberId) { mutableStateOf(member.contactNumber) }
    var memberEmail by remember(member.memberId) { mutableStateOf(member.memberEmail) }
    var planId by remember(member.memberId) { mutableStateOf(member.planId) }
    var notes by remember(member.memberId) { mutableStateOf(member.notes) }
    var photoPath by remember(member.memberId) { mutableStateOf(member.photoPath) }
    var nextFeeDueDate by remember(member.memberId) { mutableLongStateOf(member.nextFeeDueDate) }
    var showExpiryDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                PhotoStorageHelper.saveMemberPhoto(context, member.memberId, uri).onSuccess { photoPath = it }
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.6f)),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ArenaAvatar(
                            fullName = fullName,
                            photoPath = photoPath,
                            photoThumbBase64 = member.photoThumbBase64,
                            size = 50.dp
                        )
                        Column {
                            MemberIdChip(member.memberId)
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusBadge(member.computeStatus())
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                if (canEdit && canUploadPhotos) {
                    GymActionButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        isBlackRedOutlineStyle = true
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp), tint = arenaColors.gymRedBright)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Update Member Photo")
                    }
                }

                Text(
                    text = "Registered: ${ArenaFormatters.formatDate(member.registrationDate)} · Next Due: ${ArenaFormatters.formatDate(member.nextFeeDueDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = arenaColors.textMuted
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    enabled = canEdit,
                    label = { Text("Full Name") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it.filter { c -> c.isDigit() }.take(10) },
                    enabled = canEdit,
                    label = { Text("Contact Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = memberEmail,
                    onValueChange = { memberEmail = it },
                    enabled = canEdit,
                    label = { Text("Google Email (Cloud Sync)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    enabled = canEdit,
                    label = { Text("Notes / Batch") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (canEdit) {
                    Text("Assigned Plan", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    PlanSelectionRow(plans = plans, selectedPlanId = planId, onSelect = { planId = it })

                    Text("Membership Expiry / Next Due Date", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Surface(
                        color = arenaColors.matteBlack,
                        border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ArenaFormatters.formatDate(nextFeeDueDate),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = arenaColors.gymRedBright
                                )
                                GymActionButton(
                                    onClick = { showExpiryDatePicker = true },
                                    isBlackRedOutlineStyle = true,
                                    modifier = Modifier.testTag("member_pick_expiry_date_button")
                                ) {
                                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(15.dp), tint = arenaColors.gymRedBright)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Change Date")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                FilterChip(
                                    selected = false,
                                    onClick = { nextFeeDueDate += 7L * 24L * 60L * 60L * 1000L },
                                    label = { Text("+7d") },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { nextFeeDueDate = ArenaFormatters.addMonths(nextFeeDueDate, 1) },
                                    label = { Text("+1M") },
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { nextFeeDueDate = ArenaFormatters.addMonths(nextFeeDueDate, 3) },
                                    label = { Text("+3M") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = arenaColors.border)

                GymActionButton(
                    onClick = onViewIdCard,
                    isBlackRedOutlineStyle = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_view_id_card_button")
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = arenaColors.gymRedBright, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("View Digital ID Card & QR", color = Color.White)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (canCollectFee) {
                        GymActionButton(
                            onClick = onOpenPayment,
                            isBlackRedOutlineStyle = true,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Collect Fee")
                        }
                    }
                    if (canEdit) {
                        GymActionButton(
                            onClick = { onSaveChanges(fullName, contact, memberEmail, planId, photoPath, notes, nextFeeDueDate) },
                            modifier = Modifier.weight(1f).testTag("member_edit_save_button")
                        ) {
                            Text("Save")
                        }
                    }
                }

                if (canDeactivate) {
                    GymActionButton(
                        onClick = { onToggleActive(!member.isDeactivated) },
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (member.isDeactivated) "Reactivate Member" else "Deactivate Member",
                            color = if (member.isDeactivated) arenaColors.emerald else arenaColors.amber
                        )
                    }
                }

                if (canDelete && onDeleteMember != null) {
                    GymActionButton(
                        onClick = { showDeleteConfirm = true },
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier.fillMaxWidth().testTag("member_delete_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = arenaColors.gymRedBright, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Member", color = arenaColors.gymRedBright)
                    }
                }
            }
        }
    }

    if (showExpiryDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = nextFeeDueDate)
        DatePickerDialog(
            onDismissRequest = { showExpiryDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            nextFeeDueDate = picked + 12L * 60L * 60L * 1000L
                        }
                        showExpiryDatePicker = false
                    }
                ) {
                    Text("Set Expiry", color = arenaColors.gymRedBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExpiryDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && onDeleteMember != null) {
        AlertDialog(
            containerColor = arenaColors.charcoal,
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${member.fullName}?", color = Color.White) },
            text = {
                Text(
                    "This permanently removes ${member.memberId} from the central cloud database and all connected staff devices. Existing payment receipts stay archived.",
                    color = arenaColors.textMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteMember()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = arenaColors.gymRed, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_member_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = arenaColors.textMuted)
                }
            }
        )
    }
}

@Composable
fun RecordPaymentDialog(
    members: List<MemberEntity>,
    initialMemberId: String?,
    plans: List<MembershipPlanEntity>,
    canCashUpi: Boolean,
    canOnline: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (memberId: String, planId: String, amountInr: Int, method: PaymentMethod, txnRef: String, notes: String) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var selectedMemberId by remember { mutableStateOf(initialMemberId ?: members.firstOrNull()?.memberId.orEmpty()) }
    val selectedMember = members.firstOrNull { it.memberId == selectedMemberId }
    var selectedPlanId by remember(selectedMemberId) {
        mutableStateOf(selectedMember?.planId ?: plans.firstOrNull()?.id ?: "plan_monthly")
    }
    val selectedPlan = plans.firstOrNull { it.id == selectedPlanId }
    var amountInput by remember(selectedPlanId) {
        mutableStateOf((selectedPlan?.feeInr ?: 900).toString())
    }
    val allowedMethods = buildList {
        if (canCashUpi) {
            add(PaymentMethod.CASH)
            add(PaymentMethod.UPI)
        }
        if (canOnline) {
            add(PaymentMethod.ONLINE_CARD)
            add(PaymentMethod.ONLINE_NETBANKING)
        }
    }
    var method by remember { mutableStateOf(allowedMethods.firstOrNull() ?: PaymentMethod.CASH) }
    var txnRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.6f)),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Record Membership Payment", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                if (initialMemberId == null) {
                    Text("Select Member", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        members.take(4).forEach { m ->
                            FilterChip(
                                selected = selectedMemberId == m.memberId,
                                onClick = { selectedMemberId = m.memberId },
                                label = { Text(m.memberId) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = arenaColors.matteBlack,
                                    labelColor = arenaColors.textMuted,
                                    selectedContainerColor = arenaColors.gymRedSoft,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = selectedMemberId,
                        onValueChange = { selectedMemberId = it.uppercase() },
                        label = { Text("Or Type Member ID (e.g. CFA003)") },
                        singleLine = true,
                        colors = gymTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (selectedMember != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MemberIdChip(selectedMember.memberId)
                        Text(selectedMember.fullName, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }

                Text("Plan", style = MaterialTheme.typography.labelLarge, color = Color.White)
                PlanSelectionRow(
                    plans = plans.filter { it.isActive },
                    selectedPlanId = selectedPlanId,
                    onSelect = {
                        selectedPlanId = it
                        plans.firstOrNull { p -> p.id == it }?.let { p -> amountInput = p.feeInr.toString() }
                    }
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter { c -> c.isDigit() } },
                    label = { Text("Amount (INR ₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("payment_amount_input")
                )

                Text("Payment Method", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    allowedMethods.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = arenaColors.matteBlack,
                                labelColor = arenaColors.textMuted,
                                selectedContainerColor = arenaColors.gymRedSoft,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = txnRef,
                    onValueChange = { txnRef = it },
                    label = { Text("UPI / Online Txn Ref (Optional for Cash)") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remarks (Optional)") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                GymActionButton(
                    onClick = {
                        val amt = amountInput.toIntOrNull() ?: 0
                        onConfirm(selectedMemberId, selectedPlanId, amt, method, txnRef, notes)
                    },
                    enabled = allowedMethods.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("payment_confirm_button")
                ) {
                    Text("Confirm & Generate Receipt")
                }
            }
        }
    }
}

@Composable
fun PlanEditorDialog(
    existingPlan: MembershipPlanEntity?,
    onDismiss: () -> Unit,
    onSave: (id: String?, name: String, months: Int, feeInr: Int, description: String, isActive: Boolean, isFeatured: Boolean) -> Unit,
    onDeletePlan: ((String) -> Unit)? = null
) {
    val arenaColors = LocalArenaColors.current
    var name by remember { mutableStateOf(existingPlan?.name ?: "") }
    var months by remember { mutableStateOf((existingPlan?.durationMonths ?: 1).toString()) }
    var fee by remember { mutableStateOf((existingPlan?.feeInr ?: 900).toString()) }
    var desc by remember { mutableStateOf(existingPlan?.description ?: "") }
    var isActive by remember { mutableStateOf(existingPlan?.isActive ?: true) }
    var isFeatured by remember { mutableStateOf(existingPlan?.isFeatured ?: false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.6f)),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (existingPlan == null) "New Membership Plan" else "Configure Plan",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Plan Name") },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = months,
                        onValueChange = { months = it.filter { c -> c.isDigit() } },
                        label = { Text("Months") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = gymTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fee,
                        onValueChange = { fee = it.filter { c -> c.isDigit() } },
                        label = { Text("Fee (INR ₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = gymTextFieldColors(),
                        modifier = Modifier.weight(1.4f)
                    )
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description") },
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Plan Active", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = arenaColors.gymRed)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Highlight as Featured Offer", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                    Switch(
                        checked = isFeatured,
                        onCheckedChange = { isFeatured = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = arenaColors.gymRed)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    GymActionButton(
                        onClick = onDismiss,
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    GymActionButton(
                        onClick = {
                            onSave(
                                existingPlan?.id,
                                name,
                                months.toIntOrNull() ?: 1,
                                fee.toIntOrNull() ?: 900,
                                desc,
                                isActive,
                                isFeatured
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Plan")
                    }
                }
                if (existingPlan != null && onDeletePlan != null) {
                    GymActionButton(
                        onClick = { onDeletePlan(existingPlan.id) },
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier.fillMaxWidth().testTag("plan_delete_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = arenaColors.gymRedBright, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Plan", color = arenaColors.gymRedBright)
                    }
                }
            }
        }
    }
}
