package com.example.data.network

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.TrafficStats
import android.os.Build
import android.os.Process
import com.example.data.local.NetGuardRepository
import com.example.data.local.PreferencesRepository
import com.example.util.FormatUtils

data class DailyUsageSnapshot(
    val mobileBytes: Long = 0L,
    val wifiBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val whatsappMobileBytes: Long = 0L,
    val whatsappWifiBytes: Long = 0L,
    val whatsappTotalBytes: Long = 0L,
    val isAccurateSystemStats: Boolean = false
)

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val mobileBytes: Long,
    val wifiBytes: Long,
    val totalBytes: Long
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isInstalled: Boolean,
    val isDefaultWhatsApp: Boolean
)

class DataUsageTracker(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getCurrentRawTrafficTotal(): Long {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
            return -1L
        }
        return (rx + tx).coerceAtLeast(0L)
    }

    fun getWhatsappUids(): List<Int> {
        val pm = context.packageManager
        val packages = listOf(
            NetGuardRepository.WHATSAPP_PACKAGE,
            NetGuardRepository.WHATSAPP_BUSINESS_PACKAGE
        )
        return packages.mapNotNull { pkg ->
            try {
                pm.getApplicationInfo(pkg, 0).uid
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }.distinct()
    }

    fun getCurrentWhatsappRawTraffic(): Long {
        val uids = getWhatsappUids()
        if (uids.isEmpty()) return -1L
        var total = 0L
        var anySupported = false
        for (uid in uids) {
            val rx = TrafficStats.getUidRxBytes(uid)
            val tx = TrafficStats.getUidTxBytes(uid)
            if (rx != TrafficStats.UNSUPPORTED.toLong() && tx != TrafficStats.UNSUPPORTED.toLong()) {
                total += (rx + tx).coerceAtLeast(0L)
                anySupported = true
            }
        }
        return if (anySupported) total else -1L
    }

    suspend fun readTodayUsage(preferencesRepository: PreferencesRepository): DailyUsageSnapshot {
        val now = System.currentTimeMillis()
        val todayKey = FormatUtils.todayDateKey(now)
        val rawTotal = getCurrentRawTrafficTotal()
        val fallbackTotal = preferencesRepository.updateTrafficFallback(todayKey, rawTotal)

        val rawWaTotal = getCurrentWhatsappRawTraffic()
        val waFallbackTotal = preferencesRepository.updateWhatsappTrafficFallback(todayKey, rawWaTotal)

        if (!hasUsageStatsPermission()) {
            val mobileRx = TrafficStats.getMobileRxBytes().coerceAtLeast(0L)
            val mobileTx = TrafficStats.getMobileTxBytes().coerceAtLeast(0L)
            val mobileEstimate = (mobileRx + mobileTx).coerceAtMost(fallbackTotal)
            val wifiEstimate = (fallbackTotal - mobileEstimate).coerceAtLeast(0L)
            return DailyUsageSnapshot(
                mobileBytes = mobileEstimate,
                wifiBytes = wifiEstimate,
                totalBytes = fallbackTotal,
                whatsappMobileBytes = 0L,
                whatsappWifiBytes = waFallbackTotal,
                whatsappTotalBytes = waFallbackTotal,
                isAccurateSystemStats = false
            )
        }

        val networkStatsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
        if (networkStatsManager == null) {
            return DailyUsageSnapshot(
                mobileBytes = 0L,
                wifiBytes = fallbackTotal,
                totalBytes = fallbackTotal,
                whatsappMobileBytes = 0L,
                whatsappWifiBytes = waFallbackTotal,
                whatsappTotalBytes = waFallbackTotal,
                isAccurateSystemStats = false
            )
        }

        val startTime = FormatUtils.startOfTodayMillis(now)
        var mobileBytes = 0L
        var wifiBytes = 0L
        var querySucceeded = false

        try {
            @Suppress("DEPRECATION")
            val mobileBucket = networkStatsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_MOBILE,
                null,
                startTime,
                now
            )
            mobileBytes = (mobileBucket.rxBytes + mobileBucket.txBytes).coerceAtLeast(0L)
            querySucceeded = true
        } catch (_: Exception) {
            // Ignore restricted SIM query
        }

        try {
            @Suppress("DEPRECATION")
            val wifiBucket = networkStatsManager.querySummaryForDevice(
                ConnectivityManager.TYPE_WIFI,
                null,
                startTime,
                now
            )
            wifiBytes = (wifiBucket.rxBytes + wifiBucket.txBytes).coerceAtLeast(0L)
            querySucceeded = true
        } catch (_: Exception) {
            // Ignore and fall back below if needed
        }

        // Measure WhatsApp independent daily usage (mobile + Wi-Fi combined)
        val (waMobile, waWifi) = readWhatsappSystemUsage(networkStatsManager, startTime, now)
        val waSystemTotal = waMobile + waWifi
        val finalWaTotal = maxOf(waSystemTotal, waFallbackTotal)
        val finalWaWifi = if (finalWaTotal > waSystemTotal) {
            waWifi + (finalWaTotal - waSystemTotal)
        } else {
            waWifi
        }

        val systemTotal = mobileBytes + wifiBytes
        return if (querySucceeded && systemTotal >= fallbackTotal) {
            DailyUsageSnapshot(
                mobileBytes = mobileBytes,
                wifiBytes = wifiBytes,
                totalBytes = systemTotal,
                whatsappMobileBytes = waMobile,
                whatsappWifiBytes = finalWaWifi,
                whatsappTotalBytes = finalWaTotal,
                isAccurateSystemStats = true
            )
        } else if (querySucceeded) {
            val extraDelta = (fallbackTotal - systemTotal).coerceAtLeast(0L)
            DailyUsageSnapshot(
                mobileBytes = mobileBytes,
                wifiBytes = wifiBytes + extraDelta,
                totalBytes = fallbackTotal,
                whatsappMobileBytes = waMobile,
                whatsappWifiBytes = finalWaWifi,
                whatsappTotalBytes = finalWaTotal,
                isAccurateSystemStats = true
            )
        } else {
            DailyUsageSnapshot(
                mobileBytes = 0L,
                wifiBytes = fallbackTotal,
                totalBytes = fallbackTotal,
                whatsappMobileBytes = waMobile,
                whatsappWifiBytes = finalWaWifi,
                whatsappTotalBytes = finalWaTotal,
                isAccurateSystemStats = false
            )
        }
    }

    private fun readWhatsappSystemUsage(
        manager: NetworkStatsManager,
        startTime: Long,
        endTime: Long
    ): Pair<Long, Long> {
        val waUids = getWhatsappUids()
        if (waUids.isEmpty()) return 0L to 0L

        var waMobile = 0L
        var waWifi = 0L

        for (uid in waUids) {
            @Suppress("DEPRECATION")
            waMobile += querySingleUidBytes(manager, ConnectivityManager.TYPE_MOBILE, uid, startTime, endTime)
            @Suppress("DEPRECATION")
            waWifi += querySingleUidBytes(manager, ConnectivityManager.TYPE_WIFI, uid, startTime, endTime)
        }
        return waMobile to waWifi
    }

    private fun querySingleUidBytes(
        manager: NetworkStatsManager,
        networkType: Int,
        uid: Int,
        startTime: Long,
        endTime: Long
    ): Long {
        var stats: NetworkStats? = null
        var sum = 0L
        try {
            stats = manager.queryDetailsForUid(networkType, null, startTime, endTime, uid)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                sum += (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
            }
        } catch (_: Exception) {
            // Gracefully ignore restricted query
        } finally {
            stats?.close()
        }
        return sum
    }

    fun readTopAppUsageToday(limit: Int = 12): List<AppUsageItem> {
        if (!hasUsageStatsPermission()) return emptyList()
        val networkStatsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return emptyList()

        val now = System.currentTimeMillis()
        val startTime = FormatUtils.startOfTodayMillis(now)
        val mobileByUid = mutableMapOf<Int, Long>()
        val wifiByUid = mutableMapOf<Int, Long>()

        @Suppress("DEPRECATION")
        collectPerUidStats(
            networkStatsManager,
            ConnectivityManager.TYPE_MOBILE,
            startTime,
            now,
            mobileByUid
        )
        @Suppress("DEPRECATION")
        collectPerUidStats(
            networkStatsManager,
            ConnectivityManager.TYPE_WIFI,
            startTime,
            now,
            wifiByUid
        )

        val allUids = mobileByUid.keys + wifiByUid.keys
        val pm = context.packageManager
        val items = mutableListOf<AppUsageItem>()

        for (uid in allUids) {
            val mBytes = mobileByUid[uid] ?: 0L
            val wBytes = wifiByUid[uid] ?: 0L
            val total = mBytes + wBytes
            if (total <= 1024L) continue

            val packages = pm.getPackagesForUid(uid)
            val pkg = packages?.firstOrNull() ?: continue
            if (pkg == context.packageName) continue

            val appName = try {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            } catch (_: Exception) {
                pkg
            }

            items.add(
                AppUsageItem(
                    packageName = pkg,
                    appName = appName,
                    mobileBytes = mBytes,
                    wifiBytes = wBytes,
                    totalBytes = total
                )
            )
        }

        return items.sortedByDescending { it.totalBytes }.take(limit)
    }

    private fun collectPerUidStats(
        manager: NetworkStatsManager,
        networkType: Int,
        startTime: Long,
        endTime: Long,
        target: MutableMap<Int, Long>
    ) {
        var stats: NetworkStats? = null
        try {
            stats = manager.querySummary(networkType, null, startTime, endTime)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val uid = bucket.uid
                if (uid < 10_000) continue
                val bytes = (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
                target[uid] = (target[uid] ?: 0L) + bytes
            }
        } catch (_: Exception) {
            // Gracefully ignore restricted query
        } finally {
            stats?.close()
        }
    }

    fun loadInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launcherIntent, 0)
        }

        val appsMap = linkedMapOf<String, InstalledAppInfo>()

        val whatsappInstalled = isInstalled(pm, NetGuardRepository.WHATSAPP_PACKAGE)
        appsMap[NetGuardRepository.WHATSAPP_PACKAGE] = InstalledAppInfo(
            packageName = NetGuardRepository.WHATSAPP_PACKAGE,
            appName = "واتساب (WhatsApp)",
            isInstalled = whatsappInstalled,
            isDefaultWhatsApp = true
        )

        if (isInstalled(pm, NetGuardRepository.WHATSAPP_BUSINESS_PACKAGE)) {
            appsMap[NetGuardRepository.WHATSAPP_BUSINESS_PACKAGE] = InstalledAppInfo(
                packageName = NetGuardRepository.WHATSAPP_BUSINESS_PACKAGE,
                appName = "واتساب للأعمال (WhatsApp Business)",
                isInstalled = true,
                isDefaultWhatsApp = false
            )
        }

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || appsMap.containsKey(pkg)) continue
            val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
            appsMap[pkg] = InstalledAppInfo(
                packageName = pkg,
                appName = label,
                isInstalled = true,
                isDefaultWhatsApp = false
            )
        }

        val whatsappEntry = appsMap.remove(NetGuardRepository.WHATSAPP_PACKAGE)
        val sortedOthers = appsMap.values.sortedBy { it.appName.lowercase() }
        return buildList {
            if (whatsappEntry != null) add(whatsappEntry)
            addAll(sortedOthers)
        }
    }

    private fun isInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            pm.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
