import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../models/dns_models.dart';
import '../state/dns_guard_provider.dart';
import '../widgets/add_dns_sheet.dart';

class PoolScreen extends StatelessWidget {
  const PoolScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final p = context.watch<DnsGuardProvider>();
    final t = p.currentTheme;

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 104),
      children: [
        Row(
          children: [
            Text(
              'Multi-DNS Pool',
              style: TextStyle(color: t.textPrimary, fontSize: 20, fontWeight: FontWeight.w800),
            ),
            const Spacer(),
            FilledButton.tonalIcon(
              onPressed: p.isRacing ? null : p.raceAllResolvers,
              icon: Icon(p.isRacing ? Icons.hourglass_top : Icons.flash_on_rounded, size: 16),
              label: Text(p.isRacing ? 'Racing...' : 'Race All'),
            ),
            const SizedBox(width: 8),
            IconButton.filled(
              onPressed: () {
                showModalBottomSheet(
                  context: context,
                  isScrollControlled: true,
                  backgroundColor: Colors.transparent,
                  builder: (_) => AddDnsBottomSheet(theme: t, onSave: p.addResolver),
                );
              },
              icon: const Icon(Icons.add),
              tooltip: 'Add DNS Resolver',
            ),
          ],
        ),
        const SizedBox(height: 12),
        SegmentedButton<RoutingMode>(
          segments: const [
            ButtonSegment(value: RoutingMode.parallelRace, label: Text('Parallel Race')),
            ButtonSegment(value: RoutingMode.aiSplitConsensus, label: Text('AI Split')),
            ButtonSegment(value: RoutingMode.failoverChain, label: Text('Failover')),
          ],
          selected: {p.routingMode},
          onSelectionChanged: (s) => p.setRoutingMode(s.first),
        ),
        const SizedBox(height: 14),
        for (final r in p.resolvers)
          Container(
            margin: const EdgeInsets.only(bottom: 10),
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: t.surface,
              borderRadius: BorderRadius.circular(18),
              border: Border.all(
                color: r.enabled ? r.color.withValues(alpha: 0.45) : t.border,
              ),
            ),
            child: Row(
              children: [
                CircleAvatar(
                  radius: 22,
                  backgroundColor: r.color.withValues(alpha: 0.2),
                  child: Text(
                    r.monogram,
                    style: TextStyle(color: r.color, fontWeight: FontWeight.w800, fontSize: 14),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(r.name, style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w700, fontSize: 14.5)),
                      const SizedBox(height: 2),
                      Text(
                        '${r.protocol.name.toUpperCase()} • ${r.hostname}',
                        style: TextStyle(color: t.textSecondary, fontSize: 11),
                        overflow: TextOverflow.ellipsis,
                      ),
                      const SizedBox(height: 6),
                      Row(
                        children: [
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                            decoration: BoxDecoration(
                              color: r.color.withValues(alpha: 0.16),
                              borderRadius: BorderRadius.circular(8),
                            ),
                            child: Text(
                              r.aiRole,
                              style: TextStyle(color: r.color, fontSize: 10, fontWeight: FontWeight.w700),
                            ),
                          ),
                          const SizedBox(width: 8),
                          _SignalBars(bars: r.signalBars, color: t.success, inactive: t.border),
                          const SizedBox(width: 6),
                          Text(
                            '${r.pingMs} ms',
                            style: TextStyle(color: t.textPrimary, fontSize: 11.5, fontWeight: FontWeight.w700),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
                Switch(
                  value: r.enabled,
                  onChanged: (_) => p.toggleResolver(r.id),
                ),
              ],
            ),
          ),
      ],
    );
  }
}

class _SignalBars extends StatelessWidget {
  final int bars;
  final Color color;
  final Color inactive;
  const _SignalBars({required this.bars, required this.color, required this.inactive});

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.end,
      children: List.generate(4, (i) {
        return Container(
          width: 3,
          height: 5.0 + i * 3.0,
          margin: const EdgeInsets.only(right: 2),
          decoration: BoxDecoration(
            color: i < bars ? color : inactive,
            borderRadius: BorderRadius.circular(2),
          ),
        );
      }),
    );
  }
}
