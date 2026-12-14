# PRIMER — MVP Release Notes (Internal)

**Version:** 0.1.0
**Stage:** Phase 8 — Polish & MVP validation
**Last updated:** 14 December 2026

This document records what the MVP currently does, what it deliberately does not do, and the
Android platform limitations that testers must keep in mind. It is intended for internal testing,
not a public store listing.

## What is implemented

- Local-first routine and activity data (Room) and preferences (DataStore). No account, no cloud,
  no network requirement.
- Onboarding: welcome, wake-window configuration, optional starter routine, notification
  permission explanation/request, and optional Usage Access education.
- Today dashboard: context-sensitive greeting, today's activities, progress (computed by the Rust
  core), next actionable activity, quick add, complete/undo, start, skip, reorder, edit, delete with
  undo.
- Plan: routine templates and dated intentions, first-action selection, activity snapshots so that
  editing a template does not rewrite past daily activities.
- Reminders: notification channels, gentle/noticeable profiles via sound selection, snooze/dismiss
  actions, bounded follow-ups, test notification, scheduled fallback via `AlarmManager`, reboot and
  time/timezone change reconciliation.
- Smart wake detection (best effort): process-scoped dynamic screen receiver plus optional Usage
  Events reconciliation when Usage Access is granted.
- Insights: basic, honest summaries (activities completed, days with completion, recent-window
  completion rate). No AI, no health interpretation.
- Settings: reminder controls, smart wake toggle, notification/Usage Access shortcuts, and local
  data reset.

## Known Android platform limitations

- **Screen events are not guaranteed.** `ACTION_SCREEN_ON` is handled by a dynamic receiver that
  only lives while the app process and registration are alive. After the process is killed or
  cached, screen signals may be missed. The scheduled reminder is the fallback.
- **Usage Access is special and optional.** `UsageStatsManager` requires access granted by the user
  through system settings and returns queryable events, not a real-time callback. Reconciliation
  runs only when the app is able to query again (for example, at process start). Without Usage
  Access, smart detection works only while the process is alive and the scheduled fallback still
  works.
- **Exact alarm timing is not guaranteed.** The manifest requests `SCHEDULE_EXACT_ALARM` only up to
  Android 12L; newer versions use the inexact fallback by design. Delivery can be delayed by Doze,
  battery optimization, or vendor restrictions. Exact-timing is a best effort, not a promise.
- **Do Not Disturb / silent mode are respected.** Primer does not raise device volume or bypass
  user/system notification controls.
- **Force-stop stops background work.** A force-stopped app is not represented as continuing
  detection; background behavior resumes only after the user launches the app again.
- **Reboot/time changes** trigger rescheduling from persisted data where Android permits, but
  delivery still follows the platform constraints above.
- **Notification permission denial** disables the delivery of reminders. Non-notification features
  remain usable, and Settings explains why reminders will not appear.
- **Emulator vs. physical device** behavior can differ, especially around background delivery,
  battery optimization, and vendor customizations. Passing on the emulator does not prove physical
  device behavior.

## Privacy

- Data stays on-device by default. Releases do not upload telemetry.
- Usage Access, when granted, is used only to evaluate interactive screen signals. The app does not
  read content or foreground app package names, and does not persist a screen-interaction timeline.
- Android backup is disabled for the app (`allowBackup=false`) to avoid unintended cloud copies of
  local routine data.

## Testing status

- Rust core: unit tests pass; formatting and Clippy are clean via `scripts/verify-rust.sh`.
- Kotlin/JVM unit tests cover daily status parsing, time input validation, next-action selection,
  reminder channel ids, smart wake policy, and insights summary math.
- Android build and unit tests pass for the debug variant.
- Emulator (API 37) manual checks completed: notification permission granted/denied, blocked
  notification warning, reminder delivery while backgrounded in Doze (`deviceidle force-idle`),
  reboot rescheduling via `BootReceiver`, Usage Access granted/denied states, local data reset, and
  system font scaling up to 200%.
- Accessibility: heading semantics and content descriptions were added for screen reader
  navigation. A full TalkBack walkthrough is still pending.
- Remaining validation (not yet completed): physical-device background/battery behavior, TalkBack
  walkthrough on hardware, and vendor-specific reminder delivery.
- Insights numbers reflect stored data; they are illustrative for internal testing only.

## Out of scope for this MVP

Social features, accounts, cloud sync, AI coaching, app blocking/overlays, reading notifications or
screen content of other apps, accessibility-service monitoring, and location/microphone/camera
monitoring.
