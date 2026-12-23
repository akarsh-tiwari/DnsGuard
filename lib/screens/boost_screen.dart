import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import '../models/dns_models.dart';
import '../services/native_bridge.dart';
import '../state/dns_guard_provider.dart';
import '../widgets/speedometer_gauge.dart';
import '../widgets/usage_charts.dart';

class BoostScreen extends StatefulWidget {
  const BoostScreen({super.key});

  @override
  State<BoostScreen> createState() => _BoostScreenState();
}

class _BoostScreenState extends State<BoostScreen> {
  bool _showTowerNote = false;
  bool _showPhoneInfoGuide = false;

  String _formatCountdown(int sec) {
    final m = (sec ~/ 60).toString().padLeft(2, '0');
    final s = (sec % 60).toString().padLeft(2, '0');
    return '$m:$s';
  }

  @override
  Widget build(BuildContext context) {
    final p = context.watch<DnsGuardProvider>();
    final t = p.currentTheme;

    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 10, 16, 104),
      children: [
        // 1. Weak-Network Auto-Boost & Area Condition Simulator
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Icon(Icons.bolt_rounded, color: t.primary),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        'Weak-Network Auto-Boost',
                        style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800, fontSize: 15.5),
                      ),
                    ),
                    Switch(
                      value: p.weakNetworkAutoBoost,
                      onChanged: (v) {
                        p.weakNetworkAutoBoost = v;
                        p.notifyListeners();
                      },
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                Text('Area Network Condition Monitor / Simulator', style: TextStyle(color: t.textSecondary, fontSize: 12)),
                const SizedBox(height: 8),
                Wrap(
                  spacing: 8,
                  children: [
                    ChoiceChip(
                      label: const Text('Clear Signal'),
                      selected: p.areaCondition == AreaNetworkCondition.clearSignal,
                      onSelected: (_) => p.setAreaCondition(AreaNetworkCondition.clearSignal),
                    ),
                    ChoiceChip(
                      label: const Text('Crowded Tower'),
                      selected: p.areaCondition == AreaNetworkCondition.crowdedTower,
                      onSelected: (_) => p.setAreaCondition(AreaNetworkCondition.crowdedTower),
                    ),
                    ChoiceChip(
                      label: const Text('High Packet Loss'),
                      selected: p.areaCondition == AreaNetworkCondition.highPacketLoss,
                      onSelected: (_) => p.setAreaCondition(AreaNetworkCondition.highPacketLoss),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),

        // 2. On-Device App Priority Queue
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('On-Device App Priority Queue', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800, fontSize: 15.5)),
                const SizedBox(height: 8),
                for (final app in p.appUsages)
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 5),
                    child: Row(
                      children: [
                        Expanded(
                          child: Text(app.appName, style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w600)),
                        ),
                        SegmentedButton<AppPriorityState>(
                          style: const ButtonStyle(visualDensity: VisualDensity.compact),
                          segments: const [
                            ButtonSegment(value: AppPriorityState.priority, label: Text('Priority')),
                            ButtonSegment(value: AppPriorityState.throttled, label: Text('Throttle')),
                          ],
                          selected: {
                            app.priority == AppPriorityState.throttled
                                ? AppPriorityState.throttled
                                : AppPriorityState.priority,
                          },
                          onSelectionChanged: (s) => p.setAppPriority(app.packageName, s.first),
                        ),
                      ],
                    ),
                  ),
                const SizedBox(height: 8),
                InkWell(
                  onTap: () => setState(() => _showTowerNote = !_showTowerNote),
                  child: Row(
                    children: [
                      Icon(Icons.info_outline, size: 16, color: t.warning),
                      const SizedBox(width: 6),
                      Expanded(
                        child: Text(
                          'Honest Note: Carrier tower priority limits & Home Wi-Fi QoS/SQM tip',
                          style: TextStyle(color: t.warning, fontSize: 11.5, fontWeight: FontWeight.w600),
                        ),
                      ),
                      Icon(_showTowerNote ? Icons.expand_less : Icons.expand_more, size: 18, color: t.warning),
                    ],
                  ),
                ),
                if (_showTowerNote) ...[
                  const SizedBox(height: 8),
                  Text(
                    'Android apps cannot override cellular tower QCI/5QI carrier scheduling. DnsGuard prioritizes local DNS resolution queues and throttles noisy background connections on-device. Tip: For home Wi-Fi, enable SQM (CAKE / fq_codel) QoS on your router to eliminate bufferbloat.',
                    style: TextStyle(color: t.textSecondary, fontSize: 12),
                  ),
                ],
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),

        // 3. Auto Speed Test Scheduler
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Text('Auto Speed Test Scheduler', style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800, fontSize: 15.5)),
                    const Spacer(),
                    Switch(
                      value: p.autoSpeedTestEnabled,
                      onChanged: (v) {
                        p.autoSpeedTestEnabled = v;
                        p.notifyListeners();
                      },
                    ),
                  ],
                ),
                Center(
                  child: SpeedometerGauge(
                    mbps: p.liveGaugeMbps,
                    theme: t,
                    isRunning: p.isRunningSpeedTest,
                  ),
                ),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: p.isRunningSpeedTest ? null : p.runSpeedTestNow,
                        icon: const Icon(Icons.play_arrow_rounded),
                        label: Text(p.isRunningSpeedTest ? 'Running...' : 'Run Speed Test Now'),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Container(
                      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                      decoration: BoxDecoration(
                        color: t.surfaceElevated,
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: Text(
                        'Next ${_formatCountdown(p.countdownSeconds)}',
                        style: TextStyle(color: t.primary, fontWeight: FontWeight.w700, fontSize: 12),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Wi-Fi-only burst tests', style: TextStyle(fontSize: 13)),
                  value: p.wifiOnlyBurst,
                  onChanged: (v) {
                    p.wifiOnlyBurst = v;
                    p.notifyListeners();
                  },
                ),
                const SizedBox(height: 8),
                SparklineTrendChart(
                  values: p.speedHistory.map((e) => e.downloadMbps).toList(),
                  theme: t,
                ),
                const SizedBox(height: 8),
                for (final h in p.speedHistory.reversed.take(3))
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: 3),
                    child: Row(
                      children: [
                        Text(h.networkLabel, style: TextStyle(color: t.textSecondary, fontSize: 11.5)),
                        const Spacer(),
                        Text(
                          '↓ ${h.downloadMbps} Mbps  ↑ ${h.uploadMbps} Mbps  ${h.pingMs}ms',
                          style: TextStyle(color: t.textPrimary, fontSize: 11.5, fontWeight: FontWeight.w600),
                        ),
                      ],
                    ),
                  ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 12),

        // 4. AT THE BOTTOM OF BOOST TAB: Force 5G / Force LTE (Radio Mode Lock)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Icon(Icons.cell_tower_rounded, color: t.primary),
                    const SizedBox(width: 8),
                    Expanded(
                      child: Text(
                        'Force 5G / Force LTE (Radio Mode Lock)',
                        style: TextStyle(color: t.textPrimary, fontWeight: FontWeight.w800, fontSize: 15),
                      ),
                    ),
                  ],
                ),
                const SizedBox(height: 10),
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    ChoiceChip(
                      label: const Text('Auto'),
                      selected: p.radioMode == RadioMode.auto,
                      onSelected: (_) => p.setRadioMode(RadioMode.auto),
                    ),
                    ChoiceChip(
                      label: const Text('Force 5G (NR_ONLY)'),
                      selected: p.radioMode == RadioMode.nrOnly,
                      onSelected: (_) => p.setRadioMode(RadioMode.nrOnly),
                    ),
                    ChoiceChip(
                      label: const Text('Force LTE (LTE_ONLY)'),
                      selected: p.radioMode == RadioMode.lteOnly,
                      onSelected: (_) => p.setRadioMode(RadioMode.lteOnly),
                    ),
                    ChoiceChip(
                      label: const Text('5G/4G Pref (NR_LTE)'),
                      selected: p.radioMode == RadioMode.nrLte,
                      onSelected: (_) => p.setRadioMode(RadioMode.nrLte),
                    ),
                  ],
                ),
                const SizedBox(height: 12),
                Container(
                  padding: const EdgeInsets.all(12),
                  decoration: BoxDecoration(
                    color: t.surfaceElevated,
                    borderRadius: BorderRadius.circular(14),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Live Band: ${p.activeBand} • RSRP: ${p.rsrpDbm} dBm',
                          style: TextStyle(color: t.textPrimary, fontSize: 12.5, fontWeight: FontWeight.w600)),
                      const SizedBox(height: 4),
                      Text(
                        p.radioMode == RadioMode.nrOnly || p.radioMode == RadioMode.lteOnly
                            ? 'Strict Fallback-Blocked Active (non-root guided mode)'
                            : 'Standard carrier fallback enabled',
                        style: TextStyle(color: t.primary, fontSize: 11.5),
                      ),
                    ],
                  ),
                ),
                if (p.radioMode == RadioMode.nrOnly) ...[
                  const SizedBox(height: 10),
                  Container(
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: t.danger.withValues(alpha: 0.14),
                      borderRadius: BorderRadius.circular(14),
                      border: Border.all(color: t.danger.withValues(alpha: 0.5)),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'VoNR Call Alert & No-5G Safety Warning',
                          style: TextStyle(color: t.danger, fontWeight: FontWeight.w800, fontSize: 12.5),
                        ),
                        const SizedBox(height: 4),
                        Text(
                          'In NR_ONLY mode, voice calls fail unless your carrier supports VoNR (Voice over 5G). If 5G drops in your area, switch back immediately.',
                          style: TextStyle(color: t.textPrimary, fontSize: 12),
                        ),
                        const SizedBox(height: 8),
                        OutlinedButton(
                          onPressed: () => p.setRadioMode(RadioMode.auto),
                          child: const Text('Switch Back to Auto'),
                        ),
                      ],
                    ),
                  ),
                ],
                const SizedBox(height: 12),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: () async {
                          final res = await DnsGuardNativeBridge.launchRadioPhoneInfo();
                          if (context.mounted) {
                            ScaffoldMessenger.of(context).showSnackBar(
                              SnackBar(content: Text(res['message']?.toString() ?? 'Opening Phone Info...')),
                            );
                          }
                        },
                        icon: const Icon(Icons.dialpad_rounded, size: 18),
                        label: const Text('Open Phone Info (*#*#4636#*#*)'),
                      ),
                    ),
                  ],
                ),
                TextButton.icon(
                  onPressed: () => setState(() => _showPhoneInfoGuide = !_showPhoneInfoGuide),
                  icon: Icon(_showPhoneInfoGuide ? Icons.expand_less : Icons.help_outline, size: 16),
                  label: const Text('Copyable Step-by-Step Guide'),
                ),
                if (_showPhoneInfoGuide)
                  Container(
                    padding: const EdgeInsets.all(12),
                    decoration: BoxDecoration(
                      color: t.background,
                      borderRadius: BorderRadius.circular(12),
                      border: Border.all(color: t.border),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          '1. Open Phone Info via button above or dial *#*#4636#*#*\n'
                          '2. Tap "Phone Information" and select active SIM slot\n'
                          '3. Under "Set Preferred Network Type", pick NR only / LTE only / NR/LTE',
                          style: TextStyle(color: t.textSecondary, fontSize: 12),
                        ),
                        const SizedBox(height: 6),
                        TextButton.icon(
                          onPressed: () {
                            Clipboard.setData(const ClipboardData(text: '*#*#4636#*#*'));
                            ScaffoldMessenger.of(context).showSnackBar(
                              const SnackBar(content: Text('Copied *#*#4636#*#* to clipboard')),
                            );
                          },
                          icon: const Icon(Icons.copy, size: 14),
                          label: const Text('Copy Dial Code'),
                        ),
                      ],
                    ),
                  ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}
