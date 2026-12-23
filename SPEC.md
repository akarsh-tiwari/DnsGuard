# DnsGuard v1.0.0 — Engineering Architecture Specification (`SPEC.md`)

## 1. Release Identity
- **App Name:** DnsGuard
- **Version:** `1.0.0` (`pubspec.yaml`: `1.0.0+1`, Android `versionName = "1.0.0"`, `versionCode = 1`)
- **Application ID / Package:** `com.dnsguard.app`
- **Minimum SDK:** Android 8.0 (`minSdk = 26` for Flutter Android release module; live Compose preview module maintains template compatibility)
- **Target / Compile SDK:** Latest stable compatible with AGP + Flutter (`compileSdk = 35` in `android/app/build.gradle.kts`)

## 2. Polyglot Module Contracts

### 2.1 Python ML Pipeline (`ml_pipeline/`)
- `feature_extractor.py`: Extracts 16 deterministic float32 features (`domain_length_norm`, `shannon_entropy_norm`, `digit_ratio`, `hyphen_ratio`, `subdomain_depth_norm`, `tld_risk_score`, `is_punycode`, `ad_keyword_hit`, `tracker_keyword_hit`, `phishing_keyword_hit`, `consonant_cluster_ratio`, `max_label_length_norm`, `bigram_entropy_norm`, `hex_like_ratio`, `numeric_label_flag`, `brand_lookalike_flag`).
- `dataset_generator.py`: Generates balanced 4-class CSV (`Safe`, `Ad`, `Tracker`, `Malware/Phishing`).
- `train_litert.py`: Exports float32 `.tflite`, INT8 quantized `.tflite`, `assets/model_metadata.json`, and `assets/heuristic_weights.json`.
- `benchmark_dns.py`: Async DoH latency/failover benchmark across preset resolvers.
- `validate_screenshots.py`: Verifies all 20 screenshots (`docs/screenshots/01_*.png` .. `20_*.png`) for existence, portrait resolution (`>= 720x1280`), and non-blank pixel contrast.

### 2.2 Rust Async Multi-DNS Core (`rust_core/`)
- Crate type: `cdylib` + `staticlib`, release profile `opt-level = "z"`, `lto = true`, `strip = true`, `panic = "abort"`.
- Routing Modes: `ParallelRace (0)`, `AiSplitConsensus (1)`, `FailoverChain (2)`.
- Subsystems: `EwmaTracker` (`src/ewma.rs`), `DnsTtlCache` (`src/cache.rs`), `BlocklistMatcher` Bloom + reverse-label suffix Trie (`src/blocklist.rs`), `MultiDnsEngine` UDP/DoT/DoH/DoQ multiplexer (`src/multiplexer.rs`).
- C-ABI FFI Signatures (`src/ffi.rs`):
  ```c
  DnsGuardHandle* dnsguard_engine_init(void);
  void            dnsguard_engine_free(DnsGuardHandle* handle);
  int             dnsguard_set_mode(DnsGuardHandle* handle, int mode);
  int             dnsguard_add_resolver(DnsGuardHandle* handle, const char* id, const char* name,
                                        const char* endpoint, const char* hostname, int protocol,
                                        const char* ai_role, unsigned char priority);
  int             dnsguard_add_blocklist_domain(DnsGuardHandle* handle, const char* domain, unsigned char category);
  int             dnsguard_resolve_wire(DnsGuardHandle* handle, const char* qname,
                                        const unsigned char* query_ptr, size_t query_len,
                                        unsigned char* out_buf, size_t out_capacity);
  char*           dnsguard_get_metrics_json(DnsGuardHandle* handle);
  void            dnsguard_free_string(char* ptr);
  ```

### 2.3 C / C++ Native Engine (`native_engine/`)
- `packet_parser.c/.h`: Zero-copy IPv4/IPv6 + UDP parser, DNS wire question extractor, RFC 1071 IPv4 + UDP checksums, IPv4/UDP reply builder.
- `ring_buffer_engine.cpp/.h`: Thread-safe 512-slot telemetry ring buffer + C++ `FastDomainScorer` consuming the exact 16-feature vector & heuristic weights (<1ms on-device).
- `jni_bridge.cpp`: JNI methods bound to `com.dnsguard.app.NativeEngineBridge`.

### 2.4 Android Platform Layer (`android/app/src/main/` & live `/app/src/main/`)
- **Kotlin:** `DnsGuardVpnService.kt` (foreground `VpnService`, TUN loopback, Kill Switch, UPI/banking `addDisallowedApplication` bypass), `ContextMonitor.kt` (`ConnectivityManager` handover guard + `UsageStatsManager`), `RadioModeHelper.kt` (non-root RadioInfo / `*#*#4636#*#*` launcher with OEM fallback), `DnsGuardChannelBridge.kt` (`MethodChannel` `com.dnsguard.app/engine`, `EventChannel` `com.dnsguard.app/telemetry`).
- **Java:** `SimTelephonyHelper.java`, `PacketPriorityQueueHelper.java`, `EncryptedBackupHelper.java` (AES-256-GCM + `AndroidKeyStore` + `PBKDF2WithHmacSHA256`), `PublicIpChecker.java`.

### 2.5 Flutter UI (`lib/`) & Live Compose Preview (`/app/`)
- 5 Themes: `Titanium`, `Aurora`, `Porcelain`, `Tactical`, `Velvet Ember`.
- 5 Tabs in floating frosted-glass capsule dock: `Home`, `Pool`, `Boost`, `Net`, `Logs`.
- Curated DNS presets strictly exclude Mullvad public DNS and dns0.eu.
- Add DNS modal keeps `+ Add your custom DNS` strictly at top, searchable preset dropdown directly below, and hides configuration fields until a selection is made.

## 3. Build Commands
```bash
# 1. Train LiteRT float32 + INT8 models & heuristic weights
cd ml_pipeline && python3 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt
python3 dataset_generator.py --per-class 1500
python3 train_litert.py --csv datasets/dnsguard_domains.csv --assets-dir assets

# 2. Cross-compile Rust core + Build R8 + Dart obfuscated Android release APK & AAB
chmod +x scripts/build_release.sh
./scripts/build_release.sh

# 3. Validate captured 20-screenshot gallery
python3 ml_pipeline/validate_screenshots.py --dir docs/screenshots
```

## 4. Google Antigravity Part 2 Checklist
- [ ] Run `cargo test` in `rust_core/` and `cargo ndk` cross-compilation into `android/app/src/main/jniLibs/{arm64-v8a,armeabi-v7a,x86_64}/libdnsguard_core.so`.
- [ ] Run `ml_pipeline/train_litert.py` to generate `.tflite` float32 + INT8 artifacts in `ml_pipeline/assets/`.
- [ ] Copy `android/key.properties.example` to `android/key.properties` (or export `DNSGUARD_*` env vars).
- [ ] Execute `./scripts/build_release.sh` to generate signed R8 + Dart-obfuscated APK and AAB with `build/symbols/`.
- [ ] Install APK on Android emulator / device and capture all 20 states listed in `docs/SCREENSHOT_PLAN.md`.
- [ ] Run `python3 ml_pipeline/validate_screenshots.py --dir docs/screenshots` until `20/20 passed`.
- [ ] Tag `v1.0.0`, attach release APK/AAB & checksums, and publish using `GITHUB_RELEASE_NOTES_v1.0.0.md`.
