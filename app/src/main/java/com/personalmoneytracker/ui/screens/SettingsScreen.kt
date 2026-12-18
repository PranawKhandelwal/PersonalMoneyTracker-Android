package com.personalmoneytracker.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.BuildConfig
import com.personalmoneytracker.data.backup.ImportMode
import com.personalmoneytracker.data.backup.ImportPreview
import com.personalmoneytracker.data.preferences.GlassIntensity
import com.personalmoneytracker.data.preferences.UserSettings
import com.personalmoneytracker.data.preferences.configurableNavigationRoutes
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.DashboardLayout
import com.personalmoneytracker.domain.model.NavigationStyle
import com.personalmoneytracker.domain.model.ThemeMode
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.ScreenHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    importPreview: ImportPreview?,
    onUpdateSelfName: (String) -> Unit,
    onDisplay: (com.personalmoneytracker.data.preferences.DisplayOptions) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateCurrency: (CurrencyOption) -> Unit,
    onUpdateGlassIntensity: (GlassIntensity) -> Unit,
    onUpdateReducedTransparency: (Boolean) -> Unit,
    onUpdateHighContrast: (Boolean) -> Unit,
    onUpdateDashboardLayout: (DashboardLayout) -> Unit,
    onUpdateNavigationStyle: (NavigationStyle) -> Unit,
    onUpdateBottomNavigationRoutes: (List<String>) -> Unit,
    onUpdateHideBalances: (Boolean) -> Unit,
    onUpdateHideAmountsInRecents: (Boolean) -> Unit,
    onUpdateShowCharts: (Boolean) -> Unit,
    onUpdateShowStatistics: (Boolean) -> Unit,
    onUpdateShowRecent: (Boolean) -> Unit,
    onExportJsonUri: (android.net.Uri) -> Unit,
    onExportCsvUri: (android.net.Uri) -> Unit,
    onImportJsonUri: (android.net.Uri) -> Unit,
    onConfirmImport: (ImportMode) -> Unit,
    onDismissImportPreview: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selfNameInput by remember(settings.selfName) { mutableStateOf(settings.selfName) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportJsonUri(uri) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsvUri(uri) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportJsonUri(uri) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear All Application Data?") },
            text = {
                Text("This will permanently delete all people and transactions stored on this device. Consider exporting a JSON backup first.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllData()
                        showClearConfirm = false
                    }
                ) {
                    Text("Clear Everything", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }

    importPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissImportPreview,
            title = { Text("Import Backup Preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Exported: ${DateUtils.formatDate(preview.parsedBackup.exportedAtMillis)}")
                    Text("People in backup: ${preview.parsedBackup.people.size} (${preview.newPeopleCount} new)")
                    Text("Transactions in backup: ${preview.parsedBackup.transactions.size}")
                    Text("• New transactions to add on Merge: ${preview.newTransactionsCount}")
                    Text("• Duplicate transactions skipped on Merge: ${preview.duplicateTransactionsCount}")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Choose Merge to keep your current records and skip duplicates, or Replace All to overwrite local data with this backup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onConfirmImport(ImportMode.REPLACE_ALL) }) {
                        Text("Replace All", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { onConfirmImport(ImportMode.MERGE_SKIP_DUPLICATES) }) {
                        Text("Merge")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissImportPreview) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(
                title = "Settings",
                eyebrow = "Preferences & data"
            )
        }

        item {
            LedgerCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Your display name", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Used as your name when recording transactions (e.g., Me or Pranaw).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = selfNameInput,
                            onValueChange = { selfNameInput = it },
                            singleLine = true,
                            label = { Text("My Name") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onUpdateSelfName(selfNameInput) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }

        item {
            LedgerCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onUpdateTheme(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    DisplayControls(settings.display, settings.currency, onDisplay)
                    Text("Glass & contrast", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlassIntensity.entries.forEach { option ->
                            FilterChip(
                                selected = settings.glassIntensity == option,
                                onClick = { onUpdateGlassIntensity(option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    SettingsToggleRow(
                        title = "Reduce transparency",
                        subtitle = "Use solid surfaces for clarity",
                        checked = settings.reducedTransparency,
                        onCheckedChange = onUpdateReducedTransparency
                    )
                    SettingsToggleRow(
                        title = "High contrast",
                        subtitle = "Strengthen text and surface borders",
                        checked = settings.highContrast,
                        onCheckedChange = onUpdateHighContrast
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Text("Currency", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CurrencyOption.entries.forEach { option ->
                            FilterChip(
                                selected = settings.currency == option,
                                onClick = { onUpdateCurrency(option) },
                                label = { Text("${option.symbol} ${option.code}") }
                            )
                        }
                    }
                }
            }
        }

        item {
            LedgerCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Workspace", style = MaterialTheme.typography.titleMedium)
                    Text("Dashboard layout", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DashboardLayout.entries.forEach { layout ->
                            FilterChip(
                                selected = settings.dashboardLayout == layout,
                                onClick = { onUpdateDashboardLayout(layout) },
                                label = { Text(layout.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Text("Navigation style", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NavigationStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.navigationStyle == style,
                                onClick = { onUpdateNavigationStyle(style) },
                                label = { Text(style.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Text("Bottom tabs (up to 5)", style = MaterialTheme.typography.labelLarge)
                    configurableNavigationRoutes.forEach { route ->
                        val index = settings.bottomNavigationRoutes.indexOf(route)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(routeTitle(route), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            if (index >= 0) {
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val reordered = settings.bottomNavigationRoutes.toMutableList()
                                            val item = reordered.removeAt(index)
                                            reordered.add(index - 1, item)
                                            onUpdateBottomNavigationRoutes(reordered)
                                        }
                                    },
                                    enabled = index > 0
                                ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move ${routeTitle(route)} earlier", modifier = Modifier.size(18.dp)) }
                                IconButton(
                                    onClick = {
                                        if (index < settings.bottomNavigationRoutes.lastIndex) {
                                            val reordered = settings.bottomNavigationRoutes.toMutableList()
                                            val item = reordered.removeAt(index)
                                            reordered.add(index + 1, item)
                                            onUpdateBottomNavigationRoutes(reordered)
                                        }
                                    },
                                    enabled = index < settings.bottomNavigationRoutes.lastIndex
                                ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move ${routeTitle(route)} later", modifier = Modifier.size(18.dp)) }
                            }
                            FilterChip(
                                selected = index >= 0,
                                onClick = {
                                    val routes = settings.bottomNavigationRoutes.toMutableList()
                                    if (index >= 0) routes.remove(route) else if (routes.size < 5) routes.add(route)
                                    onUpdateBottomNavigationRoutes(routes)
                                },
                                label = { Text(if (index >= 0) "Shown" else "More") }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    Text("Dashboard widgets", style = MaterialTheme.typography.labelLarge)
                    SettingsSwitch("Statistics", settings.showDashboardStatistics, onUpdateShowStatistics)
                    SettingsSwitch("Charts", settings.showDashboardCharts, onUpdateShowCharts)
                    SettingsSwitch("Recent activity", settings.showDashboardRecent, onUpdateShowRecent)
                }
            }
        }

        item {
            LedgerCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.personalmoneytracker.ReminderControls()
                    Text("Privacy", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Local-only display controls. Your ledger remains on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    com.personalmoneytracker.LockControls()
                    SettingsSwitch("Hide balances on dashboard", settings.hideBalancesOnDashboard, onUpdateHideBalances)
                    SettingsSwitch("Hide app preview in recent apps", settings.hideAmountsInRecents, onUpdateHideAmountsInRecents)
                }
            }
        }

        item {
            LedgerCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "All data stays offline on your phone. Export a JSON backup to safeguard or transfer your ledger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            val dateStr = DateUtils.formatFileDate()
                            exportJsonLauncher.launch("money-tracker-backup-$dateStr.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Full Backup (JSON)")
                    }
                    OutlinedButton(
                        onClick = {
                            val dateStr = DateUtils.formatFileDate()
                            exportCsvLauncher.launch("money-tracker-transactions-$dateStr.csv")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Transactions (CSV)")
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Import JSON Backup")
                    }
                }
            }
        }

        item {
            LedgerCard(borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.3f)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Data Reset", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Clear All Application Data")
                    }
                }
            }
        }

        item {
            LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Personal Money Tracker v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "100% offline personal ledger stored locally using Room SQLite. No accounts, no cloud sync, no internet access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun routeTitle(route: String): String = when (route) {
    "dashboard" -> "Home"
    "people" -> "People"
    "transactions" -> "Activity"
    "accounts" -> "Accounts"
    "analytics" -> "Analytics"
    "calendar" -> "Calendar"
    "reports" -> "Reports"
    "recurring" -> "Schedules"
    "settings" -> "Settings"
    else -> route
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsSwitch(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
