# Primer

**Primer** adalah aplikasi pendamping rutinitas harian premium, *local-first* untuk Android. Dibangun dengan Kotlin, Jetpack Compose, dan inti logika bisnis ditulis dalam Rust yang diekspos ke Android melalui UniFFI.

> **Status:** MVP (v0.1.0) — Fase 8: Polish & MVP Validation  
> **Platform:** Android (minSdk 24, targetSdk 35)  
> **Arsitektur:** Kotlin + Jetpack Compose (UI) + Rust Core (domain logic via UniFFI)

---

## 📥 Install Langsung (Tanpa Build) — **Paling Cepat**

[![GitHub Release](https://img.shields.io/github/v/release/cikoo1309/Primer?label=Latest%20Release)](https://github.com/cikoo1309/Primer/releases/latest)
[![Download APK](https://img.shields.io/github/downloads/cikoo1309/Primer/total?label=APK%20Downloads)](https://github.com/cikoo1309/Primer/releases/latest)

1. Buka **[Releases terbaru](https://github.com/cikoo1309/Primer/releases/latest)**
2. Unduh **`Primer-v0.1.0-debug.apk`** (atau file APK terbaru di release)
3. Di Android: **Settings → Security → Install unknown apps** → izinkan browser/file manager Anda
4. Buka file APK → **Install**

> ⚠️ **Debug APK** — tidak ditandatangani (unsigned), hanya untuk testing. Untuk distribusi produksi, gunakan *signed release build* (`./gradlew assembleRelease` + signing config).

---

## 🎯 Tujuan Aplikasi

Primer membantu pengguna membangun dan mempertahankan rutinitas harian yang sehat dengan pendekatan:

- **Local-first** — Semua data tersimpan di perangkat. Tidak ada akun, cloud, atau kebutuhan jaringan.
- **Privasi** — Data tidak diunggah. Backup Android dinonaktifkan (`allowBackup=false`).
- **Fokus pada esensial** — Tanpa fitur sosial, AI coaching, app blocking, atau monitoring aktivitas aplikasi lain.
- **Transparan** — Insight bersifat ringkasan jujur (aktivitas selesai, hari dengan penyelesaian, *completion rate* jendela waktu terdekat). Tidak ada interpretasi kesehatan.

---

## ✨ Fitur Utama (MVP)

| Area | Deskripsi |
|------|-----------|
| **Onboarding** | Sambutan, konfigurasi *wake window*, rutinitas starter opsional, permintaan izin notifikasi, edukasi Usage Access opsional. |
| **Dashboard Hari Ini** | Sapaan kontekstual, aktivitas hari ini, progres (dihitung Rust core), aksi actionable berikutnya, *quick add*, complete/undo, start, skip, reorder, edit, delete dengan undo. |
| **Rencana (Plan)** | Template rutinitas & *dated intentions*, pemilihan *first-action*, *activity snapshots* (edit template tidak menimpa aktivitas harian yang lalu). |
| **Pengingat (Reminders)** | Channel notifikasi, profil *gentle/noticeable* via pemilihan suara, aksi snooze/dismiss, *bounded follow-ups*, notifikasi tes, *scheduled fallback* via `AlarmManager`, rekonsiliasi reboot & perubahan waktu/zona waktu. |
| **Deteksi Bangun Cerdas (Best-effort)** | *Dynamic screen receiver* (process-scoped) + rekonsiliasi *Usage Events* opsional saat Usage Access diberikan. |
| **Insight** | Ringkasan dasar: aktivitas selesai, hari dengan penyelesaian, *recent-window completion rate*. |
| **Pengaturan** | Kontrol pengingat, toggle *smart wake*, pintasan izin notifikasi/Usage Access, reset data lokal. |

---

## ⚠️ Keterbatasan Platform Android (Wajib Dibaca)

> Primer mengikuti batasan platform Android. Behavior berikut **bukan bug**, melainkan keterbatasan sistem:

| Keterbatasan | Penjelasan |
|--------------|------------|
| **Event layar tidak terjamin** | `ACTION_SCREEN_ON` ditangani *dynamic receiver* yang hanya hidup saat proses aplikasi aktif. Setelah proses *killed/cached*, sinyal layar bisa terlewat. Pengingat terjadwal menjadi *fallback*. |
| **Usage Access opsional & khusus** | `UsageStatsManager` butuh izin user via Settings. Mengembalikan event yang bisa di-*query*, bukan callback real-time. Rekonsiliasi hanya jalan saat aplikasi bisa query lagi (mis. saat proses start). Tanpa Usage Access, deteksi cerdas hanya jalan saat proses hidup. |
| **Timing alarm exact tidak terjamin** | Manifest meminta `SCHEDULE_EXACT_ALARM` hanya sampai Android 12L; versi baru pakai *inexact fallback* by design. Pengiriman bisa tertunda Doze, battery optimization, atau batasan vendor. |
| **Do Not Disturb / mode senyap dihormati** | Primer tidak menaikkan volume atau melewati kontrol notifikasi user/sistem. |
| **Force-stop menghentikan background work** | App yang di-force-stop tidak lanjut deteksi background; resume hanya setelah user buka app lagi. |
| **Reboot / perubahan waktu** | Memicu *rescheduling* dari data tersimpan di mana Android mengizinkan, tapi pengiriman tetap mengikuti batasan di atas. |
| **Izin notifikasi ditolak** | Menonaktifkan pengiriman pengingat. Fitur non-notifikasi tetap bisa dipakai. Settings menjelaskan mengapa pengingat tidak muncul. |
| **Emulator vs perangkat fisik** | Perilaku background/battery/vendor bisa beda. Lulus emulator ≠ lulus perangkat fisik. |

---

## 🏗️ Arsitektur & Teknologi

```
Primer/
├── android/                 # Project Android (Kotlin + Gradle KTS)
│   └── app/
│       ├── src/main/java/app/primer/
│       │   ├── data/        # Room DB, DataStore, Repository, RustCoreGateway
│       │   ├── feature/     # Compose screens + ViewModels (today, plan, insights, onboarding, settings)
│       │   ├── notification/# Reminder channels, scheduler, receivers, smart wake
│       │   ├── ui/          # Theme, components, PrimerApp, MainActivity
│       │   ├── navigation/  # Destinasi & Scaffold
│       │   └── di/          # AppContainer (manual DI)
│       └── build.gradle.kts
├── rust-core/               # Rust crate (domain logic)
│   ├── src/
│   │   ├── api.rs           # FFI entry points (evaluate_reminder, dll)
│   │   ├── models/          # Activity, Routine, Reminder, Time, ProgressSummary
│   │   ├── rules/           # Notification rules, wake window, follow-up logic
│   │   ├── ffi.rs           # UniFFI scaffolding
│   │   └── lib.rs           # Public exports
│   ├── Cargo.toml
│   └── bindings/kotlin/     # Generated Kotlin bindings (UniFFI)
├── scripts/                 # Build & verification scripts
│   ├── build-android-native.sh
│   ├── doctor.sh
│   ├── generate-kotlin-bindings.sh
│   └── verify-rust.sh
├── smoke-tests/             # JVM smoke tests
└── docs/                    # Dokumentasi internal
```

### Kunci Teknis

| Lapisan | Teknologi |
|---------|-----------|
| **UI** | Jetpack Compose, Material 3, Navigation Compose |
| **State** | ViewModel + StateFlow / Compose State |
| **Persistensi** | Room (SQLite) + DataStore (Preferences) |
| **Domain Logic** | Rust (compile ke `cdylib` + JNI via UniFFI) |
| **FFI** | UniFFI → generate Kotlin bindings |
| **Background** | `AlarmManager` (exact/inexact), `BootReceiver`, dynamic `ACTION_SCREEN_ON` receiver |
| **Notifikasi** | `NotificationCompat`, channels, actions (snooze/dismiss), profiles suara |
| **DI** | Manual `AppContainer` (tanpa Hilt/Koin) |
| **Testing** | `cargo test`, JUnit (Kotlin/JVM), Android instrumented tests |

---

## 🚀 Cara Build & Jalankan

### Prasyarat

- **Android Studio** (Koala / Ladybug / terbaru) dengan Android SDK 35
- **Rust toolchain** (stable) — `rustup default stable`
- **NDK** (via Android Studio SDK Manager) — versi yang kompatibel dengan `local.properties`
- **Gradle** (wrapper sudah disediakan: `./gradlew`)

### 1. Clone & Setup

```bash
git clone https://github.com/cikoo1309/Primer.git
cd Primer
```

### 2. Verifikasi Rust Toolchain

```bash
cd rust-core
cargo --version
rustup target add aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android
cargo test --manifest-path Cargo.toml
cd ..
```

### 3. Generate Kotlin Bindings (UniFFI)

```bash
./scripts/generate-kotlin-bindings.sh
# atau manual:
cd rust-core
cargo run --bin uniffi-bindgen --features=uniffi/cli -- generate --library target/release/librust_core.so --language kotlin --out-dir ../android/app/src/main/java
cd ..
```

> **Catatan:** Bindings sudah di-commit di `android/app/src/main/java/app/primer/rust/`. Regenerate hanya jika mengubah API Rust (`api.rs`, `models/`, `rules/`).

### 4. Build Native Libraries (Android)

```bash
./scripts/build-android-native.sh
# Script ini akan cargo build --release untuk 4 target Android ABI
# Output .so disalin ke android/app/src/main/jniLibs/<abi>/
```

### 5. Build & Install APK (Debug)

```bash
cd android
./gradlew assembleDebug
# APK: android/app/build/outputs/apk/debug/app-debug.apk
```

Atau buka project `android/` di Android Studio → **Run ▶️**.

---

## 🧪 Testing

| Jenis | Perintah |
|-------|----------|
| **Rust unit tests** | `cd rust-core && cargo test` |
| **Rust lint & format** | `cd rust-core && ./scripts/verify-rust.sh` (format + clippy + test) |
| **Kotlin/JVM unit tests** | `cd android && ./gradlew testDebugUnitTest` |
| **Android instrumented tests** | `cd android && ./gradlew connectedDebugAndroidTest` (butuh emulator/device) |
| **Smoke tests (JVM)** | `cd smoke-tests/kotlin-jvm && ./gradlew test` |

---

## 📦 Struktur Data (Ringkas)

### Routine & Activity
- **Routine** — Template rutinitas (id, nama, langkah-langkah `RoutineStep`).
- **Activity** — Instansiasi harian dari step (status: `Pending`/`InProgress`/`Completed`/`Skipped`, `firstAction` flag).
- **ProgressSummary** — `completed`, `total`, `percentage` (dihitung Rust).

### Reminder
- **ReminderPolicy** — `enabled`, `wakeWindowStart/End`, `initialDelayMin`, `maxFollowUps`, `followUpIntervalMin`, `profile` (`Gentle`/`Persistent`).
- **ReminderContext** — `now`, `routineCompleted`, `initialSentToday`, `followUpsSent`, `minutesSinceLastReminder`, `snoozeActive`.
- **ReminderDecision** — `None` / `Initial` / `FollowUp` / `Test` + `nextCheckInMinutes`.

### Wake Detection
- **SmartWakePolicy** — `enabled`, `usageAccessGranted`, `screenOnDebounceMs`.
- Deteksi: dynamic `ACTION_SCREEN_ON` receiver + *Usage Events* reconciliation (opsional).

---

## 🔐 Izin yang Dibutuhkan

| Izin | Alasan | Wajib? |
|------|--------|--------|
| `POST_NOTIFICATIONS` (Android 13+) | Tampilkan pengingat | Ya (untuk reminder) |
| `SCHEDULE_EXACT_ALARM` (≤ Android 12L) | Alarm tepat waktu | Ya (best-effort) |
| `USE_EXACT_ALARM` (Android 13+) | Alarm tepat waktu | Ya (best-effort) |
| `RECEIVE_BOOT_COMPLETED` | Reschedule setelah reboot | Ya |
| `Usage Access` (Settings → Security → Usage Access) | Deteksi bangun cerdas via Usage Events | **Tidak** (opsional, fitur enhanced) |

> Tanpa izin notifikasi: fitur non-reminder tetap berfungsi. Settings menampilkan status & deep-link ke pengaturan sistem.

---

## 🛠️ Scripts Tersedia

| Script | Fungsi |
|--------|--------|
| `scripts/verify-rust.sh` | `cargo fmt --check && cargo clippy -- -D warnings && cargo test` |
| `scripts/generate-kotlin-bindings.sh` | Generate UniFFI Kotlin bindings |
| `scripts/build-android-native.sh` | Build `.so` untuk 4 ABI Android (release) |
| `scripts/doctor.sh` | Cek toolchain (Rust, NDK, targets, cargo) |

---

## 📚 Dokumentasi Internal

- [`PRIMER_MASTER_PROMPT.md`](PRIMER_MASTER_PROMPT.md) — Spesifikasi produk & instruksi AI agent (master doc)
- [`docs/RELEASE_NOTES_MVP.md`](docs/RELEASE_NOTES_MVP.md) — Catatan rilis MVP (fitur, keterbatasan, privacy, testing status)
- [`docs/ANDROID_NATIVE_SETUP.md`](docs/ANDROID_NATIVE_SETUP.md) — Setup native build detail
- [`docs/PHASE3_UNIFFI.md`](docs/PHASE3_UNIFFI.md) — Integrasi UniFFI detail

---

## 🤝 Kontribusi

Project ini dikembangkan sebagai *personal/learning project* dengan bantuan AI coding agent. PR & issue welcome untuk:

- Perbaikan bug / edge case handling
- Aksesibilitas (TalkBack, font scaling)
- Testing perangkat fisik (vendor-specific behavior)
- Dokumentasi & contoh penggunaan

---

## 📄 Lisensi

**MIT License** — Bebas digunakan, dimodifikasi, dan didistribusikan. Lihat [LICENSE](LICENSE) (jika ada) atau tambahkan sendiri.

---

## 🙏 Acknowledgments

- **Rust** + **UniFFI** (Mozilla) — FFI yang aman & ergonomis
- **Kotlin** + **Jetpack Compose** — Modern Android UI toolkit
- **Room** + **DataStore** — Persistensi lokal yang solid
- **Material 3** — Design system

---

> **Catatan untuk User GitHub:**  
> Primer adalah aplikasi *local-first* — data Anda tidak keluar dari perangkat. Jika Anda mencari sinkronisasi cloud, akun, atau fitur sosial, aplikasi ini **bukan** untuk kasus penggunaan tersebut. Primer difokuskan pada satu hal: membantu Anda menjalankan rutinitas harian dengan andal, privat, dan tanpa gangguan.