package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.NetGuardRepository
import com.example.data.network.DataUsageTracker
import com.example.service.DataMonitorService
import com.example.service.FirewallVpnService
import com.example.service.NotificationHelper
import com.example.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MidnightResetReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val repository = NetGuardRepository(appContext)
                val tracker = DataUsageTracker(appContext)
                val todayKey = FormatUtils.todayDateKey()

                repository.preferences.resetForNewDay(
                    newDateKey = todayKey,
                    currentRawTotal = tracker.getCurrentRawTrafficTotal(),
                    currentWaRawTotal = tracker.getCurrentWhatsappRawTraffic()
                )
                FirewallVpnService.stop(appContext)
                NotificationHelper.sendMidnightResetNotification(appContext)
                DataMonitorService.scheduleNextMidnightAlarm(appContext)

                val settings = repository.preferences.getSettings()
                if (settings.isMonitoringEnabled) {
                    DataMonitorService.start(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
