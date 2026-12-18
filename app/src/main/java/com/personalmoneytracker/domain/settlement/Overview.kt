package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.*
import java.time.*

class Overview(
    private val self: Long, transactions: List<LedgerTransaction>, accounts: List<Account>,
    val month: YearMonth, now: Long, private val zone: ZoneId = ZoneId.systemDefault()
) {
    private fun LedgerTransaction.date() = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
    private val posted = FinancialCalculator.active(transactions).filter {
        it.dateMillis <= now && (it.fromPersonId == self || it.toPersonId == self)
    }
    private fun movement(rows: List<LedgerTransaction>, incoming: Boolean) =
        rows.filter { it.receivedBy(self) == incoming }.sumOf { it.amountPaise }
    val available = accounts.sumOf { it.openingBalancePaise } + movement(posted, true) - movement(posted, false)
    val records = posted.filter { YearMonth.from(it.date()) == month }.sortedByDescending { it.dateMillis }
    val received = movement(records, true)
    val paid = movement(records, false)
    val earnings = FinancialCalculator.earnings(self, records)
    val previous = FinancialCalculator.earnings(self, posted.filter { YearMonth.from(it.date()) == month.minusMonths(1) })
    val days = records.groupBy { it.date().dayOfMonth }
    val daily = (1..month.lengthOfMonth()).map { FinancialCalculator.earnings(self, days[it].orEmpty()) }
    val busiest = days.maxByOrNull { it.value.size }?.key
    val categories = records.groupBy { it.category?.takeIf(String::isNotBlank) ?: "Uncategorized" }
        .mapValues { FinancialCalculator.earnings(self, it.value).spending }.filterValues { it > 0 }
        .entries.sortedByDescending { it.value }
}
