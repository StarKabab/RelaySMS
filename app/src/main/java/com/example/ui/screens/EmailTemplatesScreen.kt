package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EmailTemplateEntity
import com.example.domain.RuleMatcher
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.rememberUpdatedState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun EmailTemplatesScreen(
    templates: List<EmailTemplateEntity>,
    onSaveTemplate: (EmailTemplateEntity) -> Unit,
    onSetDefault: (EmailTemplateEntity) -> Unit,
    onDeleteTemplate: (EmailTemplateEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingTemplate by remember { mutableStateOf<EmailTemplateEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var templateToDelete by remember { mutableStateOf<EmailTemplateEntity?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Your Default template formats every forwarded email unless a rule defines its own custom subject or body template. Placeholders like {sender}, {body}, {rule}, {keywords}, {date}, and {time} are replaced automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (templates.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Description,
                        title = stringResource(R.string.templates_empty_title),
                        description = stringResource(R.string.templates_empty_desc),
                        buttonLabel = stringResource(R.string.templates_add),
                        onButtonClick = {
                            editingTemplate = null
                            showEditor = true
                        },
                        buttonTestTag = "empty_add_template_button",
                    )
                }
            } else {
                items(templates, key = { it.id }) { template ->
                    TemplateCard(
                        template = template,
                        canDelete = templates.size > 1,
                        onSetDefault = { onSetDefault(template) },
                        onEdit = {
                            editingTemplate = template
                            showEditor = true
                        },
                        onDelete = { templateToDelete = template },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingTemplate = null
                showEditor = true
            },
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.templates_add)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_template_fab"),
        )
    }

    if (showEditor) {
        TemplateEditorSheet(
            existingTemplate = editingTemplate,
            onDismiss = {
                showEditor = false
                editingTemplate = null
            },
            onSave = { template ->
                onSaveTemplate(template)
                showEditor = false
                editingTemplate = null
            },
        )
    }

    templateToDelete?.let { template ->
        AlertDialog(
            onDismissRequest = { templateToDelete = null },
            title = { Text(stringResource(R.string.template_delete_title)) },
            text = { Text("\"${template.name}\" — ${stringResource(R.string.template_delete_desc)}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTemplate(template)
                        templateToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_template_button"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { templateToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun TemplateCard(
    template: EmailTemplateEntity,
    canDelete: Boolean,
    onSetDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val statusColors = LocalStatusColors.current

    Card(
        onClick = onEdit,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("template_card_${template.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (template.isDefault) 1.5.dp else 0.5.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (template.isDefault) {
                    Surface(
                        color = statusColors.sentContainer,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusColors.sent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.templates_default_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.sent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Subject",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = template.subjectTemplate,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = template.bodyTemplate,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(10.dp),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!template.isDefault) {
                    TextButton(
                        onClick = onSetDefault,
                        modifier = Modifier.testTag("set_default_template_${template.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StarOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.templates_set_default))
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = statusColors.sent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Active default",
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColors.sent,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_template_${template.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.action_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_template_${template.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TemplateEditorSheet(
    existingTemplate: EmailTemplateEntity?,
    onDismiss: () -> Unit,
    onSave: (EmailTemplateEntity) -> Unit,
) {
    val initialName = remember(existingTemplate) { existingTemplate?.name.orEmpty() }
    val initialSubject = remember(existingTemplate) {
        existingTemplate?.subjectTemplate ?: RuleMatcher.DefaultSubjectTemplate
    }
    val initialBody = remember(existingTemplate) {
        existingTemplate?.bodyTemplate ?: RuleMatcher.DefaultBodyTemplate
    }
    val initialDefault = remember(existingTemplate) { existingTemplate?.isDefault ?: false }

    var name by remember { mutableStateOf(initialName) }
    var subjectTemplate by remember { mutableStateOf(initialSubject) }
    var bodyTemplate by remember { mutableStateOf(initialBody) }
    var isDefault by remember { mutableStateOf(initialDefault) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val isDirty = name != initialName ||
        subjectTemplate != initialSubject ||
        bodyTemplate != initialBody ||
        isDefault != initialDefault

    val currentIsDirty by rememberUpdatedState(isDirty)

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden && currentIsDirty) {
                showDiscardDialog = true
                false
            } else {
                true
            }
        },
    )

    fun requestDismiss() {
        if (isDirty) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    fun trySaveTemplate(): Boolean {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            errorMessage = "Enter a name for this template."
            return false
        }
        if (subjectTemplate.trim().isEmpty()) {
            errorMessage = "Enter a subject template."
            return false
        }
        if (bodyTemplate.trim().isEmpty()) {
            errorMessage = "Enter a body template."
            return false
        }
        onSave(
            EmailTemplateEntity(
                id = existingTemplate?.id ?: 0L,
                name = trimmedName,
                subjectTemplate = subjectTemplate.trim(),
                bodyTemplate = bodyTemplate,
                isDefault = isDefault,
                createdAt = existingTemplate?.createdAt ?: System.currentTimeMillis(),
            ),
        )
        return true
    }

    BackHandler(enabled = isDirty) {
        showDiscardDialog = true
    }

    val sampleTime = remember { System.currentTimeMillis() }
    val previewSubject = remember(subjectTemplate, name) {
        RuleMatcher.buildSubjectFromTemplate(
            subjectTemplate = subjectTemplate,
            sender = "+15550199",
            ruleName = "Bank Alerts",
            matchedKeywords = listOf("OTP", "code"),
            timestampMillis = sampleTime,
        )
    }
    val previewBody = remember(bodyTemplate) {
        RuleMatcher.buildEmailBody(
            sender = "+15550199",
            body = "Your verification code is 482910. Valid for 10 minutes.",
            ruleName = "Bank Alerts",
            matchedKeywords = listOf("OTP", "code"),
            timestampMillis = sampleTime,
            bodyTemplate = bodyTemplate,
        )
    }

    ModalBottomSheet(
        onDismissRequest = { requestDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (existingTemplate == null) {
                    stringResource(R.string.template_editor_new)
                } else {
                    stringResource(R.string.template_editor_edit)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.template_name_label)) },
                placeholder = { Text(stringResource(R.string.template_name_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_name_input"),
            )

            OutlinedTextField(
                value = subjectTemplate,
                onValueChange = {
                    subjectTemplate = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.template_subject_label)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_subject_input"),
            )

            Text(
                text = "Insert into subject",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RuleMatcher.SubjectPlaceholders.forEach { ph ->
                    AssistChip(
                        onClick = { subjectTemplate += ph.token },
                        label = {
                            Text(
                                text = ph.token,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            )
                        },
                    )
                }
            }

            OutlinedTextField(
                value = bodyTemplate,
                onValueChange = {
                    bodyTemplate = it
                    errorMessage = null
                },
                label = { Text(stringResource(R.string.template_body_label)) },
                minLines = 5,
                maxLines = 10,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_body_input"),
            )

            Text(
                text = "Insert into body",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RuleMatcher.BodyPlaceholders.forEach { ph ->
                    AssistChip(
                        onClick = { bodyTemplate += ph.token },
                        label = {
                            Text(
                                text = ph.token,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            )
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Use as default template",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Applies to rules without a custom template.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isDefault,
                    onCheckedChange = { isDefault = it },
                    modifier = Modifier.testTag("template_default_switch"),
                )
            }

            HorizontalDivider()

            Text(
                text = stringResource(R.string.template_live_preview),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Subject: $previewSubject",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = previewBody,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { requestDismiss() }) {
                    Text(stringResource(R.string.action_cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { trySaveTemplate() },
                    modifier = Modifier.testTag("save_template_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDiscardDialog) {
        UnsavedChangesDialog(
            title = "Exit without saving template?",
            message = "You have unsaved email template changes. Save them before closing or keep editing?",
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
            onSave = {
                showDiscardDialog = false
                trySaveTemplate()
            },
        )
    }
}
