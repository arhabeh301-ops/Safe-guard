package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.NoAdultContent
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlockCategory
import com.example.data.BlockRuleEntity
import com.example.data.ProtectionSettings
import com.example.data.RuleType
import com.example.ui.MainUiState
import com.example.ui.theme.LocalShieldColors

@Composable
fun RulesScreen(
    uiState: MainUiState,
    onToggleSetting: ((ProtectionSettings) -> ProtectionSettings) -> Unit,
    onAddDomain: (String, RuleType) -> Boolean,
    onToggleRule: (BlockRuleEntity) -> Unit,
    onDeleteRule: (BlockRuleEntity) -> Unit,
    contentPadding: PaddingValues,
    showAddDialog: Boolean,
    onDismissAddDialog: () -> Unit,
) {
    val shieldColors = LocalShieldColors.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Categories, 1 = Blocked, 2 = Allowed

    val blockedList = remember(uiState.rules) {
        uiState.rules.filter { it.ruleType == RuleType.BLOCK.name }
    }
    val allowedList = remember(uiState.rules) {
        uiState.rules.filter { it.ruleType == RuleType.ALLOW.name }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 88.dp,
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp),
            ) {
                Text(
                    text = "Filter Rules",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Applies across every browser, WebView, and app routed through SafeGuard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Categories") },
                        modifier = Modifier.testTag("rules_tab_categories"),
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Blocked (${blockedList.size})") },
                        modifier = Modifier.testTag("rules_tab_blocked"),
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("Allowed (${allowedList.size})") },
                        modifier = Modifier.testTag("rules_tab_allowed"),
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    CategorySwitchCard(
                        icon = Icons.Rounded.NoAdultContent,
                        title = BlockCategory.ADULT.title,
                        subtitle = BlockCategory.ADULT.subtitle,
                        checked = uiState.settings.blockAdult,
                        onCheckedChange = { checked -> onToggleSetting { it.copy(blockAdult = checked) } },
                        testTag = "category_adult_switch",
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
                item {
                    CategorySwitchCard(
                        icon = Icons.Rounded.VideocamOff,
                        title = BlockCategory.LIVE_CAMS.title,
                        subtitle = BlockCategory.LIVE_CAMS.subtitle,
                        checked = uiState.settings.blockLiveCams,
                        onCheckedChange = { checked -> onToggleSetting { it.copy(blockLiveCams = checked) } },
                        testTag = "category_cams_switch",
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
                item {
                    CategorySwitchCard(
                        icon = Icons.Rounded.PublicOff,
                        title = BlockCategory.EXPLICIT_CDN.title,
                        subtitle = BlockCategory.EXPLICIT_CDN.subtitle,
                        checked = uiState.settings.blockExplicitCdn,
                        onCheckedChange = { checked -> onToggleSetting { it.copy(blockExplicitCdn = checked) } },
                        testTag = "category_cdn_switch",
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
                item {
                    CategorySwitchCard(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "SafeSearch Enforcement",
                        subtitle = "Forces strict SafeSearch on Google, Bing, DuckDuckGo & YouTube inside apps",
                        checked = uiState.settings.enforceSafeSearch,
                        onCheckedChange = { checked -> onToggleSetting { it.copy(enforceSafeSearch = checked) } },
                        testTag = "category_safesearch_switch",
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
                item {
                    CategorySwitchCard(
                        icon = Icons.Rounded.Dns,
                        title = "Hardcoded DNS Guard",
                        subtitle = "Intercepts apps that try to bypass system DNS using 8.8.8.8 or 1.1.1.1",
                        checked = uiState.settings.interceptHardcodedDns,
                        onCheckedChange = { checked -> onToggleSetting { it.copy(interceptHardcodedDns = checked) } },
                        testTag = "category_antibypass_switch",
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
                item {
                    CategorySwitchCard(
                        icon = Icons.Rounded.Casino,
                        title = BlockCategory.GAMBLING.title,
                        subtitle = BlockCategory.GAMBLING.subtitle,
                        checked = uiState.settings.blockGambling,
                        onCheckedChange = { checked -> onToggleSetting { it.copy(blockGambling = checked) } },
                        testTag = "category_gambling_switch",
                        modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                    )
                }
            }

            1 -> {
                if (blockedList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Block,
                            title = stringResource(R.string.empty_rules_blocked),
                            tip = stringResource(R.string.empty_rules_blocked_tip),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                        )
                    }
                } else {
                    items(blockedList, key = { it.id }) { rule ->
                        DomainRuleRow(
                            rule = rule,
                            isAllow = false,
                            onToggle = { onToggleRule(rule) },
                            onDelete = { onDeleteRule(rule) },
                            modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                        )
                    }
                }
            }

            2 -> {
                if (allowedList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircle,
                            title = stringResource(R.string.empty_rules_allowed),
                            tip = stringResource(R.string.empty_rules_allowed_tip),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                        )
                    }
                } else {
                    items(allowedList, key = { it.id }) { rule ->
                        DomainRuleRow(
                            rule = rule,
                            isAllow = true,
                            onToggle = { onToggleRule(rule) },
                            onDelete = { onDeleteRule(rule) },
                            modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddDomainDialog(
            initialType = if (selectedTab == 2) RuleType.ALLOW else RuleType.BLOCK,
            onDismiss = onDismissAddDialog,
            onConfirm = { domain, type ->
                if (onAddDomain(domain, type)) {
                    selectedTab = if (type == RuleType.ALLOW) 2 else 1
                    onDismissAddDialog()
                }
            },
        )
    }
}

@Composable
private fun CategorySwitchCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (checked) shieldColors.shieldActiveContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) shieldColors.shieldActive
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}

@Composable
private fun DomainRuleRow(
    rule: BlockRuleEntity,
    isAllow: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    val accent = if (isAllow) shieldColors.shieldActive else shieldColors.blocked
    val bg = if (isAllow) shieldColors.shieldActiveContainer else shieldColors.blockedContainer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isAllow) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.domain,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isAllow) "Allowlisted + subdomains" else "Blocked + subdomains",
                    style = MaterialTheme.typography.labelSmall,
                    color = shieldColors.mutedText,
                )
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("rule_toggle_${rule.domain}"),
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("rule_delete_${rule.domain}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${rule.domain}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    tip: String,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = shieldColors.mutedText,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDomainDialog(
    initialType: RuleType,
    onDismiss: () -> Unit,
    onConfirm: (String, RuleType) -> Unit,
) {
    val shieldColors = LocalShieldColors.current
    var domain by remember { mutableStateOf("") }
    var ruleType by remember { mutableStateOf(initialType) }

    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(24.dp)),
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = shieldColors.shieldActive,
                    )
                    Text(
                        text = stringResource(R.string.action_add_domain),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = ruleType == RuleType.BLOCK,
                        onClick = { ruleType = RuleType.BLOCK },
                        label = { Text("Block Domain") },
                        modifier = Modifier.testTag("add_rule_type_block"),
                    )
                    FilterChip(
                        selected = ruleType == RuleType.ALLOW,
                        onClick = { ruleType = RuleType.ALLOW },
                        label = { Text("Allow Exception") },
                        modifier = Modifier.testTag("add_rule_type_allow"),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain name") },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    supportingText = { Text("Automatically applies to all subdomains.") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirm(domain, ruleType) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_domain_input"),
                )

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("add_domain_cancel"),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        onClick = { onConfirm(domain, ruleType) },
                        modifier = Modifier.testTag("add_domain_confirm"),
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}
