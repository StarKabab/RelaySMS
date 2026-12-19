package com.example.data.model

data class SmtpConfig(
    val host: String = "",
    val port: Int = 587,
    val security: SmtpSecurity = SmtpSecurity.STARTTLS,
    val username: String = "",
    val password: String = "",
    val fromEmail: String = "",
    val fromName: String = "RelaySMS",
    val forwardingEnabled: Boolean = false,
    val keepAliveEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val lastRecoveryTimestamp: Long = 0L,
    val updateRepo: String = "",
    val lastUpdateCheckTimestamp: Long = 0L,
) {
    val effectiveFromEmail: String
        get() = fromEmail.trim().ifEmpty { username.trim() }

    val isConfigured: Boolean
        get() = EmailValidator.isValidHost(host) &&
            port in 1..65535 &&
            EmailValidator.isValidEmail(effectiveFromEmail) &&
            (username.isBlank() || password.isNotBlank())
}
