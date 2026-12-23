package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DnsPresetCatalog
import com.example.model.DnsPresetEntry
import com.example.model.DnsProtocol
import com.example.model.DnsResolverNode
import com.example.ui.theme.LocalDnsGuardPalette

/**
 * Add DNS Resolver bottom sheet obeying exact UX contract:
 * 1. "+ Add your custom DNS" strictly at TOP.
 * 2. Searchable grouped Preset DNS dropdown directly below (no Mullvad, no dns0.eu).
 * 3. Progressive disclosure: config form fields stay strictly hidden until preset picked or custom tapped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDnsResolverModal(
    onDismiss: () -> Unit,
    onSave: (DnsResolverNode) -> Unit
) {
    val palette = LocalDnsGuardPalette.current
    var formDisclosed by remember { mutableStateOf(false) }
    var presetDropdownExpanded by remember { mutableStateOf(false) }
    var selectedPreset by remember { mutableStateOf<DnsPresetEntry?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var nextDnsProfileId by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf(DnsProtocol.DOH) }
    var aiRole by remember { mutableStateOf("AdBlock & Trackers") }
    var preferredContext by remember { mutableStateOf("All Apps") }

    val groupedPresets = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        DnsPresetCatalog.items
            .filter {
                q.isEmpty() ||
                    it.displayName.lowercase().contains(q) ||
                    it.hostname.lowercase().contains(q) ||
                    it.group.lowercase().contains(q)
            }
            .groupBy { it.group }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Add DNS Resolver",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )

            // 1. STRICTLY AT TOP: + Add your custom DNS
            Button(
                onClick = {
                    selectedPreset = null
                    presetDropdownExpanded = false
                    formDisclosed = true
                    displayName = ""
                    endpoint = ""
                    nextDnsProfileId = ""
                    protocol = DnsProtocol.DOH
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_custom_dns_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Icon(Icons.Rounded.AddCircleOutline, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_custom_dns_cta), fontWeight = FontWeight.Bold)
            }

            // 2. Searchable Grouped Preset DNS Dropdown directly below
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("preset_dns_dropdown_trigger")
                    .clickable { presetDropdownExpanded = !presetDropdownExpanded },
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceElevated,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = palette.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        selectedPreset?.displayName ?: "Select from Preset DNS Catalog",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (presetDropdownExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle preset list",
                        tint = palette.textSecondary
                    )
                }
            }

            if (presetDropdownExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search AdGuard, Cloudflare, Quad9, Control D, NextDNS...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("preset_search_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.background,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        groupedPresets.forEach { (group, entries) ->
                            Text(
                                group.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                            entries.forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            selectedPreset = entry
                                            presetDropdownExpanded = false
                                            formDisclosed = true
                                            displayName = entry.displayName
                                            endpoint = entry.endpoint
                                            protocol = entry.protocol
                                            aiRole = entry.defaultRole
                                            preferredContext = entry.defaultContext
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(entry.accentHex).copy(alpha = 0.2f))
                                    ) {
                                        Text(
                                            entry.monogram,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(entry.accentHex),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.displayName, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                        Text(entry.hostname, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                    }
                                    Text(entry.protocol.label, style = MaterialTheme.typography.labelSmall, color = palette.primary)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Progressive Disclosure: ONLY shown after preset selection or "+ Add your custom DNS"
            if (formDisclosed) {
                HorizontalDivider(color = palette.border)

                if (selectedPreset?.requiresProfileId == true) {
                    OutlinedTextField(
                        value = nextDnsProfileId,
                        onValueChange = { id ->
                            nextDnsProfileId = id
                            val clean = id.trim().ifEmpty { "{profile}" }
                            endpoint = "https://dns.nextdns.io/$clean"
                        },
                        label = { Text("NextDNS Profile ID (live endpoint builder)") },
                        placeholder = { Text("e.g. a1b2c3") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("nextdns_profile_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dns_display_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Hostname / Endpoint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dns_endpoint_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Protocol", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DnsProtocol.entries.forEach { p ->
                        FilterChip(
                            selected = protocol == p,
                            onClick = { protocol = p },
                            label = { Text(p.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = aiRole,
                    onValueChange = { aiRole = it },
                    label = { Text("AI Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = preferredContext,
                    onValueChange = { preferredContext = it },
                    label = { Text("Preferred Context") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Button(
                    onClick = {
                        val nameClean = displayName.trim()
                        val epClean = endpoint.trim()
                        if (nameClean.isEmpty() || epClean.isEmpty()) return@Button
                        val host = epClean.removePrefix("https://").removePrefix("tls://").substringBefore("/")
                        val mono = selectedPreset?.monogram ?: nameClean.take(2).uppercase()
                        onSave(
                            DnsResolverNode(
                                id = "dns_${System.currentTimeMillis()}",
                                name = nameClean,
                                monogram = mono,
                                accentHex = selectedPreset?.accentHex ?: 0xFF00E5FF,
                                endpoint = epClean,
                                hostname = host,
                                protocol = protocol,
                                aiRole = aiRole.trim().ifEmpty { "Custom Policy" },
                                preferredContext = preferredContext.trim().ifEmpty { "All Apps" },
                                enabled = true,
                                pingMs = 19,
                                signalBars = 4
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_dns_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Save Resolver to Active Pool", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
