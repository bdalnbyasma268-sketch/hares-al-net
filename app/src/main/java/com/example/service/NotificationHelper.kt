package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.util.FormatUtils

object NotificationHelper {

    const val CHANNEL_MONITOR_ID = "net_guard_monitor_channel"
    const val CHANNEL_ALERTS_ID = "net_guard_alerts_channel"

    const val MONITOR_NOTIFICATION_ID = 1001
    const val VPN_NOTIFICATION_ID = 1002
    const val WARNING_NOTIFICATION_ID = 1003
    const val BLOCKED_NOTIFICATION_ID = 1004
    const val RESET_NOTIFICATION_ID = 1005
    const val WA_BLOCKED_NOTIFICATION_ID = 1006

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR_ID,
            context.getString(R.string.notif_channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_monitor_desc)
            setShowBadge(false)
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            context.getString(R.string.notif_channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_alert_desc)
        }

        manager.createNotificationChannel(monitorChannel)
        manager.createNotificationChannel(alertsChannel)
    }

    fun buildMonitorNotification(
        context: Context,
        usedBytes: Long,
        limitBytes: Long,
        waUsedBytes: Long = 0L,
        waLimitBytes: Long = 0L,
        isWaLimitEnabled: Boolean = false,
        firewallMode: FirewallMode = FirewallMode.NONE
    ): Notification {
        ensureChannels(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (firewallMode) {
            FirewallMode.BLOCK_ALL_INCLUDING_WA -> context.getString(R.string.notif_monitor_title_all_blocked)
            FirewallMode.BLOCK_ONLY_WA -> context.getString(R.string.notif_monitor_title_wa_blocked)
            FirewallMode.BLOCK_ALL_EXCEPT_WA -> context.getString(R.string.notif_monitor_title_blocked)
            FirewallMode.NONE -> context.getString(R.string.notif_monitor_title_active)
        }

        val body = if (isWaLimitEnabled && waLimitBytes > 0L) {
            context.getString(
                R.string.notif_monitor_body_with_wa,
                FormatUtils.formatBytesShortArabic(usedBytes),
                FormatUtils.formatBytesShortArabic(limitBytes),
                FormatUtils.formatBytesShortArabic(waUsedBytes),
                FormatUtils.formatBytesShortArabic(waLimitBytes)
            )
        } else {
            context.getString(
                R.string.notif_monitor_body,
                FormatUtils.formatBytesShortArabic(usedBytes),
                FormatUtils.formatBytesShortArabic(limitBytes)
            )
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_MONITOR_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (firewallMode != FirewallMode.NONE) {
            val unblockIntent = PendingIntent.getService(
                context,
                10,
                Intent(context, DataMonitorService::class.java).apply {
                    action = DataMonitorService.ACTION_PAUSE_BLOCKING_TODAY
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                context.getString(R.string.notif_action_unblock),
                unblockIntent
            )
        }

        return builder.build()
    }

    fun buildVpnNotification(
        context: Context,
        mode: FirewallMode = FirewallMode.BLOCK_ALL_EXCEPT_WA
    ): Notification {
        ensureChannels(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (titleRes, bodyRes) = when (mode) {
            FirewallMode.BLOCK_ONLY_WA -> R.string.notif_monitor_title_wa_blocked to R.string.notif_wa_blocked_body
            FirewallMode.BLOCK_ALL_INCLUDING_WA -> R.string.notif_monitor_title_all_blocked to R.string.notif_all_blocked_body
            else -> R.string.notif_monitor_title_blocked to R.string.notif_blocked_body
        }

        return NotificationCompat.Builder(context, CHANNEL_MONITOR_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(context.getString(titleRes))
            .setContentText(context.getString(bodyRes))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun sendWarningNotification(context: Context, remainingBytes: Long) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(context.getString(R.string.notif_warning_title))
            .setContentText(
                context.getString(
                    R.string.notif_warning_body,
                    FormatUtils.formatBytesShortArabic(remainingBytes)
                )
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(WARNING_NOTIFICATION_ID, notification)
    }

    fun sendBlockedNotification(context: Context, allBlocked: Boolean = false) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val titleRes = if (allBlocked) R.string.notif_all_blocked_title else R.string.notif_blocked_title
        val bodyRes = if (allBlocked) R.string.notif_all_blocked_body else R.string.notif_blocked_body
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(context.getString(titleRes))
            .setContentText(context.getString(bodyRes))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(BLOCKED_NOTIFICATION_ID, notification)
    }

    fun sendWhatsappBlockedNotification(context: Context, phoneAlsoBlocked: Boolean) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val titleRes = if (phoneAlsoBlocked) R.string.notif_all_blocked_title else R.string.notif_wa_blocked_title
        val bodyRes = if (phoneAlsoBlocked) R.string.notif_all_blocked_body else R.string.notif_wa_blocked_body
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(context.getString(titleRes))
            .setContentText(context.getString(bodyRes))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(context).notify(WA_BLOCKED_NOTIFICATION_ID, notification)
    }

    fun sendMidnightResetNotification(context: Context) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle(context.getString(R.string.notif_reset_title))
            .setContentText(context.getString(R.string.notif_reset_body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(RESET_NOTIFICATION_ID, notification)
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
