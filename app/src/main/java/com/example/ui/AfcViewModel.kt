package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AfcDatabase
import com.example.data.local.StationRepository
import com.example.data.model.AuditLogEntity
import com.example.data.model.CredentialEntity
import com.example.data.model.GateDirection
import com.example.data.model.JourneyEntity
import com.example.data.model.JourneyStatus
import com.example.data.model.OpenPaymentOutcome
import com.example.data.model.PaymentType
import com.example.data.model.ServerLedgerEntity
import com.example.data.model.Station
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionKind
import com.example.domain.AfcRepository
import com.example.domain.FareCalculator
import com.example.domain.GateDecision
import com.example.domain.SyncBatchReport
import com.example.domain.TimeFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppRole(val label: String) {
    PASSENGER("Passenger"),
    GATE("Gate"),
    OPERATOR("Operator")
}

data class StationMetric(
    val station: Station,
    val entries: Int,
    val exits: Int,
    val revenueSen: Int,
    val rejectedTaps: Int
)

data class OperatorSnapshot(
    val totalEntries: Int = 0,
    val totalExits: Int = 0,
    val approvedRevenueSen: Int = 0,
    val serverRevenueSen: Int = 0,
    val serverRecordCount: Int = 0,
    val rejectedTaps: Int = 0,
    val unpaidAccountsCount: Int = 0,
    val totalUnpaidSen: Int = 0,
    val pendingSyncCount: Int = 0,
    val syncedCount: Int = 0,
    val duplicateIgnoredCount: Int = 0,
    val availableDates: List<String> = emptyList(),
    val stationMetrics: List<StationMetric> = emptyList(),
    val filteredAuditLogs: List<AuditLogEntity> = emptyList(),
    val unpaidCredentials: List<CredentialEntity> = emptyList()
)

data class AfcUiState(
    val currentRole: AppRole = AppRole.PASSENGER,
    val stations: List<Station> = emptyList(),
    val credentials: List<CredentialEntity> = emptyList(),
    val journeys: List<JourneyEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val serverLedger: List<ServerLedgerEntity> = emptyList(),
    // Gate screen state
    val gateStationCode: String = "PY01",
    val gateDirection: GateDirection = GateDirection.ENTRY,
    val gateOpenPaymentOutcome: OpenPaymentOutcome = OpenPaymentOutcome.APPROVE,
    val selectedCredentialId: String? = null,
    val lastGateDecision: GateDecision? = null,
    // Operator filter state
    val filterDateKey: String? = null, // null = All dates
    val filterStationCode: String? = null, // null = All 36 stations
    val lastSyncReport: SyncBatchReport? = null,
    // Transient user banner
    val snackbarMessage: String? = null
) {
    val gateStation: Station?
        get() = stations.find { it.code == gateStationCode } ?: stations.firstOrNull()

    val operatorSnapshot: OperatorSnapshot
        get() {
            val todayKey = TimeFormat.dateKey(System.currentTimeMillis())
            val allDates = buildSet {
                add(todayKey)
                journeys.forEach { add(it.dateKey) }
                transactions.forEach { add(it.dateKey) }
                auditLogs.forEach { add(it.dateKey) }
            }.sortedDescending()

            val dateFilteredTx = transactions.filter { filterDateKey == null || it.dateKey == filterDateKey }
            val dateFilteredAudit = auditLogs.filter { filterDateKey == null || it.dateKey == filterDateKey }
            val dateFilteredServer = serverLedger.filter { filterDateKey == null || it.dateKey == filterDateKey }

            val matchingTx = dateFilteredTx.filter { filterStationCode == null || it.stationCode == filterStationCode }
            val matchingAudit = dateFilteredAudit.filter { filterStationCode == null || it.stationCode == filterStationCode }
            val matchingServer = dateFilteredServer.filter { filterStationCode == null || it.stationCode == filterStationCode }

            val stationMetrics = stations.map { st ->
                val stTx = dateFilteredTx.filter { it.stationCode == st.code }
                val stAudit = dateFilteredAudit.filter { it.stationCode == st.code }
                StationMetric(
                    station = st,
                    entries = stTx.count { it.txKind == TransactionKind.ENTRY },
                    exits = stTx.count {
                        it.txKind == TransactionKind.EXIT_FARE || it.txKind == TransactionKind.OPEN_PAYMENT_DECLINE
                    },
                    revenueSen = stTx.filter {
                        it.txKind == TransactionKind.EXIT_FARE && it.approved
                    }.sumOf { it.amountSen },
                    rejectedTaps = stAudit.size
                )
            }.filter { filterStationCode == null || it.station.code == filterStationCode }

            val unpaidCreds = credentials.filter { it.isOpenPayment && (it.isBlocked || it.unpaidBalanceSen > 0) }

            return OperatorSnapshot(
                totalEntries = matchingTx.count { it.txKind == TransactionKind.ENTRY },
                totalExits = matchingTx.count {
                    it.txKind == TransactionKind.EXIT_FARE || it.txKind == TransactionKind.OPEN_PAYMENT_DECLINE
                },
                approvedRevenueSen = matchingTx.filter {
                    it.txKind == TransactionKind.EXIT_FARE && it.approved
                }.sumOf { it.amountSen },
                serverRevenueSen = matchingServer.filter {
                    it.kind == TransactionKind.EXIT_FARE.name && it.approved
                }.sumOf { it.amountSen },
                serverRecordCount = matchingServer.size,
                rejectedTaps = matchingAudit.size,
                unpaidAccountsCount = unpaidCreds.size,
                totalUnpaidSen = unpaidCreds.sumOf { it.unpaidBalanceSen },
                pendingSyncCount = transactions.count { it.txSyncStatus == SyncStatus.PENDING },
                syncedCount = transactions.count { it.txSyncStatus == SyncStatus.SYNCED },
                duplicateIgnoredCount = transactions.count { it.txSyncStatus == SyncStatus.DUPLICATE_IGNORED },
                availableDates = allDates,
                stationMetrics = stationMetrics,
                filteredAuditLogs = matchingAudit,
                unpaidCredentials = unpaidCreds
            )
        }
}

