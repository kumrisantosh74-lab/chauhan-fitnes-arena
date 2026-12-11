package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.MemberIdChip
import com.example.ui.components.StatusBadge
import com.example.ui.components.gymTextFieldColors
import com.example.ui.theme.LocalArenaColors
import com.example.util.ArenaFormatters

private enum class MemberFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    EXPIRING("Expiring Soon"),
    OVERDUE("Overdue"),
    DEACTIVATED("Deactivated")
}

@Composable
fun MembersManagementTab(
    role: UserRole,
    members: List<MemberEntity>,
    permissions: ManagerPermissionsEntity,
    onAddMemberClick: () -> Unit,
    onSelectMember: (MemberEntity) -> Unit,
    onCollectFeeClick: (MemberEntity) -> Unit,
    onQuickCheckInClick: (MemberEntity) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(MemberFilter.ALL) }

    val canRegister = role == UserRole.OWNER || permissions.canRegisterMembers
    val canCollect = role == UserRole.OWNER || permissions.canRecordCashUpi || permissions.canProcessOnlinePayments
    val canAttend = role == UserRole.OWNER || permissions.canManageAttendance

    val filtered = remember(members, query, filter) {
        val q = query.trim().lowercase()
        members.filter { m ->
            val status = m.computeStatus()
            val matchesFilter = when (filter) {
                MemberFilter.ALL -> true
                MemberFilter.ACTIVE -> status == MembershipStatus.ACTIVE
                MemberFilter.EXPIRING -> status == MembershipStatus.EXPIRING_SOON
                MemberFilter.OVERDUE -> status == MembershipStatus.OVERDUE
                MemberFilter.DEACTIVATED -> status == MembershipStatus.DEACTIVATED
            }
            val matchesSearch = q.isEmpty() ||
                m.fullName.lowercase().contains(q) ||
                m.memberId.lowercase().contains(q) ||
                m.contactNumber.contains(q)
            matchesFilter && matchesSearch
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canRegister) {
                FloatingActionButton(
                    onClick = onAddMemberClick,
                    containerColor = arenaColors.gymRed,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("members_fab_add")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Register New Member")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                DumbbellSectionHeader(
                    title = "Member Directory",
                    subtitle = "Showing ${filtered.size} of ${members.size} registered athletes"
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search name, CFA ID, or mobile...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("members_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MemberFilter.entries.forEach { item ->
                        FilterChip(
                            selected = filter == item,
                            onClick = { filter = item },
                            label = { Text(item.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = arenaColors.charcoal,
                                labelColor = arenaColors.textMuted,
                                selectedContainerColor = arenaColors.gymRedSoft,
                                selectedLabelColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = filter == item,
                                borderColor = arenaColors.border,
                                selectedBorderColor = arenaColors.gymRed
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.memberId }) { member ->
                        val status = member.computeStatus()
                        GymPremiumCard(
                            highlightBorder = status == MembershipStatus.OVERDUE,
                            onClick = { onSelectMember(member) },
                            modifier = Modifier.testTag("member_card_${member.memberId}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArenaAvatar(
                                        fullName = member.fullName,
                                        photoPath = member.photoPath,
                                        photoThumbBase64 = member.photoThumbBase64,
                                        size = 48.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = member.fullName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            MemberIdChip(member.memberId)
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "+91 ${member.contactNumber} · ${member.planName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = arenaColors.textMuted
                                        )
                                    }
                                    StatusBadge(status)
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Due: ${ArenaFormatters.formatDate(member.nextFeeDueDate)} (${ArenaFormatters.formatInr(member.planFeeInr)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (status == MembershipStatus.OVERDUE) arenaColors.gymRedBright else arenaColors.textMuted
                                    )
                                    Row {
                                        if (canAttend && !member.isDeactivated) {
                                            IconButton(onClick = { onQuickCheckInClick(member) }) {
                                                Icon(
                                                    Icons.Rounded.HowToReg,
                                                    contentDescription = "Check in ${member.fullName}",
                                                    tint = arenaColors.emerald,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                        if (canCollect) {
                                            IconButton(onClick = { onCollectFeeClick(member) }) {
                                                Icon(
                                                    Icons.Rounded.Payments,
                                                    contentDescription = "Collect fee from ${member.fullName}",
                                                    tint = arenaColors.gymRedBright,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
