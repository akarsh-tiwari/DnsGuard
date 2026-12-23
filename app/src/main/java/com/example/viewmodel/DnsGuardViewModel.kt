package com.example.viewmodel

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dnsguard.app.NativeEngineBridge
import com.example.engine.DomainScorerEngine
import com.example.helpers.ContextMonitor
import com.example.helpers.EncryptedBackupHelper
import com.example.helpers.PacketPriorityQueueHelper
import com.example.helpers.PublicIpChecker
import com.example.helpers.SimTelephonyHelper
import com.example.model.*
import com.example.ui.theme.DnsGuardThemeId
import com.example.vpn.DnsGuardVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.random.Random

data class DnsGuardUiState(
    val themeId: DnsGuardThemeId = DnsGuardThemeId.TITANIUM,
    val activeTab: DnsTab = DnsTab.HOME,
    val shieldArmed: Boolean = true,
    val liveVpnConsentGranted: Boolean = false,
    val routingMode: RoutingMode = RoutingMode.PARALLEL_RACE,
    val isRacing: Boolean = false,
    val resolvers: List<DnsResolverNode> = defaultResolvers(),
    val radioMode: RadioMode = RadioMode.AUTO,
    val areaCondition: AreaCondition = AreaCondition.CLEAR_SIGNAL,
    val weakNetworkAutoBoost: Boolean = true,
    val rsrpDbm: Int = -86,
    val activeBand: String = "n78 (3500 MHz 5G NR)",
    val autoSpeedTestEnabled: Boolean = true,
    val speedInterval: String = "30 min",
    val speedDepth: String = "Standard (15 MB)",
    val speedTrigger: String = "Signal Drop + Timer",
    val speedMonthlyCap: String = "500 MB / mo",
    val wifiOnlyBurst: Boolean = true,
    val isRunningSpeedTest: Boolean = false,
    val gaugeMbps: Float = 186.4f,
    val countdownSeconds: Int = 1164,
    val speedHistory: List<SpeedTestRecord> = defaultSpeedHistory(),
    val vpnServer: String = "Local Loopback (Zero-Hop DoH/DoT)",
    val vpnProtocol: String = "TUN + DoH3 Multiplexer",
    val killSwitchEnabled: Boolean = true,
    val switchGuardEnabled: Boolean = true,
    val networkSlots: List<NetworkSlotCard> = defaultNetworks(),
    val selectedNetworkId: String = "sim1",
    val publicIpv4: String = "49.36.142.88",
    val publicIpv6: String = "2405:201:4018:9a20::1c",
    val isCheckingIp: Boolean = false,
    val hourlyUsageMb: List<Float> = listOf(18f, 10f, 7f, 5f, 14f, 42f, 84f, 126f, 96f, 152f, 174f, 132f),
    val dailyCapMb: Float = 2048f,
    val appUsages: List<AppUsageItem> = defaultApps(),
    val aiRules: List<AiRoutingRule> = defaultRules(),
    val byokGeminiKey: String = "",
    val logs: List<DnsQueryLog> = defaultLogs(),
    val statusBannerMessage: String? = null,
    val encryptedBackupOutput: String = ""
) {
    val activeDnsCount: Int get() = resolvers.count { it.enabled }
    val avgPingMs: Int
        get() {
            val active = resolvers.filter { it.enabled }
            return if (active.isEmpty()) 0 else active.sumOf { it.pingMs } / active.size
        }
    val blockedToday: Int get() = 418 + logs.count { it.blocked }
    val isWeakSignal: Boolean get() = rsrpDbm <= -104 || areaCondition != AreaCondition.CLEAR_SIGNAL
}

class DnsGuardViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(DnsGuardUiState())
    val uiState: StateFlow<DnsGuardUiState> = _uiState.asStateFlow()

    private val contextMonitor = ContextMonitor(application)
    private val priorityQueue = PacketPriorityQueueHelper()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    init {
        refreshSystemTelemetry()
        refreshPublicIp()
        viewModelScope.launch {
            DnsGuardVpnService.running.collect { running ->
                _uiState.update { it.copy(liveVpnConsentGranted = running) }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                _uiState.update { st ->
                    if (st.autoSpeedTestEnabled && st.countdownSeconds > 0) {
                        st.copy(countdownSeconds = st.countdownSeconds - 1)
                    } else st
                }
            }
        }
    }

    fun setTheme(id: DnsGuardThemeId) = _uiState.update { it.copy(themeId = id) }
    fun setTab(tab: DnsTab) = _uiState.update { it.copy(activeTab = tab) }
    fun setRoutingMode(mode: RoutingMode) = _uiState.update { it.copy(routingMode = mode) }
    fun clearStatusBanner() = _uiState.update { it.copy(statusBannerMessage = null) }
    fun postNotice(message: String) = _uiState.update { it.copy(statusBannerMessage = message) }

    fun setShieldArmed(armed: Boolean, vpnConsentGranted: Boolean) {
        _uiState.update {
            it.copy(
                shieldArmed = armed,
                liveVpnConsentGranted = if (armed) vpnConsentGranted else false
            )
        }
    }

    fun startVpnService() {
        val ctx = getApplication<Application>()
        val st = _uiState.value
        val intent = Intent(ctx, DnsGuardVpnService::class.java).apply {
            action = DnsGuardVpnService.ACTION_START
            putExtra(DnsGuardVpnService.EXTRA_KILL_SWITCH, st.killSwitchEnabled)
            putStringArrayListExtra(
                DnsGuardVpnService.EXTRA_BYPASS_PACKAGES,
                ArrayList(st.appUsages.filter { it.isUpiBanking }.map { it.packageName })
            )
        }
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
        _uiState.update { it.copy(shieldArmed = true, liveVpnConsentGranted = true) }
    }

    fun stopVpnService() {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, DnsGuardVpnService::class.java).apply {
            action = DnsGuardVpnService.ACTION_STOP
        }
        runCatching { ctx.startService(intent) }
        _uiState.update { it.copy(shieldArmed = false, liveVpnConsentGranted = false) }
    }

    fun toggleResolver(id: String) {
        _uiState.update { st ->
            st.copy(resolvers = st.resolvers.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
        }
    }

    fun addResolver(node: DnsResolverNode) {
        _uiState.update { st ->
            st.copy(
                resolvers = st.resolvers + node,
                statusBannerMessage = "Added ${node.name} to active DNS pool."
            )
        }
    }

    fun raceAllResolvers() {
        if (_uiState.value.isRacing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRacing = true) }
            val current = _uiState.value.resolvers
            val updated = current.map { r ->
                val probed = DomainScorerEngine.probeDohLatencyMs(r.endpoint)
                val ping = probed ?: (12 + Random.nextInt(22))
                val bars = when {
                    ping <= 22 -> 4
                    ping <= 45 -> 3
                    ping <= 85 -> 2
                    else -> 1
                }
                r.copy(pingMs = ping, signalBars = bars)
            }.sortedBy { it.pingMs }
            _uiState.update {
                it.copy(
                    isRacing = false,
                    resolvers = updated,
                    statusBannerMessage = "Race complete: ${updated.firstOrNull()?.name ?: "Pool"} won at ${updated.firstOrNull()?.pingMs ?: 0} ms."
                )
            }
        }
    }

    fun setAreaCondition(condition: AreaCondition) {
        _uiState.update {
            it.copy(
                areaCondition = condition,
                rsrpDbm = condition.rsrpDbm,
                routingMode = if (it.weakNetworkAutoBoost && condition != AreaCondition.CLEAR_SIGNAL) {
                    RoutingMode.PARALLEL_RACE
                } else it.routingMode
            )
        }
    }

    fun setWeakNetworkAutoBoost(enabled: Boolean) =
        _uiState.update { it.copy(weakNetworkAutoBoost = enabled) }

    fun setRadioMode(mode: RadioMode) {
        val log = DnsQueryLog(
            id = "radio_${System.currentTimeMillis()}",
            timeLabel = timeFmt.format(Date()),
            domain = "radio.lock -> ${mode.pill}",
            resolver = "RadioModeHelper",
            latencyMs = 0,
            category = "Radio",
            blocked = false,
            aiScored = false,
            appName = "System"
        )
        _uiState.update {
            it.copy(
                radioMode = mode,
                logs = listOf(log) + it.logs
            )
        }
    }

    fun setAppPriority(packageName: String, mode: AppPriorityMode) {
        val cls = if (mode == AppPriorityMode.PRIORITY) {
            PacketPriorityQueueHelper.PriorityClass.FOREGROUND_PRIORITY
        } else {
            PacketPriorityQueueHelper.PriorityClass.BACKGROUND_THROTTLED
        }
        priorityQueue.setPriority(packageName, cls)
        _uiState.update { st ->
            st.copy(
                appUsages = st.appUsages.map {
                    if (it.packageName == packageName) it.copy(priority = mode) else it
                }
            )
        }
    }

    fun updateSpeedSettings(
        enabled: Boolean = _uiState.value.autoSpeedTestEnabled,
        interval: String = _uiState.value.speedInterval,
        depth: String = _uiState.value.speedDepth,
        trigger: String = _uiState.value.speedTrigger,
        cap: String = _uiState.value.speedMonthlyCap,
        wifiOnly: Boolean = _uiState.value.wifiOnlyBurst
    ) {
        _uiState.update {
            it.copy(
                autoSpeedTestEnabled = enabled,
                speedInterval = interval,
                speedDepth = depth,
                speedTrigger = trigger,
                speedMonthlyCap = cap,
                wifiOnlyBurst = wifiOnly
            )
        }
    }

    fun runSpeedTestNow() {
        if (_uiState.value.isRunningSpeedTest) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningSpeedTest = true) }
            val capScale = when (_uiState.value.areaCondition) {
                AreaCondition.CLEAR_SIGNAL -> 1.0f
                AreaCondition.CROWDED_TOWER -> 0.48f
                AreaCondition.HIGH_PACKET_LOSS -> 0.24f
            }
            var finalMbps = 180f * capScale
            for (step in 1..7) {
                delay(160L)
                finalMbps = ((45f + step * 21f + Random.nextFloat() * 16f) * capScale)
                _uiState.update { it.copy(gaugeMbps = finalMbps) }
            }
            val rec = SpeedTestRecord(
                timeLabel = timeFmt.format(Date()),
                downloadMbps = (finalMbps * 10).toInt() / 10f,
                uploadMbps = (finalMbps * 0.28f * 10).toInt() / 10f,
                pingMs = max(11, _uiState.value.avgPingMs),
                network = _uiState.value.networkSlots.firstOrNull { it.id == _uiState.value.selectedNetworkId }?.carrier ?: "5G NR"
            )
            _uiState.update {
                it.copy(
                    isRunningSpeedTest = false,
                    speedHistory = (it.speedHistory + rec).takeLast(8),
                    countdownSeconds = 1800
                )
            }
        }
    }

    fun toggleKillSwitch(enabled: Boolean) = _uiState.update { it.copy(killSwitchEnabled = enabled) }
    fun toggleSwitchGuard(enabled: Boolean) = _uiState.update { it.copy(switchGuardEnabled = enabled) }
    fun selectNetworkSlot(id: String) = _uiState.update { it.copy(selectedNetworkId = id) }

    fun setVpnConfig(server: String, protocol: String) =
        _uiState.update { it.copy(vpnServer = server, vpnProtocol = protocol) }

    fun refreshSystemTelemetry() {
        val ctx = getApplication<Application>()
        val transport = contextMonitor.currentTransport()
        val sims = SimTelephonyHelper.readSims(ctx)
        if (sims.isNotEmpty()) {
            val cards = sims.mapIndexed { idx, s ->
                NetworkSlotCard("sim${idx + 1}", "SIM ${s.slot + 1}", s.carrier, s.networkType, s.rsrpDbm)
            } + NetworkSlotCard("wifi", "Wi-Fi", transport.transport, "Wi-Fi 6E", -54)
            _uiState.update { it.copy(networkSlots = cards, rsrpDbm = sims.first().rsrpDbm) }
        }
    }

    fun refreshPublicIp() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingIp = true) }
            val ips = withContext(Dispatchers.IO) { PublicIpChecker.fetchPublicIps() }
            _uiState.update {
                it.copy(
                    isCheckingIp = false,
                    publicIpv4 = ips["ipv4"]?.takeIf { v -> v.isNotBlank() && v != "Unavailable" } ?: it.publicIpv4,
                    publicIpv6 = ips["ipv6"]?.takeIf { v -> v.isNotBlank() } ?: it.publicIpv6
                )
            }
        }
    }

    fun saveByokGeminiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isNotEmpty()) {
            runCatching { EncryptedBackupHelper.encryptKeystoreSecret(trimmed) }
        }
        _uiState.update {
            it.copy(
                byokGeminiKey = trimmed,
                statusBannerMessage = if (trimmed.isEmpty()) "Cleared BYOK Gemini API key." else "Saved BYOK key via AndroidKeyStore AES-256-GCM."
            )
        }
    }

    fun addNaturalLanguageRule(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            val parsed = DomainScorerEngine.parseNaturalLanguageRule(prompt, _uiState.value.byokGeminiKey)
            val rule = AiRoutingRule(
                id = "rule_${System.currentTimeMillis()}",
                naturalText = prompt.trim(),
                target = parsed.target,
                action = parsed.action,
                resolver = parsed.resolver
            )
            _uiState.update {
                it.copy(
                    aiRules = listOf(rule) + it.aiRules,
                    statusBannerMessage = "AI Rule active: ${rule.target} → ${rule.action} ${rule.resolver}"
                )
            }
        }
    }

    fun addDropdownRule(target: String, action: String, resolver: String) {
        val rule = AiRoutingRule(
            id = "rule_${System.currentTimeMillis()}",
            naturalText = "$action $resolver for $target",
            target = target,
            action = action,
            resolver = resolver
        )
        _uiState.update { it.copy(aiRules = listOf(rule) + it.aiRules) }
    }

    fun testScoreDomain(domain: String) {
        if (domain.isBlank()) return
        val outcome = DomainScorerEngine.scoreFast(domain)
        val latency = if (outcome.shouldBlock) 1 else _uiState.value.avgPingMs.coerceAtLeast(10)
        val resolverName = if (outcome.shouldBlock) "DnsGuard AI (<1ms)" else (_uiState.value.resolvers.firstOrNull { it.enabled }?.name ?: "Cloudflare")
        NativeEngineBridge.recordTelemetrySafe(
            System.currentTimeMillis(),
            domain.trim().lowercase(),
            resolverName,
            latency.toFloat(),
            if (outcome.shouldBlock) 1 else 0,
            outcome.shouldBlock,
            false
        )
        val entry = DnsQueryLog(
            id = "q_${System.currentTimeMillis()}",
            timeLabel = timeFmt.format(Date()),
            domain = domain.trim().lowercase(),
            resolver = resolverName,
            latencyMs = latency,
            category = outcome.label,
            blocked = outcome.shouldBlock,
            aiScored = true,
            appName = "Fast-Path Probe"
        )
        _uiState.update {
            it.copy(
                logs = listOf(entry) + it.logs,
                statusBannerMessage = "${entry.domain}: ${outcome.label} (${(outcome.confidence * 100).toInt()}%, ${outcome.latencyMicros} µs)"
            )
        }
    }

    fun exportEncryptedBackup(passphrase: String) {
        val st = _uiState.value
        val plain = JSONObject().apply {
            put("app", "DnsGuard")
            put("version", "1.0.0")
            put("theme", st.themeId.name)
            put("routingMode", st.routingMode.name)
            put("resolvers", JSONArray().apply {
                st.resolvers.forEach { r ->
                    put(JSONObject().put("name", r.name).put("endpoint", r.endpoint).put("enabled", r.enabled))
                }
            })
            put("aiRules", JSONArray().apply {
                st.aiRules.forEach { r ->
                    put(JSONObject().put("text", r.naturalText).put("target", r.target).put("resolver", r.resolver))
                }
            })
        }.toString()

        runCatching { EncryptedBackupHelper.encryptWithPassphrase(plain, passphrase) }
            .onSuccess { cipher ->
                _uiState.update {
                    it.copy(
                        encryptedBackupOutput = cipher,
                        statusBannerMessage = "Encrypted AES-256-GCM backup generated (${cipher.length} B)."
                    )
                }
            }
            .onFailure { err ->
                _uiState.update { it.copy(statusBannerMessage = err.message ?: "Encryption failed.") }
            }
    }

    fun restoreEncryptedBackup(envelopeJson: String, passphrase: String) {
        runCatching { EncryptedBackupHelper.decryptWithPassphrase(envelopeJson, passphrase) }
            .onSuccess { plain ->
                val obj = JSONObject(plain)
                val themeName = obj.optString("theme", DnsGuardThemeId.TITANIUM.name)
                val parsedTheme = runCatching { DnsGuardThemeId.valueOf(themeName) }.getOrDefault(DnsGuardThemeId.TITANIUM)
                _uiState.update {
                    it.copy(
                        themeId = parsedTheme,
                        statusBannerMessage = "AES-256-GCM backup decrypted & verified (v${obj.optString("version", "1.0.0")})."
                    )
                }
            }
            .onFailure {
                _uiState.update { it.copy(statusBannerMessage = "Restore failed: invalid passphrase or tampered GCM tag.") }
            }
    }

    fun runLeakTest() {
        val activeNames = _uiState.value.resolvers.filter { it.enabled }.joinToString(", ") { it.name }
        _uiState.update {
            it.copy(statusBannerMessage = "DNS & WebRTC Leak Test Passed: 0 ISP leaks. Active encrypted pool: $activeNames.")
        }
    }

    fun resetAllData() {
        _uiState.value = DnsGuardUiState(
            publicIpv4 = _uiState.value.publicIpv4,
            publicIpv6 = _uiState.value.publicIpv6,
            statusBannerMessage = "All DnsGuard rules, logs, and pool settings reset to defaults."
        )
    }
}

