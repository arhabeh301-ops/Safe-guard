package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SafeGuardApp
import com.example.data.BlockCategory
import com.example.data.BlockDecision
import com.example.data.BlockLogEntity
import com.example.data.BlockRuleEntity
import com.example.data.DailyStatsEntity
import com.example.data.InstalledAppInfo
import com.example.data.ProtectionSettings
import com.example.data.RuleType
import com.example.data.SafeGuardRepository
import com.example.data.UpstreamDns
import com.example.data.VpnRuntimeState
import com.example.data.VpnStatus
import com.example.vpn.BlockEngine
import com.example.vpn.SafeGuardVpnService
import com.example.vpn.VpnStatusBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DayStatPoint(
    val label: String,
    val blockedCount: Int,
)

data class DiagnosticTestState(
    val isOpen: Boolean = false,
    val input: String = "",
    val lastResultDomain: String? = null,
    val lastDecision: BlockDecision? = null,
)

data class MainUiState(
    val vpnState: VpnRuntimeState = VpnRuntimeState(),
    val settings: ProtectionSettings = ProtectionSettings(),
    val rules: List<BlockRuleEntity> = emptyList(),
    val apps: List<InstalledAppInfo> = emptyList(),
    val logs: List<BlockLogEntity> = emptyList(),
    val todayStats: DailyStatsEntity = DailyStatsEntity(dateKey = SafeGuardRepository.todayKey()),
    val weeklyPoints: List<DayStatPoint> = emptyList(),
    val appsLoading: Boolean = true,
) {
    val protectedAppsCount: Int get() = apps.count { it.isProtected }
    val bypassedAppsCount: Int get() = apps.count { !it.isProtected }
    val blockedRulesCount: Int get() = rules.count { it.ruleType == RuleType.BLOCK.name && it.enabled }
    val allowedRulesCount: Int get() = rules.count { it.ruleType == RuleType.ALLOW.name && it.enabled }
}

sealed interface PinModalState {
    data object Hidden : PinModalState
    data object Setup : PinModalState
    data class Verify(val onVerified: () -> Unit) : PinModalState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SafeGuardApp
    private val repository = app.repository

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _appsLoading = MutableStateFlow(true)
    private val _diagnosticState = MutableStateFlow(DiagnosticTestState())
    val diagnosticState: StateFlow<DiagnosticTestState> = _diagnosticState.asStateFlow()

