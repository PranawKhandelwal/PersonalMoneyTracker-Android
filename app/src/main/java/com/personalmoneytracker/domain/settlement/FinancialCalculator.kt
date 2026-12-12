package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountBalance
import com.personalmoneytracker.domain.model.AccountTransfer
import com.personalmoneytracker.domain.model.FinancialSnapshot
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.MonthlyFlow
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.TransactionType
import java.time.Instant
import java.time.ZoneId

/** Shared exact-minor-unit calculations for reports, dashboard, and account balances. */
object FinancialCalculator {
    fun active(transactions: List<LedgerTransaction>): List<LedgerTransaction> =
        transactions.filter { it.voidedAt == null && it.amountPaise > 0L && it.fromPersonId != it.toPersonId }

    fun snapshot(
        selfPerson: Person,
        people: List<Person>,
        transactions: List<LedgerTransaction>
    ): FinancialSnapshot {
        val active = active(transactions)
        val incoming = active.filter { it.toPersonId == selfPerson.id && it.fromPersonId != selfPerson.id }
        val outgoing = active.filter { it.fromPersonId == selfPerson.id && it.toPersonId != selfPerson.id }
        val repaidToMe = incoming.filter(::isRepayment).sumOf { it.amountPaise }
        val repaidByMe = outgoing.filter(::isRepayment).sumOf { it.amountPaise }
        val summary = SettlementCalculator.buildDashboardSummary(selfPerson, people, active)
        val pending = summary.peopleSummaries.count { it.netBalanceWithMePaise != 0L }
        val count = summary.peopleSummaries.size
        return FinancialSnapshot(
            totalMoneyLentPaise = outgoing.filterNot(::isRepayment).sumOf { it.amountPaise },
            totalMoneyBorrowedPaise = incoming.filterNot(::isRepayment).sumOf { it.amountPaise },
            totalReturnedToMePaise = repaidToMe,
            totalReturnedByMePaise = repaidByMe,
            outstandingReceivablesPaise = summary.totalMoneyIWillReceivePaise,
            outstandingPayablesPaise = summary.totalMoneyIOwePaise,
            netFinancialPositionPaise = summary.netBalancePaise,
            totalExchangedPaise = active.sumOf { it.amountPaise },
            activeDebtCount = pending,
            settledDebtCount = count - pending
        )
    }

    private fun isRepayment(transaction: LedgerTransaction): Boolean =
        transaction.transactionType in setOf(
            TransactionType.PARTIAL_REPAYMENT,
            TransactionType.FULL_REPAYMENT,
            TransactionType.REFUND,
            TransactionType.SETTLEMENT
        ) || transaction.category.equals("Returned Money", ignoreCase = true) ||
            transaction.category.equals("Settlement", ignoreCase = true)

    fun monthlyFlows(
        selfId: Long,
        transactions: List<LedgerTransaction>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<MonthlyFlow> {
        val buckets = linkedMapOf<Pair<Int, Int>, MutableList<Long>>()
        active(transactions).forEach { tx ->
            if (tx.fromPersonId != selfId && tx.toPersonId != selfId) return@forEach
            val date = Instant.ofEpochMilli(tx.dateMillis).atZone(zoneId)
            val amounts = buckets.getOrPut(date.year to date.monthValue) { mutableListOf(0L, 0L, 0L) }
            if (tx.fromPersonId == selfId) amounts[0] += tx.amountPaise
            else {
                amounts[1] += tx.amountPaise
                if (tx.transactionType in setOf(TransactionType.PARTIAL_REPAYMENT, TransactionType.FULL_REPAYMENT, TransactionType.SETTLEMENT) || tx.category.equals("Returned Money", true)) {
                    amounts[2] += tx.amountPaise
                }
            }
        }
        return buckets.entries.sortedWith(compareBy({ it.key.first }, { it.key.second })).map { (key, values) ->
            MonthlyFlow(key.first, key.second, values[0], values[1], values[2])
        }
    }

    fun accountBalances(
        accounts: List<Account>,
        selfPersonId: Long,
        transactions: List<LedgerTransaction>,
        transfers: List<AccountTransfer>
    ): List<AccountBalance> {
        val effects = accounts.associate { it.id to MutableAccountEffect(it.openingBalancePaise) }.toMutableMap()
        active(transactions).forEach { tx ->
            val id = tx.accountId ?: return@forEach
            val effect = effects[id] ?: return@forEach
            when {
                tx.fromPersonId == selfPersonId -> {
                    effect.balance -= tx.amountPaise
                    effect.outgoing += tx.amountPaise
                    effect.count++
                }
                tx.toPersonId == selfPersonId -> {
                    effect.balance += tx.amountPaise
                    effect.incoming += tx.amountPaise
                    effect.count++
                }
            }
        }
        transfers.filter { it.voidedAt == null && it.amountPaise > 0L && it.fromAccountId != it.toAccountId }.forEach { transfer ->
            effects[transfer.fromAccountId]?.let {
                it.balance -= transfer.amountPaise
                it.outgoing += transfer.amountPaise
                it.count++
            }
            effects[transfer.toAccountId]?.let {
                it.balance += transfer.amountPaise
                it.incoming += transfer.amountPaise
                it.count++
            }
        }
        return accounts.map { account ->
            val effect = effects.getValue(account.id)
            AccountBalance(account, effect.balance, effect.incoming, effect.outgoing, effect.count)
        }
    }

    private data class MutableAccountEffect(
        var balance: Long,
        var incoming: Long = 0L,
        var outgoing: Long = 0L,
        var count: Int = 0
    )
}