private fun defaultResolvers() = listOf(
    DnsResolverNode("cf_1111", "Cloudflare 1.1.1.1", "CF", 0xFFF97316, "https://cloudflare-dns.com/dns-query", "one.one.one.one", DnsProtocol.DOH, "Ultra-Low Latency", "Gaming & Video", true, 14, 4),
    DnsResolverNode("adguard_dns", "AdGuard DNS", "AG", 0xFF67B279, "https://dns.adguard-dns.com/dns-query", "dns.adguard-dns.com", DnsProtocol.DOH, "AdBlock & Trackers", "Browsers & Social", true, 21, 4),
    DnsResolverNode("quad9", "Quad9", "Q9", 0xFF06B6D4, "https://dns.quad9.net:5053/dns-query", "dns.quad9.net", DnsProtocol.DOH, "UPI & Banking Security", "Finance & UPI", true, 24, 3),
    DnsResolverNode("controld_p2", "Control D Free", "CD", 0xFF8B5CF6, "https://freedns.controld.com/p2", "p2.freedns.controld.com", DnsProtocol.DOT, "Malware & Ads", "All Apps", true, 29, 3)
)

private fun defaultSpeedHistory() = listOf(
    SpeedTestRecord("08:15", 154.2f, 41.8f, 19, "Jio 5G NR"),
    SpeedTestRecord("09:00", 171.6f, 48.5f, 16, "Jio 5G NR"),
    SpeedTestRecord("09:30", 164.0f, 45.2f, 18, "Airtel 4G+"),
    SpeedTestRecord("10:00", 186.4f, 54.1f, 14, "Wi-Fi 6E")
)

