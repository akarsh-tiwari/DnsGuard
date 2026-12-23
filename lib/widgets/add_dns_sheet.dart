import 'package:flutter/material.dart';
import '../models/dns_models.dart';
import '../theme/app_themes.dart';

/// Add DNS Resolver bottom sheet obeying strict UX requirements:
/// 1. "+ Add your custom DNS" button strictly at TOP of modal.
/// 2. Searchable grouped Preset DNS dropdown directly below (no Mullvad, no dns0.eu).
/// 3. Progressive disclosure: config fields stay hidden until user picks a preset OR taps custom DNS.
class AddDnsBottomSheet extends StatefulWidget {
  final DnsGuardThemeSpec theme;
  final ValueChanged<DnsResolver> onSave;

  const AddDnsBottomSheet({
    super.key,
    required this.theme,
    required this.onSave,
  });

  @override
  State<AddDnsBottomSheet> createState() => _AddDnsBottomSheetState();
}

class _AddDnsBottomSheetState extends State<AddDnsBottomSheet> {
  bool _formDisclosed = false;
  bool _isCustomMode = false;
  bool _presetDropdownOpen = false;
  DnsPresetItem? _selectedPreset;

  final _searchCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  final _endpointCtrl = TextEditingController();
  final _nextDnsProfileCtrl = TextEditingController();
  DnsProtocol _protocol = DnsProtocol.doh;
  String _aiRole = 'AdBlock & Trackers';
  String _preferredContext = 'All Apps';

  @override
  void dispose() {
    _searchCtrl.dispose();
    _nameCtrl.dispose();
    _endpointCtrl.dispose();
    _nextDnsProfileCtrl.dispose();
    super.dispose();
  }

  void _openCustom() {
    setState(() {
      _isCustomMode = true;
      _selectedPreset = null;
      _presetDropdownOpen = false;
      _formDisclosed = true;
      _nameCtrl.clear();
      _endpointCtrl.clear();
      _nextDnsProfileCtrl.clear();
      _protocol = DnsProtocol.doh;
    });
  }

  void _pickPreset(DnsPresetItem item) {
    setState(() {
      _isCustomMode = false;
      _selectedPreset = item;
      _presetDropdownOpen = false;
      _formDisclosed = true;
      _nameCtrl.text = item.displayName;
      _endpointCtrl.text = item.endpoint;
      _protocol = item.protocol;
      _aiRole = item.defaultRole;
      _preferredContext = item.defaultContext;
    });
  }

  void _updateNextDnsProfile(String profileId) {
    if (_selectedPreset?.requiresProfileId == true) {
      final clean = profileId.trim().isEmpty ? '{profile}' : profileId.trim();
      _endpointCtrl.text = 'https://dns.nextdns.io/$clean';
    }
  }

