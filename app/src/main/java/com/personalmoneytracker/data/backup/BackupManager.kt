package com.personalmoneytracker.data.backup

import com.personalmoneytracker.data.local.EntryDetails
import com.personalmoneytracker.data.local.Plan
import com.personalmoneytracker.data.preferences.UserSettings
import com.personalmoneytracker.data.preferences.GlassIntensity
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountTransfer
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.NavigationStyle
import com.personalmoneytracker.domain.model.SettlementBatch
import com.personalmoneytracker.domain.model.RecurringTransactionTemplate
import com.personalmoneytracker.domain.model.RecurringFrequency
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import org.json.JSONArray
import org.json.JSONObject

data class BackupPersonRecord(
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

data class BackupTransactionRecord(
    val id: Long,
    val fromPersonId: Long,
    val toPersonId: Long,
    val amountPaise: Long,
    val description: String?,
    val category: String?,
    val dateMillis: Long,
    val createdAt: Long,
    val transactionType: String = "TRANSFER",
    val notes: String? = null,
    val paymentMethod: String? = null,
    val reference: String? = null,
    val tags: List<String> = emptyList(),
    val reminderMillis: Long? = null,
    val accountId: Long? = null,
    val voidedAt: Long? = null,
    val updatedAt: Long? = null,
    val settlementBatchId: Long? = null
)

data class BackupAccountRecord(
    val id: Long,
    val name: String,
    val type: String,
    val openingBalancePaise: Long,
    val isArchived: Boolean,
    val createdAt: Long
)

data class BackupAccountTransferRecord(
    val id: Long,
    val fromAccountId: Long,
    val toAccountId: Long,
    val amountPaise: Long,
    val dateMillis: Long,
    val description: String?,
    val createdAt: Long,
    val voidedAt: Long?
)

data class BackupSettlementBatchRecord(
    val id: Long,
    val createdAt: Long,
    val totalAmountPaise: Long,
    val transferCount: Int,
    val strategy: String,
    val reversedAt: Long?
)

data class BackupSettlementEventRecord(
    val id: Long,
    val batchId: Long,
    val eventType: String,
    val happenedAt: Long,
    val details: String
)

data class BackupRecurringTemplateRecord(
    val id: Long,
    val label: String,
    val fromPersonId: Long,
    val toPersonId: Long,
    val amountPaise: Long,
    val description: String?,
    val category: String?,
    val paymentMethod: String?,
    val frequency: String,
    val intervalCount: Int,
    val startAt: Long,
    val endAt: Long?,
    val nextDueAt: Long,
    val reminderMillis: Long?,
    val accountId: Long?,
    val isActive: Boolean,
    val createdAt: Long,
    val transactionType: String = "TRANSFER"
)

data class BackupTransactionRevisionRecord(
    val id: Long,
    val transactionId: Long,
    val action: String,
    val changedAt: Long,
    val beforeJson: String?,
    val afterJson: String?
)

data class ParsedBackup(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val settings: UserSettings,
    val people: List<BackupPersonRecord>,
    val transactions: List<BackupTransactionRecord>,
    val accounts: List<BackupAccountRecord> = emptyList(),
    val accountTransfers: List<BackupAccountTransferRecord> = emptyList(),
    val settlementBatches: List<BackupSettlementBatchRecord> = emptyList(),
    val settlementEvents: List<BackupSettlementEventRecord> = emptyList(),
    val recurringTemplates: List<BackupRecurringTemplateRecord> = emptyList(),
    val details: List<EntryDetails> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val transactionRevisions: List<BackupTransactionRevisionRecord> = emptyList()
)

data class ImportPreview(
    val parsedBackup: ParsedBackup,
    val newPeopleCount: Int,
    val existingPeopleCount: Int,
    val newTransactionsCount: Int,
    val duplicateTransactionsCount: Int
)

enum class ImportMode {
    MERGE_SKIP_DUPLICATES,
    REPLACE_ALL
}

object BackupManager {
    private const val CURRENT_SCHEMA_VERSION = 4

    fun exportToJson(
        people: List<Person>,
        transactions: List<LedgerTransaction>,
        settings: UserSettings,
        exportedAtMillis: Long = System.currentTimeMillis(),
        accounts: List<Account> = emptyList(),
        accountTransfers: List<AccountTransfer> = emptyList(),
        settlementBatches: List<SettlementBatch> = emptyList(),
        settlementEvents: List<BackupSettlementEventRecord> = emptyList(),
        recurringTemplates: List<RecurringTransactionTemplate> = emptyList(),
        details: List<EntryDetails> = emptyList(),
        plans: List<Plan> = emptyList(),
        transactionRevisions: List<BackupTransactionRevisionRecord> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("app", "PersonalMoneyTracker")
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("details", JSONArray().apply {
            details.forEach { d -> put(JSONObject().put("entryId", d.entryId)
                .put("title", d.title ?: JSONObject.NULL).put("receipt", d.receipt ?: JSONObject.NULL)) }
        })
        root.put("plans", JSONArray().apply {
            plans.forEach { p -> put(JSONObject().put("id", p.id).put("name", p.name)
                .put("goal", p.goal).put("category", p.category).put("target", p.target)
                .put("saved", p.saved).put("startDay", p.startDay).put("endDay", p.endDay)) }
        })
        root.put("exportedAt", exportedAtMillis)
        root.put("exportedDate", DateUtils.formatFileDate(exportedAtMillis))

        val settingsJson = JSONObject().apply {
            put("display", settings.display.encode())
            put("selfName", settings.selfName)
            put("currencyCode", settings.currency.code)
            put("themeMode", settings.themeMode.name)
            put("glassIntensity", settings.glassIntensity.name)
            put("reducedTransparency", settings.reducedTransparency)
            put("highContrast", settings.highContrast)
            put("dashboardLayout", settings.dashboardLayout.name)
            put("navigationStyle", settings.navigationStyle.name)
            put("bottomNavigationRoutes", JSONArray(settings.bottomNavigationRoutes))
            put("hideBalancesOnDashboard", settings.hideBalancesOnDashboard)
            put("hideAmountsInRecents", settings.hideAmountsInRecents)
            put("showDashboardCharts", settings.showDashboardCharts)
            put("showDashboardStatistics", settings.showDashboardStatistics)
            put("showDashboardRecent", settings.showDashboardRecent)
        }
        root.put("settings", settingsJson)

        val peopleArray = JSONArray()
        for (p in people) {
            peopleArray.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("phone", p.phone ?: JSONObject.NULL)
                    put("notes", p.notes ?: JSONObject.NULL)
                    put("isSelf", p.isSelf)
                    put("createdAt", p.createdAt)
                    put("nickname", p.nickname ?: JSONObject.NULL)
                    put("email", p.email ?: JSONObject.NULL)
                    put("address", p.address ?: JSONObject.NULL)
                    put("relationship", p.relationship ?: JSONObject.NULL)
                    put("tags", JSONArray(p.tags))
                    put("isPinned", p.isPinned)
                    put("isArchived", p.isArchived)
                }
            )
        }
        root.put("people", peopleArray)

        val txArray = JSONArray()
        for (tx in transactions) {
            txArray.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("fromPersonId", tx.fromPersonId)
                    put("toPersonId", tx.toPersonId)
                    put("amountPaise", tx.amountPaise)
                    put("amountFormatted", MoneyUtils.paiseToPlainString(tx.amountPaise))
                    put("description", tx.description ?: JSONObject.NULL)
                    put("category", tx.category ?: JSONObject.NULL)
                    put("dateMillis", tx.dateMillis)
                    put("dateIso", DateUtils.formatFileDate(tx.dateMillis))
                    put("createdAt", tx.createdAt)
                    put("transactionType", tx.transactionType.name)
                    put("notes", tx.notes ?: JSONObject.NULL)
                    put("paymentMethod", tx.paymentMethod ?: JSONObject.NULL)
                    put("reference", tx.reference ?: JSONObject.NULL)
                    put("tags", JSONArray(tx.tags))
                    put("reminderMillis", tx.reminderMillis ?: JSONObject.NULL)
                    put("accountId", tx.accountId ?: JSONObject.NULL)
                    put("voidedAt", tx.voidedAt ?: JSONObject.NULL)
                    put("updatedAt", tx.updatedAt ?: JSONObject.NULL)
                    put("settlementBatchId", tx.settlementBatchId ?: JSONObject.NULL)
                }
            )
        }
        root.put("transactions", txArray)

        root.put("accounts", JSONArray().apply {
            accounts.forEach { account -> put(JSONObject().apply {
                put("id", account.id); put("name", account.name); put("type", account.type)
                put("openingBalancePaise", account.openingBalancePaise); put("isArchived", account.isArchived); put("createdAt", account.createdAt)
            }) }
        })
        root.put("accountTransfers", JSONArray().apply {
            accountTransfers.forEach { transfer -> put(JSONObject().apply {
                put("id", transfer.id); put("fromAccountId", transfer.fromAccountId); put("toAccountId", transfer.toAccountId)
                put("amountPaise", transfer.amountPaise); put("dateMillis", transfer.dateMillis)
                put("description", transfer.description ?: JSONObject.NULL); put("createdAt", transfer.createdAt)
                put("voidedAt", transfer.voidedAt ?: JSONObject.NULL)
            }) }
        })
        root.put("settlementBatches", JSONArray().apply {
            settlementBatches.forEach { batch -> put(JSONObject().apply {
                put("id", batch.id); put("createdAt", batch.createdAt); put("totalAmountPaise", batch.totalAmountPaise)
                put("transferCount", batch.transferCount); put("strategy", batch.strategy); put("reversedAt", batch.reversedAt ?: JSONObject.NULL)
            }) }
        })
        root.put("settlementEvents", JSONArray().apply {
            settlementEvents.forEach { event -> put(JSONObject().apply {
                put("id", event.id); put("batchId", event.batchId); put("eventType", event.eventType)
                put("happenedAt", event.happenedAt); put("details", event.details)
            }) }
        })
        root.put("recurringTemplates", JSONArray().apply {
            recurringTemplates.forEach { template -> put(JSONObject().apply {
                put("id", template.id); put("label", template.label)
                put("fromPersonId", template.fromPersonId); put("toPersonId", template.toPersonId)
                put("amountPaise", template.amountPaise); put("description", template.description ?: JSONObject.NULL)
                put("category", template.category ?: JSONObject.NULL); put("paymentMethod", template.paymentMethod ?: JSONObject.NULL)
                put("transactionType", template.transactionType.name)
                put("frequency", template.frequency.name); put("intervalCount", template.intervalCount)
                put("startAt", template.startAt); put("endAt", template.endAt ?: JSONObject.NULL)
                put("nextDueAt", template.nextDueAt); put("reminderMillis", template.reminderMillis ?: JSONObject.NULL)
                put("accountId", template.accountId ?: JSONObject.NULL); put("isActive", template.isActive); put("createdAt", template.createdAt)
            }) }
        })
        root.put("transactionRevisions", JSONArray().apply {
            transactionRevisions.forEach { revision -> put(JSONObject().apply {
                put("id", revision.id); put("transactionId", revision.transactionId); put("action", revision.action)
                put("changedAt", revision.changedAt); put("beforeJson", revision.beforeJson ?: JSONObject.NULL)
                put("afterJson", revision.afterJson ?: JSONObject.NULL)
            }) }
        })

        return root.toString(2)
    }

    fun exportTransactionsToCsv(
        people: List<Person>,
        transactions: List<LedgerTransaction>,
        currency: CurrencyOption,
        accounts: List<Account> = emptyList()
    ): String {
        val personMap = people.associateBy { it.id }
        val accountMap = accounts.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("Date,Time,Type,From,To,Amount,Currency,Account,Category,Title,Description,Notes,Payment Method,Reference,Status")

        val sorted = transactions.sortedWith(
            compareByDescending<LedgerTransaction> { it.dateMillis }.thenByDescending { it.createdAt }
        )

        for (tx in sorted) {
            val fromName = if (tx.standalone && tx.receivedBy(tx.toPersonId)) tx.externalLabel else personMap[tx.fromPersonId]?.name ?: "Unknown"
            val toName = if (tx.standalone && tx.paidBy(tx.fromPersonId)) tx.externalLabel else personMap[tx.toPersonId]?.name ?: "Unknown"
            val dateStr = DateUtils.formatFileDate(tx.dateMillis)
            val amountStr = MoneyUtils.paiseToPlainString(tx.amountPaise)
            val categoryStr = tx.category.orEmpty()
            val descStr = tx.description.orEmpty()

            sb.append(csvEscape(dateStr)).append(',')
            sb.append(csvEscape(DateUtils.formatTime(tx.dateMillis))).append(',')
            sb.append(csvEscape(tx.transactionType.label)).append(',')
            sb.append(csvEscape(fromName)).append(',')
            sb.append(csvEscape(toName)).append(',')
            sb.append(csvEscape(amountStr)).append(',')
            sb.append(csvEscape(currency.code)).append(',')
            sb.append(csvEscape(tx.accountId?.let { accountMap[it]?.name }.orEmpty())).append(',')
            sb.append(csvEscape(categoryStr)).append(',')
            sb.append(csvEscape(tx.title.orEmpty())).append(',')
            sb.append(csvEscape(descStr)).append(',')
            sb.append(csvEscape(tx.notes.orEmpty())).append(',')
            sb.append(csvEscape(tx.paymentMethod.orEmpty())).append(',')
            sb.append(csvEscape(tx.reference.orEmpty())).append(',')
            sb.appendLine(if (tx.voidedAt == null) "Active" else "Voided")
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        if (!needsQuotes) return value
        return "\"${value.replace("\"", "\"\"")}\""
    }

    fun parseAndValidateJson(rawJson: String): Result<ParsedBackup> {
        return try {
            val root = JSONObject(rawJson)
            val schemaVersion = root.optInt("schemaVersion", -1)
            if (schemaVersion <= 0 || schemaVersion > CURRENT_SCHEMA_VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported backup schema version $schemaVersion."))
            }
            if (!root.has("people") || !root.has("transactions")) {
                return Result.failure(IllegalArgumentException("Invalid backup file: missing people or transactions."))
            }

            val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

            val settingsObj = root.optJSONObject("settings")
            val routeArray = settingsObj?.optJSONArray("bottomNavigationRoutes")
            val settings = UserSettings(
                display = com.personalmoneytracker.data.preferences.DisplayOptions.decode(settingsObj?.optNullableString("display")),
                selfName = settingsObj?.optString("selfName")?.takeIf { it.isNotBlank() } ?: "Me",
                currency = CurrencyOption.fromCode(settingsObj?.optString("currencyCode")),
                themeMode = ThemeMode.fromName(settingsObj?.optString("themeMode")),
                glassIntensity = GlassIntensity.entries.firstOrNull { it.name == settingsObj?.optString("glassIntensity") } ?: GlassIntensity.BALANCED,
                reducedTransparency = settingsObj?.optBoolean("reducedTransparency", false) ?: false,
                highContrast = settingsObj?.optBoolean("highContrast", false) ?: false,
                dashboardLayout = DashboardLayout.fromName(settingsObj?.optString("dashboardLayout")),
                navigationStyle = NavigationStyle.fromName(settingsObj?.optString("navigationStyle")),
                bottomNavigationRoutes = routeArray?.asStringList()?.filter { it in com.personalmoneytracker.data.preferences.configurableNavigationRoutes }
                    ?.distinct()?.take(5)?.takeIf { it.isNotEmpty() }
                    ?: com.personalmoneytracker.data.preferences.defaultNavigationRoutes,
                hideBalancesOnDashboard = settingsObj?.optBoolean("hideBalancesOnDashboard", false) ?: false,
                hideAmountsInRecents = settingsObj?.optBoolean("hideAmountsInRecents", false) ?: false,
                showDashboardCharts = settingsObj?.optBoolean("showDashboardCharts", true) ?: true,
                showDashboardStatistics = settingsObj?.optBoolean("showDashboardStatistics", true) ?: true,
                showDashboardRecent = settingsObj?.optBoolean("showDashboardRecent", true) ?: true
            )

            val peopleArray = root.getJSONArray("people")
            val people = mutableListOf<BackupPersonRecord>()
            val seenIds = HashSet<Long>()
            for (i in 0 until peopleArray.length()) {
                val obj = peopleArray.getJSONObject(i)
                val id = obj.optLong("id", -1L)
                val name = obj.optString("name", "").trim()
                if (id <= 0L || name.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Invalid person entry at index $i."))
                }
                if (!seenIds.add(id)) {
                    return Result.failure(IllegalArgumentException("Duplicate person ID $id in backup."))
                }
                people.add(
                    BackupPersonRecord(
                        id = id,
                        name = name,
                        phone = obj.optNullableString("phone"),
                        notes = obj.optNullableString("notes"),
                        isSelf = obj.optBoolean("isSelf", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        nickname = obj.optNullableString("nickname"),
                        email = obj.optNullableString("email"),
                        address = obj.optNullableString("address"),
                        relationship = obj.optNullableString("relationship"),
                        tags = obj.optJSONArray("tags")?.asStringList().orEmpty(),
                        isPinned = obj.optBoolean("isPinned", false),
                        isArchived = obj.optBoolean("isArchived", false)
                    )
                )
            }

            val accounts = mutableListOf<BackupAccountRecord>()
            val accountIds = HashSet<Long>()
            val accountsArray = root.optJSONArray("accounts") ?: JSONArray()
            for (i in 0 until accountsArray.length()) {
                val obj = accountsArray.getJSONObject(i)
                val id = obj.optLong("id", -1L)
                val name = obj.optString("name", "").trim()
                if (id <= 0L || name.isEmpty() || !accountIds.add(id)) {
                    return Result.failure(IllegalArgumentException("Invalid or duplicate account at index $i."))
                }
                accounts.add(BackupAccountRecord(id, name, obj.optString("type", "Other"), obj.optLong("openingBalancePaise", 0L), obj.optBoolean("isArchived", false), obj.optLong("createdAt", System.currentTimeMillis())))
            }

            val batches = mutableListOf<BackupSettlementBatchRecord>()
            val batchIds = HashSet<Long>()
            val batchesArray = root.optJSONArray("settlementBatches") ?: JSONArray()
            for (i in 0 until batchesArray.length()) {
                val obj = batchesArray.getJSONObject(i)
                val id = obj.optLong("id", -1L)
                if (id <= 0L || !batchIds.add(id)) return Result.failure(IllegalArgumentException("Invalid or duplicate settlement batch at index $i."))
                batches.add(BackupSettlementBatchRecord(id, obj.optLong("createdAt", 0L), obj.optLong("totalAmountPaise", 0L), obj.optInt("transferCount", 0), obj.optString("strategy", "MINIMUM_TRANSFERS"), obj.optNullableLong("reversedAt")))
            }

            val txArray = root.getJSONArray("transactions")
            val transactions = mutableListOf<BackupTransactionRecord>()
            val seenTransactionIds = HashSet<Long>()
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                val id = obj.optLong("id", (i + 1).toLong())
                val fromId = obj.optLong("fromPersonId", -1L)
                val toId = obj.optLong("toPersonId", -1L)
                val amountPaise = obj.optLong("amountPaise", -1L)
                val dateMillis = obj.optLong("dateMillis", -1L)
                val accountId = obj.optNullableLong("accountId")
                val batchId = obj.optNullableLong("settlementBatchId")

                if (id <= 0L || !seenTransactionIds.add(id)) {
                    return Result.failure(IllegalArgumentException("Invalid or duplicate transaction ID at index $i."))
                }
                if (fromId !in seenIds || toId !in seenIds) {
                    return Result.failure(IllegalArgumentException("Transaction at index $i references an unknown person."))
                }
                if (fromId == toId && !(com.personalmoneytracker.domain.model.TransactionType.fromKey(obj.optString("transactionType")).personal &&
                    people.singleOrNull { it.isSelf }?.id == fromId)) {
                    return Result.failure(IllegalArgumentException("Transaction at index $i has same sender and receiver."))
                }
                if (amountPaise <= 0L) {
                    return Result.failure(IllegalArgumentException("Transaction at index $i has invalid amount."))
                }
                if (dateMillis <= 0L) {
                    return Result.failure(IllegalArgumentException("Transaction at index $i has invalid date."))
                }
                if (accountId != null && accountId !in accountIds) {
                    return Result.failure(IllegalArgumentException("Transaction at index $i references an unknown account."))
                }
                if (batchId != null && batchId !in batchIds) {
                    return Result.failure(IllegalArgumentException("Transaction at index $i references an unknown settlement batch."))
                }

                transactions.add(
                    BackupTransactionRecord(
                        id = id,
                        fromPersonId = fromId,
                        toPersonId = toId,
                        amountPaise = amountPaise,
                        description = obj.optNullableString("description"),
                        category = obj.optNullableString("category"),
                        dateMillis = dateMillis,
                        createdAt = obj.optLong("createdAt", dateMillis),
                        transactionType = obj.optString("transactionType", "TRANSFER"),
                        notes = obj.optNullableString("notes"),
                        paymentMethod = obj.optNullableString("paymentMethod"),
                        reference = obj.optNullableString("reference"),
                        tags = obj.optJSONArray("tags")?.asStringList().orEmpty(),
                        reminderMillis = obj.optNullableLong("reminderMillis"),
                        accountId = accountId,
                        voidedAt = obj.optNullableLong("voidedAt"),
                        updatedAt = obj.optNullableLong("updatedAt"),
                        settlementBatchId = batchId
                    )
                )
            }

            val accountTransfers = mutableListOf<BackupAccountTransferRecord>()
            val transferIds = HashSet<Long>()
            val accountTransfersArray = root.optJSONArray("accountTransfers") ?: JSONArray()
            for (i in 0 until accountTransfersArray.length()) {
                val obj = accountTransfersArray.getJSONObject(i)
                val id = obj.optLong("id", (i + 1).toLong())
                val fromId = obj.optLong("fromAccountId", -1L)
                val toId = obj.optLong("toAccountId", -1L)
                val amount = obj.optLong("amountPaise", -1L)
                val date = obj.optLong("dateMillis", -1L)
                if (id <= 0L || !transferIds.add(id) || fromId !in accountIds || toId !in accountIds || fromId == toId || amount <= 0L || date <= 0L) {
                    return Result.failure(IllegalArgumentException("Invalid account transfer at index $i."))
                }
                accountTransfers.add(BackupAccountTransferRecord(id, fromId, toId, amount, date, obj.optNullableString("description"), obj.optLong("createdAt", date), obj.optNullableLong("voidedAt")))
            }

            val settlementEvents = mutableListOf<BackupSettlementEventRecord>()
            val eventIds = HashSet<Long>()
            val eventsArray = root.optJSONArray("settlementEvents") ?: JSONArray()
            for (i in 0 until eventsArray.length()) {
                val obj = eventsArray.getJSONObject(i)
                val id = obj.optLong("id", (i + 1).toLong())
                val batchId = obj.optLong("batchId", -1L)
                val type = obj.optString("eventType", "").trim()
                if (id <= 0L || !eventIds.add(id) || batchId !in batchIds || type.isEmpty()) {
                    return Result.failure(IllegalArgumentException("Invalid settlement audit event at index $i."))
                }
                settlementEvents.add(BackupSettlementEventRecord(id, batchId, type, obj.optLong("happenedAt", 0L), obj.optString("details", "")))
            }

            val planArray = if (schemaVersion >= 3) root.getJSONArray("plans") else JSONArray()
            val plans = List(planArray.length()) { i ->
                val p = planArray.getJSONObject(i)
                Plan(p.getString("id"), p.getString("name"), p.getBoolean("goal"), p.getString("category"),
                    p.get("target").toString().toLong(), p.get("saved").toString().toLong(),
                    p.getLong("startDay"), p.getLong("endDay"))
            }
            require(plans.distinctBy { it.id }.size == plans.size)
            val recurringTemplates = mutableListOf<BackupRecurringTemplateRecord>()
            val recurringIds = HashSet<Long>()
            val recurringArray = root.optJSONArray("recurringTemplates") ?: JSONArray()
            for (i in 0 until recurringArray.length()) {
                val obj = recurringArray.getJSONObject(i)
                val id = obj.optLong("id", -1L)
                val label = obj.optString("label", "").trim()
                val fromId = obj.optLong("fromPersonId", -1L)
                val toId = obj.optLong("toPersonId", -1L)
                val amount = obj.optLong("amountPaise", -1L)
                val scheduleType = obj.optString("transactionType", "TRANSFER")
                require(com.personalmoneytracker.domain.model.TransactionType.entries.any { it.name == scheduleType })
                val frequency = obj.optString("frequency", "MONTHLY")
                val startAt = obj.optLong("startAt", -1L)
                val endAt = obj.optNullableLong("endAt")
                val nextDue = obj.optLong("nextDueAt", startAt)
                val accountId = obj.optNullableLong("accountId")
                val intervalCount = obj.optInt("intervalCount", 1)
                if (id <= 0L || !recurringIds.add(id) || label.isEmpty() || fromId !in seenIds || toId !in seenIds || (fromId == toId && !(com.personalmoneytracker.domain.model.TransactionType.fromKey(scheduleType).personal && people.singleOrNull { it.isSelf }?.id == fromId)) || amount <= 0L ||
                    RecurringFrequency.entries.none { it.name == frequency } || intervalCount <= 0 || startAt <= 0L || nextDue <= 0L || (endAt != null && endAt < startAt) ||
                    (accountId != null && accountId !in accountIds)) {
                    return Result.failure(IllegalArgumentException("Invalid recurring schedule at index $i."))
                }
                recurringTemplates.add(BackupRecurringTemplateRecord(
                    id = id, label = label, fromPersonId = fromId, toPersonId = toId, amountPaise = amount,
                    description = obj.optNullableString("description"), category = obj.optNullableString("category"),
                    paymentMethod = obj.optNullableString("paymentMethod"), frequency = frequency, transactionType = scheduleType, intervalCount = intervalCount,
                    startAt = startAt, endAt = endAt, nextDueAt = nextDue,
                    reminderMillis = obj.optNullableLong("reminderMillis"), accountId = accountId,
                    isActive = obj.optBoolean("isActive", true), createdAt = obj.optLong("createdAt", startAt)
                ))
            }

            val revisions = mutableListOf<BackupTransactionRevisionRecord>()
            val revisionIds = HashSet<Long>()
            val revisionsArray = root.optJSONArray("transactionRevisions") ?: JSONArray()
            for (i in 0 until revisionsArray.length()) {
                val obj = revisionsArray.getJSONObject(i)
                val id = obj.optLong("id", (i + 1).toLong())
                val transactionId = obj.optLong("transactionId", -1L)
                val action = obj.optString("action", "").trim()
                val changedAt = obj.optLong("changedAt", -1L)
                if (id <= 0L || !revisionIds.add(id) || transactionId !in seenTransactionIds || action.isEmpty() || changedAt <= 0L) {
                    return Result.failure(IllegalArgumentException("Invalid transaction revision at index $i."))
                }
                revisions.add(BackupTransactionRevisionRecord(
                    id = id,
                    transactionId = transactionId,
                    action = action,
                    changedAt = changedAt,
                    beforeJson = obj.optNullableString("beforeJson"),
                    afterJson = obj.optNullableString("afterJson")
                ))
            }

            val detailRows = if (schemaVersion >= 4) root.getJSONArray("details") else JSONArray()
            val ids = transactions.map { it.id }.toSet()
            val seenDetails = hashSetOf<Long>()
            val details = List(detailRows.length()) { i ->
                val item = detailRows.getJSONObject(i)
                val id = item.getLong("entryId")
                require(id in ids && seenDetails.add(id)) { "Invalid receipt link" }
                val receipt = item.optNullableString("receipt")
                if (receipt != null) {
                    require(receipt.length <= 700000)
                    val bytes = java.util.Base64.getDecoder().decode(receipt)
                    require(bytes.size >= 4 && bytes[0] == (-1).toByte() && bytes[1] == (-40).toByte() &&
                        bytes[bytes.lastIndex-1] == (-1).toByte() && bytes.last() == (-39).toByte()) { "Invalid JPEG receipt" }
                }
                EntryDetails(id, item.optNullableString("title"), receipt)
            }
            Result.success(
                ParsedBackup(
                    details = details,
                    schemaVersion = schemaVersion,
                    exportedAtMillis = exportedAt,
                    settings = settings,
                    people = people,
                    transactions = transactions,
                    accounts = accounts,
                    accountTransfers = accountTransfers,
                    settlementBatches = batches,
                    settlementEvents = settlementEvents,
                    plans = plans,
                    recurringTemplates = recurringTemplates,
                    transactionRevisions = revisions
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Could not parse backup JSON: ${e.message}"))
        }
    }

    fun buildImportPreview(
        parsedBackup: ParsedBackup,
        existingPeople: List<Person>,
        existingTransactions: List<LedgerTransaction>
    ): ImportPreview {
        val existingNonSelfNames = existingPeople
            .filter { !it.isSelf }
            .map { it.name.trim().lowercase() }
            .toSet()

        val incomingNonSelf = parsedBackup.people.filter { !it.isSelf }
        val newPeople = incomingNonSelf.count { it.name.trim().lowercase() !in existingNonSelfNames }
        val existingMatches = incomingNonSelf.size - newPeople

        val existingPersonById = existingPeople.associateBy { it.id }
        val backupPersonById = parsedBackup.people.associateBy { it.id }

        val existingTxKeys = existingTransactions.map { tx ->
            val fromKey = existingPersonById[tx.fromPersonId]?.let {
                if (it.isSelf) "__SELF__" else it.name.trim().lowercase()
            } ?: ""
            val toKey = existingPersonById[tx.toPersonId]?.let {
                if (it.isSelf) "__SELF__" else it.name.trim().lowercase()
            } ?: ""
            TransactionDedupKey(
                fromKey = fromKey,
                toKey = toKey,
                amountPaise = tx.amountPaise,
                dateMillis = tx.dateMillis, createdAt = tx.createdAt, kind = tx.transactionType.name,
                description = tx.description.orEmpty().trim().lowercase()
            )
        }.groupingBy { it }.eachCount().toMutableMap()

        var duplicateCount = 0
        for (tx in parsedBackup.transactions) {
            val fromKey = backupPersonById[tx.fromPersonId]?.let {
                if (it.isSelf) "__SELF__" else it.name.trim().lowercase()
            } ?: ""
            val toKey = backupPersonById[tx.toPersonId]?.let {
                if (it.isSelf) "__SELF__" else it.name.trim().lowercase()
            } ?: ""
            val key = TransactionDedupKey(
                fromKey = fromKey,
                toKey = toKey,
                amountPaise = tx.amountPaise,
                dateMillis = tx.dateMillis, createdAt = tx.createdAt, kind = tx.transactionType,
                description = tx.description.orEmpty().trim().lowercase()
            )
            if (existingTxKeys.getOrDefault(key, 0) > 0) {
                existingTxKeys[key] = existingTxKeys.getValue(key) - 1
                duplicateCount++
            }
        }

        return ImportPreview(
            parsedBackup = parsedBackup,
            newPeopleCount = newPeople,
            existingPeopleCount = existingMatches,
            newTransactionsCount = parsedBackup.transactions.size - duplicateCount,
            duplicateTransactionsCount = duplicateCount
        )
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key).takeIf { it > 0L }
    }

    private fun JSONArray.asStringList(): List<String> = buildList {
        for (i in 0 until length()) {
            val item = optString(i, "").trim()
            if (item.isNotEmpty()) add(item)
        }
    }

    data class TransactionDedupKey(
        val fromKey: String,
        val toKey: String,
        val amountPaise: Long,
        val dateMillis: Long,
        val createdAt: Long,
        val kind: String,
        val description: String
    )
}
