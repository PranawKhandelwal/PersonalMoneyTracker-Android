package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.SortOrder
import com.personalmoneytracker.domain.model.TransactionCategories
import com.personalmoneytracker.domain.model.TransactionDirectionFilter
import com.personalmoneytracker.domain.model.TransactionFilter
import com.personalmoneytracker.domain.model.TransactionType
import com.personalmoneytracker.domain.model.TransactionWithNames
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.PersonSelectorDropdown
import com.personalmoneytracker.ui.components.ScreenHeader
import com.personalmoneytracker.ui.components.SearchPillField
import com.personalmoneytracker.ui.components.TransactionDetailSheet
import com.personalmoneytracker.ui.components.TransactionRowCard
import com.personalmoneytracker.ui.theme.LocalFinanceColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    results: com.personalmoneytracker.domain.util.SearchResults,
    allRows: List<LedgerTransaction>,
    onRecover: (LedgerTransaction) -> Unit,
    history: suspend (Long) -> List<com.personalmoneytracker.data.local.entity.TransactionRevisionEntity>,
    allPeople: List<Person>,
    accounts: List<Account>,
    filter: TransactionFilter,
    currency: CurrencyOption,
    onUpdateFilter: ((TransactionFilter) -> TransactionFilter) -> Unit,
    onClearFilters: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onEditTransaction: (LedgerTransaction) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    onDuplicateTransaction: (LedgerTransaction) -> Unit,
    onBulkDelete: (List<Long>) -> Unit,
    onBulkSetCategory: (List<Long>, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("ledger_search", 0)
    var recent by remember { mutableStateOf(prefs.getString("queries", "").orEmpty().lines().filter { it.isNotBlank() }) }
    fun setRecent(values: List<String>) {
        recent = values.distinct().take(5)
        prefs.edit().putString("queries", recent.joinToString("\n")).apply()
    }
    var deletedOpen by remember { mutableStateOf(false) }
    if (deletedOpen) {
        val removed = remember(allRows) { allRows.filter { it.voidedAt != null }.sortedByDescending { it.voidedAt } }
        val names = remember(allPeople) { allPeople.associate { it.id to it.name } }
        AlertDialog(onDismissRequest = { deletedOpen = false },
            title = { Text("Deleted entries") },
            text = {
                if (removed.isEmpty()) Text("No deleted entries.")
                else LazyColumn {
                    items(removed.size, key = { removed[it].id }) { i ->
                        val row = removed[i]
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text(names[row.fromPersonId].orEmpty() + " → " + names[row.toPersonId].orEmpty())
                            Text(MoneyUtils.formatAmount(row.amountPaise, currency) + " · " + DateUtils.formatDate(row.dateMillis))
                            Text(row.description ?: row.transactionType.label, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onRecover(row) }) { Text("Restore") }
                        }
                    }
                }
            }, confirmButton = { TextButton(onClick = { deletedOpen = false }) { Text("Done") } })
    }
    var showFiltersSheet by remember { mutableStateOf(false) }
    var deletingTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    var inspectingTx by remember { mutableStateOf<TransactionWithNames?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectMode by remember { mutableStateOf(false) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var showBulkCategoryDialog by remember { mutableStateOf(false) }

    if (showBulkCategoryDialog) {
        var categoryInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBulkCategoryDialog = false },
            title = { Text("Change category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(categoryInput, { categoryInput = it }, label = { Text("Category") }, singleLine = true)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TransactionCategories.defaults.forEach { value ->
                            FilterChip(categoryInput.equals(value, true), { categoryInput = value }, label = { Text(value) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onBulkSetCategory(selectedIds.toList(), categoryInput.takeIf { it.isNotBlank() })
                    selectedIds = emptySet()
                    selectMode = false
                    showBulkCategoryDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showBulkCategoryDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = { Text("Remove ${selectedIds.size} transactions?") },
            text = { Text("These entries will be hidden from balances but kept in the local audit history. Restore them later from Deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    onBulkDelete(selectedIds.toList())
                    selectedIds = emptySet()
                    selectMode = false
                    showBulkDeleteConfirm = false
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showBulkDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            title = { Text("Delete Transaction?") },
            text = { Text("This will remove the ${MoneyUtils.formatAmount(tx.amountPaise, currency)} transaction and recalculate all balances.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTransaction(tx)
                        deletingTx = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingTx = null }) { Text("Cancel") }
            }
        )
    }

    inspectingTx?.let { item ->
        val accountName = accounts.firstOrNull { it.id == item.transaction.accountId }?.name
        val revisions = androidx.compose.runtime.produceState(
            initialValue = emptyList<com.personalmoneytracker.data.local.entity.TransactionRevisionEntity>(),
            key1 = item.transaction.id
        ) { value = history(item.transaction.id) }
        TransactionDetailSheet(
            revisions = revisions.value,
            item = item,
            currency = currency,
            accountName = accountName,
            onDismiss = { inspectingTx = null },
            onEdit = { onEditTransaction(item.transaction) },
            onDuplicate = { onDuplicateTransaction(item.transaction) },
            onDelete = { deletingTx = item.transaction }
        )
    }

    if (showFiltersSheet) {
        TransactionFilterSheet(
            filter = filter,
            people = allPeople,
            accounts = accounts,
            currency = currency,
            onDismiss = { showFiltersSheet = false },
            onApply = { updated ->
                onUpdateFilter { updated }
                showFiltersSheet = false
            },
            onReset = {
                onClearFilters()
                showFiltersSheet = false
            }
        )
    }

    val activeFilterCount = remember(filter) {
        var count = 0
        if (filter.personId != null) count++
        if (filter.direction != TransactionDirectionFilter.ALL) count++
        if (filter.startDateMillis != null || filter.endDateMillis != null) count++
        if (filter.minAmountPaise != null || filter.maxAmountPaise != null) count++
        if (filter.transactionType != null) count++
        if (filter.category != null) count++
        if (filter.accountId != null) count++
        count
    }
    val transactions = results.rows
    val visibleTotal = results.volume
    val transactionGroups = results.groups

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Activity",
                eyebrow = "Full ledger",
                subtitle = "${transactions.size} ${if (transactions.size == 1) "entry" else "entries"}",
                trailing = {
                    Button(
                        onClick = onAddTransactionClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("New")
                    }
                }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchPillField(
                    query = filter.query,
                    onQueryChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    placeholder = "Try expenses above ₹500 this month"
                )
                if (filter.query.isNotBlank()) {
                    val query = filter.query.trim()
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (query !in recent) TextButton(onClick = { setRecent(listOf(query) + recent) }) { Text("Remember search") }
                        allPeople.filter { it.name.contains(query, true) }.forEach { p ->
                            FilterChip(filter.personId == p.id, { onUpdateFilter { it.copy(query = "", personId = p.id) } }, label = { Text(p.name) })
                        }
                        accounts.filter { it.name.contains(query, true) }.forEach { a ->
                            FilterChip(filter.accountId == a.id, { onUpdateFilter { it.copy(query = "", accountId = a.id) } }, label = { Text(a.name) })
                        }
                    }
                } else if (recent.isNotEmpty()) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { q -> FilterChip(false, { onUpdateFilter { it.copy(query = q) } }, label = { Text(q) }) }
                        TextButton(onClick = { setRecent(emptyList()) }) { Text("Clear searches") }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(false, { deletedOpen = true }, label = { Text("Deleted") })
                    FilterChip(
                        selected = selectMode,
                        onClick = {
                            selectMode = !selectMode
                            if (!selectMode) selectedIds = emptySet()
                        },
                        leadingIcon = { Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (selectMode) "Done" else "Select") }
                    )
                    FilterChip(
                        selected = filter.sortOrder == SortOrder.OLDEST_FIRST,
                        onClick = {
                            onUpdateFilter { current ->
                                current.copy(
                                    sortOrder = if (current.sortOrder == SortOrder.NEWEST_FIRST) SortOrder.OLDEST_FIRST else SortOrder.NEWEST_FIRST
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (filter.sortOrder == SortOrder.NEWEST_FIRST) "Newest" else "Oldest") }
                    )
                    FilterChip(
                        selected = activeFilterCount > 0,
                        onClick = { showFiltersSheet = true },
                        leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters") }
                    )
                    TransactionDirectionFilter.entries.forEach { dir ->
                        FilterChip(
                            selected = filter.direction == dir,
                            onClick = { onUpdateFilter { it.copy(direction = dir) } },
                            label = { Text(dir.label) }
                        )
                    }
                }

                if (selectMode) {
                    LedgerCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        cornerRadius = 16.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${selectedIds.size} selected",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row {
                                TextButton(onClick = { showBulkCategoryDialog = true }, enabled = selectedIds.isNotEmpty()) {
                                    Text("Category")
                                }
                                TextButton(onClick = { showBulkDeleteConfirm = true }, enabled = selectedIds.isNotEmpty()) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                } else if (activeFilterCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${transactions.size} matching transaction${if (transactions.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onClearFilters) {
                            Text("Clear filters")
                        }
                    }
                }
            }
        }

        item {
            LedgerCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                cornerRadius = 18.dp
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${transactions.size} ENTRIES VOLUME",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )
                        Text(
                            MoneyUtils.formatAmount(visibleTotal, currency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${results.outgoing} out", style = MaterialTheme.typography.labelMedium, color = finance.oweText)
                        Text("${results.incoming} in", style = MaterialTheme.typography.labelMedium, color = finance.receiveText)
                    }
                }
            }
        }

        if (transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = if (activeFilterCount > 0 || filter.query.isNotBlank()) "No matching entries" else "No entries recorded yet",
                    body = if (activeFilterCount > 0 || filter.query.isNotBlank()) {
                        "Try adjusting your search or active filters."
                    } else {
                        "Tap New above to record an exchange between any two people."
                    },
                    actionLabel = if (activeFilterCount > 0 || filter.query.isNotBlank()) "Clear filters" else "Add entry",
                    onAction = if (activeFilterCount > 0 || filter.query.isNotBlank()) onClearFilters else onAddTransactionClick
                )
            }
        } else {
            transactionGroups.forEach { (dateLabel, entries) ->
                item(key = "date_$dateLabel") {
                    Text(
                        dateLabel.uppercase(),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.1.sp
                    )
                }
                items(entries.size, key = { entries[it].transaction.id }) { index ->
                    val txItem = entries[index]
                    LedgerCard {
                            TransactionRowCard(
                                item = txItem,
                                currency = currency,
                                showDivider = index < entries.lastIndex,
                                isSelected = txItem.transaction.id in selectedIds,
                                onSelectionChange = if (selectMode) { checked ->
                                    selectedIds = if (checked) selectedIds + txItem.transaction.id else selectedIds - txItem.transaction.id
                                } else null,
                                onClick = if (selectMode) null else { { inspectingTx = txItem } }
                            )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFilterSheet(
    filter: TransactionFilter,
    people: List<Person>,
    accounts: List<Account>,
    currency: CurrencyOption,
    onDismiss: () -> Unit,
    onApply: (TransactionFilter) -> Unit,
    onReset: () -> Unit
) {
    var personId by remember(filter) { mutableStateOf(filter.personId) }
    var startMillis by remember(filter) { mutableStateOf(filter.startDateMillis) }
    var endMillis by remember(filter) { mutableStateOf(filter.endDateMillis) }
    var minAmountText by remember(filter) {
        mutableStateOf(filter.minAmountPaise?.let { MoneyUtils.paiseToPlainString(it) }.orEmpty())
    }
    var maxAmountText by remember(filter) {
        mutableStateOf(filter.maxAmountPaise?.let { MoneyUtils.paiseToPlainString(it) }.orEmpty())
    }
    var transactionType by remember(filter) { mutableStateOf(filter.transactionType) }
    var category by remember(filter) { mutableStateOf(filter.category) }
    var accountId by remember(filter) { mutableStateOf(filter.accountId) }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    if (pickingStartDate || pickingEndDate) {
        val initial = if (pickingStartDate) startMillis else endMillis
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initial ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = {
                pickingStartDate = false
                pickingEndDate = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            val localDate = DateUtils.toLocalDate(picked)
                            if (pickingStartDate) startMillis = DateUtils.startOfDayMillis(localDate)
                            else endMillis = DateUtils.endOfDayMillis(localDate)
                        }
                        pickingStartDate = false
                        pickingEndDate = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartDate = false; pickingEndDate = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Filter transactions", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onReset) { Text("Reset all") }
            }

            PersonSelectorDropdown(
                label = "Person",
                people = people,
                selectedPersonId = personId,
                includeAllOption = true,
                onSelect = { selected -> personId = if (selected == -1L) null else selected }
            )

            Text("Transaction type", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(transactionType == null, { transactionType = null }, label = { Text("Any") })
                TransactionType.entries.forEach { type ->
                    FilterChip(transactionType == type, { transactionType = type }, label = { Text(type.label) })
                }
            }

            Text("Category", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(category == null, { category = null }, label = { Text("Any") })
                TransactionCategories.defaults.forEach { value ->
                    FilterChip(category.equals(value, true), { category = value }, label = { Text(value) })
                }
            }

            if (accounts.isNotEmpty()) {
                Text("Account", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(accountId == null, { accountId = null }, label = { Text("Any") })
                    accounts.filterNot { it.isArchived }.forEach { account ->
                        FilterChip(accountId == account.id, { accountId = account.id }, label = { Text(account.name) })
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pickingStartDate = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Text(startMillis?.let { DateUtils.formatDate(it) } ?: "From date")
                }
                OutlinedButton(onClick = { pickingEndDate = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                    Text(endMillis?.let { DateUtils.formatDate(it) } ?: "To date")
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = minAmountText,
                    onValueChange = { minAmountText = it },
                    label = { Text("Min (${currency.symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxAmountText,
                    onValueChange = { maxAmountText = it },
                    label = { Text("Max (${currency.symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    val minPaise = minAmountText.trim().takeIf { it.isNotEmpty() }?.let { MoneyUtils.parseToPaise(it) }
                    val maxPaise = maxAmountText.trim().takeIf { it.isNotEmpty() }?.let { MoneyUtils.parseToPaise(it) }
                    onApply(
                        filter.copy(
                            personId = personId,
                            startDateMillis = startMillis,
                            endDateMillis = endMillis,
                            minAmountPaise = minPaise,
                            maxAmountPaise = maxPaise,
                            transactionType = transactionType,
                            category = category,
                            accountId = accountId
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Apply filters")
            }
        }
    }
}
