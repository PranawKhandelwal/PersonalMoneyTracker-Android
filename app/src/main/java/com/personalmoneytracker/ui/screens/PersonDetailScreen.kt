package com.personalmoneytracker.ui.screens

import com.personalmoneytracker.domain.settlement.FinancialCalculator
import com.personalmoneytracker.domain.settlement.Obligations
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.PersonDetailSummary
import com.personalmoneytracker.domain.model.TransactionWithNames
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.PersonAvatar
import com.personalmoneytracker.ui.components.PersonFormDialog
import com.personalmoneytracker.ui.components.SectionHeader
import com.personalmoneytracker.ui.components.TransactionDetailSheet
import com.personalmoneytracker.ui.components.TransactionRowCard
import com.personalmoneytracker.ui.theme.LocalFinanceColors
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonDetailScreen(
    detail: PersonDetailSummary?,
    currency: CurrencyOption,
    onNavigateBack: () -> Unit,
    onAddTransactionForPerson: (Long) -> Unit,
    onRecordRepayment: (Long) -> Unit,
    onSettlePerson: (Long) -> Unit,
    onEditTransaction: (LedgerTransaction) -> Unit,
    onDeleteTransaction: (LedgerTransaction) -> Unit,
    modifier: Modifier = Modifier,
    accounts: List<Account> = emptyList(),
    onDuplicateTransaction: ((LedgerTransaction) -> Unit)? = null,
    onUpdatePerson: ((Person, String, String?, String?, String?, String?, String?, String?, List<String>) -> Unit)? = null,
    onTogglePin: ((Person, Boolean) -> Unit)? = null
) {
    val finance = LocalFinanceColors.current
    var deletingTx by remember { mutableStateOf<LedgerTransaction?>(null) }
    var inspectingTx by remember { mutableStateOf<TransactionWithNames?>(null) }
    var showSettleConfirm by remember { mutableStateOf(false) }
    var showEditPerson by remember { mutableStateOf(false) }

    if (showEditPerson && detail != null && onUpdatePerson != null) {
        PersonFormDialog(
            initialPerson = detail.person,
            onDismiss = { showEditPerson = false },
            onSave = { name, phone, notes, nickname, email, address, relationship, tags ->
                onUpdatePerson(detail.person, name, phone, notes, nickname, email, address, relationship, tags)
                showEditPerson = false
            }
        )
    }

    if (showSettleConfirm && detail != null) {
        val amount = abs(detail.finalNetBalancePaise)
        AlertDialog(
            onDismissRequest = { showSettleConfirm = false },
            title = { Text("Settle with ${detail.person.name}?") },
            text = { Text("This records a new ${MoneyUtils.formatAmount(amount, currency)} settlement transaction. Your original transactions and partial repayments remain in the ledger.") },
            confirmButton = {
                TextButton(onClick = {
                    onSettlePerson(detail.person.id)
                    showSettleConfirm = false
                }) { Text("Record settlement") }
            },
            dismissButton = { TextButton(onClick = { showSettleConfirm = false }) { Text("Cancel") } }
        )
    }

    deletingTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { deletingTx = null },
            title = { Text("Delete Transaction?") },
            text = { Text("This will remove the ${MoneyUtils.formatAmount(tx.amountPaise, currency)} transaction and recalculate balances.") },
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
        TransactionDetailSheet(
            item = item,
            currency = currency,
            accountName = accountName,
            onDismiss = { inspectingTx = null },
            onEdit = { onEditTransaction(item.transaction) },
            onDuplicate = onDuplicateTransaction?.let { cb -> { cb(item.transaction) } },
            onDelete = { deletingTx = item.transaction }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text(detail?.person?.name ?: "Person Details") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (detail != null) {
                        if (onTogglePin != null) {
                            IconButton(onClick = { onTogglePin(detail.person, !detail.person.isPinned) }) {
                                Icon(
                                    imageVector = if (detail.person.isPinned) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = if (detail.person.isPinned) "Unpin" else "Pin",
                                    tint = if (detail.person.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (onUpdatePerson != null) {
                            IconButton(onClick = { showEditPerson = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit person")
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (detail == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(18.dp)
            ) {
                Text("Person not found.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            val netColor = when {
                detail.finalNetBalancePaise > 0L -> finance.receiveText
                detail.finalNetBalancePaise < 0L -> finance.oweText
                else -> finance.settledText
            }
            val netContainer = when {
                detail.finalNetBalancePaise > 0L -> finance.receiveContainer
                detail.finalNetBalancePaise < 0L -> finance.oweContainer
                else -> finance.settledContainer
            }
            val netSubtitle = when {
                detail.finalNetBalancePaise > 0L -> "${detail.person.name} owes you"
                detail.finalNetBalancePaise < 0L -> "You owe ${detail.person.name}"
                else -> "Direct balance is settled"
            }

            val chronological = remember(detail.transactions) {
                detail.transactions.sortedWith(compareBy({ it.transaction.dateMillis }, { it.transaction.createdAt }))
            }
            val firstDate = chronological.firstOrNull()?.transaction?.dateMillis
            val lastDate = chronological.lastOrNull()?.transaction?.dateMillis
            val selfId = chronological.firstNotNullOfOrNull {
                when { it.fromIsSelf -> it.transaction.fromPersonId; it.toIsSelf -> it.transaction.toPersonId; else -> null }
            } ?: 0L
            val debts = remember(chronological, selfId) {
                FinancialCalculator.debtEntries(chronological.map { it.transaction }).filter {
                    it.fromPersonId == selfId || it.toPersonId == selfId
                }
            }
            val open = remember(debts) { Obligations.open(selfId, debts, System.currentTimeMillis()) }
            val repayments = debts.filter(FinancialCalculator::isRepayment)
            val returned = repayments.filter { it.toPersonId == selfId }.sumOf { it.amountPaise }
            val repaid = repayments.filter { it.fromPersonId == selfId }.sumOf { it.amountPaise }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LedgerCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                PersonAvatar(detail.person.name, Modifier.size(48.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(detail.person.name, style = MaterialTheme.typography.titleLarge)
                                    val meta = buildList {
                                        if (!detail.person.nickname.isNullOrBlank()) add("“${detail.person.nickname}”")
                                        if (!detail.person.relationship.isNullOrBlank()) add(detail.person.relationship)
                                        if (!detail.person.phone.isNullOrBlank()) add(detail.person.phone)
                                    }.joinToString(" · ")
                                    if (meta.isNotEmpty()) {
                                        Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = netContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        "NET BALANCE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = netColor,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        MoneyUtils.formatAmount(detail.finalNetBalancePaise, currency, showPlusSign = true),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = netColor
                                    )
                                    Text(
                                        netSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = netColor.copy(alpha = 0.9f)
                                    )
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ProfileStat("LENT", MoneyUtils.formatAmount(detail.totalGivenByMePaise - repaid, currency), Modifier.weight(1f))
                                ProfileStat("BORROWED", MoneyUtils.formatAmount(detail.totalGivenToMePaise - returned, currency), Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ProfileStat("RETURNED TO YOU", MoneyUtils.formatAmount(returned, currency), Modifier.weight(1f))
                                ProfileStat("YOU REPAID", MoneyUtils.formatAmount(repaid, currency), Modifier.weight(1f))
                            }
                            if (open.isNotEmpty()) {
                                Text("Open balances", style = MaterialTheme.typography.titleMedium)
                                Text("Payments reduce the oldest balance first.", style = MaterialTheme.typography.bodySmall)
                                open.forEach { balance ->
                                    val due = balance.entry.reminderMillis
                                    val status = when {
                                        due == null -> "No due date"
                                        DateUtils.toLocalDate(due).isBefore(java.time.LocalDate.now()) -> "Overdue · " + DateUtils.formatDate(due)
                                        else -> "Due " + DateUtils.formatDate(due)
                                    }
                                    Text(status + "   " + MoneyUtils.formatAmount(balance.remaining, currency),
                                        color = if (status.startsWith("Overdue")) finance.oweText else MaterialTheme.colorScheme.onSurface)
                                }
                            }

                            if (!detail.person.notes.isNullOrBlank() || firstDate != null) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                if (firstDate != null) {
                                    Text(
                                        "Active ${DateUtils.formatDate(firstDate)} – ${lastDate?.let(DateUtils::formatDate) ?: "—"} · ${detail.transactions.size} entries",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!detail.person.notes.isNullOrBlank()) {
                                    Text(
                                        detail.person.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (detail.finalNetBalancePaise != 0L) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRecordRepayment(detail.person.id) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(if (detail.finalNetBalancePaise > 0L) "Record received" else "Record payback")
                                }
                                Button(
                                    onClick = { showSettleConfirm = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Settle up")
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { onAddTransactionForPerson(detail.person.id) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add entry with ${detail.person.name}")
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Transaction history",
                        subtitle = "${detail.transactions.size} recorded ${if (detail.transactions.size == 1) "entry" else "entries"}"
                    )
                }

                if (detail.transactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "No entries yet",
                            body = "Record the first payment or loan with ${detail.person.name}.",
                            actionLabel = "Add entry",
                            onAction = { onAddTransactionForPerson(detail.person.id) }
                        )
                    }
                } else {
                    items(detail.transactions.size, key = { detail.transactions[it].transaction.id }) { index ->
                        val txItem = detail.transactions[index]
                        LedgerCard {
                                TransactionRowCard(
                                    item = txItem,
                                    currency = currency,
                                    showDivider = index < detail.transactions.lastIndex,
                                    onClick = { inspectingTx = txItem }
                                )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
