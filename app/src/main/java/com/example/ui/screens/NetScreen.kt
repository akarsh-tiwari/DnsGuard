package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppPriorityMode
import com.example.ui.components.DataUsageDonut
import com.example.ui.theme.LocalDnsGuardPalette
import com.example.viewmodel.DnsGuardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetScreen(
    state: DnsGuardUiState,
    onToggleShield: () -> Unit,
    onToggleKillSwitch: (Boolean) -> Unit,
    onSelectVpnConfig: (String, String) -> Unit,
    onSelectNetworkSlot: (String) -> Unit,
    onRecheckIp: () -> Unit,
    onSetAppPriority: (String, AppPriorityMode) -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalDnsGuardPalette.current
    val clipboard = LocalClipboardManager.current
    val totalUsedMb = state.appUsages.sumOf { it.usedMb.toDouble() }.toFloat()
    val capRatio = (totalUsedMb / state.dailyCapMb).coerceIn(0f, 1f)

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Built-in VPN Tunnel Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, if (state.shieldArmed) palette.primary.copy(alpha = 0.5f) else palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VpnLock, contentDescription = null, tint = if (state.shieldArmed) palette.primary else palette.textSecondary)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Built-in VPN Tunnel", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text(
                                "${state.vpnServer} • ${state.vpnProtocol}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(checked = state.shieldArmed, onCheckedChange = { onToggleShield() })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.vpnProtocol.contains("DoH3"),
                            onClick = { onSelectVpnConfig("Local Loopback (Zero-Hop DoH/DoT)", "TUN + DoH3 Multiplexer") },
                            label = { Text("TUN + DoH3") }
                        )
                        FilterChip(
                            selected = state.vpnProtocol.contains("DoT"),
                            onClick = { onSelectVpnConfig("Local Loopback (TLS 853)", "TUN + DoT Strict") },
                            label = { Text("TUN + DoT") }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Kill Switch", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            Text("Block unencrypted fallback DNS leaks", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(checked = state.killSwitchEnabled, onCheckedChange = onToggleKillSwitch)
                    }

                    Text("UPI & Banking Split-Tunnel Bypass (addDisallowedApplication)", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.appUsages.filter { it.isUpiBanking }.forEach { app ->
                            AssistChip(
                                onClick = { onNotify("${app.name} bypasses TUN directly for UPI compliance.") },
                                label = { Text("${app.name} • Bypass") },
                                leadingIcon = { Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        }
                    }

                    Text(
                        "Android Single-VPN Slot Notice: Android allows one active VpnService per device. Activating another VPN will revoke DnsGuard's local DNS tunnel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warning
                    )
                }
            }
        }

        // 2. Dual-SIM & Wi-Fi Selectable Cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                state.networkSlots.forEach { slot ->
                    val selected = slot.id == state.selectedNetworkId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) palette.primary.copy(alpha = 0.14f) else palette.surface,
                        border = BorderStroke(1.dp, if (selected) palette.primary else palette.border),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectNetworkSlot(slot.id) }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(slot.title, style = MaterialTheme.typography.labelSmall, color = palette.primary)
                                Spacer(Modifier.weight(1f))
                                Surface(shape = RoundedCornerShape(6.dp), color = palette.surfaceElevated) {
                                    Text(
                                        slot.radioBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(slot.carrier, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary, maxLines = 1)
                            Text("${slot.signalDbm} dBm", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                    }
                }
            }
        }

        // 3. Public IPv4/IPv6 Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Public IPv4 / IPv6", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString("IPv4: ${state.publicIpv4} | IPv6: ${state.publicIpv6}"))
                                onNotify("Copied public IP addresses.")
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy IP", tint = palette.primary)
                        }
                        IconButton(
                            onClick = onRecheckIp,
                            modifier = Modifier.testTag("recheck_ip_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Re-check Public IP", tint = palette.primary)
                        }
                    }
                    Text("IPv4: ${state.publicIpv4}", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Text("IPv6: ${state.publicIpv6}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }

        // 4. Today's Data Usage (Hourly Bars + Daily Cap + Donut + Per-App Priority/Throttle)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's Data Usage", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Text(
                            "${(capRatio * 100).toInt()}% of ${(state.dailyCapMb / 1024f).toInt()} GB cap",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (capRatio > 0.8f) palette.danger else palette.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { capRatio },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (capRatio > 0.8f) palette.danger else palette.primary,
                        trackColor = palette.surfaceElevated
                    )

                    // Hourly bar chart
                    Row(
                        modifier = Modifier.fillMaxWidth().height(68.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val maxBar = state.hourlyUsageMb.maxOrNull()?.coerceAtLeast(1f) ?: 100f
                        state.hourlyUsageMb.forEach { v ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight((v / maxBar).coerceIn(0.1f, 1f))
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(palette.primary.copy(alpha = 0.78f))
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        DataUsageDonut(apps = state.appUsages)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.appUsages.forEach { app ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(app.colorHex)))
                                    Spacer(Modifier.width(6.dp))
                                    Text(app.name, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
                                    Text("${app.usedMb.toInt()} MB", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                    Spacer(Modifier.width(4.dp))
                                    Switch(
                                        checked = app.priority == AppPriorityMode.PRIORITY,
                                        onCheckedChange = { prio ->
                                            onSetAppPriority(app.packageName, if (prio) AppPriorityMode.PRIORITY else AppPriorityMode.THROTTLE)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
