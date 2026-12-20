package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VpnStatus
import com.example.ui.DayStatPoint
import com.example.ui.MainUiState
import com.example.ui.theme.LocalShieldColors

@Composable
fun ShieldScreen(
    uiState: MainUiState,
    onToggleVpn: () -> Unit,
    onOpenTestBlocker: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToRules: () -> Unit,
    onNavigateToSettings: () -> Unit,
    contentPadding: PaddingValues,
) {
    val shieldColors = LocalShieldColors.current
    val isActive = uiState.vpnState.status == VpnStatus.RUNNING
    val isConnecting = uiState.vpnState.status == VpnStatus.CONNECTING

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Brand Top Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(shieldColors.shieldActiveContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GppGood,
                            contentDescription = null,
                            tint = shieldColors.shieldActive,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "LOCAL VPN SHIELD",
                            style = MaterialTheme.typography.labelSmall,
                            color = shieldColors.mutedText,
                        )
                    }
                }

                // Guard PIN status badge
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (uiState.settings.pinEnabled) shieldColors.shieldActiveContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (uiState.settings.pinEnabled) shieldColors.shieldActive.copy(alpha = 0.4f)
                            else shieldColors.subtleBorder,
                            RoundedCornerShape(999.dp),
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onNavigateToSettings() }
                        .testTag("shield_pin_badge"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (uiState.settings.pinEnabled) shieldColors.shieldActive
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (uiState.settings.pinEnabled) "PIN ON" else "PIN OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.settings.pinEnabled) shieldColors.shieldActive
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Hero Shield Card with generated atmospheric backdrop
        item {
            HeroShieldCard(
                status = uiState.vpnState.status,
                errorMessage = uiState.vpnState.errorMessage,
                upstreamLabel = uiState.settings.upstreamDns.label,
                onToggle = onToggleVpn,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
            )
        }

        // 3 Live Metric Tiles
        item {
            val totalBlockedToday = maxOf(uiState.todayStats.blockedCount, uiState.vpnState.sessionBlockedCount)
            val latencyText = if (uiState.vpnState.lastLatencyMs > 0) "${uiState.vpnState.lastLatencyMs}ms" else "—"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    icon = Icons.Rounded.Block,
                    value = totalBlockedToday.toString(),
                    label = stringResource(R.string.metric_blocked_today),
                    accentColor = if (totalBlockedToday > 0) shieldColors.blocked else MaterialTheme.colorScheme.onSurface,
                    onClick = onNavigateToRules,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    icon = Icons.Rounded.Apps,
                    value = uiState.protectedAppsCount.toString(),
                    label = stringResource(R.string.metric_apps_protected),
                    accentColor = shieldColors.shieldActive,
                    onClick = onNavigateToApps,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    icon = Icons.Rounded.Speed,
                    value = latencyText,
                    label = stringResource(R.string.metric_dns_latency),
                    accentColor = shieldColors.safeSearch,
                    onClick = onNavigateToSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Quick Block Engine Test Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenTestBlocker() }
                    .testTag("open_test_blocker_card"),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(shieldColors.safeSearchContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = shieldColors.safeSearch,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.action_test_blocker),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.action_test_blocker_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Active Protection Layers Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(22.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.section_layers),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ProtectionLayerRow(
                        icon = Icons.Rounded.Shield,
                        title = "Adult Website & TLD Filter",
                        subtitle = if (uiState.settings.blockAdult) "Active • Blocks 18+ domains & keywords" else "Disabled",
                        active = uiState.settings.blockAdult && isActive,
                        enabled = uiState.settings.blockAdult,
                        onClick = onNavigateToRules,
                    )
                    ProtectionLayerRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "SafeSearch Force-Lock",
                        subtitle = if (uiState.settings.enforceSafeSearch) "Google, Bing, DuckDuckGo & YouTube" else "Disabled",
                        active = uiState.settings.enforceSafeSearch && isActive,
                        enabled = uiState.settings.enforceSafeSearch,
                        onClick = onNavigateToRules,
                    )
                    ProtectionLayerRow(
                        icon = Icons.Rounded.Dns,
                        title = "Hardcoded DNS Anti-Bypass",
                        subtitle = if (uiState.settings.interceptHardcodedDns) "Intercepts apps bypassing system DNS" else "System DNS only",
                        active = uiState.settings.interceptHardcodedDns && isActive,
                        enabled = uiState.settings.interceptHardcodedDns,
                        onClick = onNavigateToSettings,
                    )
                    ProtectionLayerRow(
                        icon = Icons.Rounded.Security,
                        title = "In-App Explicit CDN Filter",
                        subtitle = if (uiState.settings.blockExplicitCdn) "Blocks embedded video & image hosts" else "Disabled",
                        active = uiState.settings.blockExplicitCdn && isActive,
                        enabled = uiState.settings.blockExplicitCdn,
                        onClick = onNavigateToRules,
                    )
                }
            }
        }

        // 7-Day Trend Chart
        if (uiState.weeklyPoints.isNotEmpty()) {
            item {
                WeeklyTrendCard(
                    points = uiState.weeklyPoints,
                    isVpnRunning = isActive || isConnecting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 620.dp),
                )
            }
        }
    }
}

