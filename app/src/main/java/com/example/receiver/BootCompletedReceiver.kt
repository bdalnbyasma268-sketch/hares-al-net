package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.NetGuardRepository
import com.example.service.DataMonitorService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val repository = NetGuardRepository(appContext)
                val settings = repository.preferences.getSettings()
                DataMonitorService.scheduleNextMidnightAlarm(appContext)
                if (settings.isMonitoringEnabled || settings.isManualBlockEnabled) {
                    DataMonitorService.start(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
