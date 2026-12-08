#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
MANIFEST="$REPO_ROOT/rust-core/Cargo.toml"

if [[ ! -f "$MANIFEST" ]]; then
  echo "[verify-rust] ERROR: manifest not found: $MANIFEST" >&2
  exit 1
fi

run_step() {
  local label="$1"
  shift
  echo "[verify-rust] >>> $label"
  if "$@"; then
    echo "[verify-rust] OK: $label"
  else
    local code=$?
    echo "[verify-rust] FAILED ($code): $label" >&2
    exit "$code"
  fi
}

echo "[verify-rust] repo root: $REPO_ROOT"
echo "[verify-rust] manifest:  $MANIFEST"

run_step "cargo fmt --check" cargo fmt --manifest-path "$MANIFEST" --check
run_step "cargo test" cargo test --manifest-path "$MANIFEST"
run_step "cargo clippy (deny warnings)" cargo clippy --manifest-path "$MANIFEST" --all-targets -- -D warnings
run_step "cargo check (uniffi-bindgen, feature cli)" cargo check --manifest-path "$MANIFEST" --features cli --bin uniffi-bindgen

echo "[verify-rust] SUCCESS: all Rust verification steps passed."
