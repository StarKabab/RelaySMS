package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RecipientEntity
import com.example.data.model.EmailValidator
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.MonoFontFamily

@Composable
fun RecipientsScreen(
    recipients: List<RecipientEntity>,
    onAddRecipient: (email: String, label: String, onResult: (Result<Long>) -> Unit) -> Unit,
    onToggleRecipient: (Long, Boolean) -> Unit,
    onDeleteRecipient: (RecipientEntity) -> Unit,
    onUnsavedChangesChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var emailInput by remember { mutableStateOf("") }
    var labelInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var recipientToDelete by remember { mutableStateOf<RecipientEntity?>(null) }

    androidx.compose.runtime.LaunchedEffect(emailInput, labelInput) {
        onUnsavedChangesChanged(emailInput.isNotBlank() || labelInput.isNotBlank())
    }

    fun submitEmail() {
        val parsed = EmailValidator.parseEmailList(emailInput)
        if (parsed.isEmpty()) {
            errorMessage = "Enter at least one email address."
            return
        }
        val firstInvalid = parsed.firstOrNull { !EmailValidator.isValidEmail(it) }
        if (firstInvalid != null) {
            errorMessage = "Invalid email address: $firstInvalid"
            return
        }
        val label = labelInput.trim()
        var hadError: String? = null
        parsed.forEachIndexed { index, email ->
            onAddRecipient(email, if (parsed.size == 1) label else "") { result ->
                if (result.isFailure) {
                    hadError = result.exceptionOrNull()?.message
                    errorMessage = hadError
                } else if (index == parsed.lastIndex && hadError == null) {
                    emailInput = ""
                    labelInput = ""
                    errorMessage = null
                }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Add multiple email addresses card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.recipients_input_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = {
                                emailInput = it
                                errorMessage = null
                            },
                            label = { Text("Email address(es)") },
                            placeholder = { Text("you@example.com, team@example.com") },
                            supportingText = {
                                Text(
                                    text = errorMessage
                                        ?: "Separate multiple emails with commas to add them together.",
                                    color = if (errorMessage != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            },
                            isError = errorMessage != null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recipient_email_input"),
                        )
                        OutlinedTextField(
                            value = labelInput,
                            onValueChange = { labelInput = it },
                            label = { Text(stringResource(R.string.recipients_note_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitEmail() }),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recipient_label_input"),
                        )
                        Button(
                            onClick = { submitEmail() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_recipient_button"),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Receiver Email")
                        }
                    }
                }
            }

            // Helpful info note
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = "All active emails here receive SMS messages from rules set to \"Global receivers\". You can also assign custom email lists inside individual rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            if (recipients.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AlternateEmail,
                        title = stringResource(R.string.recipients_empty_title),
                        description = stringResource(R.string.recipients_empty_desc),
                    )
                }
            } else {
                item {
                    val activeCount = recipients.count { it.enabled }
                    Text(
                        text = "$activeCount of ${recipients.size} active",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                items(recipients, key = { it.id }) { recipient ->
                    RecipientRowCard(
                        recipient = recipient,
                        onToggle = { onToggleRecipient(recipient.id, it) },
                        onDelete = { recipientToDelete = recipient },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    recipientToDelete?.let { recipient ->
        AlertDialog(
            onDismissRequest = { recipientToDelete = null },
            title = { Text("Remove receiver email?") },
            text = { Text("Messages will no longer be forwarded to ${recipient.email}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRecipient(recipient)
                        recipientToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_recipient_button"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { recipientToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun RecipientRowCard(
    recipient: RecipientEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val initial = recipient.label.firstOrNull()?.uppercaseChar()
        ?: recipient.email.firstOrNull()?.uppercaseChar()
        ?: '@'

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recipient_card_${recipient.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (recipient.enabled) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (recipient.enabled) 0.5.dp else 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (recipient.enabled) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (recipient.enabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recipient.email,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                    color = if (recipient.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (recipient.label.isNotBlank()) {
                    Text(
                        text = recipient.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Switch(
                checked = recipient.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("toggle_recipient_${recipient.id}"),
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_recipient_${recipient.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove ${recipient.email}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
