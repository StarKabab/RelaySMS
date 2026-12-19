package com.example.domain

import com.example.data.local.ForwardingRuleEntity
import com.example.data.local.RecipientEntity
import com.example.data.model.EmailValidator
import com.example.data.model.MatchMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MatchedDispatch(
    val rule: ForwardingRuleEntity,
    val recipients: List<String>,
    val subject: String,
    val matchedKeywords: List<String>,
)

object RuleMatcher {

    fun matchesRule(
        rule: ForwardingRuleEntity,
        sender: String,
        body: String,
    ): Pair<Boolean, List<String>> {
        if (!rule.enabled) return false to emptyList()

        // Optional sender filter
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

    fun buildSubject(
        rule: ForwardingRuleEntity,
        sender: String,
    ): String {
        val template = rule.subjectTemplate.trim().ifEmpty { "[SMS] From {sender} — {rule}" }
        val replaced = template
            .replace("{sender}", sender.ifBlank { "Unknown" })
            .replace("{rule}", rule.name.ifBlank { "Rule" })
        return EmailValidator.sanitizeHeader(replaced)
    }

    fun buildEmailBody(
        sender: String,
        body: String,
        ruleName: String,
        matchedKeywords: List<String>,
        timestampMillis: Long,
    ): String {
        val dateText = SimpleDateFormat("EEE, MMM d, yyyy • HH:mm:ss z", Locale.getDefault())
            .format(Date(timestampMillis))
        val keywordLine = if (matchedKeywords.isEmpty()) {
            "Forward all (no keyword filter)"
        } else {
            matchedKeywords.joinToString(", ")
        }
        return buildString {
            appendLine("Forwarded SMS via RelaySMS")
            appendLine("────────────────────────────────")
            appendLine("From:    ${sender.ifBlank { "Unknown" }}")
            appendLine("Time:    $dateText")
            appendLine("Rule:    ${ruleName.ifBlank { "Default" }}")
            appendLine("Matched: $keywordLine")
            appendLine("────────────────────────────────")
            appendLine()
            appendLine(body)
        }
    }

    fun evaluateRules(
        rules: List<ForwardingRuleEntity>,
        activeGlobalRecipients: List<RecipientEntity>,
        sender: String,
        body: String,
    ): List<MatchedDispatch> {
        return rules.mapNotNull { rule ->
            val (matched, hits) = matchesRule(rule, sender, body)
            if (!matched) {
                null
            } else {
                MatchedDispatch(
                    rule = rule,
                    recipients = resolveRecipients(rule, activeGlobalRecipients),
                    subject = buildSubject(rule, sender),
                    matchedKeywords = hits,
                )
            }
        }
    }
}
