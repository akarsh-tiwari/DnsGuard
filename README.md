# DnsGuard v1.0.0

**AI-backed Multi-DNS Multiplexer, Network Diagnostics, Radio Mode Lock & Priority Management for Android.**

[![Version](https://img.shields.io/badge/version-1.0.0-00E5FF?style=flat-square)](GITHUB_RELEASE_NOTES_v1.0.0.md)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-10B981?style=flat-square)]()
[![Security](https://img.shields.io/badge/Backup-AES--256--GCM%20%2B%20PBKDF2-8B5CF6?style=flat-square)]()
[![Release](https://img.shields.io/badge/Hardening-R8%20%2B%20Dart%20Obfuscation-F97316?style=flat-square)]()

---

## Architecture Overview

```mermaid
flowchart LR
    A[Android Apps & TUN fd] --> B[C Zero-Copy Parser<br/>IPv4/IPv6 + UDP + DNS]
    B --> C[C++ Ring Buffer &<br/>Fast-Path Scorer <5ms]
    C -->|Blocked: NXDOMAIN| A
    C -->|Allowed| D[Rust Async Multi-DNS<br/>ParallelRace / AI Split / Failover]
    D --> E[LRU/TTL Cache +<br/>Bloom/Trie Blocklist]
    D --> F[(DoH / DoT / DoQ / UDP<br/>Resolver Pool)]
    C -.->|Unknown Domains| G[Smart Path AI<br/>BYOK Gemini Encrypted]
    H[Flutter / Compose 5-Theme UI] <-->|MethodChannel + EventChannel| I[Kotlin VpnService +<br/>Java Telephony & AES-256]
    I <--> C
```

---

## Polyglot Tech Stack

| Layer | Language | Location | Real Responsibility |
| :--- | :--- | :--- | :--- |
| **ML Pipeline** | Python | `ml_pipeline/` | 16-feature domain extractor, synthetic+curated dataset generator, LiteRT float32/INT8 `.tflite` trainer, heuristic weight export, DoH benchmark, screenshot validator |
| **DNS Racing Core** | Rust | `rust_core/` | Tokio async Multi-DNS multiplexer (`ParallelRace`, `AiSplitConsensus`, `FailoverChain`), EWMA tracker, LRU/TTL cache, Bloom+Trie blocklist, C-ABI FFI (`cdylib`+`staticlib`) |
| **Packet & Telemetry Engine** | C / C++ | `native_engine/` | Zero-copy IPv4/IPv6+UDP DNS parser, RFC 1071 checksums, thread-safe 512-slot telemetry ring buffer, <5ms C++ domain scorer, JNI bridge |
| **Android System Services** | Kotlin | `android/app/src/main/kotlin/com/dnsguard/app/` | Foreground `VpnService` loopback tunnel, Kill Switch, UPI/banking split-tunnel bypass, `ConnectivityManager`/`UsageStatsManager` monitor, non-root RadioInfo launcher, MethodChannel bridge |
| **Platform Crypto & Telemetry** | Java | `android/app/src/main/java/com/dnsguard/app/` | Dual-SIM `SubscriptionManager`/`TelephonyManager` wrapper, app priority/throttle queue metadata, real AES-256-GCM + `AndroidKeyStore` + PBKDF2 backup helper, IPv4/IPv6 checker |
| **UI & Interactive Preview** | Flutter / Dart & Jetpack Compose | `lib/` & `app/` | 5 live-switchable themes, floating frosted-glass capsule dock, animated Radar Shield Orb, Live Network Flow, Speedometer Gauge, Donut & Sparkline charts |

---

## Security, R8 Hardening & AES-256 Encryption

- **AES-256-GCM + AndroidKeyStore:** Sensitive local values (such as optional BYOK Gemini API keys) are encrypted with a 256-bit `AndroidKeyStore` key.
- **Portable Encrypted Backups:** Exported DNS pools, AI rules, and theme profiles use `PBKDF2WithHmacSHA256` (120,000 iterations, random 16-byte salt, random 12-byte GCM IV, 128-bit auth tag).
- **R8 & Resource Shrinking:** `android/app/build.gradle.kts` enables `isMinifyEnabled = true` and `isShrinkResources = true` with complete JNI, Rust FFI, `VpnService`, LiteRT, and Flutter keep-rules in `android/app/proguard-rules.pro`.
- **Dart Obfuscation:** `scripts/build_release.sh` builds with `--obfuscate --split-debug-info=build/symbols`.
- **Zero Hardcoded Secrets:** Release signing reads exclusively from environment variables (`DNSGUARD_*`) or git-ignored `android/key.properties`.

---

## Honest Android Platform Limitations

1. **Single Active `VpnService` Slot:** Android permits only one active VPN service at a time. Enabling a third-party VPN revokes DnsGuard's local DNS tunnel. UPI & banking apps are excluded via `addDisallowedApplication()`.
2. **Non-Root Force 5G / Force LTE:** Standard Android apps cannot programmatically force modem baseband RAT locks (`NR_ONLY` / `LTE_ONLY`) without carrier/system privileges. DnsGuard provides a safe one-tap launcher to Android's hidden Phone Info (`*#*#4636#*#*`) screen with OEM fallbacks and VoNR call warnings.
3. **Carrier Tower Priority Limits:** No on-device app can override carrier tower QCI/5QI scheduling. DnsGuard optimizes on-device DNS resolution queues and background socket pacing; for home Wi-Fi, enable router SQM (`CAKE`/`fq_codel`).

---

## Build Instructions

```bash
# 1. Generate dataset & LiteRT models (optional — fallback heuristic weights included)
cd ml_pipeline && python3 dataset_generator.py && python3 train_litert.py --csv datasets/dnsguard_domains.csv

# 2. Build Rust ABIs + Release APK & AAB (R8 + Dart obfuscation)
./scripts/build_release.sh
```

---

## 20-Screenshot Gallery Plan (`docs/screenshots/`)

| # | Screen & State | Preview | # | Screen & State | Preview |
| :-: | :--- | :---: | :-: | :--- | :---: |
| 01 | Home — Titanium Protected | ![01](docs/screenshots/01_home_titanium_protected.png) | 11 | Boost — Priority Queue & Note | ![11](docs/screenshots/11_boost_priority_queue.png) |
| 02 | Home — Aurora Theme | ![02](docs/screenshots/02_home_aurora_theme.png) | 12 | Boost — Speedometer & Sparkline | ![12](docs/screenshots/12_boost_speed_test_gauge.png) |
| 03 | Home — Porcelain Light | ![03](docs/screenshots/03_home_porcelain_light.png) | 13 | Boost — Force 5G / LTE Card | ![13](docs/screenshots/13_boost_radio_mode_lock.png) |
| 04 | Home — Tactical Theme | ![04](docs/screenshots/04_home_tactical_theme.png) | 14 | Boost — Phone Info Step Guide | ![14](docs/screenshots/14_boost_phone_info_guide.png) |
| 05 | Home — Velvet Ember Theme | ![05](docs/screenshots/05_home_velvet_ember.png) | 15 | Net — VPN Tunnel & UPI Bypass | ![15](docs/screenshots/15_net_vpn_tunnel_upi_bypass.png) |
| 06 | Home — Weak-Network Banner | ![06](docs/screenshots/06_home_weak_network_banner.png) | 16 | Net — Dual-SIM & Public IP | ![16](docs/screenshots/16_net_dual_sim_public_ip.png) |
| 07 | Pool — Parallel Race & Cards | ![07](docs/screenshots/07_pool_parallel_race.png) | 17 | Net — Hourly Bars & Donut | ![17](docs/screenshots/17_net_data_usage_charts.png) |
| 08 | Pool — Add DNS Initial Sheet | ![08](docs/screenshots/08_pool_add_dns_initial.png) | 18 | Logs — AI Rules NL Builder | ![18](docs/screenshots/18_logs_ai_rules_nl_builder.png) |
| 09 | Pool — Preset NextDNS Profile | ![09](docs/screenshots/09_pool_add_dns_preset_nextdns.png) | 19 | Logs — Live Stream Filtered | ![19](docs/screenshots/19_logs_live_stream_filtered.png) |
| 10 | Pool — Custom DNS Form | ![10](docs/screenshots/10_pool_add_dns_custom_form.png) | 20 | Logs — Tools, Backup & Themes | ![20](docs/screenshots/20_logs_tools_backup_themes.png) |
