package com.personalmoneytracker.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.data.preferences.DisplayOptions
import com.personalmoneytracker.domain.model.CurrencyOption
import com.personalmoneytracker.domain.util.*

@Composable
private fun ChoiceStrip(label: String, choices: List<String>, selected: Int, change: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            choices.forEachIndexed { i, name ->
                FilterChip(i == selected, { change(i) }, label = { Text(name) })
            }
        }
    }
}

@Composable
private fun ToggleOption(label: String, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(enabled, change)
    }
}

@Composable
fun DisplayControls(d: DisplayOptions, currency: CurrencyOption, change: (DisplayOptions) -> Unit) {
    val accents = listOf("0F5C46", "345DE4", "9139C5", "BA4820", "A32D63", "34383F")
    var hex by remember(d.accent) { mutableStateOf(d.accent) }
    Text("Accent colour", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        accents.forEachIndexed { index, code ->
            val label = listOf("Forest","Ocean","Orchid","Amber","Berry","Slate")[index]
            FilterChip(d.accent == code, { change(d.copy(accent = code)) },
                modifier = Modifier.padding(end = 6.dp),
                leadingIcon = { Box(Modifier.size(16.dp).background(Color(0xff000000L or code.toLong(16)), CircleShape)) },
                label = { Text(label) })
        }
    }
    OutlinedTextField(hex, { hex = it.uppercase().filter { c -> c in "0123456789ABCDEF" }.take(6) },
        prefix = { Text("#") }, label = { Text("Custom colour") }, singleLine = true,
        trailingIcon = { TextButton(enabled = hex.length == 6 && hex != d.accent, onClick = { change(d.copy(accent = hex)) }) { Text("Apply") } })
    val sizes = listOf(90,100,110,125)
    ChoiceStrip("Text size", sizes.map { it.toString() + "%" }, sizes.indexOf(d.font)) { change(d.copy(font = sizes[it])) }
    ChoiceStrip("Interface density", listOf("Compact","Standard","Roomy"), (d.density-90)/10) { change(d.copy(density = 90+it*10)) }
    ToggleOption("Reduce motion", d.reduceMotion) { change(d.copy(reduceMotion = it)) }
    ToggleOption("Touch feedback", d.haptics) { change(d.copy(haptics = it)) }
    HorizontalDivider()
    Text("Regional formats", style = MaterialTheme.typography.titleMedium)
    ChoiceStrip("Date", listOf("Day month year","DD/MM/YYYY","MM/DD/YYYY","YYYY-MM-DD"),d.date) { change(d.copy(date = it)) }
    ChoiceStrip("Digit grouping", listOf("By currency","Indian","International"),d.grouping) { change(d.copy(grouping = it)) }
    ToggleOption("Always show two decimals", d.decimals) { change(d.copy(decimals = it)) }
    Text("Preview  ·  " + DateUtils.formatDate(System.currentTimeMillis()) + "  ·  " +
        MoneyUtils.formatAmount(12345600, currency), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary)
    TextButton(onClick = { change(DisplayOptions()) }) { Text("Restore display defaults") }
    HorizontalDivider()
}
