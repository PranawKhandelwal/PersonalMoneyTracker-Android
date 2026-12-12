package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalmoneytracker.domain.model.BalanceStatus
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.DashboardSummary
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.PersonSummary
import com.personalmoneytracker.domain.settlement.FinancialCalculator
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.PersonAvatar
import com.personalmoneytracker.ui.components.SectionHeader
import com.personalmoneytracker.ui.components.TransactionRowCard
import com.personalmoneytracker.ui.theme.GlassSurface
import com.personalmoneytracker.ui.theme.LocalFinanceColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun DashboardScreen(
    summary: DashboardSummary?,
    transactions: List<LedgerTransaction>,
    currency: CurrencyOption,
    onOpenFinalSettlement: () -> Unit,
    onOpenPersonDetail: (Long) -> Unit,
    onOpenAllTransactions: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onAddPersonClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAllPeople: () -> Unit = {},
    onToggleHideBalances: (() -> Unit)? = null,
    layout: DashboardLayout = DashboardLayout.APPLE_FINANCE,
    hideBalances: Boolean = false,
    showCharts: Boolean = true,
    showStatistics: Boolean = true,
    showRecent: Boolean = true
) {
    val finance = LocalFinanceColors.current
    val latestActivityByPerson = remember(transactions) {
        buildMap<Long, Long> {
            transactions.forEach { tx ->
                listOf(tx.fromPersonId, tx.toPersonId).forEach { personId ->
                    val previous = get(personId)
                    if (previous == null || tx.dateMillis > previous) put(personId, tx.dateMillis)
                }
            }
        }
    }
    val stalePeople = remember(summary?.peopleSummaries, latestActivityByPerson) {
        val cutoff = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        summary?.peopleSummaries.orEmpty().filter { person ->
            !person.person.isArchived && person.status != BalanceStatus.SETTLED &&
                latestActivityByPerson[person.person.id]?.let { it < cutoff } == true
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DashboardHeader(
                summary = summary,
                hideBalances = hideBalances,
                onToggleHideBalances = onToggleHideBalances,
                onOpenSettings = onOpenSettings
            )
        }

        if (summary == null) {
            item {
                LedgerCard {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Loading your ledger…", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Reading local records stored on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                BalanceHero(
                    summary = summary,
                    currency = currency,
                    hideBalances = hideBalances,
                    showSplitStats = showStatistics && layout != DashboardLayout.MINIMAL && layout != DashboardLayout.PERSONAL_LEDGER,
                    useGlass = layout == DashboardLayout.LIQUID_GLASS,
                    onSettle = onOpenFinalSettlement
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        label = "Add entry",
                        icon = Icons.Default.Add,
                        onClick = onAddTransactionClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = "Add person",
                        icon = Icons.Default.PersonAddAlt1,
                        onClick = onAddPersonClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        label = "Settle up",
                        icon = Icons.Default.Balance,
                        onClick = onOpenFinalSettlement,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (layout == DashboardLayout.PROFESSIONAL && showStatistics) {
                item { DashboardMetricsStrip(summary, currency, hideBalances) }
            }

            if (stalePeople.isNotEmpty() && layout != DashboardLayout.MINIMAL) {
                item {
                    FollowUpBanner(
                        stalePeople = stalePeople,
                        onOpenPerson = onOpenPersonDetail
                    )
                }
            }

            if (layout == DashboardLayout.ANALYTICAL && showCharts) {
                item {
                    InsightsPanel(
                        transactions = transactions,
                        selfId = summary.selfPerson.id,
                        currency = currency,
                        hideBalances = hideBalances,
                        useGlass = false
                    )
                }
            }

            val visiblePeople = summary.peopleSummaries.filterNot { it.person.isArchived }
            val pendingCount = visiblePeople.count { it.status != BalanceStatus.SETTLED }
            val settledCount = visiblePeople.size - pendingCount
            val displayPeople = visiblePeople.take(if (layout == DashboardLayout.MINIMAL) 3 else 5)

            item {
                SectionHeader(
                    title = "People",
                    subtitle = if (visiblePeople.isEmpty()) "Contacts & balances" else "$pendingCount pending · $settledCount settled",
                    actionLabel = if (visiblePeople.isNotEmpty()) "See all" else null,
                    onAction = if (visiblePeople.isNotEmpty()) onOpenAllPeople else null
                )
            }

            if (displayPeople.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.People,
                        title = "Your circle starts here",
                        body = "Add a person and tap Add entry above to record your first balance.",
                        actionLabel = "Add person",
                        onAction = onAddPersonClick
                    )
                }
            } else {
                item {
                    LedgerCard {
                        displayPeople.forEachIndexed { index, personSummary ->
                            val amountColor = when (personSummary.status) {
                                BalanceStatus.THEY_OWE_ME -> finance.receiveText
                                BalanceStatus.I_OWE -> finance.oweText
                                BalanceStatus.SETTLED -> finance.settledText
                            }
                            val statusText = when {
                                personSummary.netBalanceWithMePaise > 0 -> "Owes you"
                                personSummary.netBalanceWithMePaise < 0 -> "You owe"
                                else -> "Settled"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenPersonDetail(personSummary.person.id) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PersonAvatar(personSummary.person.name, Modifier.size(42.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        personSummary.person.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (personSummary.status == BalanceStatus.SETTLED) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            amountColor
                                        }
                                    )
                                }
                                Text(
                                    text = if (hideBalances) "••••••" else MoneyUtils.formatAmount(abs(personSummary.netBalanceWithMePaise), currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = amountColor
                                )
                            }
                            if (index < displayPeople.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 68.dp, end = 14.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    thickness = 0.8.dp
                                )
                            }
                        }
                    }
                }
            }

            if (showCharts && layout != DashboardLayout.MINIMAL && layout != DashboardLayout.PERSONAL_LEDGER && layout != DashboardLayout.ANALYTICAL) {
                item {
                    InsightsPanel(
                        transactions = transactions,
                        selfId = summary.selfPerson.id,
                        currency = currency,
                        hideBalances = hideBalances,
                        useGlass = layout == DashboardLayout.LIQUID_GLASS
                    )
                }
            }

            if (layout == DashboardLayout.PERSONAL_LEDGER) {
                item { PersonalLedgerRegister(summary, transactions, currency, hideBalances) }
            }

            if (showRecent) {
                if (layout != DashboardLayout.PERSONAL_LEDGER) {
                    item {
                        SectionHeader(
                            title = "Latest activity",
                            subtitle = if (summary.recentTransactions.isEmpty()) "No entries yet" else "Recent moves",
                            actionLabel = if (summary.recentTransactions.isNotEmpty()) "See all" else null,
                            onAction = if (summary.recentTransactions.isNotEmpty()) onOpenAllTransactions else null
                        )
                    }
                }

                if (summary.recentTransactions.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = "No moves yet",
                            body = "Payments and paybacks you record will show up here.",
                            actionLabel = "Add entry",
                            onAction = onAddTransactionClick
                        )
                    }
                } else {
                    val recents = summary.recentTransactions.take(if (layout == DashboardLayout.MINIMAL) 4 else 6)
                    item {
                        LedgerCard {
                            recents.forEachIndexed { index, txItem ->
                                TransactionRowCard(
                                    item = txItem,
                                    currency = currency,
                                    hideAmount = hideBalances,
                                    showDivider = index < recents.lastIndex,
                                    onClick = {
                                        val targetId = if (txItem.fromIsSelf) txItem.transaction.toPersonId else txItem.transaction.fromPersonId
                                        if (targetId != summary.selfPerson.id) onOpenPersonDetail(targetId)
                                        else onOpenAllTransactions()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    summary: DashboardSummary?,
    hideBalances: Boolean,
    onToggleHideBalances: (() -> Unit)?,
    onOpenSettings: () -> Unit
) {
    val hour = remember { LocalTime.now().hour }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val firstName = (summary?.selfPerson?.nickname?.takeIf { it.isNotBlank() }
        ?: summary?.selfPerson?.name)?.substringBefore(' ') ?: "there"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                "$greeting, $firstName · ${DateUtils.formatDate(System.currentTimeMillis())}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Ledger",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onToggleHideBalances != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    IconButton(onClick = onToggleHideBalances, modifier = Modifier.size(42.dp)) {
                        Icon(
                            imageVector = if (hideBalances) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (hideBalances) "Show balances" else "Hide balances",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(42.dp)) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BalanceHero(
    summary: DashboardSummary,
    currency: CurrencyOption,
    hideBalances: Boolean,
    showSplitStats: Boolean,
    useGlass: Boolean,
    onSettle: () -> Unit
) {
    val finance = LocalFinanceColors.current
    val subtitle = when {
        hideBalances -> "Balances hidden on this device"
        summary.netBalancePaise > 0 -> "You’re owed more than you owe"
        summary.netBalancePaise < 0 -> "You owe more than you’re owed"
        else -> "Everything is balanced"
    }
    val heroShape = RoundedCornerShape(24.dp)

    val cardContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "NET POSITION",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (useGlass) MaterialTheme.colorScheme.primary else finance.heroSubtext,
                    letterSpacing = 1.3.sp
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (useGlass) MaterialTheme.colorScheme.primaryContainer else finance.heroChipBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onSettle)
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (summary.settlementCount == 0) "All clear" else "${summary.settlementCount} transfer${if (summary.settlementCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (useGlass) MaterialTheme.colorScheme.onPrimaryContainer else finance.heroText
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open settlement",
                            tint = if (useGlass) MaterialTheme.colorScheme.onPrimaryContainer else finance.heroText,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (hideBalances) "••••••" else MoneyUtils.formatAmount(summary.netBalancePaise, currency, showPlusSign = true),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (useGlass) {
                        if (summary.netBalancePaise >= 0) finance.receiveText else finance.oweText
                    } else {
                        finance.heroText
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (useGlass) MaterialTheme.colorScheme.onSurfaceVariant else finance.heroSubtext
                )
            }

            if (showSplitStats) {
                HorizontalDivider(
                    color = if (useGlass) MaterialTheme.colorScheme.outline.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.14f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "OWED TO YOU",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (useGlass) MaterialTheme.colorScheme.onSurfaceVariant else finance.heroSubtext
                        )
                        Text(
                            if (hideBalances) "••••••" else MoneyUtils.formatAmount(summary.totalMoneyIWillReceivePaise, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (useGlass) finance.receiveText else finance.heroReceiveText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "YOU OWE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (useGlass) MaterialTheme.colorScheme.onSurfaceVariant else finance.heroSubtext
                        )
                        Text(
                            if (hideBalances) "••••••" else MoneyUtils.formatAmount(summary.totalMoneyIOwePaise, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (useGlass) finance.oweText else finance.heroOweText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (useGlass) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .clickable(onClick = onSettle),
            shape = heroShape,
            shadowElevation = 4.dp
        ) { cardContent() }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(heroShape)
                .clickable(onClick = onSettle),
            shape = heroShape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = if (finance.isDark) 0.10f else 0.08f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(finance.heroStart, finance.heroEnd)))
            ) {
                cardContent()
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LedgerCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DashboardMetricsStrip(summary: DashboardSummary, currency: CurrencyOption, hideBalances: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactMetric("Active", summary.peopleSummaries.count { it.netBalanceWithMePaise != 0L }.toString(), Modifier.weight(1f))
        CompactMetric("Net", if (hideBalances) "••••" else MoneyUtils.formatAmount(summary.netBalancePaise, currency), Modifier.weight(1f))
        CompactMetric("Movement", if (hideBalances) "••••" else MoneyUtils.formatAmount(summary.totalMoneyIGavePaise, currency), Modifier.weight(1f))
    }
}

@Composable
private fun CompactMetric(label: String, value: String, modifier: Modifier = Modifier) {
    LedgerCard(modifier = modifier, cornerRadius = 16.dp) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FollowUpBanner(
    stalePeople: List<PersonSummary>,
    onOpenPerson: (Long) -> Unit
) {
    LedgerCard(
        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f),
        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "${stalePeople.size} balance${if (stalePeople.size == 1) "" else "s"} idle 30+ days",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stalePeople.forEach { summary ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenPerson(summary.person.id) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(summary.person.name, style = MaterialTheme.typography.labelMedium)
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open ${summary.person.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class FlowRange(val label: String) {
    WEEK("Week"), MONTH("Month"), YEAR("Year"), ALL("All")
}

private data class FlowBucket(val label: String, val start: Long, val end: Long)
private data class FlowBucketData(val bucket: FlowBucket, val given: Long, val received: Long)

@Composable
private fun InsightsPanel(
    transactions: List<LedgerTransaction>,
    selfId: Long,
    currency: CurrencyOption,
    hideBalances: Boolean,
    useGlass: Boolean
) {
    var range by remember { mutableStateOf(FlowRange.MONTH) }
    var selectedIndex by remember(range) { mutableIntStateOf(-1) }
    val zone = ZoneId.systemDefault()
    val now = LocalDate.now(zone)
    val buckets = remember(transactions, range) {
        fun bucket(label: String, start: LocalDate, end: LocalDate) = FlowBucket(
            label,
            start.atStartOfDay(zone).toInstant().toEpochMilli(),
            end.atStartOfDay(zone).toInstant().toEpochMilli()
        )
        when (range) {
            FlowRange.WEEK -> {
                val thisWeek = now.with(DayOfWeek.MONDAY)
                (0..6).map { offset ->
                    val start = thisWeek.minusWeeks((6 - offset).toLong())
                    bucket(start.format(DateTimeFormatter.ofPattern("d MMM")), start, start.plusWeeks(1))
                }
            }
            FlowRange.MONTH -> {
                val month = YearMonth.from(now)
                (0..5).map { offset ->
                    val value = month.minusMonths((5 - offset).toLong())
                    bucket(value.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()), value.atDay(1), value.plusMonths(1).atDay(1))
                }
            }
            FlowRange.YEAR -> (0..4).map { offset ->
                val year = now.year - (4 - offset)
                bucket(year.toString(), LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1))
            }
            FlowRange.ALL -> {
                val firstYear = transactions.minOfOrNull { Instant.ofEpochMilli(it.dateMillis).atZone(zone).year } ?: now.year
                (firstYear..now.year).map { year ->
                    bucket(year.toString(), LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1))
                }
            }
        }
    }
    val flows = remember(transactions, buckets, selfId) {
        buckets.map { bucket ->
            var given = 0L
            var received = 0L
            transactions.forEach { tx ->
                if (tx.dateMillis >= bucket.start && tx.dateMillis < bucket.end) {
                    if (tx.fromPersonId == selfId) given += tx.amountPaise
                    if (tx.toPersonId == selfId) received += tx.amountPaise
                }
            }
            FlowBucketData(bucket, given, received)
        }
    }
    val current = flows.getOrNull(if (selectedIndex >= 0) selectedIndex else flows.lastIndex)
    val maxFlow = flows.maxOfOrNull { maxOf(it.given, it.received) }?.coerceAtLeast(1L) ?: 1L
    val givenColor = MaterialTheme.colorScheme.primary
    val receivedColor = MaterialTheme.colorScheme.tertiary

    val thisMonth = remember(transactions, now.year, now.month) {
        transactions.filter {
            val date = Instant.ofEpochMilli(it.dateMillis).atZone(zone).toLocalDate()
            date.year == now.year && date.month == now.month
        }
    }
    val byCategory = remember(thisMonth) {
        thisMonth.groupBy { it.category?.takeIf(String::isNotBlank) ?: "Uncategorized" }
            .mapValues { (_, items) -> items.sumOf { it.amountPaise } }
            .entries.sortedByDescending { it.value }.take(3)
    }
    val maxCat = byCategory.maxOfOrNull { it.value }?.coerceAtLeast(1L) ?: 1L

    val panelContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "MONEY FLOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.2.sp
                    )
                    Text(current?.bucket?.label ?: "Overview", style = MaterialTheme.typography.titleLarge)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        FlowRange.entries.forEach { option ->
                            val selected = range == option
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { range = option }
                            ) {
                                Text(
                                    option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                flows.forEachIndexed { index, flow ->
                    val isSelected = selectedIndex == index || (selectedIndex < 0 && index == flows.lastIndex)
                    val givenRatio = (flow.given.toDouble() / maxFlow).toFloat().coerceIn(0f, 1f)
                    val receivedRatio = (flow.received.toDouble() / maxFlow).toFloat().coerceIn(0f, 1f)
                    Column(
                        Modifier
                            .width(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else Color.Transparent)
                            .clickable { selectedIndex = index }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Row(
                            Modifier.height(68.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                Modifier
                                    .width(12.dp)
                                    .height((6 + 58 * givenRatio).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(if (isSelected) givenColor else givenColor.copy(alpha = 0.35f))
                            )
                            Box(
                                Modifier
                                    .width(12.dp)
                                    .height((6 + 58 * receivedRatio).dp)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(if (isSelected) receivedColor else receivedColor.copy(alpha = 0.45f))
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            flow.bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowValue(
                    label = "GIVEN",
                    amountText = if (hideBalances) "••••" else MoneyUtils.formatAmount(current?.given ?: 0L, currency),
                    color = givenColor,
                    modifier = Modifier.weight(1f)
                )
                FlowValue(
                    label = "RECEIVED",
                    amountText = if (hideBalances) "••••" else MoneyUtils.formatAmount(current?.received ?: 0L, currency),
                    color = receivedColor,
                    modifier = Modifier.weight(1f)
                )
            }

            if (byCategory.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "THIS MONTH BY CATEGORY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                    byCategory.forEach { (category, amount) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    category,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (hideBalances) "••••" else MoneyUtils.formatAmount(amount, currency),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { amount.toFloat() / maxCat.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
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

    if (useGlass) {
        GlassSurface(shape = RoundedCornerShape(20.dp), shadowElevation = 3.dp) { panelContent() }
    } else {
        LedgerCard { panelContent() }
    }
}

@Composable
private fun FlowValue(label: String, amountText: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(14.dp), color = color.copy(alpha = 0.09f)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(color))
                Text(label, style = MaterialTheme.typography.labelSmall, color = color, letterSpacing = 0.8.sp)
            }
            Text(amountText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PersonalLedgerRegister(
    summary: DashboardSummary,
    transactions: List<LedgerTransaction>,
    currency: CurrencyOption,
    hideBalances: Boolean
) {
    val people = remember(summary) {
        summary.peopleSummaries.associate { it.person.id to it.person.name } + (summary.selfPerson.id to summary.selfPerson.name)
    }
    val register = remember(transactions, summary.selfPerson.id) {
        val active = FinancialCalculator.active(transactions).filter { it.fromPersonId == summary.selfPerson.id || it.toPersonId == summary.selfPerson.id }
            .sortedWith(compareBy<LedgerTransaction> { it.dateMillis }.thenBy { it.createdAt })
        var running = 0L
        active.map { tx ->
            val debit = if (tx.fromPersonId == summary.selfPerson.id) tx.amountPaise else 0L
            val credit = if (tx.toPersonId == summary.selfPerson.id) tx.amountPaise else 0L
            running += credit - debit
            Triple(tx, debit, credit) to running
        }.takeLast(20).asReversed()
    }
    LedgerCard {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Personal ledger register", style = MaterialTheme.typography.titleMedium)
            Text("Latest 20 entries · debit, credit, and running balance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("DATE" to 76.dp, "FROM → TO" to 150.dp, "DEBIT" to 83.dp, "CREDIT" to 83.dp, "RUNNING" to 90.dp).forEach { (title, width) ->
                    Text(title, Modifier.width(width), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            register.forEach { (entry, running) ->
                val (tx, debit, credit) = entry
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(DateUtils.formatDate(tx.dateMillis), Modifier.width(76.dp), style = MaterialTheme.typography.labelSmall)
                    Text("${people[tx.fromPersonId] ?: "?"} → ${people[tx.toPersonId] ?: "?"}", Modifier.width(150.dp), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (hideBalances) "••••" else if (debit == 0L) "—" else MoneyUtils.formatAmount(debit, currency), Modifier.width(83.dp), style = MaterialTheme.typography.labelSmall)
                    Text(if (hideBalances) "••••" else if (credit == 0L) "—" else MoneyUtils.formatAmount(credit, currency), Modifier.width(83.dp), style = MaterialTheme.typography.labelSmall)
                    Text(if (hideBalances) "••••" else MoneyUtils.formatAmount(running, currency), Modifier.width(90.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
