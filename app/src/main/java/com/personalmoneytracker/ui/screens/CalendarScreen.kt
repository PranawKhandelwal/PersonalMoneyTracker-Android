package com.personalmoneytracker.ui.screens

import com.personalmoneytracker.domain.util.occurrences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.settlement.FinancialCalculator
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.ScreenHeader
import com.personalmoneytracker.ui.components.SectionHeader
import com.personalmoneytracker.ui.theme.LocalFinanceColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarScreen(
    plans: List<com.personalmoneytracker.data.local.Plan>,
    schedules: List<com.personalmoneytracker.domain.model.RecurringTransactionTemplate>,
    people: List<Person>,
    transactions: List<LedgerTransaction>,
    selfId: Long,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    val finance = LocalFinanceColors.current
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val peopleById = remember(people) { people.associateBy { it.id } }
    val byDate = remember(transactions) {
        FinancialCalculator.active(transactions).groupBy { DateUtils.toLocalDate(it.dateMillis) }
    }
    val events = remember(visibleMonth, plans, schedules, transactions, currency, selfId) {
        buildList<Pair<LocalDate, String>> {
            schedules.forEach { schedule ->
                schedule.occurrences(visibleMonth).forEach { day ->
                    add(day to (schedule.transactionType.label + " · " + schedule.label + " · " + MoneyUtils.formatAmount(schedule.amountPaise, currency)))
                }
            }
            plans.forEach { plan ->
                add(LocalDate.ofEpochDay(plan.endDay) to ((if (plan.goal) "Savings target · " else "Budget ends · ") + plan.name))
            }
            com.personalmoneytracker.domain.settlement.Obligations.open(selfId, transactions, System.currentTimeMillis()).forEach { pending ->
                val tx = pending.entry
                tx.reminderMillis?.let { due ->
                    add(DateUtils.toLocalDate(due) to ("Reminder · " + (tx.description ?: tx.transactionType.label) + " · " + MoneyUtils.formatAmount(pending.remaining, currency)))
                }
            }
        }.groupBy({ it.first }, { it.second })
    }
    val monthTransactions = remember(byDate, visibleMonth) { byDate.filterKeys { YearMonth.from(it) == visibleMonth } }
    val firstOffset = visibleMonth.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells = List(firstOffset) { null } + (1..visibleMonth.lengthOfMonth()).map { visibleMonth.atDay(it) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(
                title = "Calendar",
                eyebrow = "Daily ledger",
                subtitle = "${monthTransactions.values.sumOf { it.size }} moves in ${visibleMonth.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
            )
        }

        item {
            LedgerCard {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { visibleMonth = visibleMonth.minusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month")
                        }
                        Text(
                            visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " ${visibleMonth.year}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        IconButton(onClick = { visibleMonth = visibleMonth.plusMonths(1) }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next month")
                        }
                    }

                    Row(Modifier.fillMaxWidth()) {
                        DayOfWeek.entries.forEach { day ->
                            Text(
                                day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    cells.chunked(7).forEach { week ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(Modifier.weight(1f).height(46.dp))
                                } else {
                                    val records = monthTransactions[date].orEmpty()
                                    val selected = selectedDate == date
                                    val isToday = date == LocalDate.now()
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedDate = date },
                                        shape = RoundedCornerShape(12.dp),
                                        color = when {
                                            selected -> MaterialTheme.colorScheme.primary
                                            (records.isNotEmpty() || date in events) -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                            else -> Color.Transparent
                                        },
                                        border = if (isToday && !selected) {
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                                        } else null
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                date.dayOfMonth.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if ((records.isNotEmpty() || date in events)) {
                                                Spacer(Modifier.height(2.dp))
                                                Box(
                                                    Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            repeat(7 - week.size) { Spacer(Modifier.weight(1f).height(46.dp)) }
                        }
                    }
                }
            }
        }

        item {
            val records = byDate[selectedDate].orEmpty()
            val outgoing = records.filter { it.paidBy(selfId) }.sumOf { it.amountPaise }
            val incoming = records.filter { it.receivedBy(selfId) }.sumOf { it.amountPaise }
            LedgerCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        DateUtils.formatDate(selectedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("GIVEN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyUtils.formatAmount(outgoing, currency), color = finance.oweText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("RECEIVED", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(MoneyUtils.formatAmount(incoming, currency), color = finance.receiveText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val records = byDate[selectedDate].orEmpty().sortedByDescending { it.createdAt }
        val agenda = events[selectedDate].orEmpty()
        if (agenda.isNotEmpty()) {
            item { SectionHeader(title = "Scheduled", subtitle = "Excluded from posted totals") }
            items(agenda.size) { index -> Text(agenda[index], style = MaterialTheme.typography.bodyMedium) }
        }
        if (records.isEmpty() && agenda.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CalendarToday,
                    title = "Quiet day",
                    body = "No transactions recorded on this date."
                )
            }
        } else if (records.isNotEmpty()) {
            item {
                SectionHeader(title = "Day timeline", subtitle = "${records.size} ${if (records.size == 1) "entry" else "entries"}")
            }
            items(records.size, key = { records[it].id }) { index ->
                val tx = records[index]
                LedgerCard {
                        val from = peopleById[tx.fromPersonId]?.name ?: "Unknown"
                        val to = peopleById[tx.toPersonId]?.name ?: "Unknown"
                        val amountColor = when {
                            tx.paidBy(selfId) -> finance.oweText
                            tx.receivedBy(selfId) -> finance.receiveText
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(if (tx.standalone) tx.externalLabel else "$from → $to", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    tx.description ?: tx.category ?: tx.transactionType.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                MoneyUtils.formatAmount(tx.amountPaise, currency),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = amountColor
                            )
                        }
                        if (index < records.lastIndex) {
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