@Composable
private fun HeroShieldCard(
    status: VpnStatus,
    errorMessage: String?,
    upstreamLabel: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    val isActive = status == VpnStatus.RUNNING
    val isConnecting = status == VpnStatus.CONNECTING

    val ringColor by animateColorAsState(
        targetValue = when (status) {
            VpnStatus.RUNNING -> shieldColors.shieldActive
            VpnStatus.CONNECTING -> shieldColors.safeSearch
            VpnStatus.ERROR -> shieldColors.blocked
            VpnStatus.STOPPED -> MaterialTheme.colorScheme.outline
        },
        animationSpec = tween(400),
        label = "ringColor",
    )

    val buttonScale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f),
        label = "buttonScale",
    )

    val infinite = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.32f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseScale",
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseAlpha",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = if (isActive) shieldColors.shieldActive.copy(alpha = 0.45f)
                else shieldColors.subtleBorder,
                shape = RoundedCornerShape(28.dp),
            ),
    ) {
        // Generated subtle radar aura art
        Image(
            painter = painterResource(id = R.drawable.img_shield_aura),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(if (isActive) 0.55f else 0.18f),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.2f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 30.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Animated Concentric Shield Button
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isActive || isConnecting) {
                    Box(
                        modifier = Modifier
                            .size(126.dp)
                            .scale(pulseScale)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(ringColor)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, ringColor.copy(alpha = 0.35f), CircleShape)
                )
                Surface(
                    shape = CircleShape,
                    color = if (isActive) shieldColors.shieldActiveContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .size(116.dp)
                        .scale(buttonScale)
                        .border(2.5.dp, ringColor, CircleShape)
                        .clip(CircleShape)
                        .clickable(enabled = !isConnecting) { onToggle() }
                        .testTag("hero_vpn_toggle_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                color = shieldColors.safeSearch,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(42.dp),
                            )
                        } else {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.GppGood else Icons.Rounded.Shield,
                                contentDescription = if (isActive) "Disable VPN protection" else "Enable VPN protection",
                                tint = ringColor,
                                modifier = Modifier.size(52.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = when (status) {
                    VpnStatus.RUNNING -> stringResource(R.string.shield_status_active)
                    VpnStatus.CONNECTING -> stringResource(R.string.shield_status_connecting)
                    VpnStatus.ERROR -> "VPN Needs Attention"
                    VpnStatus.STOPPED -> stringResource(R.string.shield_status_paused)
                },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = errorMessage ?: when (status) {
                    VpnStatus.RUNNING -> stringResource(R.string.shield_subtitle_active)
                    VpnStatus.CONNECTING -> stringResource(R.string.shield_subtitle_connecting)
                    else -> stringResource(R.string.shield_subtitle_paused)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (errorMessage != null) shieldColors.blocked
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Upstream DNS pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                modifier = Modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(999.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isActive) shieldColors.shieldActive else shieldColors.mutedText)
                    )
                    Text(
                        text = "DNS: $upstreamLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProtectionLayerRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shieldColors = LocalShieldColors.current
    val tint = when {
        active -> shieldColors.shieldActive
        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> shieldColors.mutedText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (active) shieldColors.shieldActiveContainer
                    else MaterialTheme.colorScheme.surfaceVariant
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = when {
                active -> "ON"
                enabled -> "READY"
                else -> "OFF"
            },
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

@Composable
private fun WeeklyTrendCard(
    points: List<DayStatPoint>,
    isVpnRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    val barColor = if (isVpnRunning) shieldColors.shieldActive else MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (points.maxOfOrNull { it.blockedCount } ?: 0).coerceAtLeast(1)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(22.dp)),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.section_weekly_trend),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${points.sumOf { it.blockedCount }} total",
                    style = MaterialTheme.typography.labelMedium,
                    color = shieldColors.mutedText,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
            ) {
                val count = points.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.48f).coerceAtMost(26.dp.toPx())
                points.forEachIndexed { index, pt ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val left = centerX - barWidth / 2f
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(left, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                    if (pt.blockedCount > 0) {
                        val ratio = (pt.blockedCount.toFloat() / maxVal.toFloat()).coerceIn(0.12f, 1f)
                        val barH = size.height * ratio
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                points.forEach { pt ->
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = shieldColors.mutedText,
                    )
                }
            }
        }
    }
}
