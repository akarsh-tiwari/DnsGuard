import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../models/dns_models.dart';
import '../theme/app_themes.dart';

class SparklineTrendChart extends StatelessWidget {
  final List<double> values;
  final DnsGuardThemeSpec theme;

  const SparklineTrendChart({
    super.key,
    required this.values,
    required this.theme,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 64,
      width: double.infinity,
      child: CustomPaint(painter: _SparklinePainter(values: values, theme: theme)),
    );
  }
}

class _SparklinePainter extends CustomPainter {
  final List<double> values;
  final DnsGuardThemeSpec theme;
  _SparklinePainter({required this.values, required this.theme});

  @override
  void paint(Canvas canvas, Size size) {
    if (values.length < 2) return;
    final maxV = values.reduce(math.max);
    final minV = values.reduce(math.min);
    final span = math.max(1.0, maxV - minV);

    final path = Path();
    final fill = Path();
    for (int i = 0; i < values.length; i++) {
      final x = size.width * (i / (values.length - 1));
      final y = size.height - ((values[i] - minV) / span) * (size.height - 12) - 6;
      if (i == 0) {
        path.moveTo(x, y);
        fill.moveTo(x, size.height);
        fill.lineTo(x, y);
      } else {
        path.lineTo(x, y);
        fill.lineTo(x, y);
      }
    }
    fill.lineTo(size.width, size.height);
    fill.close();

    canvas.drawPath(
      fill,
      Paint()
        ..shader = LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [theme.primary.withValues(alpha: 0.32), Colors.transparent],
        ).createShader(Rect.fromLTWH(0, 0, size.width, size.height)),
    );
    canvas.drawPath(
      path,
      Paint()
        ..color = theme.primary
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.5,
    );
  }

  @override
  bool shouldRepaint(covariant _SparklinePainter old) => old.values != values;
}

class UsageDonutChart extends StatelessWidget {
  final List<AppUsageRecord> apps;
  final DnsGuardThemeSpec theme;

  const UsageDonutChart({super.key, required this.apps, required this.theme});

  @override
  Widget build(BuildContext context) {
    final total = apps.fold<double>(0, (s, a) => s + a.usedMb);
    return SizedBox(
      width: 120,
      height: 120,
      child: CustomPaint(
        painter: _DonutPainter(apps: apps, total: total),
        child: Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                '${(total / 1024).toStringAsFixed(2)} GB',
                style: TextStyle(
                  color: theme.textPrimary,
                  fontWeight: FontWeight.w800,
                  fontSize: 13,
                ),
              ),
              Text(
                'Today',
                style: TextStyle(color: theme.textSecondary, fontSize: 10),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _DonutPainter extends CustomPainter {
  final List<AppUsageRecord> apps;
  final double total;
  _DonutPainter({required this.apps, required this.total});

  @override
  void paint(Canvas canvas, Size size) {
    if (total <= 0) return;
    final rect = Rect.fromLTWH(10, 10, size.width - 20, size.height - 20);
    double start = -math.pi / 2;
    for (final app in apps) {
      final sweep = (app.usedMb / total) * math.pi * 2;
      canvas.drawArc(
        rect,
        start,
        math.max(0.05, sweep - 0.04),
        false,
        Paint()
          ..color = app.color
          ..style = PaintingStyle.stroke
          ..strokeWidth = 14
          ..strokeCap = StrokeCap.butt,
      );
      start += sweep;
    }
  }

  @override
  bool shouldRepaint(covariant _DonutPainter old) => old.total != total;
}
