package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.util.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettlementCalculatorTest {
    @Test fun displayFormatsLeavePaiseInputsUnchanged() {
        val original = MoneyUtils.display
        val date = com.personalmoneytracker.domain.util.DateUtils
        val day = date.startOfDayMillis(java.time.LocalDate.of(2026,12,18))
        try {
            MoneyUtils.display = original.copy(grouping = 1, date = 1, decimals = true)
            assertEquals("₹1,23,456.00", MoneyUtils.formatAmount(12345600L))
            assertEquals("18/12/2026", date.formatDate(day))
            MoneyUtils.display = original.copy(grouping = 2, date = 2)
            assertEquals("-₹123,456.01", MoneyUtils.formatAmount(-12345601L))
            assertEquals("12/18/2026", date.formatDate(day))
            assertEquals("123456.01", MoneyUtils.paiseToPlainString(12345601L))
            assertEquals(12345601L, MoneyUtils.parseToPaise("123456.01"))
        } finally { MoneyUtils.display = original }
    }


    private val pranaw = Person(1L, "Pranaw", null, null, isSelf = true, createdAt = 1L)
    private val rahul = Person(2L, "Rahul", null, null, isSelf = false, createdAt = 2L)
    private val aman = Person(3L, "Aman", null, null, isSelf = false, createdAt = 3L)

    @Test
    fun `opposite direction transactions cancel out and minimize transfers`() {
        // Pranaw -> Rahul 1000, Rahul -> Pranaw 400 (Rahul owes Pranaw 600)
        // Aman -> Pranaw 500 (Pranaw owes Aman 500)
        // Aman -> Rahul 200, Rahul -> Aman 100 (Rahul owes Aman 100? Wait: Aman gave Rahul 200, Rahul gave Aman 100 -> Rahul owes Aman 100)
        // Net balances:
        // Pranaw: +1000 - 400 - 500 = +100 (receives 100) -> Wait:
        // If Rahul owes Pranaw 600, Pranaw owes Aman 500, Aman owes Rahul 100:
        // Rahul: -600 + 100 = -500 -> Wait: in the prompt's 3-way example:
        // Pranaw +100? Let's test exact net balances:
        // Suppose Rahul=-600, Pranaw=+500, Aman=+100:
        val transactions = listOf(
            LedgerTransaction(1L, pranaw.id, rahul.id, 100_000L, "Loan", null, 1000L, 1000L),
            LedgerTransaction(2L, rahul.id, pranaw.id, 40_000L, "Returned", null, 2000L, 2000L),
            LedgerTransaction(3L, aman.id, rahul.id, 10_000L, "Shared", null, 3000L, 3000L),
            LedgerTransaction(4L, aman.id, pranaw.id, 10_000L, "Adjustment", null, 4000L, 4000L)
        )
        // Wait: let's make Pranaw=+500, Aman=+100, Rahul=-600:
        // Pranaw: +1000 - 400 - 100 = +500
        // Aman: +100
        // Rahul: -1000 + 400 = -600
        val exactCaseTx = listOf(
            LedgerTransaction(1L, pranaw.id, rahul.id, 100_000L, "Loan", null, 1000L, 1000L),
            LedgerTransaction(2L, rahul.id, pranaw.id, 40_000L, "Returned", null, 2000L, 2000L),
            LedgerTransaction(3L, pranaw.id, aman.id, 10_000L, "Given", null, 3000L, 3000L), // Pranaw +100, Aman -100 -> wait: Aman +100 means Aman -> Pranaw 100
        )
        val exactBalanced = listOf(
            LedgerTransaction(1L, pranaw.id, rahul.id, 100_000L, "Loan", null, 1000L, 1000L),
            LedgerTransaction(2L, rahul.id, pranaw.id, 40_000L, "Returned", null, 2000L, 2000L),
            LedgerTransaction(3L, aman.id, pranaw.id, 10_000L, "Paid for Pranaw", null, 3000L, 3000L)
        )
        // Pranaw: +1000 - 400 - 100 = +500
        // Aman: +100
        // Rahul: -1000 + 400 = -600
        val summary = SettlementCalculator.calculateSettlement(
            people = listOf(pranaw, rahul, aman),
            transactions = exactBalanced
        )

        assertEquals(0L, summary.zeroSumCheckPaise)
        assertEquals(60_000L, summary.totalUnsettledPaise)
        assertEquals(2, summary.paymentCount)

        val first = summary.suggestions[0]
        val second = summary.suggestions[1]
        assertEquals(rahul.id, first.fromPerson.id)
        assertEquals(pranaw.id, first.toPerson.id)
        assertEquals(50_000L, first.amountPaise)

        assertEquals(rahul.id, second.fromPerson.id)
        assertEquals(aman.id, second.toPerson.id)
        assertEquals(10_000L, second.amountPaise)
    }

    @Test
    fun `zero sum invariant always holds across arbitrary transactions`() {
        val transactions = listOf(
            LedgerTransaction(1L, pranaw.id, rahul.id, 123_45L, null, null, 1L, 1L),
            LedgerTransaction(2L, rahul.id, aman.id, 67_89L, null, null, 2L, 2L),
            LedgerTransaction(3L, aman.id, pranaw.id, 45_00L, null, null, 3L, 3L)
        )

        val summary = SettlementCalculator.calculateSettlement(
            people = listOf(pranaw, rahul, aman),
            transactions = transactions
        )

        assertEquals(0L, summary.zeroSumCheckPaise)
        assertTrue(summary.suggestions.sumOf { it.amountPaise } == summary.totalUnsettledPaise)
    }

    @Test
    fun `settlement transactions bring all balances to zero`() {
        val original = listOf(
            LedgerTransaction(1L, pranaw.id, rahul.id, 100_000L, "Loan", null, 1L, 1L),
            LedgerTransaction(2L, rahul.id, pranaw.id, 40_000L, "Returned", null, 2L, 2L)
        )
        val initialSettlement = SettlementCalculator.calculateSettlement(listOf(pranaw, rahul), original)
        assertEquals(1, initialSettlement.paymentCount)

        val suggestion = initialSettlement.suggestions.first()
        val withSettlement = original + LedgerTransaction(
            id = 3L,
            fromPersonId = suggestion.fromPerson.id,
            toPersonId = suggestion.toPerson.id,
            amountPaise = suggestion.amountPaise,
            description = "Final settlement",
            category = "Settlement",
            dateMillis = 3L,
            createdAt = 3L
        )

        val after = SettlementCalculator.calculateSettlement(listOf(pranaw, rahul), withSettlement)
        assertEquals(0L, after.totalUnsettledPaise)
        assertEquals(0, after.paymentCount)
        assertTrue(after.suggestions.isEmpty())
    }

    @Test
    fun `separate partial repayment records reduce outstanding without changing original loan`() {
        val loan = LedgerTransaction(1L, pranaw.id, rahul.id, 500_000L, "Loan", "Personal Loan", 1L, 1L)
        val firstRepayment = LedgerTransaction(2L, rahul.id, pranaw.id, 150_000L, "Partial repayment", "Returned Money", 2L, 2L)
        val secondRepayment = LedgerTransaction(3L, rahul.id, pranaw.id, 100_000L, "Partial repayment", "Returned Money", 3L, 3L)

        val afterFirst = SettlementCalculator.buildDashboardSummary(pranaw, listOf(pranaw, rahul), listOf(loan, firstRepayment))
        assertEquals(350_000L, afterFirst.totalMoneyIWillReceivePaise)
        assertEquals(2, afterFirst.recentTransactions.size)

        val afterSecond = SettlementCalculator.buildDashboardSummary(pranaw, listOf(pranaw, rahul), listOf(loan, firstRepayment, secondRepayment))
        assertEquals(250_000L, afterSecond.totalMoneyIWillReceivePaise)
        assertEquals(250_000L, afterSecond.totalUnsettledPaise)
        assertEquals(3, afterSecond.recentTransactions.size)
        assertEquals(500_000L, loan.amountPaise)
    }

    @Test
    fun `money parsing and indian formatting are exact without floating point`() {
        assertEquals(12345675L, MoneyUtils.parseToPaise("123456.75"))
        assertEquals(100000L, MoneyUtils.parseToPaise("1,000"))
        assertNull(MoneyUtils.parseToPaise("0"))
        assertNull(MoneyUtils.parseToPaise("-50"))
        assertNull(MoneyUtils.parseToPaise("10.123"))

        assertEquals("₹1,23,456.75", MoneyUtils.formatAmount(12345675L, CurrencyOption.INR))
        assertEquals("₹1,000", MoneyUtils.formatAmount(100000L, CurrencyOption.INR))
    }
}
