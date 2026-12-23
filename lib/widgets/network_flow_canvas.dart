import 'package:flutter/material.dart';
import '../models/dns_models.dart';
import '../theme/app_themes.dart';

class NetworkFlowCanvas extends StatefulWidget {
  final DnsGuardThemeSpec theme;
  final List<DnsResolver> activeResolvers;
  final bool active;

  const NetworkFlowCanvas({
    super.key,
    required this.theme,
    required this.activeResolvers,
    required this.active,
  });

  @override
  State<NetworkFlowCanvas> createState() => _NetworkFlowCanvasState();
}

class _NetworkFlowCanvasState extends State<NetworkFlowCanvas>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 2200),
    )..repeat();
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final nodes = widget.activeResolvers.take(3).toList();
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: widget.theme.surface,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: widget.theme.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Text(
                'LIVE NETWORK FLOW',
                style: TextStyle(
                  color: widget.theme.textSecondary,
                  fontSize: 11,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 1.2,
                ),
              ),
              const Spacer(),
              Text(
                widget.active ? 'Android → DnsGuard AI → Active DNS' : 'Bypassed',
                style: TextStyle(
                  color: widget.active ? widget.theme.primary : widget.theme.danger,
                  fontSize: 11,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          SizedBox(
            height: 112,
            width: double.infinity,
            child: AnimatedBuilder(
              animation: _controller,
              builder: (_, __) => CustomPaint(
                painter: _FlowPainter(
                  t: _controller.value,
                  theme: widget.theme,
                  nodes: nodes,
                  active: widget.active,
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

class _FlowPainter extends CustomPainter {
  final double t;
  final DnsGuardThemeSpec theme;
  final List<DnsResolver> nodes;
  final bool active;

  _FlowPainter({
    required this.t,
    required this.theme,
    required this.nodes,
    required this.active,
  });

  @override
  void paint(Canvas canvas, Size size) {
    final src = Offset(28, size.height / 2);
    final ai = Offset(size.width * 0.44, size.height / 2);

    final linePaint = Paint()
      ..color = theme.border
      ..strokeWidth = 2.0;

    canvas.drawLine(src, ai, linePaint);

    if (active) {
      final p1 = Offset.lerp(src, ai, t)!;
      canvas.drawCircle(p1, 4.5, Paint()..color = theme.primary);
    }

    final count = nodes.isEmpty ? 1 : nodes.length;
    for (int i = 0; i < count; i++) {
      final y = size.height * ((i + 1) / (count + 1));
      final dst = Offset(size.width - 78, y);
      final nodeColor = nodes.isEmpty ? theme.primary : nodes[i].color;
      canvas.drawLine(
        ai,
        dst,
        Paint()
          ..color = nodeColor.withValues(alpha: 0.45)
          ..strokeWidth = 1.8,
      );
      if (active) {
        final phase = (t + i * 0.28) % 1.0;
        final pkt = Offset.lerp(ai, dst, phase)!;
        canvas.drawCircle(pkt, 4.0, Paint()..color = nodeColor);
      }

      canvas.drawCircle(dst, 11, Paint()..color = nodeColor.withValues(alpha: 0.2));
      canvas.drawCircle(
        dst,
        11,
        Paint()
          ..color = nodeColor
          ..style = PaintingStyle.stroke
          ..strokeWidth = 1.6,
      );

      final label = nodes.isEmpty ? 'DNS' : '${nodes[i].monogram} ${nodes[i].pingMs}ms';
      _drawText(canvas, label, Offset(dst.dx + 16, dst.dy - 7), theme.textPrimary, 10.5);
    }

    // Android & AI nodes
    canvas.drawCircle(src, 14, Paint()..color = theme.surfaceElevated);
    canvas.drawCircle(
      src,
      14,
      Paint()
        ..color = theme.secondary
        ..style = PaintingStyle.stroke
        ..strokeWidth = 1.8,
    );
    _drawText(canvas, 'AND', Offset(src.dx - 11, src.dy - 6), theme.textPrimary, 9.5);

    canvas.drawCircle(ai, 18, Paint()..color = theme.primary.withValues(alpha: 0.18));
    canvas.drawCircle(
      ai,
      18,
      Paint()
        ..color = theme.primary
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2.0,
    );
    _drawText(canvas, 'AI', Offset(ai.dx - 6, ai.dy - 7), theme.primary, 11);
  }

  void _drawText(Canvas canvas, String text, Offset pos, Color color, double fontSize) {
    final tp = TextPainter(
      text: TextSpan(
        text: text,
        style: TextStyle(color: color, fontSize: fontSize, fontWeight: FontWeight.w700),
      ),
      textDirection: TextDirection.ltr,
    )..layout();
    tp.paint(canvas, pos);
  }

  @override
  bool shouldRepaint(covariant _FlowPainter old) => old.t != t || old.active != active;
}
