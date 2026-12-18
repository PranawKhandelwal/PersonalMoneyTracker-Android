package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.*
import com.personalmoneytracker.domain.settlement.*
import com.personalmoneytracker.domain.util.MoneyUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

private enum class Window(val title: String) {
    MONTH("This month"), LAST("Last month"), QUARTER("90 days"), YEAR("This year"), ALL("All"), CUSTOM("Custom")
}

@Composable
fun AnalyticsScreen(snapshot: FinancialSnapshot, summary: DashboardSummary, transactions: List<LedgerTransaction>,
    currency: CurrencyOption, people: List<Person>, accounts: List<Account>, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    var range by remember { mutableStateOf(Window.MONTH) }
    var period by remember { mutableStateOf(PeriodUnit.DAY) }
    var custom by remember { mutableStateOf(today.withDayOfMonth(1) to today) }
    var picker by remember { mutableStateOf(false) }
    var person by remember { mutableStateOf<Long?>(null) }
    var category by remember { mutableStateOf<String?>(null) }
    var account by remember { mutableStateOf<Long?>(null) }
    var kind by remember { mutableStateOf<TransactionType?>(null) }
    var dimension by remember { mutableIntStateOf(0) }
    val self = summary.selfPerson.id
    val categories = remember(transactions) { transactions.filter { it.voidedAt == null }
        .map { it.category?.trim()?.takeIf(String::isNotEmpty) ?: "Uncategorized" }.distinct().sorted() }
    val filter = listOf(person, category, account, kind, period, range, custom, today, self)
    val report by key(filter) {
        produceState<Analytics?>(null, transactions, accounts) {
            val selectedPerson = person
            val selectedCategory = category
            val selectedAccount = account
            val selectedKind = kind
            val interval = period
            val choice = range
            val dates = custom
            value = withContext(Dispatchers.Default) {
                val rows = transactions.filter {
                    (selectedPerson == null || it.fromPersonId == selectedPerson || it.toPersonId == selectedPerson) &&
                        (selectedCategory == null || (it.category?.trim()?.takeIf(String::isNotEmpty) ?: "Uncategorized") == selectedCategory) &&
                        (selectedAccount == null || it.accountId == selectedAccount) &&
                        (selectedKind == null || it.transactionType == selectedKind)
                }
                val first = today.withDayOfMonth(1)
                val (start,end) = when (choice) {
                    Window.MONTH -> first to today
                    Window.LAST -> first.minusMonths(1) to first.minusDays(1)
                    Window.QUARTER -> today.minusDays(89) to today
                    Window.YEAR -> today.withDayOfYear(1) to today
                    Window.ALL -> (rows.filter { it.voidedAt == null && (it.fromPersonId == self || it.toPersonId == self) }
                        .minOfOrNull { com.personalmoneytracker.domain.util.DateUtils.toLocalDate(it.dateMillis) }?.coerceAtMost(today) ?: today) to today
                    Window.CUSTOM -> dates
                }
                Analytics(self,rows,start,end,interval,accounts.associate { it.id to it.name })
            }
        }
    }
    if (picker) {
        var start by remember { mutableStateOf(custom.first.toString()) }
        var end by remember { mutableStateOf(custom.second.toString()) }
        val valid = runCatching { LocalDate.parse(start) to LocalDate.parse(end) }.getOrNull()?.takeIf {
            it.first.year >= 1900 && it.first <= it.second && it.second <= today
        }
        AlertDialog(onDismissRequest = { picker = false }, title = { Text("Choose dates") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(start, { start = it }, label = { Text("From · YYYY-MM-DD") }, singleLine = true)
                OutlinedTextField(end, { end = it }, label = { Text("Through · YYYY-MM-DD") }, singleLine = true)
                if (valid == null) Text("Use dates in order, through today.", color = MaterialTheme.colorScheme.error)
            } },
            confirmButton = { Button(enabled = valid != null, onClick = {
                valid?.let { custom = it; range = Window.CUSTOM; picker = false }
            }) { Text("Apply") } }, dismissButton = { TextButton(onClick = { picker = false }) { Text("Cancel") } })
    }
    val data = report
    fun money(n: Long) = MoneyUtils.formatAmount(n, currency)
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp,20.dp,20.dp,145.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Analytics", style = type.headlineLarge, fontWeight = FontWeight.SemiBold)
            Choices {
                Window.entries.forEach { option ->
                    FilterChip(range == option, {
                        if (option == Window.CUSTOM) picker = true else {
                            range = option
                            period = when (option) {
                                Window.ALL, Window.YEAR -> PeriodUnit.MONTH
                                Window.QUARTER -> PeriodUnit.WEEK
                                else -> PeriodUnit.DAY
                            }
                        }
                    }, label = { Text(option.title) })
                }
            }
            Choices {
                AnalyticsFilterChip("People", people.filterNot { it.isSelf }.map { it.name to it.id }, person) { person = it }
                AnalyticsFilterChip("Categories", categories.map { it to it }, category) { category = it }
                AnalyticsFilterChip("Accounts", accounts.map { it.name to it.id }, account) { account = it }
                AnalyticsFilterChip("Type", TransactionType.entries.map { it.label to it }, kind) { kind = it }
            }
        }
        if (data == null) {
            item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            return@LazyColumn
        }
        item {
            Text(data.start.toString() + " – " + data.end + "   ·   " + data.count + " entries", style = type.labelMedium)
            Text("Net spending", color = colors.onSurfaceVariant)
            Text(money(data.total.spending), style = type.displaySmall, fontWeight = FontWeight.SemiBold)
            val comparison = data.previousStart.toString() + " – " + data.start.minusDays(1)
            val growth = data.growth()
            if (range != Window.ALL) Text(when {
                growth == null -> "Previous spending " + money(data.previous.spending)
                growth.signum() == 0 -> "Spending unchanged"
                else -> growth.abs().toString() + (if (growth.signum() > 0) "% higher" else "% lower")
            } + "  ·  " + comparison, style = type.bodySmall)
            if (data.count == 0) Text("No posted entries match these filters.")
            Choices {
                PeriodUnit.entries.forEach { unit -> FilterChip(period == unit, { period = unit }, label = { Text(unit.label) }) }
            }
            Trend(data, currency)
            Stat("Income", money(data.total.income))
            Stat("Savings", money(data.total.savings))
            Stat("Net cash flow", money(data.total.cashFlow))
            Stat("Average per day", money(data.dailyAverage))
            Stat("Average per calendar month", money(data.monthlyAverage))
            Text("Averages include quiet days and partial months. Cash flow includes loans and repayments. Savings use income minus net spending.", style = type.bodySmall)
        }
        item {
            HorizontalDivider()
            Text("Spending breakdown", style = type.titleLarge, modifier = Modifier.padding(top = 16.dp))
            Choices {
                listOf("Category", "Method", "Account").forEachIndexed { i, title ->
                    FilterChip(i == dimension, { dimension = i }, label = { Text(title) })
                }
            }
        }
        val distribution = listOf(data.categories, data.methods, data.accounts)[dimension]
        if (distribution.isEmpty()) item { Text("No net purchases in this period.") }
        val peak = distribution.values.maxOfOrNull { it.toBigDecimal().abs() } ?: 1.toBigDecimal()
        items(distribution.entries.toList(), key = { it.key }) { (name, amount) ->
            Column {
                Stat(name, money(amount))
                LinearProgressIndicator(progress = { amount.toBigDecimal().abs().toFloat() / peak.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(6.dp), color = if (amount < 0) colors.tertiary else colors.primary)
                if (dimension == 0 && range != Window.ALL) data.previousCategories[name]?.let { prior ->
                    data.growth(amount, prior)?.let { Text(it.toString() + "% change from previous period", style = type.bodySmall) }
                }
            }
        }
        item {
            HorizontalDivider()
            Text("Open balances today", style = type.titleLarge, modifier = Modifier.padding(top = 16.dp))
            Stat("Due from " + summary.peopleSummaries.count { it.netBalanceWithMePaise > 0 } + " people", money(snapshot.outstandingReceivablesPaise))
            Stat("You owe", money(snapshot.outstandingPayablesPaise))
        }
    }
}