private data class LocalControlState(
    val currentRole: AppRole = AppRole.PASSENGER,
    val gateStationCode: String = "PY01",
    val gateDirection: GateDirection = GateDirection.ENTRY,
    val gateOpenPaymentOutcome: OpenPaymentOutcome = OpenPaymentOutcome.APPROVE,
    val selectedCredentialId: String? = null,
    val lastGateDecision: GateDecision? = null,
    val filterDateKey: String? = null,
    val filterStationCode: String? = null,
    val lastSyncReport: SyncBatchReport? = null,
    val snackbarMessage: String? = null
)

class AfcViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AfcDatabase.getInstance(application)
    val stationRepository = StationRepository.loadFromAssets(application)
    val repository = AfcRepository(
        dao = database.afcDao(),
        stationRepository = stationRepository
    )

    private val controls = MutableStateFlow(
        LocalControlState(
            gateStationCode = stationRepository.stations.firstOrNull()?.code ?: "PY01"
        )
    )

    val uiState: StateFlow<AfcUiState> = combine(
        repository.credentialsFlow,
        repository.journeysFlow,
        repository.transactionsFlow,
        repository.auditLogsFlow,
        combine(repository.serverLedgerFlow, controls) { ledger, ctrl -> ledger to ctrl }
    ) { creds, journeys, txs, audits, (ledger, ctrl) ->
        val selectedId = ctrl.selectedCredentialId
            ?.takeIf { id -> creds.any { it.credentialId == id } }
            ?: creds.firstOrNull()?.credentialId

        AfcUiState(
            currentRole = ctrl.currentRole,
            stations = stationRepository.stations,
            credentials = creds,
            journeys = journeys,
            transactions = txs,
            auditLogs = audits,
            serverLedger = ledger,
            gateStationCode = ctrl.gateStationCode,
            gateDirection = ctrl.gateDirection,
            gateOpenPaymentOutcome = ctrl.gateOpenPaymentOutcome,
            selectedCredentialId = selectedId,
            lastGateDecision = ctrl.lastGateDecision,
            filterDateKey = ctrl.filterDateKey,
            filterStationCode = ctrl.filterStationCode,
            lastSyncReport = ctrl.lastSyncReport,
            snackbarMessage = ctrl.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AfcUiState(stations = stationRepository.stations)
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectRole(role: AppRole) {
        controls.value = controls.value.copy(currentRole = role)
    }

    fun setGateStation(stationCode: String) {
        controls.value = controls.value.copy(gateStationCode = stationCode)
    }

    fun setGateDirection(direction: GateDirection) {
        controls.value = controls.value.copy(gateDirection = direction)
    }

    fun setOpenPaymentOutcome(outcome: OpenPaymentOutcome) {
        controls.value = controls.value.copy(gateOpenPaymentOutcome = outcome)
    }

    fun selectCredential(credentialId: String) {
        controls.value = controls.value.copy(selectedCredentialId = credentialId)
    }

    fun setDateFilter(dateKey: String?) {
        controls.value = controls.value.copy(filterDateKey = dateKey)
    }

    fun setStationFilter(stationCode: String?) {
        controls.value = controls.value.copy(filterStationCode = stationCode)
    }

    fun clearSnackbar() {
        controls.value = controls.value.copy(snackbarMessage = null)
    }

    fun registerCredential(
        label: String,
        holderName: String,
        paymentType: PaymentType,
        mockIssuer: String,
        initialBalanceSen: Int
    ) {
        viewModelScope.launch {
            val created = repository.registerCredential(
                label = label,
                holderName = holderName,
                paymentType = paymentType,
                mockIssuer = mockIssuer,
                initialBalanceSen = initialBalanceSen
            )
            controls.value = controls.value.copy(
                selectedCredentialId = created.credentialId,
                snackbarMessage = "Registered ${created.label} (${created.credentialId})"
            )
        }
    }

    fun topUpCard(credentialId: String, amountSen: Int) {
        viewModelScope.launch {
            val updated = repository.topUpStoredValue(credentialId, amountSen)
            if (updated != null) {
                controls.value = controls.value.copy(
                    snackbarMessage = "Topped up ${FareCalculator.formatRm(amountSen)} · Balance ${FareCalculator.formatRm(updated.balanceSen)}"
                )
            }
        }
    }

    fun settleAccount(credentialId: String) {
        viewModelScope.launch {
            val updated = repository.settleUnpaidAccount(credentialId)
            if (updated != null) {
                controls.value = controls.value.copy(
                    snackbarMessage = "${updated.label} settled and unblocked for entry"
                )
            }
        }
    }

    fun tapGate(credentialIdOverride: String? = null) {
        val state = uiState.value
        val station = state.gateStation ?: return
        val credId = credentialIdOverride ?: state.selectedCredentialId ?: return
        viewModelScope.launch {
            val decision = repository.processGateTap(
                station = station,
                direction = state.gateDirection,
                credentialId = credId,
                openPaymentOutcome = state.gateOpenPaymentOutcome
            )
            controls.value = controls.value.copy(
                selectedCredentialId = credId,
                lastGateDecision = decision
            )
        }
    }

    fun syncQueue() {
        viewModelScope.launch {
            val report = repository.syncPendingQueue()
            val msg = if (report.attempted == 0) {
                "Offline queue is empty — everything is synced"
            } else {
                "Synced ${report.accepted}/${report.attempted} (${report.duplicatesIgnored} duplicate(s) ignored)"
            }
            controls.value = controls.value.copy(
                lastSyncReport = report,
                snackbarMessage = msg
            )
        }
    }

    fun replayDuplicateTest() {
        viewModelScope.launch {
            val report = repository.replayLatestSyncedTransaction()
            val msg = if (report.attempted == 0) {
                "Sync at least one transaction first to test duplicate replay"
            } else {
                "Replayed TXN · Server ignored ${report.duplicatesIgnored} duplicate"
            }
            controls.value = controls.value.copy(
                lastSyncReport = report,
                snackbarMessage = msg
            )
        }
    }

    fun resetDemo() {
        viewModelScope.launch {
            repository.resetDemoData()
            controls.value = LocalControlState(
                currentRole = controls.value.currentRole,
                gateStationCode = stationRepository.stations.firstOrNull()?.code ?: "PY01",
                snackbarMessage = "Demo data reset with 3 starter mock credentials"
            )
        }
    }
}
