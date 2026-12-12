package com.personalmoneytracker.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.SettlementBatch
import com.personalmoneytracker.domain.model.SettlementSummary
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.DirectionArrowBadge
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.SectionHeader
import com.personalmoneytracker.ui.components.SummaryMetricCard
import com.personalmoneytracker.ui.theme.LocalFinanceColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinalSettlementScreen(
    settlement: SettlementSummary,
    settlementBatches: List<SettlementBatch>,
    currency: CurrencyOption,
    onNavigateBack: () -> Unit,
    onMarkSettlementCompleted: () -> Unit,
    onReverseSettlement: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    val context = LocalContext.current
    var showConfirmDialog by remember { mutableStateOf(false) }
    var reverseBatchId by remember { mutableStateOf<Long?>(null) }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Mark Settlement as Completed?") },
            text = {
                Text(
                    "This will preserve all your original transactions and add ${settlement.paymentCount} settlement transaction${if (settlement.paymentCount == 1) "" else "s"} dated today so everyone's balance updates to settled (${MoneyUtils.formatAmount(0, currency)})."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMarkSettlementCompleted()
                        showConfirmDialog = false
                    }
                ) { Text("Confirm Settlement") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    reverseBatchId?.let { batchId ->
        AlertDialog(
            onDismissRequest = { reverseBatchId = null },
            title = { Text("Reverse this settlement?") },
            text = { Text("The settlement entries will be voided and an audit event kept. Original history remains available.") },
            confirmButton = {
                TextButton(onClick = { onReverseSettlement(batchId); reverseBatchId = null }) {
                    Text("Reverse settlement", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { reverseBatchId = null }) { Text("Keep") } }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text("Final Settlement") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryMetricCard(
                        title = "Total unsettled",
                        amountText = MoneyUtils.formatAmount(settlement.totalUnsettledPaise, currency),
                        accentColor = if (settlement.totalUnsettledPaise > 0L) MaterialTheme.colorScheme.primary else finance.settledText,
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricCard(
                        title = "Transfers required",
                        amountText = settlement.paymentCount.toString(),
                        subtitle = if (settlement.paymentCount == 0) "All settled" else "Minimum transfers",
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Suggested payments",
                    subtitle = if (settlement.suggestions.isEmpty()) "No transfers needed" else "Minimized transfer plan"
                )
            }

            if (settlement.suggestions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CheckCircle,
                        title = "Everything is settled!",
                        body = "No payments are needed across any people."
                    )
                }
            } else {
                items(
                    settlement.suggestions,
                    key = { "${it.fromPerson.id}_${it.toPerson.id}_${it.amountPaise}" }
                ) { suggestion ->
                    val fromLabel = if (suggestion.fromPerson.isSelf) "${suggestion.fromPerson.name} (Me)" else suggestion.fromPerson.name
                    val toLabel = if (suggestion.toPerson.isSelf) "${suggestion.toPerson.name} (Me)" else suggestion.toPerson.name
                    LedgerCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DirectionArrowBadge(
                                fromName = fromLabel,
                                toName = toLabel,
                                amountText = MoneyUtils.formatAmount(suggestion.amountPaise, currency)
                            )
                            Text(
                                text = "$fromLabel pays ${MoneyUtils.formatAmount(suggestion.amountPaise, currency)} to $toLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showConfirmDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mark settlement as completed")
                        }
                        OutlinedButton(
                            onClick = {
                                val plan = buildString {
                                    appendLine("Settlement plan")
                                    settlement.suggestions.forEach { suggestion ->
                                        appendLine("${suggestion.fromPerson.name} pays ${MoneyUtils.formatAmount(suggestion.amountPaise, currency)} to ${suggestion.toPerson.name}")
                                    }
                                    append("Total: ${MoneyUtils.formatAmount(settlement.totalUnsettledPaise, currency)} across ${settlement.paymentCount} payment${if (settlement.paymentCount == 1) "" else "s"}.")
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Settlement plan")
                                    putExtra(Intent.EXTRA_TEXT, plan)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share settlement plan"))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share payment plan")
                        }
                    }
                }
            }

            if (settlement.personBalances.isNotEmpty()) {
                item {
                    SectionHeader(title = "Net balance breakdown", subtitle = "All people")
                }

                item {
                    LedgerCard {
                        settlement.personBalances.forEachIndexed { index, bal ->
                            val label = if (bal.person.isSelf) "${bal.person.name} (Me)" else bal.person.name
                            val color = when {
                                bal.netBalancePaise > 0L -> finance.receiveText
                                bal.netBalancePaise < 0L -> finance.oweText
                                else -> finance.settledText
                            }
                            val roleText = when {
                                bal.netBalancePaise > 0L -> "Should receive"
                                bal.netBalancePaise < 0L -> "Needs to pay"
                                else -> "Settled"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Given ${MoneyUtils.formatAmount(bal.totalGivenPaise, currency)} · Received ${MoneyUtils.formatAmount(bal.totalReceivedPaise, currency)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = MoneyUtils.formatAmount(bal.netBalancePaise, currency, showPlusSign = true),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = color
                                    )
                                    Text(
                                        text = roleText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color
                                    )
                                }
                            }
                            if (index < settlement.personBalances.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }

            if (settlementBatches.isNotEmpty()) {
                item {
                    SectionHeader(title = "Settlement history", subtitle = "${settlementBatches.size} recorded")
                }
                item {
                    LedgerCard {
                        settlementBatches.forEachIndexed { index, batch ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        "${MoneyUtils.formatAmount(batch.totalAmountPaise, currency)} · ${batch.transferCount} transfer${if (batch.transferCount == 1) "" else "s"}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        "${DateUtils.formatDate(batch.createdAt)} · ${if (batch.reversedAt == null) "Completed" else "Reversed ${DateUtils.formatDate(batch.reversedAt)}"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (batch.reversedAt == null) {
                                    TextButton(onClick = { reverseBatchId = batch.id }) { Text("Reverse") }
                                }
                            }
                            if (index < settlementBatches.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
