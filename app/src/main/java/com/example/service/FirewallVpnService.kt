package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import com.example.data.local.NetGuardRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream

class FirewallVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var repository: NetGuardRepository

    @Volatile
    private var vpnInterface: ParcelFileDescriptor? = null
    @Volatile
    private var activeMode: FirewallMode = FirewallMode.NONE
    private var drainJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        repository = NetGuardRepository(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopFirewallInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_REFRESH_WHITELIST -> {
                val modeToKeep = activeMode.takeIf { it != FirewallMode.NONE }
                    ?: FirewallStateHolder.firewallMode.value
                if (modeToKeep != FirewallMode.NONE) {
                    startForegroundCompat(modeToKeep)
                    serviceScope.launch { establishBlackholeTunnel(modeToKeep) }
                }
            }
            else -> {
                val modeName = intent?.getStringExtra(EXTRA_FIREWALL_MODE)
                val requestedMode = modeName?.let {
                    runCatching { FirewallMode.valueOf(it) }.getOrNull()
                } ?: FirewallMode.BLOCK_ALL_EXCEPT_WA

                if (requestedMode == FirewallMode.NONE) {
                    stopFirewallInternal()
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundCompat(requestedMode)
                serviceScope.launch { establishBlackholeTunnel(requestedMode) }
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        stopFirewallInternal()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopFirewallInternal()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(mode: FirewallMode) {
        val notification = NotificationHelper.buildVpnNotification(this, mode)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NotificationHelper.VPN_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NotificationHelper.VPN_NOTIFICATION_ID, notification)
        }
    }

    private suspend fun establishBlackholeTunnel(mode: FirewallMode) {
        closeExistingInterface()

        val whitelistedPackages = repository.getWhitelistedPackages()
        val whatsappPackages = setOf(
            NetGuardRepository.WHATSAPP_PACKAGE,
            NetGuardRepository.WHATSAPP_BUSINESS_PACKAGE
        )

        val builder = Builder()
            .setSession("حارس النت")
            .setMtu(1500)
            .addAddress("10.88.0.1", 32)
            .addRoute("0.0.0.0", 0)
            .addAddress("fd88:1234::1", 128)
            .addRoute("::", 0)
            .addDnsServer("10.88.0.2")
            .setBlocking(true)

        when (mode) {
            FirewallMode.BLOCK_ONLY_WA -> {
                // Route ONLY WhatsApp traffic into the local blackhole; all other apps bypass VPN!
                var addedCount = 0
                for (pkg in whatsappPackages) {
                    try {
                        builder.addAllowedApplication(pkg)
                        addedCount++
                    } catch (_: PackageManager.NameNotFoundException) {
                        // WhatsApp variant not installed
                    }
                }
                if (addedCount == 0) {
                    // Neither WhatsApp nor WhatsApp Business is installed — do not accidentally block all apps
                    FirewallStateHolder.setFirewallState(running = false, mode = FirewallMode.NONE)
                    stopSelf()
                    return
                }
            }

            FirewallMode.BLOCK_ALL_EXCEPT_WA -> {
                // Block every app EXCEPT WhatsApp and user-whitelisted apps
                val excluded = whitelistedPackages + whatsappPackages + packageName
                for (pkg in excluded) {
                    try {
                        builder.addDisallowedApplication(pkg)
                    } catch (_: PackageManager.NameNotFoundException) {
                        // Skip uninstalled packages
                    }
                }
            }

            FirewallMode.BLOCK_ALL_INCLUDING_WA -> {
                // Block every app INCLUDING WhatsApp (keep only non-WhatsApp user exceptions + our app)
                val excluded = (whitelistedPackages - whatsappPackages) + packageName
                for (pkg in excluded) {
                    try {
                        builder.addDisallowedApplication(pkg)
                    } catch (_: PackageManager.NameNotFoundException) {
                        // Skip uninstalled packages
                    }
                }
            }

            FirewallMode.NONE -> {
                stopFirewallInternal()
                stopSelf()
                return
            }
        }

        val established = try {
            builder.establish()
        } catch (_: Exception) {
            null
        }

        if (established == null) {
            activeMode = FirewallMode.NONE
            FirewallStateHolder.setFirewallState(running = false, mode = FirewallMode.NONE)
            stopSelf()
            return
        }

        vpnInterface = established
        activeMode = mode
        FirewallStateHolder.setFirewallState(running = true, mode = mode)

        drainJob = serviceScope.launch {
            val buffer = ByteArray(32_768)
            try {
                FileInputStream(established.fileDescriptor).use { input ->
                    while (isActive && vpnInterface != null) {
                        val read = input.read(buffer)
                        if (read < 0) break
                    }
                }
            } catch (_: Exception) {
                // Tunnel closed when firewall stops or switches mode
            }
        }
    }

    private fun closeExistingInterface() {
        drainJob?.cancel()
        drainJob = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
            // Ignore close error
        }
        vpnInterface = null
    }

    private fun stopFirewallInternal() {
        closeExistingInterface()
        activeMode = FirewallMode.NONE
        FirewallStateHolder.setFirewallState(running = false, mode = FirewallMode.NONE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        const val ACTION_START = "com.example.action.VPN_START"
        const val ACTION_STOP = "com.example.action.VPN_STOP"
        const val ACTION_REFRESH_WHITELIST = "com.example.action.VPN_REFRESH_WHITELIST"
        const val EXTRA_FIREWALL_MODE = "com.example.extra.FIREWALL_MODE"

        fun start(context: Context, mode: FirewallMode) {
            if (mode == FirewallMode.NONE) {
                stop(context)
                return
            }
            if (prepare(context) != null) return
            val intent = Intent(context, FirewallVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_FIREWALL_MODE, mode.name)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun refreshWhitelist(context: Context) {
            if (!FirewallStateHolder.isFirewallRunning.value) return
            if (prepare(context) != null) return
            val intent = Intent(context, FirewallVpnService::class.java).apply {
                action = ACTION_REFRESH_WHITELIST
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FirewallVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
