use crate::models::reminder::{
    LocalTime, NotificationProfile, ReminderContext, ReminderDecision, ReminderPolicy,
};

/// Cek apakah `time` berada di dalam wake window.
/// Mendukung window yang melewati tengah malam (mis. 22:00 - 02:00).
pub fn is_within_wake_window(time: LocalTime, start: LocalTime, end: LocalTime) -> bool {
    if start <= end {
        time >= start && time <= end
    } else {
        time >= start || time <= end
    }
}

/// Evaluasi apakah reminder awal boleh dikirim.
pub fn evaluate_initial(policy: &ReminderPolicy, ctx: &ReminderContext) -> ReminderDecision {
    if !policy.enabled() {
        return ReminderDecision::DenyDisabled;
    }
    if ctx.routine_completed {
        return ReminderDecision::DenyRoutineCompleted;
    }
    if ctx.initial_sent_today {
        return ReminderDecision::DenyAlreadySentInitial;
    }
    if !is_within_wake_window(
        ctx.now,
        policy.wake_window_start(),
        policy.wake_window_end(),
    ) {
        return ReminderDecision::DenyOutsideWakeWindow;
    }
    ReminderDecision::AllowInitial
}

/// Evaluasi apakah follow-up boleh dikirim.
/// Follow-up hanya untuk profil Persistent, terbatas, dan hormati snooze/interval.
pub fn evaluate_follow_up(policy: &ReminderPolicy, ctx: &ReminderContext) -> ReminderDecision {
    if !policy.enabled() {
        return ReminderDecision::DenyDisabled;
    }
    if ctx.routine_completed {
        return ReminderDecision::DenyRoutineCompleted;
    }
    if !matches!(policy.profile(), NotificationProfile::Persistent) {
        return ReminderDecision::DenyNotPersistentProfile;
    }
    if ctx.snooze_active {
        return ReminderDecision::DenySnoozed;
    }
    if ctx.follow_ups_sent >= policy.max_follow_ups() {
        return ReminderDecision::DenyFollowUpLimitReached;
    }
    if !is_within_wake_window(
        ctx.now,
        policy.wake_window_start(),
        policy.wake_window_end(),
    ) {
        return ReminderDecision::DenyOutsideWakeWindow;
    }
    if let Some(minutes) = ctx.minutes_since_last_reminder
        && minutes < policy.follow_up_interval_minutes()
    {
        return ReminderDecision::DenyFollowUpTooSoon;
    }
    ReminderDecision::AllowFollowUp
}
