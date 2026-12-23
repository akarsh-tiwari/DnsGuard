import 'package:dnsguard/main.dart';
import 'package:dnsguard/models/dns_models.dart';
import 'package:dnsguard/state/dns_guard_provider.dart';
import 'package:dnsguard/theme/app_themes.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';

void main() {
  test('Preset catalog excludes Mullvad public DNS and dns0.eu', () {
    for (final group in kDnsPresetGroups) {
      for (final item in group.items) {
        final combined =
            '${item.displayName} ${item.hostname} ${item.endpoint}'.toLowerCase();
        expect(combined.contains('mullvad'), isFalse);
        expect(combined.contains('dns0.eu'), isFalse);
      }
    }
  });

  testWidgets('Renders all 5 themes, 5 dock tabs, and progressive Add DNS sheet',
      (WidgetTester tester) async {
    final provider = DnsGuardProvider();
    await tester.pumpWidget(
      ChangeNotifierProvider<DnsGuardProvider>.value(
        value: provider,
        child: const DnsGuardApp(),
      ),
    );
    await tester.pump();

    expect(find.text('DnsGuard'), findsOneWidget);
    expect(find.text('PROTECTED'), findsOneWidget);
    expect(find.text('Android → DnsGuard AI → Active DNS'), findsOneWidget);

    for (final themeSpec in DnsGuardThemes.all) {
      provider.setTheme(themeSpec.id);
      await tester.pump();
    }

    // Pool tab & progressive disclosure Add DNS modal
    await tester.tap(find.text('Pool'));
    await tester.pump();
    expect(find.text('Multi-DNS Pool'), findsOneWidget);

    await tester.tap(find.byTooltip('Add DNS Resolver'));
    await tester.pump(const Duration(milliseconds: 350));

    expect(find.text('+ Add your custom DNS'), findsOneWidget);
    expect(find.text('Display Name'), findsNothing);

    await tester.tap(find.text('+ Add your custom DNS'));
    await tester.pump();
    expect(find.text('Display Name'), findsOneWidget);
  });
}
