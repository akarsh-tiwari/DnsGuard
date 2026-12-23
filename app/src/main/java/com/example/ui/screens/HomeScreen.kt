package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DnsTab
import com.example.ui.components.CompactNetworkFlowCard
import com.example.ui.components.RadarShieldOrb
import com.example.ui.theme.LocalDnsGuardPalette
import com.example.viewmodel.DnsGuardUiState

@Composable
fun HomeScreen(
    state: DnsGuardUiState,
    onToggleShield: () -> Unit,
    onQuickNavigate: (DnsTab) -> Unit,
    onRaceAll: () -> Unit
) {
    val palette = LocalDnsGuardPalette.current

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (state.isWeakSignal) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.warning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.SignalCellularAlt1Bar, contentDescription = null, tint = palette.warning)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Weak-network Auto-Boost active (${state.rsrpDbm} dBm): racing resolvers in parallel & pacing background apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable { onQuickNavigate(DnsTab.BOOST) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CellTower, contentDescription = null, tint = palette.primary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "RADIO: ${state.radioMode.pill}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (!state.liveVpnConsentGranted) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = palette.surfaceElevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Text(
                                stringResource(R.string.preview_badge_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                RadarShieldOrb(armed = state.shieldArmed, onToggle = onToggleShield)
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HomeMetricTile("AVG PING", "${state.avgPingMs} ms", palette.primary, Modifier.weight(1f))
                HomeMetricTile("BLOCKED TODAY", "${state.blockedToday}", palette.danger, Modifier.weight(1f))
                HomeMetricTile("ACTIVE DNS", "${state.activeDnsCount}", palette.success, Modifier.weight(1f))
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.FlashOn,
                    title = "Race All DNS",
                    subtitle = if (state.isRacing) "Probing..." else state.routingMode.label,
                    onClick = {
                        onQuickNavigate(DnsTab.POOL)
                        onRaceAll()
                    },
                    modifier = Modifier.weight(1f).testTag("home_quick_race")
                )
                QuickActionTile(
                    icon = Icons.Rounded.CellTower,
                    title = "Force 5G / LTE",
                    subtitle = state.radioMode.pill,
                    onClick = { onQuickNavigate(DnsTab.BOOST) },
                    modifier = Modifier.weight(1f).testTag("home_quick_radio")
                )
            }
        }

        item {
            CompactNetworkFlowCard(
                activeResolvers = state.resolvers.filter { it.enabled },
                armed = state.shieldArmed
            )
        }
    }
}

@Composable
private fun HomeMetricTile(label: String, value: String, accent: Color, modifier: Modifier) {
    val palette = LocalDnsGuardPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = accent)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val palette = LocalDnsGuardPalette.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
            }
        }
    }
}
