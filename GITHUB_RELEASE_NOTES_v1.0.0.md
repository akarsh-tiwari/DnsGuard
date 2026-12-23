# DnsGuard v1.0.0 — Release Notes

AI-backed Multi-DNS multiplexer, on-device LiteRT domain threat filter, network diagnostics, non-root Force 5G/LTE helper, and app priority manager for Android.

---

## Verified Release Artifact Summary

| Property | Verified Value |
| :--- | :--- |
| **Version** | `v1.0.0` (`versionCode = 1`, `pubspec.yaml = 1.0.0+1`) |
| **Application ID** | `com.dnsguard.app` |
| **Release APK Size** | **`5.23 MiB`** (`5,484,508` bytes) |
| **APK SHA-256** | `ab7c6769ce27ee5a35234de12cdaa0d157f316b014e8850a698e6019e1676bfa` |
| **Bundled Native ABIs** | `arm64-v8a` (`libdnsguard_core.so` Rust LTO+stripped + `libdnsguard_native.so` C/C++17 `-O3` stripped; multi-ABI `armeabi-v7a` / `x86_64` supported via `scripts/build_release.sh` + `cargo-ndk`) |
| **Bundled LiteRT Models** | `dnsguard_domain_classifier.tflite` (`6,044 B` Float32) & `dnsguard_domain_classifier_int8.tflite` (`3,432 B` INT8), `99.89%` validation accuracy |
| **R8 & Shrinking Status** | Enabled (`isMinifyEnabled = true`, `isShrinkResources = true`), `mapping.txt` generated (`262,237` lines), JNI / FFI / `VpnService` / LiteRT entrypoints verified in `classes.dex` |
| **Supported & Tested APIs** | `minSdk = 26` (Android 8.0) through `compileSdk / targetSdk = 35–37` (Android 15/16+); automated UI & crypto suite verified on API 34 |

---

## Highlights in v1.0.0

### 1. Rust Multi-DNS Racing & Two-Tier Hybrid AI
- **Async Multi-DNS Engine (`rust_core/`):** Supports `ParallelRace`, `AiSplitConsensus` (quorum RCODE verification), and `FailoverChain` across DoH, DoT, DoQ, and UDP with EWMA latency tracking, TX-ID-rewriting LRU/TTL caching, and Bloom + suffix-Trie blocklist matching.
- **Zero-Copy C/C++ Packet & Telemetry Engine (`native_engine/`):** Parses raw IPv4/IPv6 + UDP DNS frames in C11, streams live events via a 512-slot C++17 ring buffer, and scores domains in `~9 µs` alongside verified Float32 & INT8 LiteRT `.tflite` models.
- **Curated Preset DNS Catalog:** Includes AdGuard, Control D (Free & OISD/HaGeZi), NextDNS (live Profile ID builder), RethinkDNS, DNS4EU, Cloudflare, Quad9, Google Public DNS, DNS.SB, and CleanBrowsing (strictly excluding deprecated Mullvad public DNS and `dns0.eu`), with `+ Add your custom DNS` strictly at the top and progressive field reveal.

### 2. Weak-Network Auto-Boost, Speed Test Scheduler & Radio Mode Lock
- **Weak-Network Auto-Boost & Priority Queue:** Detects RSRP drops / high packet loss, switches to parallel DNS racing, and paces background apps while keeping foreground & UPI apps prioritized.
- **Auto Speed Test Scheduler:** Animated 180° speedometer gauge, live `MM:SS` countdown, sparkline history chart, and Wi-Fi-only burst controls.
- **Non-Root Force 5G / Force LTE (`NR_ONLY` / `LTE_ONLY`):** Safe launcher for Android's hidden Phone Info (`*#*#4636#*#*`) screen with OEM dialer fallbacks, VoNR call alerts, and copyable step-by-step instructions.

### 3. Loopback VPN, Dual-SIM Diagnostics, 5 Themes & AES-256-GCM Backups
- **Local Loopback `VpnService`:** Built-in DNS tunnel with Kill Switch and `addDisallowedApplication()` split-tunnel bypass for UPI & banking apps.
- **5 Live-Switchable Themes:** Titanium, Aurora, Porcelain (light), Tactical, and Velvet Ember with frosted floating capsule dock navigation.
- **Real AES-256-GCM Cryptography:** Hardware-backed `AndroidKeyStore` encryption for optional BYOK Gemini keys and `PBKDF2WithHmacSHA256` (120,000 iterations) authenticated AES-256-GCM portable backups.
