package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DnsGuardPalettes
import com.example.ui.theme.DnsGuardThemeId
import com.example.ui.theme.LocalDnsGuardPalette
import com.example.viewmodel.DnsGuardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LogsScreen(
    state: DnsGuardUiState,
    onAddNlRule: (String) -> Unit,
    onAddDropdownRule: (String, String, String) -> Unit,
    onSaveByokKey: (String) -> Unit,
    onTestScoreDomain: (String) -> Unit,
    onRunLeakTest: () -> Unit,
    onToggleSwitchGuard: (Boolean) -> Unit,
    onExportEncryptedBackup: (String) -> Unit,
    onRestoreEncryptedBackup: (String, String) -> Unit,
    onSelectTheme: (DnsGuardThemeId) -> Unit,
    onResetData: () -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalDnsGuardPalette.current
    val clipboard = LocalClipboardManager.current
    var segment by remember { mutableIntStateOf(0) } // 0 = AI Rules, 1 = Live Stream, 2 = Tools
    var streamFilter by remember { mutableStateOf("All") }

    var nlPrompt by remember { mutableStateOf("") }
    var dropdownTarget by remember { mutableStateOf("UPI & Banking Apps") }
    var dropdownAction by remember { mutableStateOf("Route via") }
    var dropdownResolver by remember { mutableStateOf("Quad9") }
    var probeDomain by remember { mutableStateOf("") }
    var byokInput by remember { mutableStateOf(state.byokGeminiKey) }
    var backupPassphrase by remember { mutableStateOf("") }
    var restorePayload by remember { mutableStateOf("") }

    val filteredLogs = remember(state.logs, streamFilter) {
        state.logs.filter { log ->
            when (streamFilter) {
                "Blocked" -> log.blocked
                "AI" -> log.aiScored
                "Fast" -> log.latencyMs <= 18
                "Radio" -> log.category == "Radio"
                else -> true
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("AI Rules", "Live Stream", "Tools").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = segment == idx,
                        onClick = { segment = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 3),
                        modifier = Modifier.testTag("logs_segment_$idx")
                    ) { Text(label) }
                }
            }
        }

        when (segment) {
            0 -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Natural-Language AI Rule Input", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            OutlinedTextField(
                                value = nlPrompt,
                                onValueChange = { nlPrompt = it },
                                placeholder = { Text("Use Quad9 for UPI and banking apps, AdGuard on Chrome") },
                                modifier = Modifier.fillMaxWidth().testTag("nl_rule_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Button(
                                onClick = {
                                    onAddNlRule(nlPrompt)
                                    nlPrompt = ""
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_nl_rule_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Parse & Activate Rule")
                            }
                            HorizontalDivider(color = palette.border)
                            Text("Quick Dropdown Rule Builder", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("UPI & Banking Apps", "Chrome Browser", "Gaming Apps").forEach { t ->
                                    FilterChip(selected = dropdownTarget == t, onClick = { dropdownTarget = t }, label = { Text(t) })
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Quad9", "AdGuard DNS", "Cloudflare 1.1.1.1", "Control D Free").forEach { r ->
                                    FilterChip(selected = dropdownResolver == r, onClick = { dropdownResolver = r }, label = { Text(r) })
                                }
                            }
                            OutlinedButton(
                                onClick = { onAddDropdownRule(dropdownTarget, dropdownAction, dropdownResolver) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Add Structured Rule ($dropdownTarget → $dropdownResolver)")
                            }
                        }
                    }
                }

                items(state.aiRules, key = { it.id }) { rule ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.Rule, contentDescription = null, tint = palette.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.naturalText, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text("${rule.target} → ${rule.action} ${rule.resolver}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = probeDomain,
                            onValueChange = { probeDomain = it },
                            placeholder = { Text("Score domain (e.g. ads.doubleclick.net)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("domain_probe_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        FilledTonalButton(
                            onClick = {
                                onTestScoreDomain(probeDomain)
                                probeDomain = ""
                            },
                            modifier = Modifier.height(52.dp).testTag("domain_probe_button")
                        ) { Text("Score") }
                    }
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Blocked", "AI", "Fast", "Radio").forEach { chip ->
                            FilterChip(
                                selected = streamFilter == chip,
                                onClick = { streamFilter = chip },
                                label = { Text(chip) },
                                modifier = Modifier.testTag("stream_filter_${chip.lowercase()}")
                            )
                        }
                    }
                }
                items(filteredLogs, key = { it.id }) { log ->
                    val accent = when {
                        log.blocked -> palette.danger
                        log.category == "Radio" -> palette.warning
                        else -> palette.success
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                            Box(modifier = Modifier.width(4.dp).fillMaxHeight().background(accent))
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.domain, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text(
                                        "${log.timeLabel} • ${log.appName} • ${log.resolver} • ${log.category}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Text("${log.latencyMs}ms", style = MaterialTheme.typography.labelMedium, color = accent)
                            }
                        }
                    }
                }
            }

            2 -> {
                // Theme Studio
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Theme Studio (5 Distinct Themes)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            DnsGuardPalettes.all.forEach { pal ->
                                val selected = pal.id == state.themeId
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) palette.primary.copy(alpha = 0.14f) else palette.surfaceElevated,
                                    border = BorderStroke(1.dp, if (selected) palette.primary else palette.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable { onSelectTheme(pal.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(pal.primary))
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pal.id.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                            Text(pal.id.tagline, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                        }
                                        if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                // Diagnostics & Switch Guard
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("DNS & WebRTC Leak Test", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text("Verify zero ISP resolver leaks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                                FilledTonalButton(onClick = onRunLeakTest, modifier = Modifier.height(48.dp)) { Text("Run Test") }
                            }
                            HorizontalDivider(color = palette.border)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Wi-Fi ↔ 5G Switch Guard", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                    Text("Pre-warm encrypted sockets during handoff", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                }
                                Switch(checked = state.switchGuardEnabled, onCheckedChange = onToggleSwitchGuard)
                            }
                        }
                    }
                }

                // Encrypted AES-256-GCM AI Backup / Restore + BYOK Gemini Key
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Encrypted AI Backup / Restore (AES-256-GCM)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            OutlinedTextField(
                                value = backupPassphrase,
                                onValueChange = { backupPassphrase = it },
                                label = { Text("Backup Passphrase (min 6 chars)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onExportEncryptedBackup(backupPassphrase) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Encrypt Export") }
                                OutlinedButton(
                                    onClick = {
                                        val src = restorePayload.ifBlank { state.encryptedBackupOutput }
                                        onRestoreEncryptedBackup(src, backupPassphrase)
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Decrypt Restore") }
                            }
                            if (state.encryptedBackupOutput.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.encryptedBackupOutput))
                                        onNotify("Copied encrypted AES-256-GCM JSON to clipboard.")
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) { Text("Copy Encrypted Backup JSON") }
                            }

                            HorizontalDivider(color = palette.border)
                            Text("Smart Path BYOK Gemini API Key (AndroidKeyStore)", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            OutlinedTextField(
                                value = byokInput,
                                onValueChange = { byokInput = it },
                                placeholder = { Text("Optional BYOK Gemini key (never hardcoded)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            FilledTonalButton(
                                onClick = { onSaveByokKey(byokInput) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Store BYOK Key Encrypted") }

                            HorizontalDivider(color = palette.border)
                            OutlinedButton(
                                onClick = onResetData,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.danger),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) { Text("Reset All Local Data") }
                        }
                    }
                }
            }
        }
    }
}
