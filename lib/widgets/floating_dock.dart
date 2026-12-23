import 'dart:ui';
import 'package:flutter/material.dart';
import '../theme/app_themes.dart';

class FloatingCapsuleDock extends StatelessWidget {
  final int currentIndex;
  final DnsGuardThemeSpec theme;
  final ValueChanged<int> onSelect;

  const FloatingCapsuleDock({
    super.key,
    required this.currentIndex,
    required this.theme,
    required this.onSelect,
  });

  static const _tabs = [
    (icon: Icons.radar_rounded, label: 'Home'),
    (icon: Icons.dns_rounded, label: 'Pool'),
    (icon: Icons.bolt_rounded, label: 'Boost'),
    (icon: Icons.lan_rounded, label: 'Net'),
    (icon: Icons.terminal_rounded, label: 'Logs'),
  ];

  @override
  Widget build(BuildContext context) {
    return SafeArea(
      top: false,
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(32),
          child: BackdropFilter(
            filter: ImageFilter.blur(sigmaX: 18, sigmaY: 18),
            child: Container(
              height: 64,
              decoration: BoxDecoration(
                color: theme.surface.withValues(alpha: 0.86),
                borderRadius: BorderRadius.circular(32),
                border: Border.all(color: theme.border, width: 1.2),
              ),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                children: List.generate(_tabs.length, (i) {
                  final selected = i == currentIndex;
                  final item = _tabs[i];
                  return InkWell(
                    onTap: () => onSelect(i),
                    borderRadius: BorderRadius.circular(24),
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 220),
                      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
                      decoration: BoxDecoration(
                        color: selected
                            ? theme.primary.withValues(alpha: 0.18)
                            : Colors.transparent,
                        borderRadius: BorderRadius.circular(24),
                      ),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(
                            item.icon,
                            size: 21,
                            color: selected ? theme.primary : theme.textSecondary,
                          ),
                          const SizedBox(height: 2),
                          Text(
                            item.label,
                            style: TextStyle(
                              fontSize: 10.5,
                              fontWeight: selected ? FontWeight.w800 : FontWeight.w500,
                              color: selected ? theme.primary : theme.textSecondary,
                            ),
                          ),
                        ],
                      ),
                    ),
                  );
                }),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
