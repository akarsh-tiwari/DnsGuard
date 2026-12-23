import 'package:flutter/services.dart';

/// MethodChannel + EventChannel bridge to Android Kotlin/Java/C++/Rust engine.
class DnsGuardNativeBridge {
  static const MethodChannel _method = MethodChannel('com.dnsguard.app/engine');
  static const EventChannel _events = EventChannel('com.dnsguard.app/telemetry');

  static Future<bool> startVpn({
    required String routingMode,
    required bool killSwitch,
    required List<String> bypassedPackages,
  }) async {
    try {
      final res = await _method.invokeMethod<bool>('startVpn', {
        'routingMode': routingMode,
        'killSwitch': killSwitch,
        'bypassedPackages': bypassedPackages,
      });
      return res ?? false;
    } on PlatformException {
      return false;
    } on MissingPluginException {
      return false;
    }
  }

  static Future<void> stopVpn() async {
    try {
      await _method.invokeMethod<void>('stopVpn');
    } catch (_) {}
  }

  static Future<Map<String, dynamic>> launchRadioPhoneInfo() async {
    try {
      final res = await _method.invokeMapMethod<String, dynamic>('openRadioInfo');
      return res ?? {'launched': false, 'message': 'Dial *#*#4636#*#* manually.'};
    } catch (_) {
      return {
        'launched': false,
        'message': 'Emulator/OEM restriction — dial *#*#4636#*#* in Phone app.',
      };
    }
  }

  static Future<Map<String, dynamic>> fetchSimAndNetworkInfo() async {
    try {
      final res = await _method.invokeMapMethod<String, dynamic>('getSimTelemetry');
      return res ?? {};
    } catch (_) {
      return {};
    }
  }

  static Future<Map<String, String>> checkPublicIp() async {
    try {
      final res = await _method.invokeMapMethod<String, String>('checkPublicIp');
      return res ?? {};
    } catch (_) {
      return {};
    }
  }

  static Future<String?> encryptBackup(String plainJson, String passphrase) async {
    try {
      return await _method.invokeMethod<String>('encryptBackup', {
        'payload': plainJson,
        'passphrase': passphrase,
      });
    } catch (_) {
      return null;
    }
  }

  static Future<String?> decryptBackup(String cipherJson, String passphrase) async {
    try {
      return await _method.invokeMethod<String>('decryptBackup', {
        'payload': cipherJson,
        'passphrase': passphrase,
      });
    } catch (_) {
      return null;
    }
  }

  static Stream<dynamic> telemetryStream() => _events.receiveBroadcastStream();
}
