package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Nfc
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CredentialEntity
import com.example.data.model.GateDirection
import com.example.data.model.JourneyStatus
import com.example.data.model.OpenPaymentOutcome
import com.example.data.model.Station
import com.example.domain.FareCalculator
import com.example.domain.GateDecision
import com.example.ui.AfcUiState
import com.example.ui.components.CredentialChipRow
import com.example.ui.components.DemoFareDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AfcTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun GateScreen(
    uiState: AfcUiState,
    onStationChange: (String) -> Unit,
    onDirectionChange: (GateDirection) -> Unit,
    onOutcomeChange: (OpenPaymentOutcome) -> Unit,
    onCredentialSelected: (String) -> Unit,
    onTapGate: (credentialIdOverride: String?) -> Unit,
    onSettleBlocked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showStationPicker by remember { mutableStateOf(false) }

    val selectedCredential = uiState.credentials.find { it.credentialId == uiState.selectedCredentialId }
    val activeJourneyCredentialIds = remember(uiState.journeys) {
        uiState.journeys.filter { it.journeyStatus == JourneyStatus.IN_PROGRESS }
            .map { it.credentialId }
            .toSet()
    }
    val storedValueFallbackOptions = remember(uiState.credentials, activeJourneyCredentialIds) {
        uiState.credentials.filter {
            it.isStoredValue &&
                it.balanceSen >= FareCalculator.MIN_ENTRY_BALANCE_SEN &&
                it.credentialId !in activeJourneyCredentialIds
        }
    }

    val station = uiState.gateStation

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Prominent Physical Gate Status Display
        item(key = "gate_display") {
            GateDecisionPanel(
                decision = uiState.lastGateDecision,
                station = station,
                direction = uiState.gateDirection,
                storedValueFallbackOptions = storedValueFallbackOptions,
                onTapFallbackCard = { fallbackCard ->
                    onCredentialSelected(fallbackCard.credentialId)
                    onTapGate(fallbackCard.credentialId)
                },
                onSettleBlocked = onSettleBlocked
            )
        }

        // Station & Direction Controls
        item(key = "gate_controls") {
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
                        Text("Gate Terminal Setup", style = MaterialTheme.typography.titleMedium)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Nfc,
                                    contentDescription = stringResource(R.string.cd_nfc_ready),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "NFC-ready slot",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Station Selector Button
                    if (station != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showStationPicker = true }
                                .testTag("gate_station_selector"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StationCodeBadge(code = station.code)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = station.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Operating stop #${station.index + 1} of ${uiState.stations.size}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "Choose station",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Entry / Exit Segmented Switch
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        GateDirection.entries.forEachIndexed { index, dir ->
                            SegmentedButton(
                                selected = uiState.gateDirection == dir,
                                onClick = { onDirectionChange(dir) },
                                shape = SegmentedButtonDefaults.itemShape(index, GateDirection.entries.size),
                                modifier = Modifier.testTag("gate_dir_${dir.name}")
                            ) {
                                Text(dir.label.uppercase(), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Open Payment Exit Charge Simulator (teaching control)
                    AnimatedVisibility(
                        visible = uiState.gateDirection == GateDirection.EXIT && selectedCredential?.isOpenPayment == true
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Post-exit mock account charge outcome:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                OpenPaymentOutcome.entries.forEachIndexed { index, outcome ->
                                    SegmentedButton(
                                        selected = uiState.gateOpenPaymentOutcome == outcome,
                                        onClick = { onOutcomeChange(outcome) },
                                        shape = SegmentedButtonDefaults.itemShape(index, OpenPaymentOutcome.entries.size),
                                        modifier = Modifier.testTag("open_pay_outcome_${outcome.name}")
                                    ) {
                                        Text(
                                            if (outcome == OpenPaymentOutcome.APPROVE) "Simulate Approve"
                                            else "Simulate Decline"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Primary Tap Action
                    Button(
                        onClick = { onTapGate(null) },
                        enabled = selectedCredential != null && station != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("gate_tap_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sensors,
                            contentDescription = stringResource(R.string.cd_tap_card),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedCredential != null) {
                                "TAP ${uiState.gateDirection.label.uppercase()} · ${selectedCredential.label}"
                            } else {
                                "Select a card or token"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item(key = "disclaimer") {
            DemoFareDisclaimerBanner()
        }

        // On-Screen Card/Token Selector
        item(key = "selector_header") {
            SectionHeader(
                title = "Select Card or Token",
                subtitle = "On-screen reader simulation · swap to NfcAdapter later"
            )
        }

        items(uiState.credentials, key = { it.credentialId }) { cred ->
            CredentialChipRow(
                credential = cred,
                isSelected = cred.credentialId == uiState.selectedCredentialId,
                isActiveTrip = cred.credentialId in activeJourneyCredentialIds,
                onClick = { onCredentialSelected(cred.credentialId) },
                modifier = Modifier.testTag("gate_select_${cred.credentialId}")
            )
        }
    }

    if (showStationPicker) {
        StationPickerDialog(
            title = "Select Gate Station",
            stations = uiState.stations,
            selectedCode = uiState.gateStationCode,
            onSelect = { chosen ->
                if (chosen != null) onStationChange(chosen.code)
            },
            onDismiss = { showStationPicker = false }
        )
    }
}

@Composable
private fun GateDecisionPanel(
    decision: GateDecision?,
    station: Station?,
    direction: GateDirection,
    storedValueFallbackOptions: List<CredentialEntity>,
    onTapFallbackCard: (CredentialEntity) -> Unit,
    onSettleBlocked: (String) -> Unit
) {
    AnimatedContent(
        targetState = decision,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "gate_decision_transition"
    ) { current ->
        if (current == null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gate_status_panel"),
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0A433E), Color(0xFF145E58))
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Sensors,
                                contentDescription = null,
                                tint = AfcTheme.colors.lineBadgeFill,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "GATE READY",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${station?.displayLabel ?: "Select station"} · ${direction.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Choose a mock card or token below, then tap the gate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        } else {
            val isOpen = current.isOpen
            val isWarnedExit = current.isOpen && current.postExitDeclined
            val bgColor = when {
                isWarnedExit -> AfcTheme.colors.warningContainer
                isOpen -> AfcTheme.colors.gateOpenContainer
                else -> AfcTheme.colors.gateClosedContainer
            }
            val accentColor = when {
                isWarnedExit -> AfcTheme.colors.warning
                isOpen -> AfcTheme.colors.gateOpen
                else -> AfcTheme.colors.gateClosed
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gate_status_panel"),
                shape = RoundedCornerShape(24.dp),
                color = bgColor,
                border = BorderStroke(2.dp, accentColor)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    isWarnedExit -> Icons.Rounded.WarningAmber
                                    isOpen -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.DoNotDisturbOn
                                },
                                contentDescription = if (isOpen) {
                                    stringResource(R.string.cd_open_gate)
                                } else {
                                    stringResource(R.string.cd_closed_gate)
                                },
                                tint = accentColor,
                                modifier = Modifier.size(44.dp)
                            )
                            Column {
                                Text(
                                    text = current.headline,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = accentColor,
                                    modifier = Modifier.testTag("gate_decision_headline")
                                )
                                Text(
                                    text = "${current.station.code} ${current.station.name} · ${current.direction.label}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accentColor.copy(alpha = 0.88f)
                                )
                            }
                        }
                        if (current.postExitDeclined) {
                            StatusPill(
                                text = "UNPAID",
                                containerColor = AfcTheme.colors.gateClosed,
                                contentColor = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = current.reason,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("gate_decision_reason")
                    )

                    if (current.fareBreakdown != null || current.transactionId != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = accentColor.copy(alpha = 0.25f))
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            current.fareBreakdown?.let { fb ->
                                Column {
                                    Text(
                                        text = "Fare (${fb.stationsTravelled} stop(s) · demo fare, not official)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = FareCalculator.formatRm(fb.finalFareSen) +
                                            if (fb.capApplied) " (capped RM6.00)" else "",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            current.transactionId?.let { txId ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = txId,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Stored-value fallback when open-payment token is blocked/unpaid
                    if (current.offerStoredValueFallback && current.credential != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Fallback Options",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onSettleBlocked(current.credential.credentialId) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("gate_settle_blocked_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Settle Account", maxLines = 1)
                                    }
                                    val firstFallback = storedValueFallbackOptions.firstOrNull()
                                    if (firstFallback != null && current.direction == GateDirection.ENTRY) {
                                        Button(
                                            onClick = { onTapFallbackCard(firstFallback) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("gate_stored_value_fallback_button"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.AccountBalanceWallet,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Use SVC", maxLines = 1)
                                        }
                                    }
                                }
                                if (storedValueFallbackOptions.isNotEmpty() && current.direction == GateDirection.ENTRY) {
                                    Text(
                                        text = "Ready fallback: ${storedValueFallbackOptions.first().label} (${FareCalculator.formatRm(storedValueFallbackOptions.first().balanceSen)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
