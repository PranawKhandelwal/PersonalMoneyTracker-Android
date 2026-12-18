package com.personalmoneytracker.ui.screens

import com.personalmoneytracker.domain.model.TransactionType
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.RecurringFrequency
import com.personalmoneytracker.domain.model.RecurringTransactionTemplate
import com.personalmoneytracker.domain.model.TransactionCategories
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.PersonSelectorDropdown
import com.personalmoneytracker.ui.components.ScreenHeader
import java.time.LocalDate

private enum class ScheduleDateField { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    people: List<Person>,
    templates: List<RecurringTransactionTemplate>,
    currency: CurrencyOption,
    onAddTemplate: (String, Long, Long, String, String?, String?, RecurringFrequency, Int, Long, Long?, TransactionType) -> Unit,
    onRecordDue: (RecurringTransactionTemplate) -> Unit,
    onSetActive: (RecurringTransactionTemplate, Boolean) -> Unit,
    onDelete: (RecurringTransactionTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAdd by remember { mutableStateOf(false) }
    var confirmTemplate by remember { mutableStateOf<RecurringTransactionTemplate?>(null) }
    var dateField by remember { mutableStateOf<ScheduleDateField?>(null) }
    var dateTarget by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dateCallback by remember { mutableStateOf<((Long) -> Unit)?>(null) }

    if (showAdd) {
        var label by remember { mutableStateOf("") }
        var fromId by remember(people) { mutableLongStateOf(people.firstOrNull()?.id ?: 0L) }
        var toId by remember(people) { mutableLongStateOf(people.firstOrNull { it.id != fromId }?.id ?: 0L) }
        var amount by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf(TransactionType.EXPENSE) }
        val selfId = people.firstOrNull { it.isSelf }?.id
        val directionValid = if (kind.personal) selfId != null else people.size >= 2 && fromId != toId
        var frequency by remember { mutableStateOf(RecurringFrequency.MONTHLY) }
        var interval by remember { mutableStateOf("7") }
        var start by remember { mutableLongStateOf(DateUtils.startOfDayMillis(LocalDate.now())) }
        var end by remember { mutableStateOf<Long?>(null) }

        ModalBottomSheet(
            onDismissRequest = { showAdd = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("New transaction schedule", style = MaterialTheme.typography.titleLarge)
                Text(
                    "A schedule is a manual reminder. It never changes balances until you confirm a due item.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(label, { label = it }, label = { Text("Schedule name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (!kind.personal && people.size >= 2) {
                    PersonSelectorDropdown("From", people, fromId, onSelect = { fromId = it })
                    PersonSelectorDropdown("To", people, toId, onSelect = { toId = it })
                }
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (${currency.symbol})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TransactionType.INCOME, TransactionType.EXPENSE, TransactionType.PARTIAL_REPAYMENT, TransactionType.TRANSFER).forEach { option ->
                        FilterChip(kind == option, { kind = option }, label = { Text(option.label) })
                    }
                }
                if (!directionValid) Text("Choose two different people for this schedule.")
                Text("Repeat", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurringFrequency.entries.forEach { option ->
                        FilterChip(frequency == option, { frequency = option }, label = { Text(option.label) })
                    }
                }
                if (frequency == RecurringFrequency.CUSTOM) {
                    OutlinedTextField(interval, { interval = it.filter(Char::isDigit) }, label = { Text("Every N days") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { dateTarget = start; dateCallback = { start = it }; dateField = ScheduleDateField.START },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Starts ${DateUtils.formatDate(start)}") }
                    OutlinedButton(
                        onClick = { dateTarget = end ?: start; dateCallback = { end = it }; dateField = ScheduleDateField.END },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text(if (end == null) "No end date" else "Ends ${DateUtils.formatDate(end!!)}") }
                }
                if (end != null) TextButton(onClick = { end = null }) { Text("Remove end date") }
                OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransactionCategories.defaults.take(5).forEach { value ->
                        FilterChip(category.equals(value, true), { category = value }, label = { Text(value) })
                    }
                }
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    enabled = directionValid && (frequency != RecurringFrequency.CUSTOM || (interval.toIntOrNull() ?: 0) > 0) && label.isNotBlank() && MoneyUtils.parseToPaise(amount) != null && (end == null || end!! >= start),
                    onClick = {
                        onAddTemplate(label, if (kind.personal) requireNotNull(selfId) else fromId, if (kind.personal) requireNotNull(selfId) else toId, amount, description.takeIf { it.isNotBlank() }, category.takeIf { it.isNotBlank() }, frequency, interval.toIntOrNull() ?: 7, start, end, kind)
                        showAdd = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Save schedule") }
            }
        }
    }

    if (dateField != null) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = dateTarget)
        DatePickerDialog(
            onDismissRequest = { dateField = null },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { dateCallback?.invoke(it) }
                    dateField = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { dateField = null }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    }

    confirmTemplate?.let { template ->
        AlertDialog(
            onDismissRequest = { confirmTemplate = null },
            title = { Text("Record this scheduled item?") },
            text = { Text("This will add ${MoneyUtils.formatAmount(template.amountPaise, currency)} to your real ledger, dated ${DateUtils.formatDate(template.nextDueAt)}. No future occurrences will be added.") },
            confirmButton = { Button(onClick = { onRecordDue(template); confirmTemplate = null }) { Text("Add to ledger") } },
            dismissButton = { TextButton(onClick = { confirmTemplate = null }) { Text("Not now") } }
        )
    }

    val now = System.currentTimeMillis()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Schedules",
                eyebrow = "Reminders only",
                trailing = {
                    Button(
                        onClick = { showAdd = true },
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
            LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), cornerRadius = 16.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.EventRepeat, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "Due items wait for confirmation before entering your transaction history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (templates.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.EventRepeat,
                    title = "No schedules yet",
                    body = "Add a repeating reminder for rent, bills, or regular repayments.",
                    actionLabel = "New schedule",
                    onAction = { showAdd = true }
                )
            }
        } else {
            items(templates, key = { it.id }) { template ->
                val due = template.isActive && template.nextDueAt <= now && (template.endAt == null || template.nextDueAt <= template.endAt)
                val fromName = people.firstOrNull { it.id == template.fromPersonId }?.name ?: "Unknown"
                val toName = people.firstOrNull { it.id == template.toPersonId }?.name ?: "Unknown"
                LedgerCard(
                    containerColor = if (due) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f) else MaterialTheme.colorScheme.surface,
                    borderColor = if (due) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else null
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(template.label, style = MaterialTheme.typography.titleMedium)
                                    if (due) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primary) {
                                            Text(
                                                "Due",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text((if (template.fromPersonId == template.toPersonId) "" else "$fromName → $toName · ") + "${template.transactionType.label} · ${template.frequency.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(MoneyUtils.formatAmount(template.amountPaise, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            if (template.isActive) "Next due ${DateUtils.formatDate(template.nextDueAt)}" else "Paused",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (due) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (due) {
                                Button(onClick = { confirmTemplate = template }, shape = RoundedCornerShape(12.dp)) {
                                    Text("Confirm & record")
                                }
                            }
                            TextButton(onClick = { onSetActive(template, !template.isActive) }) {
                                Text(if (template.isActive) "Pause" else "Resume")
                            }
                            TextButton(onClick = { onDelete(template) }) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
