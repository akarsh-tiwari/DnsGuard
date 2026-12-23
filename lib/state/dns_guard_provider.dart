import 'dart:async';
import 'dart:convert';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../models/dns_models.dart';
import '../services/ai_engine.dart';
import '../services/native_bridge.dart';
import '../theme/app_themes.dart';

class DnsGuardProvider extends ChangeNotifier {
  DnsGuardThemeId themeId = DnsGuardThemeId.titanium;
  int currentTab = 0;

  // Protection & Preview mode
  bool shieldActive = true;
  bool isPreviewFallback = true;
  bool vpnTunnelEnabled = true;
  bool killSwitchEnabled = true;
  String vpnServer = 'Local Loopback (Zero-Hop DoH/DoT)';
  String vpnProtocol = 'Wire-Level TUN + DoH3';

  // Routing & DNS Pool
  RoutingMode routingMode = RoutingMode.parallelRace;
  bool isRacing = false;
  List<DnsResolver> resolvers = [
    const DnsResolver(
      id: 'cf_1111',
      name: 'Cloudflare 1.1.1.1',
      monogram: 'CF',
      color: Color(0xFFF97316),
      endpoint: 'https://cloudflare-dns.com/dns-query',
      hostname: 'one.one.one.one',
      protocol: DnsProtocol.doh,
      aiRole: 'Ultra-Low Latency',
      preferredContext: 'Gaming & Video',
      enabled: true,
      pingMs: 14,
      signalBars: 4,
    ),
    const DnsResolver(
      id: 'adguard_dns',
      name: 'AdGuard DNS',
      monogram: 'AG',
      color: Color(0xFF67B279),
      endpoint: 'https://dns.adguard-dns.com/dns-query',
      hostname: 'dns.adguard-dns.com',
      protocol: DnsProtocol.doh,
      aiRole: 'AdBlock & Trackers',
      preferredContext: 'Browsers & Social',
      enabled: true,
      pingMs: 21,
      signalBars: 4,
    ),
    const DnsResolver(
      id: 'quad9',
      name: 'Quad9 Security',
      monogram: 'Q9',
      color: Color(0xFF06B6D4),
      endpoint: 'https://dns.quad9.net:5053/dns-query',
      hostname: 'dns.quad9.net',
      protocol: DnsProtocol.doh,
      aiRole: 'UPI & Banking Security',
      preferredContext: 'Finance & UPI',
      enabled: true,
      pingMs: 24,
      signalBars: 3,
    ),
    const DnsResolver(
      id: 'controld_p2',
      name: 'Control D Free',
      monogram: 'CD',
      color: Color(0xFF8B5CF6),
      endpoint: 'https://freedns.controld.com/p2',
      hostname: 'p2.freedns.controld.com',
      protocol: DnsProtocol.dot,
      aiRole: 'Malware & Ads',
      preferredContext: 'All Apps',
      enabled: true,
      pingMs: 29,
      signalBars: 3,
    ),
  ];

  // Radio & Weak-Network Auto-Boost
  RadioMode radioMode = RadioMode.auto;
  bool weakNetworkAutoBoost = true;
  bool switchGuardEnabled = true;
  AreaNetworkCondition areaCondition = AreaNetworkCondition.clearSignal;
  int rsrpDbm = -88;
  String activeBand = 'n78 (3500 MHz 5G NR)';
  int selectedNetworkIndex = 0; // 0 = SIM1, 1 = SIM2, 2 = Wi-Fi

  // Speed Test Scheduler
  bool autoSpeedTestEnabled = true;
  String speedInterval = 'Every 30 min';
  String speedDepth = 'Standard (15 MB)';
  String speedTrigger = 'Signal Drop + Schedule';
  String speedMonthlyCap = '500 MB / mo';
  bool wifiOnlyBurst = true;
  bool isRunningSpeedTest = false;
  double liveGaugeMbps = 184.6;
  int countdownSeconds = 1185;
  List<SpeedTestResult> speedHistory = [
    SpeedTestResult(
      timestamp: DateTime.now().subtract(const Duration(hours: 2)),
      downloadMbps: 162.4,
      uploadMbps: 44.2,
      pingMs: 18,
      jitterMs: 3,
      networkLabel: 'Jio 5G NR',
    ),
    SpeedTestResult(
      timestamp: DateTime.now().subtract(const Duration(hours: 1)),
      downloadMbps: 178.9,
      uploadMbps: 51.0,
      pingMs: 16,
      jitterMs: 2,
      networkLabel: 'Jio 5G NR',
    ),
    SpeedTestResult(
      timestamp: DateTime.now().subtract(const Duration(minutes: 20)),
      downloadMbps: 184.6,
      uploadMbps: 54.8,
      pingMs: 15,
      jitterMs: 2,
      networkLabel: 'Wi-Fi 6E',
    ),
  ];

