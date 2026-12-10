#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
MANIFEST="$REPO_ROOT/rust-core/Cargo.toml"
OUT_DIR="$REPO_ROOT/rust-core/bindings/kotlin"
CRATE_DIR="$REPO_ROOT/rust-core"

if [[ ! -f "$MANIFEST" ]]; then
  echo "[gen-kotlin] ERROR: manifest not found: $MANIFEST" >&2
  exit 1
fi

uname_s="$(uname -s | tr '[:upper:]' '[:lower:]')"
case "$uname_s" in
  mingw*|msys*|cygwin*|windows_nt*) lib_name="rust_core.dll" ;;
  darwin*) lib_name="librust_core.dylib" ;;
  linux*) lib_name="librust_core.so" ;;
  *)
    echo "[gen-kotlin] ERROR: unsupported host OS: $uname_s" >&2
    exit 1
    ;;
esac

LIB_PATH="$CRATE_DIR/target/debug/$lib_name"

echo "[gen-kotlin] repo root: $REPO_ROOT"
echo "[gen-kotlin] host os:   $uname_s"
echo "[gen-kotlin] library:   $LIB_PATH"
echo "[gen-kotlin] out dir:   $OUT_DIR"

echo "[gen-kotlin] >>> building host library (debug)"
cargo build --manifest-path "$MANIFEST" --lib

if [[ ! -f "$LIB_PATH" ]]; then
  echo "[gen-kotlin] ERROR: built library not found at $LIB_PATH" >&2
  echo "[gen-kotlin] Hint: check crate name and target dir." >&2
  exit 1
fi

mkdir -p "$OUT_DIR"

echo "[gen-kotlin] >>> generating Kotlin bindings (UniFFI 0.33.0 via pinned crate)"
(
  cd "$CRATE_DIR"
  cargo run --manifest-path "$MANIFEST" --features cli --bin uniffi-bindgen -- \
    generate --no-format --library "target/debug/$lib_name" --language kotlin --out-dir "bindings/kotlin"
)

if [[ ! -f "$OUT_DIR/uniffi/rust_core/rust_core.kt" ]]; then
  echo "[gen-kotlin] ERROR: expected binding not found: $OUT_DIR/uniffi/rust_core/rust_core.kt" >&2
  exit 1
fi

echo "[gen-kotlin] SUCCESS: Kotlin bindings generated at $OUT_DIR/uniffi/rust_core/rust_core.kt"
echo "[gen-kotlin] NOTE: generated from host library for binding generation only; do NOT package host DLL/.so into Android APK."
