# DnsGuard v1.0.0 — Initial Release Notes

## Suggested GitHub Repository Metadata
- **Description:** `AI-backed Multi-DNS multiplexer, network diagnostics, non-root Force 5G/LTE helper & priority manager for Android — built with Flutter, Kotlin, Java, Rust, C/C++ & Python LiteRT.`
- **Topics:** `android`, `dns`, `doh`, `dot`, `vpnservice`, `flutter`, `rust`, `cpp`, `litert`, `cybersecurity`, `network-diagnostics`, `privacy`, `adblocker`, `5g`, `aes-256-gcm`

---

## Highlights in v1.0.0

### Multi-DNS Racing & Two-Tier Hybrid AI
- **Rust Async Multiplexer (`rust_core/`):** Supports `ParallelRace`, `AiSplitConsensus`, and `FailoverChain` across DoH, DoT, DoQ, and UDP with live EWMA latency tracking, LRU/TTL response cache, and Bloom+Trie fast blocklist matching.
- **Zero-Copy C/C++ Engine (`native_engine/`):** Parses raw IPv4/IPv6 + UDP DNS packets in C, streams live telemetry via a bounded C++ ring buffer, and scores unknown domains in `<5ms` using the 16-feature vector trained in `ml_pipeline/`.
- **Optional Smart Path (BYOK Gemini):** Encrypts user-provided Gemini API keys via `AndroidKeyStore` for natural-language DNS routing rules (with deterministic offline fallback).

### Network Diagnostics, Auto-Boost & Radio Mode Lock
- **Weak-Network Auto-Boost:** Monitors RSRP/area conditions and automatically accelerates DNS resolution while pacing background apps.
- **Auto Speed Test Scheduler:** Live `MM:SS` countdown, animated speedometer gauge, gradient sparkline trend chart, and Wi-Fi-only burst controls.
- **Force 5G / Force LTE Helper:** Non-root launcher for Android Phone Info (`*#*#4636#*#*`) with OEM fallbacks, VoNR call alerts, and one-tap return to Auto.
- **VPN Tunnel & UPI Split-Tunnel:** Built-in local loopback `VpnService` with Kill Switch and UPI/banking app exclusions (`addDisallowedApplication`).

### 5 Live Themes & Hardened Release Pipeline
- Live-switchable **Titanium**, **Aurora**, **Porcelain**, **Tactical**, and **Velvet Ember** themes with floating frosted-glass capsule navigation.
- Release builds hardened with **R8 (`isMinifyEnabled` + `isShrinkResources`)**, **Flutter Dart obfuscation**, and **AES-256-GCM + PBKDF2WithHmacSHA256** encrypted configuration backups.
