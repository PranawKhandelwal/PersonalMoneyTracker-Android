package com.personalmoneytracker.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalmoneytracker.domain.model.BalanceStatus
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.model.Person
import com.personalmoneytracker.domain.model.PersonSummary
import com.personalmoneytracker.domain.util.MoneyUtils
import com.personalmoneytracker.ui.components.EmptyStateCard
import com.personalmoneytracker.ui.components.LedgerCard
import com.personalmoneytracker.ui.components.PersonAvatar
import com.personalmoneytracker.ui.components.PersonFormDialog
import com.personalmoneytracker.ui.components.ScreenHeader
import com.personalmoneytracker.ui.components.SearchPillField
import com.personalmoneytracker.ui.theme.LocalFinanceColors
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class PeopleFilter(val label: String) {
    ALL("All"),
    OWES_ME("Owes me"),
    I_OWE("I owe"),
    SETTLED("Settled"),
    PINNED("Pinned")
}

@Composable
fun PeopleScreen(
    peopleSummaries: List<PersonSummary>,
    searchQuery: String,
    currency: CurrencyOption,
    onSearchQueryChange: (String) -> Unit,
    onPersonClick: (Long) -> Unit,
    onAddPerson: (String, String?, String?, String?, String?, String?, String?, List<String>) -> Unit,
    onUpdatePerson: (Person, String, String?, String?, String?, String?, String?, String?, List<String>) -> Unit,
    onCountPersonTransactions: suspend (Long) -> Int,
    onDeletePerson: (Person) -> Unit,
    onTogglePin: (Person, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<Person?>(null) }
    var deletingPerson by remember { mutableStateOf<Person?>(null) }
    var deletingTxCount by remember { mutableIntStateOf(0) }
    var selectedFilter by remember { mutableStateOf(PeopleFilter.ALL) }

    val filtered = remember(peopleSummaries, searchQuery, selectedFilter) {
        val q = searchQuery.trim().lowercase()
        peopleSummaries
            .filter {
                when (selectedFilter) {
                    PeopleFilter.ALL -> true
                    PeopleFilter.OWES_ME -> it.status == BalanceStatus.THEY_OWE_ME
                    PeopleFilter.I_OWE -> it.status == BalanceStatus.I_OWE
                    PeopleFilter.SETTLED -> it.status == BalanceStatus.SETTLED
                    PeopleFilter.PINNED -> it.person.isPinned
                }
            }
            .filter {
                q.isEmpty() ||
                    it.person.name.lowercase().contains(q) ||
                    it.person.nickname.orEmpty().lowercase().contains(q) ||
                    it.person.phone.orEmpty().lowercase().contains(q) ||
                    it.person.email.orEmpty().lowercase().contains(q) ||
                    it.person.notes.orEmpty().lowercase().contains(q) ||
                    it.person.relationship.orEmpty().lowercase().contains(q) ||
                    it.person.tags.any { tag -> tag.lowercase().contains(q) }
            }
    }

    val pinned = remember(filtered) { filtered.filter { it.person.isPinned } }
    val groupedPeople = remember(filtered) {
        filtered
            .filterNot { it.person.isPinned }
            .groupBy { it.person.name.trim().firstOrNull()?.uppercaseChar() ?: '#' }
            .toSortedMap()
    }

    if (showAddDialog) {
        PersonFormDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, phone, notes, nickname, email, address, relationship, tags ->
                onAddPerson(name, phone, notes, nickname, email, address, relationship, tags)
                showAddDialog = false
            }
        )
    }

    editingPerson?.let { person ->
        PersonFormDialog(
            initialPerson = person,
            onDismiss = { editingPerson = null },
            onSave = { name, phone, notes, nickname, email, address, relationship, tags ->
                onUpdatePerson(person, name, phone, notes, nickname, email, address, relationship, tags)
                editingPerson = null
            }
        )
    }

    deletingPerson?.let { person ->
        AlertDialog(
            onDismissRequest = { deletingPerson = null },
            title = { Text(if (person.isArchived) "Restore ${person.name}?" else "Archive ${person.name}?") },
            text = {
                val msg = if (person.isArchived) {
                    "Restore ${person.name} to the active people list. Their historical transactions remain unchanged."
                } else if (deletingTxCount > 0) {
                    "${person.name} has $deletingTxCount recorded transaction${if (deletingTxCount == 1) "" else "s"}. Archiving hides this person from everyday entry while preserving their full ledger and balances."
                } else {
                    "Archiving hides this person from everyday entry. Their profile and history stay on this device."
                }
                Text(msg)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePerson(person)
                        deletingPerson = null
                    }
                ) {
                    Text(
                        if (person.isArchived) "Restore" else "Archive",
                        color = if (person.isArchived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPerson = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "People",
                eyebrow = "Contacts & balances",
                subtitle = "${peopleSummaries.count { !it.person.isArchived }} active",
                trailing = {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchPillField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = "Search name, phone, tag..."
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PeopleFilter.entries.forEach { option ->
                        FilterChip(
                            selected = selectedFilter == option,
                            onClick = { selectedFilter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.People,
                    title = if (peopleSummaries.isEmpty()) "No people added yet" else "No matching people",
                    body = if (peopleSummaries.isEmpty()) {
                        "Add friends, family, or roommates to start tracking balances."
                    } else {
                        "Try clearing your search or switching the balance filter."
                    },
                    actionLabel = if (peopleSummaries.isEmpty()) "Add person" else null,
                    onAction = if (peopleSummaries.isEmpty()) { { showAddDialog = true } } else null
                )
            }
        } else {
            if (pinned.isNotEmpty()) {
                item(key = "people_section_pinned") {
                    Text(
                        "PINNED",
                        modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.2.sp
                    )
                }
                items(pinned.size, key = { pinned[it].person.id }) { index ->
                    PeopleGroupCard(
                        entries = listOf(pinned[index]),
                        currency = currency,
                        onPersonClick = onPersonClick,
                        onEdit = { editingPerson = it },
                        onTogglePin = onTogglePin,
                        onArchive = { person ->
                            scope.launch {
                                deletingTxCount = onCountPersonTransactions(person.id)
                                deletingPerson = person
                            }
                        }
                    )
                }
            }

            groupedPeople.forEach { (initial, sectionPeople) ->
                item(key = "people_section_$initial") {
                    Text(
                        initial.toString(),
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(sectionPeople.size, key = { sectionPeople[it].person.id }) { index ->
                    PeopleGroupCard(
                        entries = listOf(sectionPeople[index]),
                        currency = currency,
                        onPersonClick = onPersonClick,
                        onEdit = { editingPerson = it },
                        onTogglePin = onTogglePin,
                        onArchive = { person ->
                            scope.launch {
                                deletingTxCount = onCountPersonTransactions(person.id)
                                deletingPerson = person
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PeopleGroupCard(
    entries: List<PersonSummary>,
    currency: CurrencyOption,
    onPersonClick: (Long) -> Unit,
    onEdit: (Person) -> Unit,
    onTogglePin: (Person, Boolean) -> Unit,
    onArchive: (Person) -> Unit
) {
    val finance = LocalFinanceColors.current
    LedgerCard {
        entries.forEachIndexed { index, summary ->
            var menuOpen by remember { mutableStateOf(false) }
            val amountColor = when (summary.status) {
                BalanceStatus.THEY_OWE_ME -> finance.receiveText
                BalanceStatus.I_OWE -> finance.oweText
                BalanceStatus.SETTLED -> finance.settledText
            }
            val directionSub = when (summary.status) {
                BalanceStatus.THEY_OWE_ME -> "Owes you"
                BalanceStatus.I_OWE -> "You owe"
                BalanceStatus.SETTLED -> "Settled"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPersonClick(summary.person.id) }
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PersonAvatar(
                    name = summary.person.nickname?.takeIf { it.isNotBlank() } ?: summary.person.name,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = summary.person.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        if (!summary.person.nickname.isNullOrBlank()) add("“${summary.person.nickname}”")
                        if (!summary.person.relationship.isNullOrBlank()) add(summary.person.relationship)
                        if (!summary.person.phone.isNullOrBlank()) add(summary.person.phone)
                        if (summary.person.isArchived) add("Archived")
                    }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = MoneyUtils.formatAmount(abs(summary.netBalanceWithMePaise), currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = amountColor
                    )
                    Text(
                        text = directionSub,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (summary.status == BalanceStatus.SETTLED) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            amountColor
                        }
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "More options for ${summary.person.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(if (summary.person.isPinned) "Unpin" else "Pin to top") },
                            onClick = { menuOpen = false; onTogglePin(summary.person, !summary.person.isPinned) }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit details") },
                            onClick = { menuOpen = false; onEdit(summary.person) }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (summary.person.isArchived) "Restore" else "Archive",
                                    color = if (summary.person.isArchived) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { menuOpen = false; onArchive(summary.person) }
                        )
                    }
                }
            }
            if (index < entries.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 70.dp, end = 14.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    thickness = 0.8.dp
                )
            }
        }
    }
}
