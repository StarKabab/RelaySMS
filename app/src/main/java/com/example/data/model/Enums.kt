package com.example.data.model

import android.util.Patterns

enum class MatchMode(val label: String, val shortLabel: String, val description: String) {
    CONTAINS_ANY(
        label = "Any keyword",
        shortLabel = "Any",
        description = "Matches if the SMS body contains at least one keyword or phrase (comma-separated).",
    ),
    CONTAINS_ALL(
        label = "All keywords",
        shortLabel = "All",
        description = "Matches only when every listed keyword appears in the SMS body.",
    ),
    EXACT_TEXT(
        label = "Exact text",
        shortLabel = "Exact",
        description = "Matches the entire text string literally as typed inside the SMS body.",
    ),
    FORWARD_ALL(
        label = "Forward all",
        shortLabel = "All SMS",
        description = "Forwards every incoming SMS regardless of message body keywords.",
    ),
}

enum class SmtpSecurity(val label: String, val defaultPort: Int) {
    STARTTLS("STARTTLS (587)", 587),
    SSL_TLS("SSL/TLS (465)", 465),
    NONE("None (25)", 25),
}

enum class ForwardStatus(val label: String) {
    SENT("Sent"),
    FAILED("Failed"),
    FILTERED("Skipped"),
}

data class SmtpPreset(
    val id: String,
    val label: String,
    val host: String,
    val port: Int,
    val security: SmtpSecurity,
    val hint: String,
)

val SmtpPresets = listOf(
    SmtpPreset(
        id = "gmail",
        label = "Gmail",
        host = "smtp.gmail.com",
        port = 587,
        security = SmtpSecurity.STARTTLS,
        hint = "Use a Google App Password",
    ),
    SmtpPreset(
        id = "outlook",
        label = "Outlook",
        host = "smtp.office365.com",
        port = 587,
        security = SmtpSecurity.STARTTLS,
        hint = "Use your Microsoft 365 / Outlook address",
    ),
    SmtpPreset(
        id = "yahoo",
        label = "Yahoo",
        host = "smtp.mail.yahoo.com",
        port = 465,
        security = SmtpSecurity.SSL_TLS,
        hint = "Use a Yahoo App Password",
    ),
    SmtpPreset(
        id = "icloud",
        label = "iCloud",
        host = "smtp.mail.me.com",
        port = 587,
        security = SmtpSecurity.STARTTLS,
        hint = "Use an Apple App-Specific Password",
    ),
    SmtpPreset(
        id = "fastmail",
        label = "Fastmail",
        host = "smtp.fastmail.com",
        port = 465,
        security = SmtpSecurity.SSL_TLS,
        hint = "Use a Fastmail App Password",
    ),
)

object EmailValidator {
    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isEmpty() || trimmed.length > 254) return false
        if (trimmed.contains('\r') || trimmed.contains('\n') || trimmed.contains(' ')) return false
        return Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    fun parseEmailList(raw: String): List<String> =
        raw.split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun sanitizeHeader(value: String): String =
        value.replace("\r", " ").replace("\n", " ").trim()

    fun isValidHost(host: String): Boolean {
        val trimmed = host.trim()
        if (trimmed.isEmpty() || trimmed.length > 253) return false
        if (trimmed.any { it.isWhitespace() || it == '\r' || it == '\n' }) return false
        return Regex("^[a-zA-Z0-9.-]+$").matches(trimmed)
    }
}
