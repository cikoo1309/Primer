# Android Native Setup — Phase 4 Preparation

This document prepares the native (Rust) side of Primer for the Android project that
will be created in **Phase 4**. It does not create the Android project, manifest, or UI.
It describes the prerequisites, target triples, packaging, and testing needed so the
Rust core can run on Android.

> Reminder: Phase 3.5 only validates the Rust host build, binding generation, and a
> JVM smoke test. Nothing here proves Android runtime behavior yet.

---

## 1. Prerequisites

| Tool | Purpose | Notes |
|---|---|---|
| Android Studio (latest stable) | IDE + SDK/NDK manager | Install at implementation time; do not guess versions |
| Android SDK Platform | Compile target | Install the platform matching the chosen `compileSdk` |
| Android SDK Build-Tools | Building the APK | Installed via SDK Manager |
| Android NDK | Native toolchain for Rust→Android | Pick a stable NDK version and pin it in the Gradle config |
| JDK | Gradle/Android build | Use the JDK bundled with Android Studio or a supported LTS JDK |
| Gradle | Build system | Use the Android Gradle Plugin's required Gradle version |
| Rust toolchain | Cross-compile the core | Already installed (host) |
| `cargo-ndk` | Rust→Android build helper | Install with `cargo install cargo-ndk` |
| `adb` | Device/emulator access | From platform-tools |

Environment variables commonly used (set in the developer shell; do not rely on
machine-specific config being committed):

```bash
# Example (Git Bash). Adjust paths to the local installation.
export ANDROID_HOME="$HOME/AppData/Local/Android/Sdk"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/<ndk-version>"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/ndk/<ndk-version>/toolchains/llvm/prebuilt/windows-x86_64/bin:$PATH"
```

Run the diagnostics script to see what is currently available:

```bash
bash scripts/doctor.sh
```

The script reports availability only; it never installs software or changes global
environment variables.

`local.properties` (created by Android Studio / the Android build) contains
machine-specific SDK paths and must remain untracked (it is already git-ignored).

---

## 2. Rust Android targets

Add only the targets you need. Initial candidates:

| Rust target triple | Android ABI | Typical use |
|---|---|---|
| `aarch64-linux-android` | `arm64-v8a` | Most modern 64-bit physical devices |
| `x86_64-linux-android` | `x86_64` | 64-bit emulators (x86_64 host) |
| `armv7-linux-androideabi` | `armeabi-v7a` | Older 32-bit ARM devices |

Optional (only if explicitly needed): `i686-linux-android` → `x86` (older 32-bit
emulators).

Install targets deliberately, not all at once:

```bash
rustup target add aarch64-linux-android
rustup target add x86_64-linux-android
rustup target add armv7-linux-androideabi
rustup target list --installed
```

If a target is missing, `cargo ndk` will fail with a clear "target may not be
installed" error; install exactly that target.

---

## 3. Cargo NDK

`cargo-ndk` wraps the NDK toolchain and cross-compiles the crate for Android.

Install (once):

```bash
cargo install cargo-ndk
cargo ndk --version
```

Build the Rust core for selected ABIs from the repository root:

```bash
# Repeatable helper used by the Android app build:
bash scripts/build-android-native.sh release
```

The script is a wrapper around the following command:

```bash
# Output a jniLibs-compatible tree under rust-core/target (or a chosen dir).
cargo ndk \
  -t arm64-v8a \
  -t x86_64 \
  -t armeabi-v7a \
  -o ./android/app/src/main/jniLibs \
  build --manifest-path rust-core/Cargo.toml --release --lib
```

Notes:

- `-t` consumes Android ABI names (`arm64-v8a`, `x86_64`, `armeabi-v7a`), which
  `cargo-ndk` maps to Rust target triples.
- `-o` writes `librust_core.so` into `<out>/<abi>/`, which is exactly the Android
  `jniLibs` layout.
- Android builds should use `--release` (smaller, faster) unless debugging native
  code.
- Adjust NDK selection with `--platform` (API level) if needed; choose the minimum
  SDK level the app supports. Do not guess — align with the app's `minSdk`.

Alternative without `cargo-ndk` (manual): configure `.cargo/config.toml` linker
entries per target and set the NDK `CC_<target>`/`AR_<target>` variables. `cargo-ndk`
is preferred because it handles the toolchain paths.

---

## 4. Native library packaging into `jniLibs`

The Android app expects:

```text
android/app/src/main/jniLibs/
├── arm64-v8a/
│   └── librust_core.so
├── x86_64/
│   └── librust_core.so
└── armeabi-v7a/
    └── librust_core.so
```

The generated UniFFI Kotlin binding names the library `rust_core` (from
`findLibraryName`), so the file must be `librust_core.so` (the `lib` prefix and `.so`
suffix are added by the loader/`cargo-ndk`). Do not rename it.

