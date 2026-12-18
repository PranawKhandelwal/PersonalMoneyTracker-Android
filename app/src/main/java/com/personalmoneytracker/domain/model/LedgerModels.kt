package com.personalmoneytracker.domain.model

data class Person(
    val id: Long,
    val name: String,
    val phone: String?,
    val notes: String?,
    val isSelf: Boolean,
    val createdAt: Long,
    val nickname: String? = null,
    val email: String? = null,
    val address: String? = null,
    val tags: List<String> = emptyList(),
    val relationship: String? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false
)

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    PURCHASE_REFUND("Purchase refund"),
    MONEY_GIVEN("Money given"),
    MONEY_RECEIVED("Money received"),
    PARTIAL_REPAYMENT("Partial repayment"),
    FULL_REPAYMENT("Full repayment"),
    ADJUSTMENT("Adjustment"),
    REFUND("Refund"),
    SETTLEMENT("Settlement"),
    OPENING_BALANCE("Opening balance"),
    TRANSFER("Transfer"),
    OTHER("Other");

    val personal: Boolean get() = this == INCOME || this == EXPENSE || this == PURCHASE_REFUND

    companion object {
        fun fromKey(key: String?): TransactionType = entries.firstOrNull { it.name == key } ?: OTHER
    }
}

data class LedgerTransaction(
    val id: Long,
    val fromPersonId: Long,
    val toPersonId: Long,
    val amountPaise: Long,
    val description: String?,
    val category: String?,
    val dateMillis: Long,
    val createdAt: Long,
    val transactionType: TransactionType = TransactionType.TRANSFER,
    val notes: String? = null,
    val paymentMethod: String? = null,
    val reference: String? = null,
    val tags: List<String> = emptyList(),
    val reminderMillis: Long? = null,
    val accountId: Long? = null,
    val voidedAt: Long? = null,
    val updatedAt: Long? = null,
    val settlementBatchId: Long? = null,
    val title: String? = null,
    val hasReceipt: Boolean = false
) {
    val standalone get() = transactionType.personal && fromPersonId == toPersonId
    fun paidBy(id: Long) = fromPersonId == id && (!standalone || transactionType == TransactionType.EXPENSE)
    fun receivedBy(id: Long) = toPersonId == id && (!standalone || transactionType != TransactionType.EXPENSE)
    val externalLabel get() = title ?: category ?: transactionType.label
}

data class Account(
    val id: Long,
    val name: String,
    val type: String,
    val openingBalancePaise: Long,
    val isArchived: Boolean,
    val createdAt: Long
)

data class AccountTransfer(
    val id: Long,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amountPaise: Long,
    val dateMillis: Long,
    val description: String? = null,
    val voidedAt: Long? = null,
    val createdAt: Long = dateMillis
)

data class AccountBalance(
    val account: Account,
    val currentBalancePaise: Long,
    val totalIncomingPaise: Long,
    val totalOutgoingPaise: Long,
    val transactionCount: Int
)

data class SettlementBatch(
    val id: Long,
    val createdAt: Long,
    val totalAmountPaise: Long,
    val transferCount: Int,
    val strategy: String,
    val reversedAt: Long?
)

data class FinancialSnapshot(
    val totalMoneyLentPaise: Long,
    val totalMoneyBorrowedPaise: Long,
    val totalReturnedToMePaise: Long,
    val totalReturnedByMePaise: Long,
    val outstandingReceivablesPaise: Long,
    val outstandingPayablesPaise: Long,
    val netFinancialPositionPaise: Long,
    val totalExchangedPaise: Long,
    val activeDebtCount: Int,
    val settledDebtCount: Int
)

data class MonthlyFlow(
    val year: Int,
    val month: Int,
    val moneyGivenPaise: Long,
    val moneyReceivedPaise: Long,
    val repaymentsPaise: Long
)

