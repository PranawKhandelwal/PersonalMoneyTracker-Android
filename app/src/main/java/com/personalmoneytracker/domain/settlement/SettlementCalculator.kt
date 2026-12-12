package com.personalmoneytracker.domain.settlement

import com.personalmoneytracker.domain.model.BalanceStatus
import com.personalmoneytracker.domain.model.DashboardSummary
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.PersonDetailSummary
import com.personalmoneytracker.domain.model.PersonNetBalance
import com.personalmoneytracker.domain.model.PersonSummary
import com.personalmoneytracker.domain.model.SettlementSuggestion
import com.personalmoneytracker.domain.model.SettlementSummary
import com.personalmoneytracker.domain.model.TransactionWithNames
import kotlin.math.abs

/**
 * Pure Kotlin financial calculation engine using exact integer minor units (paise).
 *
 * Sign convention:
 * A transaction (fromPerson -> toPerson, amount) means `fromPerson` gave `amount` to `toPerson`.
 * Therefore:
 * - `fromPerson` is owed `+amount` (net balance increases by +amount).
 * - `toPerson` owes `-amount` (net balance decreases by -amount).
 *
 * Sum of all net balances across all people is strictly guaranteed to equal 0.
 */
object SettlementCalculator {

    fun calculateSettlement(
        people: List<Person>,
        transactions: List<LedgerTransaction>
    ): SettlementSummary {
        val activeTransactions = FinancialCalculator.active(transactions)
        if (people.isEmpty()) {
            return SettlementSummary(
                personBalances = emptyList(),
                suggestions = emptyList(),
                totalUnsettledPaise = 0L,
                paymentCount = 0,
                zeroSumCheckPaise = 0L
            )
        }

        val givenMap = HashMap<Long, Long>()
        val receivedMap = HashMap<Long, Long>()

        for (tx in activeTransactions) {
            givenMap[tx.fromPersonId] = (givenMap[tx.fromPersonId] ?: 0L) + tx.amountPaise
            receivedMap[tx.toPersonId] = (receivedMap[tx.toPersonId] ?: 0L) + tx.amountPaise
        }

        val balances = people.map { person ->
            val given = givenMap[person.id] ?: 0L
            val received = receivedMap[person.id] ?: 0L
            PersonNetBalance(
                person = person,
                totalGivenPaise = given,
                totalReceivedPaise = received,
                netBalancePaise = given - received
            )
        }

        val zeroSumCheck = balances.sumOf { it.netBalancePaise }
        val totalUnsettled = balances.filter { it.netBalancePaise > 0L }.sumOf { it.netBalancePaise }

        val suggestions = minimizeTransfers(balances)

        return SettlementSummary(
            personBalances = balances.sortedByDescending { abs(it.netBalancePaise) },
            suggestions = suggestions,
            totalUnsettledPaise = totalUnsettled,
            paymentCount = suggestions.size,
            zeroSumCheckPaise = zeroSumCheck
        )
    }

    /**
     * Minimizes the number of transfers by:
     * 1. First matching exact opposite pairs (debtor -X with creditor +X) to avoid unnecessary splits.
     * 2. Matching remaining largest debtor with largest creditor greedily until all balances reach 0.
     */
    private fun minimizeTransfers(balances: List<PersonNetBalance>): List<SettlementSuggestion> {
        val debtors = balances
            .filter { it.netBalancePaise < 0L }
            .map { MutableBalance(it.person, -it.netBalancePaise) } // positive amount owed
            .toMutableList()

        val creditors = balances
            .filter { it.netBalancePaise > 0L }
            .map { MutableBalance(it.person, it.netBalancePaise) } // positive amount to receive
            .toMutableList()

        val result = mutableListOf<SettlementSuggestion>()

        // Pass 1: Exact-amount opposite matches
        val dIter = debtors.iterator()
        while (dIter.hasNext()) {
            val debtor = dIter.next()
            val exactCreditorIndex = creditors.indexOfFirst { it.amount == debtor.amount && it.amount > 0L }
            if (exactCreditorIndex >= 0) {
                val creditor = creditors[exactCreditorIndex]
                result.add(
                    SettlementSuggestion(
                        fromPerson = debtor.person,
                        toPerson = creditor.person,
                        amountPaise = debtor.amount
                    )
                )
                creditors.removeAt(exactCreditorIndex)
                dIter.remove()
            }
        }

        // Pass 2: Greedy largest-debtor to largest-creditor matching
        while (debtors.isNotEmpty() && creditors.isNotEmpty()) {
            debtors.sortByDescending { it.amount }
            creditors.sortByDescending { it.amount }

            val debtor = debtors.first()
            val creditor = creditors.first()
            val transfer = minOf(debtor.amount, creditor.amount)

            if (transfer > 0L) {
                result.add(
                    SettlementSuggestion(
                        fromPerson = debtor.person,
                        toPerson = creditor.person,
                        amountPaise = transfer
                    )
                )
            }

            debtor.amount -= transfer
            creditor.amount -= transfer

            if (debtor.amount == 0L) debtors.removeAt(0)
            if (creditor.amount == 0L) creditors.removeAt(0)
        }

        return result
    }

