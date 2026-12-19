package com.example.ui

import com.example.data.local.EmailTemplateEntity
import com.example.data.local.ForwardLogEntity
import com.example.data.local.ForwardingRuleEntity
import com.example.data.local.RecipientEntity
import com.example.data.model.ForwardStatus
import com.example.data.model.SmtpConfig
import com.example.update.ReleaseInfo

enum class AppTab(val route: String) {
    HOME("home"),
    RULES("rules"),
    RECIPIENTS("recipients"),
    LOGS("logs"),
    SMTP("smtp"),
}

sealed class SmtpTestState {
    data object Idle : SmtpTestState()
    data class Running(val action: String) : SmtpTestState()
    data class Success(val message: String) : SmtpTestState()
    data class Error(val message: String) : SmtpTestState()
}

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data class Available(val release: ReleaseInfo) : UpdateUiState()
    data class UpToDate(val latestVersion: String) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

data class RelayUiState(
    val smtpConfig: SmtpConfig = SmtpConfig(),
    val rules: List<ForwardingRuleEntity> = emptyList(),
    val templates: List<EmailTemplateEntity> = emptyList(),
    val recipients: List<RecipientEntity> = emptyList(),
    val logs: List<ForwardLogEntity> = emptyList(),
    val smtpTestState: SmtpTestState = SmtpTestState.Idle,
    val updateState: UpdateUiState = UpdateUiState.Idle,
    val isSimulating: Boolean = false,
    val retryingLogId: Long? = null,
    val isServiceRunning: Boolean = false,
) {
    val activeRulesCount: Int get() = rules.count { it.enabled }
    val activeRecipientsCount: Int get() = recipients.count { it.enabled }
    val sentCount: Int get() = logs.count { it.statusEnum == ForwardStatus.SENT }
    val failedCount: Int get() = logs.count { it.statusEnum == ForwardStatus.FAILED }
    val recentLogs: List<ForwardLogEntity> get() = logs.take(5)
    val defaultTemplate: EmailTemplateEntity?
        get() = templates.firstOrNull { it.isDefault } ?: templates.firstOrNull()
}
