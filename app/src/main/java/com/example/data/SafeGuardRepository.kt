package com.example.data

import com.example.vpn.BlockEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SafeGuardRepository(
    private val dao: SafeGuardDao,
    private val settingsRepository: SettingsRepository,
    private val blockEngine: BlockEngine,
    private val appsProvider: InstalledAppsProvider,
) {
    val settings: StateFlow<ProtectionSettings> = settingsRepository.settings
    val allRules: Flow<List<BlockRuleEntity>> = dao.observeAllRules()
    val appPolicies: Flow<List<AppPolicyEntity>> = dao.observeAppPolicies()
    val recentLogs: Flow<List<BlockLogEntity>> = dao.observeRecentLogs()
    val last7DaysStats: Flow<List<DailyStatsEntity>> = dao.observeLast7DaysStats()

    fun observeTodayStats(): Flow<DailyStatsEntity?> = dao.observeTodayStats(todayKey())

    suspend fun syncBlockEngine() {
        val enabledRules = dao.getEnabledRulesSnapshot()
        blockEngine.updateRules(settingsRepository.settings.value, enabledRules)
    }

    suspend fun addRule(domain: String, ruleType: RuleType, category: BlockCategory, note: String = "") {
        val normalized = BlockEngine.normalizeDomain(domain)
        if (!BlockEngine.isValidDomain(normalized)) return
        dao.upsertRule(
            BlockRuleEntity(
                domain = normalized,
                ruleType = ruleType.name,
                category = category.name,
                enabled = true,
                note = note.trim(),
            )
        )
        syncBlockEngine()
    }

    suspend fun setRuleEnabled(id: Long, enabled: Boolean) {
        dao.setRuleEnabled(id, enabled)
        syncBlockEngine()
    }

    suspend fun deleteRule(id: Long) {
        dao.deleteRuleById(id)
        syncBlockEngine()
    }

    suspend fun restoreRule(rule: BlockRuleEntity) {
        dao.upsertRule(rule.copy(id = 0))
        syncBlockEngine()
    }

    suspend fun setAppPolicy(packageName: String, appName: String, isProtected: Boolean) {
        dao.upsertAppPolicy(
            AppPolicyEntity(
                packageName = packageName,
                appName = appName,
                isProtected = isProtected,
            )
        )
    }

    suspend fun getBypassedPackagesSnapshot(): List<String> = dao.getBypassedPackagesSnapshot()

    fun loadInstalledApps(policies: List<AppPolicyEntity>): List<InstalledAppInfo> {
        val map = policies.associate { it.packageName to it.isProtected }
        return appsProvider.loadLaunchableApps(map)
    }

    fun getAppIcon(packageName: String) = appsProvider.getAppIcon(packageName)

    suspend fun updateSettings(transform: (ProtectionSettings) -> ProtectionSettings) {
        settingsRepository.updateSettings(transform)
        syncBlockEngine()
    }

    fun setPin(pin: String) = settingsRepository.setPin(pin)
    fun clearPin() = settingsRepository.clearPin()
    fun verifyPin(pin: String): Boolean = settingsRepository.verifyPin(pin)

    suspend fun recordDnsEvent(domain: String, decision: BlockDecision, latencyMs: Int) {
        val dateKey = todayKey()
        dao.ensureDailyStatRow(DailyStatsEntity(dateKey = dateKey))
        when (decision.action) {
            LogAction.BLOCKED -> dao.incrementBlocked(dateKey)
            LogAction.SAFESEARCH -> dao.incrementSafeSearch(dateKey)
            LogAction.ALLOWED -> dao.incrementAllowed(dateKey)
        }
        dao.insertLog(
            BlockLogEntity(
                domain = domain,
                action = decision.action.name,
                category = decision.category.shortLabel,
                reason = decision.reason,
                latencyMs = latencyMs,
            )
        )
        // Periodically trim to keep local DB tiny & fast
        if (System.currentTimeMillis() % 17L == 0L) {
            dao.trimOldLogs()
        }
    }

    suspend fun clearLogs() {
        dao.clearLogs()
    }

    suspend fun runDiagnosticCheck(rawInput: String): BlockDecision {
        syncBlockEngine()
        val domain = BlockEngine.normalizeDomain(rawInput)
        val decision = blockEngine.evaluate(domain)
        recordDnsEvent(domain.ifEmpty { rawInput }, decision, latencyMs = 1)
        return decision
    }

    companion object {
        fun todayKey(offsetDays: Int = 0): String {
            val cal = java.util.Calendar.getInstance()
            cal.add(java.util.Calendar.DAY_OF_YEAR, offsetDays)
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(cal.timeInMillis))
        }
    }
}