  @override
  Widget build(BuildContext context) {
    final t = widget.theme;
    final query = _searchCtrl.text.trim().toLowerCase();

    return Container(
      decoration: BoxDecoration(
        color: t.surface,
        borderRadius: const BorderRadius.vertical(top: Radius.circular(28)),
        border: Border(top: BorderSide(color: t.border)),
      ),
      padding: EdgeInsets.fromLTRB(
        20,
        14,
        20,
        MediaQuery.of(context).viewInsets.bottom + 24,
      ),
      child: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: Container(
                width: 40,
                height: 4,
                decoration: BoxDecoration(
                  color: t.border,
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            const SizedBox(height: 14),
            Text(
              'Add DNS Resolver',
              style: TextStyle(
                color: t.textPrimary,
                fontSize: 19,
                fontWeight: FontWeight.w800,
              ),
            ),
            const SizedBox(height: 14),

            // 1. STRICTLY AT TOP: + Add your custom DNS
            ElevatedButton.icon(
              onPressed: _openCustom,
              icon: const Icon(Icons.add_circle_outline),
              label: const Text('+ Add your custom DNS'),
              style: ElevatedButton.styleFrom(
                backgroundColor: t.primary,
                foregroundColor: t.brightness == Brightness.dark ? Colors.black : Colors.white,
                minimumSize: const Size.fromHeight(48),
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
              ),
            ),
            const SizedBox(height: 12),

            // 2. Directly below: Searchable Grouped Preset DNS Dropdown
            InkWell(
              onTap: () => setState(() => _presetDropdownOpen = !_presetDropdownOpen),
              borderRadius: BorderRadius.circular(14),
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
                decoration: BoxDecoration(
                  color: t.surfaceElevated,
                  borderRadius: BorderRadius.circular(14),
                  border: Border.all(color: t.border),
                ),
                child: Row(
                  children: [
                    Icon(Icons.dns_rounded, color: t.primary, size: 20),
                    const SizedBox(width: 10),
                    Expanded(
                      child: Text(
                        _selectedPreset?.displayName ?? 'Select from Preset DNS Catalog',
                        style: TextStyle(
                          color: t.textPrimary,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                    ),
                    Icon(
                      _presetDropdownOpen ? Icons.expand_less : Icons.expand_more,
                      color: t.textSecondary,
                    ),
                  ],
                ),
              ),
            ),

            if (_presetDropdownOpen) ...[
              const SizedBox(height: 10),
              TextField(
                controller: _searchCtrl,
                onChanged: (_) => setState(() {}),
                decoration: InputDecoration(
                  hintText: 'Search AdGuard, Cloudflare, Quad9, Control D, NextDNS...',
                  prefixIcon: const Icon(Icons.search, size: 18),
                  filled: true,
                  fillColor: t.background,
                  border: OutlineInputBorder(
                    borderRadius: BorderRadius.circular(12),
                    borderSide: BorderSide(color: t.border),
                  ),
                ),
              ),
              const SizedBox(height: 8),
              Container(
                constraints: const BoxConstraints(maxHeight: 240),
                decoration: BoxDecoration(
                  color: t.background,
                  borderRadius: BorderRadius.circular(14),
                  border: Border.all(color: t.border),
                ),
                child: ListView(
                  shrinkWrap: true,
                  children: [
                    for (final group in kDnsPresetGroups) ...[
                      if (group.items.any((i) =>
                          query.isEmpty ||
                          i.displayName.toLowerCase().contains(query) ||
                          i.hostname.toLowerCase().contains(query))) ...[
                        Padding(
                          padding: const EdgeInsets.fromLTRB(12, 10, 12, 4),
                          child: Text(
                            group.category.toUpperCase(),
                            style: TextStyle(
                              color: t.primary,
                              fontSize: 10.5,
                              fontWeight: FontWeight.w800,
                              letterSpacing: 1.0,
                            ),
                          ),
                        ),
                        for (final item in group.items.where((i) =>
                            query.isEmpty ||
                            i.displayName.toLowerCase().contains(query) ||
                            i.hostname.toLowerCase().contains(query)))
                          ListTile(
                            dense: true,
                            leading: CircleAvatar(
                              radius: 15,
                              backgroundColor: item.color.withValues(alpha: 0.2),
                              child: Text(
                                item.monogram,
                                style: TextStyle(
                                  color: item.color,
                                  fontSize: 11,
                                  fontWeight: FontWeight.w800,
                                ),
                              ),
                            ),
                            title: Text(item.displayName, style: TextStyle(color: t.textPrimary, fontSize: 13.5)),
                            subtitle: Text(item.hostname, style: TextStyle(color: t.textSecondary, fontSize: 11)),
                            onTap: () => _pickPreset(item),
                          ),
                      ],
                    ],
                  ],
                ),
              ),
            ],

            // 3. Progressive Disclosure: Fields ONLY visible after picking a preset or tapping Custom DNS
            if (_formDisclosed) ...[
              const SizedBox(height: 16),
              if (_selectedPreset?.requiresProfileId == true) ...[
                TextField(
                  controller: _nextDnsProfileCtrl,
                  onChanged: _updateNextDnsProfile,
                  decoration: InputDecoration(
                    labelText: 'NextDNS Profile ID (e.g. a1b2c3)',
                    filled: true,
                    fillColor: t.surfaceElevated,
                    border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                  ),
                ),
                const SizedBox(height: 10),
              ],
              TextField(
                controller: _nameCtrl,
                decoration: InputDecoration(
                  labelText: 'Display Name',
                  filled: true,
                  fillColor: t.surfaceElevated,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
              ),
              const SizedBox(height: 10),
              TextField(
                controller: _endpointCtrl,
                decoration: InputDecoration(
                  labelText: 'Hostname / Endpoint',
                  filled: true,
                  fillColor: t.surfaceElevated,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<DnsProtocol>(
                initialValue: _protocol,
                decoration: InputDecoration(
                  labelText: 'Protocol',
                  filled: true,
                  fillColor: t.surfaceElevated,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
                items: DnsProtocol.values
                    .map((p) => DropdownMenuItem(value: p, child: Text(p.name.toUpperCase())))
                    .toList(),
                onChanged: (v) => setState(() => _protocol = v ?? DnsProtocol.doh),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<String>(
                initialValue: _aiRole,
                decoration: InputDecoration(
                  labelText: 'AI Role',
                  filled: true,
                  fillColor: t.surfaceElevated,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
                items: const [
                  'AdBlock & Trackers',
                  'Ultra-Low Latency',
                  'UPI & Banking Security',
                  'Malware & Ads',
                  'Family Safe',
                  'Custom Cloud Policy',
                  'Strict OISD/HaGeZi',
                  'Global Fallback',
                  'Zero-Log Fast',
                  'Malware Guard',
                  'Phishing & Malware',
                  'Family Safe Search',
                  'On-Device + Cloud Filter',
                  'EU Privacy & AdBlock',
                ]
                    .map((r) => DropdownMenuItem(value: r, child: Text(r)))
                    .toList(),
                onChanged: (v) => setState(() => _aiRole = v ?? _aiRole),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<String>(
                initialValue: _preferredContext,
                decoration: InputDecoration(
                  labelText: 'Preferred Context',
                  filled: true,
                  fillColor: t.surfaceElevated,
                  border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
                ),
                items: const [
                  'All Apps',
                  'Browsers & Social',
                  'Gaming & Video',
                  'Finance & UPI',
                  'Aggressive Filter',
                  'Failover',
                  'Mobile 5G',
                  'Family Devices',
                  'Browsers',
                ]
                    .map((c) => DropdownMenuItem(value: c, child: Text(c)))
                    .toList(),
                onChanged: (v) => setState(() => _preferredContext = v ?? _preferredContext),
              ),
              const SizedBox(height: 16),
              FilledButton(
                onPressed: () {
                  final name = _nameCtrl.text.trim();
                  final ep = _endpointCtrl.text.trim();
                  if (name.isEmpty || ep.isEmpty) return;
                  final monogram = name.length >= 2 ? name.substring(0, 2).toUpperCase() : 'DN';
                  widget.onSave(
                    DnsResolver(
                      id: 'dns_${DateTime.now().millisecondsSinceEpoch}',
                      name: name,
                      monogram: _selectedPreset?.monogram ?? monogram,
                      color: _selectedPreset?.color ?? t.primary,
                      endpoint: ep,
                      hostname: ep.replaceFirst('https://', '').split('/').first,
                      protocol: _protocol,
                      aiRole: _aiRole,
                      preferredContext: _preferredContext,
                      enabled: true,
                      pingMs: _isCustomMode ? 26 : 19,
                      signalBars: 4,
                    ),
                  );
                  Navigator.of(context).pop();
                },
                style: FilledButton.styleFrom(minimumSize: const Size.fromHeight(48)),
                child: const Text('Save to Active DNS Pool'),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
