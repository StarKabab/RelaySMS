package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EmailTemplateEntity
import com.example.data.local.ForwardingRuleEntity
import com.example.data.model.EmailValidator
import com.example.data.model.MatchMode
import com.example.domain.RuleMatcher
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.theme.MonoFontFamily
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.rememberUpdatedState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RuleEditorSheet(
    existingRule: ForwardingRuleEntity?,
    templates: List<EmailTemplateEntity>,
    activeGlobalRecipientCount: Int,
    onDismiss: () -> Unit,
    onSave: (ForwardingRuleEntity) -> Unit,
) {
    val defaultTemplate = remember(templates) {
        templates.firstOrNull { it.isDefault } ?: templates.firstOrNull()
    }
    val initialName = remember(existingRule) { existingRule?.name.orEmpty() }
    val initialMatchMode = remember(existingRule) { existingRule?.matchModeEnum ?: MatchMode.CONTAINS_ANY }
    val initialKeywords = remember(existingRule) { existingRule?.keywords.orEmpty() }
    val initialCaseSensitive = remember(existingRule) { existingRule?.caseSensitive ?: false }
    val initialSenderFilter = remember(existingRule) { existingRule?.senderFilter.orEmpty() }
    val initialSubjectTemplate = remember(existingRule, defaultTemplate) {
        existingRule?.subjectTemplate
            ?: defaultTemplate?.subjectTemplate
            ?: RuleMatcher.DefaultSubjectTemplate
    }
    val initialBodyTemplate = remember(existingRule) { existingRule?.bodyTemplate.orEmpty() }
    val initialUseGlobal = remember(existingRule) { existingRule?.useGlobalRecipients ?: true }
    val initialCustomEmails = remember(existingRule) { existingRule?.customRecipientsList.orEmpty() }

    var name by remember { mutableStateOf(initialName) }
    var matchMode by remember { mutableStateOf(initialMatchMode) }
    var keywords by remember { mutableStateOf(initialKeywords) }
    var caseSensitive by remember { mutableStateOf(initialCaseSensitive) }
    var senderFilter by remember { mutableStateOf(initialSenderFilter) }
    var subjectTemplate by remember { mutableStateOf(initialSubjectTemplate) }
    var bodyTemplate by remember { mutableStateOf(initialBodyTemplate) }
    var useGlobalRecipients by remember { mutableStateOf(initialUseGlobal) }
    var customEmails by remember { mutableStateOf(initialCustomEmails) }
    var customEmailInput by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val isDirty = name != initialName ||
        matchMode != initialMatchMode ||
        keywords != initialKeywords ||
        caseSensitive != initialCaseSensitive ||
        senderFilter != initialSenderFilter ||
        subjectTemplate != initialSubjectTemplate ||
        bodyTemplate != initialBodyTemplate ||
        useGlobalRecipients != initialUseGlobal ||
        customEmails != initialCustomEmails ||
        customEmailInput.isNotBlank()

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

    BackHandler(enabled = isDirty) {
        showDiscardDialog = true
    }

    val previewKeywords = remember(keywords, matchMode) {
        when (matchMode) {
            MatchMode.FORWARD_ALL -> emptyList()
            MatchMode.EXACT_TEXT -> listOf(keywords.trim()).filter { it.isNotEmpty() }
            else -> keywords.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    fun tryAddCustomEmail() {
        val parsed = EmailValidator.parseEmailList(customEmailInput)
        if (parsed.isEmpty()) return
        val invalid = parsed.firstOrNull { !EmailValidator.isValidEmail(it) }
        if (invalid != null) {
            emailError = "Invalid email: $invalid"
            return
        }
        val merged = (customEmails + parsed).distinctBy { it.lowercase() }
        customEmails = merged
        customEmailInput = ""
        emailError = null
    }

    fun trySaveRule(): Boolean {
        if (!useGlobalRecipients && customEmailInput.isNotBlank()) {
            tryAddCustomEmail()
            if (emailError != null) return false
        }
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            formError = "Enter a name for this rule."
            return false
        }
        if (matchMode != MatchMode.FORWARD_ALL && keywords.trim().isEmpty()) {
            formError = "Enter at least one keyword or text string."
            return false
        }
        if (!useGlobalRecipients && customEmails.isEmpty()) {
            formError = "Add at least one custom receiver email address."
            return false
        }
        onSave(
            ForwardingRuleEntity(
                id = existingRule?.id ?: 0L,
                name = trimmedName,
                matchMode = matchMode.name,
                keywords = if (matchMode == MatchMode.FORWARD_ALL) "" else keywords.trim(),
                caseSensitive = caseSensitive,
                senderFilter = senderFilter.trim(),
                subjectTemplate = subjectTemplate.trim()
                    .ifEmpty { defaultTemplate?.subjectTemplate ?: RuleMatcher.DefaultSubjectTemplate },
                bodyTemplate = bodyTemplate.trim(),
                useGlobalRecipients = useGlobalRecipients,
                customRecipientsCsv = customEmails.joinToString(", "),
                enabled = existingRule?.enabled ?: true,
                createdAt = existingRule?.createdAt ?: System.currentTimeMillis(),
            ),
        )
        return true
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
                text = if (existingRule == null) {
                    stringResource(R.string.rule_editor_new)
                } else {
                    stringResource(R.string.rule_editor_edit)
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    formError = null
                },
                label = { Text(stringResource(R.string.rule_name_label)) },
                placeholder = { Text(stringResource(R.string.rule_name_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_name_input"),
            )

            Text(
                text = stringResource(R.string.rule_match_mode),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MatchMode.entries.forEach { mode ->
                    FilterChip(
                        selected = matchMode == mode,
                        onClick = {
                            matchMode = mode
                            formError = null
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("match_mode_${mode.name.lowercase()}"),
                    )
                }
            }
            Text(
                text = matchMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (matchMode != MatchMode.FORWARD_ALL) {
                OutlinedTextField(
                    value = keywords,
                    onValueChange = {
                        keywords = it
                        formError = null
                    },
                    label = { Text(stringResource(R.string.rule_keywords_label)) },
                    placeholder = {
                        Text(
                            if (matchMode == MatchMode.EXACT_TEXT) {
                                stringResource(R.string.rule_exact_hint)
                            } else {
                                stringResource(R.string.rule_keywords_hint)
                            },
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_keywords_input"),
                )

                if (previewKeywords.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        previewKeywords.forEach { kw ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = kw,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.rule_case_sensitive),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(
                        checked = caseSensitive,
                        onCheckedChange = { caseSensitive = it },
                        modifier = Modifier.testTag("rule_case_sensitive_switch"),
                    )
                }
            }

            OutlinedTextField(
                value = senderFilter,
                onValueChange = { senderFilter = it },
                label = { Text(stringResource(R.string.rule_sender_filter_label)) },
                placeholder = { Text(stringResource(R.string.rule_sender_filter_hint)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_sender_filter_input"),
            )

            OutlinedTextField(
                value = subjectTemplate,
                onValueChange = { subjectTemplate = it },
                label = { Text(stringResource(R.string.rule_subject_template_label)) },
                placeholder = { Text(stringResource(R.string.rule_subject_template_hint)) },
                supportingText = { Text("Supports {sender}, {rule}, {keywords}, {date}, {time}") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_subject_input"),
            )

            if (templates.isNotEmpty()) {
                Text(
                    text = "Load from email template",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    templates.forEach { tpl ->
                        AssistChip(
                            onClick = {
                                subjectTemplate = tpl.subjectTemplate
                                bodyTemplate = tpl.bodyTemplate
                            },
                            label = { Text(tpl.name) },
                            modifier = Modifier.testTag("rule_load_template_${tpl.id}"),
                        )
                    }
                    if (bodyTemplate.isNotBlank()) {
                        AssistChip(
                            onClick = { bodyTemplate = "" },
                            label = { Text("Use Default") },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = bodyTemplate,
                onValueChange = { bodyTemplate = it },
                label = { Text(stringResource(R.string.template_body_label)) },
                placeholder = { Text(stringResource(R.string.template_body_hint)) },
                minLines = 3,
                maxLines = 7,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rule_body_template_input"),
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

            HorizontalDivider()

            Text(
                text = stringResource(R.string.rule_recipients_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                RadioButton(
                    selected = useGlobalRecipients,
                    onClick = { useGlobalRecipients = true },
                    modifier = Modifier.testTag("rule_global_recipients_radio"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${stringResource(R.string.rule_use_global_recipients)} ($activeGlobalRecipientCount active)",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                RadioButton(
                    selected = !useGlobalRecipients,
                    onClick = { useGlobalRecipients = false },
                    modifier = Modifier.testTag("rule_custom_recipients_radio"),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.rule_use_custom_recipients),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (!useGlobalRecipients) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customEmailInput,
                        onValueChange = {
                            customEmailInput = it
                            emailError = null
                        },
                        placeholder = { Text("alice@example.com, bob@example.com") },
                        isError = emailError != null,
                        supportingText = emailError?.let { err -> { Text(err) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { tryAddCustomEmail() }),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rule_custom_email_input"),
                    )
                    IconButton(
                        onClick = { tryAddCustomEmail() },
                        modifier = Modifier.testTag("rule_add_custom_email_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add receiver email",
                        )
                    }
                }
                if (customEmails.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        customEmails.forEach { email ->
                            InputChip(
                                selected = true,
                                onClick = { customEmails = customEmails - email },
                                label = {
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove $email",
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            formError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { requestDismiss() }) {
                    Text(stringResource(R.string.action_cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { trySaveRule() },
                    modifier = Modifier.testTag("save_rule_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDiscardDialog) {
        UnsavedChangesDialog(
            title = "Exit without saving rule?",
            message = "You have unsaved rule changes. Save them before closing or keep editing?",
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
            onSave = {
                showDiscardDialog = false
                trySaveRule()
            },
        )
    }
}
