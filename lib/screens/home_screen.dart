import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../state/dns_guard_provider.dart';
import '../widgets/network_flow_canvas.dart';
import '../widgets/radar_shield_orb.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final p = context.watch<DnsGuardProvider>();
    final t = p.currentTheme;

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 104),
      children: [
        if (p.isWeakSignal)
          Container(
            margin: const EdgeInsets.only(bottom: 12),
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: t.warning.withValues(alpha: 0.14),
              borderRadius: BorderRadius.circular(16),
              border: Border.all(color: t.warning.withValues(alpha: 0.5)),
            ),
            child: Row(
              children: [
                Icon(Icons.signal_cellular_alt_1_bar_rounded, color: t.warning),
                const SizedBox(width: 10),
                Expanded(
                  child: Text(
                    'Weak signal (${p.rsrpDbm} dBm) — Auto-Boost switched to Parallel Race & throttled background apps.',
                    style: TextStyle(color: t.textPrimary, fontSize: 12.5),
                  ),
                ),
              ],
            ),
          ),
        Center(
          child: Column(
            children: [
              Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
                    decoration: BoxDecoration(
                      color: t.surfaceElevated,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: t.primary.withValues(alpha: 0.5)),
                    ),
                    child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Icon(Icons.cell_tower_rounded, size: 14, color: t.primary),
                        const SizedBox(width: 6),
                        Text(
                          'RADIO: ${p.radioModePillLabel}',
                          style: TextStyle(
                            color: t.primary,
                            fontSize: 11,
                            fontWeight: FontWeight.w800,
                            letterSpacing: 0.8,
                          ),
                        ),
                      ],
                    ),
                  ),
                  if (p.isPreviewFallback) ...[
                    const SizedBox(width: 8),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                      decoration: BoxDecoration(
                        color: t.surfaceElevated,
                        borderRadius: BorderRadius.circular(20),
                        border: Border.all(color: t.border),
                      ),
                      child: Text(
                        'Preview Mode',
                        style: TextStyle(color: t.textSecondary, fontSize: 10.5),
                      ),
                    ),
                  ],
                ],
              ),
              const SizedBox(height: 16),
              RadarShieldOrb(
                active: p.shieldActive,
                theme: t,
                onToggle: p.toggleShield,
              ),
            ],
          ),
        ),
        const SizedBox(height: 18),
        Row(
          children: [
            _MetricCard(label: 'AVG PING', value: '${p.avgPingMs} ms', accent: t.primary, theme: t),
            const SizedBox(width: 10),
            _MetricCard(label: 'BLOCKED TODAY', value: '${p.blockedToday}', accent: t.danger, theme: t),
            const SizedBox(width: 10),
            _MetricCard(label: 'ACTIVE DNS', value: '${p.activeDnsCount}', accent: t.success, theme: t),
          ],
        ),
        const SizedBox(height: 14),
        Row(
          children: [
            Expanded(
              child: _QuickActionTile(
                icon: Icons.speed_rounded,
                title: 'Race All DNS',
                subtitle: p.isRacing ? 'Probing...' : 'Benchmark pool',
                onTap: () {
                  p.setTab(1);
                  p.raceAllResolvers();
                },
                theme: t,
              ),
            ),
            const SizedBox(width: 10),
            Expanded(
              child: _QuickActionTile(
                icon: Icons.cell_tower_rounded,
                title: 'Force 5G / LTE',
                subtitle: p.radioModePillLabel,
                onTap: () => p.setTab(2),
                theme: t,
              ),
            ),
          ],
        ),
        const SizedBox(height: 14),
        NetworkFlowCanvas(
          theme: t,
          activeResolvers: p.resolvers.where((r) => r.enabled).toList(),
          active: p.shieldActive,
        ),
      ],
    );
  }
}

class _MetricCard extends StatelessWidget {
  final String label;
  final String value;
  final Color accent;
  final dynamic theme;
  const _MetricCard({required this.label, required this.value, required this.accent, required this.theme});

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 14, horizontal: 10),
        decoration: BoxDecoration(
          color: theme.surface,
          borderRadius: BorderRadius.circular(18),
          border: Border.all(color: theme.border),
        ),
        child: Column(
          children: [
            Text(
              value,
              style: TextStyle(color: accent, fontSize: 20, fontWeight: FontWeight.w800),
            ),
            const SizedBox(height: 4),
            Text(
              label,
              style: TextStyle(color: theme.textSecondary, fontSize: 9.5, fontWeight: FontWeight.w700),
            ),
          ],
        ),
      ),
    );
  }
}

class _QuickActionTile extends StatelessWidget {
  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;
  final dynamic theme;
  const _QuickActionTile({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.onTap,
    required this.theme,
  });

  @override
  Widget build(BuildContext context) {
    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(18),
      child: Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: theme.surface,
          borderRadius: BorderRadius.circular(18),
          border: Border.all(color: theme.border),
        ),
        child: Row(
          children: [
            Icon(icon, color: theme.primary, size: 22),
            const SizedBox(width: 10),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(title, style: TextStyle(color: theme.textPrimary, fontWeight: FontWeight.w700, fontSize: 13)),
                  Text(subtitle, style: TextStyle(color: theme.textSecondary, fontSize: 11)),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}
