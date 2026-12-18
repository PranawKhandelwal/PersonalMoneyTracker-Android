package com.personalmoneytracker.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personalmoneytracker.domain.model.LedgerTransaction
import com.personalmoneytracker.domain.model.NavigationStyle
import com.personalmoneytracker.ui.components.PersonFormDialog
import com.personalmoneytracker.ui.components.TransactionFormDialog
import com.personalmoneytracker.ui.screens.AccountsScreen
import com.personalmoneytracker.ui.screens.AnalyticsScreen
import com.personalmoneytracker.ui.screens.CalendarScreen
import com.personalmoneytracker.ui.screens.DashboardScreen
import com.personalmoneytracker.ui.screens.FinalSettlementScreen
import com.personalmoneytracker.ui.screens.PeopleScreen
import com.personalmoneytracker.ui.screens.PersonDetailScreen
import com.personalmoneytracker.ui.screens.RecurringScreen
import com.personalmoneytracker.ui.screens.ReportsScreen
import com.personalmoneytracker.ui.screens.SettingsScreen
import com.personalmoneytracker.ui.screens.TransactionsScreen
import com.personalmoneytracker.ui.theme.GlassSurface
import com.personalmoneytracker.ui.viewmodel.LedgerViewModel

sealed class AppRoute(val route: String) {
    data object Dashboard : AppRoute("dashboard")
    data object People : AppRoute("people")
    data object Transactions : AppRoute("transactions")
    data object Settings : AppRoute("settings")
    data object Planning : AppRoute("planning")
    data object Accounts : AppRoute("accounts")
    data object Analytics : AppRoute("analytics")
    data object Calendar : AppRoute("calendar")
    data object Reports : AppRoute("reports")
    data object Recurring : AppRoute("recurring")
    data object FinalSettlement : AppRoute("final_settlement")
    data object PersonDetail : AppRoute("person_detail/{personId}") {
        fun create(personId: Long) = "person_detail/$personId"
    }
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector
)

