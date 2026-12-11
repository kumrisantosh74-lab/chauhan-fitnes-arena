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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberEntity
import com.example.data.model.UserRole
import com.example.ui.components.ArenaAvatar
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.MemberIdChip
import com.example.ui.components.gymTextFieldColors
import com.example.ui.theme.LocalArenaColors
import com.example.util.ArenaFormatters

@Composable
fun AttendanceTab(
    role: UserRole,
    members: List<MemberEntity>,
    todayAttendance: List<AttendanceEntity>,
    permissions: ManagerPermissionsEntity,
    onToggleAttendance: (String) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var search by remember { mutableStateOf("") }
    val canManage = role == UserRole.OWNER || permissions.canManageAttendance

    val todayMap = remember(todayAttendance) {
        todayAttendance.associateBy { it.memberId }
    }
    val activeMembers = remember(members, search) {
        val q = search.trim().lowercase()
        members.filter { !it.isDeactivated }.filter {
            q.isEmpty() || it.fullName.lowercase().contains(q) || it.memberId.lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GymPremiumCard(highlightBorder = true, showDumbbellWatermark = true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            DumbbellStickerBadge(size = 44.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("TODAY'S ATTENDANCE", style = MaterialTheme.typography.labelSmall, color = arenaColors.gymRedBright)
                                Text(
                                    text = "${todayAttendance.size} Checked In Today",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                            }
                        }
                        Surface(
                            color = arenaColors.emeraldSoft,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, arenaColors.emerald.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "${todayAttendance.count { it.checkOutTime == null }} Inside",
                                style = MaterialTheme.typography.labelMedium,
                                color = arenaColors.emerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (!canManage) {
                item {
                    Surface(
                        color = arenaColors.crimsonSoft,
                        border = BorderStroke(1.dp, arenaColors.gymRedBright),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Attendance marking is currently disabled by Owner Mr. Anku Chauhan.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                DumbbellSectionHeader(title = "Floor Check-In / Check-Out")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Filter member by name or CFA ID...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    colors = gymTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(activeMembers, key = { it.memberId }) { member ->
                val record = todayMap[member.memberId]
                GymPremiumCard(highlightBorder = record != null && record.checkOutTime == null) {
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
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(member.fullName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                MemberIdChip(member.memberId)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val statusText = when {
                                record == null -> "Not checked in today"
                                record.checkOutTime == null -> "In since ${ArenaFormatters.formatTime(record.checkInTime)}"
                                else -> "${ArenaFormatters.formatTime(record.checkInTime)} – ${ArenaFormatters.formatTime(record.checkOutTime)}"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (record != null && record.checkOutTime == null) arenaColors.emerald else arenaColors.textMuted
                            )
                        }

                        when {
                            record == null -> Button(
                                onClick = { onToggleAttendance(member.memberId) },
                                enabled = canManage,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = arenaColors.gymRed,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("Check In")
                            }
                            record.checkOutTime == null -> OutlinedButton(
                                onClick = { onToggleAttendance(member.memberId) },
                                enabled = canManage,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, arenaColors.amber),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = arenaColors.matteBlack,
                                    contentColor = arenaColors.amber
                                )
                            ) {
                                Text("Check Out", color = arenaColors.amber)
                            }
                            else -> Text(
                                "Done",
                                style = MaterialTheme.typography.labelMedium,
                                color = arenaColors.textMuted
                            )
                        }
                    }
                }
            }
        }
    }
}
