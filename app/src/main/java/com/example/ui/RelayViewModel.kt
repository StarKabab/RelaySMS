package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.EmailTemplateEntity
import com.example.data.local.ForwardLogEntity
import com.example.data.local.ForwardingRuleEntity
import com.example.data.local.RecipientEntity
import com.example.data.model.SmtpConfig
import com.example.data.repository.DispatchOutcome
import com.example.data.repository.RelayRepository
import com.example.smtp.SmtpResult
import com.example.update.AppUpdateChecker
import com.example.update.UpdateCheckResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RelayViewModel(
    private val repository: RelayRepository,
) : ViewModel() {

    private val smtpTestState = MutableStateFlow<SmtpTestState>(SmtpTestState.Idle)
    private val updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    private val isSimulating = MutableStateFlow(false)
    private val retryingLogId = MutableStateFlow<Long?>(null)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultTemplates()
        }
    }

    val uiState: StateFlow<RelayUiState> = combine(
        repository.smtpConfig,
        repository.rules,
        repository.templates,
        repository.recipients,
        combine(
            combine(
                repository.logs,
                smtpTestState,
                isSimulating,
                retryingLogId,
                com.example.service.RelayForegroundService.isRunning,
            ) { logs, test, sim, retryId, running ->
                MetaState(logs, test, sim, retryId, running, UpdateUiState.Idle)
            },
            updateState,
        ) { meta, update ->
            meta.copy(update = update)
        },
    ) { config, rules, templates, recipients, meta ->
        RelayUiState(
            smtpConfig = config,
            rules = rules,
            templates = templates,
            recipients = recipients,
            logs = meta.logs,
            smtpTestState = meta.test,
            updateState = meta.update,
            isSimulating = meta.sim,
            retryingLogId = meta.retryId,
            isServiceRunning = meta.running,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RelayUiState(
            smtpConfig = repository.smtpConfig.value,
            isServiceRunning = com.example.service.RelayForegroundService.isRunning.value,
        ),
    )

    private data class MetaState(
        val logs: List<ForwardLogEntity>,
        val test: SmtpTestState,
        val sim: Boolean,
        val retryId: Long?,
        val running: Boolean,
        val update: UpdateUiState,
    )

    fun setForwardingEnabled(enabled: Boolean) {
        repository.setForwardingEnabled(enabled)
        _snackbarEvents.tryEmit(
            if (enabled) "Automatic SMS forwarding enabled." else "SMS forwarding paused.",
        )
    }

    fun setKeepAliveEnabled(enabled: Boolean) {
        repository.setKeepAliveEnabled(enabled)
        _snackbarEvents.tryEmit(
            if (enabled) "Background service enabled." else "Background service turned off (SMS receiver still active).",
        )
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        repository.setAutoStartOnBoot(enabled)
        _snackbarEvents.tryEmit(
            if (enabled) "Reboot recovery enabled." else "Reboot recovery disabled.",
        )
    }

    fun syncServiceState() {
        repository.syncBackgroundService()
    }

    // Rules
    fun saveRule(rule: ForwardingRuleEntity) {
        viewModelScope.launch {
            repository.saveRule(rule)
            _snackbarEvents.tryEmit(
                if (rule.id == 0L) "Rule '${rule.name}' created." else "Rule '${rule.name}' updated.",
            )
        }
    }

    fun deleteRule(rule: ForwardingRuleEntity) {
        viewModelScope.launch {
            repository.deleteRule(rule)
            _snackbarEvents.tryEmit("Rule '${rule.name}' deleted.")
        }
    }

    fun toggleRuleEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setRuleEnabled(id, enabled)
        }
    }

    // Email Templates
    fun saveTemplate(template: EmailTemplateEntity) {
        viewModelScope.launch {
            repository.saveTemplate(template)
            _snackbarEvents.tryEmit(
                if (template.id == 0L) {
                    "Template '${template.name}' created."
                } else {
                    "Template '${template.name}' updated."
                },
            )
        }
    }

    fun setDefaultTemplate(template: EmailTemplateEntity) {
        viewModelScope.launch {
            repository.setDefaultTemplate(template.id)
            _snackbarEvents.tryEmit("'${template.name}' set as default email template.")
        }
    }

    fun deleteTemplate(template: EmailTemplateEntity) {
        viewModelScope.launch {
            val deleted = repository.deleteTemplate(template)
            _snackbarEvents.tryEmit(
                if (deleted) {
                    "Template '${template.name}' deleted."
                } else {
                    "Keep at least one email template."
                },
            )
        }
    }

    // Recipients
    fun addRecipient(
        email: String,
        label: String,
        onResult: (Result<Long>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.addRecipient(email, label)
            onResult(result)
            if (result.isSuccess) {
                _snackbarEvents.tryEmit("Added ${email.trim()}")
            }
        }
    }

    fun deleteRecipient(recipient: RecipientEntity) {
        viewModelScope.launch {
            repository.deleteRecipient(recipient)
            _snackbarEvents.tryEmit("Removed ${recipient.email}")
        }
    }

    fun toggleRecipientEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setRecipientEnabled(id, enabled)
        }
    }

    // Logs
    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            _snackbarEvents.tryEmit("Forwarding logs cleared.")
        }
    }

    fun deleteLog(id: Long) {
        viewModelScope.launch {
            repository.deleteLog(id)
        }
    }

    fun retryLog(log: ForwardLogEntity) {
        if (retryingLogId.value != null) return
        viewModelScope.launch {
            retryingLogId.value = log.id
            when (val result = repository.retryLog(log)) {
                is SmtpResult.Success -> _snackbarEvents.tryEmit("Retry succeeded: ${result.message}")
                is SmtpResult.Failure -> _snackbarEvents.tryEmit("Retry failed: ${result.message}")
            }
            retryingLogId.value = null
        }
    }

    // SMTP config & diagnostics
    fun saveSmtpConfig(config: SmtpConfig) {
        repository.saveSmtpConfig(config)
        smtpTestState.value = SmtpTestState.Idle
        _snackbarEvents.tryEmit("SMTP settings saved securely on this device.")
    }

    fun clearSmtpTestState() {
        smtpTestState.value = SmtpTestState.Idle
    }

    fun verifySmtpConnection(config: SmtpConfig) {
        if (smtpTestState.value is SmtpTestState.Running) return
        viewModelScope.launch {
            smtpTestState.value = SmtpTestState.Running("Connecting & authenticating…")
            smtpTestState.value = when (val result = repository.verifySmtpConnection(config)) {
                is SmtpResult.Success -> SmtpTestState.Success(result.message)
                is SmtpResult.Failure -> SmtpTestState.Error(result.message)
            }
        }
    }

    fun sendTestEmail(config: SmtpConfig) {
        if (smtpTestState.value is SmtpTestState.Running) return
        viewModelScope.launch {
            smtpTestState.value = SmtpTestState.Running("Sending test email…")
            smtpTestState.value = when (val result = repository.sendTestEmail(config)) {
                is SmtpResult.Success -> SmtpTestState.Success("Test email sent! ${result.message}")
                is SmtpResult.Failure -> SmtpTestState.Error(result.message)
            }
        }
    }

    fun simulateAndForward(
        sender: String,
        body: String,
        onComplete: (DispatchOutcome) -> Unit,
    ) {
        if (isSimulating.value) return
        viewModelScope.launch {
            isSimulating.value = true
            val outcome = repository.processIncomingSms(
                sender = sender.ifBlank { "+15550199" },
                body = body,
                forceWhenPaused = true,
            )
            isSimulating.value = false
            onComplete(outcome)
            _snackbarEvents.tryEmit(outcome.summaryMessage)
        }
    }

    // App Updates (GitHub Releases)
    fun saveUpdateRepo(rawInput: String): String? {
        if (rawInput.isBlank()) {
            repository.setUpdateRepo("")
            updateState.value = UpdateUiState.Idle
            _snackbarEvents.tryEmit("Update repository cleared.")
            return null
        }
        val slug = AppUpdateChecker.normalizeRepoSlug(rawInput)
            ?: return "Enter a valid GitHub repo like username/relaysms."
        repository.setUpdateRepo(slug)
        updateState.value = UpdateUiState.Idle
        _snackbarEvents.tryEmit("Update repo set to $slug")
        return null
    }

    fun checkForUpdates() {
        if (updateState.value is UpdateUiState.Checking) return
        val repo = repository.smtpConfig.value.updateRepo.trim()
        if (repo.isEmpty()) {
            updateState.value = UpdateUiState.Error("Set your GitHub repository first.")
            return
        }
        viewModelScope.launch {
            updateState.value = UpdateUiState.Checking
            when (val result = repository.checkForUpdate(repo)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    updateState.value = UpdateUiState.Available(result.release)
                    _snackbarEvents.tryEmit("Update v${result.release.versionName} is available.")
                }

                is UpdateCheckResult.UpToDate -> {
                    updateState.value = UpdateUiState.UpToDate(result.latestVersion)
                    _snackbarEvents.tryEmit("You're up to date (latest: v${result.latestVersion}).")
                }

                is UpdateCheckResult.Error -> {
                    updateState.value = UpdateUiState.Error(result.message)
                }
            }
        }
    }

    class Factory(private val repository: RelayRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RelayViewModel(repository) as T
        }
    }
}
