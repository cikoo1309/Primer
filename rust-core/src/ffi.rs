use crate::errors::DomainError;
use crate::models::reminder::{
    LocalTime, NotificationProfile, ReminderContext, ReminderPolicy, TriggerKind,
};
use crate::rules::notification_rules::evaluate_trigger;

/// Profil notifikasi (FFI-safe mirror).
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiNotificationProfile {
    Gentle,
    Noticeable,
    Persistent,
}

impl From<FfiNotificationProfile> for NotificationProfile {
    fn from(value: FfiNotificationProfile) -> Self {
        match value {
            FfiNotificationProfile::Gentle => Self::Gentle,
            FfiNotificationProfile::Noticeable => Self::Noticeable,
            FfiNotificationProfile::Persistent => Self::Persistent,
        }
    }
}

/// Jenis trigger (FFI-safe mirror).
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiTriggerKind {
    Initial,
    FollowUp,
}

impl From<FfiTriggerKind> for TriggerKind {
    fn from(value: FfiTriggerKind) -> Self {
        match value {
            FfiTriggerKind::Initial => Self::Initial,
            FfiTriggerKind::FollowUp => Self::FollowUp,
        }
    }
}

/// Keputusan reminder (FFI-safe mirror).
#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum FfiReminderDecision {
    AllowInitial,
    AllowFollowUp,
    DenyDisabled,
    DenyOutsideWakeWindow,
    DenyRoutineCompleted,
    DenyAlreadySentInitial,
    DenyDuplicateTrigger,
    DenyNoInitialSent,
    DenyFollowUpLimitReached,
    DenyFollowUpTooSoon,
    DenyMissingLastReminderTime,
    DenySnoozed,
    DenyNotPersistentProfile,
}

impl From<crate::models::reminder::ReminderDecision> for FfiReminderDecision {
    fn from(value: crate::models::reminder::ReminderDecision) -> Self {
        use crate::models::reminder::ReminderDecision as D;
        match value {
            D::AllowInitial => Self::AllowInitial,
            D::AllowFollowUp => Self::AllowFollowUp,
            D::DenyDisabled => Self::DenyDisabled,
            D::DenyOutsideWakeWindow => Self::DenyOutsideWakeWindow,
            D::DenyRoutineCompleted => Self::DenyRoutineCompleted,
            D::DenyAlreadySentInitial => Self::DenyAlreadySentInitial,
            D::DenyDuplicateTrigger => Self::DenyDuplicateTrigger,
            D::DenyNoInitialSent => Self::DenyNoInitialSent,
            D::DenyFollowUpLimitReached => Self::DenyFollowUpLimitReached,
            D::DenyFollowUpTooSoon => Self::DenyFollowUpTooSoon,
            D::DenyMissingLastReminderTime => Self::DenyMissingLastReminderTime,
            D::DenySnoozed => Self::DenySnoozed,
            D::DenyNotPersistentProfile => Self::DenyNotPersistentProfile,
        }
    }
}

/// Input evaluasi reminder dari Kotlin (FFI-safe).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct FfiReminderEvaluationInput {
    pub enabled: bool,
    pub wake_window_start_hour: u8,
    pub wake_window_start_minute: u8,
    pub wake_window_end_hour: u8,
    pub wake_window_end_minute: u8,
    pub snooze_minutes: u16,
    pub max_follow_ups: u8,
    pub follow_up_interval_minutes: u16,
    pub profile: FfiNotificationProfile,
    pub now_hour: u8,
    pub now_minute: u8,
    pub routine_completed: bool,
    pub initial_sent_today: bool,
    pub follow_ups_sent: u8,
    pub minutes_since_last_reminder: Option<u16>,
    pub snooze_active: bool,
    pub kind: FfiTriggerKind,
    pub trigger_already_emitted: bool,
}

/// Error FFI yang memetakan DomainError ke bentuk aman untuk binding.
/// DomainError tetap sumber kebenaran domain; mapping ini menjaga kontrak FFI stabil.
/// Format pesan: `code: message` (code stabil, machine-readable; message untuk diagnostik).
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Error)]
#[uniffi(flat_error)]
pub enum FfiDomainError {
    Message(String),
}

impl std::fmt::Display for FfiDomainError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::Message(msg) => write!(f, "{msg}"),
        }
    }
}

impl std::error::Error for FfiDomainError {}

fn domain_error_code(err: &DomainError) -> &'static str {
    match err {
        DomainError::EmptyRoutineName => "empty_routine_name",
        DomainError::EmptyActivityId => "empty_activity_id",
        DomainError::EmptyActivityTitle => "empty_activity_title",
        DomainError::EmptyRoutineId => "empty_routine_id",
        DomainError::MultipleFirstActions => "multiple_first_actions",
        DomainError::DuplicateActivityId(_) => "duplicate_activity_id",
        DomainError::ActivityNotFound(_) => "activity_not_found",
        DomainError::InvalidTime { .. } => "invalid_time",
        DomainError::InvalidMinutes(_) => "invalid_minutes",
        DomainError::InvalidDate { .. } => "invalid_date",
        DomainError::InvalidStatusTransition { .. } => "invalid_status_transition",
        DomainError::InvalidPolicy(_) => "invalid_policy",
    }
}

