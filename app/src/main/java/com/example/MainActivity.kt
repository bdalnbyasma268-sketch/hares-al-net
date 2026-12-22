package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.ExceptionsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.HaresAlNetTheme
import com.example.ui.viewmodel.MainViewModel

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Shield, Icons.Outlined.Shield),
    EXCEPTIONS("exceptions", R.string.nav_exceptions, Icons.Rounded.VerifiedUser, Icons.Outlined.VerifiedUser),
    HISTORY("history", R.string.nav_history, Icons.Rounded.BarChart, Icons.Outlined.BarChart)
}

private enum class PendingVpnAction {
    NONE,
    ENABLE_MONITORING,
    BLOCK_NOW
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            HaresAlNetTheme {
                HaresAlNetApp()
            }
        }
    }
}

@Composable
private fun HaresAlNetApp(
    viewModel: MainViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var pendingVpnAction by remember { mutableStateOf(PendingVpnAction.NONE) }

    // Refresh permissions & real usage whenever the user returns from system settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshUsageAndPermissions(refreshAppsStats = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val granted = result.resultCode == Activity.RESULT_OK || VpnService.prepare(context) == null
        val action = pendingVpnAction
        pendingVpnAction = PendingVpnAction.NONE
        if (granted) {
            when (action) {
                PendingVpnAction.ENABLE_MONITORING -> viewModel.setMonitoringEnabled(true)
                PendingVpnAction.BLOCK_NOW -> viewModel.setManualBlockEnabled(true)
                PendingVpnAction.NONE -> viewModel.refreshUsageAndPermissions(refreshAppsStats = false)
            }
        } else {
            viewModel.refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshUsageAndPermissions(refreshAppsStats = false)
    }

    fun requestVpnConsent(actionAfterConsent: PendingVpnAction) {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent == null) {
            when (actionAfterConsent) {
                PendingVpnAction.ENABLE_MONITORING -> viewModel.setMonitoringEnabled(true)
                PendingVpnAction.BLOCK_NOW -> viewModel.setManualBlockEnabled(true)
                PendingVpnAction.NONE -> viewModel.refreshUsageAndPermissions(refreshAppsStats = false)
            }
        } else {
            pendingVpnAction = actionAfterConsent
            vpnPermissionLauncher.launch(prepareIntent)
        }
    }

    fun openUsageAccessSettings() {
        val packageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        try {
            context.startActivity(packageIntent)
        } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        if (useNavigationRail) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }

                    AppTabContent(
                        currentTab = currentTab,
                        uiState = uiState,
                        viewModel = viewModel,
                        onRequestUsage = ::openUsageAccessSettings,
                        onRequestVpn = { requestVpnConsent(PendingVpnAction.NONE) },
                        onRequestNotifications = ::requestNotifications,
                        onEnableMonitoringWithVpn = { enabled ->
                            if (enabled) {
                                requestVpnConsent(PendingVpnAction.ENABLE_MONITORING)
                            } else {
                                viewModel.setMonitoringEnabled(false)
                            }
                        },
                        onBlockNowWithVpn = { requestVpnConsent(PendingVpnAction.BLOCK_NOW) },
                        onNavigateTab = { currentTab = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_bar_${tab.route}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                AppTabContent(
                    currentTab = currentTab,
                    uiState = uiState,
                    viewModel = viewModel,
                    onRequestUsage = ::openUsageAccessSettings,
                    onRequestVpn = { requestVpnConsent(PendingVpnAction.NONE) },
                    onRequestNotifications = ::requestNotifications,
                    onEnableMonitoringWithVpn = { enabled ->
                        if (enabled) {
                            requestVpnConsent(PendingVpnAction.ENABLE_MONITORING)
                        } else {
                            viewModel.setMonitoringEnabled(false)
                        }
                    },
                    onBlockNowWithVpn = { requestVpnConsent(PendingVpnAction.BLOCK_NOW) },
                    onNavigateTab = { currentTab = it },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun AppTabContent(
    currentTab: AppTab,
    uiState: com.example.ui.viewmodel.MainUiState,
    viewModel: MainViewModel,
    onRequestUsage: () -> Unit,
    onRequestVpn: () -> Unit,
    onRequestNotifications: () -> Unit,
    onEnableMonitoringWithVpn: (Boolean) -> Unit,
    onBlockNowWithVpn: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    when (currentTab) {
        AppTab.HOME -> HomeScreen(
            uiState = uiState,
            onRefresh = { viewModel.refreshUsageAndPermissions(refreshAppsStats = true) },
            onToggleMonitoring = onEnableMonitoringWithVpn,
            onSaveDailyLimit = { viewModel.setDailyLimitBytes(it) },
            onToggleWhatsappLimit = { viewModel.setWhatsappLimitEnabled(it) },
            onSaveWhatsappLimit = { viewModel.setWhatsappDailyLimitBytes(it) },
            onPauseWhatsappBlock = { viewModel.setWhatsappPausedForToday(true) },
            onResumeWhatsappBlock = { viewModel.setWhatsappPausedForToday(false) },
            onBlockNow = onBlockNowWithVpn,
            onUnblockNow = { viewModel.setManualBlockEnabled(false) },
            onResumeBlocking = { viewModel.resumeAutomaticBlocking() },
            onRequestUsagePermission = onRequestUsage,
            onRequestVpnPermission = onRequestVpn,
            onRequestNotificationPermission = onRequestNotifications,
            onOpenExceptionsTab = { onNavigateTab(AppTab.EXCEPTIONS) },
            modifier = modifier
        )
        AppTab.EXCEPTIONS -> ExceptionsScreen(
            uiState = uiState,
            onSearchQueryChange = { viewModel.updateSearchQuery(it) },
            onToggleAppException = { pkg, name, allowed ->
                viewModel.toggleAppWhitelisted(pkg, name, allowed)
            },
            onBackToHome = { onNavigateTab(AppTab.HOME) },
            modifier = modifier
        )
        AppTab.HISTORY -> HistoryScreen(
            uiState = uiState,
            onRequestUsagePermission = onRequestUsage,
            onBackToHome = { onNavigateTab(AppTab.HOME) },
            modifier = modifier
        )
    }
}
