package com.personalmoneytracker.ui.viewmodel

import android.app.Application
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personalmoneytracker.data.backup.ImportMode
import com.personalmoneytracker.data.backup.ImportPreview
import com.personalmoneytracker.data.local.AppDatabase
import com.personalmoneytracker.data.preferences.AppPreferences
import com.personalmoneytracker.data.preferences.UserSettings
import com.personalmoneytracker.data.preferences.GlassIntensity
import com.personalmoneytracker.data.repository.LedgerRepository
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountBalance
import com.personalmoneytracker.domain.model.AccountTransfer
import com.personalmoneytracker.domain.model.DashboardSummary
import com.personalmoneytracker.domain.model.FinancialSnapshot
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.PersonDetailSummary
import com.personalmoneytracker.domain.model.SettlementSummary
import com.personalmoneytracker.domain.model.SettlementBatch
import com.personalmoneytracker.domain.model.SortOrder
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.NavigationStyle
import com.personalmoneytracker.domain.model.TransactionDirectionFilter
import com.personalmoneytracker.domain.model.TransactionFilter
import com.personalmoneytracker.domain.model.TransactionWithNames
import com.personalmoneytracker.domain.model.TransactionType
import com.personalmoneytracker.domain.model.RecurringFrequency
import com.personalmoneytracker.domain.model.RecurringTransactionTemplate
import com.personalmoneytracker.domain.settlement.FinancialCalculator
import com.personalmoneytracker.domain.settlement.SettlementCalculator
import com.personalmoneytracker.domain.util.MoneyUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LedgerUiState(
    val isReady: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val selfPerson: Person? = null,
    val allPeople: List<Person> = emptyList(),
    val otherPeople: List<Person> = emptyList(),
    val allTransactions: List<LedgerTransaction> = emptyList(),
    val filteredTransactions: List<TransactionWithNames> = emptyList(),
    val filter: TransactionFilter = TransactionFilter(),
    val peopleSearchQuery: String = "",
    val dashboardSummary: DashboardSummary? = null,
    val settlementSummary: SettlementSummary = SettlementSummary(emptyList(), emptyList(), 0L, 0, 0L),
    val financialSnapshot: FinancialSnapshot? = null,
    val accounts: List<Account> = emptyList(),
    val accountTransfers: List<AccountTransfer> = emptyList(),
    val accountBalances: List<AccountBalance> = emptyList(),
    val settlementBatches: List<SettlementBatch> = emptyList(),
    val recurringTemplates: List<RecurringTransactionTemplate> = emptyList(),
    val importPreview: ImportPreview? = null
)

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val preferences = AppPreferences(application)
    private val repository = LedgerRepository(database, preferences)

    private val _filter = MutableStateFlow(TransactionFilter())
    private val _peopleSearch = MutableStateFlow("")
    private val _importPreview = MutableStateFlow<ImportPreview?>(null)
    private var lastDeletedTransactions: List<LedgerTransaction>? = null
    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSelfPersonExists()
        }
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        repository.settings,
        repository.peopleFlow,
        repository.transactionsFlow,
        _filter,
        _peopleSearch,
        _importPreview,
        repository.accountsFlow,
        repository.accountTransfersFlow,
        repository.settlementBatchesFlow,
        repository.recurringTemplatesFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[0] as UserSettings
        @Suppress("UNCHECKED_CAST")
        val people = values[1] as List<Person>
        @Suppress("UNCHECKED_CAST")
        val transactions = values[2] as List<LedgerTransaction>
        val filter = values[3] as TransactionFilter
        val peopleSearch = values[4] as String
        val importPreview = values[5] as ImportPreview?
        @Suppress("UNCHECKED_CAST")
        val accounts = values[6] as List<Account>
        @Suppress("UNCHECKED_CAST")
        val accountTransfers = values[7] as List<AccountTransfer>
        @Suppress("UNCHECKED_CAST")
        val settlementBatches = values[8] as List<SettlementBatch>
        @Suppress("UNCHECKED_CAST")
        val recurringTemplates = values[9] as List<RecurringTransactionTemplate>

        val selfPerson = people.firstOrNull { it.isSelf } ?: Person(
            id = 0L,
            name = settings.selfName,
            phone = null,
            notes = null,
            isSelf = true,
            createdAt = 0L
        )
        val otherPeople = people.filter { !it.isSelf }
        val personMap = people.associateBy { it.id }

        val dashboard = SettlementCalculator.buildDashboardSummary(selfPerson, people, transactions)
        val settlement = SettlementCalculator.calculateSettlement(people, transactions)
        val snapshot = FinancialCalculator.snapshot(selfPerson, people, transactions)
        val accountBalances = FinancialCalculator.accountBalances(accounts, selfPerson.id, transactions, accountTransfers)
        val filteredTx = applyTransactionFilter(transactions, personMap, selfPerson.id, filter)

        LedgerUiState(
            isReady = people.isNotEmpty(),
            settings = settings,
            selfPerson = selfPerson,
            allPeople = people,
            otherPeople = otherPeople,
            allTransactions = transactions,
            filteredTransactions = filteredTx,
            filter = filter,
            peopleSearchQuery = peopleSearch,
            dashboardSummary = dashboard,
            settlementSummary = settlement,
            financialSnapshot = snapshot,
            accounts = accounts,
            accountTransfers = accountTransfers,
            accountBalances = accountBalances,
            settlementBatches = settlementBatches,
            recurringTemplates = recurringTemplates,
            importPreview = importPreview
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState()
    )

    fun personDetailFlow(personId: Long): StateFlow<PersonDetailSummary?> {
        return combine(
            repository.peopleFlow,
            repository.transactionsFlow,
            repository.settings
        ) { people, transactions, settings ->
            val selfPerson = people.firstOrNull { it.isSelf } ?: Person(
                id = 0L,
                name = settings.selfName,
                phone = null,
                notes = null,
                isSelf = true,
                createdAt = 0L
            )
            val target = people.firstOrNull { it.id == personId } ?: return@combine null
            SettlementCalculator.buildPersonDetailSummary(selfPerson, target, people, transactions)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )
    }

    fun setPeopleSearchQuery(query: String) {
        _peopleSearch.value = query
    }

    fun updateTransactionFilter(transform: (TransactionFilter) -> TransactionFilter) {
        _filter.value = transform(_filter.value)
    }

    fun clearTransactionFilters() {
        _filter.value = TransactionFilter()
    }

    fun addPerson(
        name: String,
        phone: String?,
        notes: String?,
        nickname: String? = null,
        email: String? = null,
        address: String? = null,
        relationship: String? = null,
        tags: List<String> = emptyList(),
        onSuccess: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val id = repository.addPerson(name, phone, notes, nickname, email, address, relationship, tags)
                emitMessage("Added $name")
                onSuccess(id)
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not add person")
            }
        }
    }

    fun updatePerson(
        person: Person,
        name: String,
        phone: String?,
        notes: String?,
        nickname: String? = person.nickname,
        email: String? = person.email,
        address: String? = person.address,
        relationship: String? = person.relationship,
        tags: List<String> = person.tags
    ) {
        viewModelScope.launch {
            try {
                repository.updatePerson(person, name, phone, notes, nickname, email, address, relationship, tags)
                emitMessage("Updated ${name.trim()}")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not update person")
            }
        }
    }

    suspend fun countTransactionsForPerson(personId: Long): Int {
        return repository.countTransactionsForPerson(personId)
    }

    fun deletePerson(person: Person) {
        viewModelScope.launch {
            try {
                repository.setPersonArchived(person.id, !person.isArchived)
                emitMessage(if (person.isArchived) "Restored ${person.name}" else "Archived ${person.name}; transaction history is preserved")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not delete person")
            }
        }
    }

    fun setPersonPinned(person: Person, pinned: Boolean) {
        viewModelScope.launch {
            try {
                repository.setPersonPinned(person.id, pinned)
                emitMessage(if (pinned) "${person.name} pinned" else "${person.name} unpinned")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not update favorite")
            }
        }
    }

    fun addTransaction(
        fromPersonId: Long,
        toPersonId: Long,
        amountInput: String,
        description: String?,
        category: String?,
        dateMillis: Long,
        transactionType: TransactionType = TransactionType.TRANSFER,
        notes: String? = null,
        paymentMethod: String? = null,
        reference: String? = null,
        accountId: Long? = null,
        onSuccess: () -> Unit = {}
    ) {
        val paise = MoneyUtils.parseToPaise(amountInput)
        if (paise == null) {
            emitMessageAsync("Enter a valid positive amount")
            return
        }
        if (fromPersonId == toPersonId) {
            emitMessageAsync("From and To people must be different")
            return
        }
        viewModelScope.launch {
            try {
                repository.addTransaction(fromPersonId, toPersonId, paise, description, category, dateMillis, transactionType, notes, paymentMethod, reference, accountId)
                emitMessage("Transaction saved")
                onSuccess()
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not save transaction")
            }
        }
    }

    fun updateTransaction(
        existing: LedgerTransaction,
        fromPersonId: Long,
        toPersonId: Long,
        amountInput: String,
        description: String?,
        category: String?,
        dateMillis: Long,
        transactionType: TransactionType = existing.transactionType,
        notes: String? = existing.notes,
        paymentMethod: String? = existing.paymentMethod,
        reference: String? = existing.reference,
        accountId: Long? = existing.accountId,
        onSuccess: () -> Unit = {}
    ) {
        val paise = MoneyUtils.parseToPaise(amountInput)
        if (paise == null) {
            emitMessageAsync("Enter a valid positive amount")
            return
        }
        if (fromPersonId == toPersonId) {
            emitMessageAsync("From and To people must be different")
            return
        }
        viewModelScope.launch {
            try {
                repository.updateTransaction(existing, fromPersonId, toPersonId, paise, description, category, dateMillis, transactionType, notes, paymentMethod, reference, accountId)
                emitMessage("Transaction updated")
                onSuccess()
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not update transaction")
            }
        }
    }

    fun deleteTransaction(tx: LedgerTransaction) {
        viewModelScope.launch {
            try {
                repository.deleteTransaction(tx)
                lastDeletedTransactions = listOf(tx)
                emitMessage("Transaction removed · Undo is available")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not delete transaction")
            }
        }
    }

    fun bulkDeleteTransactions(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                val removed = repository.deleteTransactions(ids)
                if (removed.isNotEmpty()) {
                    lastDeletedTransactions = removed
                    emitMessage("${removed.size} transactions removed · Undo is available")
                }
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not remove selected transactions")
            }
        }
    }

    fun bulkSetTransactionCategory(ids: List<Long>, category: String?) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                repository.bulkSetTransactionCategory(ids, category)
                emitMessage("Updated the category on ${ids.size} transaction${if (ids.size == 1) "" else "s"}")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not update selected transactions")
            }
        }
    }

    fun undoLastTransactionDeletion() {
        val deleted = lastDeletedTransactions ?: return
        viewModelScope.launch {
            try {
                deleted.forEach { repository.restoreTransaction(it) }
                lastDeletedTransactions = null
                emitMessage(if (deleted.size == 1) "Transaction restored" else "${deleted.size} transactions restored")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not restore transaction")
            }
        }
    }

    fun markSettlementCompleted() {
        val suggestions = uiState.value.settlementSummary.suggestions
        if (suggestions.isEmpty()) return
        viewModelScope.launch {
            try {
                repository.recordSettlements(suggestions)
                emitMessage("Settlement recorded (${suggestions.size} payment${if (suggestions.size == 1) "" else "s"})")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not record settlement")
            }
        }
    }

    fun reverseSettlementBatch(batchId: Long) {
        viewModelScope.launch {
            try {
                if (repository.reverseSettlementBatch(batchId)) emitMessage("Settlement reversed and audited")
                else emitMessage("Settlement could not be reversed")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not reverse settlement")
            }
        }
    }

    fun addAccount(name: String, type: String, openingBalanceInput: String) {
        val balance = parseSignedPaise(openingBalanceInput) ?: run {
            emitMessageAsync("Enter a valid opening balance")
            return
        }
        viewModelScope.launch {
            try {
                repository.addAccount(name, type, balance)
                emitMessage("Account created")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not create account")
            }
        }
    }

    fun transferBetweenAccounts(fromId: Long, toId: Long, amountInput: String, description: String?) {
        val amount = MoneyUtils.parseToPaise(amountInput) ?: run {
            emitMessageAsync("Enter a valid positive transfer amount")
            return
        }
        viewModelScope.launch {
            try {
                repository.addAccountTransfer(fromId, toId, amount, System.currentTimeMillis(), description)
                emitMessage("Account transfer recorded; people’s balances are unchanged")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not record account transfer")
            }
        }
    }

    fun addRecurringTemplate(
        label: String,
        fromPersonId: Long,
        toPersonId: Long,
        amountInput: String,
        description: String?,
        category: String?,
        frequency: RecurringFrequency,
        intervalCount: Int,
        startAt: Long,
        endAt: Long?
    ) {
        val amount = MoneyUtils.parseToPaise(amountInput) ?: run {
            emitMessageAsync("Enter a valid positive amount")
            return
        }
        viewModelScope.launch {
            try {
                repository.addRecurringTemplate(label, fromPersonId, toPersonId, amount, description, category, frequency, intervalCount, startAt, endAt)
                emitMessage("Schedule saved. Nothing is recorded until you confirm it.")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not save schedule")
            }
        }
    }

    fun recordRecurringTemplate(template: RecurringTransactionTemplate) {
        viewModelScope.launch {
            try {
                if (repository.recordRecurringTemplate(template.id)) emitMessage("${template.label} recorded")
                else emitMessage("This item is not due yet or is paused")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not record scheduled transaction")
            }
        }
    }

    fun setRecurringTemplateActive(template: RecurringTransactionTemplate, active: Boolean) {
        viewModelScope.launch { repository.setRecurringTemplateActive(template.id, active) }
    }

    fun deleteRecurringTemplate(template: RecurringTransactionTemplate) {
        viewModelScope.launch {
            repository.deleteRecurringTemplate(template.id)
            emitMessage("Schedule removed; no ledger entries were changed")
        }
    }

    fun settlePerson(personId: Long) {
        val state = uiState.value
        val self = state.selfPerson ?: return
        val person = state.dashboardSummary?.peopleSummaries?.firstOrNull { it.person.id == personId } ?: return
        val amount = kotlin.math.abs(person.netBalanceWithMePaise)
        if (amount <= 0L) return
        val (fromId, toId) = if (person.netBalanceWithMePaise > 0L) {
            personId to self.id
        } else {
            self.id to personId
        }
        val payer = state.allPeople.firstOrNull { it.id == fromId } ?: return
        val receiver = state.allPeople.firstOrNull { it.id == toId } ?: return
        viewModelScope.launch {
            try {
                repository.recordSettlements(listOf(com.personalmoneytracker.domain.model.SettlementSuggestion(payer, receiver, amount)))
                emitMessage("${person.person.name} settled")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not settle this person")
            }
        }
    }

    fun updateSelfName(name: String) {
        viewModelScope.launch {
            repository.updateSelfName(name)
            emitMessage("Your name updated")
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        repository.updateThemeMode(mode)
    }

    fun updateCurrency(currency: CurrencyOption) {
        repository.updateCurrency(currency)
    }

    fun updateGlassIntensity(value: GlassIntensity) = repository.updateGlassIntensity(value)
    fun updateReducedTransparency(value: Boolean) = repository.updateReducedTransparency(value)
    fun updateHighContrast(value: Boolean) = repository.updateHighContrast(value)
    fun updateDashboardLayout(value: DashboardLayout) = repository.updateDashboardLayout(value)
    fun updateNavigationStyle(value: NavigationStyle) = repository.updateNavigationStyle(value)
    fun updateBottomNavigationRoutes(value: List<String>) = repository.updateBottomNavigationRoutes(value)
    fun updateHideBalancesOnDashboard(value: Boolean) = repository.updateHideBalancesOnDashboard(value)
    fun updateHideAmountsInRecents(value: Boolean) = repository.updateHideAmountsInRecents(value)
    fun updateShowDashboardCharts(value: Boolean) = repository.updateShowDashboardCharts(value)
    fun updateShowDashboardStatistics(value: Boolean) = repository.updateShowDashboardStatistics(value)
    fun updateShowDashboardRecent(value: Boolean) = repository.updateShowDashboardRecent(value)

    fun exportJsonToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val json = repository.exportJson()
                writeTextToUri(uri, json)
                emitMessage("JSON backup exported")
            } catch (e: Exception) {
                emitMessage("Export failed: ${e.message}")
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val csv = repository.exportCsv()
                writeTextToUri(uri, csv)
                emitMessage("CSV transactions exported")
            } catch (e: Exception) {
                emitMessage("CSV export failed: ${e.message}")
            }
        }
    }

    fun exportPdfToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                val self = state.selfPerson ?: repository.ensureSelfPersonExists()
                val snapshot = FinancialCalculator.snapshot(self, state.allPeople, state.allTransactions)
                val activeTransactions = FinancialCalculator.active(state.allTransactions)
                    .sortedWith(compareByDescending<LedgerTransaction> { it.dateMillis }.thenByDescending { it.createdAt })
                withContext(Dispatchers.IO) {
                    val pdf = PdfDocument()
                    try {
                        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                        val page = pdf.startPage(pageInfo)
                        val canvas = page.canvas
                        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 23f; isFakeBoldText = true; color = android.graphics.Color.rgb(22, 35, 53) }
                        val heading = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f; isFakeBoldText = true; color = android.graphics.Color.rgb(70, 85, 104) }
                        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = android.graphics.Color.rgb(38, 48, 61) }
                        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = android.graphics.Color.rgb(100, 112, 128) }
                        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(220, 226, 234); strokeWidth = 1f }
                        var y = 52f
                        canvas.drawText("Ledger · Financial report", 40f, y, title)
                        y += 20f
                        canvas.drawText("Generated ${com.personalmoneytracker.domain.util.DateUtils.formatDate(System.currentTimeMillis())} · Stored locally", 40f, y, muted)
                        y += 34f
                        canvas.drawText("CURRENT POSITION", 40f, y, heading)
                        y += 22f
                        canvas.drawText("Receivables  ${MoneyUtils.formatAmount(snapshot.outstandingReceivablesPaise, state.settings.currency)}", 40f, y, body); y += 18f
                        canvas.drawText("Payables     ${MoneyUtils.formatAmount(snapshot.outstandingPayablesPaise, state.settings.currency)}", 40f, y, body); y += 18f
                        canvas.drawText("Net position ${MoneyUtils.formatAmount(snapshot.netFinancialPositionPaise, state.settings.currency)}", 40f, y, body); y += 18f
                        canvas.drawText("Historical exchange volume ${MoneyUtils.formatAmount(snapshot.totalExchangedPaise, state.settings.currency)}", 40f, y, body); y += 30f
                        canvas.drawLine(40f, y, 555f, y, line); y += 24f
                        canvas.drawText("RECENT TRANSACTIONS", 40f, y, heading); y += 20f
                        canvas.drawText("DATE", 40f, y, muted)
                        canvas.drawText("FROM → TO / DESCRIPTION", 125f, y, muted)
                        canvas.drawText("AMOUNT", 470f, y, muted)
                        y += 8f
                        canvas.drawLine(40f, y, 555f, y, line); y += 17f
                        val people = state.allPeople.associateBy { it.id }
                        activeTransactions.take(27).forEach { tx ->
                            val from = people[tx.fromPersonId]?.name ?: "Unknown"
                            val to = people[tx.toPersonId]?.name ?: "Unknown"
                            canvas.drawText(com.personalmoneytracker.domain.util.DateUtils.formatFileDate(tx.dateMillis), 40f, y, body)
                            val label = "$from → $to · ${(tx.description ?: tx.category ?: tx.transactionType.label).take(32)}"
                            canvas.drawText(label, 125f, y, body)
                            canvas.drawText(MoneyUtils.formatAmount(tx.amountPaise, state.settings.currency), 470f, y, body)
                            y += 19f
                            if (y > 790f) return@forEach
                        }
                        if (activeTransactions.size > 27) {
                            y += 8f
                            canvas.drawText("Showing latest 27 of ${activeTransactions.size} transactions. Export CSV for the complete register.", 40f, y, muted)
                        }
                        pdf.finishPage(page)
                        getApplication<Application>().contentResolver.openOutputStream(uri)?.use(pdf::writeTo)
                            ?: throw IllegalStateException("Unable to open destination file")
                    } finally {
                        pdf.close()
                    }
                }
                emitMessage("PDF report exported")
            } catch (e: Exception) {
                emitMessage("PDF export failed: ${e.message}")
            }
        }
    }

    fun loadImportPreviewFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val raw = readTextFromUri(uri)
                val previewResult = repository.previewImport(raw)
                previewResult.onSuccess { preview ->
                    _importPreview.value = preview
                }.onFailure { err ->
                    emitMessage(err.message ?: "Invalid JSON backup file")
                }
            } catch (e: Exception) {
                emitMessage("Could not read file: ${e.message}")
            }
        }
    }

    fun dismissImportPreview() {
        _importPreview.value = null
    }

    fun confirmImport(mode: ImportMode) {
        val preview = _importPreview.value ?: return
        viewModelScope.launch {
            try {
                repository.applyImport(preview.parsedBackup, mode)
                _importPreview.value = null
                val action = if (mode == ImportMode.REPLACE_ALL) "Restored backup" else "Merged backup"
                emitMessage(action)
            } catch (e: Exception) {
                emitMessage("Import failed: ${e.message}")
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            try {
                repository.clearAllData()
                emitMessage("All data cleared")
            } catch (e: Exception) {
                emitMessage("Could not clear data: ${e.message}")
            }
        }
    }

    private suspend fun writeTextToUri(uri: Uri, content: String) {
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: throw IllegalStateException("Unable to open destination file")
        }
    }

    private suspend fun readTextFromUri(uri: Uri): String {
        return withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: throw IllegalStateException("Unable to open selected file")
        }
    }

    private fun applyTransactionFilter(
        transactions: List<LedgerTransaction>,
        personMap: Map<Long, Person>,
        selfId: Long,
        filter: TransactionFilter
    ): List<TransactionWithNames> {
        val q = filter.query.trim().lowercase()

        val mapped = transactions.mapNotNull { tx ->
            if (tx.voidedAt != null) return@mapNotNull null
            val from = personMap[tx.fromPersonId] ?: return@mapNotNull null
            val to = personMap[tx.toPersonId] ?: return@mapNotNull null
            TransactionWithNames(
                transaction = tx,
                fromName = from.name,
                toName = to.name,
                fromIsSelf = from.isSelf,
                toIsSelf = to.isSelf
            )
        }.filter { item ->
            val tx = item.transaction

            val matchesPerson = filter.personId == null ||
                tx.fromPersonId == filter.personId ||
                tx.toPersonId == filter.personId

            val matchesDirection = when (filter.direction) {
                TransactionDirectionFilter.ALL -> true
                TransactionDirectionFilter.GIVEN_BY_ME -> tx.fromPersonId == selfId
                TransactionDirectionFilter.RECEIVED_BY_ME -> tx.toPersonId == selfId
                TransactionDirectionFilter.OTHER_PARTIES -> tx.fromPersonId != selfId && tx.toPersonId != selfId
            }

            val matchesStart = filter.startDateMillis == null || tx.dateMillis >= filter.startDateMillis
            val matchesEnd = filter.endDateMillis == null || tx.dateMillis <= filter.endDateMillis
            val matchesMin = filter.minAmountPaise == null || tx.amountPaise >= filter.minAmountPaise
            val matchesMax = filter.maxAmountPaise == null || tx.amountPaise <= filter.maxAmountPaise
            val matchesType = filter.transactionType == null || tx.transactionType == filter.transactionType
            val matchesCategory = filter.category == null || tx.category.equals(filter.category, ignoreCase = true)
            val matchesAccount = filter.accountId == null || tx.accountId == filter.accountId

            val matchesQuery = if (q.isEmpty()) {
                true
            } else {
                item.fromName.lowercase().contains(q) ||
                    item.toName.lowercase().contains(q) ||
                    tx.description.orEmpty().lowercase().contains(q) ||
                    tx.category.orEmpty().lowercase().contains(q) ||
                    tx.transactionType.label.lowercase().contains(q) ||
                    tx.paymentMethod.orEmpty().lowercase().contains(q) ||
                    tx.notes.orEmpty().lowercase().contains(q) ||
                    tx.reference.orEmpty().lowercase().contains(q) ||
                    MoneyUtils.paiseToPlainString(tx.amountPaise).contains(q)
            }

            matchesPerson && matchesDirection && matchesStart && matchesEnd && matchesMin && matchesMax && matchesType && matchesCategory && matchesAccount && matchesQuery
        }

        return when (filter.sortOrder) {
            SortOrder.NEWEST_FIRST -> mapped.sortedWith(
                compareByDescending<TransactionWithNames> { it.transaction.dateMillis }
                    .thenByDescending { it.transaction.createdAt }
            )
            SortOrder.OLDEST_FIRST -> mapped.sortedWith(
                compareBy<TransactionWithNames> { it.transaction.dateMillis }
                    .thenBy { it.transaction.createdAt }
            )
        }
    }

    private suspend fun emitMessage(msg: String) {
        _messages.emit(msg)
    }

    private fun emitMessageAsync(msg: String) {
        viewModelScope.launch { _messages.emit(msg) }
    }

    private fun parseSignedPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "")
        return try {
            val value = java.math.BigDecimal(cleaned).setScale(2, java.math.RoundingMode.UNNECESSARY)
            value.multiply(java.math.BigDecimal(100)).longValueExact()
        } catch (_: Exception) { null }
    }
}
