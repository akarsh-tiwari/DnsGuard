import 'package:flutter/material.dart';

enum RoutingMode { parallelRace, aiSplitConsensus, failoverChain }

enum DnsProtocol { doh, dot, doq, udp }

enum RadioMode { auto, nrOnly, lteOnly, nrLte }

enum AreaNetworkCondition { clearSignal, crowdedTower, highPacketLoss }

enum AppPriorityState { priority, standard, throttled }

class DnsResolver {
  final String id;
  final String name;
  final String monogram;
  final Color color;
  final String endpoint;
  final String hostname;
  final DnsProtocol protocol;
  final String aiRole;
  final String preferredContext;
  final bool enabled;
  final int pingMs;
  final int signalBars; // 1..4

  const DnsResolver({
    required this.id,
    required this.name,
    required this.monogram,
    required this.color,
    required this.endpoint,
    required this.hostname,
    required this.protocol,
    required this.aiRole,
    required this.preferredContext,
    required this.enabled,
    required this.pingMs,
    required this.signalBars,
  });

  DnsResolver copyWith({
    bool? enabled,
    int? pingMs,
    int? signalBars,
    String? aiRole,
    String? preferredContext,
  }) {
    return DnsResolver(
      id: id,
      name: name,
      monogram: monogram,
      color: color,
      endpoint: endpoint,
      hostname: hostname,
      protocol: protocol,
      aiRole: aiRole ?? this.aiRole,
      preferredContext: preferredContext ?? this.preferredContext,
      enabled: enabled ?? this.enabled,
      pingMs: pingMs ?? this.pingMs,
      signalBars: signalBars ?? this.signalBars,
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'monogram': monogram,
        'color': color.toARGB32(),
        'endpoint': endpoint,
        'hostname': hostname,
        'protocol': protocol.name,
        'aiRole': aiRole,
        'preferredContext': preferredContext,
        'enabled': enabled,
        'pingMs': pingMs,
      };
}

class DnsPresetGroup {
  final String category;
  final List<DnsPresetItem> items;
  const DnsPresetGroup(this.category, this.items);
}

class DnsPresetItem {
  final String id;
  final String displayName;
  final String monogram;
  final Color color;
  final String hostname;
  final String endpoint;
  final DnsProtocol protocol;
  final String defaultRole;
  final String defaultContext;
  final bool requiresProfileId;

