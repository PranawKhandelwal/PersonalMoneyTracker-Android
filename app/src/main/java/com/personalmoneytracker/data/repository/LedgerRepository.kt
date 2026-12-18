package com.personalmoneytracker.data.repository

import com.personalmoneytracker.data.local.EntryDetails
import kotlinx.coroutines.flow.combine
import androidx.room.withTransaction
import com.personalmoneytracker.data.backup.BackupManager
import com.personalmoneytracker.data.backup.BackupSettlementEventRecord
import com.personalmoneytracker.data.backup.BackupTransactionRevisionRecord
import com.personalmoneytracker.data.backup.ImportMode
import com.personalmoneytracker.data.backup.ImportPreview
import com.personalmoneytracker.data.backup.ParsedBackup
import com.personalmoneytracker.data.local.AppDatabase
import com.personalmoneytracker.data.local.entity.AccountEntity
import com.personalmoneytracker.data.local.entity.AccountTransferEntity
import com.personalmoneytracker.data.local.entity.PersonEntity
import com.personalmoneytracker.data.local.entity.SettlementAuditEventEntity
import com.personalmoneytracker.data.local.entity.SettlementBatchEntity
import com.personalmoneytracker.data.local.entity.TransactionEntity
import com.personalmoneytracker.data.local.entity.TransactionRevisionEntity
import com.personalmoneytracker.data.local.entity.RecurringTemplateEntity
import com.personalmoneytracker.data.preferences.AppPreferences
import com.personalmoneytracker.data.preferences.UserSettings
import com.personalmoneytracker.data.preferences.GlassIntensity
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountTransfer
import com.personalmoneytracker.domain.model.SettlementBatch
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.SettlementSuggestion
import com.personalmoneytracker.domain.model.TransactionType
import com.personalmoneytracker.domain.model.RecurringFrequency
import com.personalmoneytracker.domain.model.RecurringTransactionTemplate
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.NavigationStyle
import com.personalmoneytracker.domain.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