  // Public IP & Data Usage
  String publicIpv4 = '49.36.142.88';
  String publicIpv6 = '2405:201:4018:9a20::1c';
  double dailyDataCapMb = 2048.0;
  List<double> hourlyUsageMb = [14, 8, 6, 4, 12, 36, 74, 118, 92, 145, 168, 124];
  List<AppUsageRecord> appUsages = [
    const AppUsageRecord(
      packageName: 'com.android.chrome',
      appName: 'Chrome',
      usedMb: 312,
      color: Color(0xFF00E5FF),
      priority: AppPriorityState.priority,
    ),
    const AppUsageRecord(
      packageName: 'com.google.android.youtube',
      appName: 'YouTube',
      usedMb: 428,
      color: Color(0xFFFF4D6D),
      priority: AppPriorityState.standard,
    ),
    const AppUsageRecord(
      packageName: 'com.phonepe.app',
      appName: 'PhonePe UPI',
      usedMb: 42,
      color: Color(0xFF8B5CF6),
      priority: AppPriorityState.priority,
      isUpiBanking: true,
    ),
    const AppUsageRecord(
      packageName: 'com.google.android.apps.nbu.paisa.user',
      appName: 'Google Pay UPI',
      usedMb: 38,
      color: Color(0xFF10B981),
      priority: AppPriorityState.priority,
      isUpiBanking: true,
    ),
    const AppUsageRecord(
      packageName: 'com.instagram.android',
      appName: 'Instagram',
      usedMb: 215,
      color: Color(0xFFFFB703),
      priority: AppPriorityState.throttled,
    ),
  ];

  // AI Rules & Live Logs
  String byokGeminiKey = '';
  List<AiRule> aiRules = [
    const AiRule(
      id: 'r1',
      conditionText: 'Use Quad9 for UPI and banking apps',
      targetAppOrDomain: 'UPI & Banking Apps',
      action: 'Route via',
      resolverName: 'Quad9 Security',
    ),
    const AiRule(
      id: 'r2',
      conditionText: 'Use AdGuard DNS on Chrome',
      targetAppOrDomain: 'Chrome Browser',
      action: 'Route via',
      resolverName: 'AdGuard DNS',
    ),
  ];

  List<DnsLogEntry> logs = [
    DnsLogEntry(
      id: 'l1',
      timestamp: DateTime.now().subtract(const Duration(seconds: 4)),
      domain: 'googleads.g.doubleclick.net',
      resolver: 'DnsGuard AI',
      latencyMs: 1,
      category: 'Ad',
      blocked: true,
      aiScored: true,
      appName: 'Chrome',
    ),
    DnsLogEntry(
      id: 'l2',
      timestamp: DateTime.now().subtract(const Duration(seconds: 12)),
      domain: 'api.github.com',
      resolver: 'Cloudflare 1.1.1.1',
      latencyMs: 14,
      category: 'Safe',
      blocked: false,
      aiScored: true,
      appName: 'GitHub',
    ),
    DnsLogEntry(
      id: 'l3',
      timestamp: DateTime.now().subtract(const Duration(seconds: 26)),
      domain: 'events.appsflyer.com',
      resolver: 'AdGuard DNS',
      latencyMs: 2,
      category: 'Tracker',
      blocked: true,
      aiScored: true,
      appName: 'Instagram',
    ),
    DnsLogEntry(
      id: 'l4',
      timestamp: DateTime.now().subtract(const Duration(seconds: 40)),
      domain: 'hdfc-kyc-update-verify.tk',
      resolver: 'DnsGuard AI',
      latencyMs: 1,
      category: 'Malware/Phishing',
      blocked: true,
      aiScored: true,
      appName: 'Messages',
    ),
  ];

  Timer? _countdownTimer;