enum class RecurringFrequency(val label: String) {
    DAILY("Daily"), WEEKLY("Weekly"), MONTHLY("Monthly"), YEARLY("Yearly"), CUSTOM("Custom interval");

    companion object {
        fun fromKey(value: String?): RecurringFrequency = entries.firstOrNull { it.name == value } ?: MONTHLY
    }
}

data class RecurringTransactionTemplate(
    val id: Long,
    val label: String,
    val fromPersonId: Long,
    val toPersonId: Long,
    val amountPaise: Long,
    val description: String?,
    val category: String?,
    val paymentMethod: String?,
    val frequency: RecurringFrequency,
    val intervalCount: Int,
    val startAt: Long,
    val endAt: Long?,
    val nextDueAt: Long,
    val reminderMillis: Long?,
    val accountId: Long?,
    val isActive: Boolean,
    val createdAt: Long,
    val transactionType: TransactionType = TransactionType.TRANSFER
)

data class TransactionWithNames(
    val transaction: LedgerTransaction,
    val fromName: String,
    val toName: String,
    val fromIsSelf: Boolean,
    val toIsSelf: Boolean
)

enum class BalanceStatus {
    THEY_OWE_ME,
    I_OWE,
    SETTLED
}

data class PersonSummary(
    val person: Person,
    val totalGivenByMePaise: Long,
    val totalReceivedByMePaise: Long,
    val netBalanceWithMePaise: Long,
    val networkNetBalancePaise: Long,
    val status: BalanceStatus
)

data class PersonDetailSummary(
    val person: Person,
    val totalGivenByMePaise: Long,
    val totalGivenToMePaise: Long,
    val theyCurrentlyOweMePaise: Long,
    val iCurrentlyOweThemPaise: Long,
    val finalNetBalancePaise: Long,
    val networkNetBalancePaise: Long,
    val transactions: List<TransactionWithNames>
)

data class DashboardSummary(
    val selfPerson: Person,
    val totalMoneyIGavePaise: Long,
    val totalMoneyIWillReceivePaise: Long,
    val totalMoneyIOwePaise: Long,
    val netBalancePaise: Long,
    val peopleSummaries: List<PersonSummary>,
    val recentTransactions: List<TransactionWithNames>,
    val settlementCount: Int,
    val totalUnsettledPaise: Long
)

data class PersonNetBalance(
    val person: Person,
    val totalGivenPaise: Long,
    val totalReceivedPaise: Long,
    val netBalancePaise: Long // Positive = should receive, Negative = should pay
)

data class SettlementSuggestion(
    val fromPerson: Person, // Debtor who pays
    val toPerson: Person,   // Creditor who receives
    val amountPaise: Long
)

data class SettlementSummary(
    val personBalances: List<PersonNetBalance>,
    val suggestions: List<SettlementSuggestion>,
    val totalUnsettledPaise: Long,
    val paymentCount: Int,
    val zeroSumCheckPaise: Long
)

enum class TransactionDirectionFilter(val label: String) {
    ALL("All Directions"),
    GIVEN_BY_ME("I Gave"),
    RECEIVED_BY_ME("I Received"),
    OTHER_PARTIES("Between Others")
}

enum class SortOrder(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First")
}

data class TransactionFilter(
    val query: String = "",
    val personId: Long? = null,
    val direction: TransactionDirectionFilter = TransactionDirectionFilter.ALL,
    val startDateMillis: Long? = null,
    val endDateMillis: Long? = null,
    val minAmountPaise: Long? = null,
    val maxAmountPaise: Long? = null,
    val transactionType: TransactionType? = null,
    val category: String? = null,
    val accountId: Long? = null,
    val sortOrder: SortOrder = SortOrder.NEWEST_FIRST
)

object TransactionCategories {
    val defaults = listOf(
        "Personal Loan",
        "Returned Money",
        "Food & Dining",
        "Travel",
        "Shopping",
        "Rent & Bills",
        "Emergency",
        "Settlement",
        "Other"
    )
}
