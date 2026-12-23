import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'screens/boost_screen.dart';
import 'screens/home_screen.dart';
import 'screens/logs_screen.dart';
import 'screens/net_screen.dart';
import 'screens/pool_screen.dart';
import 'state/dns_guard_provider.dart';
import 'theme/app_themes.dart';
import 'widgets/floating_dock.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(
    ChangeNotifierProvider(
      create: (_) => DnsGuardProvider(),
      child: const DnsGuardApp(),
    ),
  );
}

class DnsGuardApp extends StatelessWidget {
  const DnsGuardApp({super.key});

  @override
  Widget build(BuildContext context) {
    final provider = context.watch<DnsGuardProvider>();
    final spec = provider.currentTheme;
    return MaterialApp(
      title: 'DnsGuard',
      debugShowCheckedModeBanner: false,
      theme: spec.toThemeData(),
      home: const DnsGuardShell(),
    );
  }
}

class DnsGuardShell extends StatelessWidget {
  const DnsGuardShell({super.key});

  static const _screens = [
    HomeScreen(),
    PoolScreen(),
    BoostScreen(),
    NetScreen(),
    LogsScreen(),
  ];

  @override
  Widget build(BuildContext context) {
    final p = context.watch<DnsGuardProvider>();
    final t = p.currentTheme;

    return Scaffold(
      extendBody: true,
      appBar: AppBar(
        backgroundColor: Colors.transparent,
        elevation: 0,
        title: Row(
          children: [
            Icon(Icons.shield_rounded, color: t.primary, size: 24),
            const SizedBox(width: 8),
            Text(
              'DnsGuard',
              style: TextStyle(
                color: t.textPrimary,
                fontWeight: FontWeight.w800,
                letterSpacing: -0.5,
              ),
            ),
            const SizedBox(width: 6),
            Text('v1.0', style: TextStyle(color: t.textSecondary, fontSize: 11)),
          ],
        ),
        actions: [
          // Live 5-theme swatch bar
          for (final spec in DnsGuardThemes.all)
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 3),
              child: GestureDetector(
                onTap: () => p.setTheme(spec.id),
                child: Container(
                  width: 22,
                  height: 22,
                  decoration: BoxDecoration(
                    color: spec.primary,
                    shape: BoxShape.circle,
                    border: Border.all(
                      color: p.themeId == spec.id ? t.textPrimary : Colors.transparent,
                      width: 2,
                    ),
                  ),
                ),
              ),
            ),
          const SizedBox(width: 12),
        ],
      ),
      body: _screens[p.currentTab],
      bottomNavigationBar: FloatingCapsuleDock(
        currentIndex: p.currentTab,
        theme: t,
        onSelect: p.setTab,
      ),
    );
  }
}
