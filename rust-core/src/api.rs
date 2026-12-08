use crate::errors::DomainError;
use crate::models::reminder::{
    LocalTime, NotificationProfile, ReminderContext, ReminderDecision, ReminderPolicy, TriggerKind,
};
use crate::rules::notification_rules::evaluate_trigger;

/// Input minimal untuk evaluasi reminder dari sisi FFI/caller.
/// Semua field dibuat eksplisit agar deterministik dan mudah dipetakan dari Kotlin.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ReminderEvaluationInput {
    pub enabled: bool,
    pub wake_window_start_hour: u8,
    pub wake_window_start_minute: u8,
    pub wake_window_end_hour: u8,
    pub wake_window_end_minute: u8,
    pub snooze_minutes: u16,
    pub max_follow_ups: u8,
    pub follow_up_interval_minutes: u16,
    pub profile: NotificationProfile,
    pub now_hour: u8,
    pub now_minute: u8,
    pub routine_completed: bool,
    pub initial_sent_today: bool,
    pub follow_ups_sent: u8,
    pub minutes_since_last_reminder: Option<u16>,
    pub snooze_active: bool,
    pub kind: TriggerKind,
    pub trigger_already_emitted: bool,
}

/// Evaluasi reminder dengan input primitif/enum sederhana.
/// Ini kandidat permukaan API FFI (Phase 3) karena tidak memakai tipe Android.
pub fn evaluate_reminder(input: ReminderEvaluationInput) -> Result<ReminderDecision, DomainError> {
    let policy = ReminderPolicy::new(
        input.enabled,
        LocalTime::new(input.wake_window_start_hour, input.wake_window_start_minute)?,
        LocalTime::new(input.wake_window_end_hour, input.wake_window_end_minute)?,
        input.snooze_minutes,
        input.max_follow_ups,
        input.follow_up_interval_minutes,
        input.profile,
    )?;
    let ctx = ReminderContext {
        now: LocalTime::new(input.now_hour, input.now_minute)?,
        routine_completed: input.routine_completed,
        initial_sent_today: input.initial_sent_today,
        follow_ups_sent: input.follow_ups_sent,
        minutes_since_last_reminder: input.minutes_since_last_reminder,
        snooze_active: input.snooze_active,
    };
    Ok(evaluate_trigger(
        input.kind,
        input.trigger_already_emitted,
        &policy,
        &ctx,
    ))
}
