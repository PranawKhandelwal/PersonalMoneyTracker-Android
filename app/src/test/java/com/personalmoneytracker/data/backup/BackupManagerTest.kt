package com.personalmoneytracker.data.backup

import com.personalmoneytracker.domain.util.occurrences
import com.personalmoneytracker.data.preferences.UserSettings
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountTransfer
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.NavigationStyle
import com.personalmoneytracker.domain.model.RecurringFrequency
import com.personalmoneytracker.domain.model.RecurringTransactionTemplate
import com.personalmoneytracker.domain.model.SettlementBatch
import com.personalmoneytracker.data.preferences.GlassIntensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun `json export and import preview detects duplicates accurately`() {
        val me = Person(1L, "Pranaw", null, null, isSelf = true, createdAt = 100L)
        val rahul = Person(2L, "Rahul", "9876543210", "College friend", isSelf = false, createdAt = 200L)
        val tx = LedgerTransaction(
            id = 10L,
            fromPersonId = me.id,
            toPersonId = rahul.id,
            amountPaise = 100_000L,
            description = "Personal loan",
            category = "Personal Loan",
            dateMillis = 1700000000000L,
            createdAt = 1700000000000L
        )
        val options = com.personalmoneytracker.data.preferences.DisplayOptions("345DE4", 110, 90, true, 3, 2, true, false)
        val settings = UserSettings(ThemeMode.DARK, CurrencyOption.INR, "Pranaw", display = options)

        val plans = listOf(
            com.personalmoneytracker.data.local.Plan("one", "Kitchen", false, "Food", 30000, 0, 1, 2),
            com.personalmoneytracker.data.local.Plan("two", "Trip", true, "", 700000, 3456, 1, 100)
        )
        val json = BackupManager.exportToJson(listOf(me, rahul), listOf(tx), settings, 1700000001000L, plans = plans)
        assertEquals(plans, BackupManager.parseAndValidateJson(json).getOrThrow().plans)
        val old = org.json.JSONObject(json).put("schemaVersion", 2).apply { remove("plans"); getJSONObject("settings").remove("display") }
        val legacy = BackupManager.parseAndValidateJson(old.toString()).getOrThrow()
        assertEquals(com.personalmoneytracker.data.preferences.DisplayOptions(), legacy.settings.display)
        assertTrue(legacy.plans.isEmpty())
        assertEquals(100000L, legacy.transactions.single().amountPaise)
        val parsed = BackupManager.parseAndValidateJson(json).getOrThrow()

        assertEquals(options, parsed.settings.display)
        assertEquals(2, parsed.people.size)
        assertEquals(1, parsed.transactions.size)

        val previewSame = BackupManager.buildImportPreview(parsed, listOf(me, rahul), listOf(tx))
        assertEquals(0, previewSame.newPeopleCount)
        assertEquals(0, previewSame.newTransactionsCount)
        assertEquals(1, previewSame.duplicateTransactionsCount)

        val previewEmpty = BackupManager.buildImportPreview(parsed, listOf(me), emptyList())
        assertEquals(1, previewEmpty.newPeopleCount)
        assertEquals(1, previewEmpty.newTransactionsCount)
        assertEquals(0, previewEmpty.duplicateTransactionsCount)
    }

    @Test
    fun `csv export escapes commas and quotes properly`() {
        val me = Person(1L, "Pranaw", null, null, isSelf = true, createdAt = 100L)
        val rahul = Person(2L, "Rahul, Jr.", null, null, isSelf = false, createdAt = 200L)
        val tx = LedgerTransaction(
            id = 1L,
            fromPersonId = me.id,
            toPersonId = rahul.id,
            amountPaise = 50_050L,
            description = "Lunch \"Cafe\"",
            category = "Food & Dining",
            dateMillis = 1700000000000L,
            createdAt = 1700000000000L
        )

        val csv = BackupManager.exportTransactionsToCsv(listOf(me, rahul), listOf(tx), CurrencyOption.INR)
        assertTrue(csv.contains("\"Rahul, Jr.\""))
        assertTrue(csv.contains("\"Lunch \"\"Cafe\"\"\""))
        assertTrue(csv.contains("500.50"))
    }

    @Test
    fun `schema two backup preserves accounts schedules settlement audit and appearance settings`() {
        val me = Person(1L, "Me", null, null, true, 100L, nickname = "P", email = "me@example.test", tags = listOf("Private", "Work"), isPinned = true)
        val friend = Person(2L, "Mira", null, "College", false, 200L, address = "Pune", relationship = "Friend")
        val tx = LedgerTransaction(8L, me.id, friend.id, 25_075L, "Loan", "Personal", 1_700_000_000_000L, 10L, accountId = 7L, reference = "UPI-42")
        val settings = UserSettings(
            themeMode = ThemeMode.LIGHT,
            currency = CurrencyOption.INR,
            selfName = "P",
            glassIntensity = GlassIntensity.CLEAR,
            dashboardLayout = DashboardLayout.ANALYTICAL,
            navigationStyle = NavigationStyle.RAIL,
            bottomNavigationRoutes = listOf("dashboard", "accounts")
        )
        val account = Account(7L, "Bank", "Bank", 50_000L, false, 30L)
        val cash = Account(9L, "Cash", "Cash", 0L, false, 31L)
        val transfer = AccountTransfer(1L, 7L, 9L, 10_000L, 1_700_000_000_001L, "Move", createdAt = 31L)
        val batch = SettlementBatch(4L, 40L, 25_075L, 1, "MINIMUM_TRANSFERS", reversedAt = 50L)
        val recurring = RecurringTransactionTemplate(
            transactionType = com.personalmoneytracker.domain.model.TransactionType.PARTIAL_REPAYMENT,
            id = 5L, label = "Monthly return", fromPersonId = friend.id, toPersonId = me.id, amountPaise = 5_000L,
            description = "Return", category = "Returned Money", paymentMethod = "UPI", frequency = RecurringFrequency.MONTHLY,
            intervalCount = 1, startAt = 1_700_000_000_000L, endAt = null, nextDueAt = 1_702_678_400_000L,
            reminderMillis = null, accountId = 7L, isActive = true, createdAt = 35L
        )
        val json = BackupManager.exportToJson(
            listOf(me, friend), listOf(tx), settings, 1000L,
            accounts = listOf(account, cash), accountTransfers = listOf(transfer),
            settlementBatches = listOf(batch),
            settlementEvents = listOf(BackupSettlementEventRecord(1L, 4L, "REVERSED", 50L, "Reviewed")),
            recurringTemplates = listOf(recurring),
            transactionRevisions = listOf(BackupTransactionRevisionRecord(
                id = 12L,
                transactionId = tx.id,
                action = "EDITED",
                changedAt = 90L,
                beforeJson = "{\"id\":8,\"amountPaise\":20000}",
                afterJson = "{\"id\":8,\"amountPaise\":25075}"
            ))
        )
        val parsed = BackupManager.parseAndValidateJson(json).getOrThrow()
        assertEquals(4, parsed.schemaVersion)
        assertEquals(listOf("Private", "Work"), parsed.people.first().tags)
        assertEquals("UPI-42", parsed.transactions.single().reference)
        assertEquals("Bank", parsed.accounts.first().name)
        assertEquals("Move", parsed.accountTransfers.single().description)
        assertEquals(50L, parsed.settlementBatches.single().reversedAt)
        assertEquals("REVERSED", parsed.settlementEvents.single().eventType)
        val zone = java.time.ZoneOffset.UTC
        val anchor = java.time.LocalDate.of(2024,1,31).atStartOfDay(zone).toInstant().toEpochMilli()
        val monthly = recurring.copy(startAt = anchor, nextDueAt = anchor, endAt = null, isActive = true)
        val feb = java.time.YearMonth.of(2024,2)
        assertEquals(listOf(feb.atDay(29)), monthly.occurrences(feb, zone))
        assertEquals(listOf(feb.plusMonths(1).atDay(31)), monthly.occurrences(feb.plusMonths(1), zone))
        assertEquals(4, monthly.copy(frequency = RecurringFrequency.WEEKLY).occurrences(feb, zone).size)
        assertTrue(monthly.copy(isActive = false).occurrences(feb, zone).isEmpty())
        assertEquals("PARTIAL_REPAYMENT", parsed.recurringTemplates.single().transactionType)
        assertEquals(RecurringFrequency.MONTHLY.name, parsed.recurringTemplates.single().frequency)
        assertEquals("EDITED", parsed.transactionRevisions.single().action)
        assertEquals(tx.id, parsed.transactionRevisions.single().transactionId)
        assertEquals("{\"id\":8,\"amountPaise\":25075}", parsed.transactionRevisions.single().afterJson)
        assertEquals(DashboardLayout.ANALYTICAL, parsed.settings.dashboardLayout)
        assertEquals(NavigationStyle.RAIL, parsed.settings.navigationStyle)
        assertEquals(GlassIntensity.CLEAR, parsed.settings.glassIntensity)
    }
}
