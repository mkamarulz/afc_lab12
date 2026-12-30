package com.example.domain

import com.example.data.local.AfcDao
import com.example.data.model.ServerLedgerEntity
import com.example.data.model.TransactionEntity

enum class ServerIngestResult {
    ACCEPTED,
    DUPLICATE_IGNORED
}

data class SyncBatchReport(
    val attempted: Int,
    val accepted: Int,
    val duplicatesIgnored: Int,
    val syncedAtMillis: Long
)

interface CentralServerClient {
    suspend fun ingest(transaction: TransactionEntity, nowMillis: Long): ServerIngestResult
}

/**
 * In-memory idempotent central server used by unit tests.
 */
class InMemoryMockCentralServer : CentralServerClient {
    private val seenIds = mutableSetOf<String>()
    private val acceptedTransactions = mutableListOf<TransactionEntity>()

    val receivedCount: Int get() = acceptedTransactions.size
    val totalApprovedRevenueSen: Int
        get() = acceptedTransactions.filter { it.approved }.sumOf { it.amountSen }

    override suspend fun ingest(transaction: TransactionEntity, nowMillis: Long): ServerIngestResult {
        return if (seenIds.add(transaction.transactionId)) {
            acceptedTransactions.add(transaction)
            ServerIngestResult.ACCEPTED
        } else {
            ServerIngestResult.DUPLICATE_IGNORED
        }
    }
}

/**
 * Room-backed mock central server so deduplicated ledger state persists across restarts.
 * Uses `INSERT OR IGNORE` on primary key [ServerLedgerEntity.transactionId].
 */
class RoomMockCentralServer(private val dao: AfcDao) : CentralServerClient {
    override suspend fun ingest(transaction: TransactionEntity, nowMillis: Long): ServerIngestResult {
        val entry = ServerLedgerEntity(
            transactionId = transaction.transactionId,
            stationCode = transaction.stationCode,
            kind = transaction.kind,
            amountSen = transaction.amountSen,
            approved = transaction.approved,
            receivedAtMillis = nowMillis,
            dateKey = transaction.dateKey
        )
        val rowId = dao.insertServerLedgerIgnore(entry)
        return if (rowId != -1L) {
            ServerIngestResult.ACCEPTED
        } else {
            ServerIngestResult.DUPLICATE_IGNORED
        }
    }
}