impl From<DomainError> for FfiDomainError {
    fn from(value: DomainError) -> Self {
        let code = domain_error_code(&value);
        Self::Message(format!("{code}: {value}"))
    }
}

fn evaluate_domain(input: FfiReminderEvaluationInput) -> Result<FfiReminderDecision, DomainError> {
    let policy = ReminderPolicy::new(
        input.enabled,
        LocalTime::new(input.wake_window_start_hour, input.wake_window_start_minute)?,
        LocalTime::new(input.wake_window_end_hour, input.wake_window_end_minute)?,
        input.snooze_minutes,
        input.max_follow_ups,
        input.follow_up_interval_minutes,
        input.profile.into(),
    )?;
    let ctx = ReminderContext {
        now: LocalTime::new(input.now_hour, input.now_minute)?,
        routine_completed: input.routine_completed,
        initial_sent_today: input.initial_sent_today,
        follow_ups_sent: input.follow_ups_sent,
        minutes_since_last_reminder: input.minutes_since_last_reminder,
        snooze_active: input.snooze_active,
    };
    let decision = evaluate_trigger(
        input.kind.into(),
        input.trigger_already_emitted,
        &policy,
        &ctx,
    );
    Ok(decision.into())
}

/// Satu-satunya entrypoint FFI Phase 3: evaluasi reminder secara deterministik.
#[uniffi::export]
pub fn evaluate_reminder(
    input: FfiReminderEvaluationInput,
) -> Result<FfiReminderDecision, FfiDomainError> {
    evaluate_domain(input).map_err(Into::into)
}

/// Menghitung progres harian (0.0 - 100.0) secara deterministik.
#[uniffi::export]
pub fn calculate_daily_progress(completed: u32, total: u32) -> f64 {
    crate::calculate_daily_progress(completed, total)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn base_input() -> FfiReminderEvaluationInput {
        FfiReminderEvaluationInput {
            enabled: true,
            wake_window_start_hour: 5,
            wake_window_start_minute: 0,
            wake_window_end_hour: 9,
            wake_window_end_minute: 0,
            snooze_minutes: 10,
            max_follow_ups: 2,
            follow_up_interval_minutes: 15,
            profile: FfiNotificationProfile::Persistent,
            now_hour: 6,
            now_minute: 30,
            routine_completed: false,
            initial_sent_today: false,
            follow_ups_sent: 0,
            minutes_since_last_reminder: None,
            snooze_active: false,
            kind: FfiTriggerKind::Initial,
            trigger_already_emitted: false,
        }
    }

    #[test]
    fn ffi_maps_domain_error_with_stable_code_prefix() {
        let mut bad = base_input();
        bad.now_hour = 99;
        let err = evaluate_reminder(bad).unwrap_err();
        let msg = err.to_string();
        assert!(msg.starts_with("invalid_time:"));
    }

    #[test]
    fn ffi_happy_path_returns_decision() {
        let ok = evaluate_reminder(base_input()).unwrap();
        assert_eq!(ok, FfiReminderDecision::AllowInitial);
    }

    /// Kontrak FFI: setiap `DomainError` dipetakan ke kode stabil yang
    /// machine-readable, dan pesan selalu berformat `code: message`.
    /// Kode ini adalah bagian dari API publik FFI; ubah hanya dengan sengaja.
    #[test]
    fn every_domain_error_maps_to_stable_code() {
        let cases: Vec<(DomainError, &str)> = vec![
            (DomainError::EmptyRoutineName, "empty_routine_name"),
            (DomainError::EmptyActivityId, "empty_activity_id"),
            (DomainError::EmptyActivityTitle, "empty_activity_title"),
            (DomainError::EmptyRoutineId, "empty_routine_id"),
            (DomainError::MultipleFirstActions, "multiple_first_actions"),
            (
                DomainError::DuplicateActivityId("a1".into()),
                "duplicate_activity_id",
            ),
            (
                DomainError::ActivityNotFound("a1".into()),
                "activity_not_found",
            ),
            (
                DomainError::InvalidTime {
                    hour: 24,
                    minute: 0,
                },
                "invalid_time",
            ),
            (DomainError::InvalidMinutes(1440), "invalid_minutes"),
            (
                DomainError::InvalidDate {
                    year: 2026,
                    month: 13,
                    day: 1,
                },
                "invalid_date",
            ),
            (
                DomainError::InvalidStatusTransition {
                    from: "completed".into(),
                    to: "skipped".into(),
                },
                "invalid_status_transition",
            ),
            (DomainError::InvalidPolicy("bad".into()), "invalid_policy"),
        ];

        for (err, expected_code) in cases {
            assert_eq!(
                domain_error_code(&err),
                expected_code,
                "unexpected stable code for {err:?}"
            );
            let ffi: FfiDomainError = err.clone().into();
            assert_eq!(ffi.to_string(), format!("{expected_code}: {err}"));
        }
    }
}
