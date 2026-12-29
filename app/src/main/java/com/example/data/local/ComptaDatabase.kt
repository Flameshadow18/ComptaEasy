package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CompanyProfileEntity::class,
        ContactEntity::class,
        ArticleEntity::class,
        SalesDocEntity::class,
        SalesDocLineEntity::class,
        RecurringInvoiceEntity::class,
        InvoiceEntity::class,
        InvoiceLineEntity::class,
        InvoicePaymentEntity::class,
        PurchaseEntity::class,
        JournalEntryEntity::class,
        BankStatementEntity::class,
        BankLineEntity::class,
        PendingEntryEntity::class,
        TvaSessionEntity::class,
        ClosedYearEntity::class,
        CustomAccountEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ComptaDatabase : RoomDatabase() {
    abstract fun comptaDao(): ComptaDao

    companion object {
        @Volatile
        private var INSTANCE: ComptaDatabase? = null

        fun getInstance(context: Context): ComptaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ComptaDatabase::class.java,
                    "comptaeasy.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
