package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AuditLogEntity
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionEntity
import com.example.domain.FareCalculator
import com.example.domain.TimeFormat
import com.example.ui.AfcUiState
import com.example.ui.StationMetric
import com.example.ui.components.DemoFareDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AfcTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

private enum class OperatorTab(val label: String) {
    STATIONS("Stations"),
    AUDIT("Audit Log"),
    QUEUE("Queue")
}

@Composable
fun OperatorScreen(
    uiState: AfcUiState,
    onDateFilterChange: (String?) -> Unit,
    onStationFilterChange: (String?) -> Unit,
    onSyncNow: () -> Unit,
    onReplayDuplicate: () -> Unit,
    onSettleAccount: (String) -> Unit,
    onResetDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(OperatorTab.STATIONS) }
    var showStationPicker by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val snapshot = uiState.operatorSnapshot
    val filterStationName = uiState.filterStationCode?.let { code ->
        uiState.stations.find { it.code == code }?.displayLabel ?: code
    } ?: "All 36 stations"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Filters Row
        item(key = "filters") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Operator Console Filters", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.testTag("operator_reset_demo_button")
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    // Date Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.filterDateKey == null,
                            onClick = { onDateFilterChange(null) },
                            label = { Text("All dates") },
                            modifier = Modifier.testTag("filter_date_all")
                        )
                        snapshot.availableDates.forEach { dk ->
                            FilterChip(
                                selected = uiState.filterDateKey == dk,
                                onClick = { onDateFilterChange(dk) },
                                label = { Text(TimeFormat.shortDate(dk)) },
                                modifier = Modifier.testTag("filter_date_$dk")
                            )
                        }
                    }

                    // Station Filter Dropdown Bar
                    OutlinedButton(
                        onClick = { showStationPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("operator_station_filter_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Station: $filterStationName",
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // KPI Bento Summary
        item(key = "kpis") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Entries",
                        value = "${snapshot.totalEntries}",
                        subtitle = "Approved taps",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Exits",
                        value = "${snapshot.totalExits}",
                        subtitle = "Completed trips",
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Revenue",
                        value = FareCalculator.formatRm(snapshot.approvedRevenueSen),
                        subtitle = "Demo fare, not official",
                        accent = AfcTheme.colors.gateOpen,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Rejected",
                        value = "${snapshot.rejectedTaps}",
                        subtitle = "Audit log events",
                        accent = AfcTheme.colors.gateClosed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Offline Sync Queue & Mock Central Server Panel
        item(key = "sync_panel") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column {
                                Text("Offline Queue & Central Server", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Server ignores duplicate transaction IDs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniSyncCounter("Queued", "${snapshot.pendingSyncCount}", AfcTheme.colors.warning, Modifier.weight(1f))
                        MiniSyncCounter("Synced", "${snapshot.syncedCount}", AfcTheme.colors.gateOpen, Modifier.weight(1f))
                        MiniSyncCounter("Dupes", "${snapshot.duplicateIgnoredCount}", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        MiniSyncCounter("Server", FareCalculator.formatRm(snapshot.serverRevenueSen), MaterialTheme.colorScheme.primary, Modifier.weight(1.3f))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncNow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("operator_sync_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Sync,
                                contentDescription = stringResource(R.string.cd_sync_queue),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Synchronise (${snapshot.pendingSyncCount})")
                        }
                        OutlinedButton(
                            onClick = onReplayDuplicate,
                            modifier = Modifier.testTag("operator_replay_dup_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Test Dup")
                        }
                    }
                }
            }
        }

        // Unpaid Accounts Panel
        if (snapshot.unpaidCredentials.isNotEmpty()) {
            item(key = "unpaid_panel") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = AfcTheme.colors.gateClosedContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, AfcTheme.colors.gateClosed.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Block,
                                contentDescription = null,
                                tint = AfcTheme.colors.gateClosed,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                "Unpaid Open-Payment Accounts (${snapshot.unpaidAccountsCount} · ${FareCalculator.formatRm(snapshot.totalUnpaidSen)})",
                                style = MaterialTheme.typography.titleSmall,
                                color = AfcTheme.colors.gateClosed
                            )
                        }
                        snapshot.unpaidCredentials.forEach { cred ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cred.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text(
                                        "${cred.credentialId} · Owes ${FareCalculator.formatRm(cred.unpaidBalanceSen)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AfcTheme.colors.gateClosed
                                    )
                                }
                                TextButton(onClick = { onSettleAccount(cred.credentialId) }) {
                                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Settle")
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "disclaimer") {
            DemoFareDisclaimerBanner()
        }

        // Sub-Tabs: Stations | Audit Log | Queue
        item(key = "tabs") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OperatorTab.entries.forEachIndexed { index, tab ->
                    val label = when (tab) {
                        OperatorTab.STATIONS -> "Stations (${snapshot.stationMetrics.size})"
                        OperatorTab.AUDIT -> "Audit (${snapshot.filteredAuditLogs.size})"
                        OperatorTab.QUEUE -> "Queue (${uiState.transactions.size})"
                    }
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(index, OperatorTab.entries.size),
                        modifier = Modifier.testTag("operator_tab_${tab.name}")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        when (activeTab) {
            OperatorTab.STATIONS -> {
                items(snapshot.stationMetrics, key = { it.station.code }) { metric ->
                    StationMetricRow(metric = metric)
                }
            }
            OperatorTab.AUDIT -> {
                if (snapshot.filteredAuditLogs.isEmpty()) {
                    item(key = "audit_empty") {
                        EmptyInfoCard(
                            title = "No rejected taps recorded",
                            body = "Double tap-ins, exits without entry, insufficient balance, and declined open-payment charges appear here."
                        )
                    }
                } else {
                    items(snapshot.filteredAuditLogs, key = { it.id }) { log ->
                        AuditLogRow(log = log)
                    }
                }
            }
            OperatorTab.QUEUE -> {
                if (uiState.transactions.isEmpty()) {
                    item(key = "queue_empty") {
                        EmptyInfoCard(
                            title = "No queued transactions yet",
                            body = "Every entry, exit fare, top-up, and settlement receives a unique transaction ID."
                        )
                    }
                } else {
                    items(uiState.transactions, key = { it.transactionId }) { tx ->
                        TransactionQueueRow(tx = tx)
                    }
                }
            }
        }
    }

    if (showStationPicker) {
        StationPickerDialog(
            title = "Filter by Station",
            stations = uiState.stations,
            selectedCode = uiState.filterStationCode,
            allowAllOption = true,
            onSelect = { chosen -> onStationFilterChange(chosen?.code) },
            onDismiss = { showStationPicker = false }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Teaching Demo?") },
            text = { Text("This clears local journeys, transactions, audit logs, and mock server ledger, and restores the 3 starter mock credentials.") },
            confirmButton = {
                Button(
                    onClick = {
                        onResetDemo()
                        showResetConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_reset_demo_button")
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniSyncCounter(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StationMetricRow(metric: StationMetric) {
    val hasActivity = metric.entries > 0 || metric.exits > 0 || metric.rejectedTaps > 0
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (hasActivity) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        border = BorderStroke(
            width = 1.dp,
            color = if (hasActivity) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StationCodeBadge(code = metric.station.code, compact = true)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = metric.station.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "In ${metric.entries} · Out ${metric.exits} · Rej ${metric.rejectedTaps}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = FareCalculator.formatRm(metric.revenueSen),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (metric.revenueSen > 0) AfcTheme.colors.gateOpen else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AuditLogRow(log: AuditLogEntity) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, AfcTheme.colors.gateClosed.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                Icons.Rounded.ReportProblem,
                contentDescription = null,
                tint = AfcTheme.colors.gateClosed,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = log.reason.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = AfcTheme.colors.gateClosed
                    )
                    StationCodeBadge(code = log.stationCode, compact = true)
                }
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${log.credentialLabel} (${log.credentialId}) · ${log.gateDirection.label} · ${TimeFormat.dateTime(log.timestampMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TransactionQueueRow(tx: TransactionEntity) {
    val pillColors = when (tx.txSyncStatus) {
        SyncStatus.PENDING -> AfcTheme.colors.warningContainer to AfcTheme.colors.warning
        SyncStatus.SYNCED -> AfcTheme.colors.gateOpenContainer to AfcTheme.colors.gateOpen
        SyncStatus.DUPLICATE_IGNORED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tx.transactionId,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily)
                )
                StatusPill(
                    text = tx.txSyncStatus.label.uppercase(),
                    containerColor = pillColors.first,
                    contentColor = pillColors.second
                )
            }
            Text(
                text = "${tx.txKind.label} · ${tx.note}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${tx.stationCode} · ${tx.credentialLabel} · ${TimeFormat.timeOnly(tx.createdAtMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (tx.amountSen > 0) {
                    Text(
                        text = FareCalculator.formatRm(tx.amountSen),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (tx.approved) AfcTheme.colors.gateOpen else AfcTheme.colors.gateClosed
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyInfoCard(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
