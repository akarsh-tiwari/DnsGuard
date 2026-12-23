import 'package:flutter/material.dart';

enum DnsGuardThemeId {
  titanium,
  aurora,
  porcelain,
  tactical,
  velvetEmber,
}

class DnsGuardThemeSpec {
  final DnsGuardThemeId id;
  final String name;
  final String tagline;
  final Brightness brightness;
  final Color background;
  final Color surface;
  final Color surfaceElevated;
  final Color primary;
  final Color secondary;
  final Color tertiary;
  final Color danger;
  final Color warning;
  final Color success;
  final Color textPrimary;
  final Color textSecondary;
  final Color border;

  const DnsGuardThemeSpec({
    required this.id,
    required this.name,
    required this.tagline,
    required this.brightness,
    required this.background,
    required this.surface,
    required this.surfaceElevated,
    required this.primary,
    required this.secondary,
    required this.tertiary,
    required this.danger,
    required this.warning,
    required this.success,
    required this.textPrimary,
    required this.textSecondary,
    required this.border,
  });

  ThemeData toThemeData() {
    final isDark = brightness == Brightness.dark;
    return ThemeData(
      useMaterial3: true,
      brightness: brightness,
      scaffoldBackgroundColor: background,
      colorScheme: ColorScheme(
        brightness: brightness,
        primary: primary,
        onPrimary: isDark ? const Color(0xFF041016) : Colors.white,
        secondary: secondary,
        onSecondary: isDark ? Colors.black : Colors.white,
        tertiary: tertiary,
        onTertiary: Colors.white,
        error: danger,
        onError: Colors.white,
        surface: surface,
        onSurface: textPrimary,
        surfaceContainerHighest: surfaceElevated,
        outline: border,
      ),
      cardTheme: CardThemeData(
        color: surface,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(20),
          side: BorderSide(color: border, width: 1),
        ),
      ),
      textTheme: TextTheme(
        headlineMedium: TextStyle(
          color: textPrimary,
          fontWeight: FontWeight.w700,
          letterSpacing: -0.5,
        ),
        titleMedium: TextStyle(
          color: textPrimary,
          fontWeight: FontWeight.w600,
        ),
        bodyMedium: TextStyle(color: textPrimary),
        bodySmall: TextStyle(color: textSecondary),
      ),
    );
  }
}

class DnsGuardThemes {
  static const List<DnsGuardThemeSpec> all = [
    DnsGuardThemeSpec(
      id: DnsGuardThemeId.titanium,
      name: 'Titanium',
      tagline: 'OLED dark + electric cyan',
      brightness: Brightness.dark,
      background: Color(0xFF05080F),
      surface: Color(0xFF0E1420),
      surfaceElevated: Color(0xFF162033),
      primary: Color(0xFF00E5FF),
      secondary: Color(0xFF38BDF8),
      tertiary: Color(0xFF2DD4BF),
      danger: Color(0xFFFF4D6D),
      warning: Color(0xFFFFB703),
      success: Color(0xFF10B981),
      textPrimary: Color(0xFFF1F5F9),
      textSecondary: Color(0xFF94A3B8),
      border: Color(0xFF1E293B),
    ),
    DnsGuardThemeSpec(
      id: DnsGuardThemeId.aurora,
      name: 'Aurora',
      tagline: 'Deep midnight + violet/indigo glass',
      brightness: Brightness.dark,
      background: Color(0xFF09071A),
      surface: Color(0xFF14112B),
      surfaceElevated: Color(0xFF201A42),
      primary: Color(0xFFA78BFA),
      secondary: Color(0xFF818CF8),
      tertiary: Color(0xFF38BDF8),
      danger: Color(0xFFFB7185),
      warning: Color(0xFFFBBF24),
      success: Color(0xFF34D399),
      textPrimary: Color(0xFFF5F3FF),
      textSecondary: Color(0xFFA5B4FC),
      border: Color(0xFF2E265B),
    ),
    DnsGuardThemeSpec(
      id: DnsGuardThemeId.porcelain,
      name: 'Porcelain',
      tagline: 'Crisp gallery light + slate accent',
      brightness: Brightness.light,
      background: Color(0xFFF6F8FB),
      surface: Color(0xFFFFFFFF),
      surfaceElevated: Color(0xFFEDF2F7),
      primary: Color(0xFF0F62FE),
      secondary: Color(0xFF0EA5E9),
      tertiary: Color(0xFF0D9488),
      danger: Color(0xFFE11D48),
      warning: Color(0xFFD97706),
      success: Color(0xFF059669),
      textPrimary: Color(0xFF0F172A),
      textSecondary: Color(0xFF475569),
      border: Color(0xFFE2E8F0),
    ),
    DnsGuardThemeSpec(
      id: DnsGuardThemeId.tactical,
      name: 'Tactical',
      tagline: 'Matte charcoal + radar jade green',
      brightness: Brightness.dark,
      background: Color(0xFF0A0D0C),
      surface: Color(0xFF121815),
      surfaceElevated: Color(0xFF1B241F),
      primary: Color(0xFF10F59D),
      secondary: Color(0xFF34D399),
      tertiary: Color(0xFF84CC16),
      danger: Color(0xFFEF4444),
      warning: Color(0xFFF59E0B),
      success: Color(0xFF22C55E),
      textPrimary: Color(0xFFECFDF5),
      textSecondary: Color(0xFF86A797),
      border: Color(0xFF22332A),
    ),
    DnsGuardThemeSpec(
      id: DnsGuardThemeId.velvetEmber,
      name: 'Velvet Ember',
      tagline: 'Obsidian + coral & warm gold',
      brightness: Brightness.dark,
      background: Color(0xFF0D0809),
      surface: Color(0xFF191012),
      surfaceElevated: Color(0xFF26171B),
      primary: Color(0xFFFF6B57),
      secondary: Color(0xFFFFB74D),
      tertiary: Color(0xFFF472B6),
      danger: Color(0xFFFF3B5C),
      warning: Color(0xFFFBBF24),
      success: Color(0xFF2DD4BF),
      textPrimary: Color(0xFFFFF5F2),
      textSecondary: Color(0xFFCBB2AE),
      border: Color(0xFF382025),
    ),
  ];

  static DnsGuardThemeSpec byId(DnsGuardThemeId id) =>
      all.firstWhere((t) => t.id == id, orElse: () => all.first);
}
