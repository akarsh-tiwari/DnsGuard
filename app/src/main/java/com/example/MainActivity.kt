package com.example

import android.app.Activity
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.DnsTab
import com.example.ui.components.FloatingCapsuleBottomDock
import com.example.ui.screens.*
import com.example.ui.theme.DnsGuardPalettes
import com.example.ui.theme.DnsGuardTheme
import com.example.ui.theme.LocalDnsGuardPalette
import com.example.viewmodel.DnsGuardViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: DnsGuardViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            DnsGuardTheme(themeId = state.themeId) {
                DnsGuardRootShell(vm = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DnsGuardRootShell(vm: DnsGuardViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val palette = LocalDnsGuardPalette.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBannerMessage) {
        val msg = state.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearStatusBanner()
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.startVpnService()
        } else {
            vm.setShieldArmed(armed = true, vpnConsentGranted = false)
        }
    }

    val toggleShieldAction = {
        if (state.shieldArmed) {
            vm.stopVpnService()
        } else {
            val consentIntent = runCatching { VpnService.prepare(context) }.getOrNull()
            if (consentIntent != null) {
                vpnPermissionLauncher.launch(consentIntent)
            } else {
                vm.startVpnService()
            }
        }
    }

    BackHandler(enabled = state.activeTab != DnsTab.HOME) {
        vm.setTab(DnsTab.HOME)
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 86.dp)
            )
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.textPrimary
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "DnsGuard",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "v1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        DnsGuardPalettes.all.forEach { pal ->
                            val selected = pal.id == state.themeId
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .testTag("theme_swatch_${pal.id.name.lowercase()}")
                                    .clickable { vm.setTheme(pal.id) }
                                    .padding(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = pal.primary,
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) palette.textPrimary else Color.Transparent
                                    ),
                                    modifier = Modifier.size(20.dp)
                                ) {}
                            }
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .align(Alignment.TopCenter)
            ) {
                when (state.activeTab) {
                    DnsTab.HOME -> HomeScreen(
                        state = state,
                        onToggleShield = toggleShieldAction,
                        onQuickNavigate = vm::setTab,
                        onRaceAll = vm::raceAllResolvers
                    )
                    DnsTab.POOL -> PoolScreen(
                        state = state,
                        onSelectMode = vm::setRoutingMode,
                        onRaceAll = vm::raceAllResolvers,
                        onToggleResolver = vm::toggleResolver,
                        onAddResolver = vm::addResolver
                    )
                    DnsTab.BOOST -> BoostScreen(
                        state = state,
                        onToggleAutoBoost = vm::setWeakNetworkAutoBoost,
                        onSelectAreaCondition = vm::setAreaCondition,
                        onSetAppPriority = vm::setAppPriority,
                        onToggleSpeedScheduler = { vm.updateSpeedSettings(enabled = it) },
                        onUpdateSpeedParams = { interval, depth, trigger, cap, wifiOnly ->
                            vm.updateSpeedSettings(
                                interval = interval,
                                depth = depth,
                                trigger = trigger,
                                cap = cap,
                                wifiOnly = wifiOnly
                            )
                        },
                        onRunSpeedTest = vm::runSpeedTestNow,
                        onSelectRadioMode = vm::setRadioMode,
                        onNotify = vm::postNotice
                    )
                    DnsTab.NET -> NetScreen(
                        state = state,
                        onToggleShield = toggleShieldAction,
                        onToggleKillSwitch = vm::toggleKillSwitch,
                        onSelectVpnConfig = vm::setVpnConfig,
                        onSelectNetworkSlot = vm::selectNetworkSlot,
                        onRecheckIp = vm::refreshPublicIp,
                        onSetAppPriority = vm::setAppPriority,
                        onNotify = vm::postNotice
                    )
                    DnsTab.LOGS -> LogsScreen(
                        state = state,
                        onAddNlRule = vm::addNaturalLanguageRule,
                        onAddDropdownRule = vm::addDropdownRule,
                        onSaveByokKey = vm::saveByokGeminiKey,
                        onTestScoreDomain = vm::testScoreDomain,
                        onRunLeakTest = vm::runLeakTest,
                        onToggleSwitchGuard = vm::toggleSwitchGuard,
                        onExportEncryptedBackup = vm::exportEncryptedBackup,
                        onRestoreEncryptedBackup = vm::restoreEncryptedBackup,
                        onSelectTheme = vm::setTheme,
                        onResetData = vm::resetAllData,
                        onNotify = vm::postNotice
                    )
                }
            }

            FloatingCapsuleBottomDock(
                activeTab = state.activeTab,
                onSelect = vm::setTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
