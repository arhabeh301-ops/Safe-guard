package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Rule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.VpnStatus
import com.example.ui.MainViewModel
import com.example.ui.components.PinModalDialog
import com.example.ui.components.TestBlockerDialog
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AppsScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.ShieldScreen
import com.example.ui.theme.SafeGuardTheme

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    SHIELD("shield", R.string.nav_shield, Icons.Rounded.Shield, Icons.Outlined.Shield),
    RULES("rules", R.string.nav_rules, Icons.Rounded.Rule, Icons.Outlined.Rule),
    APPS("apps", R.string.nav_apps, Icons.Rounded.Apps, Icons.Outlined.Apps),
    ACTIVITY("activity", R.string.nav_activity, Icons.Rounded.History, Icons.Outlined.History),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SafeGuardTheme {
                SafeGuardRoot()
            }
        }
    }
}

@Composable
private fun SafeGuardRoot(
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val diagnosticState by viewModel.diagnosticState.collectAsStateWithLifecycle()
    val pinModalState by viewModel.pinModalState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val deletedRuleUndo by viewModel.deletedRuleUndo.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.SHIELD) }
    var activityInitialSubTab by remember { mutableIntStateOf(0) }
    var showAddDomainDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpnService()
        } else {
            viewModel.showMessage("VPN permission is required to enable local filtering")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            viewModel.startVpnService()
        }
    }

    fun requestToggleVpn() {
        when (uiState.vpnState.status) {
            VpnStatus.RUNNING -> viewModel.requestStopVpnService()
            VpnStatus.CONNECTING -> Unit
            VpnStatus.STOPPED, VpnStatus.ERROR -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val prepareIntent = VpnService.prepare(context)
                    if (prepareIntent != null) {
                        vpnPermissionLauncher.launch(prepareIntent)
                    } else {
                        viewModel.startVpnService()
                    }
                }
            }
        }
    }

    LaunchedEffect(snackbarMessage, deletedRuleUndo) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        val hasUndo = deletedRuleUndo != null
        val res = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = if (hasUndo) "Undo" else null,
            duration = SnackbarDuration.Short,
        )
        if (res == SnackbarResult.ActionPerformed && hasUndo) {
            viewModel.undoDeleteRule()
        } else if (hasUndo) {
            viewModel.clearUndoRule()
        }
        viewModel.consumeSnackbar()
    }

    BackHandler(enabled = currentTab != AppTab.SHIELD) {
        currentTab = AppTab.SHIELD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentTab == AppTab.RULES) {
                    FloatingActionButton(
                        onClick = { showAddDomainDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_domain_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add_domain),
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (tab == AppTab.ACTIVITY) activityInitialSubTab = 0
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == AppTab.ACTIVITY) activityInitialSubTab = 0
                                    currentTab = tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(targetState = currentTab, label = "tabCrossfade") { tab ->
                        when (tab) {
                            AppTab.SHIELD -> ShieldScreen(
                                uiState = uiState,
                                onToggleVpn = { requestToggleVpn() },
                                onOpenTestBlocker = { viewModel.openDiagnosticTester() },
                                onNavigateToApps = { currentTab = AppTab.APPS },
                                onNavigateToRules = { currentTab = AppTab.RULES },
                                onNavigateToSettings = {
                                    activityInitialSubTab = 1
                                    currentTab = AppTab.ACTIVITY
                                },
                                contentPadding = innerPadding,
                            )

                            AppTab.RULES -> RulesScreen(
                                uiState = uiState,
                                onToggleSetting = { update -> viewModel.toggleCategory(update) },
                                onAddDomain = { domain, type -> viewModel.addDomainRule(domain, type) },
                                onToggleRule = { rule -> viewModel.toggleRuleEnabled(rule) },
                                onDeleteRule = { rule -> viewModel.deleteRule(rule) },
                                contentPadding = innerPadding,
                                showAddDialog = showAddDomainDialog,
                                onDismissAddDialog = { showAddDomainDialog = false },
                            )

                            AppTab.APPS -> AppsScreen(
                                uiState = uiState,
                                getAppIcon = { pkg -> viewModel.getAppIcon(pkg) },
                                onToggleAppProtected = { appInfo, isProtected ->
                                    viewModel.setAppProtected(appInfo, isProtected)
                                },
                                contentPadding = innerPadding,
                            )

                            AppTab.ACTIVITY -> ActivityScreen(
                                uiState = uiState,
                                initialSubTab = activityInitialSubTab,
                                onSelectUpstreamDns = { dns -> viewModel.selectUpstreamDns(dns) },
                                onClearLogs = { viewModel.clearLogs() },
                                onSetupOrChangePin = { viewModel.openPinSetup() },
                                onDisablePin = { viewModel.requestDisablePin() },
                                contentPadding = innerPadding,
                            )
                        }
                    }
                }
            }
        }
    }

    TestBlockerDialog(
        state = diagnosticState,
        onInputChange = { viewModel.updateDiagnosticInput(it) },
        onRunTest = { override -> viewModel.runDiagnostic(override) },
        onDismiss = { viewModel.closeDiagnosticTester() },
    )

    PinModalDialog(
        state = pinModalState,
        onVerify = { pin -> viewModel.verifyEnteredPin(pin) },
        onSaveNewPin = { pin -> viewModel.saveNewPin(pin) },
        onDismiss = { viewModel.dismissPinModal() },
    )
}
