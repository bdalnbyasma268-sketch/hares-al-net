package com.example.data.local

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.Flow

class NetGuardRepository(private val context: Context) {

    private val dao = AppDatabase.getInstance(context).netGuardDao()
    val preferences = PreferencesRepository(context)

    val whitelistedAppsFlow: Flow<List<WhitelistedAppEntity>> = dao.observeWhitelistedApps()
    val recentHistoryFlow: Flow<List<DailyUsageEntity>> = dao.observeRecentDailyUsage(limit = 7)

    suspend fun ensureDefaultWhatsAppWhitelisted() {
        dao.upsertWhitelistedApp(
            WhitelistedAppEntity(
                packageName = WHATSAPP_PACKAGE,
                appName = "واتساب (WhatsApp)",
                isDefaultProtected = true
            )
        )
        if (isPackageInstalled(WHATSAPP_BUSINESS_PACKAGE)) {
            dao.upsertWhitelistedApp(
                WhitelistedAppEntity(
                    packageName = WHATSAPP_BUSINESS_PACKAGE,
                    appName = "واتساب للأعمال (WhatsApp Business)",
                    isDefaultProtected = false
                )
            )
        }
    }

    suspend fun getWhitelistedPackages(): Set<String> {
        ensureDefaultWhatsAppWhitelisted()
        return dao.getWhitelistedPackages().toSet() + setOf(WHATSAPP_PACKAGE, context.packageName)
    }

    suspend fun setAppWhitelisted(packageName: String, appName: String, allowed: Boolean) {
        if (packageName == WHATSAPP_PACKAGE) return
        if (allowed) {
            dao.upsertWhitelistedApp(
                WhitelistedAppEntity(
                    packageName = packageName,
                    appName = appName,
                    isDefaultProtected = false
                )
            )
        } else {
            dao.removeWhitelistedApp(packageName)
        }
    }

    suspend fun recordDailyUsage(
        dateKey: String,
        mobileBytes: Long,
        wifiBytes: Long,
        totalBytes: Long,
        limitBytes: Long,
        blockedTriggered: Boolean
    ) {
        val existing = dao.getDailyUsage(dateKey)
        dao.upsertDailyUsage(
            DailyUsageEntity(
                dateKey = dateKey,
                mobileBytes = mobileBytes,
                wifiBytes = wifiBytes,
                totalBytes = totalBytes,
                limitBytes = limitBytes,
                blockedTriggered = blockedTriggered || (existing?.blockedTriggered == true),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    companion object {
        const val WHATSAPP_PACKAGE = "com.whatsapp"
        const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
    }
}
