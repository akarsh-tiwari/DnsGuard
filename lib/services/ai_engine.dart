import 'dart:convert';
import 'dart:math' as math;
import 'package:http/http.dart' as http;
import '../models/dns_models.dart';

/// Two-Tier Hybrid AI Engine:
/// - Fast Path (<5ms on-device): 16-feature heuristic/LiteRT scoring
/// - Smart Path (optional BYOK Gemini API key): natural-language rule parsing & batch domain insight
class HybridAiEngine {
  static const List<List<double>> _weights = [
    [-1.45, -1.60, -1.85, -1.70, -0.85, -2.65, -3.20, -4.60, -4.40, -5.10, -1.55, -1.20, -1.35, -1.40, -1.10, -3.90],
    [ 0.45,  0.10,  0.25,  0.20,  0.65,  0.30, -0.40,  5.85, -1.20, -1.50, -0.35,  0.20,  0.15, -0.25,  0.40, -0.80],
    [ 0.40,  0.15,  0.15,  0.10,  0.55,  0.15, -0.45, -1.25,  5.70, -1.40, -0.30,  0.25,  0.20,  0.10,  0.25, -0.75],
    [ 1.35,  2.15,  2.20,  2.10,  0.40,  3.10,  4.25, -1.40, -1.35,  6.20,  2.30,  1.45,  1.60,  1.95,  0.95,  4.85],
  ];
  static const List<double> _biases = [3.80, -1.65, -1.60, -4.10];
  static const List<String> _classes = ['Safe', 'Ad', 'Tracker', 'Malware/Phishing'];

  /// Fast Path (<5ms): Classify a domain purely on-device.
  static ({String label, double confidence, bool shouldBlock}) scoreDomainFast(String raw) {
    final domain = raw.trim().toLowerCase();
    final labels = domain.split('.').where((e) => e.isNotEmpty).toList();
    final tld = labels.isNotEmpty ? labels.last : '';
    final body = labels.length > 1 ? labels.sublist(0, labels.length - 1).join('') : domain;

    final f = List<double>.filled(16, 0.0);
    f[0] = math.min(domain.length / 64.0, 1.0);
    f[1] = math.min(_entropy(body) / 5.0, 1.0);
    final digits = body.runes.where((r) => r >= 48 && r <= 57).length;
    final hyphens = '-'.allMatches(body).length;
    final denom = math.max(1, body.length);
    f[2] = digits / denom;
    f[3] = math.min((hyphens / denom) * 4.0, 1.0);
    f[4] = math.min(math.max(0, labels.length - 2) / 5.0, 1.0);
    f[5] = const {'tk': 0.95, 'top': 0.85, 'xyz': 0.72, 'icu': 0.86, 'com': 0.12, 'org': 0.08, 'in': 0.10}[tld] ?? 0.35;
    f[6] = labels.any((l) => l.startsWith('xn--')) ? 1.0 : 0.0;
    f[7] = ['doubleclick', 'googlesyndication', 'adservice', 'taboola', 'outbrain', 'criteo', 'pubmatic'].any(domain.contains) ? 1.0 : 0.0;
    f[8] = ['analytics', 'telemetry', 'mixpanel', 'appsflyer', 'adjust', 'pixel', 'beacon', 'clarity'].any(domain.contains) ? 1.0 : 0.0;
    f[9] = ['login-verify', 'kyc-update', 'upi-refund', 'bank-alert', 'airdrop-claim'].any(domain.contains) ? 1.0 : 0.0;
    f[11] = labels.isEmpty ? 0.0 : math.min(labels.map((l) => l.length).reduce(math.max) / 32.0, 1.0);
    f[12] = math.min(_entropy(domain) / 6.0, 1.0);

    final logits = List<double>.generate(4, (c) {
      double s = _biases[c];
      for (int i = 0; i < 16; i++) {
        s += _weights[c][i] * f[i];
      }
      return s;
    });
    final maxL = logits.reduce(math.max);
    final exps = logits.map((l) => math.exp(l - maxL)).toList();
    final sumE = exps.reduce((a, b) => a + b);
    final probs = exps.map((e) => e / sumE).toList();
    int best = 0;
    for (int i = 1; i < 4; i++) {
      if (probs[i] > probs[best]) best = i;
    }
    final block = (best == 3 && probs[3] >= 0.52) ||
        (best == 1 && probs[1] >= 0.58) ||
        (best == 2 && probs[2] >= 0.62);
    return (label: _classes[best], confidence: probs[best], shouldBlock: block);
  }

