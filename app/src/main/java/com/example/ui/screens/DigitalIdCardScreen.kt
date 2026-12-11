package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipStatus
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.MemberIdChip
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.util.ArenaFormatters
import com.example.util.BarcodeQrEncoder

enum class ScanCodeMode(val label: String) {
    BOTH("QR + Barcode"),
    QR_ONLY("QR Code"),
    BARCODE_ONLY("Barcode")
}

@Composable
fun DigitalIdCardContent(
    member: MemberEntity,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    val status = member.computeStatus()
    var scanMode by remember { mutableStateOf(ScanCodeMode.BOTH) }
    var deskScanBoost by remember { mutableStateOf(false) }

    val qrPayload = remember(member.memberId, status, member.nextFeeDueDate) {
        "CFA|${member.memberId}|${status.name}|${ArenaFormatters.todayDateKey(member.nextFeeDueDate)}"
    }
    val qrMatrix = remember(qrPayload) {
        BarcodeQrEncoder.encodeQrV3L(qrPayload)
    }
    val barcodeModules = remember(member.memberId) {
        BarcodeQrEncoder.encodeCode128B(member.memberId)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(arenaColors.matteBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Scan Display Controls
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScanCodeMode.entries.forEach { mode ->
                FilterChip(
                    selected = scanMode == mode,
                    onClick = { scanMode = mode },
                    label = { Text(mode.label, maxLines = 1) },
                    modifier = Modifier.weight(1f).testTag("id_card_mode_${mode.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = arenaColors.charcoal,
                        labelColor = arenaColors.textMuted,
                        selectedContainerColor = arenaColors.gymRedSoft,
                        selectedLabelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = scanMode == mode,
                        borderColor = arenaColors.border,
                        selectedBorderColor = arenaColors.gymRed
                    )
                )
            }
        }

        // Premium Black & Red Metallic Digital ID Card
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .testTag("digital_membership_id_card"),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(
                1.6.dp,
                Brush.linearGradient(
                    listOf(
                        arenaColors.gymRedBright,
                        arenaColors.gymRed.copy(alpha = 0.5f),
                        arenaColors.gymRedBright
                    )
                )
            ),
            shadowElevation = 14.dp
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Image(
                    painter = painterResource(id = R.drawable.img_arena_card_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.24f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xF00B0B0B),
                                    Color(0xEC171717),
                                    Color(0xF51A0505)
                                )
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        arenaColors.gymRed.copy(alpha = 0.25f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                                    radius = size.maxDimension * 0.5f
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.12f),
                                radius = size.maxDimension * 0.5f
                            )
                        }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Gym Branding & Live Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DumbbellStickerBadge(size = 38.dp, useHexCrest = true)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "CHAUHAN FITNESS ARENA",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "OFFICIAL MEMBER ID PASS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = arenaColors.gymRedBright
                                )
                            }
                        }

                        StatusBadge(
                            status = status,
                            modifier = Modifier.testTag("id_card_status_badge")
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Member Photo + Unique CFA ID + Name
                    ArenaAvatar(
                        fullName = member.fullName,
                        photoPath = member.photoPath,
                        photoThumbBase64 = member.photoThumbBase64,
                        size = 96.dp,
                        modifier = Modifier.testTag("id_card_member_photo")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = member.fullName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MemberIdChip(
                            memberId = member.memberId,
                            modifier = Modifier.testTag("id_card_cfa_chip")
                        )
                        if (status == MembershipStatus.ACTIVE || status == MembershipStatus.EXPIRING_SOON) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "Verified member",
                                    tint = arenaColors.emerald,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Verified",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = arenaColors.emerald
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = arenaColors.gymRed.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(14.dp))

                    // Membership Details Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IdMetaCell(
                            label = "MEMBERSHIP PLAN",
                            value = member.planName,
                            accent = arenaColors.gymRedBright,
                            modifier = Modifier.weight(1f)
                        )
                        IdMetaCell(
                            label = "VALID UNTIL",
                            value = ArenaFormatters.formatDate(member.nextFeeDueDate),
                            accent = when (status) {
                                MembershipStatus.OVERDUE -> arenaColors.gymRedBright
                                MembershipStatus.EXPIRING_SOON -> arenaColors.amber
                                else -> arenaColors.emerald
                            },
                            modifier = Modifier.weight(1f),
                            alignEnd = true
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IdMetaCell(
                            label = "MEMBER SINCE",
                            value = ArenaFormatters.formatDate(member.registrationDate),
                            accent = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        IdMetaCell(
                            label = "MOBILE",
                            value = "+91 ${member.contactNumber}",
                            accent = Color.White,
                            modifier = Modifier.weight(1f),
                            alignEnd = true
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // High-Contrast White Quiet-Zone Container for QR Code & Barcode
                    Surface(
                        color = if (deskScanBoost) Color.White else Color(0xFFF9FAFC),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (scanMode == ScanCodeMode.BOTH || scanMode == ScanCodeMode.QR_ONLY) {
                                Box(
                                    modifier = Modifier
                                        .size(if (scanMode == ScanCodeMode.QR_ONLY) 196.dp else 156.dp)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .testTag("id_card_qr_canvas")
                                ) {
                                    QrCodeCanvas(
                                        matrix = qrMatrix,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            if (scanMode == ScanCodeMode.BOTH || scanMode == ScanCodeMode.BARCODE_ONLY) {
                                BarcodeCanvas(
                                    modules = barcodeModules,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (scanMode == ScanCodeMode.BARCODE_ONLY) 76.dp else 54.dp)
                                        .testTag("id_card_barcode_canvas")
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            Text(
                                text = member.memberId,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF0B0B0B)
                            )
                            Text(
                                text = "Scan at Chauhan Fitness Arena front desk for check-in",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF4B5565),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Scan Contrast Toggle Pill
                    Surface(
                        onClick = { deskScanBoost = !deskScanBoost },
                        color = if (deskScanBoost) arenaColors.gymRedSoft else arenaColors.matteBlack,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (deskScanBoost) arenaColors.gymRed else arenaColors.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BrightnessHigh,
                                contentDescription = null,
                                tint = if (deskScanBoost) arenaColors.gymRedBright else arenaColors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (deskScanBoost) "High-Contrast Scanner Mode ON" else "Boost Scan Contrast",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (deskScanBoost) Color.White else arenaColors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalIdCardFullScreen(
    member: MemberEntity,
    onBack: () -> Unit
) {
    val arenaColors = LocalArenaColors.current
    Scaffold(
        containerColor = arenaColors.matteBlack,
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = arenaColors.gymRedBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DIGITAL MEMBER ID",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("id_card_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = arenaColors.charcoal
                    )
                )
                HorizontalDivider(color = arenaColors.gymRed.copy(alpha = 0.45f), thickness = 1.dp)
            }
        }
    ) { innerPadding ->
        DigitalIdCardContent(
            member = member,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Composable
private fun IdMetaCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false
) {
    val arenaColors = LocalArenaColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = arenaColors.textMuted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = accent
        )
    }
}

@Composable
private fun QrCodeCanvas(
    matrix: BarcodeQrEncoder.QrMatrix,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val count = matrix.size
        val cellSize = size.minDimension / count
        val offsetX = (size.width - cellSize * count) / 2f
        val offsetY = (size.height - cellSize * count) / 2f

        for (r in 0 until count) {
            for (c in 0 until count) {
                if (matrix.get(r, c)) {
                    drawRect(
                        color = Color(0xFF0B0B0B),
                        topLeft = Offset(offsetX + c * cellSize, offsetY + r * cellSize),
                        size = Size(cellSize + 0.5f, cellSize + 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BarcodeCanvas(
    modules: List<Boolean>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (modules.isEmpty()) return@Canvas
        val barUnit = size.width / modules.size.toFloat()
        modules.forEachIndexed { idx, isBlack ->
            if (isBlack) {
                drawRect(
                    color = Color(0xFF0B0B0B),
                    topLeft = Offset(idx * barUnit, 0f),
                    size = Size(barUnit + 0.35f, size.height)
                )
            }
        }
    }
}
