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

/// Error FFI yang memetakan DomainError ke bentuk yang aman untuk binding.
/// DomainError tetap dipertahankan sebagai sumber kebenaran domain.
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

impl From<DomainError> for FfiDomainError {
    fn from(value: DomainError) -> Self {
        Self::Message(value.to_string())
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