private val allNavigationItems = listOf(
    NavDestinationItem(AppRoute.Dashboard.route, "Home", "Balances & overview", Icons.Default.Dashboard),
    NavDestinationItem(AppRoute.People.route, "People", "Contacts & balances", Icons.Default.People),
    NavDestinationItem(AppRoute.Transactions.route, "Activity", "All recorded entries", Icons.AutoMirrored.Filled.ReceiptLong),
    NavDestinationItem(AppRoute.Planning.route, "Planning", "Budgets & savings", Icons.Default.Savings),
    NavDestinationItem(AppRoute.Accounts.route, "Accounts", "Cash, bank & UPI", Icons.Default.AccountBalanceWallet),
    NavDestinationItem(AppRoute.Analytics.route, "Analytics", "Flow & category charts", Icons.Default.AutoGraph),
    NavDestinationItem(AppRoute.Calendar.route, "Calendar", "Daily activity view", Icons.Default.CalendarMonth),
    NavDestinationItem(AppRoute.Recurring.route, "Schedules", "Repeating reminders", Icons.Default.EventRepeat),
    NavDestinationItem(AppRoute.FinalSettlement.route, "Settle", "Minimum payment plan", Icons.Default.Balance),
    NavDestinationItem(AppRoute.Reports.route, "Reports", "JSON, CSV & PDF exports", Icons.Default.Assessment),
    NavDestinationItem(AppRoute.Settings.route, "Settings", "Theme, backup & layout", Icons.Default.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppNavHost(viewModel: LedgerViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    if (!uiState.isReady) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
        return
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomTabs = remember(uiState.settings.bottomNavigationRoutes) {
        uiState.settings.bottomNavigationRoutes.mapNotNull { route ->
            allNavigationItems.firstOrNull { it.route == route }
        }
    }
    var drawerOpen by remember { mutableStateOf(false) }
    var moreSheetOpen by remember { mutableStateOf(false) }

    var showTransactionForm by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var duplicatingTransaction by remember { mutableStateOf<LedgerTransaction?>(null) }
    var preselectedPersonId by remember { mutableStateOf<Long?>(null) }
    var repaymentFromPersonId by remember { mutableStateOf<Long?>(null) }
    var repaymentToPersonId by remember { mutableStateOf<Long?>(null) }
    var showQuickAddPerson by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val result = snackbarHostState.showSnackbar(
                message,
                actionLabel = "Undo".takeIf { message.contains("Undo is available") }
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoLastTransactionDeletion()
        }
    }

    if (showQuickAddPerson) {
        PersonFormDialog(
            onDismiss = { showQuickAddPerson = false },
            onSave = { name, phone, notes, nickname, email, address, relationship, tags ->
                viewModel.addPerson(name, phone, notes, nickname, email, address, relationship, tags) { newId ->
                    preselectedPersonId = newId
                }
                showQuickAddPerson = false
            }
        )
    }

    if (showTransactionForm || editingTransaction != null || duplicatingTransaction != null) {
        TransactionFormDialog(
            people = uiState.allPeople,
            accounts = uiState.accounts,
            selfPerson = uiState.selfPerson,
            currency = uiState.settings.currency,
            initialTransaction = editingTransaction ?: duplicatingTransaction,
            preselectedPersonId = preselectedPersonId,
            initialFromPersonId = repaymentFromPersonId,
            initialToPersonId = repaymentToPersonId,
            onDismiss = {
                showTransactionForm = false
                editingTransaction = null
                duplicatingTransaction = null
                preselectedPersonId = null
                repaymentFromPersonId = null
                repaymentToPersonId = null
            },
            onQuickAddPerson = { showQuickAddPerson = true },
            onSave = { fromId, toId, amountInput, desc, category, dateMillis, type, notes, method, reference, accountId, tags, dueAt, title ->
                val existing = editingTransaction
                if (existing == null) {
                    viewModel.addTransaction(fromId, toId, amountInput, desc, category, dateMillis, type, notes, method, reference, accountId, tags, dueAt, title) {
                        showTransactionForm = false
                        duplicatingTransaction = null
                        preselectedPersonId = null
                        repaymentFromPersonId = null
                        repaymentToPersonId = null
                    }
                } else {
                    viewModel.updateTransaction(existing, fromId, toId, amountInput, desc, category, dateMillis, type, notes, method, reference, accountId, tags, dueAt, title) {
                        editingTransaction = null
                    }
                }
            }
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val topLevelRoutes = setOf(
        AppRoute.Dashboard.route, AppRoute.People.route, AppRoute.Transactions.route,
        AppRoute.Planning.route, AppRoute.Accounts.route, AppRoute.Analytics.route, AppRoute.Calendar.route,
        AppRoute.Reports.route, AppRoute.Recurring.route, AppRoute.Settings.route,
        AppRoute.FinalSettlement.route
    )
    val showBottomBar = currentDestination?.hierarchy?.any { it.route in topLevelRoutes } == true
    val style = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 840) NavigationStyle.RAIL else uiState.settings.navigationStyle

    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val openRoute: (String) -> Unit = { route ->
        if (uiState.settings.display.haptics && currentDestination?.route != route) {
            feedback.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (moreSheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { moreSheetOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "All sections",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                allNavigationItems.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        moreSheetOpen = false
                                        openRoute(item.route)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                },
                                border = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                                } else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                else MaterialTheme.colorScheme.surface
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            item.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            item.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(
                    bottom = if (showBottomBar && (style == NavigationStyle.FLOATING || style == NavigationStyle.BOTTOM)) 88.dp else 12.dp
                )
            )
        }
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            NavHost(
                navController = navController,
                startDestination = AppRoute.Dashboard.route,
                modifier = Modifier
                    .padding(innerPadding)
                    .then(if (showBottomBar && style == NavigationStyle.RAIL) Modifier.padding(start = 86.dp) else Modifier),
                enterTransition = { fadeIn(tween(if (uiState.settings.display.reduceMotion) 0 else 140)) },
                exitTransition = { fadeOut(tween(if (uiState.settings.display.reduceMotion) 0 else 100)) },
                popEnterTransition = { fadeIn(tween(if (uiState.settings.display.reduceMotion) 0 else 140)) },
                popExitTransition = { fadeOut(tween(if (uiState.settings.display.reduceMotion) 0 else 100)) }
            ) {
                composable(AppRoute.Dashboard.route) {
                    val plans by viewModel.plans.collectAsStateWithLifecycle()
                    DashboardScreen(uiState, plans, openRoute,
                        onToggleHideBalances = {
                            viewModel.updateHideBalancesOnDashboard(!uiState.settings.hideBalancesOnDashboard)
                        },
                        onAddTransactionClick = {
                            preselectedPersonId = null
                            editingTransaction = null
                            duplicatingTransaction = null
                            showTransactionForm = true
                        }
                    )
                }

                composable(AppRoute.People.route) {
                    PeopleScreen(
                        peopleSummaries = uiState.dashboardSummary?.peopleSummaries.orEmpty(),
                        searchQuery = viewModel.peopleSearch.collectAsStateWithLifecycle().value,
                        currency = uiState.settings.currency,
                        onSearchQueryChange = viewModel::setPeopleSearchQuery,
                        onPersonClick = { personId ->
                            navController.navigate(AppRoute.PersonDetail.create(personId))
                        },
                        onAddPerson = { name, phone, notes, nickname, email, address, relationship, tags ->
                            viewModel.addPerson(name, phone, notes, nickname, email, address, relationship, tags)
                        },
                        onUpdatePerson = { person, name, phone, notes, nickname, email, address, relationship, tags ->
                            viewModel.updatePerson(person, name, phone, notes, nickname, email, address, relationship, tags)
                        },
                        onCountPersonTransactions = viewModel::countTransactionsForPerson,
                        onDeletePerson = viewModel::deletePerson,
                        onTogglePin = viewModel::setPersonPinned
                    )
                }

                composable(AppRoute.Transactions.route) {
                    TransactionsScreen(
                        results = viewModel.results.collectAsStateWithLifecycle().value,
                        allRows = uiState.allTransactions,
                        onRecover = viewModel::recover,
                        history = viewModel::history,
                        allPeople = uiState.allPeople,
                        accounts = uiState.accounts,
                        filter = viewModel.filter.collectAsStateWithLifecycle().value,
                        currency = uiState.settings.currency,
                        onUpdateFilter = viewModel::updateTransactionFilter,
                        onClearFilters = viewModel::clearTransactionFilters,
                        onAddTransactionClick = {
                            preselectedPersonId = null
                            editingTransaction = null
                            duplicatingTransaction = null
                            showTransactionForm = true
                        },
                        onEditTransaction = { tx ->
                            duplicatingTransaction = null
                            editingTransaction = tx
                        },
                        onDeleteTransaction = viewModel::deleteTransaction,
                        onDuplicateTransaction = { tx ->
                            editingTransaction = null
                            duplicatingTransaction = tx
                        },
                        onBulkDelete = viewModel::bulkDeleteTransactions,
                        onBulkSetCategory = viewModel::bulkSetTransactionCategory
                    )
                }

                composable(AppRoute.Planning.route) {
                    val plans by viewModel.plans.collectAsStateWithLifecycle()
                    com.personalmoneytracker.ui.screens.PlanningScreen(plans, uiState.allTransactions,
                        uiState.selfPerson?.id ?: 0L, uiState.settings.currency, viewModel::changePlan)
                }
                composable(AppRoute.Accounts.route) {
                    AccountsScreen(
                        transactions = uiState.allTransactions, transfers = uiState.accountTransfers, self = uiState.selfPerson?.id ?: 0L,
                        balances = uiState.accountBalances,
                        accounts = uiState.accounts,
                        currency = uiState.settings.currency,
                        onCreateAccount = viewModel::addAccount,
                        onTransfer = viewModel::transferBetweenAccounts
                    )
                }

                composable(AppRoute.Analytics.route) {
                    val snapshot = uiState.financialSnapshot
                    val summary = uiState.dashboardSummary
                    if (snapshot != null && summary != null) {
                        AnalyticsScreen(
                            snapshot = snapshot,
                            summary = summary,
                            transactions = uiState.allTransactions,
                            currency = uiState.settings.currency,
                            people = uiState.allPeople,
                            accounts = uiState.accounts
                        )
                    }
                }

                composable(AppRoute.Calendar.route) {
                    val plans by viewModel.plans.collectAsStateWithLifecycle()
                    CalendarScreen(
                        plans = plans, schedules = uiState.recurringTemplates,
                        people = uiState.allPeople,
                        transactions = uiState.allTransactions,
                        selfId = uiState.selfPerson?.id ?: 0L,
                        currency = uiState.settings.currency
                    )
                }

                composable(AppRoute.Reports.route) {
                    uiState.financialSnapshot?.let { snapshot ->
                        ReportsScreen(
                            snapshot = snapshot,
                            currency = uiState.settings.currency,
                            onExportJson = viewModel::exportJsonToUri,
                            onExportCsv = viewModel::exportCsvToUri,
                            onExportPdf = viewModel::exportPdfToUri
                        )
                    }
                }

                composable(AppRoute.Recurring.route) {
                    RecurringScreen(
                        people = uiState.allPeople.filterNot { it.isArchived },
                        templates = uiState.recurringTemplates,
                        currency = uiState.settings.currency,
                        onAddTemplate = viewModel::addRecurringTemplate,
                        onRecordDue = viewModel::recordRecurringTemplate,
                        onSetActive = viewModel::setRecurringTemplateActive,
                        onDelete = viewModel::deleteRecurringTemplate
                    )
                }

                composable(AppRoute.Settings.route) {
                    SettingsScreen(
                        settings = uiState.settings,
                        importPreview = uiState.importPreview,
                        onUpdateSelfName = viewModel::updateSelfName,
                        onDisplay = viewModel::updateDisplay,
                        onUpdateTheme = viewModel::updateThemeMode,
                        onUpdateCurrency = viewModel::updateCurrency,
                        onUpdateGlassIntensity = viewModel::updateGlassIntensity,
                        onUpdateReducedTransparency = viewModel::updateReducedTransparency,
                        onUpdateHighContrast = viewModel::updateHighContrast,
                        onUpdateDashboardLayout = viewModel::updateDashboardLayout,
                        onUpdateNavigationStyle = viewModel::updateNavigationStyle,
                        onUpdateBottomNavigationRoutes = viewModel::updateBottomNavigationRoutes,
                        onUpdateHideBalances = viewModel::updateHideBalancesOnDashboard,
                        onUpdateHideAmountsInRecents = viewModel::updateHideAmountsInRecents,
                        onUpdateShowCharts = viewModel::updateShowDashboardCharts,
                        onUpdateShowStatistics = viewModel::updateShowDashboardStatistics,
                        onUpdateShowRecent = viewModel::updateShowDashboardRecent,
                        onExportJsonUri = viewModel::exportJsonToUri,
                        onExportCsvUri = viewModel::exportCsvToUri,
                        onImportJsonUri = viewModel::loadImportPreviewFromUri,
                        onConfirmImport = viewModel::confirmImport,
                        onDismissImportPreview = viewModel::dismissImportPreview,
                        onClearAllData = viewModel::clearAllData
                    )
                }

                composable(AppRoute.FinalSettlement.route) {
                    FinalSettlementScreen(
                        settlement = uiState.settlementSummary,
                        settlementBatches = uiState.settlementBatches,
                        currency = uiState.settings.currency,
                        onNavigateBack = { navController.popBackStack() },
                        onMarkSettlementCompleted = viewModel::markSettlementCompleted,
                        onReverseSettlement = viewModel::reverseSettlementBatch
                    )
                }

                composable(
                    route = AppRoute.PersonDetail.route,
                    arguments = listOf(navArgument("personId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val personId = backStackEntry.arguments?.getLong("personId") ?: 0L
                    val detail by remember(personId) {
                        viewModel.personDetailFlow(personId)
                    }.collectAsStateWithLifecycle(initialValue = null)

                    PersonDetailScreen(
                        detail = detail,
                        currency = uiState.settings.currency,
                        accounts = uiState.accounts,
                        onNavigateBack = { navController.popBackStack() },
                        onSettlePerson = viewModel::settlePerson,
                        onAddTransactionForPerson = { id ->
                            preselectedPersonId = id
                            editingTransaction = null
                            duplicatingTransaction = null
                            showTransactionForm = true
                        },
                        onRecordRepayment = { id ->
                            val balance = uiState.dashboardSummary?.peopleSummaries?.firstOrNull { it.person.id == id }?.netBalanceWithMePaise ?: 0L
                            val selfId = uiState.selfPerson?.id ?: 0L
                            preselectedPersonId = id
                            repaymentFromPersonId = if (balance >= 0L) id else selfId
                            repaymentToPersonId = if (balance >= 0L) selfId else id
                            editingTransaction = null
                            duplicatingTransaction = null
                            showTransactionForm = true
                        },
                        onEditTransaction = { tx ->
                            duplicatingTransaction = null
                            editingTransaction = tx
                        },
                        onDuplicateTransaction = { tx ->
                            editingTransaction = null
                            duplicatingTransaction = tx
                        },
                        onDeleteTransaction = viewModel::deleteTransaction,
                        onUpdatePerson = viewModel::updatePerson,
                        onTogglePin = viewModel::setPersonPinned
                    )
                }
            }

            if (currentDestination?.route !in listOf("dashboard", "transactions") && showBottomBar) {
                androidx.compose.material3.SmallFloatingActionButton(
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding()
                        .padding(end = 16.dp, bottom = if (style == NavigationStyle.RAIL) 16.dp else 100.dp),
                    onClick = {
                        preselectedPersonId = null
                        repaymentFromPersonId = null
                        repaymentToPersonId = null
                        showTransactionForm = true
                    }
                ) { Icon(Icons.Default.Add, "Add transaction") }
            }

            if (showBottomBar && style == NavigationStyle.RAIL) {
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(start = 8.dp, top = 12.dp, bottom = 12.dp)
                        .width(76.dp),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavTabButton(
                                label = tab.label,
                                icon = tab.icon,
                                selected = selected,
                                onClick = { openRoute(tab.route) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        allNavigationItems.filter { it.route in listOf("analytics","planning","calendar") && it !in bottomTabs }.forEach { tab ->
                            NavTabButton(tab.label, tab.icon, currentDestination?.route == tab.route, { openRoute(tab.route) }, Modifier.fillMaxWidth())
                        }
                        NavTabButton(
                            label = "More",
                            icon = Icons.Default.MoreHoriz,
                            selected = false,
                            onClick = { moreSheetOpen = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else if (showBottomBar && style == NavigationStyle.DRAWER) {
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, bottom = 14.dp),
                    shape = CircleShape,
                    shadowElevation = 6.dp
                ) {
                    IconButton(onClick = { drawerOpen = true }) {
                        Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                    }
                }
            } else if (showBottomBar) {
                val isFloating = style == NavigationStyle.FLOATING
                GlassSurface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = if (isFloating) 16.dp else 0.dp,
                            vertical = if (isFloating) 10.dp else 0.dp
                        ),
                    shape = if (isFloating) RoundedCornerShape(26.dp) else RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    shadowElevation = if (isFloating) 8.dp else 3.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavTabButton(
                                label = tab.label,
                                icon = tab.icon,
                                selected = selected,
                                onClick = { openRoute(tab.route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val moreSelected = bottomTabs.none { tab ->
                            currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        }
                        NavTabButton(
                            label = "More",
                            icon = Icons.Default.MoreHoriz,
                            selected = moreSelected,
                            onClick = { moreSheetOpen = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (drawerOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.34f))
                        .clickable { drawerOpen = false }
                ) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .width(292.dp)
                            .clickable(enabled = false) {},
                        shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "LEDGER WORKSPACE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Personal Money Tracker",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            allNavigationItems.forEach { item ->
                                val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                                NavigationDrawerItem(
                                    icon = { Icon(item.icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                    label = { Text(item.label, style = MaterialTheme.typography.labelLarge) },
                                    selected = selected,
                                    onClick = { drawerOpen = false; openRoute(item.route) },
                                    colors = NavigationDrawerItemDefaults.colors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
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
private fun NavTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
            Text(
                label,
                color = tint,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
