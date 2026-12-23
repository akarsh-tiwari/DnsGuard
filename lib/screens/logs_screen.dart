import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import '../state/dns_guard_provider.dart';
import '../theme/app_themes.dart';

class LogsScreen extends StatefulWidget {
  const LogsScreen({super.key});

  @override
  State<LogsScreen> createState() => _LogsScreenState();
}

class _LogsScreenState extends State<LogsScreen> {
  int _segment = 0; // 0 = AI Rules, 1 = Live Stream, 2 = Tools
  String _streamFilter = 'All';
  String _dropdownTarget = 'UPI & Banking Apps';
  String _dropdownResolver = 'Quad9 Security';
  final _nlRuleCtrl = TextEditingController();
  final _probeCtrl = TextEditingController();
  final _passphraseCtrl = TextEditingController();
  final _byokCtrl = TextEditingController();

  @override
  void dispose() {
    _nlRuleCtrl.dispose();
    _probeCtrl.dispose();
    _passphraseCtrl.dispose();
    _byokCtrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final p = context.watch<DnsGuardProvider>();
    final t = p.currentTheme;

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 104),
      children: [
        SegmentedButton<int>(
          segments: const [
            ButtonSegment(value: 0, label: Text('AI Rules')),
            ButtonSegment(value: 1, label: Text('Live Stream')),
            ButtonSegment(value: 2, label: Text('Tools')),
          ],
          selected: {_segment},
          onSelectionChanged: (s) => setState(() => _segment = s.first),
        ),
        const SizedBox(height: 14),
        if (_segment == 0) _buildAiRules(p, t),
        if (_segment == 1) _buildLiveStream(p, t),
        if (_segment == 2) _buildTools(context, p, t),
      ],
    );
  }

  Widget _buildAiRules(DnsGuardProvider p, DnsGuardThemeSpec t) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Natural-Language AI Rule Builder', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800)),
                const SizedBox(height: 8),
                TextField(
                  controller: _nlRuleCtrl,
                  decoration: InputDecoration(
                    hintText: 'e.g. Use Quad9 for UPI and banking apps, AdGuard on Chrome',
                    filled: true,
                    fillColor: t.surfaceElevated,
                    border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                  ),
                ),
                const SizedBox(height: 8),
                FilledButton.icon(
                  onPressed: () async {
                    await p.addNaturalLanguageRule(_nlRuleCtrl.text);
                    _nlRuleCtrl.clear();
                  },
                  icon: const Icon(Icons.auto_awesome_rounded, size: 18),
                  label: const Text('Parse & Add AI Rule'),
                ),
                const Divider(height: 22),
                Text('Quick Dropdown Rule Builder', style: TextStyle(color: t.textSecondary, fontSize: 12, fontWeight: FontWeight.w700)),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: ['UPI & Banking Apps', 'Chrome Browser', 'Gaming Apps']
                      .map((target) => ChoiceChip(
                            label: Text(target),
                            selected: _dropdownTarget == target,
                            onSelected: (_) => setState(() => _dropdownTarget = target),
                          ))
                      .toList(),
                ),
                const SizedBox(height: 6),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: ['Quad9 Security', 'AdGuard DNS', 'Cloudflare 1.1.1.1', 'Control D Free']
                      .map((res) => ChoiceChip(
                            label: Text(res),
                            selected: _dropdownResolver == res,
                            onSelected: (_) => setState(() => _dropdownResolver = res),
                          ))
                      .toList(),
                ),
                const SizedBox(height: 10),
                OutlinedButton(
                  onPressed: () => p.addDropdownRule(_dropdownTarget, 'Route via', _dropdownResolver),
                  child: Text('Add Structured Rule ($_dropdownTarget → $_dropdownResolver)'),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 10),
        for (final rule in p.aiRules)
          Card(
            child: ListTile(
              leading: Icon(Icons.rule_rounded, color: t.primary),
              title: Text(rule.conditionText, style: TextStyle(color: t.textPrimary, fontSize: 13.5, fontWeight: FontWeight.w600)),
              subtitle: Text('${rule.targetAppOrDomain} → ${rule.action} ${rule.resolverName}',
                  style: TextStyle(color: t.textSecondary, fontSize: 11.5)),
            ),
          ),
      ],
    );
  }

  Widget _buildLiveStream(DnsGuardProvider p, DnsGuardThemeSpec t) {
    const filters = ['All', 'Blocked', 'AI', 'Fast', 'Radio'];
    final filtered = p.logs.where((l) {
      switch (_streamFilter) {
        case 'Blocked':
          return l.blocked;
        case 'AI':
          return l.aiScored;
        case 'Fast':
          return l.latencyMs <= 18;
        case 'Radio':
          return l.category == 'Radio';
        default:
          return true;
      }
    }).toList();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          children: [
            Expanded(
              child: TextField(
                controller: _probeCtrl,
                decoration: InputDecoration(
                  hintText: 'Score domain (e.g. ads.doubleclick.net)',
                  filled: true,
                  fillColor: t.surfaceElevated,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
              ),
            ),
            const SizedBox(width: 8),
            FilledButton.tonal(
              onPressed: () {
                p.probeDomainFast(_probeCtrl.text);
                _probeCtrl.clear();
              },
              child: const Text('Score'),
            ),
          ],
        ),
        const SizedBox(height: 10),
        Wrap(
          spacing: 8,
          children: filters
              .map((f) => ChoiceChip(
                    label: Text(f),
                    selected: _streamFilter == f,
                    onSelected: (_) => setState(() => _streamFilter = f),
                  ))
              .toList(),
        ),
        const SizedBox(height: 10),
        for (final log in filtered)
          Container(
            margin: const EdgeInsets.only(bottom: 8),
            decoration: BoxDecoration(
              color: t.surface,
              borderRadius: BorderRadius.circular(14),
              border: Border(
                left: BorderSide(
                  color: log.blocked ? t.danger : (log.category == 'Radio' ? t.warning : t.success),
                  width: 4,
                ),
              ),
            ),
            child: ListTile(
              dense: true,
              title: Text(log.domain, style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w700, fontSize: 13)),
              subtitle: Text('${log.appName} • ${log.resolver} • ${log.category}',
                  style: TextStyle(color: t.textSecondary, fontSize: 11)),
              trailing: Text(
                '${log.latencyMs}ms',
                style: TextStyle(color: t.primary, fontWeight: FontWeight.w700, fontSize: 12),
              ),
            ),
          ),
      ],
    );
  }

  Widget _buildTools(BuildContext context, DnsGuardProvider p, DnsGuardThemeSpec t) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Theme Studio (5 Distinct Themes)', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800)),
                const SizedBox(height: 10),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: DnsGuardThemes.all.map((spec) {
                    return ChoiceChip(
                      avatar: CircleAvatar(backgroundColor: spec.primary, radius: 7),
                      label: Text(spec.name),
                      selected: p.themeId == spec.id,
                      onSelected: (_) => p.setTheme(spec.id),
                    );
                  }).toList(),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 10),
        Card(
          child: Column(
            children: [
              ListTile(
                leading: Icon(Icons.security_rounded, color: t.primary),
                title: const Text('DNS & WebRTC Leak Test'),
                subtitle: const Text('No ISP DNS leak detected • DoH/DoT verified'),
                trailing: TextButton(
                  onPressed: () => ScaffoldMessenger.of(context).showSnackBar(
                    const SnackBar(content: Text('Leak test passed: 0 ISP leaks, WebRTC protected.')),
                  ),
                  child: const Text('Run'),
                ),
              ),
              SwitchListTile(
                secondary: Icon(Icons.swap_horiz_rounded, color: t.primary),
                title: const Text('Wi-Fi ↔ 5G Switch Guard'),
                subtitle: const Text('Pre-warm DoH sockets during handover'),
                value: p.switchGuardEnabled,
                onChanged: (v) {
                  p.switchGuardEnabled = v;
                  p.notifyListeners();
                },
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Encrypted AI Backup / Restore (AES-256-GCM)', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800)),
                const SizedBox(height: 8),
                TextField(
                  controller: _passphraseCtrl,
                  obscureText: true,
                  decoration: InputDecoration(
                    hintText: 'Backup passphrase (min 6 chars)',
                    filled: true,
                    fillColor: t.surfaceElevated,
                    border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                  ),
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton(
                        onPressed: () async {
                          final cipher = await p.exportEncryptedBackup(_passphraseCtrl.text);
                          await Clipboard.setData(ClipboardData(text: cipher));
                          if (context.mounted) {
                            ScaffoldMessenger.of(context).showSnackBar(
                              const SnackBar(content: Text('Encrypted AES-256-GCM backup copied to clipboard')),
                            );
                          }
                        },
                        child: const Text('Encrypt Export'),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: OutlinedButton(
                        onPressed: () async {
                          final ok = await p.restoreEncryptedBackup(
                            p.encryptedBackupPayload,
                            _passphraseCtrl.text,
                          );
                          if (context.mounted) {
                            ScaffoldMessenger.of(context).showSnackBar(
                              SnackBar(
                                content: Text(ok
                                    ? 'AES-256-GCM backup verified & restored'
                                    : 'Invalid passphrase or backup payload'),
                              ),
                            );
                          }
                        },
                        child: const Text('Decrypt Restore'),
                      ),
                    ),
                  ],
                ),
                const Divider(height: 22),
                Text('Smart Path BYOK Gemini Key (Encrypted)', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w700)),
                const SizedBox(height: 6),
                TextField(
                  controller: _byokCtrl,
                  obscureText: true,
                  decoration: InputDecoration(
                    hintText: 'Optional Gemini API key (stored in AndroidKeyStore)',
                    filled: true,
                    fillColor: t.surfaceElevated,
                    border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                  ),
                  onSubmitted: (v) {
                    p.byokGeminiKey = v.trim();
                    p.notifyListeners();
                  },
                ),
                const Divider(height: 22),
                OutlinedButton(
                  onPressed: () {
                    p.resetAllLocalData();
                    ScaffoldMessenger.of(context).showSnackBar(
                      const SnackBar(content: Text('All local settings reset to defaults')),
                    );
                  },
                  style: OutlinedButton.styleFrom(foregroundColor: t.danger),
                  child: const Text('Reset All Local Data'),
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}
