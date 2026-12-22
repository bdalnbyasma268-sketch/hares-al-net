package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "whitelisted_apps")
data class WhitelistedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isDefaultProtected: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)
