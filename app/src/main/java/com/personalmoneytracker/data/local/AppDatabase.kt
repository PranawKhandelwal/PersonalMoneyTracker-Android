package com.personalmoneytracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personalmoneytracker.data.local.dao.AccountDao
import com.personalmoneytracker.data.local.dao.AccountTransferDao
import com.personalmoneytracker.data.local.dao.PersonDao
import com.personalmoneytracker.data.local.dao.SettlementDao
import com.personalmoneytracker.data.local.dao.RecurringTemplateDao
import com.personalmoneytracker.data.local.dao.TransactionDao
import com.personalmoneytracker.data.local.entity.AccountEntity
import com.personalmoneytracker.data.local.entity.AccountTransferEntity
import com.personalmoneytracker.data.local.entity.PersonEntity
import com.personalmoneytracker.data.local.entity.SettlementAuditEventEntity
import com.personalmoneytracker.data.local.entity.SettlementBatchEntity
import com.personalmoneytracker.data.local.entity.TransactionEntity
import com.personalmoneytracker.data.local.entity.TransactionRevisionEntity
import com.personalmoneytracker.data.local.entity.RecurringTemplateEntity

@Database(
    entities = [
        PersonEntity::class,
        TransactionEntity::class,
        AccountEntity::class,
        AccountTransferEntity::class,
        SettlementBatchEntity::class,
        SettlementAuditEventEntity::class,
        TransactionRevisionEntity::class,
        RecurringTemplateEntity::class, Plan::class, EntryDetails::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun details(): EntryDetailsDao
    abstract fun plans(): PlanDao
    abstract fun personDao(): PersonDao
    abstract fun transactionDao(): TransactionDao
    abstract fun accountDao(): AccountDao
    abstract fun accountTransferDao(): AccountTransferDao
    abstract fun settlementDao(): SettlementDao
    abstract fun recurringTemplateDao(): RecurringTemplateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "personal_money_tracker.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE entry_details (entryId INTEGER NOT NULL PRIMARY KEY, title TEXT, receipt TEXT, FOREIGN KEY(entryId) REFERENCES transactions(id) ON DELETE CASCADE)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurring_templates ADD COLUMN transactionType TEXT NOT NULL DEFAULT 'TRANSFER'")
                db.execSQL("CREATE TABLE plans (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, goal INTEGER NOT NULL, category TEXT NOT NULL, target INTEGER NOT NULL, saved INTEGER NOT NULL, startDay INTEGER NOT NULL, endDay INTEGER NOT NULL)")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE people ADD COLUMN nickname TEXT")
                db.execSQL("ALTER TABLE people ADD COLUMN email TEXT")
                db.execSQL("ALTER TABLE people ADD COLUMN address TEXT")
                db.execSQL("ALTER TABLE people ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE people ADD COLUMN relationship TEXT")
                db.execSQL("ALTER TABLE people ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE people ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE transactions ADD COLUMN transactionType TEXT NOT NULL DEFAULT 'TRANSFER'")
                db.execSQL("ALTER TABLE transactions ADD COLUMN notes TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN paymentMethod TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN reference TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN reminderMillis INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN accountId INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN voidedAt INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER")
                db.execSQL("ALTER TABLE transactions ADD COLUMN settlementBatchId INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_accountId ON transactions(accountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_settlementBatchId ON transactions(settlementBatchId)")

                db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, type TEXT NOT NULL, openingBalancePaise INTEGER NOT NULL, isArchived INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accounts_name ON accounts(name)")
                db.execSQL("CREATE TABLE IF NOT EXISTS account_transfers (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, fromAccountId INTEGER NOT NULL, toAccountId INTEGER NOT NULL, amountPaise INTEGER NOT NULL, dateMillis INTEGER NOT NULL, description TEXT, createdAt INTEGER NOT NULL, voidedAt INTEGER, FOREIGN KEY(fromAccountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(toAccountId) REFERENCES accounts(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_account_transfers_fromAccountId ON account_transfers(fromAccountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_account_transfers_toAccountId ON account_transfers(toAccountId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_account_transfers_dateMillis ON account_transfers(dateMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS settlement_batches (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, createdAt INTEGER NOT NULL, totalAmountPaise INTEGER NOT NULL, transferCount INTEGER NOT NULL, strategy TEXT NOT NULL, reversedAt INTEGER)")
                db.execSQL("CREATE TABLE IF NOT EXISTS settlement_audit_events (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, batchId INTEGER NOT NULL, eventType TEXT NOT NULL, happenedAt INTEGER NOT NULL, details TEXT NOT NULL, FOREIGN KEY(batchId) REFERENCES settlement_batches(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_settlement_audit_events_batchId ON settlement_audit_events(batchId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS transaction_revisions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, transactionId INTEGER NOT NULL, action TEXT NOT NULL, changedAt INTEGER NOT NULL, beforeJson TEXT, afterJson TEXT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transaction_revisions_transactionId ON transaction_revisions(transactionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transaction_revisions_changedAt ON transaction_revisions(changedAt)")
                db.execSQL("CREATE TABLE IF NOT EXISTS recurring_templates (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, label TEXT NOT NULL, fromPersonId INTEGER NOT NULL, toPersonId INTEGER NOT NULL, amountPaise INTEGER NOT NULL, description TEXT, category TEXT, paymentMethod TEXT, frequency TEXT NOT NULL, intervalCount INTEGER NOT NULL, startAt INTEGER NOT NULL, endAt INTEGER, nextDueAt INTEGER NOT NULL, reminderMillis INTEGER, accountId INTEGER, isActive INTEGER NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(fromPersonId) REFERENCES people(id) ON UPDATE NO ACTION ON DELETE RESTRICT, FOREIGN KEY(toPersonId) REFERENCES people(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_templates_fromPersonId ON recurring_templates(fromPersonId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_templates_toPersonId ON recurring_templates(toPersonId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_templates_nextDueAt ON recurring_templates(nextDueAt)")
            }
        }
    }
}
