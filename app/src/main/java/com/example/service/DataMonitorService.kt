package com.example.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.data.local.NetGuardRepository
import com.example.data.network.DataUsageTracker
import com.example.receiver.MidnightResetReceiver
import com.example.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DataMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: NetGuardRepository
    private lateinit var tracker: DataUsageTracker

    private var monitorJob: Job? = null
    private var lastPersistedTimeMs = 0L
    private var lastNotificationSummary = ""

    override fun onCreate() {
        super.onCreate()
        repository = NetGuardRepository(applicationContext)
        tracker = DataUsageTracker(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    FirewallVpnService.stop(applicationContext)
                    FirewallStateHolder.setMonitorRunning(false)
                    stopForegroundCompat()
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_PAUSE_BLOCKING_TODAY -> {
                startForegroundCompat()
                serviceScope.launch {
                    repository.preferences.setAllPausedForToday(true)
                    FirewallVpnService.stop(applicationContext)
                    evaluateOnce(forcePersist = true)
                }
            }
            ACTION_EVALUATE_NOW -> {
                startForegroundCompat()
                ensureMonitoringLoop()
                serviceScope.launch {
                    evaluateOnce(forcePersist = true)
                }
            }
            else -> {
                startForegroundCompat()
                scheduleNextMidnightAlarm(applicationContext)
                ensureMonitoringLoop()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        FirewallStateHolder.setMonitorRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val currentUsage = FirewallStateHolder.liveUsage.value
        val notification = NotificationHelper.buildMonitorNotification(
            context = this,
            usedBytes = currentUsage.totalBytes,
            limitBytes = 1024L * 1024L * 1024L,
            waUsedBytes = currentUsage.whatsappTotalBytes,
            waLimitBytes = 100L * 1024L * 1024L,
            isWaLimitEnabled = true,
            firewallMode = FirewallStateHolder.firewallMode.value
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.MONITOR_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.MONITOR_NOTIFICATION_ID, notification)
        }
        FirewallStateHolder.setMonitorRunning(true)
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun ensureMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            repository.ensureDefaultWhatsAppWhitelisted()
            while (isActive) {
                evaluateOnce(forcePersist = false)
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun evaluateOnce(forcePersist: Boolean) {
        val now = System.currentTimeMillis()
        val todayKey = FormatUtils.todayDateKey(now)
        var settings = repository.preferences.getSettings()

        // Automatic midnight rollover check (resets both Phone and WhatsApp limits)
        if (settings.lastResetDateKey != todayKey) {
            repository.preferences.resetForNewDay(
                newDateKey = todayKey,
                currentRawTotal = tracker.getCurrentRawTrafficTotal(),
                currentWaRawTotal = tracker.getCurrentWhatsappRawTraffic()
            )
            FirewallVpnService.stop(applicationContext)
            NotificationHelper.sendMidnightResetNotification(applicationContext)
            scheduleNextMidnightAlarm(applicationContext)
            settings = repository.preferences.getSettings()
        }

        val snapshot = tracker.readTodayUsage(repository.preferences)
        FirewallStateHolder.updateLiveUsage(snapshot)

        val phoneReachedLimit = snapshot.totalBytes >= settings.dailyLimitBytes
        val warningThreshold = (settings.dailyLimitBytes * 80L) / 100L
        val phoneReachedWarning = snapshot.totalBytes >= warningThreshold && !phoneReachedLimit

        val waReachedLimit = settings.isWhatsappLimitEnabled &&
            snapshot.whatsappTotalBytes >= settings.whatsappDailyLimitBytes

        if (settings.isMonitoringEnabled && phoneReachedWarning && settings.warningSentDateKey != todayKey) {
            val remaining = (settings.dailyLimitBytes - snapshot.totalBytes).coerceAtLeast(0L)
            NotificationHelper.sendWarningNotification(applicationContext, remaining)
            repository.preferences.markWarningSent(todayKey)
        }

        // Independent evaluation of Phone quota vs WhatsApp quota
        val blockPhoneApps = settings.isManualBlockEnabled ||
            (settings.isMonitoringEnabled && !settings.isPausedForToday && phoneReachedLimit)
        val blockWhatsapp = settings.isMonitoringEnabled &&
            settings.isWhatsappLimitEnabled &&
            !settings.isWhatsappPausedForToday &&
            waReachedLimit

        val desiredMode = when {
            blockPhoneApps && blockWhatsapp -> FirewallMode.BLOCK_ALL_INCLUDING_WA
            blockPhoneApps && !blockWhatsapp -> FirewallMode.BLOCK_ALL_EXCEPT_WA
            !blockPhoneApps && blockWhatsapp -> FirewallMode.BLOCK_ONLY_WA
            else -> FirewallMode.NONE
        }

        val vpnPermissionGranted = VpnService.prepare(applicationContext) == null
        val currentRunningMode = if (FirewallStateHolder.isFirewallRunning.value) {
            FirewallStateHolder.firewallMode.value
        } else {
            FirewallMode.NONE
        }

        if (desiredMode != FirewallMode.NONE && vpnPermissionGranted) {
            if (currentRunningMode != desiredMode) {
                FirewallVpnService.start(applicationContext, desiredMode)
            }
            if (phoneReachedLimit && !settings.isManualBlockEnabled && settings.blockedAlertSentDateKey != todayKey) {
                NotificationHelper.sendBlockedNotification(
                    context = applicationContext,
                    allBlocked = blockWhatsapp
                )
                repository.preferences.markBlockedAlertSent(todayKey)
            }
            if (blockWhatsapp && settings.whatsappBlockedAlertSentDateKey != todayKey) {
                NotificationHelper.sendWhatsappBlockedNotification(
                    context = applicationContext,
                    phoneAlsoBlocked = blockPhoneApps
                )
                repository.preferences.markWhatsappBlockedAlertSent(todayKey)
            }
        } else {
            if (FirewallStateHolder.isFirewallRunning.value) {
                FirewallVpnService.stop(applicationContext)
            }
        }

        if (forcePersist || now - lastPersistedTimeMs >= PERSIST_INTERVAL_MS) {
            repository.recordDailyUsage(
                dateKey = todayKey,
                mobileBytes = snapshot.mobileBytes,
                wifiBytes = snapshot.wifiBytes,
                totalBytes = snapshot.totalBytes,
                limitBytes = settings.dailyLimitBytes,
                blockedTriggered = desiredMode != FirewallMode.NONE || phoneReachedLimit || waReachedLimit
            )
            lastPersistedTimeMs = now
        }

        val effectiveMode = if (vpnPermissionGranted) desiredMode else FirewallMode.NONE
        val summaryKey = "${snapshot.totalBytes / (1024L * 1024L)}:${settings.dailyLimitBytes}:" +
            "${snapshot.whatsappTotalBytes / (1024L * 1024L)}:${settings.whatsappDailyLimitBytes}:" +
            "${settings.isWhatsappLimitEnabled}:$effectiveMode"
        if (summaryKey != lastNotificationSummary) {
            lastNotificationSummary = summaryKey
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val updatedNotification = NotificationHelper.buildMonitorNotification(
                context = this,
                usedBytes = snapshot.totalBytes,
                limitBytes = settings.dailyLimitBytes,
                waUsedBytes = snapshot.whatsappTotalBytes,
                waLimitBytes = settings.whatsappDailyLimitBytes,
                isWaLimitEnabled = settings.isWhatsappLimitEnabled,
                firewallMode = effectiveMode
            )
            manager.notify(NotificationHelper.MONITOR_NOTIFICATION_ID, updatedNotification)
        }

        if (!settings.isMonitoringEnabled && !settings.isManualBlockEnabled) {
            FirewallStateHolder.setMonitorRunning(false)
            stopForegroundCompat()
            stopSelf()
        }
    }

    companion object {
        const val ACTION_START = "com.example.action.MONITOR_START"
        const val ACTION_STOP = "com.example.action.MONITOR_STOP"
        const val ACTION_EVALUATE_NOW = "com.example.action.MONITOR_EVALUATE_NOW"
        const val ACTION_PAUSE_BLOCKING_TODAY = "com.example.action.PAUSE_BLOCKING_TODAY"

        private const val POLL_INTERVAL_MS = 3_000L
        private const val PERSIST_INTERVAL_MS = 30_000L

        fun start(context: Context) {
            val intent = Intent(context, DataMonitorService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun evaluateNow(context: Context) {
            val intent = Intent(context, DataMonitorService::class.java).apply {
                action = ACTION_EVALUATE_NOW
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DataMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun scheduleNextMidnightAlarm(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val triggerAt = FormatUtils.nextMidnightMillis() + 2_000L
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                9001,
                Intent(context, MidnightResetReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }
}
