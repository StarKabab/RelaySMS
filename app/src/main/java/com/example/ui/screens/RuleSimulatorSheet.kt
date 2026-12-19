package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EmailTemplateEntity
import com.example.data.local.ForwardingRuleEntity
import com.example.data.local.RecipientEntity
import com.example.domain.RuleMatcher
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleSimulatorSheet(
    rules: List<ForwardingRuleEntity>,
    templates: List<EmailTemplateEntity>,
    recipients: List<RecipientEntity>,
    isSending: Boolean,
    smtpConfigured: Boolean,
    onDismiss: () -> Unit,
    onSimulateAndForward: (sender: String, body: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val statusColors = LocalStatusColors.current

    var sender by remember { mutableStateOf("+15550199") }
    var body by remember { mutableStateOf("Your verification code is 482910. Do not share this OTP.") }

    val defaultTemplate = remember(templates) {
        templates.firstOrNull { it.isDefault } ?: templates.firstOrNull()
    }
    val activeGlobals = remember(recipients) { recipients.filter { it.enabled } }
    val enabledRules = remember(rules) { rules.filter { it.enabled } }
    val sampleTime = remember { System.currentTimeMillis() }
    val matchedDispatches = remember(enabledRules, activeGlobals, defaultTemplate, sender, body) {
        RuleMatcher.evaluateRules(
            rules = enabledRules,
            activeGlobalRecipients = activeGlobals,
            sender = sender,
            body = body,
            defaultTemplate = defaultTemplate,
            timestampMillis = sampleTime,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = stringResource(R.string.sim_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Preview which active rules match a message body in real time, and optionally send it through SMTP.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text(stringResource(R.string.sim_sender_label)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sim_sender_input"),
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(stringResource(R.string.sim_body_label)) },
                minLines = 3,
                maxLines = 6,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sim_body_input"),
            )

            Text(
                text = "${stringResource(R.string.sim_match_preview)} (${matchedDispatches.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (matchedDispatches.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.sim_no_match),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
                matchedDispatches.forEach { dispatch ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = statusColors.sentContainer),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = statusColors.sent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = dispatch.rule.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = statusColors.sent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (dispatch.matchedKeywords.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Matched: ${dispatch.matchedKeywords.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (dispatch.recipients.isEmpty()) {
                                    "Recipients: None configured"
                                } else {
                                    "To: ${dispatch.recipients.joinToString(", ")}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            val renderedBody = remember(dispatch, sender, body) {
                                RuleMatcher.buildEmailBody(
                                    sender = sender,
                                    body = body,
                                    ruleName = dispatch.rule.name,
                                    matchedKeywords = dispatch.matchedKeywords,
                                    timestampMillis = sampleTime,
                                    bodyTemplate = dispatch.effectiveBodyTemplate,
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text(
                                        text = "Subject: ${dispatch.subject}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = renderedBody,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!smtpConfigured) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Configure your SMTP server first to actually deliver test emails.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_close))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSimulateAndForward(sender.trim(), body) },
                    enabled = !isSending && body.isNotBlank(),
                    modifier = Modifier.testTag("sim_send_now_button"),
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.sim_send_now))
                    }
                }
            }
        }
    }
}
