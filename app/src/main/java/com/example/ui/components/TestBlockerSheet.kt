package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.LogAction
import com.example.ui.DiagnosticTestState
import com.example.ui.theme.LocalShieldColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TestBlockerDialog(
    state: DiagnosticTestState,
    onInputChange: (String) -> Unit,
    onRunTest: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    if (!state.isOpen) return
    val shieldColors = LocalShieldColors.current

    val presets = listOf(
        "test.xxx",
        "live.cam",
        "google.com",
        "redgifs.com",
        "wikipedia.org",
    )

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
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = shieldColors.shieldActive,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Test Block Engine",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Check how the local VPN filter classifies any website or in-app domain right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = state.input,
                    onValueChange = onInputChange,
                    label = { Text("Domain to inspect") },
                    placeholder = { Text("e.g. test.xxx") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onRunTest(null) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("diagnostic_domain_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Quick samples",
                    style = MaterialTheme.typography.labelSmall,
                    color = shieldColors.mutedText,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { sample ->
                        FilterChip(
                            selected = state.input == sample,
                            onClick = { onRunTest(sample) },
                            label = {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            modifier = Modifier.testTag("diagnostic_sample_$sample"),
                        )
                    }
                }

                state.lastDecision?.let { decision ->
                    Spacer(modifier = Modifier.height(14.dp))
                    val (bg, fg, icon) = when (decision.action) {
                        LogAction.BLOCKED -> Triple(
                            shieldColors.blockedContainer,
                            shieldColors.blocked,
                            Icons.Rounded.Block,
                        )
                        LogAction.SAFESEARCH -> Triple(
                            shieldColors.safeSearchContainer,
                            shieldColors.safeSearch,
                            Icons.Rounded.VerifiedUser,
                        )
                        LogAction.ALLOWED -> Triple(
                            shieldColors.shieldActiveContainer,
                            shieldColors.shieldActive,
                            Icons.Rounded.CheckCircle,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${decision.action.label} • ${state.lastResultDomain.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = fg,
                            )
                            Text(
                                text = decision.reason +
                                    (decision.safeSearchIp?.let { " → $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("diagnostic_close_button"),
                    ) {
                        Text("Close")
                    }
                    Button(
                        onClick = { onRunTest(null) },
                        modifier = Modifier.testTag("diagnostic_run_button"),
                    ) {
                        Text("Inspect")
                    }
                }
            }
        }
    }
}
