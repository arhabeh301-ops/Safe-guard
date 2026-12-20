package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlockLogEntity
import com.example.data.LogAction
import com.example.data.UpstreamDns
import com.example.ui.MainUiState
import com.example.ui.theme.LocalShieldColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ActivityScreen(
    uiState: MainUiState,
    initialSubTab: Int = 0,
    onSelectUpstreamDns: (UpstreamDns) -> Unit,
    onClearLogs: () -> Unit,
    onSetupOrChangePin: () -> Unit,
    onDisablePin: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val shieldColors = LocalShieldColors.current
    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) } // 0 Log, 1 Settings
    var logFilter by remember { mutableIntStateOf(0) } // 0 All, 1 Blocked, 2 SafeSearch, 3 Allowed

    val filteredLogs = remember(uiState.logs, logFilter) {
        when (logFilter) {
            1 -> uiState.logs.filter { it.action == LogAction.BLOCKED.name }
            2 -> uiState.logs.filter { it.action == LogAction.SAFESEARCH.name }
            3 -> uiState.logs.filter { it.action == LogAction.ALLOWED.name }
            else -> uiState.logs
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (subTab == 0) "Live Activity" else "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (subTab == 0 && uiState.logs.isNotEmpty()) {
                        IconButton(
                            onClick = onClearLogs,
                            modifier = Modifier.testTag("clear_logs_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.action_clear_logs),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = subTab == 0,
                        onClick = { subTab = 0 },
                        label = { Text("Live Log") },
                        modifier = Modifier.testTag("activity_tab_log"),
                    )
                    FilterChip(
                        selected = subTab == 1,
                        onClick = { subTab = 1 },
                        label = { Text("Settings") },
                        modifier = Modifier.testTag("activity_tab_settings"),
                    )
                }

                if (subTab == 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All", "Blocked", "Safe", "Allowed").forEachIndexed { idx, label ->
                            FilterChip(
                                selected = logFilter == idx,
                                onClick = { logFilter = idx },
                                label = { Text(label) },
                                modifier = Modifier.testTag("log_filter_$idx"),
                            )
                        }
                    }
                }
            }
        }

        if (subTab == 0) {
            if (filteredLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.empty_logs_title),
                        tip = stringResource(R.string.empty_logs_tip),
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    LogEntryRow(
                        log = log,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
            }
        } else {
            // Upstream Family DNS selector
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dns,
                                contentDescription = null,
                                tint = shieldColors.shieldActive,
                            )
                            Text(
                                text = "Family-Safe Upstream DNS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "Queries allowed by local rules are resolved via this protected DNS server to block millions of 18+ domains in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        UpstreamDns.entries.forEach { dns ->
                            val selected = uiState.settings.upstreamDns == dns
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) shieldColors.shieldActiveContainer.copy(alpha = 0.6f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) shieldColors.shieldActive.copy(alpha = 0.5f)
                                        else shieldColors.subtleBorder,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onSelectUpstreamDns(dns) }
                                    .padding(12.dp)
                                    .testTag("dns_option_${dns.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.RadioButtonChecked
                                    else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (selected) shieldColors.shieldActive else shieldColors.mutedText,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${dns.label}  •  ${dns.primaryIp}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = dns.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Guard PIN Lock Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (uiState.settings.pinEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = if (uiState.settings.pinEnabled) shieldColors.shieldActive
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Guard PIN Lock",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = if (uiState.settings.pinEnabled) {
                                "PIN lock is active. It is required to pause the VPN, bypass apps, weaken categories, or clear logs."
                            } else {
                                "Require a 4-digit PIN before pausing SafeGuard protection or weakening adult content filters."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onSetupOrChangePin,
                                modifier = Modifier.testTag("settings_pin_setup_button"),
                            ) {
                                Text(if (uiState.settings.pinEnabled) "Change PIN" else "Set Guard PIN")
                            }
                            if (uiState.settings.pinEnabled) {
                                OutlinedButton(
                                    onClick = onDisablePin,
                                    modifier = Modifier.testTag("settings_pin_disable_button"),
                                ) {
                                    Text("Disable")
                                }
                            }
                        }
                    }
                }
            }

            // Always-on VPN System Settings Shortcut
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = shieldColors.safeSearch,
                            )
                            Text(
                                text = "Always-On VPN Protection",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "Enable 'Always-on VPN' for SafeGuard in Android Settings so filtering restarts automatically after reboot.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
                                }
                            },
                            modifier = Modifier.testTag("open_system_vpn_settings"),
                        ) {
                            Text(stringResource(R.string.action_open_vpn_settings))
                        }
                    }
                }
            }

            // 100% On-Device Privacy Promise
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = shieldColors.shieldActiveContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp)
                        .border(1.dp, shieldColors.shieldActive.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = shieldColors.shieldActive,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.privacy_promise_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.privacy_promise_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(
    log: BlockLogEntity,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val timeLabel = remember(log.timestamp) { timeFmt.format(Date(log.timestamp)) }

    val (bg, fg, icon) = when (log.action) {
        LogAction.BLOCKED.name -> Triple(shieldColors.blockedContainer, shieldColors.blocked, Icons.Rounded.Block)
        LogAction.SAFESEARCH.name -> Triple(shieldColors.safeSearchContainer, shieldColors.safeSearch, Icons.Rounded.VerifiedUser)
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, shieldColors.mutedText, Icons.Rounded.CheckCircle)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.domain,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${log.reason} • ${log.latencyMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = shieldColors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = log.action,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg,
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = shieldColors.mutedText,
                )
            }
        }
    }
}
