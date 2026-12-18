package com.personalmoneytracker.domain.util

import com.personalmoneytracker.domain.model.*
import java.time.*

class SearchEntry(val item: TransactionWithNames, private val account: String?, style: Int) {
    private val tx = item.transaction
    val date = DateUtils.toLocalDate(tx.dateMillis)
    val dayLabel = DateUtils.formatDate(tx.dateMillis, style)
    val text by lazy(LazyThreadSafetyMode.NONE) {
        listOfNotNull(item.fromName, item.toName, account, tx.title, tx.description, tx.notes, tx.category,
            tx.transactionType.label, tx.paymentMethod, tx.reference, tx.tags.joinToString(" "),
            MoneyUtils.paiseToPlainString(tx.amountPaise), date.toString(), date.month.name, dayLabel)
            .joinToString(" ").lowercase()
    }
}

class SearchResults(val rows: List<SearchEntry>) {
    val groups = rows.groupBy({ it.dayLabel }, { it.item })
    val outgoing = rows.count { it.item.fromIsSelf }
    val incoming = rows.count { it.item.toIsSelf }
    val volume = rows.sumOf { it.item.transaction.amountPaise }
}

class LedgerSearch(query: String, private val today: LocalDate = LocalDate.now()) {
    private val raw = query.trim().lowercase().trimEnd('.', '?')
    private val bound = Regex("""\b(above|over|below|under)\s*₹?([0-9,]+(?:\.[0-9]+)?)""").find(raw)
    private val amount = bound?.groupValues?.get(2)?.let(MoneyUtils::parseToPaise)
    private val thisMonth = raw.contains("this month")
    private val words = (bound?.let { raw.removeRange(it.range) } ?: raw).replace("this month","")
        .split(Regex("""\s+""")).map { it.removePrefix("#").removePrefix("₹") }
        .filterNot { it in listOf("", "show","all","money","to","in","from","me") }

    fun matches(item: TransactionWithNames, account: String?) = matches(SearchEntry(item, account, MoneyUtils.display.date))

    fun matches(entry: SearchEntry): Boolean {
        val item = entry.item
        if (raw.isEmpty()) return true
        val tx = item.transaction
        if (bound != null) {
            val limit = amount ?: return false
            if (bound.groupValues[1] in listOf("above","over")) {
                if (tx.amountPaise <= limit) return false
            } else if (tx.amountPaise >= limit) return false
        }
        if (thisMonth && YearMonth.from(entry.date) != YearMonth.from(today)) return false
        val repayment = com.personalmoneytracker.domain.settlement.FinancialCalculator.isRepayment(tx)
        return words.all { word ->
            when (word) {
                "expenses", "expense" -> tx.transactionType == TransactionType.EXPENSE
                "income" -> tx.transactionType == TransactionType.INCOME
                "lent", "borrowed" -> !repayment && !tx.transactionType.personal &&
                    (if (word == "lent") item.fromIsSelf else item.toIsSelf)
                "repayments", "repayment" -> repayment
                "received" -> item.toIsSelf
                "paid" -> item.fromIsSelf
                else -> word in entry.text
            }
        }
    }
}
