package com.example.domain

import com.example.data.local.AfcDao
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
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class AfcRepository(
    private val dao: AfcDao,
    val stationRepository: StationRepository,
    private val centralServer: CentralServerClient = RoomMockCentralServer(dao),
    val cardReaderSource: CardReaderSource = ManualScreenCardReader()
) {
    val stations: List<Station> get() = stationRepository.stations

    val credentialsFlow: Flow<List<CredentialEntity>> = dao.observeCredentials()
    val journeysFlow: Flow<List<JourneyEntity>> = dao.observeJourneys()
    val transactionsFlow: Flow<List<TransactionEntity>> = dao.observeTransactions()
    val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
    val serverLedgerFlow: Flow<List<ServerLedgerEntity>> = dao.observeServerLedger()

    private fun generateTxId(prefix: String = "TXN"): String {
        return "$prefix-${UUID.randomUUID().toString().take(8).uppercase()}"
    }

    private fun generateJourneyId(): String {
        return "JRN-${UUID.randomUUID().toString().take(8).uppercase()}"
    }

    private fun generateCredentialId(type: PaymentType): String {
        val prefix = if (type == PaymentType.STORED_VALUE) "SVC" else "TOK"
        return "$prefix-${UUID.randomUUID().toString().take(6).uppercase()}"
    }

    /**
     * Seeds realistic mock credentials on first launch so the teaching demo is immediately usable.
     * Uses only clearly fake labels and zero real card numbers.
     */
    suspend fun ensureSeeded() {
        if (dao.countCredentials() > 0) return
        val now = System.currentTimeMillis()
        dao.insertCredential(
            CredentialEntity(
                credentialId = "SVC-DEMO01",
                label = "Transit Wallet Alpha",
                holderName = "Demo Student A",
                paymentType = PaymentType.STORED_VALUE.name,
                mockIssuer = "Mock Stored Value",
                balanceSen = 2000, // RM20.00
                createdAtMillis = now - 3000
            )
        )
        dao.insertCredential(
            CredentialEntity(
                credentialId = "SVC-LOWBAL",
                label = "Low-Balance Card",
                holderName = "Demo Student B",
                paymentType = PaymentType.STORED_VALUE.name,
                mockIssuer = "Mock Stored Value",
                balanceSen = 300, // RM3.00 (< RM5.00 entry threshold)
                createdAtMillis = now - 2000
            )
        )
        dao.insertCredential(
            CredentialEntity(
                credentialId = "TOK-OPEN01",
                label = "Open Token One",
                holderName = "Demo Student A",
                paymentType = PaymentType.OPEN_PAYMENT.name,
                mockIssuer = "Mock Account Token",
                balanceSen = 0,
                unpaidBalanceSen = 0,
                isBlocked = false,
                createdAtMillis = now - 1000
            )
        )
    }

    suspend fun registerCredential(
        label: String,
        holderName: String,
        paymentType: PaymentType,
        mockIssuer: String,
        initialBalanceSen: Int
    ): CredentialEntity {
        val cleanLabel = label.trim().ifEmpty {
            if (paymentType == PaymentType.STORED_VALUE) "Mock Stored Card" else "Mock Account Token"
        }
        val cleanHolder = holderName.trim().ifEmpty { "Demo Passenger" }
        val cleanIssuer = mockIssuer.trim().ifEmpty {
            if (paymentType == PaymentType.STORED_VALUE) "Mock Stored Value" else "Mock Account Token"
        }
        val entity = CredentialEntity(
            credentialId = generateCredentialId(paymentType),
            label = cleanLabel,
            holderName = cleanHolder,
            paymentType = paymentType.name,
            mockIssuer = cleanIssuer,
            balanceSen = if (paymentType == PaymentType.STORED_VALUE) initialBalanceSen.coerceAtLeast(0) else 0,
            unpaidBalanceSen = 0,
            isBlocked = false,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.insertCredential(entity)
        return entity
    }

    suspend fun topUpStoredValue(credentialId: String, amountSen: Int): CredentialEntity? {
        require(amountSen > 0) { "Top-up amount must be positive" }
        val current = dao.getCredentialById(credentialId) ?: return null
        if (!current.isStoredValue) return current
        val updated = current.copy(balanceSen = current.balanceSen + amountSen)
        dao.updateCredential(updated)

        val now = System.currentTimeMillis()
        val firstStation = stations.firstOrNull()
        dao.insertTransactionIgnore(
            TransactionEntity(
                transactionId = generateTxId("TOP"),
                journeyId = null,
                credentialId = current.credentialId,
                credentialLabel = current.label,
                paymentType = current.paymentType,
                kind = TransactionKind.TOP_UP.name,
                stationCode = firstStation?.code ?: "PY01",
                stationName = firstStation?.name ?: "Kwasa Damansara",
                amountSen = amountSen,
                approved = true,
                note = "Top-up ${FareCalculator.formatRm(amountSen)} -> ${FareCalculator.formatRm(updated.balanceSen)}",
                syncStatus = SyncStatus.PENDING.name,
                createdAtMillis = now,
                dateKey = TimeFormat.dateKey(now)
            )
        )
        return updated
    }

    suspend fun settleUnpaidAccount(credentialId: String): CredentialEntity? {
        val current = dao.getCredentialById(credentialId) ?: return null
        if (!current.isOpenPayment || current.unpaidBalanceSen <= 0) return current
        val settledAmount = current.unpaidBalanceSen
        val updated = current.copy(unpaidBalanceSen = 0, isBlocked = false)
        dao.updateCredential(updated)

        val now = System.currentTimeMillis()
        val firstStation = stations.firstOrNull()
        dao.insertTransactionIgnore(
            TransactionEntity(
                transactionId = generateTxId("STL"),
                journeyId = null,
                credentialId = current.credentialId,
                credentialLabel = current.label,
                paymentType = current.paymentType,
                kind = TransactionKind.DEBT_SETTLEMENT.name,
                stationCode = firstStation?.code ?: "PY01",
                stationName = firstStation?.name ?: "Kwasa Damansara",
                amountSen = settledAmount,
                approved = true,
                note = "Unpaid balance ${FareCalculator.formatRm(settledAmount)} settled; token unblocked",
                syncStatus = SyncStatus.PENDING.name,
                createdAtMillis = now,
                dateKey = TimeFormat.dateKey(now)
            )
        )
        return updated
    }

    suspend fun processGateTap(
        station: Station,
        direction: GateDirection,
        credentialId: String,
        openPaymentOutcome: OpenPaymentOutcome = OpenPaymentOutcome.APPROVE,
        nowMillis: Long = System.currentTimeMillis()
    ): GateDecision {
        // Emit tap event through NFC-ready reader abstraction
        cardReaderSource.submitTap(credentialId)

        val credential = dao.getCredentialById(credentialId)
        val activeJourney = credential?.let { dao.getActiveJourney(it.credentialId) }
        val decision = GateDecisionEngine.evaluate(
            station = station,
            direction = direction,
            credential = credential,
            activeJourney = activeJourney,
            openPaymentOutcome = openPaymentOutcome,
            nowMillis = nowMillis
        )
        val dateKey = TimeFormat.dateKey(nowMillis)

        // Log rejection or post-exit decline into audit log
        if (decision.rejectReason != null) {
            dao.insertAuditLog(
                AuditLogEntity(
                    credentialId = credential?.credentialId ?: credentialId,
                    credentialLabel = credential?.label ?: "Unknown",
                    paymentType = credential?.paymentType ?: PaymentType.STORED_VALUE.name,
                    stationCode = station.code,
                    stationName = station.name,
                    direction = direction.name,
                    rejectReason = decision.rejectReason.name,
                    message = decision.reason,
                    timestampMillis = nowMillis,
                    dateKey = dateKey
                )
            )
        }

        if (!decision.isOpen || credential == null) {
            return decision
        }

        return when (direction) {
            GateDirection.ENTRY -> {
                val journeyId = generateJourneyId()
                val txId = generateTxId("ENT")
                dao.insertJourney(
                    JourneyEntity(
                        journeyId = journeyId,
                        credentialId = credential.credentialId,
                        credentialLabel = credential.label,
                        paymentType = credential.paymentType,
                        entryStationCode = station.code,
                        entryStationName = station.name,
                        entryIndex = station.index,
                        entryTimestampMillis = nowMillis,
                        status = JourneyStatus.IN_PROGRESS.name,
                        dateKey = dateKey
                    )
                )
                dao.insertTransactionIgnore(
                    TransactionEntity(
                        transactionId = txId,
                        journeyId = journeyId,
                        credentialId = credential.credentialId,
                        credentialLabel = credential.label,
                        paymentType = credential.paymentType,
                        kind = TransactionKind.ENTRY.name,
                        stationCode = station.code,
                        stationName = station.name,
                        amountSen = 0,
                        approved = true,
                        note = "Entry at ${station.code} ${station.name}",
                        syncStatus = SyncStatus.PENDING.name,
                        createdAtMillis = nowMillis,
                        dateKey = dateKey
                    )
                )
                decision.copy(transactionId = txId)
            }

            GateDirection.EXIT -> {
                val journey = activeJourney ?: return decision
                val breakdown = decision.fareBreakdown ?: return decision
                val txId = generateTxId("EXT")
                val finalStatus = if (decision.postExitDeclined) {
                    JourneyStatus.UNPAID
                } else {
                    JourneyStatus.COMPLETED
                }

                // Update journey
                dao.updateJourney(
                    journey.copy(
                        exitStationCode = station.code,
                        exitStationName = station.name,
                        exitIndex = station.index,
                        exitTimestampMillis = nowMillis,
                        stationsTravelled = breakdown.stationsTravelled,
                        fareSen = breakdown.finalFareSen,
                        status = finalStatus.name
                    )
                )

                // Update credential balance or blocked unpaid status
                when (credential.type) {
                    PaymentType.STORED_VALUE -> {
                        val updatedBal = (credential.balanceSen - breakdown.finalFareSen).coerceAtLeast(0)
                        dao.updateCredential(credential.copy(balanceSen = updatedBal))
                    }
                    PaymentType.OPEN_PAYMENT -> {
                        if (decision.postExitDeclined) {
                            dao.updateCredential(
                                credential.copy(
                                    unpaidBalanceSen = credential.unpaidBalanceSen + breakdown.finalFareSen,
                                    isBlocked = true
                                )
                            )
                        }
                    }
                }

                // Queue transaction for mock central server
                dao.insertTransactionIgnore(
                    TransactionEntity(
                        transactionId = txId,
                        journeyId = journey.journeyId,
                        credentialId = credential.credentialId,
                        credentialLabel = credential.label,
                        paymentType = credential.paymentType,
                        kind = if (decision.postExitDeclined) {
                            TransactionKind.OPEN_PAYMENT_DECLINE.name
                        } else {
                            TransactionKind.EXIT_FARE.name
                        },
                        stationCode = station.code,
                        stationName = station.name,
                        amountSen = breakdown.finalFareSen,
                        approved = !decision.postExitDeclined,
                        note = if (decision.postExitDeclined) {
                            "Declined ${FareCalculator.formatRm(breakdown.finalFareSen)} (${journey.entryStationCode}->${station.code})"
                        } else {
                            "Fare ${FareCalculator.formatRm(breakdown.finalFareSen)} (${journey.entryStationCode}->${station.code}, ${breakdown.stationsTravelled} stop(s))"
                        },
                        syncStatus = SyncStatus.PENDING.name,
                        createdAtMillis = nowMillis,
                        dateKey = dateKey
                    )
                )
                decision.copy(transactionId = txId)
            }
        }
    }

    /**
     * Pushes all PENDING transactions in the offline queue to the mock central server.
     * Any duplicate transaction IDs already stored by the server are ignored safely.
     */
    suspend fun syncPendingQueue(nowMillis: Long = System.currentTimeMillis()): SyncBatchReport {
        val pending = dao.getPendingTransactions()
        var accepted = 0
        var duplicates = 0
        for (tx in pending) {
            when (centralServer.ingest(tx, nowMillis)) {
                ServerIngestResult.ACCEPTED -> {
                    accepted++
                    dao.updateTransactionSync(tx.transactionId, SyncStatus.SYNCED.name, nowMillis)
                }
                ServerIngestResult.DUPLICATE_IGNORED -> {
                    duplicates++
                    dao.updateTransactionSync(tx.transactionId, SyncStatus.DUPLICATE_IGNORED.name, nowMillis)
                }
            }
        }
        return SyncBatchReport(
            attempted = pending.size,
            accepted = accepted,
            duplicatesIgnored = duplicates,
            syncedAtMillis = nowMillis
        )
    }

    /**
     * Teaching helper: replays the most recently synced transaction ID to demonstrate
     * mock central server idempotency (ignores duplicate without double-counting revenue).
     */
    suspend fun replayLatestSyncedTransaction(nowMillis: Long = System.currentTimeMillis()): SyncBatchReport {
        val latest = dao.getLatestSyncedTransaction()
            ?: return SyncBatchReport(0, 0, 0, nowMillis)
        val result = centralServer.ingest(latest, nowMillis)
        return when (result) {
            ServerIngestResult.ACCEPTED -> {
                dao.updateTransactionSync(latest.transactionId, SyncStatus.SYNCED.name, nowMillis)
                SyncBatchReport(1, 1, 0, nowMillis)
            }
            ServerIngestResult.DUPLICATE_IGNORED -> {
                dao.updateTransactionSync(latest.transactionId, SyncStatus.DUPLICATE_IGNORED.name, nowMillis)
                SyncBatchReport(1, 0, 1, nowMillis)
            }
        }
    }

    suspend fun resetDemoData() {
        dao.clearAuditLogs()
        dao.clearTransactions()
        dao.clearJourneys()
        dao.clearServerLedger()
        dao.clearCredentials()
        ensureSeeded()
    }
}
