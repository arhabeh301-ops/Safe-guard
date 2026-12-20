package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "block_rules",
    indices = [Index(value = ["domain", "ruleType"], unique = true)]
)
data class BlockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val ruleType: String, // "BLOCK" or "ALLOW"
    val category: String, // BlockCategory.name
    val enabled: Boolean = true,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "app_policies")
data class AppPolicyEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isProtected: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "block_logs",
    indices = [Index(value = ["timestamp"]), Index(value = ["action"])]
)
data class BlockLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val action: String, // LogAction.name
    val category: String,
    val reason: String,
    val latencyMs: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey val dateKey: String, // yyyy-MM-dd
    val blockedCount: Int = 0,
    val safeSearchCount: Int = 0,
    val allowedCount: Int = 0,
)
