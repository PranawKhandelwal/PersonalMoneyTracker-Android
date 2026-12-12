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
