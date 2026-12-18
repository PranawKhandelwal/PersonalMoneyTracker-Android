package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.*
import java.time.*
import java.time.temporal.ChronoUnit
import java.math.RoundingMode

enum class PeriodUnit(val label: String, val unit: ChronoUnit) {
    DAY("Daily", ChronoUnit.DAYS), WEEK("Weekly", ChronoUnit.WEEKS),
    MONTH("Monthly", ChronoUnit.MONTHS), YEAR("Yearly", ChronoUnit.YEARS);

    fun floor(day: LocalDate): LocalDate = when (this) {
        DAY -> day
        WEEK -> day.minusDays(day.dayOfWeek.value - 1L)
        MONTH -> day.withDayOfMonth(1)
        YEAR -> day.withDayOfYear(1)
    }
}

data class PeriodAmounts(val income: Long, val spending: Long, val received: Long, val paid: Long) {
    val savings get() = Math.subtractExact(income, spending)
    val cashFlow get() = Math.subtractExact(received, paid)
}

class Analytics(
    private val self: Long, transactions: List<LedgerTransaction>,
    val start: LocalDate, val end: LocalDate, val period: PeriodUnit,
    accountNames: Map<Long, String>, now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
) {
    init { require(!end.isBefore(start)) }
    val days = ChronoUnit.DAYS.between(start, end) + 1
    val months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(end)) + 1
    val previousStart = if (start.dayOfMonth == 1 && end.dayOfMonth == end.lengthOfMonth())
        start.minusMonths(months) else start.minusDays(days)
    private val dated = FinancialCalculator.active(transactions).asSequence()
        .filter { it.dateMillis <= now && (it.fromPersonId == self || it.toPersonId == self) }
        .map { Instant.ofEpochMilli(it.dateMillis).atZone(zone).toLocalDate() to it }
        .filter { it.first in previousStart..end }.toList()
    private val current = dated.filter { it.first >= start }
    private val rows = current.map { it.second }
    private val prior = dated.filter { it.first < start }.map { it.second }
    val count = rows.size
    val first = period.floor(start)
    val size = Math.toIntExact(period.unit.between(first, period.floor(end)) + 1)
    fun date(index: Int): LocalDate = first.plus(index.toLong(), period.unit)
    private fun totals(records: List<LedgerTransaction>): PeriodAmounts {
        val earnings = FinancialCalculator.earnings(self, records)
        var received = 0L
        var paid = 0L
        for (tx in records) {
            if (tx.receivedBy(self)) received = Math.addExact(received, tx.amountPaise)
            else paid = Math.addExact(paid, tx.amountPaise)
        }
        return PeriodAmounts(earnings.income, earnings.spending, received, paid)
    }
    val buckets = current.groupBy({ period.floor(it.first) }, { it.second }).mapValues { totals(it.value) }
    fun at(index: Int) = buckets[date(index)] ?: PeriodAmounts(0,0,0,0)
    val total = totals(rows)
    val previous = totals(prior)
    private fun average(n: Long) = total.spending.toBigDecimal().divide(n.toBigDecimal(), 0, RoundingMode.HALF_UP).longValueExact()
    val dailyAverage = average(days)
    val monthlyAverage = average(months)
    private fun breakdown(list: List<LedgerTransaction>, key: (LedgerTransaction) -> String) =
        list.groupBy(key).mapValues { FinancialCalculator.earnings(self, it.value).spending }
            .filterValues { it != 0L }.entries.sortedByDescending { it.value }.associate { it.toPair() }
    private fun category(tx: LedgerTransaction) = tx.category?.trim()?.takeIf(String::isNotEmpty) ?: "Uncategorized"
    val categories = breakdown(rows, ::category)
    val previousCategories = breakdown(prior, ::category)
    val methods = breakdown(rows) { it.paymentMethod?.trim()?.takeIf(String::isNotEmpty) ?: "Unspecified" }
    val accounts = breakdown(rows) { accountNames[it.accountId] ?: "Unassigned" }
    fun growth(value: Long = total.spending, baseline: Long = previous.spending) =
        if (baseline <= 0) null else (value.toBigDecimal() - baseline.toBigDecimal()).movePointRight(2)
            .divide(baseline.toBigDecimal(), 1, RoundingMode.HALF_UP)
}
