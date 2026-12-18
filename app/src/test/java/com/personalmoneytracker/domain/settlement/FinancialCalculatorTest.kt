package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountTransfer
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialCalculatorTest {
    @Test
    fun purchasesAndSalaryNeverOffsetLoans() {
        val records = listOf(
            tx(1, 1, 2, 50000), tx(2, 2, 1, 20000, TransactionType.PARTIAL_REPAYMENT),
            tx(3, 1, 2, 30000), tx(4, 2, 1, 10000, TransactionType.PARTIAL_REPAYMENT),
            tx(5, 2, 1, 90100, TransactionType.INCOME),
            tx(6, 1, 2, 7025, TransactionType.EXPENSE),
            tx(7, 2, 1, 25, TransactionType.PURCHASE_REFUND)
        )
        val result = FinancialCalculator.snapshot(me, listOf(me, alex), records)
        val earnings = FinancialCalculator.earnings(1, records)
        assertEquals(90100L, earnings.income)
        assertEquals(7000L, earnings.spending)
        assertEquals(83100L, earnings.saved)
        assertEquals(50000L, result.outstandingReceivablesPaise)
        assertEquals(0L, result.totalMoneyBorrowedPaise)
        assertEquals(80000L, result.totalMoneyLentPaise)
        assertEquals(30000L, result.totalReturnedToMePaise)
    }

    @Test
    fun budgetUsesLocalInclusiveDatesAndIgnoresVoidsAndLoans() {
        val plan = com.personalmoneytracker.data.local.Plan("a","Meals",false,"Food",10000,0,1,2)
        val rows = listOf(
            tx(1,1,2,500,TransactionType.EXPENSE,"food").copy(dateMillis=86400000L),
            tx(2,2,1,200,TransactionType.PURCHASE_REFUND,"Food").copy(dateMillis=259199999L),
            tx(3,1,2,500,TransactionType.EXPENSE,"Food").copy(dateMillis=259200000L),
            tx(4,1,2,100,TransactionType.EXPENSE,"Other").copy(dateMillis=90000000L),
            tx(5,1,2,100,TransactionType.EXPENSE,"Food",voidedAt=9).copy(dateMillis=90000000L),
            tx(6,1,2,100,TransactionType.MONEY_GIVEN,"Food").copy(dateMillis=90000000L)
        )
        assertEquals(300L, plan.progress(1,rows,java.time.ZoneOffset.UTC))
        assertEquals(400L, plan.copy(category="").progress(1,rows,java.time.ZoneOffset.UTC))
    }

    @Test
    fun overviewSeparatesCashAndEarningsAndExcludesFutureEntries() {
        val rows = listOf(
            tx(1,2,1,10000,TransactionType.INCOME),
            tx(2,1,2,2000,TransactionType.EXPENSE,"Meals"),
            tx(3,1,2,5000,TransactionType.MONEY_GIVEN),
            tx(4,2,1,2000,TransactionType.PARTIAL_REPAYMENT),
            tx(5,2,1,50000,TransactionType.INCOME),
            tx(6,3,2,1000)
        )
        val overview = Overview(1, rows, listOf(Account(1,"Cash","Cash",300,false,0)),
            java.time.YearMonth.of(1970,1), 4, java.time.ZoneOffset.UTC)
        assertEquals(5300L, overview.available)
        assertEquals(12000L, overview.received)
        assertEquals(8000L, overview.earnings.saved)
        assertEquals(2000L, overview.daily.first().spending)
        assertEquals("Meals", overview.categories.first().key)
    }

    @Test
    fun searchUnderstandsDirectionDatesAndStrictLimits() {
        val date = java.time.LocalDate.of(2026,12,15)
        fun query(text: String, kind: TransactionType, outgoing: Boolean, amount: Long = 50001): Boolean {
            val row = tx(1, if (outgoing) 1 else 2, if (outgoing) 2 else 1, amount, kind)
                .copy(dateMillis = date.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), tags = listOf("travel"))
            return com.personalmoneytracker.domain.util.LedgerSearch(text, date).matches(
                com.personalmoneytracker.domain.model.TransactionWithNames(row, if (outgoing) "Me" else "Rahul",
                    if (outgoing) "Rahul" else "Me", outgoing, !outgoing), "Wallet")
        }
        assertTrue(query("Show all money lent to Rahul.", TransactionType.MONEY_GIVEN, true))
        assertFalse(query("lent to Rahul", TransactionType.EXPENSE, true))
        assertTrue(query("Expenses above ₹500 this month.", TransactionType.EXPENSE, true))
        assertFalse(query("Expenses above ₹500 this month.", TransactionType.EXPENSE, true, 50000))
        assertTrue(query("All repayments received in December.", TransactionType.PARTIAL_REPAYMENT, false))
        assertFalse(query("All repayments received in December.", TransactionType.PARTIAL_REPAYMENT, true))
        assertTrue(query("Wallet #travel 2026-12-15", TransactionType.INCOME, false))
    }

    @Test
    fun analyticsUsesInclusiveLocalPeriodsAndAllSpendingGroups() {
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val start = java.time.LocalDate.of(2024,2,1)
        val end = start.plusDays(28)
        fun at(day: java.time.LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val rows = (1L..7L).map { i ->
            tx(i,1,2,100,TransactionType.EXPENSE,"Group " + i,accountId = 3)
                .copy(dateMillis = at(start),paymentMethod="UPI")
        } + listOf(
            tx(10,1,2,300,TransactionType.EXPENSE,"Group 1").copy(dateMillis=at(start.minusMonths(1))),
            tx(11,2,1,50,TransactionType.PURCHASE_REFUND,"Group 1").copy(dateMillis=at(end.plusDays(1))-1),
            tx(12,2,1,2000,TransactionType.INCOME).copy(dateMillis=at(end)),
            tx(13,1,2,500,TransactionType.MONEY_GIVEN).copy(dateMillis=at(end)),
            tx(14,2,1,100,TransactionType.PARTIAL_REPAYMENT).copy(dateMillis=at(end)),
            tx(15,1,2,5000,TransactionType.EXPENSE).copy(dateMillis=at(end.plusDays(1))),
            tx(16,1,2,5000,TransactionType.EXPENSE,voidedAt=1).copy(dateMillis=at(end))
        )
        for (unit in PeriodUnit.entries) {
            val report = Analytics(1,rows,start,end,unit,mapOf(3L to "Cash"),at(end.plusDays(1)),zone)
            assertEquals(650L, report.total.spending)
            assertEquals(1350L, report.total.savings)
            assertEquals(950L, report.total.cashFlow)
            assertEquals(300L, report.previous.spending)
            assertEquals("116.7",report.growth().toString())
            assertEquals(7,report.categories.size)
            assertEquals(700L,report.methods["UPI"])
            assertEquals(700L,report.accounts["Cash"])
            assertEquals(22L,report.dailyAverage)
            assertEquals(650L,report.monthlyAverage)
            assertEquals(650L,(0 until report.size).sumOf { report.at(it).spending })
            if (unit == PeriodUnit.DAY) {
                assertEquals(29,report.size)
                assertEquals(0L,report.at(2).spending)
            }
        }
    }

    @Test
    fun remindersFollowOutstandingPrincipalAfterRepaymentsAndVoids() {
        val rows = listOf(
            tx(1,1,2,50000).copy(reminderMillis=3),
            tx(2,1,2,30000).copy(reminderMillis=4),
            tx(3,2,1,60000,TransactionType.PARTIAL_REPAYMENT),
            tx(4,2,1,10000,TransactionType.INCOME),
            tx(5,1,2,8000,TransactionType.EXPENSE),
            tx(6,2,1,20000,TransactionType.FULL_REPAYMENT,voidedAt=7)
        )
        val debt = Obligations.open(1,rows,10).single()
        assertEquals(2L,debt.entry.id)
        assertEquals(20000L,debt.remaining)
        val plan = com.personalmoneytracker.data.local.Plan("b","Monthly",false,"",10000,0,0,31)
        assertEquals(AlertCounts(1,0,1), Obligations.alerts(1,rows, emptyList(),listOf(plan),10,1,java.time.ZoneOffset.UTC))
        val settled = rows + tx(7,2,1,20000,TransactionType.FULL_REPAYMENT)
        assertTrue(Obligations.open(1,settled,10).isEmpty())
        val credit = Obligations.open(1,settled + tx(8,2,1,500,TransactionType.PARTIAL_REPAYMENT),10).single()
        assertEquals(2L,credit.entry.fromPersonId)
        assertEquals(500L,credit.remaining)
    }

    @Test fun standaloneCashAndBothSidesOfTransfersReconcile() {
        val accounts = listOf(Account(1,"Cash","Cash",5000,false,1), Account(2,"Bank","Bank",10000,false,1))
        val entries = listOf(tx(1,1,1,8000,TransactionType.INCOME,accountId=1),
            tx(2,1,1,2500,TransactionType.EXPENSE,accountId=1),
            tx(3,1,1,250,TransactionType.PURCHASE_REFUND,accountId=1))
        val transfers = listOf(AccountTransfer(1,1,2,3000,4),AccountTransfer(2,2,1,100,5,voidedAt=6))
        val balances = FinancialCalculator.accountBalances(accounts,1,entries,transfers)
        assertEquals(listOf(7750L,13000L),balances.map { it.currentBalancePaise })
        balances.forEach { b ->
            val rows = accountHistory(b.account.id,1,entries,transfers,accounts)
            assertEquals(b.currentBalancePaise, b.account.openingBalancePaise + rows.sumOf { it.amount })
            assertEquals(b.transactionCount, rows.size)
        }
        val overview = Overview(1,entries,accounts,java.time.YearMonth.of(1970,1),6,java.time.ZoneOffset.UTC)
        assertEquals(20750L,overview.available)
        assertEquals(8250L,overview.received)
        assertEquals(2500L,overview.paid)
        assertEquals(2250L,overview.earnings.spending)
        assertTrue(FinancialCalculator.debtEntries(entries).isEmpty())
    }

    @Test fun largeLedgerReconcilesEveryPersonAfterSettlement() {
        val people = listOf(me) + (2L..1001L).map { Person(it,"Person " + it,null,null,false,it) }
        val rows = (1L..20000L).map { id ->
            val other = 2 + id % 1000
            if (id % 2 == 0L) tx(id,1,other,id) else tx(id,other,1,id)
        }
        val network = SettlementCalculator.calculateSettlement(people,rows)
        val overview = SettlementCalculator.buildDashboardSummary(me,people,rows,network)
        assertEquals(1000,overview.peopleSummaries.size)
        assertEquals(10000L,overview.netBalancePaise)
        assertEquals(0L,network.zeroSumCheckPaise)
        val payments = network.suggestions.mapIndexed { index, s ->
            tx(index + 20001L,s.fromPerson.id,s.toPerson.id,s.amountPaise,TransactionType.SETTLEMENT)
        }
        val settled = SettlementCalculator.calculateSettlement(people,rows + payments)
        assertTrue(settled.personBalances.all { it.netBalancePaise == 0L })
        assertTrue(settled.suggestions.isEmpty())
    }

    @Test fun cachedSearchGroupsLargeResultsWithoutLosingEntries() {
        val day = java.time.LocalDate.of(2026,12,18)
        val rows = (1L..10000L).map { id ->
            val source = tx(id,1,2,id,TransactionType.EXPENSE,"Travel").copy(
                dateMillis = com.personalmoneytracker.domain.util.DateUtils.startOfDayMillis(day.minusDays(id % 10)))
            val item = com.personalmoneytracker.domain.model.TransactionWithNames(source,"Self","Rahul",true,false)
            com.personalmoneytracker.domain.util.SearchEntry(item,"Bank",3)
        }
        val search = com.personalmoneytracker.domain.util.LedgerSearch("Rahul Bank travel above ₹50",day)
        val result = com.personalmoneytracker.domain.util.SearchResults(rows.filter(search::matches))
        assertEquals(5000,result.outgoing)
        assertEquals(0,result.incoming)
        assertEquals(37502500L,result.volume)
        assertEquals(10,result.groups.size)
        assertEquals(500,result.groups.getValue("2026-12-18").size)
        val second = com.personalmoneytracker.domain.util.LedgerSearch("2026-12-18",day)
        assertEquals(1000,rows.count(second::matches))
    }

    private val me = Person(1, "Me", null, null, true, 1)
    private val alex = Person(2, "Alex", null, null, false, 2)
    private val priya = Person(3, "Priya", null, null, false, 3)

    private fun tx(
        id: Long,
        from: Long,
        to: Long,
        amount: Long,
        type: TransactionType = TransactionType.TRANSFER,
        category: String? = null,
        accountId: Long? = null,
        voidedAt: Long? = null,
        batchId: Long? = null
    ) = LedgerTransaction(
        id = id,
        fromPersonId = from,
        toPersonId = to,
        amountPaise = amount,
        description = null,
        category = category,
        dateMillis = id,
        createdAt = id,
        transactionType = type,
        accountId = accountId,
        voidedAt = voidedAt,
        settlementBatchId = batchId
    )

    @Test
    fun `opposite directions and partial repayments use exact minor units`() {
        val records = listOf(
            tx(1, me.id, alex.id, 50_000),
            tx(2, alex.id, me.id, 12_345, TransactionType.PARTIAL_REPAYMENT)
        )
        val snapshot = FinancialCalculator.snapshot(me, listOf(me, alex), records)
        assertEquals(50_000L, snapshot.totalMoneyLentPaise)
        assertEquals(12_345L, snapshot.totalReturnedToMePaise)
        assertEquals(37_655L, snapshot.outstandingReceivablesPaise)
        assertEquals(37_655L, snapshot.netFinancialPositionPaise)
    }

    @Test
    fun `multiple accounts stay separate from interpersonal debt and internal transfers`() {
        val cash = Account(10, "Cash", "Cash", 100_000, false, 1)
        val bank = Account(11, "Bank", "Bank", 50_000, false, 1)
        val records = listOf(
            tx(1, me.id, alex.id, 30_000, accountId = cash.id),
            tx(2, alex.id, me.id, 5_000, TransactionType.PARTIAL_REPAYMENT, accountId = cash.id)
        )
        val internal = listOf(AccountTransfer(1, cash.id, bank.id, 20_000, 3))
        val balances = FinancialCalculator.accountBalances(listOf(cash, bank), me.id, records, internal).associateBy { it.account.id }
        assertEquals(55_000L, balances.getValue(cash.id).currentBalancePaise)
        assertEquals(70_000L, balances.getValue(bank.id).currentBalancePaise)
        val position = SettlementCalculator.calculateSettlement(listOf(me, alex), records)
        assertEquals(25_000L, position.totalUnsettledPaise)
        assertEquals(0L, position.zeroSumCheckPaise)
    }

    @Test
    fun `reversed settlement is excluded without mutating the original loan`() {
        val loan = tx(1, me.id, alex.id, 80_000)
        val settlement = tx(2, alex.id, me.id, 80_000, TransactionType.SETTLEMENT, "Settlement", batchId = 5)
        val reversed = settlement.copy(voidedAt = 9)
        val afterReverse = SettlementCalculator.calculateSettlement(listOf(me, alex), listOf(loan, reversed))
        assertEquals(80_000L, afterReverse.totalUnsettledPaise)
        assertTrue(FinancialCalculator.active(listOf(loan, reversed)).contains(loan))
        assertFalse(FinancialCalculator.active(listOf(loan, reversed)).contains(reversed))
    }

    @Test
    fun `editing replaces the old row and voiding excludes rather than deletes it`() {
        val original = tx(1, me.id, alex.id, 60_000)
        val edited = original.copy(amountPaise = 45_000, updatedAt = 10)
        val afterEdit = SettlementCalculator.calculateSettlement(listOf(me, alex), listOf(edited))
        assertEquals(45_000L, afterEdit.totalUnsettledPaise)
        val afterVoid = SettlementCalculator.calculateSettlement(listOf(me, alex), listOf(edited.copy(voidedAt = 11)))
        assertEquals(0L, afterVoid.totalUnsettledPaise)
        assertEquals(1, listOf(edited.copy(voidedAt = 11)).size)
    }

    @Test
    fun `historical volume is not confused with current outstanding`() {
        val records = listOf(
            tx(1, me.id, alex.id, 100_000),
            tx(2, alex.id, me.id, 40_000, TransactionType.PARTIAL_REPAYMENT),
            tx(3, priya.id, me.id, 20_000),
            tx(4, me.id, priya.id, 5_000, TransactionType.PARTIAL_REPAYMENT)
        )
        val snapshot = FinancialCalculator.snapshot(me, listOf(me, alex, priya), records)
        assertEquals(100_000L, snapshot.totalMoneyLentPaise)
        assertEquals(20_000L, snapshot.totalMoneyBorrowedPaise)
        assertEquals(40_000L, snapshot.totalReturnedToMePaise)
        assertEquals(5_000L, snapshot.totalReturnedByMePaise)
        assertEquals(60_000L, snapshot.outstandingReceivablesPaise)
        assertEquals(15_000L, snapshot.outstandingPayablesPaise)
        assertEquals(45_000L, snapshot.netFinancialPositionPaise)
        assertEquals(165_000L, snapshot.totalExchangedPaise)
    }

    @Test
    fun `zero balances produce zero active debt and no settlement transfers`() {
        val records = listOf(tx(1, me.id, alex.id, 12_345), tx(2, alex.id, me.id, 12_345))
        val snapshot = FinancialCalculator.snapshot(me, listOf(me, alex), records)
        val settlement = SettlementCalculator.calculateSettlement(listOf(me, alex), records)
        assertEquals(0L, snapshot.netFinancialPositionPaise)
        assertEquals(0, snapshot.activeDebtCount)
        assertEquals(1, snapshot.settledDebtCount)
        assertEquals(0L, settlement.totalUnsettledPaise)
        assertTrue(settlement.suggestions.isEmpty())
    }
}
