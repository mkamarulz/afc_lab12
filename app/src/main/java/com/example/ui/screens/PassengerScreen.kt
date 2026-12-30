package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CredentialEntity
import com.example.data.model.JourneyEntity
import com.example.data.model.JourneyStatus
import com.example.data.model.PaymentType
import com.example.data.model.Station
import com.example.domain.FareCalculator
import com.example.domain.TimeFormat
import com.example.ui.AfcUiState
import com.example.ui.components.DemoFareDisclaimerBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.AfcTheme
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun PassengerScreen(
    uiState: AfcUiState,
    onRegisterCredential: (label: String, holder: String, type: PaymentType, issuer: String, initialSen: Int) -> Unit,
    onTopUp: (credentialId: String, amountSen: Int) -> Unit,
    onSettleAccount: (credentialId: String) -> Unit,
    onQuickGoToGate: (credentialId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showRegisterDialog by remember { mutableStateOf(false) }
    var topUpTarget by remember { mutableStateOf<CredentialEntity?>(null) }
    var estOriginCode by remember(uiState.stations) {
        mutableStateOf(uiState.stations.firstOrNull()?.code ?: "PY01")
    }
    var estDestCode by remember(uiState.stations) {
        mutableStateOf(uiState.stations.find { it.code == "PY23" }?.code ?: uiState.stations.lastOrNull()?.code ?: "PY41")
    }
    var pickerTarget by remember { mutableStateOf<String?>(null) } // "ORIGIN" | "DEST"

    val activeCredentialIds = remember(uiState.journeys) {
        uiState.journeys.filter { it.journeyStatus == JourneyStatus.IN_PROGRESS }
            .map { it.credentialId }
            .toSet()
    }

    val originStation = uiState.stations.find { it.code == estOriginCode } ?: uiState.stations.firstOrNull()
    val destStation = uiState.stations.find { it.code == estDestCode } ?: uiState.stations.lastOrNull()
    val estimate = remember(originStation, destStation) {
        if (originStation != null && destStation != null) {
            FareCalculator.calculateByIndices(originStation.index, destStation.index)
        } else null
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Line Banner
        item(key = "hero") {
            PassengerHeroBanner(
                stationCount = uiState.stations.size,
                credentialCount = uiState.credentials.size,
                journeyCount = uiState.journeys.size
            )
        }

        item(key = "disclaimer") {
            DemoFareDisclaimerBanner()
        }

        // Credentials Section
        item(key = "creds_header") {
            SectionHeader(
                title = "Cards & Open Tokens",
                subtitle = "Mock credentials only · select on screen at Gate",
                trailing = {
                    Button(
                        onClick = { showRegisterDialog = true },
                        modifier = Modifier.testTag("register_credential_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_add_credential),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Register")
                    }
                }
            )
        }

        if (uiState.credentials.isEmpty()) {
            item(key = "creds_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No mock cards or tokens yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Register a stored-value card or open-payment token to start.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.credentials, key = { it.credentialId }) { cred ->
                WalletCredentialCard(
                    credential = cred,
                    inTrip = cred.credentialId in activeCredentialIds,
                    onTopUpClick = { topUpTarget = cred },
                    onSettleClick = { onSettleAccount(cred.credentialId) },
                    onUseAtGateClick = { onQuickGoToGate(cred.credentialId) }
                )
            }
        }

        // Demo Fare Estimator
        if (originStation != null && destStation != null && estimate != null) {
            item(key = "fare_estimator") {
                FareEstimatorCard(
                    origin = originStation,
                    destination = destStation,
                    estimate = estimate,
                    onPickOrigin = { pickerTarget = "ORIGIN" },
                    onPickDestination = { pickerTarget = "DEST" },
                    onSwap = {
                        val tmp = estOriginCode
                        estOriginCode = estDestCode
                        estDestCode = tmp
                    }
                )
            }
        }

        // Journey History
        item(key = "journeys_header") {
            SectionHeader(
                title = "Journeys & Fares",
                subtitle = "${uiState.journeys.size} recorded trip(s) · demo fare, not official"
            )
        }

        if (uiState.journeys.isEmpty()) {
            item(key = "journeys_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text("No journeys recorded yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Go to the Gate tab to tap Entry at a PY station, then Exit at another.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(uiState.journeys, key = { it.journeyId }) { journey ->
                JourneyHistoryRow(journey = journey)
            }
        }
    }

    if (showRegisterDialog) {
        RegisterCredentialDialog(
            onDismiss = { showRegisterDialog = false },
            onConfirm = { label, holder, type, issuer, initialSen ->
                onRegisterCredential(label, holder, type, issuer, initialSen)
                showRegisterDialog = false
            }
        )
    }

    topUpTarget?.let { target ->
        TopUpDialog(
            credential = target,
            onDismiss = { topUpTarget = null },
            onConfirm = { amountSen ->
                onTopUp(target.credentialId, amountSen)
                topUpTarget = null
            }
        )
    }

    pickerTarget?.let { target ->
        StationPickerDialog(
            title = if (target == "ORIGIN") "Origin Station" else "Destination Station",
            stations = uiState.stations,
            selectedCode = if (target == "ORIGIN") estOriginCode else estDestCode,
            onSelect = { chosen ->
                if (chosen != null) {
                    if (target == "ORIGIN") estOriginCode = chosen.code
                    else estDestCode = chosen.code
                }
            },
            onDismiss = { pickerTarget = null }
        )
    }
}

@Composable
private fun PassengerHeroBanner(
    stationCount: Int,
    credentialCount: Int,
    journeyCount: Int
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF093E3A),
                            Color(0xFF0F5E58),
                            Color(0xFF154E63)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StationCodeBadge(code = "PY01", compact = true)
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(AfcTheme.colors.lineBadgeFill)
                        )
                        StationCodeBadge(code = "PY41", compact = true)
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "MOCK ONLY",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Putrajaya Line AFC",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Integrated Stored Value & Open Payment Teaching Demo",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricPill(value = "$stationCount", label = "Stations", modifier = Modifier.weight(1f))
                    HeroMetricPill(value = "$credentialCount", label = "Cards/Tokens", modifier = Modifier.weight(1f))
                    HeroMetricPill(value = "$journeyCount", label = "Journeys", modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalletCredentialCard(
    credential: CredentialEntity,
    inTrip: Boolean,
    onTopUpClick: () -> Unit,
    onSettleClick: () -> Unit,
    onUseAtGateClick: () -> Unit
) {
    val cardGradient = when {
        credential.isBlocked -> Brush.linearGradient(listOf(Color(0xFF7B1F1F), Color(0xFFB52D2D)))
        credential.isStoredValue -> Brush.linearGradient(listOf(Color(0xFF0D524C), Color(0xFF14766D)))
        else -> Brush.linearGradient(listOf(Color(0xFF1D3F5F), Color(0xFF2B608E)))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("credential_card_${credential.credentialId}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (credential.isBlocked) 1.5.dp else 1.dp,
            color = if (credential.isBlocked) AfcTheme.colors.gateClosed.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column {
            // Styled Transit Card Top Band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardGradient)
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (credential.isStoredValue) {
                                        Icons.Rounded.AccountBalanceWallet
                                    } else {
                                        Icons.Rounded.CreditCard
                                    },
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = credential.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${credential.credentialId} · ${credential.holderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (inTrip) {
                            StatusPill(
                                text = "IN TRIP",
                                containerColor = AfcTheme.colors.lineBadgeFill,
                                contentColor = AfcTheme.colors.lineBadgeInk
                            )
                        } else if (credential.isBlocked) {
                            StatusPill(
                                text = "BLOCKED",
                                containerColor = Color.White.copy(alpha = 0.92f),
                                contentColor = Color(0xFF9F1C1C)
                            )
                        } else {
                            StatusPill(
                                text = credential.type.shortLabel,
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = if (credential.isStoredValue) "STORED VALUE BALANCE" else "OPEN PAYMENT STATUS",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            if (credential.isStoredValue) {
                                Text(
                                    text = FareCalculator.formatRm(credential.balanceSen),
                                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = if (credential.isBlocked) {
                                        "Unpaid ${FareCalculator.formatRm(credential.unpaidBalanceSen)}"
                                    } else {
                                        "Active · Post-exit charge"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                        }
                        if (credential.isStoredValue && credential.balanceSen < FareCalculator.MIN_ENTRY_BALANCE_SEN) {
                            Surface(
                                color = Color(0xFFFFE69D),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Min RM5.00 entry",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF3E2C00),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Action Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (credential.isStoredValue) {
                    Button(
                        onClick = onTopUpClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("topup_btn_${credential.credentialId}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Top Up")
                    }
                } else if (credential.isBlocked) {
                    Button(
                        onClick = onSettleClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settle_btn_${credential.credentialId}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AfcTheme.colors.gateOpen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Settle ${FareCalculator.formatRm(credential.unpaidBalanceSen)}")
                    }
                } else {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = credential.mockIssuer,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onUseAtGateClick,
                    modifier = Modifier.testTag("use_at_gate_${credential.credentialId}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Tap Gate")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FareEstimatorCard(
    origin: Station,
    destination: Station,
    estimate: FareCalculator.FareBreakdown,
    onPickOrigin: () -> Unit,
    onPickDestination: () -> Unit,
    onSwap: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Outlined.Route,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Demo Fare Estimator", style = MaterialTheme.typography.titleMedium)
                }
                StatusPill(
                    text = "NOT OFFICIAL",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EstimatorStationRow("FROM", origin, onClick = onPickOrigin)
                    EstimatorStationRow("TO", destination, onClick = onPickDestination)
                }
                IconButton(
                    onClick = onSwap,
                    modifier = Modifier.testTag("swap_estimator_stations")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "Swap origin and destination",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${estimate.stationsTravelled} stop(s) by list position",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "RM1.20 + (${estimate.stationsTravelled} × RM0.15)" +
                            if (estimate.capApplied) " -> capped RM6.00" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = FareCalculator.formatRm(estimate.finalFareSen),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun EstimatorStationRow(
    label: String,
    station: Station,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(34.dp)
            )
            StationCodeBadge(code = station.code, compact = true)
            Text(
                text = station.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun JourneyHistoryRow(journey: JourneyEntity) {
    val statusColors = when (journey.journeyStatus) {
        JourneyStatus.COMPLETED -> AfcTheme.colors.gateOpenContainer to AfcTheme.colors.gateOpen
        JourneyStatus.IN_PROGRESS -> AfcTheme.colors.warningContainer to AfcTheme.colors.warning
        JourneyStatus.UNPAID -> AfcTheme.colors.gateClosedContainer to AfcTheme.colors.gateClosed
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StationCodeBadge(code = journey.entryStationCode, compact = true)
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    if (journey.exitStationCode != null) {
                        StationCodeBadge(code = journey.exitStationCode, compact = true)
                    } else {
                        Text(
                            "In transit",
                            style = MaterialTheme.typography.labelMedium,
                            color = AfcTheme.colors.warning
                        )
                    }
                }
                StatusPill(
                    text = journey.journeyStatus.label.uppercase(),
                    containerColor = statusColors.first,
                    contentColor = statusColors.second
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(journey.entryStationName)
                            if (journey.exitStationName != null) {
                                append(" -> ")
                                append(journey.exitStationName)
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${journey.credentialLabel} · ${journey.type.shortLabel} · ${TimeFormat.dateTime(journey.entryTimestampMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = journey.fareSen?.let { FareCalculator.formatRm(it) } ?: "—",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (journey.journeyStatus == JourneyStatus.UNPAID) {
                            AfcTheme.colors.gateClosed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    journey.stationsTravelled?.let { stops ->
                        Text(
                            text = "$stops stop(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegisterCredentialDialog(
    onDismiss: () -> Unit,
    onConfirm: (label: String, holder: String, type: PaymentType, issuer: String, initialSen: Int) -> Unit
) {
    var selectedType by remember { mutableStateOf(PaymentType.STORED_VALUE) }
    var label by remember { mutableStateOf("") }
    var holder by remember { mutableStateOf("Demo Student") }
    var mockIssuer by remember { mutableStateOf("Mock Stored Value") }
    var initialBalanceSen by remember { mutableIntStateOf(1000) } // RM10.00 default

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Register Mock Credential", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Never enter real bank card numbers · mock demo only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PaymentType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = selectedType == type,
                            onClick = {
                                selectedType = type
                                mockIssuer = if (type == PaymentType.STORED_VALUE) {
                                    "Mock Stored Value"
                                } else {
                                    "Mock Account Token"
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index, PaymentType.entries.size),
                            modifier = Modifier.testTag("reg_type_${type.name}")
                        ) {
                            Text(type.label)
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(if (selectedType == PaymentType.STORED_VALUE) "Card label" else "Token alias") },
                    placeholder = {
                        Text(if (selectedType == PaymentType.STORED_VALUE) "e.g. Student Wallet" else "e.g. Demo Token B")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_label_input")
                )

                OutlinedTextField(
                    value = holder,
                    onValueChange = { holder = it },
                    label = { Text("Mock passenger name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_holder_input")
                )

                OutlinedTextField(
                    value = mockIssuer,
                    onValueChange = { mockIssuer = it },
                    label = { Text("Mock wallet / issuer label") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(visible = selectedType == PaymentType.STORED_VALUE) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Starting balance (min RM5.00 needed to enter)", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(300, 500, 1000, 2000).forEach { amount ->
                                FilterChip(
                                    selected = initialBalanceSen == amount,
                                    onClick = { initialBalanceSen = amount },
                                    label = { Text(FareCalculator.formatRm(amount)) }
                                )
                            }
                        }
                    }
                }

                if (selectedType == PaymentType.OPEN_PAYMENT) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                "Generates an opaque mock token ID (TOK-XXXXXX). No PAN/card number is requested or stored.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirm(label, holder, selectedType, mockIssuer, initialBalanceSen)
                        },
                        modifier = Modifier.testTag("reg_confirm_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Register")
                    }
                }
            }
        }
    }
}

@Composable
private fun TopUpDialog(
    credential: CredentialEntity,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var amountSen by remember { mutableIntStateOf(1000) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Top Up ${credential.label}", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Current balance: ${FareCalculator.formatRm(credential.balanceSen)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500, 1000, 2000, 5000).forEach { amt ->
                        FilterChip(
                            selected = amountSen == amt,
                            onClick = { amountSen = amt },
                            label = { Text("+${FareCalculator.formatRm(amt)}") },
                            modifier = Modifier.testTag("topup_chip_$amt")
                        )
                    }
                }
                Text(
                    "New balance: ${FareCalculator.formatRm(credential.balanceSen + amountSen)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(amountSen) },
                        modifier = Modifier.testTag("topup_confirm_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Add ${FareCalculator.formatRm(amountSen)}")
                    }
                }
            }
        }
    }
}
