package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.AccountBalance
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.ScreenHeader
import com.personalmoneytracker.ui.theme.LocalFinanceColors

private val accountTypes = listOf("Cash", "Bank", "UPI", "Savings", "Wallet", "Other")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    transactions: List<com.personalmoneytracker.domain.model.LedgerTransaction>,
    transfers: List<com.personalmoneytracker.domain.model.AccountTransfer>,
    self: Long,
    balances: List<AccountBalance>,
    accounts: List<Account>,
    currency: CurrencyOption,
    onCreateAccount: (name: String, type: String, openingBalance: String) -> Unit,
    onTransfer: (fromId: Long, toId: Long, amount: String, description: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    var selected by remember { mutableStateOf<Long?>(null) }
    balances.firstOrNull { it.account.id == selected }?.let { balance ->
        val id = balance.account.id
        val history = remember(id, transactions, transfers, accounts, self) {
            com.personalmoneytracker.domain.settlement.accountHistory(id, self, transactions, transfers, accounts)
        }
        ModalBottomSheet(onDismissRequest = { selected = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            LazyColumn(contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 60.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text(balance.account.name, style = MaterialTheme.typography.headlineMedium)
                    Text(MoneyUtils.formatAmount(balance.currentBalancePaise,currency),style = MaterialTheme.typography.headlineLarge)
                }
                items(history) { movement ->
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(movement.label, style = MaterialTheme.typography.titleMedium)
                            Text(com.personalmoneytracker.domain.util.DateUtils.formatDate(movement.date),style = MaterialTheme.typography.bodySmall)
                        }
                        Text(MoneyUtils.formatAmount(movement.amount,currency,true),
                            color = if (movement.amount < 0) finance.oweText else finance.receiveText)
                    }
                }
                item { Text("Opening balance  " + MoneyUtils.formatAmount(balance.account.openingBalancePaise,currency)) }
            }
        }
    }
    var showAdd by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(accountTypes.first()) }
        var opening by remember { mutableStateOf("0") }
        ModalBottomSheet(
            onDismissRequest = { showAdd = false },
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
                Text("New account", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Account type", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accountTypes.forEach { value ->
                        FilterChip(selected = type == value, onClick = { type = value }, label = { Text(value) })
                    }
                }
                OutlinedTextField(
                    value = opening,
                    onValueChange = { opening = it },
                    label = { Text("Opening balance (${currency.symbol})") },
                    supportingText = { Text("Use a minus sign for an overdraft") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onCreateAccount(name, type, opening); showAdd = false },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Create account")
                }
            }
        }
    }

    if (showTransfer) {
        var fromId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
        var toId by remember(accounts) { mutableStateOf(accounts.getOrNull(1)?.id) }
        var amount by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showTransfer = false },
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
                Text("Move between accounts", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Changes account balances only; interpersonal balances stay untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AccountChooser("From", accounts, fromId) { fromId = it }
                AccountChooser("To", accounts, toId) { toId = it }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (${currency.symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val from = fromId
                        val to = toId
                        if (from != null && to != null && from != to && MoneyUtils.parseToPaise(amount) != null) {
                            onTransfer(from, to, amount, description.takeIf { it.isNotBlank() })
                            showTransfer = false
                        }
                    },
                    enabled = accounts.size >= 2 && fromId != null && toId != null && fromId != toId && MoneyUtils.parseToPaise(amount) != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Record transfer")
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(
                title = "Accounts",
                eyebrow = "Your money",
                trailing = {
                    Button(
                        onClick = { showAdd = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Add")
                    }
                }
            )
        }

        item {
            val total = balances.filterNot { it.account.isArchived }.sumOf { it.currentBalancePaise }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(finance.heroStart, finance.heroEnd)))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "TOTAL ACCOUNT BALANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = finance.heroSubtext,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            MoneyUtils.formatAmount(total, currency),
                            style = MaterialTheme.typography.displaySmall,
                            color = finance.heroText
                        )
                        Text(
                            "Kept separate from money owed between people",
                            style = MaterialTheme.typography.bodySmall,
                            color = finance.heroSubtext
                        )
                    }
                }
            }
        }

        if (accounts.size >= 2) {
            item {
                OutlinedButton(
                    onClick = { showTransfer = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Transfer between my accounts")
                }
            }
        }

        if (balances.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "Give your money a home",
                    body = "Create Cash, Bank, UPI, or Savings accounts and link transactions to track balances.",
                    actionLabel = "Create an account",
                    onAction = { showAdd = true }
                )
            }
        } else {
            item {
                Text(
                    "ACCOUNTS (${balances.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.1.sp
                )
            }
            items(balances, key = { it.account.id }) { balance ->
                LedgerCard(modifier = Modifier.clickable { selected = balance.account.id }) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = accountTypeIcon(balance.account.type),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(balance.account.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${balance.account.type} · ${balance.transactionCount} move${if (balance.transactionCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                MoneyUtils.formatAmount(balance.currentBalancePaise, currency),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "In  ${MoneyUtils.formatAmount(balance.totalIncomingPaise, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = finance.receiveText
                            )
                            Text(
                                "Out  ${MoneyUtils.formatAmount(balance.totalOutgoingPaise, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = finance.oweText
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun accountTypeIcon(type: String): ImageVector = when (type.lowercase()) {
    "cash" -> Icons.Default.Payments
    "bank" -> Icons.Default.AccountBalance
    "upi" -> Icons.Default.QrCode2
    "savings" -> Icons.Default.Savings
    else -> Icons.Default.AccountBalanceWallet
}

@Composable
private fun AccountChooser(label: String, accounts: List<Account>, selectedId: Long?, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            accounts.forEach { account ->
                FilterChip(
                    selected = selectedId == account.id,
                    onClick = { onSelect(account.id) },
                    label = { Text(account.name) }
                )
            }
        }
    }
}
