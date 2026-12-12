#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
JNI_DIR="$REPO_ROOT/android/app/src/main/jniLibs"
PROFILE="${1:-release}"

case "$PROFILE" in
  release|debug) ;;
  *)
    echo "[android-native] ERROR: profile must be 'release' or 'debug' (got: $PROFILE)" >&2
    exit 1
    ;;
esac

if ! command -v cargo-ndk >/dev/null 2>&1; then
  echo "[android-native] ERROR: cargo-ndk not found." >&2
  echo "[android-native] Install it with: cargo install cargo-ndk" >&2
  exit 1
fi

ndk_dir="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
if [[ -z "$ndk_dir" ]]; then
  local_props="$REPO_ROOT/android/local.properties"
  sdk_dir=""
  if [[ -f "$local_props" ]]; then
    sdk_dir="$(sed -n 's/^sdk\.dir=//p' "$local_props" | tr -d '\r' | sed 's/\\\\:/:/g; s/\\:/:/g')"
  fi
  if [[ -z "$sdk_dir" ]]; then
    sdk_dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
  fi
  if [[ -n "$sdk_dir" ]]; then
    # Convert Windows path (C:/...) to MSYS path (/c/...) when running under Git Bash.
    if command -v cygpath >/dev/null 2>&1; then
      sdk_dir="$(cygpath -u "$sdk_dir" 2>/dev/null || echo "$sdk_dir")"
    fi
    if [[ -d "$sdk_dir/ndk" ]]; then
      ndk_dir="$(find "$sdk_dir/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
    fi
  fi
fi

if [[ -z "$ndk_dir" || ! -d "$ndk_dir" ]]; then
  echo "[android-native] ERROR: Android NDK not found." >&2
  echo "[android-native] Set ANDROID_NDK_HOME or install an NDK under the SDK's ndk/ directory." >&2
  exit 1
fi

export ANDROID_NDK_HOME="$ndk_dir"

echo "[android-native] repo:    $REPO_ROOT"
echo "[android-native] ndk:     $ndk_dir"
echo "[android-native] profile: $PROFILE"
echo "[android-native] output:  $JNI_DIR"

mkdir -p "$JNI_DIR"

build_args=(
  --platform 26
  -t arm64-v8a
  -t armeabi-v7a
  -t x86
  -t x86_64
  -o "$JNI_DIR"
  build
)
if [[ "$PROFILE" == "release" ]]; then
  build_args+=(--release)
fi

(
  cd "$REPO_ROOT/rust-core"
  cargo ndk "${build_args[@]}"
)

for abi in arm64-v8a armeabi-v7a x86 x86_64; do
  lib="$JNI_DIR/$abi/librust_core.so"
  if [[ ! -f "$lib" ]]; then
    echo "[android-native] ERROR: expected library missing: $lib" >&2
    exit 1
  fi
done

echo "[android-native] SUCCESS: librust_core.so built for arm64-v8a, armeabi-v7a, x86, x86_64"
echo "[android-native] NOTE: do not copy host rust_core.dll or host .so files into jniLibs."
