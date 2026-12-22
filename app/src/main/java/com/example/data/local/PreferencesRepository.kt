package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.netGuardDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "net_guard_preferences"
)

data class NetGuardSettings(
    val dailyLimitBytes: Long = DEFAULT_DAILY_LIMIT_BYTES,
    val isWhatsappLimitEnabled: Boolean = true,
    val whatsappDailyLimitBytes: Long = DEFAULT_WHATSAPP_LIMIT_BYTES,
    val isMonitoringEnabled: Boolean = false,
    val isManualBlockEnabled: Boolean = false,
    val isPausedForToday: Boolean = false,
    val isWhatsappPausedForToday: Boolean = false,
    val lastResetDateKey: String = FormatUtils.todayDateKey(),
    val warningSentDateKey: String = "",
    val blockedAlertSentDateKey: String = "",
    val whatsappBlockedAlertSentDateKey: String = "",
    val trafficDateKey: String = FormatUtils.todayDateKey(),
    val trafficLastRawTotal: Long = -1L,
    val trafficAccumulatedBytes: Long = 0L,
    val waTrafficDateKey: String = FormatUtils.todayDateKey(),
    val waTrafficLastRawTotal: Long = -1L,
    val waTrafficAccumulatedBytes: Long = 0L
) {
    companion object {
        const val MB = 1024L * 1024L
        const val GB = 1024L * 1024L * 1024L
        const val DEFAULT_DAILY_LIMIT_BYTES = GB // 1 GB default for phone
        const val DEFAULT_WHATSAPP_LIMIT_BYTES = 100L * MB // 100 MB default for WhatsApp
        const val MIN_DAILY_LIMIT_BYTES = 10L * MB
        const val MIN_WHATSAPP_LIMIT_BYTES = 5L * MB
        const val MAX_DAILY_LIMIT_BYTES = 100L * GB
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DAILY_LIMIT_BYTES = longPreferencesKey("daily_limit_bytes")
        val WHATSAPP_LIMIT_ENABLED = booleanPreferencesKey("whatsapp_limit_enabled")
        val WHATSAPP_DAILY_LIMIT_BYTES = longPreferencesKey("whatsapp_daily_limit_bytes")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val MANUAL_BLOCK_ENABLED = booleanPreferencesKey("manual_block_enabled")
        val PAUSED_FOR_TODAY = booleanPreferencesKey("paused_for_today")
        val WHATSAPP_PAUSED_FOR_TODAY = booleanPreferencesKey("whatsapp_paused_for_today")
        val LAST_RESET_DATE = stringPreferencesKey("last_reset_date")
        val WARNING_SENT_DATE = stringPreferencesKey("warning_sent_date")
        val BLOCKED_ALERT_SENT_DATE = stringPreferencesKey("blocked_alert_sent_date")
        val WA_BLOCKED_ALERT_SENT_DATE = stringPreferencesKey("wa_blocked_alert_sent_date")
        val TRAFFIC_DATE_KEY = stringPreferencesKey("traffic_date_key")
        val TRAFFIC_LAST_RAW_TOTAL = longPreferencesKey("traffic_last_raw_total")
        val TRAFFIC_ACCUMULATED_BYTES = longPreferencesKey("traffic_accumulated_bytes")
        val WA_TRAFFIC_DATE_KEY = stringPreferencesKey("wa_traffic_date_key")
        val WA_TRAFFIC_LAST_RAW_TOTAL = longPreferencesKey("wa_traffic_last_raw_total")
        val WA_TRAFFIC_ACCUMULATED_BYTES = longPreferencesKey("wa_traffic_accumulated_bytes")
    }

    val settingsFlow: Flow<NetGuardSettings> = context.netGuardDataStore.data.map { prefs ->
        val today = FormatUtils.todayDateKey()
        NetGuardSettings(
            dailyLimitBytes = prefs[Keys.DAILY_LIMIT_BYTES] ?: NetGuardSettings.DEFAULT_DAILY_LIMIT_BYTES,
            isWhatsappLimitEnabled = prefs[Keys.WHATSAPP_LIMIT_ENABLED] ?: true,
            whatsappDailyLimitBytes = prefs[Keys.WHATSAPP_DAILY_LIMIT_BYTES] ?: NetGuardSettings.DEFAULT_WHATSAPP_LIMIT_BYTES,
            isMonitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: false,
            isManualBlockEnabled = prefs[Keys.MANUAL_BLOCK_ENABLED] ?: false,
            isPausedForToday = prefs[Keys.PAUSED_FOR_TODAY] ?: false,
            isWhatsappPausedForToday = prefs[Keys.WHATSAPP_PAUSED_FOR_TODAY] ?: false,
            lastResetDateKey = prefs[Keys.LAST_RESET_DATE] ?: today,
            warningSentDateKey = prefs[Keys.WARNING_SENT_DATE] ?: "",
            blockedAlertSentDateKey = prefs[Keys.BLOCKED_ALERT_SENT_DATE] ?: "",
            whatsappBlockedAlertSentDateKey = prefs[Keys.WA_BLOCKED_ALERT_SENT_DATE] ?: "",
            trafficDateKey = prefs[Keys.TRAFFIC_DATE_KEY] ?: today,
            trafficLastRawTotal = prefs[Keys.TRAFFIC_LAST_RAW_TOTAL] ?: -1L,
            trafficAccumulatedBytes = prefs[Keys.TRAFFIC_ACCUMULATED_BYTES] ?: 0L,
            waTrafficDateKey = prefs[Keys.WA_TRAFFIC_DATE_KEY] ?: today,
            waTrafficLastRawTotal = prefs[Keys.WA_TRAFFIC_LAST_RAW_TOTAL] ?: -1L,
            waTrafficAccumulatedBytes = prefs[Keys.WA_TRAFFIC_ACCUMULATED_BYTES] ?: 0L
        )
    }

    suspend fun getSettings(): NetGuardSettings = settingsFlow.first()

    suspend fun setDailyLimitBytes(limitBytes: Long) {
        val clamped = limitBytes.coerceIn(
            NetGuardSettings.MIN_DAILY_LIMIT_BYTES,
            NetGuardSettings.MAX_DAILY_LIMIT_BYTES
        )
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.DAILY_LIMIT_BYTES] = clamped
        }
    }

    suspend fun setWhatsappLimitEnabled(enabled: Boolean) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.WHATSAPP_LIMIT_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.WHATSAPP_PAUSED_FOR_TODAY] = false
            }
        }
    }

    suspend fun setWhatsappDailyLimitBytes(limitBytes: Long) {
        val clamped = limitBytes.coerceIn(
            NetGuardSettings.MIN_WHATSAPP_LIMIT_BYTES,
            NetGuardSettings.MAX_DAILY_LIMIT_BYTES
        )
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.WHATSAPP_DAILY_LIMIT_BYTES] = clamped
        }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.MONITORING_ENABLED] = enabled
            if (!enabled) {
                prefs[Keys.MANUAL_BLOCK_ENABLED] = false
            }
        }
    }

    suspend fun setManualBlockEnabled(enabled: Boolean) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.MANUAL_BLOCK_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.PAUSED_FOR_TODAY] = false
            }
        }
    }

    suspend fun setPausedForToday(paused: Boolean) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.PAUSED_FOR_TODAY] = paused
            if (paused) {
                prefs[Keys.MANUAL_BLOCK_ENABLED] = false
            }
        }
    }

    suspend fun setWhatsappPausedForToday(paused: Boolean) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.WHATSAPP_PAUSED_FOR_TODAY] = paused
        }
    }

    suspend fun setAllPausedForToday(paused: Boolean) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.PAUSED_FOR_TODAY] = paused
            prefs[Keys.WHATSAPP_PAUSED_FOR_TODAY] = paused
            if (paused) {
                prefs[Keys.MANUAL_BLOCK_ENABLED] = false
            }
        }
    }

    suspend fun markWarningSent(dateKey: String) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.WARNING_SENT_DATE] = dateKey
        }
    }

    suspend fun markBlockedAlertSent(dateKey: String) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.BLOCKED_ALERT_SENT_DATE] = dateKey
        }
    }

    suspend fun markWhatsappBlockedAlertSent(dateKey: String) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.WA_BLOCKED_ALERT_SENT_DATE] = dateKey
        }
    }

    suspend fun resetForNewDay(
        newDateKey: String,
        currentRawTotal: Long,
        currentWaRawTotal: Long = -1L
    ) {
        context.netGuardDataStore.edit { prefs ->
            prefs[Keys.LAST_RESET_DATE] = newDateKey
            prefs[Keys.PAUSED_FOR_TODAY] = false
            prefs[Keys.WHATSAPP_PAUSED_FOR_TODAY] = false
            prefs[Keys.MANUAL_BLOCK_ENABLED] = false
            prefs[Keys.WARNING_SENT_DATE] = ""
            prefs[Keys.BLOCKED_ALERT_SENT_DATE] = ""
            prefs[Keys.WA_BLOCKED_ALERT_SENT_DATE] = ""
            prefs[Keys.TRAFFIC_DATE_KEY] = newDateKey
            prefs[Keys.TRAFFIC_LAST_RAW_TOTAL] = currentRawTotal
            prefs[Keys.TRAFFIC_ACCUMULATED_BYTES] = 0L
            prefs[Keys.WA_TRAFFIC_DATE_KEY] = newDateKey
            prefs[Keys.WA_TRAFFIC_LAST_RAW_TOTAL] = currentWaRawTotal
            prefs[Keys.WA_TRAFFIC_ACCUMULATED_BYTES] = 0L
        }
    }

    suspend fun updateTrafficFallback(dateKey: String, currentRawTotal: Long): Long {
        if (currentRawTotal < 0L) return getSettings().trafficAccumulatedBytes
        var result = 0L
        context.netGuardDataStore.edit { prefs ->
            val savedDate = prefs[Keys.TRAFFIC_DATE_KEY]
            if (savedDate != dateKey) {
                prefs[Keys.TRAFFIC_DATE_KEY] = dateKey
                prefs[Keys.TRAFFIC_LAST_RAW_TOTAL] = currentRawTotal
                prefs[Keys.TRAFFIC_ACCUMULATED_BYTES] = 0L
                result = 0L
            } else {
                val lastRaw = prefs[Keys.TRAFFIC_LAST_RAW_TOTAL] ?: currentRawTotal
                val prevAccumulated = prefs[Keys.TRAFFIC_ACCUMULATED_BYTES] ?: 0L
                val delta = if (currentRawTotal >= lastRaw) {
                    currentRawTotal - lastRaw
                } else {
                    currentRawTotal
                }
                val updated = prevAccumulated + delta
                prefs[Keys.TRAFFIC_LAST_RAW_TOTAL] = currentRawTotal
                prefs[Keys.TRAFFIC_ACCUMULATED_BYTES] = updated
                result = updated
            }
        }
        return result
    }

    suspend fun updateWhatsappTrafficFallback(dateKey: String, currentWaRawTotal: Long): Long {
        if (currentWaRawTotal < 0L) return getSettings().waTrafficAccumulatedBytes
        var result = 0L
        context.netGuardDataStore.edit { prefs ->
            val savedDate = prefs[Keys.WA_TRAFFIC_DATE_KEY]
            if (savedDate != dateKey) {
                prefs[Keys.WA_TRAFFIC_DATE_KEY] = dateKey
                prefs[Keys.WA_TRAFFIC_LAST_RAW_TOTAL] = currentWaRawTotal
                prefs[Keys.WA_TRAFFIC_ACCUMULATED_BYTES] = 0L
                result = 0L
            } else {
                val lastRaw = prefs[Keys.WA_TRAFFIC_LAST_RAW_TOTAL] ?: currentWaRawTotal
                val prevAccumulated = prefs[Keys.WA_TRAFFIC_ACCUMULATED_BYTES] ?: 0L
                val delta = if (currentWaRawTotal >= lastRaw) {
                    currentWaRawTotal - lastRaw
                } else {
                    currentWaRawTotal
                }
                val updated = prevAccumulated + delta
                prefs[Keys.WA_TRAFFIC_LAST_RAW_TOTAL] = currentWaRawTotal
                prefs[Keys.WA_TRAFFIC_ACCUMULATED_BYTES] = updated
                result = updated
            }
        }
        return result
    }
}
