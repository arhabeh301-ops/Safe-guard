package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.data.AppCategory
import com.example.data.InstalledAppInfo
import com.example.ui.MainUiState
import com.example.ui.theme.LocalShieldColors

@Composable
fun AppsScreen(
    uiState: MainUiState,
    getAppIcon: (String) -> Drawable?,
    onToggleAppProtected: (InstalledAppInfo, Boolean) -> Unit,
    contentPadding: PaddingValues,
) {
    val shieldColors = LocalShieldColors.current
    var query by remember { mutableStateOf("") }
    var filterIndex by remember { mutableIntStateOf(0) } // 0 All, 1 Filtered, 2 Bypassed, 3 Browsers & Social

    val filteredApps = remember(uiState.apps, query, filterIndex) {
        uiState.apps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.appName.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val matchesFilter = when (filterIndex) {
                1 -> app.isProtected
                2 -> !app.isProtected
                3 -> app.category == AppCategory.BROWSER || app.category == AppCategory.SOCIAL || app.category == AppCategory.VIDEO
                else -> true
            }
            matchesQuery && matchesFilter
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
                Text(
                    text = "App Shield",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "All apps are filtered through the local VPN by default so embedded links & feeds cannot load 18+ domains.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Info summary card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = shieldColors.shieldActiveContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = shieldColors.shieldActive,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "${uiState.protectedAppsCount} filtered • ${uiState.bypassedAppsCount} bypassing VPN",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search installed apps") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apps_search_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val labels = listOf("All", "Filtered", "Bypassed", "Browsers & Social")
                    items(labels.size) { index ->
                        FilterChip(
                            selected = filterIndex == index,
                            onClick = { filterIndex = index },
                            label = { Text(labels[index]) },
                            modifier = Modifier.testTag("apps_filter_$index"),
                        )
                    }
                }
            }
        }

        if (uiState.appsLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (filteredApps.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Apps,
                    title = stringResource(R.string.empty_apps_title),
                    tip = stringResource(R.string.empty_apps_tip),
                    modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                )
            }
        } else {
            items(filteredApps, key = { it.packageName }) { appInfo ->
                AppPolicyRow(
                    appInfo = appInfo,
                    iconDrawable = remember(appInfo.packageName) { getAppIcon(appInfo.packageName) },
                    onToggle = { checked -> onToggleAppProtected(appInfo, checked) },
                    modifier = Modifier.fillMaxWidth().widthIn(max = 620.dp),
                )
            }
        }
    }
}

@Composable
private fun AppPolicyRow(
    appInfo: InstalledAppInfo,
    iconDrawable: Drawable?,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shieldColors = LocalShieldColors.current
    val bitmap: Bitmap? = remember(iconDrawable) {
        runCatching { iconDrawable?.toBitmap(width = 96, height = 96) }.getOrNull()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, shieldColors.subtleBorder, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "${appInfo.appName} icon",
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = appInfo.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (appInfo.category != AppCategory.APP) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (appInfo.category == AppCategory.BROWSER) shieldColors.safeSearchContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = appInfo.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (appInfo.category == AppCategory.BROWSER) shieldColors.safeSearch
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = appInfo.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = shieldColors.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Switch(
                checked = appInfo.isProtected,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("app_switch_${appInfo.packageName}"),
            )
        }
    }
}
