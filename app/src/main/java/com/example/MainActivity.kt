package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ForwardToInbox
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.RelayServiceController
import com.example.data.local.ForwardingRuleEntity
import com.example.update.AppUpdateChecker
import com.example.ui.AppTab
import com.example.ui.RelayViewModel
import com.example.ui.components.UnsavedChangesDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EmailTemplatesScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.RecipientsScreen
import com.example.ui.screens.RuleEditorSheet
import com.example.ui.screens.RuleSimulatorSheet
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SmtpSettingsScreen
import com.example.ui.theme.RelaySmsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RelayViewModel by viewModels {
        val app = application as RelaySmsApplication
        RelayViewModel.Factory(app.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RelaySmsTheme {
                RelaySmsApp(viewModel = viewModel)
            }
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NavItems = listOf(
    NavItem(AppTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    NavItem(AppTab.RULES, R.string.nav_rules, Icons.Rounded.FilterList, Icons.Outlined.FilterList),
    NavItem(AppTab.RECIPIENTS, R.string.nav_recipients, Icons.Rounded.AlternateEmail, Icons.Outlined.AlternateEmail),
    NavItem(AppTab.LOGS, R.string.nav_logs, Icons.Rounded.History, Icons.Outlined.History),
    NavItem(AppTab.SMTP, R.string.nav_smtp, Icons.Rounded.Dns, Icons.Outlined.Dns),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RelaySmsApp(viewModel: RelayViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showTemplates by rememberSaveable { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<ForwardingRuleEntity?>(null) }
    var showRuleEditor by remember { mutableStateOf(false) }
    var showSimulator by remember { mutableStateOf(false) }
    var hasUnsavedSmtpChanges by remember { mutableStateOf(false) }
    var hasUnsavedRecipientChanges by remember { mutableStateOf(false) }
    var pendingNavigation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingLeaveLabel by remember { mutableStateOf("unsaved changes") }

    fun requestNavigation(action: () -> Unit) {
        val currentHasUnsaved = when {
            showTemplates -> false
            currentTab == AppTab.SMTP -> hasUnsavedSmtpChanges
            currentTab == AppTab.RECIPIENTS -> hasUnsavedRecipientChanges
            else -> false
        }
        if (currentHasUnsaved) {
            pendingLeaveLabel = if (currentTab == AppTab.SMTP) {
                "unsaved SMTP settings"
            } else {
                "an unsaved email address"
            }
            pendingNavigation = action
        } else {
            action()
        }
    }

    // Back stack behavior: confirm unsaved edits on SMTP/Recipients, close Templates first, then return to Home
    BackHandler(enabled = showTemplates || currentTab != AppTab.HOME) {
        requestNavigation {
            if (showTemplates) {
                showTemplates = false
            } else {
                currentTab = AppTab.HOME
            }
        }
    }

    // Track runtime permissions
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            },
        )
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasSmsPermission = granted
        if (granted) {
            viewModel.syncServiceState()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted
    }

    var isBatteryUnrestricted by remember {
        mutableStateOf(RelayServiceController.isIgnoringBatteryOptimizations(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isBatteryUnrestricted = RelayServiceController.isIgnoringBatteryOptimizations(context)
                hasSmsPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECEIVE_SMS,
                ) == PackageManager.PERMISSION_GRANTED
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasNotifPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.syncServiceState()
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val (topTitle, topSubtitle) = if (showTemplates) {
        stringResource(R.string.templates_title) to stringResource(R.string.templates_subtitle)
    } else {
        when (currentTab) {
            AppTab.HOME -> stringResource(R.string.dashboard_title) to stringResource(R.string.dashboard_subtitle)
            AppTab.RULES -> stringResource(R.string.rules_title) to stringResource(R.string.rules_subtitle)
            AppTab.RECIPIENTS -> stringResource(R.string.recipients_title) to stringResource(R.string.recipients_subtitle)
            AppTab.LOGS -> stringResource(R.string.logs_title) to stringResource(R.string.logs_subtitle)
            AppTab.SMTP -> stringResource(R.string.smtp_title) to stringResource(R.string.smtp_subtitle)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                    navigationIcon = {
                        if (showTemplates) {
                            IconButton(
                                onClick = { showTemplates = false },
                                modifier = Modifier.testTag("templates_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                )
                            }
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!showTemplates && currentTab == AppTab.HOME) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ForwardToInbox,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = topTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = topSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        NavItems.forEach { item ->
                            val selected = !showTemplates && currentTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        requestNavigation {
                                            showTemplates = false
                                            currentTab = item.tab
                                        }
                                    }
                                },
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        failedCount = uiState.failedCount,
                                        smtpMissing = !uiState.smtpConfig.isConfigured,
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag("nav_${item.tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(80.dp)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        NavItems.forEach { item ->
                            val selected = !showTemplates && currentTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        requestNavigation {
                                            showTemplates = false
                                            currentTab = item.tab
                                        }
                                    }
                                },
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        failedCount = uiState.failedCount,
                                        smtpMissing = !uiState.smtpConfig.isConfigured,
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag("rail_${item.tab.route}"),
                            )
                        }
                    }
                }

                Crossfade(
                    targetState = if (showTemplates) "templates" else currentTab.route,
                    animationSpec = tween(200),
                    modifier = Modifier.weight(1f),
                    label = "tab_crossfade",
                ) { targetRoute ->
                    when (targetRoute) {
                        "templates" -> EmailTemplatesScreen(
                            templates = uiState.templates,
                            onSaveTemplate = { viewModel.saveTemplate(it) },
                            onSetDefault = { viewModel.setDefaultTemplate(it) },
                            onDeleteTemplate = { viewModel.deleteTemplate(it) },
                        )

                        AppTab.HOME.route -> DashboardScreen(
                            uiState = uiState,
                            hasSmsPermission = hasSmsPermission,
                            needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !hasNotifPermission,
                            isBatteryUnrestricted = isBatteryUnrestricted,
                            onRequestSmsPermission = {
                                smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onToggleForwarding = { viewModel.setForwardingEnabled(it) },
                            onToggleKeepAlive = { viewModel.setKeepAliveEnabled(it) },
                            onToggleAutoStartOnBoot = { viewModel.setAutoStartOnBoot(it) },
                            onOpenBatterySettings = {
                                RelayServiceController.openBatteryOptimizationSettings(context)
                            },
                            onOpenOemSettings = {
                                RelayServiceController.openOemBackgroundSettings(context)
                            },
                            onNavigateTab = { currentTab = it },
                            onOpenTemplates = { showTemplates = true },
                            onOpenSimulator = { showSimulator = true },
                            onRetryLog = { viewModel.retryLog(it) },
                            onSaveUpdateRepo = { viewModel.saveUpdateRepo(it) },
                            onCheckForUpdates = { viewModel.checkForUpdates() },
                            onOpenReleaseUrl = { url ->
                                if (AppUpdateChecker.isSafeGitHubReleaseUrl(url)) {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            },
                        )

                        AppTab.RULES.route -> RulesScreen(
                            rules = uiState.rules,
                            activeGlobalRecipientCount = uiState.activeRecipientsCount,
                            onAddRule = {
                                editingRule = null
                                showRuleEditor = true
                            },
                            onEditRule = { rule ->
                                editingRule = rule
                                showRuleEditor = true
                            },
                            onDeleteRule = { viewModel.deleteRule(it) },
                            onToggleRule = { id, enabled -> viewModel.toggleRuleEnabled(id, enabled) },
                            onOpenTemplates = { showTemplates = true },
                            onOpenSimulator = { showSimulator = true },
                        )

                        AppTab.RECIPIENTS.route -> RecipientsScreen(
                            recipients = uiState.recipients,
                            onAddRecipient = { email, label, onResult ->
                                viewModel.addRecipient(email, label, onResult)
                            },
                            onToggleRecipient = { id, enabled -> viewModel.toggleRecipientEnabled(id, enabled) },
                            onDeleteRecipient = { viewModel.deleteRecipient(it) },
                            onUnsavedChangesChanged = { hasUnsavedRecipientChanges = it },
                        )

                        AppTab.LOGS.route -> LogsScreen(
                            logs = uiState.logs,
                            retryingLogId = uiState.retryingLogId,
                            onRetryLog = { viewModel.retryLog(it) },
                            onDeleteLog = { viewModel.deleteLog(it) },
                            onClearAll = { viewModel.clearLogs() },
                        )

                        AppTab.SMTP.route -> SmtpSettingsScreen(
                            config = uiState.smtpConfig,
                            testState = uiState.smtpTestState,
                            activeRecipientCount = uiState.activeRecipientsCount,
                            onSave = {
                                viewModel.saveSmtpConfig(it)
                                hasUnsavedSmtpChanges = false
                            },
                            onVerify = { viewModel.verifySmtpConnection(it) },
                            onSendTestEmail = { viewModel.sendTestEmail(it) },
                            onClearTestState = { viewModel.clearSmtpTestState() },
                            onUnsavedChangesChanged = { hasUnsavedSmtpChanges = it },
                        )
                    }
                }
            }
        }
    }

    pendingNavigation?.let { action ->
        UnsavedChangesDialog(
            title = "Leave without saving?",
            message = "You have $pendingLeaveLabel. Stay on this screen to save or discard and leave?",
            onKeepEditing = { pendingNavigation = null },
            onDiscard = {
                hasUnsavedSmtpChanges = false
                hasUnsavedRecipientChanges = false
                pendingNavigation = null
                action()
            },
        )
    }

    if (showRuleEditor) {
        RuleEditorSheet(
            existingRule = editingRule,
            templates = uiState.templates,
            activeGlobalRecipientCount = uiState.activeRecipientsCount,
            onDismiss = {
                showRuleEditor = false
                editingRule = null
            },
            onSave = { rule ->
                viewModel.saveRule(rule)
                showRuleEditor = false
                editingRule = null
            },
        )
    }

    if (showSimulator) {
        RuleSimulatorSheet(
            rules = uiState.rules,
            templates = uiState.templates,
            recipients = uiState.recipients,
            isSending = uiState.isSimulating,
            smtpConfigured = uiState.smtpConfig.isConfigured,
            onDismiss = { showSimulator = false },
            onSimulateAndForward = { sender, body ->
                viewModel.simulateAndForward(sender, body) {
                    showSimulator = false
                    currentTab = AppTab.LOGS
                }
            },
        )
    }
}

@Composable
private fun NavTabIcon(
    item: NavItem,
    selected: Boolean,
    failedCount: Int,
    smtpMissing: Boolean,
) {
    val iconVector = if (selected) item.selectedIcon else item.unselectedIcon
    when {
        item.tab == AppTab.LOGS && failedCount > 0 -> BadgedBox(
            badge = {
                Badge { Text(if (failedCount > 9) "9+" else failedCount.toString()) }
            },
        ) {
            Icon(iconVector, contentDescription = null)
        }
        item.tab == AppTab.SMTP && smtpMissing -> BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.tertiary)
            },
        ) {
            Icon(iconVector, contentDescription = null)
        }
        else -> Icon(iconVector, contentDescription = null)
    }
}
