use crate::models::reminder::{
    LocalTime, NotificationProfile, ReminderContext, ReminderDecision, ReminderPolicy, TriggerKind,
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
    if ctx.snooze_active {
        return ReminderDecision::DenySnoozed;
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

/// Evaluasi initial dengan sinyal deduplikasi dari caller (mis. idempotency key sudah pernah diproses).
/// Ini menjaga aturan "jangan spam" tetap murni/deterministik di Rust.
pub fn evaluate_initial_deduped(
    trigger_already_emitted: bool,
    policy: &ReminderPolicy,
    ctx: &ReminderContext,
) -> ReminderDecision {
    if trigger_already_emitted {
        return ReminderDecision::DenyDuplicateTrigger;
    }
    if ctx.initial_sent_today {
        return ReminderDecision::DenyAlreadySentInitial;
    }
    evaluate_initial(policy, ctx)
}

/// Titik masuk evaluasi terpadu: memilih rule berdasarkan jenis trigger.
/// `trigger_already_emitted` dipakai untuk deduplikasi (mis. idempotency key sudah ada).
pub fn evaluate_trigger(
    kind: TriggerKind,
    trigger_already_emitted: bool,
    policy: &ReminderPolicy,
    ctx: &ReminderContext,
) -> ReminderDecision {
    if trigger_already_emitted {
        return ReminderDecision::DenyDuplicateTrigger;
    }
    match kind {
        TriggerKind::Initial => evaluate_initial_deduped(false, policy, ctx),
        TriggerKind::FollowUp => evaluate_follow_up(policy, ctx),
    }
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
    if !ctx.initial_sent_today {
        return ReminderDecision::DenyNoInitialSent;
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
    match ctx.minutes_since_last_reminder {
        Some(minutes) if minutes < policy.follow_up_interval_minutes() => {
            ReminderDecision::DenyFollowUpTooSoon
        }
        Some(_) => ReminderDecision::AllowFollowUp,
        None => ReminderDecision::DenyMissingLastReminderTime,
    }
}
