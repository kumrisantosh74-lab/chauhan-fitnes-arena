package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.UserRole
import com.example.ui.components.AppQrShareDialog
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.CloudSyncStatusBanner
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymActionButton
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.MemberIdChip
import com.example.ui.components.gymTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.ui.viewmodel.AuthViewModel
import com.example.util.ArenaFormatters
import com.example.util.PhotoStorageHelper
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private enum class MemberAuthMode(val label: String) {
    MEMBER_ID("ID + Password"),
    MOBILE_OTP("Mobile + OTP"),
    REGISTER("Register")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    firebaseUser: FirebaseUser,
    onDisconnectGoogle: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val plans by viewModel.activePlans.collectAsStateWithLifecycle()
    val staffAccounts by viewModel.staffAccounts.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val linkedMemberFlow = remember(firebaseUser.uid, firebaseUser.email) {
        viewModel.observeLinkedMember(firebaseUser.uid, firebaseUser.email)
    }
    val linkedMember by linkedMemberFlow.collectAsStateWithLifecycle(initialValue = null)
    val arenaColors = LocalArenaColors.current

    var selectedRole by rememberSaveable { mutableStateOf(UserRole.MEMBER) }
    var memberMode by rememberSaveable { mutableStateOf(MemberAuthMode.MEMBER_ID) }
    var showAppQrDialog by remember { mutableStateOf(false) }

    // Member ID Login State
    var memberIdInput by rememberSaveable { mutableStateOf("") }
    var memberPassword by rememberSaveable { mutableStateOf("") }
    var showMemberPassword by rememberSaveable { mutableStateOf(false) }

    // Mobile OTP Login State
    var otpMobile by rememberSaveable { mutableStateOf("") }
    var otpCodeInput by rememberSaveable { mutableStateOf("") }

    // Member Self-Registration State
    var regName by rememberSaveable { mutableStateOf(firebaseUser.displayName.orEmpty()) }
    var regMobile by rememberSaveable { mutableStateOf("") }
    var regEmail by rememberSaveable { mutableStateOf(firebaseUser.email.orEmpty()) }
    var regPassword by rememberSaveable { mutableStateOf("") }
    var regPlanId by rememberSaveable { mutableStateOf("plan_monthly") }
    var regPaymentMethod by rememberSaveable { mutableStateOf(PaymentMethod.UPI) }
    var regTxnRef by rememberSaveable { mutableStateOf("") }
    var regPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }

    // Staff Login State
    var ownerUsername by rememberSaveable { mutableStateOf("anku.chauhan") }
    var ownerPin by rememberSaveable { mutableStateOf("") }
    var managerUsername by rememberSaveable { mutableStateOf("kartik.sharma") }
    var managerPin by rememberSaveable { mutableStateOf("") }
    var showStaffPin by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                PhotoStorageHelper.saveMemberPhoto(context, "new_member", uri)
                    .onSuccess { regPhotoPath = it }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(arenaColors.matteBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Bold Black & Red Hero Banner with Dumbbell Sticker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_arena_hero),
                    contentDescription = "Chauhan Fitness Arena studio",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x990B0B0B),
                                    Color(0xDC1A0606),
                                    arenaColors.matteBlack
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
                                    center = Offset(size.width * 0.16f, size.height * 0.35f),
                                    radius = size.maxDimension * 0.48f
                                ),
                                center = Offset(size.width * 0.16f, size.height * 0.35f),
                                radius = size.maxDimension * 0.48f
                            )
                        }
                )

                // Top Row inside Hero: Dumbbell Sticker + App QR Quick Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DumbbellStickerBadge(size = 46.dp, useHexCrest = true)
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = arenaColors.matteBlack.copy(alpha = 0.8f),
                            shape = MaterialTheme.shapes.extraSmall,
                            border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "STRENGTH · DISCIPLINE · SYNC",
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.gymRedBright,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { showAppQrDialog = true },
                        color = arenaColors.matteBlack.copy(alpha = 0.9f),
                        border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.8f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("auth_app_qr_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Open App QR Code",
                                tint = arenaColors.gymRedBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "App QR",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = arenaColors.gymRedBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "EST. ARENA PORTAL",
                            style = MaterialTheme.typography.labelMedium,
                            color = arenaColors.gymRedBright
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CHAUHAN FITNESS ARENA",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Owner: Mr. Anku Chauhan  ·  Manager: Kartik Sharma",
                        style = MaterialTheme.typography.bodySmall,
                        color = arenaColors.textMuted
                    )
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Connected Google Cloud Account Bar
                GymPremiumCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CLOUD GOOGLE ACCOUNT",
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.gymRedBright
                            )
                            Text(
                                text = firebaseUser.email ?: firebaseUser.displayName ?: "Connected",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                        TextButton(
                            onClick = onDisconnectGoogle,
                            modifier = Modifier.testTag("switch_google_account_button")
                        ) {
                            Icon(
                                Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch Google Account",
                                tint = arenaColors.gymRedBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Switch", color = arenaColors.gymRedBright)
                        }
                    }
                }

                // Role Switcher
                GymPremiumCard(highlightBorder = true) {
                    SecondaryTabRow(
                        selectedTabIndex = selectedRole.ordinal,
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        indicator = {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(selectedRole.ordinal),
                                color = arenaColors.gymRed,
                                height = 3.dp
                            )
                        }
                    ) {
                        val roles = listOf(
                            Triple(UserRole.OWNER, "Owner", Icons.Rounded.AdminPanelSettings),
                            Triple(UserRole.MANAGER, "Manager", Icons.Rounded.ManageAccounts),
                            Triple(UserRole.MEMBER, "Member", Icons.Rounded.Person)
                        )
                        roles.forEach { (role, label, icon) ->
                            val isSelected = selectedRole == role
                            Tab(
                                selected = isSelected,
                                onClick = {
                                    selectedRole = role
                                    viewModel.clearFeedback()
                                },
                                modifier = Modifier.testTag("role_tab_${role.name.lowercase()}"),
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            icon,
                                            contentDescription = null,
                                            tint = if (isSelected) arenaColors.gymRedBright else arenaColors.textMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) Color.White else arenaColors.textMuted
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                // Error or Status Feedback
                AnimatedVisibility(visible = uiState.errorMessage != null) {
                    Surface(
                        color = arenaColors.crimsonSoft,
                        border = BorderStroke(1.dp, arenaColors.gymRedBright),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = uiState.statusBanner != null) {
                    Surface(
                        color = arenaColors.emeraldSoft,
                        border = BorderStroke(1.dp, arenaColors.emerald),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                when (selectedRole) {
                    UserRole.MEMBER -> {
                        linkedMember?.let { syncedMember ->
                            GymPremiumCard(highlightBorder = true) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArenaAvatar(
                                        fullName = syncedMember.fullName,
                                        photoPath = syncedMember.photoPath,
                                        photoThumbBase64 = syncedMember.photoThumbBase64,
                                        size = 46.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Rounded.VerifiedUser,
                                                contentDescription = null,
                                                tint = arenaColors.emerald,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Linked Member Found",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = arenaColors.emerald
                                            )
                                        }
                                        Text(
                                            text = syncedMember.fullName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White
                                        )
                                        MemberIdChip(syncedMember.memberId)
                                    }
                                    Button(
                                        onClick = { viewModel.signInWithLinkedMember(syncedMember) },
                                        modifier = Modifier.testTag("linked_member_quick_login_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = arenaColors.gymRed,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Text("Open Pass")
                                    }
                                }
                            }
                        }

                        // Member Mode Chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MemberAuthMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = memberMode == mode,
                                    onClick = {
                                        memberMode = mode
                                        viewModel.clearFeedback()
                                    },
                                    label = { Text(mode.label, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("member_mode_${mode.name.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = arenaColors.charcoal,
                                        labelColor = arenaColors.textMuted,
                                        selectedContainerColor = arenaColors.gymRedSoft,
                                        selectedLabelColor = Color.White
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = memberMode == mode,
                                        borderColor = arenaColors.border,
                                        selectedBorderColor = arenaColors.gymRed
                                    )
                                )
                            }
                        }

                        GymPremiumCard(
                            highlightBorder = true,
                            showDumbbellWatermark = true
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                when (memberMode) {
                                    MemberAuthMode.MEMBER_ID -> {
                                        DumbbellSectionHeader(
                                            title = "Member ID Login",
                                            subtitle = "Sign in with your unique CFA ID (e.g. CFA001) and password."
                                        )
                                        OutlinedTextField(
                                            value = memberIdInput,
                                            onValueChange = { memberIdInput = it.uppercase() },
                                            label = { Text("Unique Member ID") },
                                            placeholder = { Text("CFA001") },
                                            leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("member_id_input")
                                        )
                                        OutlinedTextField(
                                            value = memberPassword,
                                            onValueChange = { memberPassword = it },
                                            label = { Text("Password") },
                                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                            trailingIcon = {
                                                IconButton(onClick = { showMemberPassword = !showMemberPassword }) {
                                                    Icon(
                                                        if (showMemberPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = "Toggle password"
                                                    )
                                                }
                                            },
                                            visualTransformation = if (showMemberPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("member_password_input")
                                        )
                                        GymActionButton(
                                            onClick = { viewModel.loginMemberWithId(memberIdInput, memberPassword) },
                                            enabled = !uiState.isLoading,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("member_login_button")
                                        ) {
                                            if (uiState.isLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                            } else {
                                                Text("Sign In to Member Portal")
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                memberIdInput = "CFA001"
                                                memberPassword = "123456"
                                            },
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text("Fill Demo Member (CFA001)", color = arenaColors.gymRedBright)
                                        }
                                    }

                                    MemberAuthMode.MOBILE_OTP -> {
                                        DumbbellSectionHeader(
                                            title = "Mobile + OTP Sign In",
                                            subtitle = "Enter your registered 10-digit mobile number to receive a 6-digit code."
                                        )
                                        OutlinedTextField(
                                            value = otpMobile,
                                            onValueChange = { otpMobile = it.filter { ch -> ch.isDigit() }.take(10) },
                                            label = { Text("10-Digit Mobile Number") },
                                            placeholder = { Text("9811223344") },
                                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("otp_mobile_input")
                                        )

                                        val challenge = uiState.otpChallenge
                                        if (challenge != null) {
                                            Surface(
                                                color = arenaColors.matteBlack,
                                                border = BorderStroke(1.dp, arenaColors.gymRed),
                                                shape = MaterialTheme.shapes.small,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Rounded.Sms, contentDescription = null, tint = arenaColors.gymRedBright)
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = "Simulated SMS Verification Code",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = arenaColors.gymRedBright
                                                        )
                                                        Text(
                                                            text = "${challenge.demoOtpCode}  (valid ${challenge.expiresInMinutes}m for ${challenge.memberId})",
                                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }

                                            OutlinedTextField(
                                                value = otpCodeInput,
                                                onValueChange = { otpCodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                                                label = { Text("Enter 6-Digit OTP") },
                                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                singleLine = true,
                                                colors = gymTextFieldColors(),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("otp_code_input")
                                            )

                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                GymActionButton(
                                                    onClick = { viewModel.requestOtp(otpMobile) },
                                                    isBlackRedOutlineStyle = true,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Resend OTP")
                                                }
                                                GymActionButton(
                                                    onClick = { viewModel.verifyOtp(otpMobile, otpCodeInput) },
                                                    enabled = !uiState.isLoading,
                                                    modifier = Modifier
                                                        .weight(1.4f)
                                                        .testTag("verify_otp_button")
                                                ) {
                                                    Text("Verify & Sign In")
                                                }
                                            }
                                        } else {
                                            GymActionButton(
                                                onClick = { viewModel.requestOtp(otpMobile) },
                                                enabled = !uiState.isLoading,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(50.dp)
                                                    .testTag("send_otp_button")
                                            ) {
                                                Text("Send 6-Digit OTP")
                                            }
                                            TextButton(
                                                onClick = { otpMobile = "9811223344" },
                                                modifier = Modifier.align(Alignment.End)
                                            ) {
                                                Text("Use Demo Mobile (9811223344)", color = arenaColors.gymRedBright)
                                            }
                                        }
                                    }

                                    MemberAuthMode.REGISTER -> {
                                        DumbbellSectionHeader(
                                            title = "New Member Registration",
                                            subtitle = "Your unique Member ID (e.g. CFA005) will be assigned automatically."
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ArenaAvatar(
                                                fullName = regName.ifBlank { "New" },
                                                photoPath = regPhotoPath,
                                                size = 56.dp
                                            )
                                            GymActionButton(
                                                onClick = {
                                                    photoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                isBlackRedOutlineStyle = true,
                                                modifier = Modifier.testTag("register_pick_photo_button")
                                            ) {
                                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = arenaColors.gymRedBright)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(if (regPhotoPath == null) "Add Photo" else "Change Photo")
                                            }
                                        }
                                        OutlinedTextField(
                                            value = regName,
                                            onValueChange = { regName = it },
                                            label = { Text("Full Name") },
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("register_name_input")
                                        )
                                        OutlinedTextField(
                                            value = regMobile,
                                            onValueChange = { regMobile = it.filter { c -> c.isDigit() }.take(10) },
                                            label = { Text("10-Digit Mobile Number") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("register_mobile_input")
                                        )
                                        OutlinedTextField(
                                            value = regEmail,
                                            onValueChange = { regEmail = it },
                                            label = { Text("Google Email (for Cloud Sync)") },
                                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("register_email_input")
                                        )
                                        OutlinedTextField(
                                            value = regPassword,
                                            onValueChange = { regPassword = it },
                                            label = { Text("Create Password (min 4 chars)") },
                                            visualTransformation = PasswordVisualTransformation(),
                                            singleLine = true,
                                            colors = gymTextFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("register_password_input")
                                        )

                                        Text("Select Membership Plan", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                        PlanSelectionRow(
                                            plans = plans,
                                            selectedPlanId = regPlanId,
                                            onSelect = { regPlanId = it }
                                        )

                                        Text("Payment Method", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(PaymentMethod.UPI, PaymentMethod.ONLINE_CARD, PaymentMethod.CASH).forEach { method ->
                                                FilterChip(
                                                    selected = regPaymentMethod == method,
                                                    onClick = { regPaymentMethod = method },
                                                    label = { Text(method.label) },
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

                                        if (regPaymentMethod != PaymentMethod.CASH) {
                                            OutlinedTextField(
                                                value = regTxnRef,
                                                onValueChange = { regTxnRef = it },
                                                label = { Text("Transaction / UPI Ref (Optional)") },
                                                singleLine = true,
                                                colors = gymTextFieldColors(),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }

                                        GymActionButton(
                                            onClick = {
                                                viewModel.selfRegisterMember(
                                                    fullName = regName,
                                                    contactNumber = regMobile,
                                                    password = regPassword,
                                                    planId = regPlanId,
                                                    paymentMethod = regPaymentMethod,
                                                    transactionRef = regTxnRef,
                                                    photoPath = regPhotoPath,
                                                    memberEmail = regEmail
                                                )
                                            },
                                            enabled = !uiState.isLoading,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("register_submit_button")
                                        ) {
                                            Text("Register & Generate Member ID")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    UserRole.MANAGER -> {
                        val mgrStaff = staffAccounts.firstOrNull { it.staffKey == "MANAGER" }
                        StaffLoginCard(
                            title = "Manager Login",
                            subtitle = "Kartik Sharma · Operational Gym Access",
                            avatarRes = null,
                            avatarName = "Kartik Sharma",
                            username = managerUsername,
                            onUsernameChange = { managerUsername = it },
                            pin = managerPin,
                            onPinChange = { managerPin = it },
                            showPin = showStaffPin,
                            onToggleShowPin = { showStaffPin = !showStaffPin },
                            isLoading = uiState.isLoading,
                            defaultHint = if (mgrStaff?.isDefaultPin == true) "Initial setup PIN: 8001 (Owner can change anytime)" else null,
                            onQuickFill = if (mgrStaff?.isDefaultPin == true) {
                                {
                                    managerUsername = "kartik.sharma"
                                    managerPin = "8001"
                                }
                            } else null,
                            onSubmit = { viewModel.loginStaff(UserRole.MANAGER, managerUsername, managerPin) },
                            testTagPrefix = "manager"
                        )
                    }

                    UserRole.OWNER -> {
                        val ownerStaff = staffAccounts.firstOrNull { it.staffKey == "OWNER" }
                        StaffLoginCard(
                            title = "Owner Login",
                            subtitle = "Mr. Anku Chauhan · Full Administrative Control",
                            avatarRes = R.drawable.img_owner_anku,
                            avatarName = "Mr. Anku Chauhan",
                            username = ownerUsername,
                            onUsernameChange = { ownerUsername = it },
                            pin = ownerPin,
                            onPinChange = { ownerPin = it },
                            showPin = showStaffPin,
                            onToggleShowPin = { showStaffPin = !showStaffPin },
                            isLoading = uiState.isLoading,
                            defaultHint = if (ownerStaff?.isDefaultPin == true) "Initial setup PIN: 9001 (Change in Admin Settings)" else null,
                            onQuickFill = if (ownerStaff?.isDefaultPin == true) {
                                {
                                    ownerUsername = "anku.chauhan"
                                    ownerPin = "9001"
                                }
                            } else null,
                            onSubmit = { viewModel.loginStaff(UserRole.OWNER, ownerUsername, ownerPin) },
                            testTagPrefix = "owner"
                        )
                    }
                }

                CloudSyncStatusBanner(
                    status = syncStatus,
                    onRetryClick = { viewModel.retryCloudSync() }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAppQrDialog) {
        AppQrShareDialog(onDismiss = { showAppQrDialog = false })
    }
}

@Composable
private fun StaffLoginCard(
    title: String,
    subtitle: String,
    avatarRes: Int?,
    avatarName: String,
    username: String,
    onUsernameChange: (String) -> Unit,
    pin: String,
    onPinChange: (String) -> Unit,
    showPin: Boolean,
    onToggleShowPin: () -> Unit,
    isLoading: Boolean,
    defaultHint: String?,
    onQuickFill: (() -> Unit)?,
    onSubmit: () -> Unit,
    testTagPrefix: String
) {
    val arenaColors = LocalArenaColors.current
    GymPremiumCard(
        highlightBorder = true,
        showDumbbellWatermark = true
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (avatarRes != null) {
                    ArenaAvatar(
                        fullName = avatarName,
                        photoPath = null,
                        size = 54.dp,
                        fallbackDrawableRes = avatarRes,
                        modifier = Modifier.testTag("${testTagPrefix}_profile_photo")
                    )
                } else {
                    DumbbellStickerBadge(size = 54.dp, useHexCrest = true)
                }
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = arenaColors.gymRedBright)
                }
            }

            OutlinedTextField(
                value = username,
                onValueChange = onUsernameChange,
                label = { Text("Staff Username") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                colors = gymTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_username_input")
            )
            OutlinedTextField(
                value = pin,
                onValueChange = onPinChange,
                label = { Text("Security PIN / Password") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onToggleShowPin) {
                        Icon(
                            if (showPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle PIN"
                        )
                    }
                },
                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                colors = gymTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_pin_input")
            )

            if (defaultHint != null) {
                Surface(
                    color = arenaColors.matteBlack,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = defaultHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = arenaColors.gymRedBright,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            GymActionButton(
                onClick = onSubmit,
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("${testTagPrefix}_login_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text("Sign In as ${title.removeSuffix(" Login")}")
                }
            }

            if (onQuickFill != null) {
                TextButton(
                    onClick = onQuickFill,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Fill Initial Setup Credentials", color = arenaColors.gymRedBright)
                }
            }
        }
    }
}

@Composable
fun PlanSelectionRow(
    plans: List<MembershipPlanEntity>,
    selectedPlanId: String,
    onSelect: (String) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plans.forEach { plan ->
            val selected = plan.id == selectedPlanId
            Surface(
                color = if (selected) arenaColors.gymRedSoft.copy(alpha = 0.75f) else arenaColors.matteBlack,
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) arenaColors.gymRed else arenaColors.border
                ),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onSelect(plan.id) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = plan.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            if (plan.isFeatured) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = arenaColors.gymRed,
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = "POPULAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${plan.durationMonths} Month${if (plan.durationMonths > 1) "s" else ""} · ${plan.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = arenaColors.textMuted
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = ArenaFormatters.formatInr(plan.feeInr),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (selected) Color.White else arenaColors.gymRedBright
                    )
                }
            }
        }
    }
}
