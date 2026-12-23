import 'dart:math' as math;
import 'package:flutter/material.dart';
import '../theme/app_themes.dart';

class RadarShieldOrb extends StatefulWidget {
  final bool active;
  final DnsGuardThemeSpec theme;
  final VoidCallback onToggle;

  const RadarShieldOrb({
    super.key,
    required this.active,
    required this.theme,
    required this.onToggle,
  });

  @override
  State<RadarShieldOrb> createState() => _RadarShieldOrbState();
}

class _RadarShieldOrbState extends State<RadarShieldOrb>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 3),
    )..repeat();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final accent = widget.active ? widget.theme.primary : widget.theme.danger;
    return GestureDetector(
      onTap: widget.onToggle,
      child: SizedBox(
        width: 196,
        height: 196,
        child: AnimatedBuilder(
          animation: _controller,
          builder: (_, __) => CustomPaint(
            painter: _RadarOrbPainter(
              progress: _controller.value,
              accent: accent,
              surface: widget.theme.surfaceElevated,
              active: widget.active,
            ),
            child: Center(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Icon(
                    widget.active ? Icons.shield_rounded : Icons.gpp_bad_rounded,
                    size: 46,
                    color: accent,
                  ),
                  const SizedBox(height: 6),
                  Text(
                    widget.active ? 'PROTECTED' : 'PAUSED',
                    style: TextStyle(
                      color: widget.theme.textPrimary,
                      fontWeight: FontWeight.w800,
                      fontSize: 13,
                      letterSpacing: 1.5,
                    ),
                  ),
                  Text(
                    widget.active ? 'Tap to pause' : 'Tap to arm',
                    style: TextStyle(
                      color: widget.theme.textSecondary,
                      fontSize: 11,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _RadarOrbPainter extends CustomPainter {
  final double progress;
  final Color accent;
  final Color surface;
  final bool active;

  _RadarOrbPainter({
    required this.progress,
    required this.accent,
    required this.surface,
    required this.active,
  });

  @override
  void paint(Canvas canvas, Size size) {
    final center = Offset(size.width / 2, size.height / 2);
    final maxR = size.width / 2;

    if (active) {
      for (int i = 0; i < 2; i++) {
        final p = (progress + i * 0.5) % 1.0;
        final r = maxR * (0.55 + p * 0.45);
        canvas.drawCircle(
          center,
          r,
          Paint()
            ..color = accent.withValues(alpha: (1.0 - p) * 0.35)
            ..style = PaintingStyle.stroke
            ..strokeWidth = 2.0,
        );
      }
      final sweepPaint = Paint()
        ..shader = SweepGradient(
          startAngle: 0,
          endAngle: math.pi * 2,
          colors: [
            Colors.transparent,
            accent.withValues(alpha: 0.32),
            Colors.transparent,
          ],
          stops: const [0.0, 0.25, 0.5],
          transform: GradientRotation(progress * math.pi * 2),
        ).createShader(Rect.fromCircle(center: center, radius: maxR * 0.85));
      canvas.drawCircle(center, maxR * 0.82, sweepPaint);
    }

    canvas.drawCircle(center, maxR * 0.62, Paint()..color = surface);
    canvas.drawCircle(
      center,
      maxR * 0.62,
      Paint()
        ..color = accent.withValues(alpha: 0.75)
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.2,
    );
  }

  @override
  bool shouldRepaint(covariant _RadarOrbPainter old) =>
      old.progress != progress || old.active != active || old.accent != accent;
}
