package com.example.ui.viewmodel

import android.app.Application
import android.net.VpnService
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DailyUsageEntity
import com.example.data.local.NetGuardRepository
import com.example.data.local.NetGuardSettings
import com.example.data.network.AppUsageItem
import com.example.data.network.DailyUsageSnapshot
import com.example.data.network.DataUsageTracker
import com.example.data.network.InstalledAppInfo
import com.example.service.DataMonitorService
import com.example.service.FirewallMode
import com.example.service.FirewallStateHolder
import com.example.service.FirewallVpnService
import com.example.service.NotificationHelper
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ProtectionStatus {
    OFF,
    ACTIVE_SAFE,
    ACTIVE_WARNING,
    BLOCKED_PHONE_ONLY,
    BLOCKED_WHATSAPP_ONLY,
    BLOCKED_ALL,
    PAUSED_TODAY
}

data class MainUiState(
    val settings: NetGuardSettings = NetGuardSettings(),
    val usage: DailyUsageSnapshot = DailyUsageSnapshot(),
    val isFirewallRunning: Boolean = false,
    val firewallMode: FirewallMode = FirewallMode.NONE,
    val isMonitorRunning: Boolean = false,
    val hasUsageStatsPermission: Boolean = false,
    val hasVpnConsent: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val countdownToMidnight: String = FormatUtils.formatCountdownToMidnight(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val whitelistedPackages: Set<String> = setOf(NetGuardRepository.WHATSAPP_PACKAGE),
    val searchQuery: String = "",
    val topAppsToday: List<AppUsageItem> = emptyList(),
    val recentHistory: List<DailyUsageEntity> = emptyList(),
    val isLoadingApps: Boolean = true,
    val isRefreshing: Boolean = false
) {
    val usageRatio: Float
        get() = if (settings.dailyLimitBytes <= 0L) 0f
        else (usage.totalBytes.toFloat() / settings.dailyLimitBytes.toFloat()).coerceAtLeast(0f)

    val remainingBytes: Long
        get() = (settings.dailyLimitBytes - usage.totalBytes).coerceAtLeast(0L)

    val exceededBytes: Long
        get() = (usage.totalBytes - settings.dailyLimitBytes).coerceAtLeast(0L)

    val whatsappUsageRatio: Float
        get() = if (settings.whatsappDailyLimitBytes <= 0L) 0f
        else (usage.whatsappTotalBytes.toFloat() / settings.whatsappDailyLimitBytes.toFloat()).coerceAtLeast(0f)

    val whatsappRemainingBytes: Long
        get() = (settings.whatsappDailyLimitBytes - usage.whatsappTotalBytes).coerceAtLeast(0L)

    val whatsappExceededBytes: Long
        get() = (usage.whatsappTotalBytes - settings.whatsappDailyLimitBytes).coerceAtLeast(0L)

    val isWhatsappLimitReached: Boolean
        get() = settings.isWhatsappLimitEnabled && usage.whatsappTotalBytes >= settings.whatsappDailyLimitBytes

    val isWhatsappBlockedNow: Boolean
        get() = firewallMode == FirewallMode.BLOCK_ONLY_WA ||
            firewallMode == FirewallMode.BLOCK_ALL_INCLUDING_WA ||
            (settings.isMonitoringEnabled && isWhatsappLimitReached && !settings.isWhatsappPausedForToday)

    val isPhoneBlockedNow: Boolean
        get() = firewallMode == FirewallMode.BLOCK_ALL_EXCEPT_WA ||
            firewallMode == FirewallMode.BLOCK_ALL_INCLUDING_WA ||
            settings.isManualBlockEnabled ||
            (settings.isMonitoringEnabled && usage.totalBytes >= settings.dailyLimitBytes && !settings.isPausedForToday)

    val protectionStatus: ProtectionStatus
        get() = when {
            firewallMode == FirewallMode.BLOCK_ALL_INCLUDING_WA -> ProtectionStatus.BLOCKED_ALL
            firewallMode == FirewallMode.BLOCK_ONLY_WA -> ProtectionStatus.BLOCKED_WHATSAPP_ONLY
            firewallMode == FirewallMode.BLOCK_ALL_EXCEPT_WA -> ProtectionStatus.BLOCKED_PHONE_ONLY
            settings.isManualBlockEnabled -> ProtectionStatus.BLOCKED_PHONE_ONLY
            !settings.isMonitoringEnabled -> ProtectionStatus.OFF
            isPhoneBlockedNow && isWhatsappBlockedNow -> ProtectionStatus.BLOCKED_ALL
            isPhoneBlockedNow -> ProtectionStatus.BLOCKED_PHONE_ONLY
            isWhatsappBlockedNow -> ProtectionStatus.BLOCKED_WHATSAPP_ONLY
            (settings.isPausedForToday && usage.totalBytes >= settings.dailyLimitBytes) ||
                (settings.isWhatsappPausedForToday && isWhatsappLimitReached) -> ProtectionStatus.PAUSED_TODAY
            usageRatio >= 0.80f || (settings.isWhatsappLimitEnabled && whatsappUsageRatio >= 0.80f) -> ProtectionStatus.ACTIVE_WARNING
            else -> ProtectionStatus.ACTIVE_SAFE
        }

    val allPermissionsGranted: Boolean
        get() = hasUsageStatsPermission && hasVpnConsent && hasNotificationPermission

    val filteredInstalledApps: List<InstalledAppInfo>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return installedApps
            return installedApps.filter { app ->
                app.appName.lowercase().contains(q) || app.packageName.lowercase().contains(q)
            }
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = NetGuardRepository(appContext)
    private val tracker = DataUsageTracker(appContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultWhatsAppWhitelisted()
            DataMonitorService.scheduleNextMidnightAlarm(appContext)
            loadInstalledApps()
            refreshUsageAndPermissions()
        }

        viewModelScope.launch {
            combine(
                repository.preferences.settingsFlow,
                repository.whitelistedAppsFlow,
                repository.recentHistoryFlow,
                FirewallStateHolder.firewallMode,
                FirewallStateHolder.liveUsage
            ) { settings, whitelisted, history, mode, liveUsage ->
                val packageSet = whitelisted.map { it.packageName }.toSet() +
                    NetGuardRepository.WHATSAPP_PACKAGE
                _uiState.update { current ->
                    val mergedUsage = if (liveUsage.totalBytes > 0L || liveUsage.whatsappTotalBytes > 0L || FirewallStateHolder.isMonitorRunning.value) {
                        liveUsage
                    } else {
                        current.usage
                    }
                    current.copy(
                        settings = settings,
                        whitelistedPackages = packageSet,
                        recentHistory = history,
                        isFirewallRunning = mode != FirewallMode.NONE,
                        firewallMode = mode,
                        isMonitorRunning = FirewallStateHolder.isMonitorRunning.value,
                        usage = mergedUsage
                    )
                }
            }.collect {}
        }

        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(5_000L)
                refreshUsageAndPermissions(refreshAppsStats = false)
            }
        }
    }

    fun refreshUsageAndPermissions(refreshAppsStats: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isRefreshing = true) }

            val hasUsage = tracker.hasUsageStatsPermission()
            val hasVpn = VpnService.prepare(appContext) == null
            val hasNotif = NotificationHelper.canPostNotifications(appContext)

            val todayKey = FormatUtils.todayDateKey()
            val settings = repository.preferences.getSettings()

            if (settings.lastResetDateKey != todayKey) {
                repository.preferences.resetForNewDay(
                    newDateKey = todayKey,
                    currentRawTotal = tracker.getCurrentRawTrafficTotal(),
                    currentWaRawTotal = tracker.getCurrentWhatsappRawTraffic()
                )
                FirewallVpnService.stop(appContext)
            }

            val snapshot = tracker.readTodayUsage(repository.preferences)
            FirewallStateHolder.updateLiveUsage(snapshot)

            val currentSettings = repository.preferences.getSettings()
            repository.recordDailyUsage(
                dateKey = todayKey,
                mobileBytes = snapshot.mobileBytes,
                wifiBytes = snapshot.wifiBytes,
                totalBytes = snapshot.totalBytes,
                limitBytes = currentSettings.dailyLimitBytes,
                blockedTriggered = FirewallStateHolder.isFirewallRunning.value ||
                    (currentSettings.isMonitoringEnabled && snapshot.totalBytes >= currentSettings.dailyLimitBytes)
            )

            val topApps = if (refreshAppsStats && hasUsage) {
                tracker.readTopAppUsageToday()
            } else {
                _uiState.value.topAppsToday
            }

            _uiState.update {
                it.copy(
                    usage = snapshot,
                    hasUsageStatsPermission = hasUsage,
                    hasVpnConsent = hasVpn,
                    hasNotificationPermission = hasNotif,
                    countdownToMidnight = FormatUtils.formatCountdownToMidnight(),
                    topAppsToday = topApps,
                    isRefreshing = false
                )
            }
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingApps = true) }
            val apps = tracker.loadInstalledLaunchableApps()
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    isLoadingApps = false
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setDailyLimitBytes(limitBytes: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.preferences.setDailyLimitBytes(limitBytes)
            if (limitBytes > _uiState.value.usage.totalBytes) {
                repository.preferences.setPausedForToday(false)
            }
            val updated = repository.preferences.getSettings()
            if (updated.isMonitoringEnabled || updated.isManualBlockEnabled) {
                DataMonitorService.evaluateNow(appContext)
            }
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun setWhatsappLimitEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.preferences.setWhatsappLimitEnabled(enabled)
            val updated = repository.preferences.getSettings()
            if (updated.isMonitoringEnabled || updated.isManualBlockEnabled) {
                DataMonitorService.evaluateNow(appContext)
            }
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun setWhatsappDailyLimitBytes(limitBytes: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.preferences.setWhatsappDailyLimitBytes(limitBytes)
            if (limitBytes > _uiState.value.usage.whatsappTotalBytes) {
                repository.preferences.setWhatsappPausedForToday(false)
            }
            val updated = repository.preferences.getSettings()
            if (updated.isMonitoringEnabled || updated.isManualBlockEnabled) {
                DataMonitorService.evaluateNow(appContext)
            }
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun setWhatsappPausedForToday(paused: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.preferences.setWhatsappPausedForToday(paused)
            val updated = repository.preferences.getSettings()
            if (updated.isMonitoringEnabled || updated.isManualBlockEnabled) {
                DataMonitorService.evaluateNow(appContext)
            }
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.preferences.setMonitoringEnabled(enabled)
            if (enabled) {
                repository.preferences.setAllPausedForToday(false)
                DataMonitorService.start(appContext)
            } else {
                FirewallVpnService.stop(appContext)
                DataMonitorService.stop(appContext)
            }
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun setManualBlockEnabled(enable: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (enable) {
                repository.preferences.setMonitoringEnabled(true)
                repository.preferences.setManualBlockEnabled(true)
                val settings = repository.preferences.getSettings()
                val waBlocked = settings.isWhatsappLimitEnabled &&
                    !settings.isWhatsappPausedForToday &&
                    _uiState.value.usage.whatsappTotalBytes >= settings.whatsappDailyLimitBytes
                val mode = if (waBlocked) FirewallMode.BLOCK_ALL_INCLUDING_WA else FirewallMode.BLOCK_ALL_EXCEPT_WA
                FirewallVpnService.start(appContext, mode)
                DataMonitorService.start(appContext)
            } else {
                repository.preferences.setManualBlockEnabled(false)
                val settings = repository.preferences.getSettings()
                val phoneReached = _uiState.value.usage.totalBytes >= settings.dailyLimitBytes
                val waReached = settings.isWhatsappLimitEnabled &&
                    _uiState.value.usage.whatsappTotalBytes >= settings.whatsappDailyLimitBytes
                if (settings.isMonitoringEnabled) {
                    if (phoneReached) repository.preferences.setPausedForToday(true)
                    if (waReached) repository.preferences.setWhatsappPausedForToday(true)
                }
                FirewallVpnService.stop(appContext)
                if (settings.isMonitoringEnabled) {
                    DataMonitorService.evaluateNow(appContext)
                }
            }
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun resumeAutomaticBlocking() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.preferences.setAllPausedForToday(false)
            DataMonitorService.evaluateNow(appContext)
            refreshUsageAndPermissions(refreshAppsStats = false)
        }
    }

    fun toggleAppWhitelisted(packageName: String, appName: String, allowed: Boolean) {
        if (packageName == NetGuardRepository.WHATSAPP_PACKAGE) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.setAppWhitelisted(packageName, appName, allowed)
            if (FirewallStateHolder.isFirewallRunning.value) {
                FirewallVpnService.refreshWhitelist(appContext)
            }
        }
    }
}
