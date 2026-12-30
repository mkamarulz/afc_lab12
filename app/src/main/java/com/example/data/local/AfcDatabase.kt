package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AuditLogEntity
import com.example.data.model.CredentialEntity
import com.example.data.model.JourneyEntity
import com.example.data.model.ServerLedgerEntity
import com.example.data.model.TransactionEntity

@Database(
    entities = [
        CredentialEntity::class,
        JourneyEntity::class,
        TransactionEntity::class,
        AuditLogEntity::class,
        ServerLedgerEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AfcDatabase : RoomDatabase() {
    abstract fun afcDao(): AfcDao

    companion object {
        @Volatile
        private var INSTANCE: AfcDatabase? = null

        fun getInstance(context: Context): AfcDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AfcDatabase::class.java,
                    "py_afc_capstone.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
