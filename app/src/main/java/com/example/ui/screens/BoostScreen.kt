package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.helpers.RadioModeHelper
import com.example.model.AppPriorityMode
import com.example.model.AreaCondition
import com.example.model.RadioMode
import com.example.ui.components.SparklineChart
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.LocalDnsGuardPalette
import com.example.viewmodel.DnsGuardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoostScreen(
    state: DnsGuardUiState,
    onToggleAutoBoost: (Boolean) -> Unit,
    onSelectAreaCondition: (AreaCondition) -> Unit,
    onSetAppPriority: (String, AppPriorityMode) -> Unit,
    onToggleSpeedScheduler: (Boolean) -> Unit,
    onUpdateSpeedParams: (String, String, String, String, Boolean) -> Unit,
    onRunSpeedTest: () -> Unit,
    onSelectRadioMode: (RadioMode) -> Unit,
    onNotify: (String) -> Unit
) {
    val palette = LocalDnsGuardPalette.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var expandTowerNote by remember { mutableStateOf(false) }
    var expandPhoneInfoGuide by remember { mutableStateOf(false) }

    val countdownText = remember(state.countdownSeconds) {
        val m = (state.countdownSeconds / 60).toString().padStart(2, '0')
        val s = (state.countdownSeconds % 60).toString().padStart(2, '0')
        "$m:$s"
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Weak-Network Auto-Boost & Area Condition Simulator
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Weak-Network Auto-Boost", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text("RSRP ${state.rsrpDbm} dBm • Auto parallel race on drops", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(checked = state.weakNetworkAutoBoost, onCheckedChange = onToggleAutoBoost)
                    }
                    Text("Area Network Condition Monitor / Simulator", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AreaCondition.entries.forEach { cond ->
                            FilterChip(
                                selected = state.areaCondition == cond,
                                onClick = { onSelectAreaCondition(cond) },
                                label = { Text(cond.label) },
                                modifier = Modifier.testTag("area_cond_${cond.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 2. On-Device App Priority Queue + Honest Carrier Note
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("On-Device App Priority Queue", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    state.appUsages.forEach { app ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.name, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                Text(
                                    if (app.priority == AppPriorityMode.PRIORITY) "Foreground priority DNS queue" else "Background socket pacing",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            SingleChoiceSegmentedButtonRow {
                                SegmentedButton(
                                    selected = app.priority == AppPriorityMode.PRIORITY,
                                    onClick = { onSetAppPriority(app.packageName, AppPriorityMode.PRIORITY) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                                ) { Text("Priority") }
                                SegmentedButton(
                                    selected = app.priority == AppPriorityMode.THROTTLE,
                                    onClick = { onSetAppPriority(app.packageName, AppPriorityMode.THROTTLE) },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                                ) { Text("Throttle") }
                            }
                        }
                    }
                    HorizontalDivider(color = palette.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { expandTowerNote = !expandTowerNote },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.warning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Honest Carrier Tower Limits & Home Wi-Fi QoS/SQM Tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warning,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            if (expandTowerNote) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle note",
                            tint = palette.warning
                        )
                    }
                    if (expandTowerNote) {
                        Text(
                            "No Android app can override cellular tower QCI/5QI scheduling at the carrier base station. DnsGuard optimizes on-device DNS queue priority and throttles noisy background apps locally. Home Wi-Fi Tip: enable SQM (CAKE / fq_codel) QoS on your router to eliminate bufferbloat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        // 3. Auto Speed Test Scheduler
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto Speed Test Scheduler", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Switch(checked = state.autoSpeedTestEnabled, onCheckedChange = onToggleSpeedScheduler)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactCycleDropdown(
                            label = "Interval",
                            value = state.speedInterval,
                            options = listOf("15 min", "30 min", "1 hr", "3 hr"),
                            onPick = { onUpdateSpeedParams(it, state.speedDepth, state.speedTrigger, state.speedMonthlyCap, state.wifiOnlyBurst) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactCycleDropdown(
                            label = "Depth",
                            value = state.speedDepth,
                            options = listOf("Quick (5 MB)", "Standard (15 MB)", "Deep (40 MB)"),
                            onPick = { onUpdateSpeedParams(state.speedInterval, it, state.speedTrigger, state.speedMonthlyCap, state.wifiOnlyBurst) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        CompactCycleDropdown(
                            label = "Trigger",
                            value = state.speedTrigger,
                            options = listOf("Signal Drop + Timer", "Timer Only", "Wi-Fi Handover"),
                            onPick = { onUpdateSpeedParams(state.speedInterval, state.speedDepth, it, state.speedMonthlyCap, state.wifiOnlyBurst) },
                            modifier = Modifier.weight(1f)
                        )
                        CompactCycleDropdown(
                            label = "Monthly Cap",
                            value = state.speedMonthlyCap,
                            options = listOf("250 MB / mo", "500 MB / mo", "1 GB / mo"),
                            onPick = { onUpdateSpeedParams(state.speedInterval, state.speedDepth, state.speedTrigger, it, state.wifiOnlyBurst) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Wi-Fi-only burst tests", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary, modifier = Modifier.weight(1f))
                        Switch(
                            checked = state.wifiOnlyBurst,
                            onCheckedChange = { onUpdateSpeedParams(state.speedInterval, state.speedDepth, state.speedTrigger, state.speedMonthlyCap, it) }
                        )
                    }

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        SpeedometerGauge(mbps = state.gaugeMbps, isRunning = state.isRunningSpeedTest)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = onRunSpeedTest,
                            enabled = !state.isRunningSpeedTest,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("run_speed_test_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isRunningSpeedTest) "Testing..." else stringResource(R.string.run_speed_test_cta))
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surfaceElevated,
                            border = BorderStroke(1.dp, palette.border)
                        ) {
                            Text(
                                "Next $countdownText",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                            )
                        }
                    }

                    SparklineChart(values = state.speedHistory.map { it.downloadMbps })

                    state.speedHistory.reversed().take(3).forEach { h ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("${h.timeLabel} • ${h.network}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, modifier = Modifier.weight(1f))
                            Text(
                                "↓ ${h.downloadMbps}  ↑ ${h.uploadMbps} Mbps  ${h.pingMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // 4. AT THE BOTTOM OF BOOST TAB: Force 5G / Force LTE (Radio Mode Lock)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("force_radio_mode_card")
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CellTower, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Force 5G / Force LTE (Radio Mode Lock)", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RadioMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.radioMode == mode,
                                onClick = { onSelectRadioMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("radio_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Band: ${state.activeBand} • RSRP: ${state.rsrpDbm} dBm",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                            Text(
                                if (state.radioMode == RadioMode.NR_ONLY || state.radioMode == RadioMode.LTE_ONLY)
                                    "Strict Fallback-Blocked Indicator: ACTIVE (${state.radioMode.pill})"
                                else
                                    "Automatic carrier band handoff permitted",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary
                            )
                        }
                    }

                    if (state.radioMode == RadioMode.NR_ONLY) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.danger.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "No-5G Safety Warning & VoNR Call Alert",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.danger
                                )
                                Text(
                                    "Forcing NR_ONLY blocks LTE fallback. Voice calls require carrier VoNR (Voice over 5G NR); otherwise incoming/outgoing calls will not ring.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary
                                )
                                OutlinedButton(
                                    onClick = { onSelectRadioMode(RadioMode.AUTO) },
                                    modifier = Modifier.height(48.dp).testTag("switch_back_auto_button")
                                ) {
                                    Text(stringResource(R.string.switch_back_auto_cta))
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val outcome = RadioModeHelper.openPhoneRadioInfo(context)
                            onNotify(outcome.message)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_phone_info_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Dialpad, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.open_phone_info_cta))
                    }

                    TextButton(
                        onClick = { expandPhoneInfoGuide = !expandPhoneInfoGuide },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(if (expandPhoneInfoGuide) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Copyable Step-by-Step Guide (*#*#4636#*#*)")
                    }

                    if (expandPhoneInfoGuide) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.background,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "1. Tap Open Phone Info above or dial *#*#4636#*#* in Phone.\n" +
                                        "2. Choose 'Phone Information' and select your active SIM index.\n" +
                                        "3. Under 'Set Preferred Network Type', select NR only / LTE only / NR/LTE.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString("*#*#4636#*#*"))
                                        onNotify("Copied *#*#4636#*#* to clipboard.")
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy *#*#4636#*#*")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactCycleDropdown(
    label: String,
    value: String,
    options: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDnsGuardPalette.current
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { expanded = true }
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(value, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        onPick(opt)
                        expanded = false
                    }
                )
            }
        }
    }
}
