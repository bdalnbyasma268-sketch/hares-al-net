package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NetGuardDao {
    @Query("SELECT * FROM whitelisted_apps ORDER BY isDefaultProtected DESC, appName ASC")
    fun observeWhitelistedApps(): Flow<List<WhitelistedAppEntity>>

    @Query("SELECT packageName FROM whitelisted_apps")
    suspend fun getWhitelistedPackages(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWhitelistedApp(app: WhitelistedAppEntity)

    @Query("DELETE FROM whitelisted_apps WHERE packageName = :packageName AND isDefaultProtected = 0")
    suspend fun removeWhitelistedApp(packageName: String)

    @Query("SELECT * FROM daily_usage_history ORDER BY dateKey DESC LIMIT :limit")
    fun observeRecentDailyUsage(limit: Int = 7): Flow<List<DailyUsageEntity>>

    @Query("SELECT * FROM daily_usage_history WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDailyUsage(dateKey: String): DailyUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyUsage(record: DailyUsageEntity)
}
