# Phase 3 — UniFFI Integration

This document describes how Primer bridges its platform-independent Rust core to
Kotlin through [UniFFI](https://mozilla.github.io/uniffi-rs/). It is the reference
for schema, bindings, error handling, and regeneration.

- **UniFFI version:** pinned to exactly **0.33.0** (see `rust-core/Cargo.toml`).
- **Crate:** `rust-core` (`crate-type = ["cdylib", "rlib"]`, Rust edition 2024).
- **Exposed package (Kotlin):** `uniffi.rust_core`.
- **Generated file:** `rust-core/bindings/kotlin/uniffi/rust_core/rust_core.kt`.

---

## 1. Why Primer uses UniFFI

Primer keeps deterministic business logic (routine progress, reminder eligibility,
wake-window rules, snooze/follow-up limits, deduplication) in Rust. Kotlin owns the
Android platform layer (notifications, alarms, screen events, persistence, UI).

UniFFI generates the FFI scaffolding and the Kotlin bindings from a small, explicit
Rust API so that:

- The FFI surface stays small and reviewable.
- Types are converted consistently in both directions.
- Errors cross the boundary safely instead of panicking the process.
- The generation step is reproducible from a clean checkout.

Primer deliberately does **not** expose the whole domain model. Only the reminder
evaluation entry point is exported for Phase 3.

---

## 2. Architecture

```text
Kotlin / Android (Phase 4+)
    │  calls generated Kotlin API
    ▼
uniffi.rust_core.rust_core.kt        (generated, checked in)
    │  uses JNA to call native symbols
    ▼
Native library (host: rust_core.dll | Android: librust_core.so)
    │  uniffi::setup_scaffolding!() + #[uniffi::export]
    ▼
rust-core/src/ffi.rs                 (FFI-safe mirror types + mapping)
    ▼
rust-core/src/api.rs                 (pure domain entry point)
    ▼
rust-core/src/rules/*, models/*, errors.rs   (no UniFFI dependency)
```

Key rule: the domain modules (`models`, `rules`, `api`, `errors`) are independent of
UniFFI. Only `ffi.rs` and the `uniffi::setup_scaffolding!()` call in `lib.rs` know
about UniFFI. This keeps the core testable on Windows with plain `cargo test`.

### Library loading

The generated Kotlin resolves the native library name through
`findLibraryName("rust_core")`, which returns `rust_core`. The host library is:

- Windows: `rust-core/target/debug/rust_core.dll`
- Linux: `rust-core/target/debug/librust_core.so`
- macOS: `rust-core/target/debug/librust_core.dylib`

For the host JVM smoke test this is provided through `-Djna.library.path`. On
Android, the library is packaged as `librust_core.so` inside the APK `jniLibs`
(see `ANDROID_NATIVE_SETUP.md`).

---

## 3. Rust FFI surface

Source of truth: `rust-core/src/ffi.rs`.

### 3.1 Exported function

```rust
#[uniffi::export]
pub fn evaluate_reminder(
    input: FfiReminderEvaluationInput,
) -> Result<FfiReminderDecision, FfiDomainError>
```

`evaluate_reminder` is the **single** exported function for Phase 3. It is pure and
deterministic: all time and state inputs are passed explicitly, so behavior does not
depend on the device clock inside Rust.

### 3.2 Kotlin signature

```kotlin
@Throws(FfiDomainException::class)
fun evaluateReminder(input: FfiReminderEvaluationInput): FfiReminderDecision
```

### 3.3 Input record — `FfiReminderEvaluationInput`

| Kotlin field                | Kotlin type              | Meaning |
|-----------------------------|--------------------------|---------|
| `enabled`                   | `Boolean`                | Reminder feature enabled for this policy |
| `wakeWindowStartHour`       | `UByte`                  | Wake window start hour (0–23) |
| `wakeWindowStartMinute`     | `UByte`                  | Wake window start minute (0–59) |
| `wakeWindowEndHour`         | `UByte`                  | Wake window end hour (0–23) |
| `wakeWindowEndMinute`       | `UByte`                  | Wake window end minute (0–59) |
| `snoozeMinutes`             | `UShort`                 | Snooze duration; must be > 0 |
| `maxFollowUps`              | `UByte`                  | Bounded follow-up count |
| `followUpIntervalMinutes`   | `UShort`                 | Minimum minutes between reminders |
| `profile`                   | `FfiNotificationProfile` | Gentle / Noticeable / Persistent |
| `nowHour`                   | `UByte`                  | Current local hour (0–23) |
| `nowMinute`                 | `UByte`                  | Current local minute (0–59) |
| `routineCompleted`          | `Boolean`                | Routine already completed today |
| `initialSentToday`          | `Boolean`                | Initial reminder already sent today |
| `followUpsSent`             | `UByte`                  | Follow-ups already sent |
| `minutesSinceLastReminder`   | `UShort?`                | Minutes since last reminder (nullable) |
| `snoozeActive`              | `Boolean`                | A snooze is currently active |
| `kind`                      | `FfiTriggerKind`         | Initial / FollowUp |
| `triggerAlreadyEmitted`     | `Boolean`                | Caller-side idempotency key already processed |

### 3.4 Enums

`FfiNotificationProfile`: `GENTLE`, `NOTICEABLE`, `PERSISTENT`.

`FfiTriggerKind`: `INITIAL`, `FOLLOW_UP`.

`FfiReminderDecision`:

| Kotlin value | Meaning |
|---|---|
| `ALLOW_INITIAL` | Initial reminder may be dispatched |
| `ALLOW_FOLLOW_UP` | Follow-up reminder may be dispatched |
| `DENY_DISABLED` | Reminder feature disabled |
| `DENY_OUTSIDE_WAKE_WINDOW` | Current time outside wake window |
| `DENY_ROUTINE_COMPLETED` | Routine already completed |
| `DENY_ALREADY_SENT_INITIAL` | Initial already sent today |
| `DENY_DUPLICATE_TRIGGER` | Idempotency key already processed |
| `DENY_NO_INITIAL_SENT` | Follow-up requested before any initial |
| `DENY_FOLLOW_UP_LIMIT_REACHED` | Follow-up count reached the bound |
| `DENY_FOLLOW_UP_TOO_SOON` | Too soon since last reminder |
| `DENY_MISSING_LAST_REMINDER_TIME` | Follow-up needs last-reminder time |
| `DENY_SNOOZED` | Snooze active |
| `DENY_NOT_PERSISTENT_PROFILE` | Follow-up only valid for Persistent |

The decision is a pure value. The Kotlin layer decides which platform action (if any)
to perform. Rust never sends notifications.

---

## 4. FFI contract review (Task F)

### 4.1 Internal error type is preserved

`DomainError` (`rust-core/src/errors.rs`) remains the single internal domain error.
`ffi.rs` maps each `DomainError` to a small FFI-safe error type with a stable code.
The domain layer is not rewritten to satisfy the FFI.

### 4.2 Domain stays independent from UniFFI

`errors.rs`, `models/*`, `rules/*`, and `api.rs` contain no UniFFI attributes or
imports. UniFFI is confined to `ffi.rs` and `lib.rs` scaffolding. Domain logic can be
changed and tested without considering the binding layer.

### 4.3 Error representation and machine-readable codes

The FFI error is:

```rust
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Error)]
#[uniffi(flat_error)]
pub enum FfiDomainError {
    Message(String),
}
```

Each error string is formatted as **`code: message`**, where `code` is a stable
machine-readable identifier and `message` is human-readable diagnostic detail.

| Stable code | Originating `DomainError` |
|---|---|
| `empty_routine_name` | `EmptyRoutineName` |
| `empty_activity_id` | `EmptyActivityId` |
| `empty_activity_title` | `EmptyActivityTitle` |
| `empty_routine_id` | `EmptyRoutineId` |
| `multiple_first_actions` | `MultipleFirstActions` |
| `duplicate_activity_id` | `DuplicateActivityId(_)` |
| `activity_not_found` | `ActivityNotFound(_)` |
| `invalid_time` | `InvalidTime { .. }` |
| `invalid_minutes` | `InvalidMinutes(_)` |
| `invalid_date` | `InvalidDate { .. }` |
| `invalid_status_transition` | `InvalidStatusTransition { .. }` |
| `invalid_policy` | `InvalidPolicy(_)` |

**Decision:** stable machine-readable codes are necessary, because the Android layer
may react differently to different failure classes (for example, a bad configuration
versus a bad time input). Parsing free-form English text would be fragile.

**Contract:** Kotlin code must key off the stable `code` prefix (the text before the
first `": "`), never off the human-readable `message` body. This prefix is treated as
public API. It is locked by the Rust test
`ffi::tests::every_domain_error_maps_to_stable_code`; changing or removing a code is a
**breaking change** and must be done deliberately with a version/release note.

### 4.4 Why not a typed error enum yet

A fully typed UniFFI error enum (one Kotlin exception subclass per `DomainError`
variant) is possible, but it would expand the public FFI surface for Phase 3 and
require regenerating bindings. The current `code: message` format already provides
machine-readable codes with the diagnostic detail needed for logs. This is recorded as
a deliberate limitation; the typed enum can be introduced later as a documented,
versioned change if consumers need exhaustive `when` handling in Kotlin.

### 4.5 Compatibility implications

- Adding a new stable code is backward compatible (callers must tolerate unknown
  codes by falling back to a generic error path).
- Renaming or removing a code is a breaking change.
- The current generated bindings do **not** need changes for the review; the review
  only formalized and tested the existing contract. Regenerating the bindings with
  `scripts/generate-kotlin-bindings.sh` must produce an identical `rust_core.kt`.

---

## 5. Generated binding location

```text
rust-core/bindings/kotlin/uniffi/rust_core/rust_core.kt   # package uniffi.rust_core
```

The generated file is committed to the repository and must never be edited by hand.
All behavior changes go through the Rust source, then the bindings are regenerated.

---

## 6. Regenerating the Kotlin bindings

From the repository root (Git Bash):

```bash
bash scripts/generate-kotlin-bindings.sh
```

The script:

1. Locates the repository root regardless of the current directory.
2. Detects the host OS and the correct library extension
   (`.dll`, `.so`, `.dylib`).
3. Builds the host Rust library (`cargo build --lib`).
4. Runs the pinned `uniffi-bindgen` binary (`--features cli`, `--no-format`) to
   generate Kotlin into `rust-core/bindings/kotlin`.
5. Fails with a non-zero exit code if any step fails.

`--no-format` is intentional: it disables optional `ktlint` post-processing so the
generated file is byte-for-byte reproducible whether or not `ktlint` happens to be
installed on a developer machine. Regenerating on a clean checkout produces an
identical `rust_core.kt`.

Manual equivalent:

```bash
cargo build --manifest-path rust-core/Cargo.toml --lib
cargo run --manifest-path rust-core/Cargo.toml --features cli --bin uniffi-bindgen -- \
  generate --no-format --library rust-core/target/debug/rust_core.dll \
  --language kotlin --out-dir rust-core/bindings/kotlin
```

(Use the correct library extension for your host OS.)

> Bindings are generated from the **host** library. That is only for code generation.
> The Windows DLL must never be shipped inside an Android APK.

---

## 7. JNA runtime dependency

The generated Kotlin uses [JNA](https://github.com/java-native-access/jna)
(`com.sun.jna.*`) to load and call the native library. Consumers of the bindings need
JNA at runtime:

```kotlin
dependencies {
    implementation("net.java.dev.jna:jna:5.15.0")
}
```

- Host JVM smoke test: `net.java.dev.jna:jna:5.15.0` (see
  `smoke-tests/kotlin-jvm/build.gradle.kts`).
- Android: the same JNA artifact is required; verify the current recommended version
  for the chosen Android setup when Phase 4 begins. Do not pin a version by guessing
  for the Android build.

JNA resolves `rust_core` using the platform library loader. On the host, point it at
the build output with `-Djna.library.path=<dir containing rust_core.dll>`. On Android,
package `librust_core.so` under the APK's `jniLibs`.

---

## 8. Host Windows DLL vs Android native SO

These are different build products and must not be confused:

| Aspect | Host (Windows) | Android |
|---|---|---|
| File | `rust_core.dll` | `librust_core.so` per ABI |
| Built by | `cargo build` (host toolchain) | `cargo ndk` / cross-compilation for Android targets |
| Location | `rust-core/target/debug/` | `app/src/main/jniLibs/<abi>/` |
| Purpose | binding generation + host smoke test | runtime native library inside the APK |
| Ships to users | No | Yes (one `.so` per supported ABI) |

Passing host tests and generating bindings proves the Rust logic compiles for Windows
and that the bridge shape is correct. It does **not** prove Android cross-compilation,
NDK linking, JNA loading on Android, or runtime integration. Those are verified in a
later phase with Android tooling.

---

## 9. Known limitations

- Only `evaluate_reminder` is exposed. Routine/progress APIs are not on the FFI yet.
- Error fidelity is limited to the `code: message` string (see §4.4).
- All scheduling, notifications, screen events, and persistence remain in Kotlin.
- The host smoke test proves JVM interoperability on Windows only; it is not an
  Android runtime test.
- Bindings are generated from the host library; Android `.so` files require a
  cross-compilation step that is not part of Phase 3.5.
- Unsigned Rust values map to Kotlin `UByte`/`UShort`; callers must pass values in
  the valid ranges. Out-of-range values are rejected by domain validation where
  applicable.

---

## 10. Testing

Run the full Rust verification:

```bash
bash scripts/verify-rust.sh
```

This runs `cargo fmt --check`, `cargo test`, `cargo clippy --all-targets -- -D warnings`,
and `cargo check --features cli --bin uniffi-bindgen`.

Run the host JVM interoperability smoke test (requires a JDK and Gradle; see
`smoke-tests/kotlin-jvm/`):

```bash
cd smoke-tests/kotlin-jvm
gradle runSmoke
```

Expected output includes:

```text
SMOKE_OK decision=ALLOW_INITIAL error=invalid_time: invalid time ...
```

The smoke test verifies:

1. The generated Kotlin bindings load the Windows host DLL through JNA.
2. `evaluateReminder` returns `ALLOW_INITIAL` for a valid input.
3. An invalid time throws `FfiDomainException` with the stable `invalid_time:` code.

### Host toolchain notes

- The smoke test is a **host-only** convenience check. It uses its own Kotlin Gradle
  plugin version (`2.5.0`) and JNA `5.15.0`, chosen to run on the currently installed
  JDK 25 / Gradle 9.x. These versions are independent of the Android build; the
  Android Kotlin/AGP/Gradle/JDK combination is decided deliberately in Phase 4.
- The build targets JVM 17 bytecode (`jvmTarget = 17`) and does not require a specific
  JDK toolchain to be installed. It runs on whatever JDK Gradle itself is using.
- `runSmoke` passes `-Djna.library.path` pointing at `rust-core/target/debug` and
  supplies `--enable-native-access=ALL-UNNAMED` to keep JDK 25 JNA warnings quiet.
- Changing the Rust FFI surface requires regenerating the bindings before this test.

