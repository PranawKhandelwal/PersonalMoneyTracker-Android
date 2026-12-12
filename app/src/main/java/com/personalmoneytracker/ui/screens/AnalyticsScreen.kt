package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.Account
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.DashboardSummary
import com.personalmoneytracker.domain.model.FinancialSnapshot
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.MonthlyFlow
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.TransactionType
import com.personalmoneytracker.domain.settlement.FinancialCalculator
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.ScreenHeader
import com.personalmoneytracker.ui.components.SummaryMetricCard
import com.personalmoneytracker.ui.theme.LocalFinanceColors
import java.time.YearMonth
import kotlin.math.abs

private enum class AnalyticsRange(val label: String, val days: Long?) {
    DAYS_30("30D", 30), DAYS_90("90D", 90), YEAR("12M", 365), ALL("All", null)
}

@Composable
fun AnalyticsScreen(
    snapshot: FinancialSnapshot,
    summary: DashboardSummary,
    transactions: List<LedgerTransaction>,
    currency: CurrencyOption,
    people: List<Person>,
    accounts: List<Account>,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    var range by remember { mutableStateOf(AnalyticsRange.YEAR) }
    var selectedPersonId by remember { mutableStateOf<Long?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var selectedType by remember { mutableStateOf<TransactionType?>(null) }

    val active = remember(transactions) { FinancialCalculator.active(transactions) }
    val categories = remember(active) { active.map { it.category?.takeIf(String::isNotBlank) ?: "Uncategorized" }.distinct().sorted() }
    val filtered = remember(active, range, selectedPersonId, selectedCategory, selectedAccountId, selectedType) {
        val cutoff = range.days?.let { System.currentTimeMillis() - it * 24L * 60 * 60 * 1000 }
        active.filter { cutoff == null || it.dateMillis >= cutoff }
            .filter { selectedPersonId == null || it.fromPersonId == selectedPersonId || it.toPersonId == selectedPersonId }
            .filter { selectedCategory == null || (it.category?.takeIf(String::isNotBlank) ?: "Uncategorized") == selectedCategory }
            .filter { selectedAccountId == null || it.accountId == selectedAccountId }
            .filter { selectedType == null || it.transactionType == selectedType }
    }
    val flows = remember(filtered, summary.selfPerson.id) {
        FinancialCalculator.monthlyFlows(summary.selfPerson.id, filtered).takeLast(12)
    }
    val lent = remember(filtered, summary.selfPerson.id) { filtered.filter { it.fromPersonId == summary.selfPerson.id }.sumOf { it.amountPaise } }
    val received = remember(filtered, summary.selfPerson.id) { filtered.filter { it.toPersonId == summary.selfPerson.id }.sumOf { it.amountPaise } }
    val categoryTotals = remember(filtered) {
        filtered.groupBy { it.category?.takeIf(String::isNotBlank) ?: "Uncategorized" }
            .mapValues { (_, items) -> items.sumOf { it.amountPaise } }
            .entries.sortedByDescending { it.value }.take(6)
    }
    val largestOutstanding = summary.peopleSummaries.maxByOrNull { abs(it.netBalanceWithMePaise) }
    val largestTransaction = filtered.maxByOrNull { it.amountPaise }
    val average = if (filtered.isEmpty()) 0L else filtered.sumOf { it.amountPaise } / filtered.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScreenHeader(
                    title = "Analytics",
                    eyebrow = "Ledger patterns",
                    subtitle = "${filtered.size} matching transactions"
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        AnalyticsRange.entries.forEach { option ->
                            val selected = range == option
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { range = option }
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        option.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsFilterChip(
                        label = "People",
                        options = people.filterNot { it.isSelf || it.isArchived }.map { it.name to it.id },
                        selected = selectedPersonId,
                        onSelect = { selectedPersonId = it }
                    )
                    AnalyticsFilterChip(
                        label = "Categories",
                        options = categories.map { it to it },
                        selected = selectedCategory,
                        onSelect = { selectedCategory = it }
                    )
                    AnalyticsFilterChip(
                        label = "Accounts",
                        options = accounts.filterNot { it.isArchived }.map { it.name to it.id },
                        selected = selectedAccountId,
                        onSelect = { selectedAccountId = it }
                    )
                    AnalyticsFilterChip(
                        label = "Type",
                        options = TransactionType.entries.map { it.label to it },
                        selected = selectedType,
                        onSelect = { selectedType = it }
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMetricCard(
                    title = "Given in range",
                    amountText = MoneyUtils.formatAmount(lent, currency),
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricCard(
                    title = "Received in range",
                    amountText = MoneyUtils.formatAmount(received, currency),
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            LedgerCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Monthly movement", style = MaterialTheme.typography.titleMedium)
                            Text("${flows.size} month${if (flows.size == 1) "" else "s"} shown", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChartLegend("Given", MaterialTheme.colorScheme.primary)
                            ChartLegend("Received", MaterialTheme.colorScheme.tertiary)
                        }
                    }
                    if (flows.isEmpty()) {
                        Text("Add transactions to reveal your monthly rhythm.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        MonthlyBarChart(flows)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryMetricCard(
                    title = "Outstanding to you",
                    amountText = MoneyUtils.formatAmount(snapshot.outstandingReceivablesPaise, currency),
                    subtitle = "All-time open",
                    accentColor = finance.receiveText,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricCard(
                    title = "Outstanding you owe",
                    amountText = MoneyUtils.formatAmount(snapshot.outstandingPayablesPaise, currency),
                    subtitle = "All-time open",
                    accentColor = finance.oweText,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            LedgerCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Useful signals", style = MaterialTheme.typography.titleMedium)
                    InsightRow("Largest active balance", largestOutstanding?.person?.name ?: "No balances", largestOutstanding?.let { MoneyUtils.formatAmount(abs(it.netBalanceWithMePaise), currency) } ?: "—")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    InsightRow("Largest recorded move", largestTransaction?.category ?: "No transactions", largestTransaction?.let { MoneyUtils.formatAmount(it.amountPaise, currency) } ?: "—")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    InsightRow("Average transaction", "${filtered.size} records in ${range.label}", MoneyUtils.formatAmount(average, currency))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    InsightRow("Recovered so far", "Repayments & settlements", MoneyUtils.formatAmount(snapshot.totalReturnedToMePaise, currency))
                }
            }
        }

        if (categoryTotals.isNotEmpty()) {
            item {
                LedgerCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("By category", style = MaterialTheme.typography.titleMedium)
                        val totalSum = categoryTotals.sumOf { it.value }.coerceAtLeast(1L)
                        val max = categoryTotals.maxOf { it.value }.coerceAtLeast(1L)
                        categoryTotals.forEach { (label, amount) ->
                            val pct = ((amount * 100) / totalSum).toInt()
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("$label · $pct%", style = MaterialTheme.typography.bodyMedium)
                                    Text(MoneyUtils.formatAmount(amount, currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { amount.toFloat() / max.toFloat() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Based on saved records only. Account transfers are excluded from interpersonal balance totals.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChartLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun <T> AnalyticsFilterChip(
    label: String,
    options: List<Pair<String, T>>,
    selected: T?,
    onSelect: (T?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.second == selected }?.first
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = true },
            label = { Text(selectedLabel ?: label) }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("All $label") }, onClick = { onSelect(null); expanded = false })
            options.forEach { (optionLabel, value) ->
                DropdownMenuItem(text = { Text(optionLabel) }, onClick = { onSelect(value); expanded = false })
            }
        }
    }
}

@Composable
private fun InsightRow(title: String, detail: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MonthlyBarChart(flows: List<MonthlyFlow>) {
    val maxValue = flows.maxOfOrNull { maxOf(it.moneyGivenPaise, it.moneyReceivedPaise) }?.coerceAtLeast(1L) ?: 1L
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val count = flows.size
        val groupWidth = size.width / count
        val barWidth = (groupWidth * 0.28f).coerceIn(4f, 20f)
        val usableHeight = size.height - 16f

        listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
            val y = usableHeight * (1f - frac)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        drawLine(gridColor, Offset(0f, usableHeight), Offset(size.width, usableHeight), strokeWidth = 1.5f)

        flows.forEachIndexed { index, flow ->
            val center = groupWidth * (index + 0.5f)
            val givenHeight = usableHeight * flow.moneyGivenPaise.toFloat() / maxValue.toFloat()
            val receivedHeight = usableHeight * flow.moneyReceivedPaise.toFloat() / maxValue.toFloat()
            drawRoundRect(
                color = primary,
                topLeft = Offset(center - barWidth - 2f, usableHeight - givenHeight),
                size = Size(barWidth, givenHeight.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = secondary,
                topLeft = Offset(center + 2f, usableHeight - receivedHeight),
                size = Size(barWidth, receivedHeight.coerceAtLeast(2f)),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(flows.firstOrNull()?.let { YearMonth.of(it.year, it.month).month.name.take(3) } ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (flows.size > 2) YearMonth.of(flows[flows.size / 2].year, flows[flows.size / 2].month).month.name.take(3) else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(flows.lastOrNull()?.let { YearMonth.of(it.year, it.month).month.name.take(3) } ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
