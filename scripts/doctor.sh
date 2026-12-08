#!/usr/bin/env bash
set -u

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"

echo "[doctor] Primer environment diagnostics"
echo "[doctor] repo root: $REPO_ROOT"
echo "[doctor] date: $(date -u +"%Y-%m-%dT%H:%M:%SZ" 2>/dev/null || date)"
echo

status_ok=0
status_warn=0

report() {
  local name="$1" required_for="$2" cmd="$3" version_cmd="$4"
  if command -v "$cmd" >/dev/null 2>&1; then
    local path ver
    path="$(command -v "$cmd")"
    ver="$(eval "$version_cmd" 2>&1 | head -n 1 || true)"
    printf "[OK]      %-14s | %-28s | %s\n" "$name" "$required_for" "$path"
    printf "          version: %s\n" "${ver:-unknown}"
    status_ok=$((status_ok+1))
  else
    printf "[MISSING] %-14s | %-28s | not found in PATH\n" "$name" "$required_for"
    status_warn=$((status_warn+1))
  fi
}

echo "== Required for current Rust/Phase 3.5 =="
report "rustc"      "Phase 1-3.5 (Rust)"           rustc  "rustc --version"
report "cargo"      "Phase 1-3.5 (Rust)"           cargo  "cargo --version"
report "rustup"     "Phase 1-3.5 (toolchain)"      rustup "rustup --version"
report "git"        "dev workflow"                 git    "git --version"
report "bash"       "scripts (Git Bash)"           bash   "bash --version"

echo
echo "== Optional now / Required for Android Phase 4+ =="
report "java"       "Phase 4+ Android/Gradle"      java   "java -version"
if command -v javac >/dev/null 2>&1; then
  printf "[OK]      %-14s | %-28s | %s\n" "javac" "Phase 4+ Android/Gradle (JDK)" "$(command -v javac)"
  printf "          version: %s\n" "$(javac -version 2>&1 | head -n 1)"
  status_ok=$((status_ok+1))
else
  printf "[MISSING] %-14s | %-28s | not found (JRE-only installs are insufficient)\n" "javac" "Phase 4+ Android/Gradle (JDK)"
  status_warn=$((status_warn+1))
fi
report "adb"        "Phase 4+ device install/debug" adb    "adb version"
report "sdkmanager" "Phase 4+ Android SDK mgmt"    sdkmanager "sdkmanager --version"
report "ndk-build"  "Phase 4+ Android NDK (alt)"   ndk-build "ndk-build --version"
report "cargo-ndk"  "Phase 4+ Rust->Android build" cargo-ndk "cargo ndk --version"

# Environment hints (non-fatal)
echo
echo "== Environment hints =="
if [[ -n "${ANDROID_HOME:-}" ]]; then
  echo "[INFO] ANDROID_HOME=$ANDROID_HOME"
else
  echo "[INFO] ANDROID_HOME not set (needed for Phase 4+)."
fi
if [[ -n "${ANDROID_NDK_HOME:-}" ]]; then
  echo "[INFO] ANDROID_NDK_HOME=$ANDROID_NDK_HOME"
else
  echo "[INFO] ANDROID_NDK_HOME not set (needed for Phase 4+)."
fi
if [[ -n "${JAVA_HOME:-}" ]]; then
  echo "[INFO] JAVA_HOME=$JAVA_HOME"
else
  echo "[INFO] JAVA_HOME not set (recommended for Phase 4+)."
fi

echo
echo "[doctor] summary: $status_ok available, $status_warn missing"
echo "[doctor] NOTE: Missing Android tools do NOT fail Phase 3/3.5 verification."
echo "[doctor] This script does not install software or modify global environment variables."
exit 0
