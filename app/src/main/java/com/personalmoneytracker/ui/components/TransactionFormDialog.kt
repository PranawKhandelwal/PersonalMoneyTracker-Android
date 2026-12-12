package com.personalmoneytracker.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.TransactionCategories
import com.personalmoneytracker.domain.model.TransactionType
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormDialog(
    people: List<Person>,
    accounts: List<Account> = emptyList(),
    selfPerson: Person?,
    currency: CurrencyOption,
    initialTransaction: LedgerTransaction? = null,
    preselectedPersonId: Long? = null,
    initialFromPersonId: Long? = null,
    initialToPersonId: Long? = null,
    onDismiss: () -> Unit,
    onQuickAddPerson: () -> Unit,
    onSave: (
        fromPersonId: Long,
        toPersonId: Long,
        amountInput: String,
        description: String?,
        category: String?,
        dateMillis: Long,
        transactionType: TransactionType,
        notes: String?,
        paymentMethod: String?,
        reference: String?,
        accountId: Long?
    ) -> Unit
) {
    val defaultFromId = initialTransaction?.fromPersonId
        ?: initialFromPersonId
        ?: selfPerson?.id
        ?: people.firstOrNull()?.id
        ?: 0L

    val defaultToId = initialTransaction?.toPersonId
        ?: initialToPersonId
        ?: preselectedPersonId?.takeIf { it != defaultFromId }
        ?: people.firstOrNull { it.id != defaultFromId }?.id
        ?: 0L

    var fromPersonId by remember(people, initialTransaction, initialFromPersonId) { mutableLongStateOf(defaultFromId) }
    var toPersonId by remember(people, initialTransaction, initialToPersonId) { mutableLongStateOf(defaultToId) }
    var amountText by remember(initialTransaction) {
        mutableStateOf(
            initialTransaction?.let { MoneyUtils.paiseToPlainString(it.amountPaise) }.orEmpty()
        )
    }
    var description by remember(initialTransaction) { mutableStateOf(initialTransaction?.description.orEmpty()) }
    var category by remember(initialTransaction) { mutableStateOf(initialTransaction?.category.orEmpty()) }
    var notes by remember(initialTransaction) { mutableStateOf(initialTransaction?.notes.orEmpty()) }
    var paymentMethod by remember(initialTransaction) { mutableStateOf(initialTransaction?.paymentMethod.orEmpty()) }
    var reference by remember(initialTransaction) { mutableStateOf(initialTransaction?.reference.orEmpty()) }
    var transactionType by remember(initialTransaction) { mutableStateOf(initialTransaction?.transactionType ?: TransactionType.TRANSFER) }
    var accountId by remember(initialTransaction) { mutableStateOf(initialTransaction?.accountId) }
    var dateMillis by remember(initialTransaction) { mutableLongStateOf(initialTransaction?.dateMillis ?: System.currentTimeMillis()) }
    var timeText by remember(initialTransaction) { mutableStateOf(DateUtils.formatTime(initialTransaction?.dateMillis ?: System.currentTimeMillis())) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showMoreDetails by remember(initialTransaction) {
        mutableStateOf(
            initialTransaction != null && (
                !initialTransaction.paymentMethod.isNullOrBlank() ||
                    !initialTransaction.reference.isNullOrBlank() ||
                    !initialTransaction.notes.isNullOrBlank()
                )
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selected ->
                            val pickedDay = Instant.ofEpochMilli(selected).atZone(ZoneOffset.UTC).toLocalDate()
                            dateMillis = DateUtils.startOfDayMillis(pickedDay)
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (initialTransaction == null) "Record entry" else "Edit entry",
                    style = MaterialTheme.typography.titleLarge
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onQuickAddPerson) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add new person")
                    }
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            }

            if (people.size < 2) {
                LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Add at least one person before recording a transaction.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(
                            onClick = onQuickAddPerson,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Add person")
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text("Amount (${currency.symbol}) *") },
                    prefix = { Text("${currency.symbol} ", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), cornerRadius = 16.dp) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PersonSelectorDropdown(
                            label = "From (Giver)",
                            people = people,
                            selectedPersonId = fromPersonId,
                            onSelect = {
                                fromPersonId = it
                                errorMsg = null
                            }
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton(
                                onClick = {
                                    val oldFrom = fromPersonId
                                    fromPersonId = toPersonId
                                    toPersonId = oldFrom
                                }
                            ) {
                                Icon(Icons.Default.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Swap people")
                            }
                        }
                        PersonSelectorDropdown(
                            label = "To (Receiver)",
                            people = people,
                            selectedPersonId = toPersonId,
                            onSelect = {
                                toPersonId = it
                                errorMsg = null
                            }
                        )
                    }
                }

                Text("Transaction type", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        TransactionType.MONEY_GIVEN,
                        TransactionType.MONEY_RECEIVED,
                        TransactionType.PARTIAL_REPAYMENT,
                        TransactionType.FULL_REPAYMENT,
                        TransactionType.ADJUSTMENT,
                        TransactionType.REFUND,
                        TransactionType.SETTLEMENT,
                        TransactionType.OTHER
                    ).forEach { type ->
                        FilterChip(
                            selected = transactionType == type,
                            onClick = { transactionType = type },
                            label = { Text(type.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    placeholder = { Text("e.g., Dinner split, Personal loan") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Category", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransactionCategories.defaults.forEach { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = {
                                category = if (category.equals(cat, ignoreCase = true)) "" else cat
                            },
                            label = { Text(cat) }
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(DateUtils.formatDate(dateMillis))
                    }
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it.take(5); errorMsg = null },
                        label = { Text("Time (HH:mm)") },
                        placeholder = { Text("14:30") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        modifier = Modifier.weight(0.9f)
                    )
                }

                if (accounts.isNotEmpty()) {
                    Text("Personal account", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(selected = accountId == null, onClick = { accountId = null }, label = { Text("Untracked") })
                        accounts.filterNot { it.isArchived }.forEach { account ->
                            FilterChip(
                                selected = accountId == account.id,
                                onClick = { accountId = account.id },
                                label = { Text(account.name) }
                            )
                        }
                    }
                }

                TextButton(onClick = { showMoreDetails = !showMoreDetails }) {
                    Text(if (showMoreDetails) "Hide extra details" else "More details (category text, method, reference, notes)")
                }

                if (showMoreDetails) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Custom category") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = paymentMethod,
                        onValueChange = { paymentMethod = it },
                        label = { Text("Payment method") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reference,
                        onValueChange = { reference = it },
                        label = { Text("Reference") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Private notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Button(
                    onClick = {
                        val parsedPaise = MoneyUtils.parseToPaise(amountText)
                        val localTime = runCatching { LocalTime.parse(timeText.trim()) }.getOrNull()
                        val exactDateMillis = localTime?.let {
                            DateUtils.toLocalDate(dateMillis).atTime(it).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }
                        when {
                            fromPersonId == 0L || toPersonId == 0L ->
                                errorMsg = "Select both From and To people"
                            fromPersonId == toPersonId ->
                                errorMsg = "From and To must be different people"
                            parsedPaise == null ->
                                errorMsg = "Enter a valid positive amount (max 2 decimals)"
                            exactDateMillis == null ->
                                errorMsg = "Enter time as HH:mm, such as 14:30"
                            else -> onSave(
                                fromPersonId,
                                toPersonId,
                                amountText,
                                description.trim().ifEmpty { null },
                                category.trim().ifEmpty { null },
                                exactDateMillis,
                                transactionType,
                                notes.trim().ifEmpty { null },
                                paymentMethod.trim().ifEmpty { null },
                                reference.trim().ifEmpty { null },
                                accountId
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (initialTransaction == null) "Save entry" else "Update entry")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonSelectorDropdown(
    label: String,
    people: List<Person>,
    selectedPersonId: Long?,
    modifier: Modifier = Modifier,
    includeAllOption: Boolean = false,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = when {
        includeAllOption && selectedPersonId == null -> "All People"
        else -> people.firstOrNull { it.id == selectedPersonId }?.let {
            if (it.isSelf) "${it.name} (Me)" else it.name
        } ?: "Select person"
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            if (includeAllOption) {
                DropdownMenuItem(
                    text = { Text("All People") },
                    onClick = {
                        onSelect(-1L)
                        expanded = false
                    }
                )
            }
            people.forEach { person ->
                DropdownMenuItem(
                    text = { Text(if (person.isSelf) "${person.name} (Me)" else person.name) },
                    onClick = {
                        onSelect(person.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
