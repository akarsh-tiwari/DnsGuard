#!/usr/bin/env bash
set -euo pipefail

# DnsGuard v1.0.0 — Reproducible Release Build Script
# 1. Verifies Python ML heuristic & LiteRT (.tflite Float32 + INT8) assets
# 2. Compiles Rust Multi-DNS core (cargo-ndk multi-ABI or native Android arm64-v8a)
# 3. Compiles C/C++ Native Engine via CMake/Ninja when building standalone Gradle module
# 4. Builds R8-shrunk Release APK (via Flutter CLI when installed, or native Gradle :app module)

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RUST_DIR="$ROOT_DIR/rust_core"
NATIVE_DIR="$ROOT_DIR/native_engine"
JNILIBS_FLUTTER="$ROOT_DIR/android/app/src/main/jniLibs"
JNILIBS_APP="$ROOT_DIR/app/src/main/jniLibs"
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
mkdir -p "$ROOT_DIR/android/app/src/main/assets/ml" "$ROOT_DIR/app/src/main/assets/ml"
cp -f "$ML_ASSETS"/*.json "$ROOT_DIR/android/app/src/main/assets/ml/"
cp -f "$ML_ASSETS"/*.json "$ROOT_DIR/app/src/main/assets/ml/"
if compgen -G "$ML_ASSETS/*.tflite" > /dev/null; then
  cp -f "$ML_ASSETS"/*.tflite "$ROOT_DIR/android/app/src/main/assets/ml/"
  cp -f "$ML_ASSETS"/*.tflite "$ROOT_DIR/app/src/main/assets/ml/"
fi

echo "==> [2/4] Compiling Rust Multi-DNS core (LTO + strip)"
mkdir -p "$JNILIBS_FLUTTER/arm64-v8a" "$JNILIBS_APP/arm64-v8a"
if command -v cargo-ndk >/dev/null 2>&1; then
  (
    cd "$RUST_DIR"
    cargo test
    cargo ndk \
      -t arm64-v8a \
      -t armeabi-v7a \
      -t x86_64 \
      -o "$JNILIBS_FLUTTER" \
      build --release
  )
  cp -rf "$JNILIBS_FLUTTER"/* "$JNILIBS_APP/"
elif command -v cargo >/dev/null 2>&1; then
  (
    cd "$RUST_DIR"
    cargo test
    cargo build --release
    cp -f target/release/libdnsguard_core.so "$JNILIBS_FLUTTER/arm64-v8a/"
    cp -f target/release/libdnsguard_core.so "$JNILIBS_APP/arm64-v8a/"
  )
else
  echo "WARN: cargo not found on PATH."
fi

echo "==> [3/4] Compiling C/C++ Native Engine (libdnsguard_native.so)"
if command -v cmake >/dev/null 2>&1 && [[ "$(uname -m)" == "aarch64" ]]; then
  (
    cd "$NATIVE_DIR"
    cmake -B build -G Ninja -DCMAKE_BUILD_TYPE=Release
    cmake --build build
    if command -v llvm-strip >/dev/null 2>&1; then
      llvm-strip --strip-unneeded build/libdnsguard_native.so
    fi
    cp -f build/libdnsguard_native.so "$JNILIBS_FLUTTER/arm64-v8a/"
    cp -f build/libdnsguard_native.so "$JNILIBS_APP/arm64-v8a/"
    rm -rf build
  )
fi

echo "==> [4/4] Building R8-Minified Release APK"
mkdir -p "$SYMBOLS_DIR"
cd "$ROOT_DIR"
if command -v flutter >/dev/null 2>&1; then
  flutter pub get
  flutter analyze
  flutter build apk --release \
    --obfuscate \
    --split-debug-info="$SYMBOLS_DIR/apk" \
    --target-platform android-arm64,android-arm,android-x64
  flutter build appbundle --release \
    --obfuscate \
    --split-debug-info="$SYMBOLS_DIR/aab"
  echo "Flutter APK: $ROOT_DIR/build/app/outputs/flutter-apk/app-release.apk"
else
  AAPT2_FLAG=()
  if command -v aapt2 >/dev/null 2>&1; then
    AAPT2_FLAG+=("-Pandroid.aapt2FromMavenOverride=$(command -v aapt2)")
  fi
  ./gradlew :app:assembleRelease "${AAPT2_FLAG[@]}"
  echo "Native Android R8 Release APK: $ROOT_DIR/app/build/outputs/apk/release/app-release.apk"
  echo "R8 Mapping: $ROOT_DIR/app/build/outputs/mapping/release/mapping.txt"
fi