@Composable
private fun Choices(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun Stat(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Trend(data: Analytics, currency: CurrencyOption) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    var selected by remember(data) { mutableIntStateOf(data.size-1) }
    var mode by remember { mutableIntStateOf(0) }
    fun values(point: PeriodAmounts) = when (mode) {
        0 -> listOf(point.income, point.spending)
        1 -> listOf(point.savings)
        else -> listOf(point.cashFlow)
    }
    val (top, bottom) = remember(data, mode) {
        val amounts = data.buckets.values.flatMap { values(it) }
        (amounts.maxOrNull() ?: 0L).coerceAtLeast(0).toFloat() to
            -(amounts.minOrNull() ?: 0L).coerceAtMost(0).toFloat()
    }
    val span = (top + bottom).coerceAtLeast(1f)
    val above = if (top + bottom == 0f) 100f else 100f * top / span
    val formatter = remember(data.period) { DateTimeFormatter.ofPattern(when (data.period) {
        PeriodUnit.YEAR -> "yyyy"
        PeriodUnit.MONTH -> "MMM yy"
        else -> "d MMM"
    }) }
    val state = rememberLazyListState()
    LaunchedEffect(data) { state.scrollToItem(data.size-1) }
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceVariant.copy(alpha = .55f)) {
        Column(Modifier.padding(16.dp)) {
            Choices {
                listOf("Income & spending","Savings","Cash flow").forEachIndexed { i, name ->
                    FilterChip(mode == i, { mode = i }, label = { Text(name) })
                }
            }
            Text("Select a column to inspect the period", style = type.bodySmall)
            LazyRow(state = state, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                items(data.size) { index ->
                    val point = data.at(index)
                    val label = data.date(index).coerceAtLeast(data.start).format(formatter)
                    Column(Modifier.width(66.dp).background(if (index == selected) colors.surface else Color.Transparent,
                        RoundedCornerShape(14.dp)).clickable { selected = index }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(102.dp).fillMaxWidth()) {
                            HorizontalDivider(Modifier.offset(y = above.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                                values(point).forEachIndexed { series, n ->
                                    val length = 100f * kotlin.math.abs(n.toFloat()) / span
                                    val tint = if (series == 1) colors.tertiary else colors.primary
                                    Box(Modifier.width(12.dp)
                                        .offset(y = (if (n > 0) above - length else above).dp)
                                        .height(length.dp).background(tint, RoundedCornerShape(5.dp)))
                                }
                            }
                        }
                        Text(label, style = type.labelSmall)
                    }
                }
            }
            val point = data.at(selected)
            val from = maxOf(data.start, data.date(selected))
            val to = minOf(data.end, data.date(selected+1).minusDays(1))
            Text(if (from == to) from.toString() else from.toString() + " – " + to, style = type.labelLarge)
            Text("Income  " + MoneyUtils.formatAmount(point.income, currency), color = colors.primary)
            Text("Spending  " + MoneyUtils.formatAmount(point.spending, currency), color = colors.tertiary)
            Stat("Saved", MoneyUtils.formatAmount(point.savings,currency))
            Stat("Cash flow", MoneyUtils.formatAmount(point.cashFlow,currency))
        }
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
