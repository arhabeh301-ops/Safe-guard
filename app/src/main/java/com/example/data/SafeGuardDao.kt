package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SafeGuardDao {

    // Rules
    @Query("SELECT * FROM block_rules ORDER BY createdAt DESC")
    fun observeAllRules(): Flow<List<BlockRuleEntity>>

    @Query("SELECT * FROM block_rules WHERE enabled = 1")
    suspend fun getEnabledRulesSnapshot(): List<BlockRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: BlockRuleEntity): Long

    @Query("UPDATE block_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setRuleEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM block_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    // App Policies
    @Query("SELECT * FROM app_policies")
    fun observeAppPolicies(): Flow<List<AppPolicyEntity>>

    @Query("SELECT packageName FROM app_policies WHERE isProtected = 0")
    suspend fun getBypassedPackagesSnapshot(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppPolicy(policy: AppPolicyEntity)

    // Logs
    @Query("SELECT * FROM block_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<BlockLogEntity>>

    @Insert
    suspend fun insertLog(log: BlockLogEntity)

    @Query("DELETE FROM block_logs")
    suspend fun clearLogs()

    @Query("DELETE FROM block_logs WHERE id NOT IN (SELECT id FROM block_logs ORDER BY timestamp DESC LIMIT 500)")
    suspend fun trimOldLogs()

    // Daily stats
    @Query("SELECT * FROM daily_stats WHERE dateKey = :dateKey LIMIT 1")
    fun observeTodayStats(dateKey: String): Flow<DailyStatsEntity?>

    @Query("SELECT * FROM daily_stats ORDER BY dateKey DESC LIMIT 7")
    fun observeLast7DaysStats(): Flow<List<DailyStatsEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ensureDailyStatRow(row: DailyStatsEntity)

    @Query("UPDATE daily_stats SET blockedCount = blockedCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementBlocked(dateKey: String)

    @Query("UPDATE daily_stats SET safeSearchCount = safeSearchCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementSafeSearch(dateKey: String)

    @Query("UPDATE daily_stats SET allowedCount = allowedCount + 1 WHERE dateKey = :dateKey")
    suspend fun incrementAllowed(dateKey: String)
}