class LedgerRepository(
    private val database: AppDatabase,
    private val preferences: AppPreferences
) {
    private val personDao = database.personDao()
    private val transactionDao = database.transactionDao()
    private val accountDao = database.accountDao()
    private val accountTransferDao = database.accountTransferDao()
    private val settlementDao = database.settlementDao()
    private val recurringTemplateDao = database.recurringTemplateDao()

    val settings: StateFlow<UserSettings> = preferences.settings

    val peopleFlow: Flow<List<Person>> = personDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val transactionsFlow: Flow<List<LedgerTransaction>> = combine(transactionDao.observeAll(), database.details().labels()) { list, metadata ->
        val labels = metadata.associateBy { it.entryId }
        list.map { row ->
            val label = labels[row.id]
            row.toDomain().copy(title = label?.title, hasReceipt = label?.attached == true)
        }
    }

    val accountsFlow: Flow<List<Account>> = accountDao.observeAll().map { rows -> rows.map { it.toDomain() } }
    val accountTransfersFlow: Flow<List<AccountTransfer>> = accountTransferDao.observeAll().map { rows ->
        rows.map { AccountTransfer(it.id, it.fromAccountId, it.toAccountId, it.amountPaise, it.dateMillis, it.description, it.voidedAt, it.createdAt) }
    }
    val settlementBatchesFlow = settlementDao.observeBatches().map { rows ->
        rows.map { SettlementBatch(it.id, it.createdAt, it.totalAmountPaise, it.transferCount, it.strategy, it.reversedAt) }
    }
    val recurringTemplatesFlow = recurringTemplateDao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun ensureSelfPersonExists(): Person {
        val existing = personDao.getSelf()
        if (existing != null) {
            return existing.toDomain()
        }
        val selfName = preferences.settings.value.selfName
        val id = personDao.insert(
            PersonEntity(
                name = selfName,
                isSelf = true,
                createdAt = System.currentTimeMillis()
            )
        )
        return personDao.getById(id)?.toDomain()
            ?: Person(id = id, name = selfName, phone = null, notes = null, isSelf = true, createdAt = System.currentTimeMillis())
    }

    suspend fun updateSelfName(newName: String) {
        val cleaned = newName.trim().ifBlank { "Me" }
        preferences.setSelfName(cleaned)
        val self = personDao.getSelf()
        if (self != null) {
            personDao.update(self.copy(name = cleaned))
        } else {
            personDao.insert(PersonEntity(name = cleaned, isSelf = true))
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        preferences.setThemeMode(themeMode)
    }

    fun updateCurrency(currency: CurrencyOption) {
        preferences.setCurrency(currency)
    }

    fun updateGlassIntensity(value: GlassIntensity) = preferences.setGlassIntensity(value)
    fun updateReducedTransparency(value: Boolean) = preferences.setReducedTransparency(value)
    fun updateHighContrast(value: Boolean) = preferences.setHighContrast(value)
    fun updateDashboardLayout(value: DashboardLayout) = preferences.setDashboardLayout(value)
    fun updateNavigationStyle(value: NavigationStyle) = preferences.setNavigationStyle(value)
    fun updateBottomNavigationRoutes(value: List<String>) = preferences.setBottomNavigationRoutes(value)
    fun updateHideBalancesOnDashboard(value: Boolean) = preferences.setHideBalancesOnDashboard(value)
    fun updateHideAmountsInRecents(value: Boolean) = preferences.setHideAmountsInRecents(value)
    fun updateShowDashboardCharts(value: Boolean) = preferences.setShowDashboardCharts(value)
    fun updateShowDashboardStatistics(value: Boolean) = preferences.setShowDashboardStatistics(value)
    fun updateShowDashboardRecent(value: Boolean) = preferences.setShowDashboardRecent(value)

    suspend fun addPerson(
        name: String,
        phone: String?,
        notes: String?,
        nickname: String? = null,
        email: String? = null,
        address: String? = null,
        relationship: String? = null,
        tags: List<String> = emptyList()
    ): Long {
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "Name cannot be empty" }
        return personDao.insert(
            PersonEntity(
                name = cleanedName,
                phone = phone?.trim()?.takeIf { it.isNotEmpty() },
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                isSelf = false,
                createdAt = System.currentTimeMillis(),
                nickname = nickname?.trim()?.takeIf { it.isNotEmpty() },
                email = email?.trim()?.takeIf { it.isNotEmpty() },
                address = address?.trim()?.takeIf { it.isNotEmpty() },
                relationship = relationship?.trim()?.takeIf { it.isNotEmpty() },
                tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")
            )
        )
    }

    suspend fun updatePerson(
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
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "Name cannot be empty" }
        val current = personDao.getById(person.id) ?: return
        personDao.update(current.copy(
            name = cleanedName,
            phone = phone?.trim()?.takeIf { it.isNotEmpty() },
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            nickname = nickname?.trim()?.takeIf { it.isNotEmpty() },
            email = email?.trim()?.takeIf { it.isNotEmpty() },
            address = address?.trim()?.takeIf { it.isNotEmpty() },
            relationship = relationship?.trim()?.takeIf { it.isNotEmpty() },
            tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("|")
        ))
        if (person.isSelf) {
            preferences.setSelfName(cleanedName)
        }
    }

    suspend fun countTransactionsForPerson(personId: Long): Int {
        return transactionDao.countForPerson(personId)
    }

    suspend fun deletePerson(person: Person) {
        setPersonArchived(person.id, true)
    }

    suspend fun setPersonArchived(personId: Long, archived: Boolean) {
        val current = personDao.getById(personId) ?: return
        if (current.isSelf) return
        personDao.update(current.copy(isArchived = archived))
    }

    suspend fun setPersonPinned(personId: Long, pinned: Boolean) {
        personDao.getById(personId)?.let { personDao.update(it.copy(isPinned = pinned)) }
    }

    suspend fun addTransaction(
        fromPersonId: Long,
        toPersonId: Long,
        amountPaise: Long,
        description: String?,
        category: String?,
        dateMillis: Long,
        transactionType: TransactionType = TransactionType.TRANSFER,
        notes: String? = null,
        paymentMethod: String? = null,
        reference: String? = null,
        accountId: Long? = null,
        tags: List<String>, dueAt: Long?, title: String?
    ): Long {
        require(fromPersonId != toPersonId || (transactionType.personal && personDao.getSelf()?.id == fromPersonId)) { "Sender and receiver must be different people" }
        require(amountPaise > 0L) { "Amount must be positive" }
        return database.withTransaction {
            val id = transactionDao.insert(TransactionEntity(
                fromPersonId = fromPersonId,
                toPersonId = toPersonId,
                amountPaise = amountPaise,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                category = category?.trim()?.takeIf { it.isNotEmpty() },
                dateMillis = dateMillis,
                createdAt = System.currentTimeMillis(),
                transactionType = transactionType.name,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                paymentMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() },
                reference = reference?.trim()?.takeIf { it.isNotEmpty() },
                tags = tags.joinToString("|"), reminderMillis = dueAt,
                accountId = accountId
            ))
            if (title != null) database.details().save(EntryDetails(id, title, null))
            id
        }
    }

    suspend fun updateTransaction(
        existing: LedgerTransaction,
        fromPersonId: Long,
        toPersonId: Long,
        amountPaise: Long,
        description: String?,
        category: String?,
        dateMillis: Long,
        transactionType: TransactionType = existing.transactionType,
        notes: String? = existing.notes,
        paymentMethod: String? = existing.paymentMethod,
        reference: String? = existing.reference,
        accountId: Long? = existing.accountId,
        tags: List<String>, dueAt: Long?, title: String?
    ) {
        require(fromPersonId != toPersonId || (transactionType.personal && personDao.getSelf()?.id == fromPersonId)) { "Sender and receiver must be different people" }
        require(amountPaise > 0L) { "Amount must be positive" }
        database.withTransaction {
            val current = transactionDao.getById(existing.id) ?: return@withTransaction
            val now = System.currentTimeMillis()
            val old = database.details().find(current.id)
            if (old?.title != title) database.details().save(EntryDetails(current.id, title, old?.receipt))
            val updated = current.copy(
                fromPersonId = fromPersonId,
                toPersonId = toPersonId,
                amountPaise = amountPaise,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                category = category?.trim()?.takeIf { it.isNotEmpty() },
                dateMillis = dateMillis,
                transactionType = transactionType.name,
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                paymentMethod = paymentMethod?.trim()?.takeIf { it.isNotEmpty() },
                reference = reference?.trim()?.takeIf { it.isNotEmpty() },
                tags = tags.joinToString("|"), reminderMillis = dueAt,
                accountId = accountId,
                updatedAt = now
            )
            transactionDao.insertRevision(TransactionRevisionEntity(
                transactionId = current.id,
                action = "EDIT",
                changedAt = now,
                beforeJson = current.toAuditJson().toString(),
                afterJson = updated.toAuditJson().toString()
            ))
            transactionDao.update(updated)
        }
    }

    suspend fun deleteTransaction(tx: LedgerTransaction) {
        database.withTransaction {
            val current = transactionDao.getById(tx.id) ?: return@withTransaction
            if (current.voidedAt != null) return@withTransaction
            val now = System.currentTimeMillis()
            transactionDao.insertRevision(TransactionRevisionEntity(
                transactionId = tx.id,
                action = "VOID",
                changedAt = now,
                beforeJson = current.toAuditJson().toString(),
                afterJson = null
            ))
            transactionDao.voidById(tx.id, now)
        }
    }

    suspend fun deleteTransactions(transactionIds: List<Long>): List<LedgerTransaction> = database.withTransaction {
        val now = System.currentTimeMillis()
        val removed = transactionIds.distinct().mapNotNull { id ->
            val current = transactionDao.getById(id) ?: return@mapNotNull null
            if (current.voidedAt != null) return@mapNotNull null
            transactionDao.insertRevision(TransactionRevisionEntity(
                transactionId = id,
                action = "VOID",
                changedAt = now,
                beforeJson = current.toAuditJson().toString(),
                afterJson = null
            ))
            transactionDao.voidById(id, now)
            current.toDomain()
        }
        removed
    }

    suspend fun bulkSetTransactionCategory(transactionIds: List<Long>, category: String?) = database.withTransaction {
        val now = System.currentTimeMillis()
        transactionIds.distinct().forEach { id ->
            val current = transactionDao.getById(id) ?: return@forEach
            if (current.voidedAt != null) return@forEach
            val updated = current.copy(category = category?.trim()?.takeIf { it.isNotEmpty() }, updatedAt = now)
            transactionDao.insertRevision(TransactionRevisionEntity(
                transactionId = id,
                action = "BULK_EDIT",
                changedAt = now,
                beforeJson = current.toAuditJson().toString(),
                afterJson = updated.toAuditJson().toString()
            ))
            transactionDao.update(updated)
        }
    }

    suspend fun restoreTransaction(tx: LedgerTransaction) {
        database.withTransaction {
            val current = transactionDao.getById(tx.id) ?: return@withTransaction
            if (current.voidedAt == null) return@withTransaction
            if (current.settlementBatchId != null) {
                require(settlementDao.getBatches().any { it.id == current.settlementBatchId && it.reversedAt == null }) {
                    "A reversed settlement cannot be restored one payment at a time"
                }
            }
            val now = System.currentTimeMillis()
            transactionDao.insertRevision(TransactionRevisionEntity(
                transactionId = tx.id,
                action = "RESTORE",
                changedAt = now,
                beforeJson = current.toAuditJson().toString(),
                afterJson = current.copy(voidedAt = null, updatedAt = now).toAuditJson().toString()
            ))
            transactionDao.restoreById(tx.id, now)
        }
    }

    /**
     * Records settlement transactions while preserving all original transactions.
     */
    suspend fun recordSettlements(suggestions: List<SettlementSuggestion>) {
        if (suggestions.isEmpty()) return
        val now = System.currentTimeMillis()
        database.withTransaction {
            val batchId = settlementDao.insertBatch(SettlementBatchEntity(
                createdAt = now,
                totalAmountPaise = suggestions.sumOf { it.amountPaise },
                transferCount = suggestions.size
            ))
            val entities = suggestions.mapIndexed { idx, s ->
                TransactionEntity(
                    fromPersonId = s.fromPerson.id,
                    toPersonId = s.toPerson.id,
                    amountPaise = s.amountPaise,
                    description = "Final settlement payment",
                    category = "Settlement",
                    dateMillis = now,
                    createdAt = now + idx,
                    transactionType = TransactionType.SETTLEMENT.name,
                    settlementBatchId = batchId
                )
            }
            transactionDao.insertAll(entities)
            settlementDao.insertEvent(SettlementAuditEventEntity(
                batchId = batchId,
                eventType = "COMPLETED",
                happenedAt = now,
                details = "Recorded ${suggestions.size} settlement transfer(s), total ${suggestions.sumOf { it.amountPaise }} minor units"
            ))
        }
    }

    suspend fun reverseSettlementBatch(batchId: Long): Boolean = database.withTransaction {
        val batch = settlementDao.getBatches().firstOrNull { it.id == batchId } ?: return@withTransaction false
        if (batch.reversedAt != null) return@withTransaction false
        val now = System.currentTimeMillis()
        val affected = transactionDao.voidSettlementBatch(batchId, now)
        if (affected == 0) return@withTransaction false
        settlementDao.updateBatch(batch.copy(reversedAt = now))
        settlementDao.insertEvent(SettlementAuditEventEntity(
            batchId = batchId,
            eventType = "REVERSED",
            happenedAt = now,
            details = "Reversed $affected settlement transaction(s)"
        ))
        true
    }

    suspend fun addAccount(name: String, type: String, openingBalancePaise: Long): Long {
        val cleaned = name.trim()
        require(cleaned.isNotEmpty()) { "Account name cannot be empty" }
        return accountDao.insert(AccountEntity(name = cleaned, type = type, openingBalancePaise = openingBalancePaise))
    }

    suspend fun addAccountTransfer(fromId: Long, toId: Long, amountPaise: Long, dateMillis: Long, description: String?) {
        require(fromId != toId) { "Choose two different accounts" }
        require(amountPaise > 0L) { "Amount must be positive" }
        require(accountDao.exists(fromId) > 0 && accountDao.exists(toId) > 0) { "Account no longer exists" }
        accountTransferDao.insert(AccountTransferEntity(
            fromAccountId = fromId,
            toAccountId = toId,
            amountPaise = amountPaise,
            dateMillis = dateMillis,
            description = description?.trim()?.takeIf { it.isNotEmpty() }
        ))
    }

    suspend fun addRecurringTemplate(
        label: String,
        fromPersonId: Long,
        toPersonId: Long,
        amountPaise: Long,
        description: String?,
        category: String?,
        frequency: RecurringFrequency,
        intervalCount: Int,
        startAt: Long,
        endAt: Long?,
        kind: TransactionType
    ): Long {
        require(label.isNotBlank()) { "Schedule name cannot be empty" }
        require(fromPersonId != toPersonId || (kind.personal && personDao.getSelf()?.id == fromPersonId)) { "Choose two different people" }
        require(amountPaise > 0L) { "Amount must be positive" }
        require(intervalCount > 0) { "Interval must be at least one" }
        require(endAt == null || endAt >= startAt) { "End date must be after the start date" }
        return recurringTemplateDao.insert(RecurringTemplateEntity(
            label = label.trim(),
            fromPersonId = fromPersonId,
            toPersonId = toPersonId,
            amountPaise = amountPaise,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            category = category?.trim()?.takeIf { it.isNotEmpty() },
            transactionType = kind.name,
            frequency = frequency.name,
            intervalCount = if (frequency == RecurringFrequency.CUSTOM) intervalCount else 1,
            startAt = startAt,
            endAt = endAt,
            nextDueAt = startAt
        ))
    }

    suspend fun recordRecurringTemplate(templateId: Long, expectedDue: Long): Boolean = database.withTransaction {
        val template = recurringTemplateDao.getById(templateId) ?: return@withTransaction false
        if (template.nextDueAt != expectedDue || !template.isActive || template.nextDueAt > System.currentTimeMillis()) return@withTransaction false
        if (template.endAt != null && template.nextDueAt > template.endAt) return@withTransaction false
        transactionDao.insert(TransactionEntity(
            fromPersonId = template.fromPersonId,
            toPersonId = template.toPersonId,
            amountPaise = template.amountPaise,
            description = template.description ?: template.label,
            category = template.category,
            dateMillis = template.nextDueAt,
            createdAt = System.currentTimeMillis(),
            transactionType = template.transactionType,
            paymentMethod = template.paymentMethod,
            accountId = template.accountId
        ))
        val zone = ZoneId.systemDefault()
        val due = Instant.ofEpochMilli(template.nextDueAt).atZone(zone)
        val next = when (RecurringFrequency.fromKey(template.frequency)) {
            RecurringFrequency.DAILY -> due.plusDays(1)
            RecurringFrequency.WEEKLY -> due.plusWeeks(1)
            RecurringFrequency.MONTHLY -> due.plusMonths(1).let { it.withDayOfMonth(minOf(it.toLocalDate().lengthOfMonth(), Instant.ofEpochMilli(template.startAt).atZone(zone).dayOfMonth)) }
            RecurringFrequency.YEARLY -> due.plusYears(1).let { it.withDayOfMonth(minOf(it.toLocalDate().lengthOfMonth(), Instant.ofEpochMilli(template.startAt).atZone(zone).dayOfMonth)) }
            RecurringFrequency.CUSTOM -> due.plusDays(template.intervalCount.toLong())
        }.toInstant().toEpochMilli()
        recurringTemplateDao.update(template.copy(
            nextDueAt = next,
            isActive = template.endAt == null || next <= template.endAt
        ))
        true
    }

    suspend fun setRecurringTemplateActive(templateId: Long, active: Boolean) {
        recurringTemplateDao.getById(templateId)?.let { recurringTemplateDao.update(it.copy(isActive = active)) }
    }

    suspend fun deleteRecurringTemplate(templateId: Long) = recurringTemplateDao.deleteById(templateId)

    suspend fun exportJson(): String = database.withTransaction {
        ensureSelfPersonExists()
        val people = personDao.getAll().map { it.toDomain() }
        val transactions = transactionDao.getAll().map { it.toDomain() }
        val accounts = accountDao.getAll().map { it.toDomain() }
        val transfers = accountTransferDao.getAll().map { AccountTransfer(it.id, it.fromAccountId, it.toAccountId, it.amountPaise, it.dateMillis, it.description, it.voidedAt, it.createdAt) }
        val batches = settlementDao.getBatches().map { SettlementBatch(it.id, it.createdAt, it.totalAmountPaise, it.transferCount, it.strategy, it.reversedAt) }
        val events = settlementDao.getEvents().map { BackupSettlementEventRecord(it.id, it.batchId, it.eventType, it.happenedAt, it.details) }
        val recurring = recurringTemplateDao.getAll().map { it.toDomain() }
        val revisions = transactionDao.getAllRevisions().map { BackupTransactionRevisionRecord(it.id, it.transactionId, it.action, it.changedAt, it.beforeJson, it.afterJson) }
        BackupManager.exportToJson(details = database.details().all(), people = people, transactions = transactions, settings = settings.value, accounts = accounts, accountTransfers = transfers, settlementBatches = batches, settlementEvents = events, recurringTemplates = recurring, transactionRevisions = revisions, plans = database.plans().all())
    }

    suspend fun exportCsv(): String {
        ensureSelfPersonExists()
        val people = personDao.getAll().map { it.toDomain() }
        val labels = database.details().titles().associateBy { it.entryId }
        val transactions = transactionDao.getAll().map { it.toDomain().copy(title = labels[it.id]?.title) }
        val accounts = accountDao.getAll().map { it.toDomain() }
        return BackupManager.exportTransactionsToCsv(people, transactions, settings.value.currency, accounts)
    }

    suspend fun previewImport(rawJson: String): Result<ImportPreview> {
        ensureSelfPersonExists()
        val parsedResult = BackupManager.parseAndValidateJson(rawJson)
        val parsed = parsedResult.getOrElse { return Result.failure(it) }
        val existingPeople = personDao.getAll().map { it.toDomain() }
        val existingTransactions = transactionDao.getAll().map { it.toDomain() }
        return Result.success(BackupManager.buildImportPreview(parsed, existingPeople, existingTransactions))
    }

    suspend fun applyImport(parsed: ParsedBackup, mode: ImportMode) {
        database.withTransaction {
            if (mode == ImportMode.REPLACE_ALL) {
                transactionDao.deleteAll()
                transactionDao.deleteAllRevisions()
                database.plans().clear()
                recurringTemplateDao.deleteAll()
                accountTransferDao.deleteAll()
                accountDao.deleteAll()
                settlementDao.deleteEvents()
                settlementDao.deleteBatches()
                personDao.deleteAll()
            }

            val personIdMap = HashMap<Long, Long>()
            val existingPeople = personDao.getAll().filterNot { it.isSelf }.associateBy { it.name.trim().lowercase() }.toMutableMap()
            var self = personDao.getSelf()
            for (bp in parsed.people) {
                val existing = if (mode == ImportMode.MERGE_SKIP_DUPLICATES && !bp.isSelf) existingPeople[bp.name.trim().lowercase()] else null
                val id = when {
                    bp.isSelf && self != null -> self!!.id
                    existing != null -> existing.id
                    else -> personDao.insert(PersonEntity(
                        name = bp.name,
                        phone = bp.phone,
                        notes = bp.notes,
                        isSelf = bp.isSelf,
                        createdAt = bp.createdAt,
                        nickname = bp.nickname,
                        email = bp.email,
                        address = bp.address,
                        tags = bp.tags.joinToString("|"),
                        relationship = bp.relationship,
                        isPinned = bp.isPinned,
                        isArchived = bp.isArchived
                    )).also { newId ->
                        val created = personDao.getById(newId)
                        if (bp.isSelf) self = created
                        if (created != null && !created.isSelf) existingPeople[created.name.trim().lowercase()] = created
                    }
                }
                personIdMap[bp.id] = id
            }
            if (self == null) {
                val selfId = personDao.insert(PersonEntity(name = parsed.settings.selfName, isSelf = true))
                self = personDao.getById(selfId)
            }

            val accountIdMap = HashMap<Long, Long>()
            val existingAccounts = accountDao.getAll().associateBy { it.name.trim().lowercase() }.toMutableMap()
            for (backupAccount in parsed.accounts) {
                val existing = if (mode == ImportMode.MERGE_SKIP_DUPLICATES) existingAccounts[backupAccount.name.trim().lowercase()] else null
                val id = existing?.id ?: accountDao.insert(AccountEntity(
                    name = backupAccount.name,
                    type = backupAccount.type,
                    openingBalancePaise = backupAccount.openingBalancePaise,
                    isArchived = backupAccount.isArchived,
                    createdAt = backupAccount.createdAt
                )).also { newId -> accountDao.getById(newId)?.let { existingAccounts[it.name.trim().lowercase()] = it } }
                accountIdMap[backupAccount.id] = id
            }

            val batchIdMap = HashMap<Long, Long>()
            val existingBatches = settlementDao.getBatches()
                .associateBy { "${it.createdAt}:${it.totalAmountPaise}:${it.transferCount}:${it.reversedAt}" }
                .toMutableMap()
            for (backupBatch in parsed.settlementBatches) {
                val key = "${backupBatch.createdAt}:${backupBatch.totalAmountPaise}:${backupBatch.transferCount}:${backupBatch.reversedAt}"
                val existing = if (mode == ImportMode.MERGE_SKIP_DUPLICATES) existingBatches[key] else null
                val id = existing?.id ?: settlementDao.insertBatch(SettlementBatchEntity(
                    createdAt = backupBatch.createdAt,
                    totalAmountPaise = backupBatch.totalAmountPaise,
                    transferCount = backupBatch.transferCount,
                    strategy = backupBatch.strategy,
                    reversedAt = backupBatch.reversedAt
                )).also { newId -> settlementDao.getBatches().firstOrNull { it.id == newId }?.let { existingBatches[key] = it } }
                batchIdMap[backupBatch.id] = id
            }

            val mappedTransactionPairs = parsed.transactions.mapNotNull { tx ->
                val from = personIdMap[tx.fromPersonId] ?: return@mapNotNull null
                val to = personIdMap[tx.toPersonId] ?: return@mapNotNull null
                require(from != to || (TransactionType.fromKey(tx.transactionType).personal && from == self?.id)) { "Import would combine two parties" }
                tx.id to TransactionEntity(
                    id = if (mode == ImportMode.REPLACE_ALL) tx.id else 0L,
                    fromPersonId = from,
                    toPersonId = to,
                    amountPaise = tx.amountPaise,
                    description = tx.description,
                    category = tx.category,
                    dateMillis = tx.dateMillis,
                    createdAt = tx.createdAt,
                    transactionType = tx.transactionType,
                    notes = tx.notes,
                    paymentMethod = tx.paymentMethod,
                    reference = tx.reference,
                    tags = tx.tags.joinToString("|"),
                    reminderMillis = tx.reminderMillis,
                    accountId = tx.accountId?.let { accountIdMap[it] },
                    voidedAt = tx.voidedAt,
                    updatedAt = tx.updatedAt,
                    settlementBatchId = tx.settlementBatchId?.let { batchIdMap[it] }
                )
            }
            val mappedTransactions = mappedTransactionPairs.map { it.second }

            database.plans().merge(parsed.plans)
            val existingRecurring = recurringTemplateDao.getAll()
                .map { "${it.label.lowercase()}:${it.fromPersonId}:${it.toPersonId}:${it.amountPaise}:${it.frequency}:${it.transactionType}:${it.startAt}" }
                .toMutableSet()
            parsed.recurringTemplates.forEach { template ->
                val fromId = personIdMap[template.fromPersonId] ?: return@forEach
                val toId = personIdMap[template.toPersonId] ?: return@forEach
                require(fromId != toId || (TransactionType.fromKey(template.transactionType).personal && fromId == self?.id)) { "Schedule parties would be merged" }
                val key = "${template.label.lowercase()}:$fromId:$toId:${template.amountPaise}:${template.frequency}:${template.transactionType}:${template.startAt}"
                if (mode == ImportMode.REPLACE_ALL || existingRecurring.add(key)) {
                    recurringTemplateDao.insert(RecurringTemplateEntity(
                        label = template.label,
                        fromPersonId = fromId,
                        toPersonId = toId,
                        amountPaise = template.amountPaise,
                        description = template.description,
                        category = template.category,
                        paymentMethod = template.paymentMethod,
                        transactionType = template.transactionType,
                        frequency = template.frequency,
                        intervalCount = template.intervalCount,
                        startAt = template.startAt,
                        endAt = template.endAt,
                        nextDueAt = template.nextDueAt,
                        reminderMillis = template.reminderMillis,
                        accountId = template.accountId?.let { accountIdMap[it] },
                        isActive = template.isActive,
                        createdAt = template.createdAt
                    ))
                }
            }

            if (mode == ImportMode.REPLACE_ALL) {
                if (mappedTransactions.isNotEmpty()) transactionDao.insertAll(mappedTransactions)
                val transactionIdMap = mappedTransactionPairs.associate { it.first to it.second.id }
                parsed.details.forEach { detail ->
                    val localId = requireNotNull(transactionIdMap[detail.entryId])
                    val prior = database.details().find(localId)
                    database.details().save(EntryDetails(localId, prior?.title ?: detail.title, prior?.receipt ?: detail.receipt))
                }
                importTransactionRevisions(
                    parsed.transactionRevisions,
                    transactionIdMap,
                    personIdMap,
                    accountIdMap,
                    batchIdMap,
                    preserveRevisionIds = true
                )
                parsed.accountTransfers.forEach { transfer ->
                    val from = accountIdMap[transfer.fromAccountId] ?: return@forEach
                    val to = accountIdMap[transfer.toAccountId] ?: return@forEach
                    accountTransferDao.insert(AccountTransferEntity(
                        fromAccountId = from, toAccountId = to, amountPaise = transfer.amountPaise,
                        dateMillis = transfer.dateMillis, description = transfer.description,
                        createdAt = transfer.createdAt, voidedAt = transfer.voidedAt
                    ))
                }
                parsed.settlementEvents.forEach { event ->
                    val batchId = batchIdMap[event.batchId] ?: return@forEach
                    settlementDao.insertEvent(SettlementAuditEventEntity(
                        batchId = batchId, eventType = event.eventType, happenedAt = event.happenedAt, details = event.details
                    ))
                }
                preferences.setSelfName(parsed.settings.selfName)
                preferences.setCurrency(parsed.settings.currency)
                preferences.setDisplay(parsed.settings.display)
                preferences.setThemeMode(parsed.settings.themeMode)
                preferences.setGlassIntensity(parsed.settings.glassIntensity)
                preferences.setReducedTransparency(parsed.settings.reducedTransparency)
                preferences.setHighContrast(parsed.settings.highContrast)
                preferences.setDashboardLayout(parsed.settings.dashboardLayout)
                preferences.setNavigationStyle(parsed.settings.navigationStyle)
                preferences.setBottomNavigationRoutes(parsed.settings.bottomNavigationRoutes)
                preferences.setHideBalancesOnDashboard(parsed.settings.hideBalancesOnDashboard)
                preferences.setHideAmountsInRecents(parsed.settings.hideAmountsInRecents)
                preferences.setShowDashboardCharts(parsed.settings.showDashboardCharts)
                preferences.setShowDashboardStatistics(parsed.settings.showDashboardStatistics)
                preferences.setShowDashboardRecent(parsed.settings.showDashboardRecent)
            } else {
                val peopleById = personDao.getAll().associateBy { it.id }
                val localTransactionIdByKey = HashMap<BackupManager.TransactionDedupKey, ArrayDeque<Long>>()
                fun transactionKey(tx: TransactionEntity): BackupManager.TransactionDedupKey? {
                    val fromPerson = peopleById[tx.fromPersonId] ?: return null
                    val toPerson = peopleById[tx.toPersonId] ?: return null
                    return BackupManager.TransactionDedupKey(
                        fromKey = if (fromPerson.isSelf) "__SELF__" else fromPerson.name.trim().lowercase(),
                        toKey = if (toPerson.isSelf) "__SELF__" else toPerson.name.trim().lowercase(),
                        amountPaise = tx.amountPaise,
                        dateMillis = tx.dateMillis, createdAt = tx.createdAt, kind = tx.transactionType,
                        description = tx.description.orEmpty().trim().lowercase()
                    )
                }
                transactionDao.getAll().forEach { tx ->
                    transactionKey(tx)?.let { key ->
                        localTransactionIdByKey.getOrPut(key) { ArrayDeque() }.addLast(tx.id)
                    }
                }
                val transactionIdMap = HashMap<Long, Long>()
                val pending = mutableListOf<Pair<Long, TransactionEntity>>()
                mappedTransactionPairs.forEach { pair ->
                    val key = requireNotNull(transactionKey(pair.second))
                    val existingId = localTransactionIdByKey[key]?.removeFirstOrNull()
                    if (existingId != null) transactionIdMap[pair.first] = existingId else pending.add(pair)
                }
                val inserted = transactionDao.insertAll(pending.map { it.second })
                pending.zip(inserted).forEach { (pair, id) -> transactionIdMap[pair.first] = id }
                parsed.details.forEach { detail ->
                    val localId = requireNotNull(transactionIdMap[detail.entryId])
                    val prior = database.details().find(localId)
                    database.details().save(EntryDetails(localId, prior?.title ?: detail.title, prior?.receipt ?: detail.receipt))
                }
                importTransactionRevisions(
                    parsed.transactionRevisions,
                    transactionIdMap,
                    personIdMap,
                    accountIdMap,
                    batchIdMap,
                    preserveRevisionIds = false
                )

                val transferKeys = accountTransferDao.getAll().map { "${it.fromAccountId}:${it.toAccountId}:${it.amountPaise}:${DateUtils.formatFileDate(it.dateMillis)}" }.toMutableSet()
                parsed.accountTransfers.forEach { transfer ->
                    val from = accountIdMap[transfer.fromAccountId] ?: return@forEach
                    val to = accountIdMap[transfer.toAccountId] ?: return@forEach
                    val key = "$from:$to:${transfer.amountPaise}:${DateUtils.formatFileDate(transfer.dateMillis)}"
                    if (transferKeys.add(key)) accountTransferDao.insert(AccountTransferEntity(
                        fromAccountId = from, toAccountId = to, amountPaise = transfer.amountPaise,
                        dateMillis = transfer.dateMillis, description = transfer.description,
                        createdAt = transfer.createdAt, voidedAt = transfer.voidedAt
                    ))
                }
                val eventKeys = settlementDao.getEvents().map { "${it.batchId}:${it.eventType}:${it.happenedAt}" }.toMutableSet()
                parsed.settlementEvents.forEach { event ->
                    val batchId = batchIdMap[event.batchId] ?: return@forEach
                    val key = "$batchId:${event.eventType}:${event.happenedAt}"
                    if (eventKeys.add(key)) settlementDao.insertEvent(SettlementAuditEventEntity(
                        batchId = batchId, eventType = event.eventType, happenedAt = event.happenedAt, details = event.details
                    ))
                }
            }
        }
    }

    private suspend fun importTransactionRevisions(
        revisions: List<BackupTransactionRevisionRecord>,
        transactionIdMap: Map<Long, Long>,
        personIdMap: Map<Long, Long>,
        accountIdMap: Map<Long, Long>,
        batchIdMap: Map<Long, Long>,
        preserveRevisionIds: Boolean
    ) {
        val existingKeys = if (preserveRevisionIds) mutableSetOf() else transactionDao.getAllRevisions()
            .map { "${it.transactionId}:${it.action}:${it.changedAt}" }
            .toMutableSet()
        for (revision in revisions) {
            val transactionId = transactionIdMap[revision.transactionId] ?: continue
            val key = "$transactionId:${revision.action}:${revision.changedAt}"
            if (!preserveRevisionIds && !existingKeys.add(key)) continue
            transactionDao.insertRevision(TransactionRevisionEntity(
                id = if (preserveRevisionIds) revision.id else 0L,
                transactionId = transactionId,
                action = revision.action,
                changedAt = revision.changedAt,
                beforeJson = remapRevisionSnapshot(revision.beforeJson, transactionId, personIdMap, accountIdMap, batchIdMap),
                afterJson = remapRevisionSnapshot(revision.afterJson, transactionId, personIdMap, accountIdMap, batchIdMap)
            ))
        }
    }

    private fun remapRevisionSnapshot(
        rawJson: String?,
        transactionId: Long,
        personIdMap: Map<Long, Long>,
        accountIdMap: Map<Long, Long>,
        batchIdMap: Map<Long, Long>
    ): String? {
        if (rawJson == null) return null
        return runCatching {
            JSONObject(rawJson).apply {
                put("id", transactionId)
                listOf("fromPersonId", "toPersonId").forEach { field ->
                    if (!isNull(field)) personIdMap[optLong(field)]?.let { put(field, it) }
                }
                if (!isNull("accountId")) accountIdMap[optLong("accountId")]?.let { put("accountId", it) }
                if (!isNull("settlementBatchId")) batchIdMap[optLong("settlementBatchId")]?.let { put("settlementBatchId", it) }
            }.toString()
        }.getOrNull() ?: rawJson
    }

    suspend fun clearAllData() {
        database.withTransaction {
            transactionDao.deleteAll()
            transactionDao.deleteAllRevisions()
            database.plans().clear()
            recurringTemplateDao.deleteAll()
            accountTransferDao.deleteAll()
            accountDao.deleteAll()
            settlementDao.deleteEvents()
            settlementDao.deleteBatches()
            personDao.deleteAllNonSelf()
        }
        ensureSelfPersonExists()
    }
}

private fun TransactionEntity.toAuditJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("fromPersonId", fromPersonId)
    put("toPersonId", toPersonId)
    put("amountPaise", amountPaise)
    put("description", description)
    put("category", category)
    put("dateMillis", dateMillis)
    put("transactionType", transactionType)
    put("notes", notes)
    put("paymentMethod", paymentMethod)
    put("reference", reference)
    put("tags", tags)
    put("reminderMillis", reminderMillis)
    put("accountId", accountId)
    put("voidedAt", voidedAt)
    put("updatedAt", updatedAt)
    put("settlementBatchId", settlementBatchId)
}

internal fun RecurringTemplateEntity.toDomain() = RecurringTransactionTemplate(
    id = id,
    label = label,
    fromPersonId = fromPersonId,
    toPersonId = toPersonId,
    amountPaise = amountPaise,
    description = description,
    category = category,
    paymentMethod = paymentMethod,
    transactionType = TransactionType.fromKey(transactionType),
    frequency = RecurringFrequency.fromKey(frequency),
    intervalCount = intervalCount,
    startAt = startAt,
    endAt = endAt,
    nextDueAt = nextDueAt,
    reminderMillis = reminderMillis,
    accountId = accountId,
    isActive = isActive,
    createdAt = createdAt
)
