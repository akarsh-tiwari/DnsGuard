package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DnsResolverNode
import com.example.model.RoutingMode
import com.example.ui.components.AddDnsResolverModal
import com.example.ui.components.SignalBarsIndicator
import com.example.ui.theme.LocalDnsGuardPalette
import com.example.viewmodel.DnsGuardUiState

@Composable
fun PoolScreen(
    state: DnsGuardUiState,
    onSelectMode: (RoutingMode) -> Unit,
    onRaceAll: () -> Unit,
    onToggleResolver: (String) -> Unit,
    onAddResolver: (DnsResolverNode) -> Unit
) {
    val palette = LocalDnsGuardPalette.current
    var showAddModal by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Multi-DNS Pool", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary)
                    Text("${state.activeDnsCount} of ${state.resolvers.size} resolvers racing", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
                FilledTonalButton(
                    onClick = onRaceAll,
                    enabled = !state.isRacing,
                    modifier = Modifier.height(48.dp).testTag("race_all_button")
                ) {
                    Icon(if (state.isRacing) Icons.Rounded.HourglassTop else Icons.Rounded.FlashOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isRacing) "Racing..." else stringResource(R.string.race_all_cta))
                }
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = { showAddModal = true },
                    modifier = Modifier.testTag("open_add_dns_modal")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add DNS Resolver")
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                RoutingMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = state.routingMode == mode,
                        onClick = { onSelectMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, RoutingMode.entries.size),
                        modifier = Modifier.testTag("routing_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            when (mode) {
                                RoutingMode.PARALLEL_RACE -> "Parallel"
                                RoutingMode.AI_SPLIT_CONSENSUS -> "AI Split"
                                RoutingMode.FAILOVER_CHAIN -> "Failover"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        items(state.resolvers, key = { it.id }) { node ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.surface,
                border = BorderStroke(
                    1.dp,
                    if (node.enabled) node.accentColor.copy(alpha = 0.45f) else palette.border
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(node.accentColor.copy(alpha = 0.18f))
                    ) {
                        Text(
                            node.monogram,
                            style = MaterialTheme.typography.titleSmall,
                            color = node.accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(node.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Text(
                            "${node.protocol.label} • ${node.hostname}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = node.accentColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    node.aiRole,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = node.accentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            SignalBarsIndicator(node.signalBars, palette.success, palette.border)
                            Text("${node.pingMs} ms", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                        }
                    }
                    Switch(
                        checked = node.enabled,
                        onCheckedChange = { onToggleResolver(node.id) },
                        modifier = Modifier.testTag("toggle_resolver_${node.id}")
                    )
                }
            }
        }
    }

    if (showAddModal) {
        AddDnsResolverModal(
            onDismiss = { showAddModal = false },
            onSave = onAddResolver
        )
    }
}