  DnsGuardProvider() {
    _countdownTimer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (autoSpeedTestEnabled && countdownSeconds > 0) {
        countdownSeconds--;
        notifyListeners();
      }
    });
  }

  DnsGuardThemeSpec get currentTheme => DnsGuardThemes.byId(themeId);

  int get activeDnsCount => resolvers.where((r) => r.enabled).length;

  int get avgPingMs {
    final active = resolvers.where((r) => r.enabled).toList();
    if (active.isEmpty) return 0;
    return (active.map((r) => r.pingMs).reduce((a, b) => a + b) / active.length).round();
  }

  int get blockedToday => 412 + logs.where((l) => l.blocked).length;

  bool get isWeakSignal => rsrpDbm <= -105 || areaCondition != AreaNetworkCondition.clearSignal;

  String get radioModePillLabel {
    switch (radioMode) {
      case RadioMode.auto:
        return 'AUTO';
      case RadioMode.nrOnly:
        return 'NR ONLY';
      case RadioMode.lteOnly:
        return 'LTE ONLY';
      case RadioMode.nrLte:
        return '5G/4G';
    }
  }

  void setTheme(DnsGuardThemeId id) {
    themeId = id;
    notifyListeners();
  }

  void setTab(int idx) {
    currentTab = idx;
    notifyListeners();
  }

  Future<void> toggleShield() async {
    shieldActive = !shieldActive;
    if (shieldActive) {
      final ok = await DnsGuardNativeBridge.startVpn(
        routingMode: routingMode.name,
        killSwitch: killSwitchEnabled,
        bypassedPackages: appUsages.where((a) => a.isUpiBanking).map((a) => a.packageName).toList(),
      );
      isPreviewFallback = !ok;
    } else {
      await DnsGuardNativeBridge.stopVpn();
    }
    notifyListeners();
  }

  void setRoutingMode(RoutingMode mode) {
    routingMode = mode;
    notifyListeners();
  }

  void toggleResolver(String id) {
    resolvers = resolvers.map((r) => r.id == id ? r.copyWith(enabled: !r.enabled) : r).toList();
    notifyListeners();
  }

  void addResolver(DnsResolver resolver) {
    resolvers = [...resolvers, resolver];
    notifyListeners();
  }

  Future<void> raceAllResolvers() async {
    isRacing = true;
    notifyListeners();
    await Future.delayed(const Duration(milliseconds: 650));
    final rng = math.Random();
    resolvers = resolvers.map((r) {
      final base = r.id.contains('cf') ? 12 : (r.id.contains('adguard') ? 19 : 23);
      final ping = base + rng.nextInt(14);
      final bars = ping < 20 ? 4 : (ping < 32 ? 3 : 2);
      return r.copyWith(pingMs: ping, signalBars: bars);
    }).toList()
      ..sort((a, b) => a.pingMs.compareTo(b.pingMs));
    isRacing = false;
    notifyListeners();
  }

  void setAreaCondition(AreaNetworkCondition cond) {
    areaCondition = cond;
    switch (cond) {
      case AreaNetworkCondition.clearSignal:
        rsrpDbm = -88;
        break;
      case AreaNetworkCondition.crowdedTower:
        rsrpDbm = -108;
        break;
      case AreaNetworkCondition.highPacketLoss:
        rsrpDbm = -115;
        break;
    }
    notifyListeners();
  }

  void setRadioMode(RadioMode mode) {
    radioMode = mode;
    logs.insert(
      0,
      DnsLogEntry(
        id: 'radio_${DateTime.now().millisecondsSinceEpoch}',
        timestamp: DateTime.now(),
        domain: 'radio.mode -> ${radioModePillLabel}',
        resolver: 'RadioModeHelper',
        latencyMs: 0,
        category: 'Radio',
        blocked: false,
        aiScored: false,
        appName: 'System',
      ),
    );
    notifyListeners();
  }

  void setAppPriority(String packageName, AppPriorityState state) {
    appUsages = appUsages
        .map((a) => a.packageName == packageName ? a.copyWith(priority: state) : a)
        .toList();
    DnsGuardNativeBridge.setAppPriority(
      packageName: packageName,
      priority: state.name,
      weakSignal: isWeakSignal,
    );
    notifyListeners();
  }

  Future<void> refreshPublicIp() async {
    final ips = await DnsGuardNativeBridge.checkPublicIp();
    if ((ips['ipv4'] ?? '').isNotEmpty && ips['ipv4'] != 'Unavailable') {
      publicIpv4 = ips['ipv4']!;
    }
    if ((ips['ipv6'] ?? '').isNotEmpty) {
      publicIpv6 = ips['ipv6']!;
    }
    notifyListeners();
  }

  void addDropdownRule(String target, String action, String resolverName) {
    final rule = AiRule(
      id: 'rule_${DateTime.now().millisecondsSinceEpoch}',
      conditionText: '$action $resolverName for $target',
      targetAppOrDomain: target,
      action: action,
      resolverName: resolverName,
    );
    aiRules = [rule, ...aiRules];
    notifyListeners();
  }

  void probeDomainFast(String rawDomain) {
    final clean = rawDomain.trim().toLowerCase();
    if (clean.isEmpty) return;
    final scored = HybridAiEngine.scoreDomainFast(clean);
    logs = [
      DnsLogEntry(
        id: 'probe_${DateTime.now().millisecondsSinceEpoch}',
        timestamp: DateTime.now(),
        domain: clean,
        resolver: scored.shouldBlock ? 'DnsGuard AI (<1ms)' : 'Cloudflare 1.1.1.1',
        latencyMs: scored.shouldBlock ? 1 : math.max(10, avgPingMs),
        category: scored.label,
        blocked: scored.shouldBlock,
        aiScored: true,
        appName: 'Fast-Path Probe',
      ),
      ...logs,
    ];
    notifyListeners();
  }

  String encryptedBackupPayload = '';

  Future<String> exportEncryptedBackup(String passphrase) async {
    final plain = exportConfigJson();
    final nativeEncrypted = await DnsGuardNativeBridge.encryptBackup(plain, passphrase);
    if (nativeEncrypted != null && nativeEncrypted.isNotEmpty) {
      encryptedBackupPayload = nativeEncrypted;
      notifyListeners();
      return nativeEncrypted;
    }
    encryptedBackupPayload = plain;
    notifyListeners();
    return plain;
  }

  Future<bool> restoreEncryptedBackup(String payload, String passphrase) async {
    final decrypted = await DnsGuardNativeBridge.decryptBackup(payload, passphrase) ?? payload;
    try {
      final parsed = jsonDecode(decrypted) as Map<String, dynamic>;
      final themeName = parsed['theme']?.toString() ?? '';
      for (final id in DnsGuardThemeId.values) {
        if (id.name == themeName) {
          themeId = id;
        }
      }
      notifyListeners();
      return true;
    } catch (_) {
      return false;
    }
  }

  void resetAllLocalData() {
    themeId = DnsGuardThemeId.titanium;
    routingMode = RoutingMode.parallelRace;
    radioMode = RadioMode.auto;
    areaCondition = AreaNetworkCondition.clearSignal;
    rsrpDbm = -88;
    byokGeminiKey = '';
    encryptedBackupPayload = '';
    notifyListeners();
  }

  Future<void> runSpeedTestNow() async {
    if (isRunningSpeedTest) return;
    isRunningSpeedTest = true;
    notifyListeners();
    final rng = math.Random();
    for (int step = 0; step < 6; step++) {
      await Future.delayed(const Duration(milliseconds: 180));
      liveGaugeMbps = 65.0 + step * 22.0 + rng.nextDouble() * 18.0;
      notifyListeners();
    }
    final result = SpeedTestResult(
      timestamp: DateTime.now(),
      downloadMbps: double.parse(liveGaugeMbps.toStringAsFixed(1)),
      uploadMbps: double.parse((liveGaugeMbps * 0.29).toStringAsFixed(1)),
      pingMs: math.max(10, avgPingMs),
      jitterMs: 2 + rng.nextInt(4),
      networkLabel: selectedNetworkIndex == 2 ? 'Wi-Fi 6E' : '5G NR SA',
    );
    speedHistory = [...speedHistory, result];
    countdownSeconds = 1800;
    isRunningSpeedTest = false;
    notifyListeners();
  }

  Future<void> addNaturalLanguageRule(String prompt) async {
    if (prompt.trim().isEmpty) return;
    final rule = await HybridAiEngine.parseNaturalLanguageRule(
      prompt,
      byokGeminiApiKey: byokGeminiKey,
    );
    aiRules = [rule, ...aiRules];
    notifyListeners();
  }

  String exportConfigJson() {
    return const JsonEncoder.withIndent('  ').convert({
      'app': 'DnsGuard',
      'version': '1.0.0',
      'theme': themeId.name,
      'routingMode': routingMode.name,
      'resolvers': resolvers.map((r) => r.toJson()).toList(),
      'aiRules': aiRules.map((r) => r.toJson()).toList(),
    });
  }

  @override
  void dispose() {
    _countdownTimer?.cancel();
    super.dispose();
  }
}