    private val _pinModalState = MutableStateFlow<PinModalState>(PinModalState.Hidden)
    val pinModalState: StateFlow<PinModalState> = _pinModalState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _deletedRuleUndo = MutableStateFlow<BlockRuleEntity?>(null)
    val deletedRuleUndo: StateFlow<BlockRuleEntity?> = _deletedRuleUndo.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        VpnStatusBus.state,
        repository.settings,
        repository.allRules,
        repository.recentLogs,
        combine(
            repository.observeTodayStats(),
            repository.last7DaysStats,
            _installedApps,
            _appsLoading,
        ) { today, week, apps, loading ->
            StatsAndApps(today, week, apps, loading)
        }
    ) { vpn, settings, rules, logs, extra ->
        val dayLabels = buildWeeklyPoints(extra.week)
        MainUiState(
            vpnState = vpn,
            settings = settings,
            rules = rules,
            apps = extra.apps,
            logs = logs,
            todayStats = extra.today ?: DailyStatsEntity(dateKey = SafeGuardRepository.todayKey()),
            weeklyPoints = dayLabels,
            appsLoading = extra.loading,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            repository.appPolicies.collect { policies ->
                _appsLoading.value = true
                val loaded = withContext(Dispatchers.IO) {
                    repository.loadInstalledApps(policies)
                }
                _installedApps.value = loaded
                _appsLoading.value = false
            }
        }
    }

    fun startVpnService() {
        val intent = Intent(app, SafeGuardVpnService::class.java).apply {
            action = SafeGuardVpnService.ACTION_START
        }
        ContextCompat.startForegroundService(app, intent)
    }

    fun requestStopVpnService() {
        runWithPinGuard {
            val intent = Intent(app, SafeGuardVpnService::class.java).apply {
                action = SafeGuardVpnService.ACTION_STOP
            }
            app.startService(intent)
        }
    }

    private fun restartVpnIfRunning() {
        if (VpnStatusBus.state.value.status == VpnStatus.RUNNING) {
            val intent = Intent(app, SafeGuardVpnService::class.java).apply {
                action = SafeGuardVpnService.ACTION_RESTART
            }
            ContextCompat.startForegroundService(app, intent)
        }
    }

    fun toggleCategory(update: (ProtectionSettings) -> ProtectionSettings, requiresPinWhenDisabling: Boolean = true) {
        val current = repository.settings.value
        val candidate = update(current)
        val isWeakening = (current.blockAdult && !candidate.blockAdult) ||
            (current.blockLiveCams && !candidate.blockLiveCams) ||
            (current.blockExplicitCdn && !candidate.blockExplicitCdn) ||
            (current.enforceSafeSearch && !candidate.enforceSafeSearch) ||
            (current.interceptHardcodedDns && !candidate.interceptHardcodedDns)

        val applyAction = {
            viewModelScope.launch {
                repository.updateSettings(update)
                if (current.interceptHardcodedDns != candidate.interceptHardcodedDns) {
                    restartVpnIfRunning()
                }
            }
        }

        if (isWeakening && requiresPinWhenDisabling) {
            runWithPinGuard { applyAction() }
        } else {
            applyAction()
        }
    }

    fun selectUpstreamDns(dns: UpstreamDns) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(upstreamDns = dns) }
            showMessage("DNS filter set to ${dns.label}")
        }
    }

    fun addDomainRule(domain: String, ruleType: RuleType, category: BlockCategory = BlockCategory.CUSTOM): Boolean {
        val normalized = BlockEngine.normalizeDomain(domain)
        if (!BlockEngine.isValidDomain(normalized)) {
            showMessage("Enter a valid domain like example.com")
            return false
        }
        val applyAdd = {
            viewModelScope.launch {
                repository.addRule(normalized, ruleType, category)
                val verb = if (ruleType == RuleType.BLOCK) "Blocked" else "Allowlisted"
                showMessage("$verb $normalized")
            }
        }
        if (ruleType == RuleType.ALLOW) {
            runWithPinGuard { applyAdd() }
        } else {
            applyAdd()
        }
        return true
    }

    fun toggleRuleEnabled(rule: BlockRuleEntity) {
        val next = !rule.enabled
        val applyToggle = {
            viewModelScope.launch {
                repository.setRuleEnabled(rule.id, next)
            }
        }
        if (rule.ruleType == RuleType.BLOCK.name && !next) {
            runWithPinGuard { applyToggle() }
        } else {
            applyToggle()
        }
    }

    fun deleteRule(rule: BlockRuleEntity) {
        val applyDelete = {
            viewModelScope.launch {
                repository.deleteRule(rule.id)
                _deletedRuleUndo.value = rule
                showMessage("Removed ${rule.domain}")
            }
        }
        if (rule.ruleType == RuleType.BLOCK.name) {
            runWithPinGuard { applyDelete() }
        } else {
            applyDelete()
        }
    }

    fun undoDeleteRule() {
        val rule = _deletedRuleUndo.value ?: return
        _deletedRuleUndo.value = null
        viewModelScope.launch {
            repository.restoreRule(rule)
        }
    }

    fun clearUndoRule() {
        _deletedRuleUndo.value = null
    }

    fun setAppProtected(appInfo: InstalledAppInfo, isProtected: Boolean) {
        val applyChange = {
            viewModelScope.launch {
                repository.setAppPolicy(appInfo.packageName, appInfo.appName, isProtected)
                restartVpnIfRunning()
                val statusLabel = if (isProtected) "filtered by VPN" else "bypassing VPN"
                showMessage("${appInfo.appName} is now $statusLabel")
            }
        }
        if (!isProtected) {
            runWithPinGuard { applyChange() }
        } else {
            applyChange()
        }
    }

    fun getAppIcon(packageName: String) = repository.getAppIcon(packageName)

    fun clearLogs() {
        runWithPinGuard {
            viewModelScope.launch {
                repository.clearLogs()
                showMessage("Activity log cleared")
            }
        }
    }

    // Diagnostic tester
    fun openDiagnosticTester() {
        _diagnosticState.value = DiagnosticTestState(isOpen = true)
    }

    fun closeDiagnosticTester() {
        _diagnosticState.value = _diagnosticState.value.copy(isOpen = false)
    }

    fun updateDiagnosticInput(input: String) {
        _diagnosticState.value = _diagnosticState.value.copy(input = input)
    }

    fun runDiagnostic(domainOverride: String? = null) {
        val raw = (domainOverride ?: _diagnosticState.value.input).trim()
        if (raw.isEmpty()) return
        viewModelScope.launch {
            val normalized = BlockEngine.normalizeDomain(raw)
            val decision = repository.runDiagnosticCheck(normalized)
            _diagnosticState.value = _diagnosticState.value.copy(
                input = normalized,
                lastResultDomain = normalized,
                lastDecision = decision,
            )
        }
    }

    // Guard PIN
    fun openPinSetup() {
        if (repository.settings.value.pinEnabled) {
            _pinModalState.value = PinModalState.Verify {
                _pinModalState.value = PinModalState.Setup
            }
        } else {
            _pinModalState.value = PinModalState.Setup
        }
    }

    fun requestDisablePin() {
        _pinModalState.value = PinModalState.Verify {
            repository.clearPin()
            showMessage("Guard PIN disabled")
        }
    }

    fun saveNewPin(pin: String) {
        repository.setPin(pin)
        _pinModalState.value = PinModalState.Hidden
        showMessage("Guard PIN enabled")
    }

    fun verifyEnteredPin(pin: String): Boolean {
        val ok = repository.verifyPin(pin)
        if (ok) {
            val state = _pinModalState.value
            _pinModalState.value = PinModalState.Hidden
            if (state is PinModalState.Verify) {
                state.onVerified()
            }
        }
        return ok
    }

    fun dismissPinModal() {
        _pinModalState.value = PinModalState.Hidden
    }

    private fun runWithPinGuard(action: () -> Unit) {
        if (repository.settings.value.pinEnabled) {
            _pinModalState.value = PinModalState.Verify(onVerified = action)
        } else {
            action()
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    private fun buildWeeklyPoints(rows: List<DailyStatsEntity>): List<DayStatPoint> {
        val byDate = rows.associateBy { it.dateKey }
        val dayFmt = java.text.SimpleDateFormat("EEE", java.util.Locale.US)
        val result = ArrayList<DayStatPoint>(7)
        for (offset in -6..0) {
            val cal = java.util.Calendar.getInstance()
            cal.add(java.util.Calendar.DAY_OF_YEAR, offset)
            val key = SafeGuardRepository.todayKey(offset)
            val label = dayFmt.format(cal.time).take(1)
            result.add(
                DayStatPoint(
                    label = label,
                    blockedCount = byDate[key]?.blockedCount ?: 0,
                )
            )
        }
        return result
    }

    private data class StatsAndApps(
        val today: DailyStatsEntity?,
        val week: List<DailyStatsEntity>,
        val apps: List<InstalledAppInfo>,
        val loading: Boolean,
    )
}
