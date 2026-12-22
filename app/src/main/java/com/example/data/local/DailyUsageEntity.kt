package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_usage_history")
data class DailyUsageEntity(
    @PrimaryKey val dateKey: String,
    val mobileBytes: Long,
    val wifiBytes: Long,
    val totalBytes: Long,
    val limitBytes: Long,
    val blockedTriggered: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)
