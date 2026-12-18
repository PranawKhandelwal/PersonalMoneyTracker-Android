package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.*

data class Movement(val date: Long, val label: String, val amount: Long)

fun accountHistory(id: Long, self: Long, transactions: List<LedgerTransaction>,
    transfers: List<AccountTransfer>, accounts: List<Account>): List<Movement> {
    val names = accounts.associate { it.id to it.name }
    return buildList {
        FinancialCalculator.active(transactions).filter { it.accountId == id }.forEach {
            val delta = when {
                it.paidBy(self) -> -it.amountPaise
                it.receivedBy(self) -> it.amountPaise
                else -> return@forEach
            }
            add(Movement(it.dateMillis, it.title ?: it.description ?: it.transactionType.label, delta))
        }
        transfers.filter { it.voidedAt == null && it.amountPaise > 0 && it.fromAccountId != it.toAccountId }.forEach {
            val note = it.description?.let { text -> " · " + text }.orEmpty()
            when (id) {
                it.fromAccountId -> add(Movement(it.dateMillis, "To " + names[it.toAccountId] + note, -it.amountPaise))
                it.toAccountId -> add(Movement(it.dateMillis, "From " + names[it.fromAccountId] + note, it.amountPaise))
            }
        }
    }.sortedByDescending { it.date }
}