If the native build output lives outside `src/main`, point Gradle at it, for example:

```kotlin
android {
    sourceSets["main"].jniLibs.srcDirs("src/main/jniLibs", "../../rust-core/target/android-jni")
}
```

Packaging rules:

- Ship **only** Android `.so` files. Never put `rust_core.dll` in the APK.
- Ship one `.so` per supported ABI; declare the matching `ndk { abiFilters }` so the
  APK contains only the intended ABIs.
- Keep the `.so` uncompressed/usable by the platform loader (the default Gradle
  handling is fine; avoid custom packaging that breaks native libs).
- Generated Kotlin bindings are platform-independent source; they are the same for
  host and Android.

---

## 5. Kotlin/JNA integration

The generated bindings use JNA to load the native library:

```kotlin
// Generated: package uniffi.rust_core
import uniffi.rust_core.*
```

Add the JNA runtime dependency to the Android module:

```kotlin
dependencies {
    implementation("net.java.dev.jna:jna:<verified-version>@aar")
}
```

Use the `@aar` packaging so the Android native `libjnidispatch.so` binaries are
included; the plain JAR only covers desktop JVMs. On Android, verify the current JNA
version against the chosen Android/AGP/Kotlin setup at implementation time. Do not
copy the host smoke-test version blindly.

Calling pattern (same API as the host smoke test):

```kotlin
val decision = evaluateReminder(
    FfiReminderEvaluationInput(
        enabled = true,
        wakeWindowStartHour = 5u,
        wakeWindowStartMinute = 0u,
        wakeWindowEndHour = 9u,
        wakeWindowEndMinute = 0u,
        snoozeMinutes = 10u,
        maxFollowUps = 2u,
        followUpIntervalMinutes = 15u,
        profile = FfiNotificationProfile.PERSISTENT,
        nowHour = 6u,
        nowMinute = 30u,
        routineCompleted = false,
        initialSentToday = false,
        followUpsSent = 0u,
        minutesSinceLastReminder = null,
        snoozeActive = false,
        kind = FfiTriggerKind.INITIAL,
        triggerAlreadyEmitted = false,
    )
)
```

Wrap calls in `try/catch` for `FfiDomainException`; branch on the stable error code
prefix (`code: message`), not the human-readable text. See `PHASE3_UNIFFI.md`.

---

## 6. Identify the device ABI with ADB

```bash
adb devices
adb shell getprop ro.product.cpu.abi          # primary ABI
adb shell getprop ro.product.cpu.abilist      # all supported ABIs (comma-separated)
```

Map results to the packaging targets:

- `arm64-v8a` → build/ship `aarch64-linux-android`
- `x86_64` → build/ship `x86_64-linux-android`
- `armeabi-v7a` (often 32-bit fallback) → build/ship `armv7-linux-androideabi`

For emulators, the ABI depends on the system image (x86_64 images are common on Intel/
AMD hosts; Apple Silicon uses arm64). Inspect the emulator the same way with `adb`.

---

## 7. Testing requirements for Android (Phase 4+)

Host (already available):

- `bash scripts/verify-rust.sh` — Rust unit tests, formatting, Clippy, bindgen check.
- Host JVM smoke test — proves the bindings + JNA + host DLL work (Windows only).

Android (Phase 4 onward):

1. **Cross-compilation check** — `cargo ndk` succeeds for each shipped ABI and
   produces `librust_core.so`.
2. **Load test** — the app loads the native library without `UnsatisfiedLinkError`.
3. **Behavior test** — `evaluateReminder` returns the expected decision for a valid
   input, and throws a mapped `FfiDomainException` for invalid input.
4. **Emulator test** — at least one emulator matching a shipped ABI.
5. **Physical device test** — at least one physical device; confirm the correct ABI
   `.so` loads.
6. **Lifecycle/permissions** — verify that notification, alarm, and (optional) usage
   access behavior matches documented Android limits. These are Kotlin-side concerns,
   not proven by Rust tests.

Record which scenarios were tested on emulator versus physical hardware. Do not claim
Android compatibility based only on the Windows host DLL.

---

## 8. Checklist before starting Phase 4

- [ ] Android Studio + SDK + build-tools installed.
- [ ] NDK installed and `ANDROID_NDK_HOME` set.
- [ ] `cargo-ndk` installed and `cargo ndk --version` works.
- [ ] Required Rust Android targets added (start with `aarch64-linux-android`).
- [ ] Device/emulator ABI identified with `adb`.
- [ ] JNA version verified for the Android setup.
- [ ] Native `.so` packaged under `jniLibs/<abi>/librust_core.so`.
- [ ] `.gitignore` still excludes build outputs and `local.properties`.
- [ ] Windows `.dll` is not packaged into the APK.
