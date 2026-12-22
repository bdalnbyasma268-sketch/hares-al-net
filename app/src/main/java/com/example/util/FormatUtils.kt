package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {

    private const val KB = 1024.0
    private const val MB = 1024.0 * 1024.0
    private const val GB = 1024.0 * 1024.0 * 1024.0

    fun formatBytesArabic(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe >= GB -> String.format(Locale.US, "%.2f جيجابايت", safe / GB)
            safe >= MB -> String.format(Locale.US, "%.1f ميجابايت", safe / MB)
            safe >= KB -> String.format(Locale.US, "%.0f كيلوبايت", safe / KB)
            else -> "0 ميجابايت"
        }
    }

    fun formatBytesShortArabic(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe >= GB -> {
                val value = safe / GB
                if (value % 1.0 == 0.0) String.format(Locale.US, "%.0f جيجا", value)
                else String.format(Locale.US, "%.2f جيجا", value)
            }
            safe >= MB -> String.format(Locale.US, "%.0f ميجا", safe / MB)
            safe >= KB -> String.format(Locale.US, "%.0f ك.ب", safe / KB)
            else -> "0 ميجا"
        }
    }

    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(nowMillis))
    }

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun nextMidnightMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun formatCountdownToMidnight(nowMillis: Long = System.currentTimeMillis()): String {
        val remainingMillis = (nextMidnightMillis(nowMillis) - nowMillis).coerceAtLeast(0L)
        val totalMinutes = remainingMillis / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${hours} س و ${minutes} د"
            hours > 0 -> "${hours} ساعة"
            else -> "${minutes.coerceAtLeast(1)} دقيقة"
        }
    }

    fun formatArabicDayLabel(dateKey: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(dateKey) ?: return dateKey
            val cal = Calendar.getInstance().apply { time = date }
            when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SATURDAY -> "السبت"
                Calendar.SUNDAY -> "الأحد"
                Calendar.MONDAY -> "الاثنين"
                Calendar.TUESDAY -> "الثلاثاء"
                Calendar.WEDNESDAY -> "الأربعاء"
                Calendar.THURSDAY -> "الخميس"
                Calendar.FRIDAY -> "الجمعة"
                else -> dateKey
            }
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatShortDateLabel(dateKey: String): String {
        val parts = dateKey.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}" else dateKey
    }
}
