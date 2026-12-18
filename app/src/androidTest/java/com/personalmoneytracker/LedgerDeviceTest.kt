package com.personalmoneytracker

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.personalmoneytracker.data.local.*
import com.personalmoneytracker.data.local.entity.*
import com.personalmoneytracker.data.preferences.AppPreferences
import com.personalmoneytracker.data.repository.LedgerRepository
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LedgerDeviceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun schedulesAndCancelsOfflineReminders() {
        Assume.assumeTrue(context.packageName.endsWith(".sandbox"))
        val scheduler = context.getSystemService(android.app.job.JobScheduler::class.java)
        try {
            assertTrue(scheduleReminders(context, true))
            val job = scheduler.allPendingJobs.single { it.service.className == ReminderJob::class.java.name }
            assertTrue(job.isPeriodic)
            assertTrue(job.isPersisted)
        } finally { scheduleReminders(context, false) }
        assertFalse(scheduler.allPendingJobs.any { it.service.className == ReminderJob::class.java.name })
    }

    @Test fun pinAndBackground() {
        Assume.assumeTrue(context.packageName.endsWith(".sandbox"))
        val pin = (100000..999999).random().toString()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var gate: LedgerLock
            scenario.onActivity { gate = it.gate }
            assertFalse(gate.enabled)
            fun submit(value: String, disable: Boolean = false) = runBlocking {
                withContext(Dispatchers.Main) { gate.submit(value, disable) }
            }
            try {
                assertNull(submit(pin))
                scenario.moveToState(Lifecycle.State.CREATED)
                scenario.moveToState(Lifecycle.State.RESUMED)
                scenario.onActivity { assertTrue(it.gate.locked) }
                scenario.recreate()
                scenario.onActivity { gate = it.gate; assertTrue(gate.locked) }
                assertNotNull(submit("000000"))
                assertTrue(gate.locked)
                assertNull(submit(pin))
                assertFalse(gate.locked)
            } finally {
                scenario.onActivity { gate = it.gate }
                if (gate.locked) submit(pin)
                if (gate.enabled) assertNull(submit(pin, true))
            }
        }
    }

    private suspend fun AppDatabase.withDb(action: suspend (AppDatabase) -> Unit) {
        try { action(this) } finally { close() }
    }

    @Test fun soloEntryRoundTrip() = runBlocking<Unit> {
        Assume.assumeTrue(context.packageName.endsWith(".sandbox"))
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build().withDb { db ->
            val repo = LedgerRepository(db,AppPreferences(context))
            val self = repo.ensureSelfPersonExists().id
            val kind = com.personalmoneytracker.domain.model.TransactionType.EXPENSE
            val account = repo.addAccount("Cash","Cash",10000)
            repo.addTransaction(self,self,1250,"Lunch","Food",1700000000000,kind,accountId=account,
                tags=emptyList(),dueAt=null,title="Cafe")
            repo.addRecurringTemplate("Rent",self,self,3000,null,null,
                com.personalmoneytracker.domain.model.RecurringFrequency.MONTHLY,1,1700000000000,null,kind)
            val backup = com.personalmoneytracker.data.backup.BackupManager.parseAndValidateJson(repo.exportJson()).getOrThrow()
            repo.applyImport(backup,com.personalmoneytracker.data.backup.ImportMode.REPLACE_ALL)
            assertEquals(1,db.personDao().getAll().size)
            assertTrue(db.transactionDao().getAll().single().toDomain().standalone)
            assertEquals("Cafe", db.details().all().single().title)
            assertEquals("EXPENSE", db.recurringTemplateDao().getAll().single().transactionType)
        }
    }

    @Test fun upgradeAndReopen() = runBlocking<Unit> {
        val name = UUID.randomUUID().toString()
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4).build()
        try {
            open().withDb { db ->
                db.personDao().insert(PersonEntity(1, "Me", isSelf = true))
                db.personDao().insert(PersonEntity(2, "Rahul", notes = "Original"))
                db.transactionDao().insert(TransactionEntity(1,1,2,50000,dateMillis = 1700000000000))
                db.recurringTemplateDao().insert(RecurringTemplateEntity(1,"Rent",1,2,23456,
                    frequency = "MONTHLY", startAt = 1700000000000, nextDueAt = 1700000000000))
                val sql = db.openHelper.writableDatabase
                sql.execSQL("DROP TABLE entry_details")
                sql.execSQL("DROP TABLE plans")
                val ddl = sql.query("SELECT sql FROM sqlite_master WHERE name='recurring_templates'").use {
                    it.moveToFirst()
                    it.getString(0).replace(Regex("""[^,(]*transactionType[^,]*,"""), "")
                }
                sql.execSQL("ALTER TABLE recurring_templates RENAME TO staging")
                sql.execSQL(ddl)
                val fields = "id,label,fromPersonId,toPersonId,amountPaise,frequency,intervalCount,startAt,nextDueAt,isActive,createdAt"
                sql.execSQL("INSERT INTO recurring_templates (" + fields + ") SELECT " + fields + " FROM staging")
                sql.execSQL("DROP TABLE staging")
                for (key in listOf("fromPersonId","toPersonId","nextDueAt"))
                    sql.execSQL("CREATE INDEX index_recurring_templates_" + key + " ON recurring_templates(" + key + ")")
                sql.execSQL("DROP TABLE room_master_table")
                sql.version = 2
            }
            open().withDb { db ->
                assertEquals("Original", db.personDao().getById(2)?.notes)
                assertEquals(50000L, db.transactionDao().getAll().single().amountPaise)
                assertEquals("TRANSFER", db.recurringTemplateDao().getAll().single().transactionType)
                val repo = LedgerRepository(db, AppPreferences(context))
                assertTrue(repo.recordRecurringTemplate(1,1700000000000))
                assertFalse(repo.recordRecurringTemplate(1,1700000000000))
                val row = db.transactionDao().getById(1)!!.toDomain()
                repo.deleteTransaction(row)
                assertNotNull(db.transactionDao().getById(1)?.voidedAt)
                repo.restoreTransaction(row)
                val picture = android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888)
                fun jpeg(color: Int): String {
                    picture.eraseColor(color)
                    val out = java.io.ByteArrayOutputStream()
                    assertTrue(picture.compress(android.graphics.Bitmap.CompressFormat.JPEG,90,out))
                    return java.util.Base64.getEncoder().encodeToString(out.toByteArray())
                }
                val red = jpeg(android.graphics.Color.RED)
                val blue = jpeg(android.graphics.Color.BLUE)
                picture.recycle()
                db.details().save(EntryDetails(1,"Lunch",red))
                val second = db.transactionDao().insert(db.transactionDao().getById(1)!!.copy(id=0))
                db.details().save(EntryDetails(second,"Dinner",blue))
                val json = repo.exportJson()
                val backup = com.personalmoneytracker.data.backup.BackupManager.parseAndValidateJson(json).getOrThrow()
                val expected = mapOf("Lunch" to red, "Dinner" to blue)
                assertEquals(expected,backup.details.associate { it.title to it.receipt })
                db.transactionDao().deleteAll()
                assertTrue(db.details().all().isEmpty())
                repeat(2) {
                    repo.applyImport(backup,com.personalmoneytracker.data.backup.ImportMode.MERGE_SKIP_DUPLICATES)
                    assertEquals(3,db.transactionDao().getAll().size)
                    assertEquals(expected,db.details().all().associate { it.title to it.receipt })
                }
                repo.applyImport(backup,com.personalmoneytracker.data.backup.ImportMode.REPLACE_ALL)
                assertEquals(expected,db.details().all().associate { it.title to it.receipt })
                db.plans().save(Plan("a","Rent",false,"",100000,0,1,31))
            }
            open().withDb { db ->
                assertEquals("Lunch", db.details().find(1)?.title)
                assertEquals(3, db.transactionDao().getAll().size)
                assertNull(db.transactionDao().getById(1)?.voidedAt)
                assertEquals(2, db.transactionDao().getRevisions(1).size)
                assertEquals("Rent", db.plans().all().single().name)
            }
        } finally { context.deleteDatabase(name) }
    }
}
