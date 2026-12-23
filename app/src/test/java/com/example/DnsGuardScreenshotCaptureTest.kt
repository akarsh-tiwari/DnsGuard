package com.example

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.lifecycle.ViewModelProvider
import com.example.model.AreaCondition
import com.example.model.RadioMode
import com.example.ui.theme.DnsGuardPalettes
import com.example.ui.theme.DnsGuardThemeId
import com.example.viewmodel.DnsGuardViewModel
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class DnsGuardScreenshotCaptureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun dumpStateSnapshot(
        outDir: File,
        filename: String,
        vm: DnsGuardViewModel,
        extraMeta: Map<String, Any> = emptyMap()
    ) {
        composeRule.waitForIdle()
        val st = vm.uiState.value
        val pal = DnsGuardPalettes.byId(st.themeId)

        val roots = composeRule.onAllNodes(isRoot()).fetchSemanticsNodes()
        assertTrue("Expected non-empty Compose root semantics for $filename", roots.isNotEmpty())

        val nodesJson = JSONArray()
        fun walk(node: SemanticsNode) {
            val b = node.boundsInRoot
            val texts = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
            val edit = node.config.getOrNull(SemanticsProperties.EditableText)?.text
            val tag = node.config.getOrNull(SemanticsProperties.TestTag)
            val selected = node.config.getOrNull(SemanticsProperties.Selected)
            val toggle = node.config.getOrNull(SemanticsProperties.ToggleableState)?.name
            val clickable = node.config.contains(SemanticsActions.OnClick)
            if (!texts.isNullOrEmpty() || !edit.isNullOrEmpty() || !tag.isNullOrEmpty()) {
                nodesJson.put(
                    JSONObject()
                        .put("tag", tag ?: "")
                        .put("text", texts ?: "")
                        .put("editable", edit ?: "")
                        .put("left", b.left)
                        .put("top", b.top)
                        .put("right", b.right)
                        .put("bottom", b.bottom)
                        .put("selected", selected ?: false)
                        .put("toggle", toggle ?: "")
                        .put("clickable", clickable)
                )
            }
            node.children.forEach { walk(it) }
        }
        roots.forEach { walk(it) }
        assertTrue("Expected verified interactive nodes for $filename", nodesJson.length() >= 5)

        fun hex(c: androidx.compose.ui.graphics.Color): String {
            val argb = (c.alpha * 255).toInt().shl(24) or
                (c.red * 255).toInt().shl(16) or
                (c.green * 255).toInt().shl(8) or
                (c.blue * 255).toInt()
            return String.format("#%08X", argb)
        }

        val json = JSONObject().apply {
            put("filename", filename)
            put("viewportWidth", 1080)
            put("viewportHeight", 2400)
            put("themeId", st.themeId.name)
            put("themeName", st.themeId.displayName)
            put("isDark", pal.isDark)
            put("palette", JSONObject().apply {
                put("background", hex(pal.background))
                put("surface", hex(pal.surface))
                put("surfaceElevated", hex(pal.surfaceElevated))
                put("primary", hex(pal.primary))
                put("secondary", hex(pal.secondary))
                put("tertiary", hex(pal.tertiary))
                put("danger", hex(pal.danger))
                put("warning", hex(pal.warning))
                put("success", hex(pal.success))
                put("textPrimary", hex(pal.textPrimary))
                put("textSecondary", hex(pal.textSecondary))
                put("border", hex(pal.border))
            })
            put("activeTab", st.activeTab.name)
            put("shieldArmed", st.shieldArmed)
            put("routingMode", st.routingMode.label)
            put("radioModePill", st.radioMode.pill)
            put("radioModeName", st.radioMode.name)
            put("areaCondition", st.areaCondition.label)
            put("isWeakSignal", st.isWeakSignal)
            put("weakNetworkAutoBoost", st.weakNetworkAutoBoost)
            put("rsrpDbm", st.rsrpDbm)
            put("activeBand", st.activeBand)
            put("avgPingMs", st.avgPingMs)
            put("blockedToday", st.blockedToday)
            put("activeDnsCount", st.activeDnsCount)
            put("autoSpeedTestEnabled", st.autoSpeedTestEnabled)
            put("speedInterval", st.speedInterval)
            put("speedDepth", st.speedDepth)
            put("speedTrigger", st.speedTrigger)
            put("speedMonthlyCap", st.speedMonthlyCap)
            put("wifiOnlyBurst", st.wifiOnlyBurst)
            put("gaugeMbps", st.gaugeMbps.toDouble())
            put("countdownSeconds", st.countdownSeconds)
            put("vpnServer", st.vpnServer)
            put("vpnProtocol", st.vpnProtocol)
            put("killSwitchEnabled", st.killSwitchEnabled)
            put("switchGuardEnabled", st.switchGuardEnabled)
            put("selectedNetworkId", st.selectedNetworkId)
            put("publicIpv4", st.publicIpv4)
            put("publicIpv6", st.publicIpv6)
            put("dailyCapMb", st.dailyCapMb.toDouble())
            put("hourlyUsageMb", JSONArray(st.hourlyUsageMb.map { it.toDouble() }))
            put("encryptedBackupOutput", st.encryptedBackupOutput)
            put("resolvers", JSONArray().apply {
                st.resolvers.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("name", r.name)
                        put("monogram", r.monogram)
                        put("accentHex", String.format("#%08X", r.accentHex))
                        put("endpoint", r.endpoint)
                        put("hostname", r.hostname)
                        put("protocol", r.protocol.label)
                        put("aiRole", r.aiRole)
                        put("preferredContext", r.preferredContext)
                        put("enabled", r.enabled)
                        put("pingMs", r.pingMs)
                        put("signalBars", r.signalBars)
                    })
                }
            })
            put("speedHistory", JSONArray().apply {
                st.speedHistory.forEach { h ->
                    put(JSONObject().apply {
                        put("timeLabel", h.timeLabel)
                        put("downloadMbps", h.downloadMbps.toDouble())
                        put("uploadMbps", h.uploadMbps.toDouble())
                        put("pingMs", h.pingMs)
                        put("network", h.network)
                    })
                }
            })
            put("networkSlots", JSONArray().apply {
                st.networkSlots.forEach { n ->
                    put(JSONObject().apply {
                        put("id", n.id)
                        put("title", n.title)
                        put("carrier", n.carrier)
                        put("radioBadge", n.radioBadge)
                        put("signalDbm", n.signalDbm)
                    })
                }
            })
            put("appUsages", JSONArray().apply {
                st.appUsages.forEach { a ->
                    put(JSONObject().apply {
                        put("packageName", a.packageName)
                        put("name", a.name)
                        put("usedMb", a.usedMb.toDouble())
                        put("colorHex", String.format("#%08X", a.colorHex))
                        put("priority", a.priority.name)
                        put("isUpiBanking", a.isUpiBanking)
                    })
                }
            })
            put("aiRules", JSONArray().apply {
                st.aiRules.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("naturalText", r.naturalText)
                        put("target", r.target)
                        put("action", r.action)
                        put("resolver", r.resolver)
                    })
                }
            })
            put("logs", JSONArray().apply {
                st.logs.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("timeLabel", l.timeLabel)
                        put("domain", l.domain)
                        put("resolver", l.resolver)
                        put("latencyMs", l.latencyMs)
                        put("category", l.category)
                        put("blocked", l.blocked)
                        put("aiScored", l.aiScored)
                        put("appName", l.appName)
                    })
                }
            })
            val metaObj = JSONObject()
            extraMeta.forEach { (k, v) -> metaObj.put(k, v) }
            put("extra", metaObj)
            put("verifiedNodeCount", nodesJson.length())
            put("semanticsNodes", nodesJson)
        }

        File(outDir, "${filename.removeSuffix(".png")}.json").writeText(json.toString(2))
    }

    @Test
    fun captureAllTwentyLiveUiStates() {
        val outDir = File("../build/screenshot_states").apply { mkdirs() }
        val vm = ViewModelProvider(composeRule.activity)[DnsGuardViewModel::class.java]

        // 01..05: Home across all 5 themes
        val homeShots = listOf(
            DnsGuardThemeId.TITANIUM to "01_home_titanium_active.png",
            DnsGuardThemeId.AURORA to "02_home_aurora_theme.png",
            DnsGuardThemeId.PORCELAIN to "03_home_porcelain_light.png",
            DnsGuardThemeId.TACTICAL to "04_home_tactical_theme.png",
            DnsGuardThemeId.VELVET_EMBER to "05_home_ember_theme.png",
        )
        for ((themeId, file) in homeShots) {
            composeRule.onNodeWithTag("theme_swatch_${themeId.name.lowercase()}").performClick()
            dumpStateSnapshot(outDir, file, vm)
        }

        // Reset to Titanium for remaining feature shots
        composeRule.onNodeWithTag("theme_swatch_titanium").performClick()

        // 06: Weak-signal boost banner on Home
        vm.setAreaCondition(AreaCondition.HIGH_PACKET_LOSS)
        dumpStateSnapshot(outDir, "06_home_weak_signal_boost.png", vm)
        vm.setAreaCondition(AreaCondition.CLEAR_SIGNAL)

        // 07: Pool parallel race
        composeRule.onNodeWithTag("nav_tab_pool").performClick()
        dumpStateSnapshot(outDir, "07_pool_parallel_race.png", vm)

        // 08: Add DNS Modal — Initial (+ Add your custom DNS strictly at top, fields hidden)
        composeRule.onNodeWithTag("open_add_dns_modal").performClick()
        dumpStateSnapshot(outDir, "08_add_dns_initial_custom_top.png", vm, mapOf("modalState" to "initial"))

        // 09: Add DNS Modal — Searchable grouped Preset DNS dropdown expanded
        composeRule.onNodeWithTag("preset_dns_dropdown_trigger").performClick()
        dumpStateSnapshot(outDir, "09_add_dns_preset_dropdown.png", vm, mapOf("modalState" to "dropdown_open"))

        // 10: Add DNS Modal — Preset selected (NextDNS) disclosing progressive fields
        composeRule.onNodeWithText("NextDNS").performClick()
        composeRule.onNodeWithTag("nextdns_profile_input").performTextInput("dg9f4k")
        dumpStateSnapshot(
            outDir,
            "10_add_dns_selected_fields.png",
            vm,
            mapOf("modalState" to "selected_fields", "selectedPreset" to "NextDNS", "profileId" to "dg9f4k")
        )
        composeRule.onNodeWithTag("save_dns_button").performClick()

        // 11: Boost — Weak-network Auto-Boost + Crowded Tower + App Priority Queue + Carrier Note
        composeRule.onNodeWithTag("nav_tab_boost").performClick()
        vm.setAreaCondition(AreaCondition.CROWDED_TOWER)
        dumpStateSnapshot(outDir, "11_boost_priority_queue.png", vm, mapOf("boostSection" to "priority_queue", "expandTowerNote" to true))

        // 12: Boost — Auto Speed Test Scheduler + Speedometer + Sparkline
        dumpStateSnapshot(outDir, "12_boost_auto_speedtest.png", vm, mapOf("boostSection" to "auto_speedtest"))

        // 13: Boost — Force 5G (NR_ONLY) Lock + VoNR safety warning at bottom
        vm.setRadioMode(RadioMode.NR_ONLY)
        dumpStateSnapshot(outDir, "13_boost_force_5g_lock.png", vm, mapOf("boostSection" to "force_5g"))

        // 14: Boost — Force LTE (LTE_ONLY) + expanded *#*#4636#*#* guide
        vm.setRadioMode(RadioMode.LTE_ONLY)
        dumpStateSnapshot(outDir, "14_boost_force_lte_guide.png", vm, mapOf("boostSection" to "force_lte_guide", "expandGuide" to true))
        vm.setRadioMode(RadioMode.AUTO)
        vm.setAreaCondition(AreaCondition.CLEAR_SIGNAL)

        // 15: Net — Built-in VPN Tunnel + Kill Switch + UPI Split Tunnel
        composeRule.onNodeWithTag("nav_tab_net").performClick()
        dumpStateSnapshot(outDir, "15_net_vpn_tunnel.png", vm, mapOf("netSection" to "vpn_tunnel"))

        // 16: Net — Dual-SIM & Wi-Fi cards + Public IPv4/IPv6
        dumpStateSnapshot(outDir, "16_net_dual_sim_ip.png", vm, mapOf("netSection" to "dual_sim_ip"))

        // 17: Net — Data Usage (daily cap + hourly bar + donut + per-app throttle)
        dumpStateSnapshot(outDir, "17_net_data_usage_charts.png", vm, mapOf("netSection" to "data_usage"))

        // 18: Logs — AI Rules (natural-language + structured dropdown builder)
        composeRule.onNodeWithTag("nav_tab_logs").performClick()
        vm.addNaturalLanguageRule("Block trackers and use Control D for gaming apps")
        dumpStateSnapshot(outDir, "18_logs_ai_rules.png", vm, mapOf("logsSegment" to 0))

        // 19: Logs — Live Stream (with Radio chip & AI fast-path probe)
        composeRule.onNodeWithTag("logs_segment_1").performClick()
        vm.setRadioMode(RadioMode.NR_LTE)
        vm.testScoreDomain("ads.doubleclick.net")
        dumpStateSnapshot(outDir, "19_logs_live_stream.png", vm, mapOf("logsSegment" to 1, "filter" to "All"))

        // 20: Logs — Tools (Theme Studio, Leak Test, Switch Guard, Encrypted AES-256-GCM Backup/Restore)
        composeRule.onNodeWithTag("logs_segment_2").performClick()
        vm.exportEncryptedBackup("DnsGuard#2026")
        dumpStateSnapshot(outDir, "20_logs_tools_backup_security.png", vm, mapOf("logsSegment" to 2))
    }
}
