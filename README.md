# DnsGuard v1.0.0

**AI-backed Multi-DNS Multiplexer, On-Device LiteRT Domain Firewall, Network Diagnostics, Non-Root Force 5G/LTE Helper & Priority Manager for Android.**

[![Version](https://img.shields.io/badge/version-1.0.0-00E5FF?style=flat-square)](GITHUB_RELEASE_NOTES_v1.0.0.md)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--37)-10B981?style=flat-square)](#step-by-step-build--r8-release-setup)
[![UI](https://img.shields.io/badge/UI-Flutter%20%2B%20Jetpack%20Compose-38BDF8?style=flat-square)](#polyglot-tech-stack)
[![Native](https://img.shields.io/badge/Core-Rust%20Tokio%20%2B%20C%2FC%2B%2B17-F97316?style=flat-square)](#architecture-overview)
[![AI](https://img.shields.io/badge/LiteRT-Float32%20%2B%20INT8%20(99.89%25)-A78BFA?style=flat-square)](#polyglot-tech-stack)
[![Security](https://img.shields.io/badge/Crypto-AES--256--GCM%20%2B%20R8-8B5CF6?style=flat-square)](#honest-android-limitations--security-notes)

---

## Key Features

- **Async Multi-DNS Racing & Consensus (`rust_core/`):** Races encrypted **DoH**, **DoT**, **DoQ**, and **UDP** resolvers in `ParallelRace`, `AiSplitConsensus` (quorum RCODE verification), or `FailoverChain` modes with live EWMA latency scoring, transaction-ID-rewriting LRU/TTL caching, and Bloom + reverse-label Trie blocklist matching.
- **Two-Tier Hybrid AI Threat Engine (`ml_pipeline/` + `native_engine/`):**
  - **Fast Path (`<1ms` on-device, zero cloud dependency):** Extracts 16 deterministic lexical/entropy/lookalike features and scores domains via exported **LiteRT `.tflite`** (`Float32` + full `INT8` quantized) models and a `9 µs` C++17 `FastDomainScorer` (`Safe`, `Ad`, `Tracker`, `Malware/Phishing`).
  - **Smart Path (Optional BYOK Gemini):** Translates natural-language routing instructions (*"Use Quad9 for UPI and banking apps, AdGuard on Chrome"*) into structured DNS policies, with a deterministic offline NLP fallback when no API key is configured.
- **Curated Preset Catalog & Progressive Add-DNS UX:** Places **`+ Add your custom DNS`** strictly at the top of the Add DNS sheet, followed by a searchable grouped preset catalog (**AdGuard**, **Control D Free & HaGeZi**, **NextDNS** with live Profile ID endpoint builder, **RethinkDNS**, **DNS4EU**, **Cloudflare**, **Quad9**, **Google**, **DNS.SB**, **CleanBrowsing** — zero deprecated Mullvad public DNS or `dns0.eu`). Configuration fields remain progressively hidden until a preset or custom mode is chosen.
- **Weak-Network Auto-Boost & App Priority Queue:** Detects RSRP drops / high packet loss, switches automatically to parallel DNS racing, and paces noisy background apps while keeping foreground & UPI apps unthrottled.
- **Auto Speed Test Scheduler & Force 5G / Force LTE Helper:** Features an animated 180° speedometer gauge, live `MM:SS` countdown, sparkline history chart, Wi-Fi-only burst cap, and a non-root **`NR_ONLY` / `LTE_ONLY`** Phone Info (`*#*#4636#*#*`) launcher at the bottom of the Boost tab with VoNR call safety alerts.
- **Built-in Loopback VPN Tunnel & Dual-SIM Telemetry:** Local zero-hop `VpnService` with **Kill Switch**, **UPI & banking split-tunnel bypass** (`addDisallowedApplication`), Dual-SIM + Wi-Fi 6E signal cards, Public IPv4/IPv6 inspector, hourly usage bars, and per-app Donut breakdown.
- **5 Live-Switchable Themes & Floating Capsule Dock:** Instant switching across **Titanium**, **Aurora**, **Porcelain** (light), **Tactical**, and **Velvet Ember** from both the top app bar swatches and Theme Studio.

---

## Architecture Overview

```mermaid
flowchart LR
    A["Android Apps & TUN fd"] --> B["C11 Zero-Copy Parser (IPv4/IPv6 + UDP + DNS)"]
    B --> C["C++17 Ring Buffer & FastDomainScorer (<1ms)"]
    C -->|"Blocked: NXDOMAIN"| A
    C -->|"Allowed"| D["Rust Tokio Multi-DNS (ParallelRace / AI Split / Failover)"]
    D --> E["LRU/TTL Cache + Bloom/Trie Blocklist"]
    D --> F[("DoH / DoT / DoQ / UDP Resolver Pool")]
    C -.->|"Natural-Language Rules"| G["Smart Path AI (Optional BYOK Gemini)"]
    H["5-Theme UI (Flutter + Jetpack Compose)"] <-->|"MethodChannel / EventChannel / ViewModel"| I["Kotlin VpnService + Java Telephony & AES-256-GCM"]
    I <--> C
```

---

## Polyglot Tech Stack

| Layer | Language | Directory | Responsibility |
| :--- | :--- | :--- | :--- |
| **Python ML Pipeline** | Python 3 | `ml_pipeline/` | 16-feature domain extractor, balanced 4-class dataset generator (`6,062` domains), LiteRT Float32 (`6.0 KB`) & INT8 (`3.4 KB`) `.tflite` FlatBuffer v3 trainer (`99.89%` val accuracy), `heuristic_weights.json`, 20-screenshot validator |
| **Packet Parser** | C (C11) | `native_engine/src/packet_parser.c` | Zero-copy IPv4/IPv6 + UDP frame parser, RFC 1035 DNS QNAME compression-safe decoder, RFC 1071 IPv4/UDP checksums & reply packet builder |
| **Telemetry & Scorer** | C++ (C++17) | `native_engine/src/ring_buffer_engine.cpp` | Thread-safe 512-slot `TelemetryRingBuffer`, `9 µs` on-device `FastDomainScorer`, JNI bindings (`libdnsguard_native.so`, `68 KB` stripped) |
| **Multi-DNS Racing Core** | Rust (2021) | `rust_core/` | Tokio + Rustls async DoH/DoT/DoQ/UDP multiplexer, EWMA latency tracker, TX-ID-rewriting TTL cache, suffix-trie blocklist, C-ABI FFI (`libdnsguard_core.so`, LTO + stripped) |
| **Platform Crypto & SIM** | Java 17 | `android/.../java/` & `app/.../helpers/` | `EncryptedBackupHelper` (`AES-256-GCM` + `AndroidKeyStore` + `PBKDF2WithHmacSHA256`), `SimTelephonyHelper`, `PacketPriorityQueueHelper`, `PublicIpChecker` |
| **Android System Services** | Kotlin | `android/.../kotlin/` & `app/.../vpn/` | Foreground `DnsGuardVpnService` (`specialUse`), Kill Switch, UPI split-tunnel bypass, `ContextMonitor` handover guard, `RadioModeHelper` (`*#*#4636#*#*`), `DnsGuardChannelBridge` |
| **Cross-Platform & Native UI** | Flutter / Dart & Jetpack Compose | `lib/` & `app/` | 5 themes, frosted floating capsule dock, animated Radar Shield Orb, `Android → DnsGuard AI → Active DNS` flow graph, Speedometer, Sparkline & Donut charts |
| **Hybrid AI Layer** | LiteRT + BYOK Gemini | `assets/ml/` & `ai_engine.dart` | Always-offline sub-millisecond LiteRT/C++ fast path paired with optional AndroidKeyStore-encrypted BYOK Gemini natural-language rule parsing |

---

## 20-Screenshot Gallery (`1080x2400`)

| # | Screen & State | Preview | # | Screen & State | Preview |
| :-: | :--- | :---: | :-: | :--- | :---: |
| 01 | **Home — Titanium Active** | ![01](docs/screenshots/01_home_titanium_active.png) | 11 | **Boost — Priority Queue & Carrier Note** | ![11](docs/screenshots/11_boost_priority_queue.png) |
| 02 | **Home — Aurora Theme** | ![02](docs/screenshots/02_home_aurora_theme.png) | 12 | **Boost — Auto Speed Test & Gauge** | ![12](docs/screenshots/12_boost_auto_speedtest.png) |
| 03 | **Home — Porcelain Light** | ![03](docs/screenshots/03_home_porcelain_light.png) | 13 | **Boost — Force 5G (`NR_ONLY`) Lock** | ![13](docs/screenshots/13_boost_force_5g_lock.png) |
| 04 | **Home — Tactical Theme** | ![04](docs/screenshots/04_home_tactical_theme.png) | 14 | **Boost — Force LTE & `*#*#4636#*#*` Guide** | ![14](docs/screenshots/14_boost_force_lte_guide.png) |
| 05 | **Home — Velvet Ember Theme** | ![05](docs/screenshots/05_home_ember_theme.png) | 15 | **Net — VPN Tunnel & UPI Split Bypass** | ![15](docs/screenshots/15_net_vpn_tunnel.png) |
| 06 | **Home — Weak-Signal Auto-Boost** | ![06](docs/screenshots/06_home_weak_signal_boost.png) | 16 | **Net — Dual-SIM, Wi-Fi 6E & Public IP** | ![16](docs/screenshots/16_net_dual_sim_ip.png) |
| 07 | **Pool — Parallel Race & Pings** | ![07](docs/screenshots/07_pool_parallel_race.png) | 17 | **Net — Data Usage Bars & Donut** | ![17](docs/screenshots/17_net_data_usage_charts.png) |
| 08 | **Add DNS — Custom DNS Strictly Top** | ![08](docs/screenshots/08_add_dns_initial_custom_top.png) | 18 | **Logs — AI Rules (NL + Dropdown)** | ![18](docs/screenshots/18_logs_ai_rules.png) |
| 09 | **Add DNS — Grouped Preset Catalog** | ![09](docs/screenshots/09_add_dns_preset_dropdown.png) | 19 | **Logs — Live Stream (`Radio` & AI Chips)** | ![19](docs/screenshots/19_logs_live_stream.png) |
| 10 | **Add DNS — Progressive Fields Reveal** | ![10](docs/screenshots/10_add_dns_selected_fields.png) | 20 | **Logs — Tools, Themes & AES-256 Backup** | ![20](docs/screenshots/20_logs_tools_backup_security.png) |

---

## Honest Android Limitations & Security Notes

1. **Non-Root Force 5G / Force LTE (`NR_ONLY` / `LTE_ONLY`):** Third-party non-root Android apps cannot directly mutate modem baseband RAT locks without carrier/privileged system permissions. DnsGuard provides a safe one-tap intent launcher into Android's hidden Phone Info (`*#*#4636#*#*`) testing menu (with Dialer fallback on restricted OEM skins), displays strict VoNR voice-call warnings when `NR_ONLY` blocks LTE fallback, and offers a one-tap return to `Auto`.
2. **No Carrier Tower QCI/5QI Override:** No client app can elevate cellular base-station QCI/5QI scheduling priority on a congested carrier tower. DnsGuard prioritizes local on-device DNS queues and paces background app sockets; for home Wi-Fi bufferbloat, enable router SQM (`CAKE` / `fq_codel`).
3. **Single Active `VpnService` Slot:** Android allows one active `VpnService` tunnel per user profile. Starting another VPN app revokes DnsGuard's local loopback DNS tunnel. Sensitive UPI & banking packages (`PhonePe`, `Google Pay`, `Paytm`, `BHIM`, etc.) bypass the TUN interface via `VpnService.Builder.addDisallowedApplication()`.
4. **R8 Obfuscation vs. Real AES-256-GCM Encryption:** R8 (`isMinifyEnabled = true`, `isShrinkResources = true`) and Flutter Dart `--obfuscate` shrink and rename compiled classes/symbols (producing `mapping.txt`) to harden release binaries, which is **not** a substitute for cryptography. All user secrets and exported backups are protected using real **AES-256-GCM** (`AndroidKeyStore` hardware-backed 256-bit keys for local BYOK storage, and `PBKDF2WithHmacSHA256` with 120,000 iterations, 128-bit random salt, 96-bit random IV, and 128-bit authentication tag for portable JSON backups).

---

## Step-by-Step Build & R8 Release Setup

### Prerequisites
- **JDK 17**, **Android SDK** (API 35–37) & **CMake 3.22+ / Ninja / Clang**
- **Rust 1.80+** (`cargo`, plus `cargo-ndk` for multi-ABI cross-compilation)
- **Python 3.11+** (`numpy`, `scipy`, `Pillow`, optional `tflite-runtime` / `tensorflow`)
- **Flutter 3.24+ / Dart 3.5+** (optional when building the standalone Android Compose `:app` Gradle module directly)

### 1. Train & Verify On-Device LiteRT Models
```bash
cd ml_pipeline
python3 dataset_generator.py --per-class 1500
python3 train_litert.py --csv datasets/dnsguard_domains.csv --assets-dir assets
cd ..
```

### 2. Compile Native Rust & C/C++ Engines + R8 Release APK
```bash
chmod +x scripts/build_release.sh
./scripts/build_release.sh
```
- **Flutter R8 + Dart-Obfuscated Release Command (when Flutter SDK is on `PATH`):**
  ```bash
  flutter build apk --release --obfuscate --split-debug-info=build/symbols/apk
  ```
- **Standalone Android Gradle R8 Release Command:**
  ```bash
  ./gradlew :app:assembleRelease
  ```
  - **Output APK:** `app/build/outputs/apk/release/app-release.apk` (**`5.23 MiB`** / `5,484,508` bytes R8-shrunk `arm64-v8a` release binary bundling `libdnsguard_core.so`, `libdnsguard_native.so`, and both `.tflite` models)
  - **R8 Mapping File:** `build/app/outputs/mapping/release/mapping.txt` (`262,237` lines)

### 3. Run Unit, UI & Screenshot Verification
```bash
./gradlew :app:testDebugUnitTest
python3 ml_pipeline/validate_screenshots.py --dir docs/screenshots
```

---

## Privacy & BYOK AI Note

- **100% Offline Default:** Fast-path domain threat classification (`LiteRT .tflite` + C++ `FastDomainScorer`), blocklist matching, DNS racing, and encrypted backups run completely on-device with zero telemetry servers.
- **Zero Hardcoded Keys:** No API keys, signing passwords, or keystores are stored in the repository. If a user optionally enters their own Gemini API key (BYOK) for natural-language rule translation, it is encrypted locally via `AndroidKeyStore` AES-256-GCM and sent only to Google's Generative Language endpoint when invoked.

---

## Changelog

### `v1.0.0` (2026-12-23)
- Initial public release of **DnsGuard v1.0.0** polyglot Android architecture.
- Added Python LiteRT training pipeline exporting verified Float32 (`6.0 KB`) and INT8 (`3.4 KB`) `.tflite` domain classifiers (`99.89%` validation accuracy) + `heuristic_weights.json`.
- Added Rust Tokio async Multi-DNS core (`ParallelRace`, `AiSplitConsensus`, `FailoverChain`, EWMA, TX-ID LRU cache, Bloom+Trie blocklist, C-ABI FFI).
- Added C11 zero-copy IPv4/IPv6+UDP DNS packet parser and C++17 512-slot telemetry ring buffer + `9 µs` domain scorer (`libdnsguard_native.so`).
- Added Kotlin `DnsGuardVpnService` (Kill Switch + UPI split-tunnel bypass), `ContextMonitor`, `RadioModeHelper` (`*#*#4636#*#*`), and Java `EncryptedBackupHelper` (`AES-256-GCM`), `PacketPriorityQueueHelper`, `SimTelephonyHelper`, and `PublicIpChecker`.
- Shipped all 5 live themes (`Titanium`, `Aurora`, `Porcelain`, `Tactical`, `Velvet Ember`), progressive-disclosure Add DNS sheet, R8-minified release build, and verified 20-screenshot `1080x2400` gallery.
