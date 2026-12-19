package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ForwardLogEntity
import com.example.data.model.ForwardStatus
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LogRowCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    SENT("Sent"),
    FAILED("Failed"),
    FILTERED("Skipped"),
}

@Composable
fun LogsScreen(
    logs: List<ForwardLogEntity>,
    retryingLogId: Long?,
    onRetryLog: (ForwardLogEntity) -> Unit,
    onDeleteLog: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }
    var selectedLog by remember { mutableStateOf<ForwardLogEntity?>(null) }

    val filteredLogs = remember(logs, selectedFilter) {
        when (selectedFilter) {
            LogFilter.ALL -> logs
            LogFilter.SENT -> logs.filter { it.statusEnum == ForwardStatus.SENT }
            LogFilter.FAILED -> logs.filter { it.statusEnum == ForwardStatus.FAILED }
            LogFilter.FILTERED -> logs.filter { it.statusEnum == ForwardStatus.FILTERED }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LogFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                LogFilter.ALL -> logs.size
                                LogFilter.SENT -> logs.count { it.statusEnum == ForwardStatus.SENT }
                                LogFilter.FAILED -> logs.count { it.statusEnum == ForwardStatus.FAILED }
                                LogFilter.FILTERED -> logs.count { it.statusEnum == ForwardStatus.FILTERED }
                            }
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text("${filter.label} ($count)") },
                                modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                    if (logs.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        TextButton(
                            onClick = { showClearDialog = true },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier.testTag("clear_logs_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.action_clear_all),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.logs_empty_title),
                        description = if (selectedFilter == LogFilter.ALL) {
                            stringResource(R.string.logs_empty_desc)
                        } else {
                            "No ${selectedFilter.label.lowercase()} entries yet."
                        },
                    )
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    LogRowCard(
                        log = log,
                        isRetrying = retryingLogId == log.id,
                        onRetry = { onRetryLog(log) },
                        onClick = { selectedLog = log },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    selectedLog?.let { log ->
        val dateText = remember(log.timestamp) {
            SimpleDateFormat("MMM d, yyyy • HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))
        }
        AlertDialog(
            onDismissRequest = { selectedLog = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = log.sender.ifBlank { "Unknown" },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        modifier = Modifier.weight(1f),
                    )
                    StatusBadge(status = log.statusEnum)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (log.ruleName.isNotBlank()) {
                        DetailLine("Rule", log.ruleName)
                    }
                    if (log.subject.isNotBlank()) {
                        DetailLine("Subject", log.subject)
                    }
                    if (log.recipientsCsv.isNotBlank()) {
                        DetailLine("Recipients", log.recipientsCsv)
                    }
                    if (!log.errorMessage.isNullOrBlank()) {
                        Text(
                            text = log.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    HorizontalDivider()
                    Text(
                        text = log.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            confirmButton = {
                Row {
                    if (log.statusEnum == ForwardStatus.FAILED) {
                        TextButton(
                            onClick = {
                                onRetryLog(log)
                                selectedLog = null
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                    TextButton(onClick = { selectedLog = null }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDeleteLog(log.id)
                        selectedLog = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.logs_clear_title)) },
            text = { Text(stringResource(R.string.logs_clear_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_clear_logs_button"),
                ) {
                    Text(stringResource(R.string.action_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
