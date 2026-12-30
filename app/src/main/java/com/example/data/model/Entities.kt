package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "credentials")
data class CredentialEntity(
    @PrimaryKey val credentialId: String,
    val label: String,
    val holderName: String,
    val paymentType: String, // PaymentType.name
    val mockIssuer: String, // e.g., "Demo Transit Wallet" or "Mock Token Bank"
    val balanceSen: Int = 0, // Stored value only; integer sen
    val unpaidBalanceSen: Int = 0, // Open payment debt in integer sen
    val isBlocked: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val type: PaymentType get() = PaymentType.valueOf(paymentType)
    val isStoredValue: Boolean get() = type == PaymentType.STORED_VALUE
    val isOpenPayment: Boolean get() = type == PaymentType.OPEN_PAYMENT
}

@Entity(
    tableName = "journeys",
    indices = [
        Index(value = ["credentialId"]),
        Index(value = ["status"]),
        Index(value = ["dateKey"])
    ]
)
data class JourneyEntity(
    @PrimaryKey val journeyId: String,
    val credentialId: String,
    val credentialLabel: String,
    val paymentType: String, // PaymentType.name
    val entryStationCode: String,
    val entryStationName: String,
    val entryIndex: Int,
    val entryTimestampMillis: Long,
    val exitStationCode: String? = null,
    val exitStationName: String? = null,
    val exitIndex: Int? = null,
    val exitTimestampMillis: Long? = null,
    val stationsTravelled: Int? = null,
    val fareSen: Int? = null,
    val status: String, // JourneyStatus.name
    val dateKey: String // yyyy-MM-dd
) {
    val type: PaymentType get() = PaymentType.valueOf(paymentType)
    val journeyStatus: JourneyStatus get() = JourneyStatus.valueOf(status)
}

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["syncStatus"]),
        Index(value = ["stationCode"]),
        Index(value = ["dateKey"]),
        Index(value = ["credentialId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val transactionId: String,
    val journeyId: String?,
    val credentialId: String,
    val credentialLabel: String,
    val paymentType: String,
    val kind: String, // TransactionKind.name
    val stationCode: String,
    val stationName: String,
    val amountSen: Int, // Revenue / value moved in integer sen
    val approved: Boolean,
    val note: String,
    val syncStatus: String, // SyncStatus.name
    val syncAttempts: Int = 0,
    val syncedAtMillis: Long? = null,
    val createdAtMillis: Long,
    val dateKey: String // yyyy-MM-dd
) {
    val type: PaymentType get() = PaymentType.valueOf(paymentType)
    val txKind: TransactionKind get() = TransactionKind.valueOf(kind)
    val txSyncStatus: SyncStatus get() = SyncStatus.valueOf(syncStatus)
}

@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["stationCode"]),
        Index(value = ["dateKey"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val credentialId: String,
    val credentialLabel: String,
    val paymentType: String,
    val stationCode: String,
    val stationName: String,
    val direction: String, // GateDirection.name
    val rejectReason: String, // RejectReason.name
    val message: String,
    val timestampMillis: Long,
    val dateKey: String // yyyy-MM-dd
) {
    val reason: RejectReason get() = RejectReason.valueOf(rejectReason)
    val gateDirection: GateDirection get() = GateDirection.valueOf(direction)
}

/**
 * Authoritative ledger of the mock central server, stored locally in Room so server-side
 * deduplication and revenue totals persist across app restarts during the teaching demo.
 * Primary key [transactionId] guarantees idempotent ingestion (duplicates are ignored).
 */
@Entity(tableName = "server_ledger")
data class ServerLedgerEntity(
    @PrimaryKey val transactionId: String,
    val stationCode: String,
    val kind: String,
    val amountSen: Int,
    val approved: Boolean,
    val receivedAtMillis: Long,
    val dateKey: String
)
