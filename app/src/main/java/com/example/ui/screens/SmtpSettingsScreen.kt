package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiProtectedSetup
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EmailValidator
import com.example.data.model.SmtpConfig
import com.example.data.model.SmtpPresets
import com.example.data.model.SmtpSecurity
import com.example.ui.SmtpTestState
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoFontFamily

@Composable
fun SmtpSettingsScreen(
    config: SmtpConfig,
    testState: SmtpTestState,
    activeRecipientCount: Int,
    onSave: (SmtpConfig) -> Unit,
    onVerify: (SmtpConfig) -> Unit,
    onSendTestEmail: (SmtpConfig) -> Unit,
    onClearTestState: () -> Unit,
    onUnsavedChangesChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current

    var host by remember(config.host) { mutableStateOf(config.host) }
    var portText by remember(config.port) { mutableStateOf(config.port.toString()) }
    var security by remember(config.security) { mutableStateOf(config.security) }
    var username by remember(config.username) { mutableStateOf(config.username) }
    var password by remember(config.password) { mutableStateOf(config.password) }
    var fromEmail by remember(config.fromEmail) { mutableStateOf(config.fromEmail) }
    var fromName by remember(config.fromName) { mutableStateOf(config.fromName) }
    var passwordVisible by remember { mutableStateOf(false) }
    var presetHint by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isDirty = host.trim() != config.host.trim() ||
        portText.trim() != config.port.toString() ||
        security != config.security ||
        username.trim() != config.username.trim() ||
        password != config.password ||
        fromEmail.trim() != config.fromEmail.trim() ||
        fromName.trim().ifEmpty { "RelaySMS" } != config.fromName.trim().ifEmpty { "RelaySMS" }

    LaunchedEffect(isDirty) {
        onUnsavedChangesChanged(isDirty)
    }

    LaunchedEffect(host, portText, security, username, password, fromEmail) {
        validationError = null
    }

    fun buildDraftConfig(): SmtpConfig = SmtpConfig(
        host = host.trim(),
        port = portText.toIntOrNull() ?: security.defaultPort,
        security = security,
        username = username.trim(),
        password = password,
        fromEmail = fromEmail.trim(),
        fromName = fromName.trim().ifEmpty { "RelaySMS" },
        forwardingEnabled = config.forwardingEnabled,
        keepAliveEnabled = config.keepAliveEnabled,
        autoStartOnBoot = config.autoStartOnBoot,
        lastRecoveryTimestamp = config.lastRecoveryTimestamp,
        updateRepo = config.updateRepo,
        lastUpdateCheckTimestamp = config.lastUpdateCheckTimestamp,
    )

    fun validateDraft(draft: SmtpConfig): Boolean {
        if (!EmailValidator.isValidHost(draft.host)) {
            validationError = "Enter a valid SMTP server hostname (e.g., smtp.gmail.com)."
            return false
        }
        val parsedPort = portText.toIntOrNull()
        if (parsedPort == null || parsedPort !in 1..65535) {
            validationError = "Enter a port between 1 and 65535."
            return false
        }
        if (!EmailValidator.isValidEmail(draft.effectiveFromEmail)) {
            validationError = "Enter a valid username/email or sender (From) email."
            return false
        }
        if (draft.username.isNotBlank() && draft.password.isBlank()) {
            validationError = "Enter your SMTP password or app password."
            return false
        }
        return true
    }

    val isRunning = testState is SmtpTestState.Running

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Security notice pill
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
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.smtp_security_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Quick-fill provider presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.smtp_presets),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmtpPresets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    host = preset.host
                                    portText = preset.port.toString()
                                    security = preset.security
                                    presetHint = preset.hint
                                    onClearTestState()
                                },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("smtp_preset_${preset.id}"),
                            )
                        }
                    }
                    presetHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Server settings card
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Connection",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = host,
                                onValueChange = { host = it },
                                label = { Text(stringResource(R.string.smtp_host_label)) },
                                placeholder = { Text(stringResource(R.string.smtp_host_hint)) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("smtp_host_input"),
                            )
                            OutlinedTextField(
                                value = portText,
                                onValueChange = { value ->
                                    portText = value.filter { it.isDigit() }.take(5)
                                },
                                label = { Text(stringResource(R.string.smtp_port_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .width(100.dp)
                                    .testTag("smtp_port_input"),
                            )
                        }

                        Text(
                            text = stringResource(R.string.smtp_security_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SmtpSecurity.entries.forEach { mode ->
                                FilterChip(
                                    selected = security == mode,
                                    onClick = {
                                        security = mode
                                        if (portText.isBlank() || SmtpSecurity.entries.any { it.defaultPort.toString() == portText }) {
                                            portText = mode.defaultPort.toString()
                                        }
                                    },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("smtp_security_${mode.name.lowercase()}"),
                                )
                            }
                        }

                        if (security == SmtpSecurity.NONE) {
                            Text(
                                text = "Warning: Unencrypted SMTP transmits credentials without TLS. Use STARTTLS or SSL/TLS whenever possible.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            // Auth & Sender identity card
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
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Authentication & Sender",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text(stringResource(R.string.smtp_username_label)) },
                            placeholder = { Text(stringResource(R.string.smtp_username_hint)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smtp_username_input"),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(stringResource(R.string.smtp_password_label)) },
                            placeholder = { Text(stringResource(R.string.smtp_password_hint)) },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("toggle_smtp_password_visibility"),
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smtp_password_input"),
                        )
                        OutlinedTextField(
                            value = fromEmail,
                            onValueChange = { fromEmail = it },
                            label = { Text(stringResource(R.string.smtp_from_email_label)) },
                            placeholder = { Text("Defaults to username if blank") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smtp_from_email_input"),
                        )
                        OutlinedTextField(
                            value = fromName,
                            onValueChange = { fromName = it },
                            label = { Text(stringResource(R.string.smtp_from_name_label)) },
                            placeholder = { Text("RelaySMS") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smtp_from_name_input"),
                        )
                    }
                }
            }

            // Validation error
            if (validationError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            // Live SMTP test result banner
            item {
                AnimatedVisibility(visible = testState !is SmtpTestState.Idle) {
                    val (bg, fg, icon, text) = when (testState) {
                        is SmtpTestState.Running -> Quad(
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer,
                            null,
                            testState.action,
                        )
                        is SmtpTestState.Success -> Quad(
                            statusColors.sentContainer,
                            statusColors.sent,
                            Icons.Rounded.CheckCircle,
                            testState.message,
                        )
                        is SmtpTestState.Error -> Quad(
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.error,
                            Icons.Rounded.Error,
                            testState.message,
                        )
                        SmtpTestState.Idle -> Quad(
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.colorScheme.onSurface,
                            null,
                            "",
                        )
                    }
                    Surface(
                        color = bg,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smtp_test_result_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (icon == null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = fg,
                                )
                            } else {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = fg,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AnimatedVisibility(visible = isDirty) {
                        Surface(
                            color = statusColors.filteredContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smtp_unsaved_banner"),
                        ) {
                            Text(
                                text = "You have unsaved SMTP changes.",
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColors.filtered,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val draft = buildDraftConfig()
                            if (validateDraft(draft)) {
                                onSave(draft)
                            }
                        },
                        enabled = !isRunning,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_smtp_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.smtp_save_settings))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val draft = buildDraftConfig()
                                if (validateDraft(draft)) {
                                    onVerify(draft)
                                }
                            },
                            enabled = !isRunning,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("verify_smtp_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiProtectedSetup,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.smtp_verify_only))
                        }

                        OutlinedButton(
                            onClick = {
                                val draft = buildDraftConfig()
                                if (validateDraft(draft)) {
                                    onSendTestEmail(draft)
                                }
                            },
                            enabled = !isRunning,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("send_test_email_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MarkEmailRead,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Send Test")
                        }
                    }

                    Text(
                        text = if (activeRecipientCount > 0) {
                            "\"Send Test\" delivers to your $activeRecipientCount active global receiver email${if (activeRecipientCount == 1) "" else "s"}."
                        } else {
                            "\"Send Test\" delivers to your sender (From) email when no global receivers are added."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
