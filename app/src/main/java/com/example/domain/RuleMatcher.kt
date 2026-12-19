package com.example.domain

import com.example.data.local.EmailTemplateEntity
import com.example.data.local.ForwardingRuleEntity
import com.example.data.local.RecipientEntity
import com.example.data.model.EmailValidator
import com.example.data.model.MatchMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TemplatePlaceholder(
    val token: String,
    val label: String,
    val description: String,
)

data class MatchedDispatch(
    val rule: ForwardingRuleEntity,
    val recipients: List<String>,
    val subject: String,
    val matchedKeywords: List<String>,
    val effectiveBodyTemplate: String,
)

object RuleMatcher {

    val SubjectPlaceholders = listOf(
        TemplatePlaceholder("{sender}", "Sender", "Sender phone or ID"),
        TemplatePlaceholder("{rule}", "Rule", "Matched rule name"),
        TemplatePlaceholder("{keywords}", "Keywords", "Matched keyword(s)"),
        TemplatePlaceholder("{date}", "Date", "Short date"),
        TemplatePlaceholder("{time}", "Time", "Local time"),
    )

    val BodyPlaceholders = listOf(
        TemplatePlaceholder("{sender}", "Sender", "Sender phone or ID"),
        TemplatePlaceholder("{body}", "SMS Body", "Full SMS message"),
        TemplatePlaceholder("{rule}", "Rule", "Matched rule name"),
        TemplatePlaceholder("{keywords}", "Keywords", "Matched keyword(s)"),
        TemplatePlaceholder("{date}", "Date", "Short date"),
        TemplatePlaceholder("{time}", "Time", "Local time"),
        TemplatePlaceholder("{timestamp}", "Timestamp", "Full date, time & zone"),
    )

    val DefaultSubjectTemplate = "[SMS] From {sender} — {rule}"

    val DefaultBodyTemplate = buildString {
        appendLine("Forwarded SMS via RelaySMS")
        appendLine("────────────────────────────────")
        appendLine("From:    {sender}")
        appendLine("Time:    {timestamp}")
        appendLine("Rule:    {rule}")
        appendLine("Matched: {keywords}")
        appendLine("────────────────────────────────")
        appendLine()
        append("{body}")
    }

    val StarterTemplates: List<EmailTemplateEntity>
        get() = listOf(
            EmailTemplateEntity(
                name = "Standard Detailed",
                subjectTemplate = DefaultSubjectTemplate,
                bodyTemplate = DefaultBodyTemplate,
                isDefault = true,
            ),
            EmailTemplateEntity(
                name = "Compact",
                subjectTemplate = "SMS from {sender}",
                bodyTemplate = "{body}\n\n— {sender} ({date} {time})",
                isDefault = false,
            ),
            EmailTemplateEntity(
                name = "OTP / Verification",
                subjectTemplate = "[OTP] Code from {sender}",
                bodyTemplate = "Sender: {sender}\nReceived: {time} ({date})\n\n{body}",
                isDefault = false,
            ),
            EmailTemplateEntity(
                name = "JSON Payload",
                subjectTemplate = "[SMS-JSON] {sender}",
                bodyTemplate = buildString {
                    appendLine("{")
                    appendLine("  \"sender\": \"{sender}\",")
                    appendLine("  \"rule\": \"{rule}\",")
                    appendLine("  \"keywords\": \"{keywords}\",")
                    appendLine("  \"timestamp\": \"{timestamp}\",")
                    appendLine("  \"body\": \"{body}\"")
                    append("}")
                },
                isDefault = false,
            ),
        )