  static double _entropy(String s) {
    if (s.isEmpty) return 0;
    final counts = <int, int>{};
    for (final r in s.runes) {
      counts[r] = (counts[r] ?? 0) + 1;
    }
    double e = 0;
    for (final c in counts.values) {
      final p = c / s.length;
      e -= p * (math.log(p) / math.ln2);
    }
    return e;
  }

  /// Smart Path: Natural-language rule parser using BYOK Gemini key when provided,
  /// with deterministic offline NLP fallback so rules always parse cleanly.
  static Future<AiRule> parseNaturalLanguageRule(String prompt, {String? byokGeminiApiKey}) async {
    if (byokGeminiApiKey != null && byokGeminiApiKey.trim().isNotEmpty) {
      try {
        final uri = Uri.parse(
          'https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${Uri.encodeQueryComponent(byokGeminiApiKey.trim())}',
        );
        final res = await http.post(
          uri,
          headers: {'Content-Type': 'application/json'},
          body: jsonEncode({
            'contents': [
              {
                'parts': [
                  {
                    'text': 'Convert this DNS routing instruction into compact JSON with keys target, action, resolver: "$prompt". Reply JSON only.'
                  }
                ]
              }
            ]
          }),
        );
        if (res.statusCode == 200) {
          final body = jsonDecode(res.body) as Map<String, dynamic>;
          final text = body['candidates']?[0]?['content']?['parts']?[0]?['text']?.toString() ?? '';
          final cleaned = text.replaceAll('```json', '').replaceAll('```', '').trim();
          final parsed = jsonDecode(cleaned) as Map<String, dynamic>;
          return AiRule(
            id: 'rule_${DateTime.now().millisecondsSinceEpoch}',
            conditionText: prompt,
            targetAppOrDomain: parsed['target']?.toString() ?? 'All Traffic',
            action: parsed['action']?.toString() ?? 'Route via',
            resolverName: parsed['resolver']?.toString() ?? 'Quad9 Security',
          );
        }
      } catch (_) {
        // Fall back to deterministic on-device parser
      }
    }

    final lower = prompt.toLowerCase();
    String resolver = 'Cloudflare 1.1.1.1';
    if (lower.contains('quad9')) resolver = 'Quad9 Security';
    if (lower.contains('adguard')) resolver = 'AdGuard DNS';
    if (lower.contains('control d')) resolver = 'Control D Free';
    if (lower.contains('nextdns')) resolver = 'NextDNS';
    if (lower.contains('google')) resolver = 'Google Public DNS';

    String target = 'All Apps';
    if (lower.contains('upi') || lower.contains('bank')) target = 'UPI & Banking Apps';
    if (lower.contains('chrome') || lower.contains('browser')) target = 'Chrome Browser';
    if (lower.contains('game') || lower.contains('bgmi')) target = 'Gaming Apps';
    if (lower.contains('track') || lower.contains('ad')) target = 'Ad & Tracker Domains';

    final action = lower.contains('block') ? 'Block' : 'Route via';
    return AiRule(
      id: 'rule_${DateTime.now().millisecondsSinceEpoch}',
      conditionText: prompt,
      targetAppOrDomain: target,
      action: action,
      resolverName: action == 'Block' ? 'DnsGuard AI Block' : resolver,
    );
  }
}
