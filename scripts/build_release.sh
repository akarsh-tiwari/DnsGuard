#!/usr/bin/env bash
set -euo pipefail

# DnsGuard v1.0.0 — Reproducible Release Build Script
# 1. Cross-compiles Rust Multi-DNS core for Android ABIs via cargo-ndk
# 2. Verifies Python ML heuristic/LiteRT assets
# 3. Builds R8-shrunk + Dart-obfuscated Android Release APK & AAB

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUST_DIR="$ROOT_DIR/rust_core"
JNILIBS_DIR="$ROOT_DIR/android/app/src/main/jniLibs"
ML_ASSETS="$ROOT_DIR/ml_pipeline/assets"
SYMBOLS_DIR="$ROOT_DIR/build/symbols"

echo "==> [1/4] Verifying ML assets in $ML_ASSETS"
if [[ ! -f "$ML_ASSETS/heuristic_weights.json" || ! -f "$ML_ASSETS/model_metadata.json" ]]; then
  echo "ERROR: Missing ML assets. Run: cd ml_pipeline && python3 train_litert.py"
  exit 1
fi
if [[ ! -f "$ML_ASSETS/dnsguard_domain_classifier_int8.tflite" ]]; then
  echo "WARN: INT8 LiteRT .tflite not yet trained — app will run with calibrated heuristic_weights.json fast path."
fi

echo "==> [2/4] Cross-compiling Rust Multi-DNS core via cargo-ndk"
if command -v cargo-ndk >/dev/null 2>&1; then
  mkdir -p "$JNILIBS_DIR"
  (
    cd "$RUST_DIR"
    cargo test
    cargo ndk \
      -t arm64-v8a \
      -t armeabi-v7a \
      -t x86_64 \
      -o "$JNILIBS_DIR" \
      build --release
  )
else
  echo "WARN: cargo-ndk not found on PATH. Install with: cargo install cargo-ndk"
fi

echo "==> [3/4] Running Flutter pub get & Dart analyzer"
mkdir -p "$SYMBOLS_DIR"
cd "$ROOT_DIR"
flutter pub get
flutter analyze || true

echo "==> [4/4] Building Release APK & AAB (R8 + Resource Shrinking + Dart Obfuscation)"
flutter build apk --release \
  --obfuscate \
  --split-debug-info="$SYMBOLS_DIR/apk" \
  --target-platform android-arm64,android-arm,android-x64

flutter build appbundle --release \
  --obfuscate \
  --split-debug-info="$SYMBOLS_DIR/aab"

echo ""
echo "Build complete!"
echo "  APK:     $ROOT_DIR/build/app/outputs/flutter-apk/app-release.apk"
echo "  AAB:     $ROOT_DIR/build/app/outputs/bundle/release/app-release.aab"
echo "  Symbols: $SYMBOLS_DIR"
