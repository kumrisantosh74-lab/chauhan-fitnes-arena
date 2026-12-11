package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.ArenaStatCard
import com.example.ui.components.CloudSyncStatusBanner
import com.example.ui.components.CollectionBarChart
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymActionButton
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.MemberIdChip
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalArenaColors
import com.example.ui.viewmodel.ArenaAnalytics
import com.example.util.ArenaFormatters

@Composable
fun StaffOverviewTab(
    role: UserRole,
    displayName: String,
    analytics: ArenaAnalytics,
    members: List<MemberEntity>,
    permissions: ManagerPermissionsEntity,
    syncStatus: CloudSyncStatus,
    onAddMemberClick: () -> Unit,
    onCollectPaymentClick: (String?) -> Unit,
    onCheckInTabClick: () -> Unit,
    onOpenMemberDetail: (MemberEntity) -> Unit,
    onRetrySync: () -> Unit = {}
) {
    val arenaColors = LocalArenaColors.current
    val dueAttentionMembers = members.filter {
        val status = it.computeStatus()
        status == MembershipStatus.OVERDUE || status == MembershipStatus.EXPIRING_SOON
    }.sortedBy { it.nextFeeDueDate }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(arenaColors.matteBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Command Center Card with Dumbbell Stickers & Atmospheric Crimson Glow
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
                    border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_arena_hero),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.25f,
                            modifier = Modifier.matchParentSize()
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xF00B0B0B),
                                            Color(0xDB171717),
                                            Color(0xC82B0606)
                                        )
                                    )
                                )
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            listOf(
                                                arenaColors.gymRed.copy(alpha = 0.26f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.9f, size.height * 0.15f),
                                            radius = size.maxDimension * 0.55f
                                        ),
                                        center = Offset(size.width * 0.9f, size.height * 0.15f),
                                        radius = size.maxDimension * 0.55f
                                    )
                                }
                        )

                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArenaAvatar(
                                    fullName = displayName,
                                    photoPath = null,
                                    size = 58.dp,
                                    fallbackDrawableRes = if (role == UserRole.OWNER) {
                                        R.drawable.img_owner_anku
                                    } else {
                                        null
                                    },
                                    modifier = Modifier.testTag(
                                        if (role == UserRole.OWNER) {
                                            "owner_dashboard_avatar"
                                        } else {
                                            "manager_dashboard_avatar"
                                        }
                                    )
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.FitnessCenter,
                                            contentDescription = null,
                                            tint = arenaColors.gymRedBright,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (role == UserRole.OWNER) "OWNER COMMAND CENTER" else "MANAGER OPERATIONS DESK",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = arenaColors.gymRedBright
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Chauhan Fitness Arena · ${ArenaFormatters.formatDate(System.currentTimeMillis())}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = arenaColors.textMuted
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Surface(
                                        color = arenaColors.gymRed,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = role.label.uppercase(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    DumbbellStickerBadge(size = 34.dp)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val canRegister = role == UserRole.OWNER || permissions.canRegisterMembers
                                val canCollect = role == UserRole.OWNER || permissions.canRecordCashUpi || permissions.canProcessOnlinePayments
                                val canAttend = role == UserRole.OWNER || permissions.canManageAttendance

                                GymActionButton(
                                    onClick = onAddMemberClick,
                                    enabled = canRegister,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("overview_add_member_btn"),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Add Member", maxLines = 1)
                                }

                                GymActionButton(
                                    onClick = { onCollectPaymentClick(null) },
                                    enabled = canCollect,
                                    isBlackRedOutlineStyle = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("overview_collect_fee_btn"),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Payments,
                                        contentDescription = null,
                                        tint = arenaColors.gymRedBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Collect Fee", maxLines = 1)
                                }

                                GymActionButton(
                                    onClick = onCheckInTabClick,
                                    enabled = canAttend,
                                    isBlackRedOutlineStyle = true,
                                    modifier = Modifier.weight(0.95f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.HowToReg,
                                        contentDescription = null,
                                        tint = arenaColors.emerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Check-In", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Responsive KPI Grid (4 columns on tablet/desktop, 2x2 on mobile)
            item {
                DumbbellSectionHeader(
                    title = "Arena Performance Pulse",
                    subtitle = "Live membership, revenue & check-in metrics"
                )
            }

            if (isWide) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ArenaStatCard(
                            title = "Today's Collection",
                            value = ArenaFormatters.formatInr(analytics.todayCollectionInr),
                            subtitle = "${analytics.todayCheckInsCount} check-ins today",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            accentColor = arenaColors.gymRedBright,
                            modifier = Modifier.weight(1f)
                        )
                        ArenaStatCard(
                            title = "Monthly Collection",
                            value = ArenaFormatters.formatInr(analytics.monthCollectionInr),
                            subtitle = "Total: ${ArenaFormatters.formatInr(analytics.totalRevenueInr)}",
                            icon = Icons.Rounded.CalendarMonth,
                            accentColor = arenaColors.emerald,
                            modifier = Modifier.weight(1f)
                        )
                        ArenaStatCard(
                            title = "Active Members",
                            value = "${analytics.activeMembers + analytics.expiringSoonMembers}",
                            subtitle = "${analytics.totalMembers} total · ${analytics.currentlyInsideCount} inside",
                            icon = Icons.Rounded.Groups,
                            accentColor = arenaColors.silverMetal,
                            modifier = Modifier.weight(1f)
                        )
                        ArenaStatCard(
                            title = "Pending / Overdue",
                            value = ArenaFormatters.formatInr(analytics.pendingEstimatedInr),
                            subtitle = "${analytics.overdueMembers} overdue · ${analytics.expiringSoonMembers} due soon",
                            icon = Icons.Rounded.WarningAmber,
                            accentColor = if (analytics.overdueMembers > 0) arenaColors.gymRedBright else arenaColors.amber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ArenaStatCard(
                            title = "Today's Collection",
                            value = ArenaFormatters.formatInr(analytics.todayCollectionInr),
                            subtitle = "${analytics.todayCheckInsCount} check-ins today",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            accentColor = arenaColors.gymRedBright,
                            modifier = Modifier.weight(1f)
                        )
                        ArenaStatCard(
                            title = "Monthly Collection",
                            value = ArenaFormatters.formatInr(analytics.monthCollectionInr),
                            subtitle = "Total: ${ArenaFormatters.formatInr(analytics.totalRevenueInr)}",
                            icon = Icons.Rounded.CalendarMonth,
                            accentColor = arenaColors.emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        ArenaStatCard(
                            title = "Active Members",
                            value = "${analytics.activeMembers + analytics.expiringSoonMembers}",
                            subtitle = "${analytics.totalMembers} total · ${analytics.currentlyInsideCount} inside",
                            icon = Icons.Rounded.Groups,
                            accentColor = arenaColors.silverMetal,
                            modifier = Modifier.weight(1f)
                        )
                        ArenaStatCard(
                            title = "Pending / Overdue",
                            value = ArenaFormatters.formatInr(analytics.pendingEstimatedInr),
                            subtitle = "${analytics.overdueMembers} overdue · ${analytics.expiringSoonMembers} due soon",
                            icon = Icons.Rounded.WarningAmber,
                            accentColor = if (analytics.overdueMembers > 0) arenaColors.gymRedBright else arenaColors.amber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 7-Day Revenue Analytics Card
            item {
                GymPremiumCard(showDumbbellWatermark = true) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                DumbbellSectionHeader(
                                    title = "7-Day Collections",
                                    subtitle = "Cash ${ArenaFormatters.formatInr(analytics.cashTotalInr)} · UPI ${ArenaFormatters.formatInr(analytics.upiTotalInr)} · Online ${ArenaFormatters.formatInr(analytics.onlineTotalInr)}"
                                )
                            }
                            DumbbellStickerBadge(size = 38.dp)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        CollectionBarChart(
                            labels = analytics.last7DaysCollections.map { it.label },
                            values = analytics.last7DaysCollections.map { it.amountInr }
                        )
                    }
                }
            }

            // Upcoming & Overdue Fee Queue
            item {
                DumbbellSectionHeader(
                    title = "Upcoming & Overdue Fees (${dueAttentionMembers.size})",
                    subtitle = "Tap any member card to inspect pass or renew membership"
                )
            }

            if (dueAttentionMembers.isEmpty()) {
                item {
                    GymPremiumCard {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DumbbellStickerBadge(size = 34.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "All active members are up to date with their membership fees.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = arenaColors.emerald
                            )
                        }
                    }
                }
            } else {
                items(dueAttentionMembers, key = { it.memberId }) { member ->
                    val status = member.computeStatus()
                    val days = ArenaFormatters.daysUntil(member.nextFeeDueDate)
                    val dueLabel = if (days < 0) "${-days}d overdue" else "Due in ${days}d"

                    GymPremiumCard(
                        highlightBorder = status == MembershipStatus.OVERDUE,
                        onClick = { onOpenMemberDetail(member) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArenaAvatar(
                                fullName = member.fullName,
                                photoPath = member.photoPath,
                                photoThumbBase64 = member.photoThumbBase64,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(member.fullName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    MemberIdChip(member.memberId)
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${member.planName} (${ArenaFormatters.formatInr(member.planFeeInr)}) · $dueLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (status == MembershipStatus.OVERDUE) arenaColors.gymRedBright else arenaColors.amber
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StatusBadge(status)
                                if (role == UserRole.OWNER || permissions.canRecordCashUpi || permissions.canProcessOnlinePayments) {
                                    TextButton(onClick = { onCollectPaymentClick(member.memberId) }) {
                                        Text("Collect", color = arenaColors.gymRedBright)
                                    }
                                }
                            }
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
