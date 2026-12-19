package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ForwardToInbox
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ForwardLogEntity
import com.example.ui.AppTab
import com.example.ui.RelayUiState
import com.example.ui.UpdateUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LogRowCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.HeroGradientDarkEnd
import com.example.ui.theme.HeroGradientDarkStart
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SignalCyanAccent
import com.example.ui.theme.TealPrimaryLight

@Composable
fun DashboardScreen(
    uiState: RelayUiState,
    hasSmsPermission: Boolean,
    needsNotificationPermission: Boolean,
    isBatteryUnrestricted: Boolean,
    onRequestSmsPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleForwarding: (Boolean) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleAutoStartOnBoot: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenOemSettings: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenSimulator: () -> Unit,
    onRetryLog: (ForwardLogEntity) -> Unit,
    onSaveUpdateRepo: (String) -> String?,
    onCheckForUpdates: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current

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
            // Hero Forwarding Toggle Card
            item {
                HeroStatusCard(
                    enabled = uiState.smtpConfig.forwardingEnabled,
                    smtpConfigured = uiState.smtpConfig.isConfigured,
                    activeRulesCount = uiState.activeRulesCount,
                    activeRecipientsCount = uiState.activeRecipientsCount,
                    onToggle = onToggleForwarding,
                )
            }

            // Missing SMS permission banner
            if (!hasSmsPermission) {
                item {
                    PermissionBannerCard(
                        icon = Icons.Rounded.Sms,
                        title = stringResource(R.string.permission_sms_title),
                        description = stringResource(R.string.permission_sms_desc),
                        actionLabel = stringResource(R.string.action_grant),
                        isCritical = true,
                        onClick = onRequestSmsPermission,
                        testTag = "grant_sms_permission_button",
                    )
                }
            }

            // Optional notification permission banner (Android 13+)
            if (needsNotificationPermission) {
                item {
                    PermissionBannerCard(
                        icon = Icons.Rounded.NotificationsActive,
                        title = stringResource(R.string.permission_notif_title),
                        description = stringResource(R.string.permission_notif_desc),
                        actionLabel = stringResource(R.string.action_grant),
                        isCritical = false,
                        onClick = onRequestNotificationPermission,
                        testTag = "grant_notif_permission_button",
                    )
                }
            }

            // Quick SMTP Status Pill Card
            item {
                SmtpQuickCard(
                    host = uiState.smtpConfig.host,
                    port = uiState.smtpConfig.port,
                    isConfigured = uiState.smtpConfig.isConfigured,
                    onClick = { onNavigateTab(AppTab.SMTP) },
                )
            }

            // Quick Email Templates Card
            item {
                TemplatesQuickCard(
                    defaultTemplateName = uiState.defaultTemplate?.name ?: "Standard Detailed",
                    templateCount = uiState.templates.size,
                    onClick = onOpenTemplates,
                )
            }

            // Background Running & Reboot Recovery Card
            item {
                BackgroundAndBootCard(
                    forwardingEnabled = uiState.smtpConfig.forwardingEnabled,
                    keepAliveEnabled = uiState.smtpConfig.keepAliveEnabled,
                    autoStartOnBoot = uiState.smtpConfig.autoStartOnBoot,
                    isServiceRunning = uiState.isServiceRunning,
                    isBatteryUnrestricted = isBatteryUnrestricted,
                    lastRecoveryTimestamp = uiState.smtpConfig.lastRecoveryTimestamp,
                    onToggleKeepAlive = onToggleKeepAlive,
                    onToggleAutoStartOnBoot = onToggleAutoStartOnBoot,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenOemSettings = onOpenOemSettings,
                )
            }

            // 2x2 Stats Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(
                            label = stringResource(R.string.stat_rules),
                            value = uiState.activeRulesCount.toString(),
                            subtitle = "${uiState.rules.size} total",
                            icon = Icons.Rounded.FilterList,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigateTab(AppTab.RULES) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_rules_card"),
                        )
                        StatTile(
                            label = stringResource(R.string.stat_recipients),
                            value = uiState.activeRecipientsCount.toString(),
                            subtitle = "${uiState.recipients.size} saved",
                            icon = Icons.Rounded.AlternateEmail,
                            accent = MaterialTheme.colorScheme.tertiary,
                            onClick = { onNavigateTab(AppTab.RECIPIENTS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_recipients_card"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(
                            label = stringResource(R.string.stat_sent),
                            value = uiState.sentCount.toString(),
                            subtitle = "delivered",
                            icon = Icons.Rounded.CheckCircle,
                            accent = statusColors.sent,
                            onClick = { onNavigateTab(AppTab.LOGS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_sent_card"),
                        )
                        StatTile(
                            label = stringResource(R.string.stat_failed),
                            value = uiState.failedCount.toString(),
                            subtitle = if (uiState.failedCount > 0) "tap to retry" else "all clear",
                            icon = Icons.Rounded.ErrorOutline,
                            accent = if (uiState.failedCount > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            onClick = { onNavigateTab(AppTab.LOGS) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stat_failed_card"),
                        )
                    }
                }
            }

            // Test Rules & Forward CTA
            item {
                FilledTonalButton(
                    onClick = onOpenSimulator,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("open_simulator_button"),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_simulate_sms),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            // Recent Activity Section
            item {
                SectionHeader(
                    title = stringResource(R.string.recent_activity),
                    actionLabel = if (uiState.logs.isNotEmpty()) stringResource(R.string.view_all) else null,
                    onActionClick = { onNavigateTab(AppTab.LOGS) },
                    actionTestTag = "view_all_logs_button",
                )
            }

            if (uiState.recentLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ForwardToInbox,
                        title = stringResource(R.string.no_activity_title),
                        description = stringResource(R.string.no_activity_desc),
                        buttonLabel = stringResource(R.string.action_simulate_sms),
                        onButtonClick = onOpenSimulator,
                        buttonTestTag = "empty_activity_simulate_button",
                    )
                }
            } else {
                items(uiState.recentLogs, key = { it.id }) { log ->
                    LogRowCard(
                        log = log,
                        isRetrying = uiState.retryingLogId == log.id,
                        onRetry = { onRetryLog(log) },
                        onClick = { onNavigateTab(AppTab.LOGS) },
                    )
                }
            }

            item {
                AppUpdatesCard(
                    updateRepo = uiState.smtpConfig.updateRepo,
                    lastCheckedTimestamp = uiState.smtpConfig.lastUpdateCheckTimestamp,
                    updateState = uiState.updateState,
                    onSaveRepo = onSaveUpdateRepo,
                    onCheckForUpdates = onCheckForUpdates,
                    onOpenReleaseUrl = onOpenReleaseUrl,
                )
            }

            item {
                Text(
                    text = "RelaySMS v${com.example.BuildConfig.VERSION_NAME} (build ${com.example.BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 14.dp)
                        .testTag("app_version_footer"),
                )
            }
        }
    }
}

