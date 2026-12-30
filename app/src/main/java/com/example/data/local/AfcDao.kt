package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AuditLogEntity
import com.example.data.model.CredentialEntity
import com.example.data.model.JourneyEntity
import com.example.data.model.ServerLedgerEntity
import com.example.data.model.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AfcDao {
    // --- Credentials ---
    @Query("SELECT * FROM credentials ORDER BY createdAtMillis ASC")
    fun observeCredentials(): Flow<List<CredentialEntity>>

    @Query("SELECT * FROM credentials ORDER BY createdAtMillis ASC")
    suspend fun getAllCredentials(): List<CredentialEntity>

    @Query("SELECT * FROM credentials WHERE credentialId = :id LIMIT 1")
    suspend fun getCredentialById(id: String): CredentialEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCredential(credential: CredentialEntity)

    @Update
    suspend fun updateCredential(credential: CredentialEntity)

    @Query("SELECT COUNT(*) FROM credentials")
    suspend fun countCredentials(): Int

    // --- Journeys ---
    @Query("SELECT * FROM journeys ORDER BY entryTimestampMillis DESC")
    fun observeJourneys(): Flow<List<JourneyEntity>>

    @Query("SELECT * FROM journeys WHERE credentialId = :credentialId AND status = 'IN_PROGRESS' ORDER BY entryTimestampMillis DESC LIMIT 1")
    suspend fun getActiveJourney(credentialId: String): JourneyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertJourney(journey: JourneyEntity)

    @Update
    suspend fun updateJourney(journey: JourneyEntity)

    // --- Transactions / Offline Queue ---
    @Query("SELECT * FROM transactions ORDER BY createdAtMillis DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE syncStatus = 'PENDING' ORDER BY createdAtMillis ASC")
    suspend fun getPendingTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE syncStatus = 'SYNCED' ORDER BY createdAtMillis DESC LIMIT 1")
    suspend fun getLatestSyncedTransaction(): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionIgnore(transaction: TransactionEntity): Long

    @Query("UPDATE transactions SET syncStatus = :status, syncAttempts = syncAttempts + 1, syncedAtMillis = :syncedAt WHERE transactionId = :txId")
    suspend fun updateTransactionSync(txId: String, status: String, syncedAt: Long)

    // --- Audit Logs (Rejections & Declines) ---
    @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLog(log: AuditLogEntity)

    // --- Mock Central Server Ledger ---
    @Query("SELECT * FROM server_ledger ORDER BY receivedAtMillis DESC")
    fun observeServerLedger(): Flow<List<ServerLedgerEntity>>

    @Query("SELECT COUNT(*) FROM server_ledger WHERE transactionId = :txId")
    suspend fun serverHasTransaction(txId: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertServerLedgerIgnore(entry: ServerLedgerEntity): Long

    // --- Reset Demo ---
    @Query("DELETE FROM credentials")
    suspend fun clearCredentials()

    @Query("DELETE FROM journeys")
    suspend fun clearJourneys()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()

    @Query("DELETE FROM server_ledger")
    suspend fun clearServerLedger()
}
