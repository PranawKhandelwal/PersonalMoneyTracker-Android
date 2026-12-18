package com.personalmoneytracker.ui.screens

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.personalmoneytracker.data.local.Plan
import com.personalmoneytracker.domain.model.*
import com.personalmoneytracker.domain.settlement.Overview
import com.personalmoneytracker.domain.util.*
import com.personalmoneytracker.ui.viewmodel.LedgerUiState
import java.time.*
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

private val sections = listOf("Activity", "People", "Spending", "Upcoming", "Plans", "Accounts", "Recent")
private val ink = Color(0xff10372F)
private val lime = Color(0xffDEFA85)

@Composable
private fun Tool(icon: ImageVector, title: String, action: () -> Unit) {
    IconButton(onClick = action) { Icon(icon, title, Modifier.size(21.dp)) }
}

@Composable
private fun Entry(label: String, value: String, note: String = "", action: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (action != null) Modifier.clickable { action() } else Modifier)
        .padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, fontWeight = FontWeight.SemiBold, modifier = Modifier.widthIn(max = 180.dp))
    }
}

@Composable
fun DashboardScreen(state: LedgerUiState, plans: List<Plan>, open: (String) -> Unit,
    onToggleHideBalances: () -> Unit, onAddTransactionClick: () -> Unit) {
    val settings = state.settings
    val self = state.selfPerson?.id ?: return
    val snapshot = state.financialSnapshot ?: return
    val hidden = settings.hideBalancesOnDashboard
    val prefs = LocalContext.current.getSharedPreferences("overview", Context.MODE_PRIVATE)
    val layout = settings.dashboardLayout
    val prefix = layout.name
    val first = when (layout) {
        DashboardLayout.PROFESSIONAL -> "Accounts"
        DashboardLayout.PERSONAL_LEDGER -> "Recent"
        DashboardLayout.ANALYTICAL -> "Spending"
        DashboardLayout.LIQUID_GLASS -> "Plans"
        else -> "Activity"
    }
    var order by remember(prefix) { mutableStateOf((prefs.getString(prefix, null)?.split("|").orEmpty() + first + sections).distinct().filter { it in sections }) }
    var disabled by remember(prefix) { mutableStateOf(prefs.getStringSet(prefix+"off", emptySet()).orEmpty().toSet()) }
    var small by remember(prefix) { mutableStateOf(prefs.getStringSet(prefix+"small", if (layout == DashboardLayout.MINIMAL) sections.toSet() else emptySet()).orEmpty().toSet()) }
    var editing by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60000); now = System.currentTimeMillis() } }
    val current = YearMonth.from(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
    var offset by remember { mutableIntStateOf(prefs.getInt("offset", 0)) }
    val month = current.minusMonths(offset.toLong())
    val data by produceState<Overview?>(null, self, state.allTransactions, state.accounts, month, now) {
        value = withContext(Dispatchers.Default) { Overview(self, state.allTransactions, state.accounts, month, now) }
    }
    val pending by produceState<List<com.personalmoneytracker.domain.settlement.Outstanding>>(emptyList(), self, state.allTransactions, now) {
        value = withContext(Dispatchers.Default) {
            com.personalmoneytracker.domain.settlement.Obligations.open(self, state.allTransactions, now)
                .filter { it.entry.reminderMillis != null }.sortedBy { it.entry.reminderMillis }
        }
    }
    val info = data
    if (info == null || month != info.month) { LinearProgressIndicator(Modifier.fillMaxWidth()); return }
    fun money(amount: Long) = if (hidden) "••••" else MoneyUtils.formatAmount(amount, settings.currency)
    val type = MaterialTheme.typography
    val palette = MaterialTheme.colorScheme
    val accent = Color(0xff000000L or settings.display.accent.toLong(16))
    val wide = LocalConfiguration.current.screenWidthDp >= 800
    val dark = com.personalmoneytracker.ui.theme.LocalFinanceColors.current.isDark
    val heroStart = if (dark) ink else lerp(Color.White, accent, .13f)
    val heroEnd = if (dark) lerp(ink, accent, .2f) else lerp(lime, accent, .15f)
    val heroInk = if (dark) Color.White else ink
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val people = remember(state.allPeople) { state.allPeople.associateBy { it.id } }
    fun enabled(s: String) = when (s) {
        "Recent" -> settings.showDashboardRecent
        "Activity" -> settings.showDashboardCharts
        "Spending" -> settings.showDashboardStatistics
        else -> true
    }
    if (editing) AlertDialog(onDismissRequest = { editing = false }, title = { Text("Edit overview") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Pin a section to the top or switch between short and full views.", style = type.bodySmall)
                order.forEachIndexed { i, s ->
                    if (enabled(s)) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(s !in disabled, {
                            disabled = if (it) disabled - s else disabled + s
                            prefs.edit().putStringSet(prefix+"off", disabled).apply()
                        })
                        Text(s, Modifier.weight(1f), style = type.bodySmall)
                        fun move(to: Int) {
                            order = order.toMutableList().apply { removeAt(i); add(to, s) }
                            prefs.edit().putString(prefix, order.joinToString("|")).apply()
                        }
                        Tool(Icons.Default.PushPin, "Pin $s") { move(0) }
                        Tool(Icons.Default.KeyboardArrowUp, "Move $s up") { move(if (i == 0) order.lastIndex else i-1) }
                        Tool(if (s in small) Icons.Default.UnfoldMore else Icons.Default.UnfoldLess, "Resize $s") {
                            small = if (s in small) small - s else small + s
                            prefs.edit().putStringSet(prefix+"small", small).apply()
                        }
                    }
                }
                TextButton(onClick = { prefs.edit().putInt("offset", offset).apply(); editing = false }) {
                    Text(if (offset == 0) "Start on this month" else "Start $offset month(s) back")
                }
            }
        }, confirmButton = { TextButton(onClick = { editing = false }) { Text("Done") } })
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (wide) 2 else 1),
        horizontalArrangement = Arrangement.spacedBy(26.dp),
        contentPadding = PaddingValues(20.dp, 14.dp, 20.dp, 144.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Overview", Modifier.weight(1f), style = type.headlineMedium, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
                Tool(Icons.Default.Tune, "Edit overview") { editing = true }
                Tool(Icons.Default.Settings, "Settings") { open("settings") }
            }
        }
        item {
            Surface(modifier = Modifier.padding(top = 12.dp), shape = RoundedCornerShape(28.dp), color = heroStart, contentColor = heroInk) {
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(heroStart, heroEnd))).drawWithCache {
                    val fan = Path()
                    val w = size.width
                    val h = size.height
                    repeat(34) { n ->
                        val t = n / 33f
                        fan.moveTo(w * (.38f + t * .64f), h * 1.14f)
                        fan.cubicTo(w * (.54f + t * .59f), h * (.3f - t * .35f),
                            w * (.98f - t * .4f), h * (1.3f - t * .88f), w * 1.15f, h * (.44f - t * .69f))
                    }
                    onDrawBehind { drawPath(fan, heroInk.copy(.13f), style = Stroke(.8.dp.toPx())) }
                }.padding(horizontal = 19.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Available now", Modifier.weight(1f), color = heroInk, style = type.titleMedium)
                        Tool(if (hidden) Icons.Default.Visibility else Icons.Default.VisibilityOff, "Toggle balances", onToggleHideBalances)
                    }
                    if (hidden || settings.display.reduceMotion) {
                        Text(money(info.available), fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1.5).sp)
                    } else {
                        AnimatedContent(info.available, label = "Available balance", transitionSpec = {
                            (fadeIn() + slideInVertically { it / 4 }) togetherWith fadeOut()
                        }) { amount ->
                            Text(money(amount), fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium, letterSpacing = (-1.5).sp)
                        }
                    }
                    Text("Across accounts and unassigned entries", style = type.bodySmall, color = heroInk.copy(.82f))
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = {
                            if (settings.display.haptics) feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            onAddTransactionClick()
                        }, colors = ButtonDefaults.buttonColors(heroInk, heroStart)) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Text(" Entry") }
                        TextButton(onClick = { open("accounts") }) { Text("Accounts", color = heroInk); Icon(Icons.Default.ArrowOutward, null, Modifier.size(15.dp), tint = heroInk) }
                        TextButton(onClick = { open("planning") }) { Text("Plan", color = heroInk) }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), style = type.titleLarge, fontWeight = FontWeight.SemiBold)
                Tool(Icons.Default.KeyboardArrowLeft, "Previous month") { offset++ }
                IconButton(onClick = { offset-- }, enabled = offset > 0) { Icon(Icons.Default.KeyboardArrowRight, "Next month") }
            }
            if (wide && !hidden && settings.showDashboardCharts) DailyChart(info, settings.currency, 74)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Received" to info.received, "Spent" to info.earnings.spending, "Net flow" to info.received - info.paid).forEach { (label, amount) ->
                    Column(Modifier.weight(1f)) {
                        Text(label, style = type.labelMedium, color = palette.onSurfaceVariant)
                        Text(money(amount), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        }
        items(order.filter { it !in disabled && enabled(it) }, key = { it }) { section ->
            val compact = section in small
            val limit = if (compact) 1 else 4
            val route = when (section) {
                "Activity", "Spending" -> "analytics"
                "People" -> "people"
                "Upcoming" -> "recurring"
                "Plans" -> "planning"
                "Accounts" -> "accounts"
                else -> "transactions"
            }
            Column((if (settings.display.reduceMotion) Modifier else Modifier.animateItem()).padding(top = 22.dp)) {
                HorizontalDivider(color = palette.outlineVariant)
                Row(Modifier.fillMaxWidth().clickable { open(route) }.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(section, Modifier.weight(1f), style = type.titleLarge, fontWeight = FontWeight.Medium)
                    Icon(Icons.Default.ArrowOutward, "Open $section", Modifier.size(18.dp))
                }
                when (section) {
                    "Activity" -> {
                        val earned = info.earnings
                        Entry("Income", money(earned.income), "Excludes repayments")
                        Entry("Saved", money(earned.saved), if (hidden) "" else earned.savingsPercent?.let { "$it% of income" }.orEmpty())
                        if (!wide && !compact && !hidden) DailyChart(info, settings.currency, 112)
                    }
                    "People" -> {
                        Entry("To receive", money(snapshot.outstandingReceivablesPaise), "Lent  " + money(snapshot.totalMoneyLentPaise))
                        Entry("To pay", money(snapshot.outstandingPayablesPaise), "Borrowed  " + money(snapshot.totalMoneyBorrowedPaise))
                        if (!compact) {
                            state.dashboardSummary?.peopleSummaries?.filter { it.netBalanceWithMePaise != 0L }?.take(3)?.forEach { p ->
                                Entry(p.person.name, money(p.netBalanceWithMePaise), if (p.netBalanceWithMePaise > 0) "Owes you" else "You owe") { open("person_detail/" + p.person.id) }
                            }
                            TextButton(onClick = { open("final_settlement") }) { Text("Review settlements") }
                        }
                    }
                    "Spending" -> {
                        val delta = info.earnings.spending - info.previous.spending
                        Entry("Compared with last month", money(delta), "Previous full month  " + money(info.previous.spending))
                        if (info.categories.isEmpty()) Text("No net spending this month.")
                        info.categories.take(limit).forEachIndexed { i, category ->
                            Entry(category.key, money(category.value), if (i == 0) "Highest spending" else "")
                        }
                    }
                    "Upcoming" -> {
                        val schedules = state.recurringTemplates.filter { it.isActive }.sortedBy { it.nextDueAt }
                        pending.take(limit).forEach { debt ->
                            val due = requireNotNull(debt.entry.reminderMillis)
                            val personId = if (debt.entry.paidBy(self)) debt.entry.toPersonId else debt.entry.fromPersonId
                            val label = people[personId]?.name ?: "Repayment"
                            val status = if (DateUtils.toLocalDate(due) < java.time.LocalDate.now()) "Overdue" else "Due"
                            Entry(label, money(debt.remaining), status + " · " + DateUtils.formatDate(due)) { open("person_detail/" + personId) }
                        }
                        if (schedules.isEmpty() && pending.isEmpty()) Entry("Set up a schedule", "＋", "Rent, income or repayments") { open(route) }
                        schedules.take(limit).forEach { t ->
                            Entry(t.label, money(t.amountPaise), (if (t.nextDueAt < now) "Due · " else "") + DateUtils.formatDate(t.nextDueAt)) { open(route) }
                        }
                    }
                    "Plans" -> {
                        if (plans.isEmpty()) Entry("Create a budget or goal", "＋") { open(route) }
                        plans.take(limit).forEach { plan ->
                            val progress by produceState<Long?>(null, plan, state.allTransactions, self) {
                                value = withContext(Dispatchers.Default) { plan.progress(self, state.allTransactions) }
                            }
                            val used = progress
                            if (used != null) {
                                Entry(plan.name, money(used) + " / " + money(plan.target),
                                    if (hidden) "" else if (plan.goal) {
                                        if (used >= plan.target) "Goal reached" else "Saved"
                                    } else if (used > plan.target) "Over budget" else "Spent") { open(route) }
                            }
                        }
                    }
                    "Accounts" -> {
                        if (state.accountBalances.isEmpty()) Entry("Add an account", "＋", "Cash, bank or wallet") { open(route) }
                        state.accountBalances.take(limit).forEach { b ->
                            Entry(b.account.name, money(b.currentBalancePaise), b.account.type) { open(route) }
                        }
                    }
                    "Recent" -> {
                        if (info.records.isEmpty()) Entry("No entries this month", "＋", "Record your first transaction") { onAddTransactionClick() }
                        info.records.take(limit).forEach { tx ->
                            val incoming = tx.receivedBy(self)
                            val other = if (tx.standalone) null else people[if (incoming) tx.fromPersonId else tx.toPersonId]
                            Entry(tx.title ?: tx.description?.takeIf { it.isNotBlank() } ?: other?.name ?: tx.transactionType.label,
                                if (settings.hideAmountsInRecents || hidden) "••••" else money(if (incoming) tx.amountPaise else -tx.amountPaise),
                                tx.transactionType.label + " · " + DateUtils.formatDate(tx.dateMillis)) { open(route) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyChart(info: Overview, currency: CurrencyOption, height: Int) {
    val peak = info.daily.maxOf { maxOf(it.income, it.spending, -it.spending, 1L) }
    var day by remember(info.month) { mutableIntStateOf(info.busiest ?: 1) }
    val palette = MaterialTheme.colorScheme
    val selected = info.daily[day-1]
    val income = palette.primary
    val expense = palette.tertiary
    Row(Modifier.fillMaxWidth().height(height.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        info.daily.forEachIndexed { i, value ->
            Column(Modifier.weight(1f).fillMaxHeight().background(if (i+1 == day) palette.primaryContainer else palette.surfaceVariant.copy(.6f), RoundedCornerShape(5.dp))
                .clickable { day = i+1 }, verticalArrangement = Arrangement.Center) {
                Box(Modifier.height((height/2-1).dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(value.income.toFloat() / peak).background(income, RoundedCornerShape(4.dp)))
                }
                Spacer(Modifier.height(2.dp))
                Box(Modifier.height((height/2-1).dp).fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight(kotlin.math.abs(value.spending.toFloat()) / peak).background(if (value.spending < 0L) income else expense, RoundedCornerShape(4.dp)))
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    if (info.records.isEmpty()) {
        Text("Your daily activity will appear here.", style = MaterialTheme.typography.bodySmall)
    } else {
        val date = info.month.atDay(day).format(DateTimeFormatter.ofPattern("d MMM"))
        Text(date + (if (day == info.busiest) " · Busiest day" else "") + "   ↑ " + MoneyUtils.formatAmount(selected.income, currency) +
            "    ↓ " + MoneyUtils.formatAmount(selected.spending, currency), style = MaterialTheme.typography.bodySmall)
    }
}
