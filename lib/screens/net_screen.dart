import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import '../models/dns_models.dart';
import '../state/dns_guard_provider.dart';
import '../widgets/usage_charts.dart';

class NetScreen extends StatelessWidget {
  const NetScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final p = context.watch<DnsGuardProvider>();
    final t = p.currentTheme;
    final totalUsedMb = p.appUsages.fold<double>(0, (s, a) => s + a.usedMb);

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 104),
      children: [
        // 1. Built-in VPN Tunnel Card
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Icon(Icons.vpn_lock_rounded, color: t.primary),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text('Built-in VPN Tunnel', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800, fontSize: 15.5)),
                    ),
                    Switch(
                      value: p.vpnTunnelEnabled,
                      onChanged: (v) {
                        p.vpnTunnelEnabled = v;
                        p.notifyListeners();
                      },
                    ),
                  ],
                ),
                Text(
                  '${p.vpnServer} • ${p.vpnProtocol}',
                  style: TextStyle(color: t.textSecondary, fontSize: 12),
                ),
                const SizedBox(height: 6),
                Text(
                  'Note: Android permits one active VpnService slot at a time. UPI & banking apps below use addDisallowedApplication() split-tunnel bypass.',
                  style: TextStyle(color: t.warning, fontSize: 11),
                ),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Kill Switch (Block non-VPN DNS leaks)', style: TextStyle(fontSize: 13)),
                  value: p.killSwitchEnabled,
                  onChanged: (v) {
                    p.killSwitchEnabled = v;
                    p.notifyListeners();
                  },
                ),
                Wrap(
                  spacing: 6,
                  children: p.appUsages
                      .where((a) => a.isUpiBanking)
                      .map((a) => Chip(label: Text('${a.appName} (Bypass)')))
                      .toList(),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),

        // 2. Dual-SIM & Wi-Fi Selectable Cards
        Row(
          children: [
            _NetCard(
              title: 'SIM 1 • Jio 5G',
              detail: '${p.rsrpDbm} dBm • ${p.radioModePillLabel}',
              selected: p.selectedNetworkIndex == 0,
              onTap: () {
                p.selectedNetworkIndex = 0;
                p.notifyListeners();
              },
              theme: t,
            ),
            const SizedBox(width: 8),
            _NetCard(
              title: 'SIM 2 • Airtel 4G+',
              detail: '-96 dBm • LTE',
              selected: p.selectedNetworkIndex == 1,
              onTap: () {
                p.selectedNetworkIndex = 1;
                p.notifyListeners();
              },
              theme: t,
            ),
            const SizedBox(width: 8),
            _NetCard(
              title: 'Wi-Fi 6E',
              detail: '-54 dBm • 5 GHz',
              selected: p.selectedNetworkIndex == 2,
              onTap: () {
                p.selectedNetworkIndex = 2;
                p.notifyListeners();
              },
              theme: t,
            ),
          ],
        ),
        const SizedBox(height: 12),

        // 3. Public IPv4/IPv6 Card
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Text('Public IPv4 / IPv6', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800)),
                    const Spacer(),
                    IconButton(
                      onPressed: () {
                        Clipboard.setData(ClipboardData(text: '${p.publicIpv4} / ${p.publicIpv6}'));
                        ScaffoldMessenger.of(context).showSnackBar(
                          const SnackBar(content: Text('Copied public IP addresses')),
                        );
                      },
                      icon: const Icon(Icons.copy_rounded, size: 18),
                      tooltip: 'Copy IP',
                    ),
                    IconButton(
                      onPressed: p.refreshPublicIp,
                      icon: const Icon(Icons.refresh_rounded, size: 18),
                      tooltip: 'Re-check IP',
                    ),
                  ],
                ),
                Text('IPv4: ${p.publicIpv4}', style: TextStyle(color: t.primary, fontWeight: FontWeight.w600, fontSize: 13)),
                Text('IPv6: ${p.publicIpv6}', style: TextStyle(color: t.textSecondary, fontSize: 12)),
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),

        // 4. Today's Data Usage (Hourly Bars + Donut + Per-App Priority/Throttle)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Text("Today's Data Usage", style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800, fontSize: 15.5)),
                    const Spacer(),
                    Text(
                      '${(totalUsedMb / p.dailyDataCapMb * 100).round()}% of ${(p.dailyDataCapMb / 1024).toStringAsFixed(0)} GB cap',
                      style: TextStyle(color: t.primary, fontSize: 11.5, fontWeight: FontWeight.w700),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                ClipRRect(
                  borderRadius: BorderRadius.circular(4),
                  child: LinearProgressIndicator(
                    value: (totalUsedMb / p.dailyDataCapMb).clamp(0.0, 1.0),
                    minHeight: 6,
                    backgroundColor: t.surfaceElevated,
                    valueColor: AlwaysStoppedAnimation<Color>(
                      totalUsedMb / p.dailyDataCapMb > 0.8 ? t.danger : t.primary,
                    ),
                  ),
                ),
                const SizedBox(height: 12),
                SizedBox(
                  height: 70,
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.end,
                    children: p.hourlyUsageMb.map((v) {
                      return Expanded(
                        child: Container(
                          margin: const EdgeInsets.symmetric(horizontal: 2),
                          height: (v / 180.0 * 64).clamp(6, 64),
                          decoration: BoxDecoration(
                            color: t.primary.withValues(alpha: 0.75),
                            borderRadius: BorderRadius.circular(4),
                          ),
                        ),
                      );
                    }).toList(),
                  ),
                ),
                const SizedBox(height: 14),
                Row(
                  children: [
                    UsageDonutChart(apps: p.appUsages, theme: t),
                    const SizedBox(width: 14),
                    Expanded(
                      child: Column(
                        children: p.appUsages.map((a) {
                          return Row(
                            children: [
                              Container(width: 8, height: 8, decoration: BoxDecoration(color: a.color, shape: BoxShape.circle)),
                              const SizedBox(width: 6),
                              Expanded(child: Text(a.appName, style: TextStyle(color: t.textPrimary, fontSize: 12))),
                              Text('${a.usedMb.round()} MB', style: TextStyle(color: t.textSecondary, fontSize: 11.5)),
                              Switch(
                                value: a.priority == AppPriorityState.priority,
                                onChanged: (prio) => p.setAppPriority(
                                  a.packageName,
                                  prio ? AppPriorityState.priority : AppPriorityState.throttled,
                                ),
                              ),
                            ],
                          );
                        }).toList(),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _NetCard extends StatelessWidget {
  final String title;
  final String detail;
  final bool selected;
  final VoidCallback onTap;
  final dynamic theme;
  const _NetCard({
    required this.title,
    required this.detail,
    required this.selected,
    required this.onTap,
    required this.theme,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Container(
          padding: const EdgeInsets.all(10),
          decoration: BoxDecoration(
            color: selected ? theme.primary.withValues(alpha: 0.14) : theme.surface,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: selected ? theme.primary : theme.border),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(title, style: TextStyle(color: theme.textPrimary, fontWeight: FontWeight.w700, fontSize: 11.5)),
              const SizedBox(height: 4),
              Text(detail, style: TextStyle(color: theme.textSecondary, fontSize: 10)),
            ],
          ),
        ),
      ),
    );
  }
}