@Composable
private fun HeroStatusCard(
    enabled: Boolean,
    smtpConfigured: Boolean,
    activeRulesCount: Int,
    activeRecipientsCount: Int,
    onToggle: (Boolean) -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val startColor by animateColorAsState(
        targetValue = if (enabled) TealPrimaryLight else HeroGradientDarkStart,
        animationSpec = tween(260),
        label = "hero_start",
    )
    val endColor by animateColorAsState(
        targetValue = if (enabled) HeroGradientEnd else HeroGradientDarkEnd,
        animationSpec = tween(260),
        label = "hero_end",
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(startColor, endColor))),
        ) {
            // Decorative translucent signal rings
            Canvas(modifier = Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.92f, size.height * 0.18f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.height * 0.55f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(
                    color = SignalCyanAccent.copy(alpha = if (enabled) 0.18f else 0.06f),
                    radius = size.height * 0.36f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.height * 0.80f,
                    center = center,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (enabled) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(SignalCyanAccent.copy(alpha = pulseAlpha)),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (enabled) SignalCyanAccent else Color.White.copy(alpha = 0.45f),
                                    ),
                            )
                        }
                        Text(
                            text = if (enabled) {
                                stringResource(R.string.status_active)
                            } else {
                                stringResource(R.string.status_paused)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggle,
                        modifier = Modifier.testTag("master_forwarding_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TealPrimaryLight,
                            checkedTrackColor = SignalCyanAccent,
                            uncheckedThumbColor = Color.White.copy(alpha = 0.85f),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.22f),
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (enabled) {
                        stringResource(R.string.status_active_hint)
                    } else {
                        stringResource(R.string.status_paused_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.86f),
                )

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroPill(
                        text = if (smtpConfigured) "SMTP Ready" else "SMTP Missing",
                        highlight = smtpConfigured,
                    )
                    HeroPill(
                        text = "$activeRulesCount active rule${if (activeRulesCount == 1) "" else "s"}",
                        highlight = activeRulesCount > 0,
                    )
                    HeroPill(
                        text = "$activeRecipientsCount email${if (activeRecipientsCount == 1) "" else "s"}",
                        highlight = activeRecipientsCount > 0,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPill(text: String, highlight: Boolean) {
    Surface(
        color = if (highlight) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.2f),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun PermissionBannerCard(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    isCritical: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val container = if (isCritical) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val content = if (isCritical) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = content,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.86f),
                )
            }
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = content,
                    contentColor = container,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag(testTag),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SmtpQuickCard(
    host: String,
    port: Int,
    isConfigured: Boolean,
    onClick: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smtp_quick_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isConfigured) statusColors.sentContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = if (isConfigured) statusColors.sent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isConfigured) {
                        stringResource(R.string.smtp_ready)
                    } else {
                        stringResource(R.string.smtp_not_configured)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isConfigured) "$host:$port" else "Tap to add your SMTP host & credentials",
                    style = if (isConfigured) {
                        MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.smtp_configure_cta),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TemplatesQuickCard(
    defaultTemplateName: String,
    templateCount: Int,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("templates_quick_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.templates_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Default: $defaultTemplateName • $templateCount saved",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.templates_title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BackgroundAndBootCard(
    forwardingEnabled: Boolean,
    keepAliveEnabled: Boolean,
    autoStartOnBoot: Boolean,
    isServiceRunning: Boolean,
    isBatteryUnrestricted: Boolean,
    lastRecoveryTimestamp: Long,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleAutoStartOnBoot: (Boolean) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenOemSettings: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val (badgeBg, badgeFg, badgeText) = when {
        isServiceRunning -> Triple(
            statusColors.sentContainer,
            statusColors.sent,
            stringResource(R.string.bg_service_running),
        )
        forwardingEnabled && keepAliveEnabled -> Triple(
            statusColors.filteredContainer,
            statusColors.filtered,
            stringResource(R.string.bg_service_standby),
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            stringResource(R.string.bg_service_stopped),
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("background_boot_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.bg_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Keep-alive foreground service toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bg_keep_alive_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.bg_keep_alive_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = keepAliveEnabled,
                    onCheckedChange = onToggleKeepAlive,
                    modifier = Modifier.testTag("toggle_keep_alive_switch"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Auto-recover after reboot toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bg_boot_recovery_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = stringResource(R.string.bg_boot_recovery_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (lastRecoveryTimestamp > 0L) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Last recovered: ${com.example.ui.components.formatRelativeTimestamp(lastRecoveryTimestamp)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Switch(
                    checked = autoStartOnBoot,
                    onCheckedChange = onToggleAutoStartOnBoot,
                    modifier = Modifier.testTag("toggle_boot_recovery_switch"),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            // Battery optimization status & link
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryChargingFull,
                    contentDescription = null,
                    tint = if (isBatteryUnrestricted) {
                        statusColors.sent
                    } else {
                        statusColors.filtered
                    },
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bg_battery_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (isBatteryUnrestricted) {
                            stringResource(R.string.bg_battery_unrestricted)
                        } else {
                            stringResource(R.string.bg_battery_optimized)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isBatteryUnrestricted) {
                            statusColors.sent
                        } else {
                            statusColors.filtered
                        },
                    )
                }
                TextButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.testTag("open_battery_settings_button"),
                ) {
                    Text(stringResource(R.string.bg_battery_settings))
                }
            }

            // Device-specific reliability guidance & OEM autostart link
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = com.example.service.RelayServiceController.manufacturerHint(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Swiping RelaySMS from Recents triggers automatic restart. Note: Android's \"Force stop\" in Settings always halts any app until you reopen it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onOpenOemSettings,
                            modifier = Modifier.testTag("open_oem_autostart_button"),
                        ) {
                            Text("Autostart / App Info")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdatesCard(
    updateRepo: String,
    lastCheckedTimestamp: Long,
    updateState: UpdateUiState,
    onSaveRepo: (String) -> String?,
    onCheckForUpdates: () -> Unit,
    onOpenReleaseUrl: (String) -> Unit,
) {
    val statusColors = LocalStatusColors.current
    var showRepoDialog by remember { mutableStateOf(false) }
    var repoDraft by remember { mutableStateOf(updateRepo) }
    var repoError by remember { mutableStateOf<String?>(null) }

    val (badgeBg, badgeFg, badgeText) = when (updateState) {
        is UpdateUiState.Available -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            "Update v${updateState.release.versionName}",
        )
        is UpdateUiState.UpToDate -> Triple(
            statusColors.sentContainer,
            statusColors.sent,
            "Up to date",
        )
        is UpdateUiState.Checking -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            "Checking…",
        )
        is UpdateUiState.Error -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            "Needs attention",
        )
        UpdateUiState.Idle -> Triple(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            if (updateRepo.isBlank()) "Not set" else "Ready",
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_updates_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "App Updates",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeFg,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Installed: v${com.example.BuildConfig.VERSION_NAME} (build ${com.example.BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (updateRepo.isBlank()) {
                        "GitHub repo: Not set — tap Configure"
                    } else {
                        "GitHub repo: $updateRepo"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = if (updateRepo.isBlank()) MaterialTheme.typography.bodySmall.fontFamily else MonoFontFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lastCheckedTimestamp > 0L) {
                    Text(
                        text = "Last checked: ${com.example.ui.components.formatRelativeTimestamp(lastCheckedTimestamp)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }

            if (updateState is UpdateUiState.Available) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "RelaySMS v${updateState.release.versionName} is ready",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (updateState.release.notes.isNotBlank()) {
                            Text(
                                text = updateState.release.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "Opens the release page in your browser. Install the new APK over this app to keep your rules and settings.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        )
                        Button(
                            onClick = { onOpenReleaseUrl(updateState.release.releaseUrl) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_update_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Download Update")
                        }
                    }
                }
            }

            if (updateState is UpdateUiState.Error) {
                Text(
                    text = updateState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        repoDraft = updateRepo
                        repoError = null
                        showRepoDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("configure_update_repo_button"),
                ) {
                    Text(if (updateRepo.isBlank()) "Configure" else "Edit Repo")
                }
                FilledTonalButton(
                    onClick = {
                        if (updateRepo.isBlank()) {
                            repoDraft = ""
                            repoError = null
                            showRepoDialog = true
                        } else {
                            onCheckForUpdates()
                        }
                    },
                    enabled = updateState !is UpdateUiState.Checking,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("check_updates_button"),
                ) {
                    if (updateState is UpdateUiState.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Checking…")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Check for Updates")
                    }
                }
            }
        }
    }

    if (showRepoDialog) {
        AlertDialog(
            onDismissRequest = { showRepoDialog = false },
            title = { Text("GitHub Update Repository") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your public GitHub repository (username/repo or full URL). RelaySMS checks its latest GitHub Release.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = repoDraft,
                        onValueChange = {
                            repoDraft = it
                            repoError = null
                        },
                        label = { Text("Repository") },
                        placeholder = { Text("username/relaysms") },
                        singleLine = true,
                        isError = repoError != null,
                        supportingText = repoError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_repo_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val error = onSaveRepo(repoDraft)
                        if (error == null) {
                            showRepoDialog = false
                        } else {
                            repoError = error
                        }
                    },
                    modifier = Modifier.testTag("save_update_repo_button"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRepoDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

