package com.example.data.repository

import android.content.Context
import com.example.data.local.EmailTemplateDao
import com.example.data.local.EmailTemplateEntity
import com.example.data.local.ForwardLogDao
import com.example.data.local.ForwardLogEntity
import com.example.data.local.ForwardingRuleDao
import com.example.data.local.ForwardingRuleEntity
import com.example.data.local.RecipientDao
import com.example.data.local.RecipientEntity
import com.example.data.model.EmailValidator
import com.example.data.model.ForwardStatus
import com.example.data.model.SmtpConfig
import com.example.data.preferences.SmtpCredentialStore
import com.example.domain.RuleMatcher
import com.example.smtp.SmtpClient
import com.example.smtp.SmtpResult
import com.example.util.NotificationHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class DispatchOutcome(
    val matchedRules: Int,
    val sentCount: Int,
    val failedCount: Int,
    val summaryMessage: String,
)

class RelayRepository(
    private val context: Context,
    private val ruleDao: ForwardingRuleDao,
    private val templateDao: EmailTemplateDao,
    private val recipientDao: RecipientDao,
    private val logDao: ForwardLogDao,
    private val smtpStore: SmtpCredentialStore,
    private val smtpClient: SmtpClient = SmtpClient(),
) {
    val rules: Flow<List<ForwardingRuleEntity>> = ruleDao.observeAll()
    val templates: Flow<List<EmailTemplateEntity>> = templateDao.observeAll()
    val recipients: Flow<List<RecipientEntity>> = recipientDao.observeAll()
    val logs: Flow<List<ForwardLogEntity>> = logDao.observeAll()
    val recentLogs: Flow<List<ForwardLogEntity>> = logDao.observeRecent(5)
    val smtpConfig: StateFlow<SmtpConfig> = smtpStore.configFlow

    // Rules
    suspend fun saveRule(rule: ForwardingRuleEntity): Long = ruleDao.upsert(rule)
    suspend fun deleteRule(rule: ForwardingRuleEntity) = ruleDao.delete(rule)
    suspend fun setRuleEnabled(id: Long, enabled: Boolean) = ruleDao.setEnabled(id, enabled)

    // Email Templates
    suspend fun ensureDefaultTemplates() {
        if (templateDao.count() == 0) {
            RuleMatcher.StarterTemplates.forEach { templateDao.upsert(it) }
        }
    }

    suspend fun saveTemplate(template: EmailTemplateEntity): Long {
        val id = templateDao.upsert(template)
        if (template.isDefault) {
            templateDao.setDefault(if (template.id == 0L) id else template.id)
        } else if (templateDao.getDefault() == null) {
            templateDao.setDefault(if (template.id == 0L) id else template.id)
        }
        return id
    }

    suspend fun setDefaultTemplate(id: Long) = templateDao.setDefault(id)

    suspend fun deleteTemplate(template: EmailTemplateEntity): Boolean {
        val all = templateDao.getAll()
        if (all.size <= 1) return false
        templateDao.delete(template)
        if (template.isDefault) {
            val replacement = all.firstOrNull { it.id != template.id }
            if (replacement != null) {
                templateDao.setDefault(replacement.id)
            }
        }
        return true
    }

    // Recipients
    suspend fun addRecipient(email: String, label: String): Result<Long> {
        val cleaned = email.trim()
        if (!EmailValidator.isValidEmail(cleaned)) {
            return Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        val existing = recipientDao.findByEmail(cleaned)
        if (existing != null) {
            return Result.failure(IllegalStateException("That email address is already added."))
        }
        val id = recipientDao.insert(
            RecipientEntity(email = cleaned, label = label.trim(), enabled = true),
        )
        return Result.success(id)
    }

    suspend fun deleteRecipient(recipient: RecipientEntity) = recipientDao.delete(recipient)
    suspend fun setRecipientEnabled(id: Long, enabled: Boolean) = recipientDao.setEnabled(id, enabled)

    // Logs
    suspend fun clearLogs() = logDao.clearAll()
    suspend fun deleteLog(id: Long) = logDao.deleteById(id)

    // SMTP config & background lifecycle
    fun saveSmtpConfig(config: SmtpConfig) {
        smtpStore.saveConfig(config)
        com.example.service.RelayServiceController.sync(context, smtpStore.currentConfig)
    }

    fun setForwardingEnabled(enabled: Boolean) {
        smtpStore.setForwardingEnabled(enabled)
        com.example.service.RelayServiceController.sync(context, smtpStore.currentConfig)
    }

    fun setKeepAliveEnabled(enabled: Boolean) {
        smtpStore.setKeepAliveEnabled(enabled)
        com.example.service.RelayServiceController.sync(context, smtpStore.currentConfig)
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        smtpStore.setAutoStartOnBoot(enabled)
    }

    fun recordRecoveryTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        smtpStore.recordRecoveryTimestamp(timestampMillis)
    }

    fun setUpdateRepo(repo: String) {
        smtpStore.setUpdateRepo(repo)
    }

    fun recordUpdateCheckTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        smtpStore.recordUpdateCheckTimestamp(timestampMillis)
    }

    suspend fun checkForUpdate(
        repoInput: String = smtpStore.currentConfig.updateRepo,
        currentVersion: String = com.example.BuildConfig.VERSION_NAME,
    ): com.example.update.UpdateCheckResult {
        val result = com.example.update.AppUpdateChecker.checkForUpdate(repoInput, currentVersion)
        if (result !is com.example.update.UpdateCheckResult.Error) {
            smtpStore.recordUpdateCheckTimestamp(System.currentTimeMillis())
        }
        return result
    }

    fun syncBackgroundService() {
        com.example.service.RelayServiceController.sync(context, smtpStore.currentConfig)
    }

    suspend fun verifySmtpConnection(config: SmtpConfig): SmtpResult =
        smtpClient.verifyConnection(config)

    suspend fun sendTestEmail(config: SmtpConfig): SmtpResult {
        val activeRecipients = recipientDao.getActiveRecipients().map { it.email }
        val targets = activeRecipients.ifEmpty {
            listOf(config.effectiveFromEmail).filter { EmailValidator.isValidEmail(it) }
        }
        if (targets.isEmpty()) {
            return SmtpResult.Failure("Add at least one receiver email address or set a From email.")
        }
        val subject = "[RelaySMS] Test Email"
        val body = buildString {
            appendLine("Your SMTP settings in RelaySMS are working correctly.")
            appendLine()
            appendLine("Server: ${config.host}:${config.port} (${config.security.label})")
            appendLine("Recipients: ${targets.joinToString(", ")}")
        }
        return smtpClient.sendEmail(config, targets, subject, body)
    }

    /**
     * Evaluates active rules against an SMS and relays matching messages over SMTP.
     * Used by both the real SmsReceiver and the in-app "Test Rules & Forward" simulator.
     */
    suspend fun processIncomingSms(
        sender: String,
        body: String,
        timestampMillis: Long = System.currentTimeMillis(),
        forceWhenPaused: Boolean = false,
    ): DispatchOutcome {
        val config = smtpStore.currentConfig
        if (!forceWhenPaused && !config.forwardingEnabled) {
            return DispatchOutcome(
                matchedRules = 0,
                sentCount = 0,
                failedCount = 0,
                summaryMessage = "Forwarding is paused.",
            )
        }

        val enabledRules = ruleDao.getEnabledRules()
        val activeGlobals = recipientDao.getActiveRecipients()
        val defaultTemplate = templateDao.getDefault()
        val dispatches = RuleMatcher.evaluateRules(
            rules = enabledRules,
            activeGlobalRecipients = activeGlobals,
            sender = sender,
            body = body,
            defaultTemplate = defaultTemplate,
            timestampMillis = timestampMillis,
        )

        if (dispatches.isEmpty()) {
            logDao.insert(
                ForwardLogEntity(
                    sender = sender,
                    body = body,
                    ruleName = "No matching rule",
                    status = ForwardStatus.FILTERED.name,
                    errorMessage = "Did not match any active keyword rule.",
                    timestamp = timestampMillis,
                ),
            )
            return DispatchOutcome(0, 0, 0, "No active rules matched this SMS.")
        }

        var sentCount = 0
        var failedCount = 0
        val messages = mutableListOf<String>()

        for (dispatch in dispatches) {
            if (dispatch.recipients.isEmpty()) {
                failedCount++
                logDao.insert(
                    ForwardLogEntity(
                        sender = sender,
                        body = body,
                        ruleName = dispatch.rule.name,
                        subject = dispatch.subject,
                        status = ForwardStatus.FAILED.name,
                        errorMessage = "No active receiver email addresses configured.",
                        timestamp = timestampMillis,
                    ),
                )
                messages.add("${dispatch.rule.name}: no recipients")
                continue
            }

            if (!config.isConfigured) {
                failedCount++
                logDao.insert(
                    ForwardLogEntity(
                        sender = sender,
                        body = body,
                        ruleName = dispatch.rule.name,
                        recipientsCsv = dispatch.recipients.joinToString(", "),
                        subject = dispatch.subject,
                        status = ForwardStatus.FAILED.name,
                        errorMessage = "SMTP server is not configured yet.",
                        timestamp = timestampMillis,
                    ),
                )
                messages.add("${dispatch.rule.name}: SMTP not configured")
                continue
            }

            val emailBody = RuleMatcher.buildEmailBody(
                sender = sender,
                body = body,
                ruleName = dispatch.rule.name,
                matchedKeywords = dispatch.matchedKeywords,
                timestampMillis = timestampMillis,
                bodyTemplate = dispatch.effectiveBodyTemplate,
            )

            when (val result = smtpClient.sendEmail(config, dispatch.recipients, dispatch.subject, emailBody)) {
                is SmtpResult.Success -> {
                    sentCount++
                    logDao.insert(
                        ForwardLogEntity(
                            sender = sender,
                            body = body,
                            ruleName = dispatch.rule.name,
                            recipientsCsv = dispatch.recipients.joinToString(", "),
                            subject = dispatch.subject,
                            status = ForwardStatus.SENT.name,
                            timestamp = timestampMillis,
                        ),
                    )
                    messages.add("${dispatch.rule.name}: ${result.message}")
                    NotificationHelper.postForwardNotification(
                        context = context,
                        title = "SMS forwarded (${dispatch.rule.name})",
                        content = "From $sender → ${dispatch.recipients.joinToString(", ")}",
                        isError = false,
                    )
                }

                is SmtpResult.Failure -> {
                    failedCount++
                    logDao.insert(
                        ForwardLogEntity(
                            sender = sender,
                            body = body,
                            ruleName = dispatch.rule.name,
                            recipientsCsv = dispatch.recipients.joinToString(", "),
                            subject = dispatch.subject,
                            status = ForwardStatus.FAILED.name,
                            errorMessage = result.message,
                            timestamp = timestampMillis,
                        ),
                    )
                    messages.add("${dispatch.rule.name}: ${result.message}")
                    NotificationHelper.postForwardNotification(
                        context = context,
                        title = "SMS forward failed",
                        content = result.message,
                        isError = true,
                    )
                }
            }
        }

        return DispatchOutcome(
            matchedRules = dispatches.size,
            sentCount = sentCount,
            failedCount = failedCount,
            summaryMessage = messages.joinToString(" • "),
        )
    }

    suspend fun retryLog(log: ForwardLogEntity): SmtpResult {
        val config = smtpStore.currentConfig
        if (!config.isConfigured) {
            return SmtpResult.Failure("SMTP server is not configured.")
        }
        val targets = log.recipientsList.ifEmpty {
            recipientDao.getActiveRecipients().map { it.email }
        }
        if (targets.isEmpty()) {
            return SmtpResult.Failure("No valid receiver email addresses available.")
        }
        val defaultTemplate = templateDao.getDefault()
        val subject = log.subject.ifBlank { "[SMS] From ${log.sender}" }
        val emailBody = RuleMatcher.buildEmailBody(
            sender = log.sender,
            body = log.body,
            ruleName = log.ruleName.ifBlank { "Retry" },
            matchedKeywords = emptyList(),
            timestampMillis = log.timestamp,
            bodyTemplate = defaultTemplate?.bodyTemplate ?: RuleMatcher.DefaultBodyTemplate,
        )
        return when (val result = smtpClient.sendEmail(config, targets, subject, emailBody)) {
            is SmtpResult.Success -> {
                logDao.update(
                    log.copy(
                        recipientsCsv = targets.joinToString(", "),
                        subject = subject,
                        status = ForwardStatus.SENT.name,
                        errorMessage = null,
                    ),
                )
                result
            }
            is SmtpResult.Failure -> {
                logDao.update(
                    log.copy(
                        status = ForwardStatus.FAILED.name,
                        errorMessage = result.message,
                    ),
                )
                result
            }
        }
    }
}
