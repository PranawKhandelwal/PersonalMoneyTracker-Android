package com.personalmoneytracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personalmoneytracker.domain.model.Person

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonFormDialog(
    initialPerson: Person? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String?, notes: String?, nickname: String?, email: String?, address: String?, relationship: String?, tags: List<String>) -> Unit
) {
    var name by remember(initialPerson) { mutableStateOf(initialPerson?.name.orEmpty()) }
    var phone by remember(initialPerson) { mutableStateOf(initialPerson?.phone.orEmpty()) }
    var notes by remember(initialPerson) { mutableStateOf(initialPerson?.notes.orEmpty()) }
    var nickname by remember(initialPerson) { mutableStateOf(initialPerson?.nickname.orEmpty()) }
    var email by remember(initialPerson) { mutableStateOf(initialPerson?.email.orEmpty()) }
    var address by remember(initialPerson) { mutableStateOf(initialPerson?.address.orEmpty()) }
    var relationship by remember(initialPerson) { mutableStateOf(initialPerson?.relationship.orEmpty()) }
    var tags by remember(initialPerson) { mutableStateOf(initialPerson?.tags.orEmpty().joinToString(", ")) }
    var showMoreDetails by remember(initialPerson) {
        mutableStateOf(
            initialPerson != null && (
                !initialPerson.nickname.isNullOrBlank() ||
                    !initialPerson.email.isNullOrBlank() ||
                    !initialPerson.address.isNullOrBlank() ||
                    initialPerson.tags.isNotEmpty() ||
                    !initialPerson.notes.isNullOrBlank()
                )
        )
    }
    var nameError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initialPerson == null) "Add person" else "Edit person",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = null
                },
                label = { Text("Full Name *") },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone number (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = relationship,
                onValueChange = { relationship = it },
                label = { Text("Relationship / group (optional)") },
                placeholder = { Text("Friend, family, roommate…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            TextButton(onClick = { showMoreDetails = !showMoreDetails }) {
                Text(if (showMoreDetails) "Hide optional details" else "More details (nickname, email, tags, notes)")
            }

            if (showMoreDetails) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags") },
                    placeholder = { Text("Friends, College") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameError = "Full name is required"
                    } else {
                        onSave(
                            trimmed,
                            phone.trim().ifEmpty { null },
                            notes.trim().ifEmpty { null },
                            nickname.trim().ifEmpty { null },
                            email.trim().ifEmpty { null },
                            address.trim().ifEmpty { null },
                            relationship.trim().ifEmpty { null },
                            tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (initialPerson == null) "Add person" else "Save changes")
            }
        }
    }
}