    fun matchesRule(
        rule: ForwardingRuleEntity,
        sender: String,
        body: String,
    ): Pair<Boolean, List<String>> {
        if (!rule.enabled) return false to emptyList()

        val senderFilter = rule.senderFilter.trim()
        if (senderFilter.isNotEmpty()) {
            val senderTokens = senderFilter.split(',', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            if (senderTokens.isNotEmpty()) {
                val senderMatches = senderTokens.any { token ->
                    sender.contains(token, ignoreCase = !rule.caseSensitive)
                }
                if (!senderMatches) return false to emptyList()
            }
        }

        val ignoreCase = !rule.caseSensitive
        return when (rule.matchModeEnum) {
            MatchMode.FORWARD_ALL -> true to emptyList()

            MatchMode.EXACT_TEXT -> {
                val target = rule.keywords.trim()
                if (target.isEmpty()) {
                    false to emptyList()
                } else {
                    val matched = body.contains(target, ignoreCase = ignoreCase)
                    matched to if (matched) listOf(target) else emptyList()
                }
            }

            MatchMode.CONTAINS_ANY -> {
                val tokens = rule.keywordList
                if (tokens.isEmpty()) {
                    false to emptyList()
                } else {
                    val hits = tokens.filter { body.contains(it, ignoreCase = ignoreCase) }
                    hits.isNotEmpty() to hits
                }
            }

            MatchMode.CONTAINS_ALL -> {
                val tokens = rule.keywordList
                if (tokens.isEmpty()) {
                    false to emptyList()
                } else {
                    val hits = tokens.filter { body.contains(it, ignoreCase = ignoreCase) }
                    (hits.size == tokens.size) to hits
                }
            }
        }
    }

    fun resolveRecipients(
        rule: ForwardingRuleEntity,
        activeGlobalRecipients: List<RecipientEntity>,
    ): List<String> {
        val raw = if (rule.useGlobalRecipients) {
            activeGlobalRecipients.map { it.email }
        } else {
            rule.customRecipientsList
        }
        return raw
            .map { it.trim() }
            .filter { EmailValidator.isValidEmail(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }

    fun renderTemplate(
        template: String,
        sender: String,
        body: String,
        ruleName: String,
        matchedKeywords: List<String>,
        timestampMillis: Long,
        sanitizeAsJson: Boolean = false,
    ): String {
        val date = Date(timestampMillis)
        val dateText = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(date)
        val timeText = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(date)
        val fullTimestamp = SimpleDateFormat("EEE, MMM d, yyyy • HH:mm:ss z", Locale.getDefault()).format(date)
        val keywordLine = if (matchedKeywords.isEmpty()) {
            "Forward all (no keyword filter)"
        } else {
            matchedKeywords.joinToString(", ")
        }

        fun escapeIfNeeded(value: String): String =
            if (!sanitizeAsJson) {
                value
            } else {
                value
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\r", "\\r")
                    .replace("\n", "\\n")
                    .replace("\t", "\\t")
            }

        return template
            .replace("{sender}", escapeIfNeeded(sender.ifBlank { "Unknown" }))
            .replace("{body}", escapeIfNeeded(body))
            .replace("{rule}", escapeIfNeeded(ruleName.ifBlank { "Default" }))
            .replace("{keywords}", escapeIfNeeded(keywordLine))
            .replace("{date}", escapeIfNeeded(dateText))
            .replace("{time}", escapeIfNeeded(timeText))
            .replace("{timestamp}", escapeIfNeeded(fullTimestamp))
    }

    private fun looksLikeJsonTemplate(template: String): Boolean {
        val trimmed = template.trim()
        return trimmed.startsWith("{") && trimmed.endsWith("}") && trimmed.contains("\"{body}\"")
    }

    fun buildSubject(
        rule: ForwardingRuleEntity,
        sender: String,
        matchedKeywords: List<String> = emptyList(),
        timestampMillis: Long = System.currentTimeMillis(),
        fallbackSubjectTemplate: String = DefaultSubjectTemplate,
    ): String {
        val template = rule.subjectTemplate.trim()
            .ifEmpty { fallbackSubjectTemplate.trim() }
            .ifEmpty { DefaultSubjectTemplate }
        val rendered = renderTemplate(
            template = template,
            sender = sender,
            body = "",
            ruleName = rule.name,
            matchedKeywords = matchedKeywords,
            timestampMillis = timestampMillis,
        )
        return EmailValidator.sanitizeHeader(rendered)
    }

    fun buildSubjectFromTemplate(
        subjectTemplate: String,
        sender: String,
        ruleName: String,
        matchedKeywords: List<String> = emptyList(),
        timestampMillis: Long = System.currentTimeMillis(),
    ): String {
        val template = subjectTemplate.trim().ifEmpty { DefaultSubjectTemplate }
        val rendered = renderTemplate(
            template = template,
            sender = sender,
            body = "",
            ruleName = ruleName,
            matchedKeywords = matchedKeywords,
            timestampMillis = timestampMillis,
        )
        return EmailValidator.sanitizeHeader(rendered)
    }

    fun buildEmailBody(
        sender: String,
        body: String,
        ruleName: String,
        matchedKeywords: List<String>,
        timestampMillis: Long,
        bodyTemplate: String = DefaultBodyTemplate,
    ): String {
        val effective = bodyTemplate.trim().ifEmpty { DefaultBodyTemplate }
        return renderTemplate(
            template = effective,
            sender = sender,
            body = body,
            ruleName = ruleName,
            matchedKeywords = matchedKeywords,
            timestampMillis = timestampMillis,
            sanitizeAsJson = looksLikeJsonTemplate(effective),
        )
    }

    fun evaluateRules(
        rules: List<ForwardingRuleEntity>,
        activeGlobalRecipients: List<RecipientEntity>,
        sender: String,
        body: String,
        defaultTemplate: EmailTemplateEntity? = null,
        timestampMillis: Long = System.currentTimeMillis(),
    ): List<MatchedDispatch> {
        val fallbackSubject = defaultTemplate?.subjectTemplate ?: DefaultSubjectTemplate
        val fallbackBody = defaultTemplate?.bodyTemplate ?: DefaultBodyTemplate
        return rules.mapNotNull { rule ->
            val (matched, hits) = matchesRule(rule, sender, body)
            if (!matched) {
                null
            } else {
                MatchedDispatch(
                    rule = rule,
                    recipients = resolveRecipients(rule, activeGlobalRecipients),
                    subject = buildSubject(
                        rule = rule,
                        sender = sender,
                        matchedKeywords = hits,
                        timestampMillis = timestampMillis,
                        fallbackSubjectTemplate = fallbackSubject,
                    ),
                    matchedKeywords = hits,
                    effectiveBodyTemplate = rule.bodyTemplate.trim().ifEmpty { fallbackBody },
                )
            }
        }
    }
}