  const DnsPresetItem({
    required this.id,
    required this.displayName,
    required this.monogram,
    required this.color,
    required this.hostname,
    required this.endpoint,
    required this.protocol,
    required this.defaultRole,
    required this.defaultContext,
    this.requiresProfileId = false,
  });
}

/// Curated DNS Preset Catalog (strictly excludes Mullvad public DNS and dns0.eu).
const List<DnsPresetGroup> kDnsPresetGroups = [
  DnsPresetGroup('Ad-Blocking & Privacy', [
    DnsPresetItem(
      id: 'adguard_dns',
      displayName: 'AdGuard DNS',
      monogram: 'AG',
      color: Color(0xFF67B279),
      hostname: 'dns.adguard-dns.com',
      endpoint: 'https://dns.adguard-dns.com/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'AdBlock & Trackers',
      defaultContext: 'Browsers & Social',
    ),
    DnsPresetItem(
      id: 'adguard_family',
      displayName: 'AdGuard Family',
      monogram: 'AF',
      color: Color(0xFF34D399),
      hostname: 'family.adguard-dns.com',
      endpoint: 'https://family.adguard-dns.com/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'Family Safe',
      defaultContext: 'All Apps',
    ),
    DnsPresetItem(
      id: 'controld_p2',
      displayName: 'Control D Free (Ads & Trackers)',
      monogram: 'CD',
      color: Color(0xFF8B5CF6),
      hostname: 'p2.freedns.controld.com',
      endpoint: 'https://freedns.controld.com/p2',
      protocol: DnsProtocol.doh,
      defaultRole: 'Malware & Ads',
      defaultContext: 'All Apps',
    ),
    DnsPresetItem(
      id: 'controld_hagezi',
      displayName: 'Control D OISD / HaGeZi',
      monogram: 'CH',
      color: Color(0xFFA855F7),
      hostname: 'x-hagezi-pro.freedns.controld.com',
      endpoint: 'https://freedns.controld.com/x-hagezi-pro',
      protocol: DnsProtocol.doh,
      defaultRole: 'Strict OISD/HaGeZi',
      defaultContext: 'Aggressive Filter',
    ),
    DnsPresetItem(
      id: 'nextdns',
      displayName: 'NextDNS (Custom Profile ID)',
      monogram: 'NX',
      color: Color(0xFF3B82F6),
      hostname: '{profile}.dns.nextdns.io',
      endpoint: 'https://dns.nextdns.io/{profile}',
      protocol: DnsProtocol.doh,
      defaultRole: 'Custom Cloud Policy',
      defaultContext: 'All Apps',
      requiresProfileId: true,
    ),
    DnsPresetItem(
      id: 'rethinkdns',
      displayName: 'RethinkDNS',
      monogram: 'RD',
      color: Color(0xFFEC4899),
      hostname: 'max.rethinkdns.com',
      endpoint: 'https://max.rethinkdns.com/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'On-Device + Cloud Filter',
      defaultContext: 'All Apps',
    ),
    DnsPresetItem(
      id: 'dns4eu',
      displayName: 'DNS4EU (NoAds)',
      monogram: 'EU',
      color: Color(0xFF2563EB),
      hostname: 'noads.joindns4.eu',
      endpoint: 'https://noads.joindns4.eu/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'EU Privacy & AdBlock',
      defaultContext: 'Browsers',
    ),
  ]),
  DnsPresetGroup('Speed & Anycast', [
    DnsPresetItem(
      id: 'cloudflare_1111',
      displayName: 'Cloudflare 1.1.1.1',
      monogram: 'CF',
      color: Color(0xFFF97316),
      hostname: 'one.one.one.one',
      endpoint: 'https://cloudflare-dns.com/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'Ultra-Low Latency',
      defaultContext: 'Gaming & Video',
    ),
    DnsPresetItem(
      id: 'google_dns',
      displayName: 'Google Public DNS',
      monogram: 'GG',
      color: Color(0xFF0EA5E9),
      hostname: 'dns.google',
      endpoint: 'https://dns.google/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'Global Fallback',
      defaultContext: 'Failover',
    ),
    DnsPresetItem(
      id: 'dnssb',
      displayName: 'DNS.SB',
      monogram: 'SB',
      color: Color(0xFF14B8A6),
      hostname: 'dot.sb',
      endpoint: 'https://doh.dns.sb/dns-query',
      protocol: DnsProtocol.dot,
      defaultRole: 'Zero-Log Fast',
      defaultContext: 'Mobile 5G',
    ),
  ]),
  DnsPresetGroup('Security & Family', [
    DnsPresetItem(
      id: 'cloudflare_sec',
      displayName: 'Cloudflare Security (1.1.1.2)',
      monogram: 'CS',
      color: Color(0xFFFB923C),
      hostname: 'security.cloudflare-dns.com',
      endpoint: 'https://security.cloudflare-dns.com/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'Malware Guard',
      defaultContext: 'All Apps',
    ),
    DnsPresetItem(
      id: 'quad9',
      displayName: 'Quad9 Security',
      monogram: 'Q9',
      color: Color(0xFF06B6D4),
      hostname: 'dns.quad9.net',
      endpoint: 'https://dns.quad9.net:5053/dns-query',
      protocol: DnsProtocol.doh,
      defaultRole: 'UPI & Banking Security',
      defaultContext: 'Finance & UPI',
    ),
    DnsPresetItem(
      id: 'cleanbrowsing_sec',
      displayName: 'CleanBrowsing Security',
      monogram: 'CB',
      color: Color(0xFF10B981),
      hostname: 'security-filter-dns.cleanbrowsing.org',
      endpoint: 'https://doh.cleanbrowsing.org/doh/security-filter/',
      protocol: DnsProtocol.doh,
      defaultRole: 'Phishing & Malware',
      defaultContext: 'All Apps',
    ),
    DnsPresetItem(
      id: 'cleanbrowsing_fam',
      displayName: 'CleanBrowsing Family',
      monogram: 'FM',
      color: Color(0xFF22C55E),
      hostname: 'family-filter-dns.cleanbrowsing.org',
      endpoint: 'https://doh.cleanbrowsing.org/doh/family-filter/',
      protocol: DnsProtocol.doh,
      defaultRole: 'Family Safe Search',
      defaultContext: 'Family Devices',
    ),
  ]),
];

class AiRule {
  final String id;
  final String conditionText;
  final String targetAppOrDomain;
  final String action;
  final String resolverName;
  final bool enabled;

  const AiRule({
    required this.id,
    required this.conditionText,
    required this.targetAppOrDomain,
    required this.action,
    required this.resolverName,
    this.enabled = true,
  });

  Map<String, dynamic> toJson() => {
        'id': id,
        'conditionText': conditionText,
        'targetAppOrDomain': targetAppOrDomain,
        'action': action,
        'resolverName': resolverName,
        'enabled': enabled,
      };
}

class DnsLogEntry {
  final String id;
  final DateTime timestamp;
  final String domain;
  final String resolver;
  final int latencyMs;
  final String category; // Safe, Ad, Tracker, Malware/Phishing, Radio
  final bool blocked;
  final bool aiScored;
  final String appName;

  const DnsLogEntry({
    required this.id,
    required this.timestamp,
    required this.domain,
    required this.resolver,
    required this.latencyMs,
    required this.category,
    required this.blocked,
    required this.aiScored,
    required this.appName,
  });
}

class SpeedTestResult {
  final DateTime timestamp;
  final double downloadMbps;
  final double uploadMbps;
  final int pingMs;
  final int jitterMs;
  final String networkLabel;

  const SpeedTestResult({
    required this.timestamp,
    required this.downloadMbps,
    required this.uploadMbps,
    required this.pingMs,
    required this.jitterMs,
    required this.networkLabel,
  });
}

class AppUsageRecord {
  final String packageName;
  final String appName;
  final double usedMb;
  final Color color;
  final AppPriorityState priority;
  final bool isUpiBanking;

  const AppUsageRecord({
    required this.packageName,
    required this.appName,
    required this.usedMb,
    required this.color,
    required this.priority,
    this.isUpiBanking = false,
  });

  AppUsageRecord copyWith({AppPriorityState? priority}) => AppUsageRecord(
        packageName: packageName,
        appName: appName,
        usedMb: usedMb,
        color: color,
        priority: priority ?? this.priority,
        isUpiBanking: isUpiBanking,
      );
}
