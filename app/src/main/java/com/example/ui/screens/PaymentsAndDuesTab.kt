package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.UserRole
import com.example.ui.components.DumbbellSectionHeader
import com.example.ui.components.GymPremiumCard
import com.example.ui.components.MemberIdChip
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.ui.viewmodel.ArenaAnalytics
import com.example.util.ArenaFormatters

private enum class PayFilter(val label: String) {
    ALL("All"),
    CASH("Cash"),
    UPI("UPI"),
    ONLINE("Online")
}

@Composable
fun PaymentsAndDuesTab(
    role: UserRole,
    analytics: ArenaAnalytics,
    payments: List<PaymentEntity>,
    permissions: ManagerPermissionsEntity,
    onRecordPaymentClick: () -> Unit,
    onViewReceipt: (PaymentEntity) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    var filter by remember { mutableStateOf(PayFilter.ALL) }

    val canCollect = role == UserRole.OWNER || permissions.canRecordCashUpi || permissions.canProcessOnlinePayments
    val canReceipts = role == UserRole.OWNER || permissions.canGenerateReceipts

    val filtered = remember(payments, filter) {
        payments.filter { p ->
            when (filter) {
                PayFilter.ALL -> true
                PayFilter.CASH -> p.paymentMethod == PaymentMethod.CASH.name
                PayFilter.UPI -> p.paymentMethod == PaymentMethod.UPI.name
                PayFilter.ONLINE -> p.paymentMethod == PaymentMethod.ONLINE_CARD.name ||
                    p.paymentMethod == PaymentMethod.ONLINE_NETBANKING.name
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canCollect) {
                FloatingActionButton(
                    onClick = onRecordPaymentClick,
                    containerColor = arenaColors.gymRed,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("payments_fab_record")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Record Payment")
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
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GymPremiumCard(highlightBorder = true, showDumbbellWatermark = true) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            DumbbellSectionHeader(title = "Revenue & Collections Ledger")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("TODAY", style = MaterialTheme.typography.labelSmall, color = arenaColors.textMuted)
                                    Text(
                                        ArenaFormatters.formatInr(analytics.todayCollectionInr),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = arenaColors.gymRedBright
                                    )
                                }
                                Column {
                                    Text("THIS MONTH", style = MaterialTheme.typography.labelSmall, color = arenaColors.textMuted)
                                    Text(
                                        ArenaFormatters.formatInr(analytics.monthCollectionInr),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = arenaColors.emerald
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("TOTAL LEDGER", style = MaterialTheme.typography.labelSmall, color = arenaColors.textMuted)
                                    Text(
                                        ArenaFormatters.formatInr(analytics.totalRevenueInr),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PayFilter.entries.forEach { pf ->
                            FilterChip(
                                selected = filter == pf,
                                onClick = { filter = pf },
                                label = { Text(pf.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = arenaColors.charcoal,
                                    labelColor = arenaColors.textMuted,
                                    selectedContainerColor = arenaColors.gymRedSoft,
                                    selectedLabelColor = Color.White
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = filter == pf,
                                    borderColor = arenaColors.border,
                                    selectedBorderColor = arenaColors.gymRed
                                )
                            )
                        }
                    }
                }

                items(filtered, key = { it.receiptNumber }) { payment ->
                    GymPremiumCard(
                        onClick = if (canReceipts) { { onViewReceipt(payment) } } else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(payment.memberName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    MemberIdChip(payment.memberId)
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${payment.planName} · ${payment.paymentMethod.replace("_", " ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = arenaColors.textMuted
                                )
                                Text(
                                    text = "${payment.receiptNumber} · ${ArenaFormatters.formatDateTime(payment.paymentDate)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = arenaColors.textSubtle
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = ArenaFormatters.formatInr(payment.amountInr),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = arenaColors.emerald
                                )
                                if (canReceipts) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        color = arenaColors.matteBlack,
                                        border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.55f)),
                                        shape = MaterialTheme.shapes.extraSmall
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.ReceiptLong,
                                                contentDescription = "View Receipt",
                                                tint = arenaColors.gymRedBright,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "Receipt",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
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
