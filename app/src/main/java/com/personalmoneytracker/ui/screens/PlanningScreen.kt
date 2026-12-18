package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.data.local.Plan
import com.personalmoneytracker.domain.model.*
import com.personalmoneytracker.domain.util.MoneyUtils
import java.time.LocalDate
import java.util.UUID
import java.math.RoundingMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlanningScreen(plans: List<Plan>, rows: List<LedgerTransaction>, self: Long, currency: CurrencyOption, change: (Plan, Boolean) -> Unit) {
    val today = LocalDate.now()
    var draft by remember { mutableStateOf<Plan?>(null) }
    var deleting by remember { mutableStateOf<Plan?>(null) }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    fun money(value: Long) = MoneyUtils.formatAmount(value, currency)
    val totals by produceState<Map<String, Long>>(emptyMap(), plans, rows, self) {
        value = withContext(Dispatchers.Default) { plans.associate { it.id to it.progress(self, rows) } }
    }
    LazyColumn(contentPadding = PaddingValues(22.dp, 24.dp, 22.dp, 140.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Text("Planning", style = type.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(false, true).forEach { goal ->
                    FilledTonalButton(onClick = {
                        draft = Plan(UUID.randomUUID().toString(), "New", goal, "", 1, 0,
                            (if (goal) today else today.withDayOfMonth(1)).toEpochDay(),
                            (if (goal) today.plusMonths(6) else today.withDayOfMonth(today.lengthOfMonth())).toEpochDay())
                    }, modifier = Modifier.weight(1f)) { Text(if (goal) "+ Savings goal" else "+ Budget") }
                }
            }
        }
        if (plans.isEmpty()) item {
            Text("Set a limit for this month or choose a date to reach a savings goal.", style = type.titleMedium)
            Text("Budgets follow recorded expenses and purchase refunds. Update savings manually as you set money aside.", color = colors.onSurfaceVariant)
        }
        items(plans, key = { it.id }) { p ->
            val used = totals[p.id] ?: return@items
            val percent = used.toBigDecimal().movePointRight(2).divide(p.target.toBigDecimal(), 0, RoundingMode.DOWN)
            val left = p.target.toBigInteger() - used.toBigInteger()
            val warning = !p.goal && percent >= 80.toBigDecimal()
            val accent = if (warning) colors.error else colors.primary
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider()
                Text(if (p.goal) "Savings  ·  By " + LocalDate.ofEpochDay(p.endDay) else
                    p.category.ifBlank { "All spending" } + "  ·  " + LocalDate.ofEpochDay(p.startDay) + " – " + LocalDate.ofEpochDay(p.endDay),
                    style = type.labelMedium, color = colors.onSurfaceVariant)
                Text(p.name, style = type.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(money(used) + " of " + money(p.target) + "   ·   " + percent + "%", style = type.titleMedium)
                LinearProgressIndicator(progress = { percent.toFloat().coerceIn(0f, 100f) / 100f },
                    modifier = Modifier.fillMaxWidth().height(9.dp), color = accent)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(when {
                        p.goal && left.signum() <= 0 -> "Goal reached"
                        left.signum() < 0 -> money(left.abs().longValueExact()) + " over budget"
                        left.signum() == 0 -> "Limit reached"
                        else -> (if (warning) "Near limit · " else "") + money(left.longValueExact()) + " left"
                    }, Modifier.weight(1f), color = accent)
                    TextButton(onClick = { draft = p }) { Text("Edit") }
                    TextButton(onClick = { deleting = p }) { Text("Delete") }
                }
            }
        }
    }
    deleting?.let { plan ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete " + plan.name + "?") },
            text = { Text("All recorded transactions will stay in your ledger.") },
            confirmButton = { TextButton(onClick = { change(plan, true); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } })
    }
    draft?.let { p ->
        val fresh = plans.none { it.id == p.id }
        var name by remember { mutableStateOf(if (fresh) "" else p.name) }
        var category by remember { mutableStateOf(p.category) }
        var target by remember { mutableStateOf(if (fresh) "" else MoneyUtils.paiseToPlainString(p.target)) }
        var saved by remember { mutableStateOf(MoneyUtils.paiseToPlainString(p.saved)) }
        var start by remember { mutableStateOf(LocalDate.ofEpochDay(p.startDay).toString()) }
        var end by remember { mutableStateOf(LocalDate.ofEpochDay(p.endDay).toString()) }
        val updated = runCatching {
            p.copy(name = name.trim(), category = category.trim(), target = requireNotNull(MoneyUtils.parseToPaise(target)),
                saved = if (saved.matches(Regex("0+([.]0{1,2})?"))) 0L else requireNotNull(MoneyUtils.parseToPaise(saved)),
                startDay = LocalDate.parse(start).toEpochDay(), endDay = LocalDate.parse(end).toEpochDay())
        }.getOrNull()
        AlertDialog(onDismissRequest = { draft = null }, title = { Text(if (p.goal) "Savings goal" else "Budget") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(target, { target = it }, label = { Text(if (p.goal) "Target" else "Spending limit") }, singleLine = true)
                    if (p.goal) {
                        OutlinedTextField(saved, { saved = it }, label = { Text("Saved so far") }, singleLine = true)
                        Text("Updating savings leaves account balances unchanged.", style = type.bodySmall)
                    } else {
                        OutlinedTextField(category, { category = it }, label = { Text("Category or blank for all") }, singleLine = true)
                        OutlinedTextField(start, { start = it }, label = { Text("Start · YYYY-MM-DD") }, singleLine = true)
                    }
                    OutlinedTextField(end, { end = it }, label = { Text("End · YYYY-MM-DD") }, singleLine = true)
                    if (updated == null && name.isNotBlank() && target.isNotBlank()) Text("Check amounts and date order.", color = colors.error)
                }
            },
            confirmButton = { Button(enabled = updated != null, onClick = { updated?.let { change(it, false); draft = null } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { draft = null }) { Text("Cancel") } })
    }
}