    fun buildDashboardSummary(
        selfPerson: Person,
        people: List<Person>,
        transactions: List<LedgerTransaction>
    ): DashboardSummary {
        val activeTransactions = FinancialCalculator.active(transactions)
        val personMap = people.associateBy { it.id }
        val settlement = calculateSettlement(people, activeTransactions)
        val networkBalanceMap = settlement.personBalances.associate { it.person.id to it.netBalancePaise }

        val totalMoneyIGave = activeTransactions
            .filter { it.fromPersonId == selfPerson.id }
            .sumOf { it.amountPaise }

        val otherPeople = people.filter { !it.isSelf }
        val peopleSummaries = otherPeople.map { other ->
            val givenByMe = activeTransactions
                .filter { it.fromPersonId == selfPerson.id && it.toPersonId == other.id }
                .sumOf { it.amountPaise }
            val receivedByMe = activeTransactions
                .filter { it.fromPersonId == other.id && it.toPersonId == selfPerson.id }
                .sumOf { it.amountPaise }
            val directNet = givenByMe - receivedByMe
            val status = when {
                directNet > 0L -> BalanceStatus.THEY_OWE_ME
                directNet < 0L -> BalanceStatus.I_OWE
                else -> BalanceStatus.SETTLED
            }
            PersonSummary(
                person = other,
                totalGivenByMePaise = givenByMe,
                totalReceivedByMePaise = receivedByMe,
                netBalanceWithMePaise = directNet,
                networkNetBalancePaise = networkBalanceMap[other.id] ?: 0L,
                status = status
            )
        }.sortedWith(
            compareByDescending<PersonSummary> { abs(it.netBalanceWithMePaise) }
                .thenBy { it.person.name.lowercase() }
        )

        val totalIWillReceive = peopleSummaries
            .filter { it.netBalanceWithMePaise > 0L }
            .sumOf { it.netBalanceWithMePaise }

        val totalIOwe = peopleSummaries
            .filter { it.netBalanceWithMePaise < 0L }
            .sumOf { -it.netBalanceWithMePaise }

        val recent = activeTransactions
            .sortedWith(compareByDescending<LedgerTransaction> { it.dateMillis }.thenByDescending { it.createdAt })
            .take(8)
            .mapNotNull { tx ->
                val from = personMap[tx.fromPersonId] ?: return@mapNotNull null
                val to = personMap[tx.toPersonId] ?: return@mapNotNull null
                TransactionWithNames(
                    transaction = tx,
                    fromName = from.name,
                    toName = to.name,
                    fromIsSelf = from.isSelf,
                    toIsSelf = to.isSelf
                )
            }

        return DashboardSummary(
            selfPerson = selfPerson,
            totalMoneyIGavePaise = totalMoneyIGave,
            totalMoneyIWillReceivePaise = totalIWillReceive,
            totalMoneyIOwePaise = totalIOwe,
            netBalancePaise = totalIWillReceive - totalIOwe,
            peopleSummaries = peopleSummaries,
            recentTransactions = recent,
            settlementCount = settlement.paymentCount,
            totalUnsettledPaise = settlement.totalUnsettledPaise
        )
    }

    fun buildPersonDetailSummary(
        selfPerson: Person,
        targetPerson: Person,
        allPeople: List<Person>,
        transactions: List<LedgerTransaction>
    ): PersonDetailSummary {
        val activeTransactions = FinancialCalculator.active(transactions)
        val personMap = allPeople.associateBy { it.id }
        val settlement = calculateSettlement(allPeople, activeTransactions)
        val networkBalance = settlement.personBalances
            .firstOrNull { it.person.id == targetPerson.id }
            ?.netBalancePaise ?: 0L

        val givenByMe = activeTransactions
            .filter { it.fromPersonId == selfPerson.id && it.toPersonId == targetPerson.id }
            .sumOf { it.amountPaise }

        val givenToMe = activeTransactions
            .filter { it.fromPersonId == targetPerson.id && it.toPersonId == selfPerson.id }
            .sumOf { it.amountPaise }

        val directNet = givenByMe - givenToMe
        val theyOweMe = if (directNet > 0L) directNet else 0L
        val iOweThem = if (directNet < 0L) -directNet else 0L

        val personTransactions = activeTransactions
            .filter { it.fromPersonId == targetPerson.id || it.toPersonId == targetPerson.id }
            .sortedWith(compareByDescending<LedgerTransaction> { it.dateMillis }.thenByDescending { it.createdAt })
            .mapNotNull { tx ->
                val from = personMap[tx.fromPersonId] ?: return@mapNotNull null
                val to = personMap[tx.toPersonId] ?: return@mapNotNull null
                TransactionWithNames(
                    transaction = tx,
                    fromName = from.name,
                    toName = to.name,
                    fromIsSelf = from.isSelf,
                    toIsSelf = to.isSelf
                )
            }

        return PersonDetailSummary(
            person = targetPerson,
            totalGivenByMePaise = givenByMe,
            totalGivenToMePaise = givenToMe,
            theyCurrentlyOweMePaise = theyOweMe,
            iCurrentlyOweThemPaise = iOweThem,
            finalNetBalancePaise = directNet,
            networkNetBalancePaise = networkBalance,
            transactions = personTransactions
        )
    }

    private data class MutableBalance(
        val person: Person,
        var amount: Long
    )
}
