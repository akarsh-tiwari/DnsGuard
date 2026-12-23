package com.example.model

import androidx.compose.ui.graphics.Color

enum class DnsTab(val label: String) {
    HOME("Home"),
    POOL("Pool"),
    BOOST("Boost"),
    NET("Net"),
    LOGS("Logs")
}

enum class RoutingMode(val label: String) {
    PARALLEL_RACE("Parallel Race"),
    AI_SPLIT_CONSENSUS("AI Split Consensus"),
    FAILOVER_CHAIN("Failover Chain")
}

enum class DnsProtocol(val label: String) {
    DOH("DoH"),
    DOT("DoT"),
    DOQ("DoQ"),
    UDP("UDP")
}

enum class RadioMode(val pill: String, val label: String) {
    AUTO("AUTO", "Auto"),
    NR_ONLY("NR ONLY", "Force 5G (NR_ONLY)"),
    LTE_ONLY("LTE ONLY", "Force LTE (LTE_ONLY)"),
    NR_LTE("5G/4G", "5G/4G Pref (NR_LTE)")
}

enum class AreaCondition(val label: String, val rsrpDbm: Int) {
    CLEAR_SIGNAL("Clear Signal", -86),
    CROWDED_TOWER("Crowded Tower", -107),
    HIGH_PACKET_LOSS("High Packet Loss", -115)
}

enum class AppPriorityMode { PRIORITY, THROTTLE }

data class DnsResolverNode(
    val id: String,
    val name: String,
    val monogram: String,
    val accentHex: Long,
    val endpoint: String,
    val hostname: String,
    val protocol: DnsProtocol,
    val aiRole: String,
    val preferredContext: String,
    val enabled: Boolean = true,
    val pingMs: Int = 20,
    val signalBars: Int = 4
) {
    val accentColor: Color get() = Color(accentHex)
}

data class DnsPresetEntry(
    val id: String,
    val group: String,
    val displayName: String,
    val monogram: String,
    val accentHex: Long,
    val hostname: String,
    val endpoint: String,
    val protocol: DnsProtocol,
    val defaultRole: String,
    val defaultContext: String,
    val requiresProfileId: Boolean = false
)

data class AiRoutingRule(
    val id: String,
    val naturalText: String,
    val target: String,
    val action: String,
    val resolver: String,
    val enabled: Boolean = true
)

data class DnsQueryLog(
    val id: String,
    val timeLabel: String,
    val domain: String,
    val resolver: String,
    val latencyMs: Int,
    val category: String,
    val blocked: Boolean,
    val aiScored: Boolean,
    val appName: String
)

data class SpeedTestRecord(
    val timeLabel: String,
    val downloadMbps: Float,
    val uploadMbps: Float,
    val pingMs: Int,
    val network: String
)

data class AppUsageItem(
    val packageName: String,
    val name: String,
    val usedMb: Float,
    val colorHex: Long,
    val priority: AppPriorityMode,
    val isUpiBanking: Boolean = false
)

data class NetworkSlotCard(
    val id: String,
    val title: String,
    val carrier: String,
    val radioBadge: String,
    val signalDbm: Int
)

/**
 * Curated Preset DNS Catalog — strictly excludes Mullvad public DNS and dns0.eu.
 */
object DnsPresetCatalog {
    val items: List<DnsPresetEntry> = listOf(
        DnsPresetEntry("adguard_dns", "Ad-Blocking & Privacy", "AdGuard DNS", "AG", 0xFF67B279, "dns.adguard-dns.com", "https://dns.adguard-dns.com/dns-query", DnsProtocol.DOH, "AdBlock & Trackers", "Browsers & Social"),
        DnsPresetEntry("adguard_family", "Ad-Blocking & Privacy", "AdGuard Family", "AF", 0xFF34D399, "family.adguard-dns.com", "https://family.adguard-dns.com/dns-query", DnsProtocol.DOH, "Family Safe", "All Apps"),
        DnsPresetEntry("controld_p2", "Ad-Blocking & Privacy", "Control D Free", "CD", 0xFF8B5CF6, "p2.freedns.controld.com", "https://freedns.controld.com/p2", DnsProtocol.DOH, "Malware & Ads", "All Apps"),
        DnsPresetEntry("controld_hagezi", "Ad-Blocking & Privacy", "Control D OISD / HaGeZi", "CH", 0xFFA855F7, "x-hagezi-pro.freedns.controld.com", "https://freedns.controld.com/x-hagezi-pro", DnsProtocol.DOH, "Strict OISD/HaGeZi", "Aggressive Filter"),
        DnsPresetEntry("nextdns", "Ad-Blocking & Privacy", "NextDNS", "NX", 0xFF3B82F6, "{profile}.dns.nextdns.io", "https://dns.nextdns.io/{profile}", DnsProtocol.DOH, "Custom Cloud Policy", "All Apps", requiresProfileId = true),
        DnsPresetEntry("rethinkdns", "Ad-Blocking & Privacy", "RethinkDNS", "RD", 0xFFEC4899, "max.rethinkdns.com", "https://max.rethinkdns.com/dns-query", DnsProtocol.DOH, "On-Device + Cloud", "All Apps"),
        DnsPresetEntry("dns4eu", "Ad-Blocking & Privacy", "DNS4EU", "EU", 0xFF2563EB, "noads.joindns4.eu", "https://noads.joindns4.eu/dns-query", DnsProtocol.DOH, "EU Privacy & AdBlock", "Browsers"),
        DnsPresetEntry("cloudflare_1111", "Speed & Anycast", "Cloudflare 1.1.1.1", "CF", 0xFFF97316, "one.one.one.one", "https://cloudflare-dns.com/dns-query", DnsProtocol.DOH, "Ultra-Low Latency", "Gaming & Video"),
        DnsPresetEntry("google_dns", "Speed & Anycast", "Google Public DNS", "GG", 0xFF0EA5E9, "dns.google", "https://dns.google/dns-query", DnsProtocol.DOH, "Global Fallback", "Failover"),
        DnsPresetEntry("dnssb", "Speed & Anycast", "DNS.SB", "SB", 0xFF14B8A6, "dot.sb", "https://doh.dns.sb/dns-query", DnsProtocol.DOT, "Zero-Log Fast", "Mobile 5G"),
        DnsPresetEntry("cloudflare_sec", "Security & Family", "Cloudflare Security", "CS", 0xFFFB923C, "security.cloudflare-dns.com", "https://security.cloudflare-dns.com/dns-query", DnsProtocol.DOH, "Malware Guard", "All Apps"),
        DnsPresetEntry("quad9", "Security & Family", "Quad9", "Q9", 0xFF06B6D4, "dns.quad9.net", "https://dns.quad9.net:5053/dns-query", DnsProtocol.DOH, "UPI & Banking Security", "Finance & UPI"),
        DnsPresetEntry("cleanbrowsing_sec", "Security & Family", "CleanBrowsing Security", "CB", 0xFF10B981, "security-filter-dns.cleanbrowsing.org", "https://doh.cleanbrowsing.org/doh/security-filter/", DnsProtocol.DOH, "Phishing & Malware", "All Apps"),
        DnsPresetEntry("cleanbrowsing_fam", "Security & Family", "CleanBrowsing Family", "FM", 0xFF22C55E, "family-filter-dns.cleanbrowsing.org", "https://doh.cleanbrowsing.org/doh/family-filter/", DnsProtocol.DOH, "Family Safe Search", "Family Devices")
    )
}
