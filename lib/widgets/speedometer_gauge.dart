import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../theme/app_themes.dart';

class SpeedometerGauge extends StatelessWidget {
  final double mbps;
  final DnsGuardThemeSpec theme;
  final bool isRunning;

  const SpeedometerGauge({
    super.key,
    required this.mbps,
    required this.theme,
    required this.isRunning,
  });

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 155,
      width: 220,
      child: CustomPaint(
        painter: _GaugePainter(
          fraction: (mbps / 300.0).clamp(0.0, 1.0),
          theme: theme,
        ),
        child: Align(
          alignment: const Alignment(0, 0.55),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(
                mbps.toStringAsFixed(1),
                style: TextStyle(
                  color: theme.textPrimary,
                  fontSize: 30,
                  fontWeight: FontWeight.w800,
                ),
              ),
              Text(
                isRunning ? 'TESTING Mbps...' : 'Mbps DOWN',
                style: TextStyle(
                  color: theme.primary,
                  fontSize: 11,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 1.0,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _GaugePainter extends CustomPainter {
  final double fraction;
  final DnsGuardThemeSpec theme;

  _GaugePainter({required this.fraction, required this.theme});

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height * 0.78);
    final radius = size.width * 0.42;
    final rect = Rect.fromCircle(center: center, radius: radius);

    canvas.drawArc(
      rect,
      math.pi,
      math.pi,
      false,
      Paint()
        ..color = theme.border
        ..style = PaintingStyle.stroke
        ..strokeCap = StrokeCap.round
        ..strokeWidth = 14,
    );

    canvas.drawArc(
      rect,
      math.pi,
      math.pi * fraction,
      false,
      Paint()
        ..shader = LinearGradient(
          colors: [theme.secondary, theme.primary, theme.tertiary],
        ).createShader(rect)
        ..style = PaintingStyle.stroke
        ..strokeCap = StrokeCap.round
        ..strokeWidth = 14,
    );

    final angle = math.pi + math.pi * fraction;
    final tip = Offset(
      center.dx + math.cos(angle) * (radius - 14),
      center.dy + math.sin(angle) * (radius - 14),
    );
    canvas.drawLine(
      center,
      tip,
      Paint()
        ..color = theme.textPrimary
        ..strokeWidth = 3.0
        ..strokeCap = StrokeCap.round,
    );
    canvas.drawCircle(center, 6, Paint()..color = theme.primary);
  }

  @override
  bool shouldRepaint(covariant _GaugePainter old) => old.fraction != fraction;
}