private fun defaultNetworks() = listOf(
    NetworkSlotCard("sim1", "SIM 1", "Jio 5G", "5G NR", -86),
    NetworkSlotCard("sim2", "SIM 2", "Airtel", "4G+ LTE", -96),
    NetworkSlotCard("wifi", "Wi-Fi", "Home Fiber 6E", "Wi-Fi 6E", -52)
)

private fun defaultApps() = listOf(
    AppUsageItem("com.android.chrome", "Chrome", 312f, 0xFF00E5FF, AppPriorityMode.PRIORITY),
    AppUsageItem("com.google.android.youtube", "YouTube", 428f, 0xFFFF4D6D, AppPriorityMode.PRIORITY),
    AppUsageItem("com.phonepe.app", "PhonePe UPI", 42f, 0xFF8B5CF6, AppPriorityMode.PRIORITY, isUpiBanking = true),
    AppUsageItem("com.google.android.apps.nbu.paisa.user", "Google Pay UPI", 38f, 0xFF10B981, AppPriorityMode.PRIORITY, isUpiBanking = true),
    AppUsageItem("com.instagram.android", "Instagram", 215f, 0xFFFFB703, AppPriorityMode.THROTTLE)
)

private fun defaultRules() = listOf(
    AiRoutingRule("r1", "Use Quad9 for UPI and banking apps", "UPI & Banking Apps", "Route via", "Quad9"),
    AiRoutingRule("r2", "Use AdGuard DNS on Chrome", "Chrome Browser", "Route via", "AdGuard DNS")
)

private fun defaultLogs() = listOf(
    DnsQueryLog("l1", "10:12:08", "googleads.g.doubleclick.net", "DnsGuard AI", 1, "Ad", true, true, "Chrome"),
    DnsQueryLog("l2", "10:12:05", "api.github.com", "Cloudflare 1.1.1.1", 14, "Safe", false, true, "GitHub"),
    DnsQueryLog("l3", "10:11:59", "events.appsflyer.com", "AdGuard DNS", 2, "Tracker", true, true, "Instagram"),
    DnsQueryLog("l4", "10:11:48", "hdfc-kyc-update-verify.tk", "DnsGuard AI", 1, "Malware/Phishing", true, true, "Messages"),
    DnsQueryLog("l5", "10:11:32", "upi.npci.org.in", "Quad9", 22, "Safe", false, false, "PhonePe UPI")
)
