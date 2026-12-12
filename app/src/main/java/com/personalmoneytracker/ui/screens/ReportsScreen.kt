package com.personalmoneytracker.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.FinancialSnapshot
import com.personalmoneytracker.domain.util.DateUtils
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.ScreenHeader
import com.personalmoneytracker.ui.components.SectionHeader

@Composable
fun ReportsScreen(
    snapshot: FinancialSnapshot,
    currency: CurrencyOption,
    onExportJson: (android.net.Uri) -> Unit,
    onExportCsv: (android.net.Uri) -> Unit,
    onExportPdf: (android.net.Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val jsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(onExportJson) }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(onExportCsv) }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { it?.let(onExportPdf) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenHeader(
                title = "Reports",
                eyebrow = "Local exports",
                subtitle = "Offline snapshots stored only where you choose"
            )
        }

        item {
            LedgerCard {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Current ledger", style = MaterialTheme.typography.titleMedium)
                    ReportLine("Outstanding receivables", MoneyUtils.formatAmount(snapshot.outstandingReceivablesPaise, currency))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ReportLine("Outstanding payables", MoneyUtils.formatAmount(snapshot.outstandingPayablesPaise, currency))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ReportLine("Net position", MoneyUtils.formatAmount(snapshot.netFinancialPositionPaise, currency))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ReportLine("Historical movement", MoneyUtils.formatAmount(snapshot.totalExchangedPaise, currency))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ReportLine("Active / settled people", "${snapshot.activeDebtCount} / ${snapshot.settledDebtCount}")
                }
            }
        }

        item {
            SectionHeader(title = "Export formats", subtitle = "Generated locally on device")
        }

        item {
            ExportActionCard(
                icon = Icons.Default.Download,
                title = "Full JSON backup",
                subtitle = "Complete people, transactions, accounts & schedules",
                onClick = { jsonLauncher.launch("ledger-backup-${DateUtils.formatFileDate()}.json") }
            )
        }

        item {
            ExportActionCard(
                icon = Icons.Default.TableChart,
                title = "Transaction CSV",
                subtitle = "Spreadsheet-ready log of recorded entries",
                onClick = { csvLauncher.launch("ledger-transactions-${DateUtils.formatFileDate()}.csv") }
            )
        }

        item {
            ExportActionCard(
                icon = Icons.Default.PictureAsPdf,
                title = "Financial summary PDF",
                subtitle = "Formatted report for sharing or printing",
                onClick = { pdfLauncher.launch("ledger-report-${DateUtils.formatFileDate()}.pdf") }
            )
        }
    }
}

@Composable
private fun ReportLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ExportActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    LedgerCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
