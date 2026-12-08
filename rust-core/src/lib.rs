pub mod api;
pub mod errors;
pub mod ffi;
pub mod models;
pub mod rules;

pub use api::{ReminderEvaluationInput, evaluate_reminder};
pub use errors::DomainError;
pub use models::activity::{Activity, ActivityStatus};
pub use models::reminder::{
    LocalDate, LocalTime, NotificationProfile, ReminderContext, ReminderDecision, ReminderPolicy,
    TriggerKind,
};
pub use models::routine::{ProgressSummary, Routine, RoutineStatus, calculate_progress};
pub use rules::notification_rules::{
    evaluate_follow_up, evaluate_initial, evaluate_initial_deduped, evaluate_trigger,
    is_within_wake_window,
};

uniffi::setup_scaffolding!();

/// Kompatibilitas dengan fungsi awal yang sudah ada.
pub fn calculate_daily_progress(completed: u32, total: u32) -> f64 {
    calculate_progress(completed, total)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn act(id: &str, title: &str, status: ActivityStatus, first: bool) -> Activity {
        let mut a = Activity::new(id, title).unwrap().with_status(status);
        if first {
            a = a.mark_first_action();
        }
        a
    }

    fn t(h: u8, m: u8) -> LocalTime {
        LocalTime::new(h, m).unwrap()
    }

    fn default_policy() -> ReminderPolicy {
        ReminderPolicy::new(
            true,
            t(5, 0),
            t(9, 0),
            10,
            2,
            15,
            NotificationProfile::Persistent,
        )
        .unwrap()
    }

    fn base_ctx(now: LocalTime) -> ReminderContext {
        ReminderContext {
            now,
            routine_completed: false,
            initial_sent_today: false,
            follow_ups_sent: 0,
            minutes_since_last_reminder: None,
            snooze_active: false,
        }
    }

    #[test]
    fn calculates_daily_progress_compat() {
        assert_eq!(calculate_daily_progress(3, 5), 60.0);
        assert_eq!(calculate_daily_progress(0, 0), 0.0);
    }

    #[test]
    fn activity_rejects_empty_id_or_title() {
        assert!(matches!(
            Activity::new("", "Bangun"),
            Err(DomainError::EmptyActivityId)
        ));
        assert!(matches!(
            Activity::new("a1", "   "),
            Err(DomainError::EmptyActivityTitle)
        ));
    }

    #[test]
    fn routine_rejects_empty_name() {
        let activities = vec![act("a1", "Bangun", ActivityStatus::Pending, false)];
        let err = Routine::new("r1", "  ", activities).unwrap_err();
        assert_eq!(err, DomainError::EmptyRoutineName);
    }

    #[test]
    fn routine_rejects_empty_id() {
        let activities = vec![act("a1", "Bangun", ActivityStatus::Pending, false)];
        let err = Routine::new("  ", "Pagi", activities).unwrap_err();
        assert_eq!(err, DomainError::EmptyRoutineId);
    }

    #[test]
    fn empty_routine_is_allowed_and_not_started() {
        let routine = Routine::new("r1", "Pagi", vec![]).unwrap();
        assert_eq!(routine.status(), RoutineStatus::NotStarted);
        assert_eq!(routine.progress_percent(), 0.0);
        let s = routine.progress_summary();
        assert_eq!(s.total_active, 0);
        assert_eq!(s.completed_active, 0);
        assert!(routine.first_action().is_none());
        assert!(routine.next_pending_action().is_none());
    }

    #[test]
    fn routine_rejects_duplicate_ids() {
        let activities = vec![
            act("a1", "Bangun", ActivityStatus::Pending, false),
            act("a1", "Minum air", ActivityStatus::Pending, false),
        ];
        let err = Routine::new("r1", "Pagi", activities).unwrap_err();
        assert_eq!(err, DomainError::DuplicateActivityId("a1".to_string()));
    }

    #[test]
    fn routine_rejects_multiple_first_actions() {
        let activities = vec![
            act("a1", "Bangun", ActivityStatus::Pending, true),
            act("a2", "Minum air", ActivityStatus::Pending, true),
        ];
        let err = Routine::new("r1", "Pagi", activities).unwrap_err();
        assert_eq!(err, DomainError::MultipleFirstActions);
    }

    #[test]
    fn status_not_started_when_all_pending() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Pending, true),
                act("a2", "Minum air", ActivityStatus::Pending, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::NotStarted);
    }

    #[test]
    fn status_in_progress_when_mixed() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Completed, true),
                act("a2", "Minum air", ActivityStatus::Pending, false),
                act("a3", "Mandi", ActivityStatus::Skipped, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::InProgress);
    }

    #[test]
    fn status_completed_when_all_active_completed() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Completed, true),
                act("a2", "Minum air", ActivityStatus::Completed, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::Completed);
        assert_eq!(routine.progress_percent(), 100.0);
    }

    #[test]
    fn canceled_activities_are_ignored_for_progress_and_completion() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Completed, true),
                act("a2", "Minum air", ActivityStatus::Canceled, false),
                act("a3", "Mandi", ActivityStatus::Pending, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::InProgress);
        assert_eq!(routine.progress_percent(), 50.0);
    }

    #[test]
    fn all_canceled_treated_as_not_started_with_zero_progress() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Canceled, true),
                act("a2", "Minum air", ActivityStatus::Canceled, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::NotStarted);
        assert_eq!(routine.progress_percent(), 0.0);
        let s = routine.progress_summary();
        assert_eq!(s.total_active, 0);
        assert_eq!(s.completed_active, 0);
    }

    #[test]
    fn all_skipped_is_in_progress_with_zero_percent() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Skipped, true),
                act("a2", "Minum air", ActivityStatus::Skipped, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::InProgress);
        assert_eq!(routine.progress_percent(), 0.0);
    }

    #[test]
    fn progress_ignores_skipped_as_completed() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Completed, true),
                act("a2", "Minum air", ActivityStatus::Skipped, false),
                act("a3", "Mandi", ActivityStatus::Pending, false),
            ],
        )
        .unwrap();
        let p = routine.progress_percent();
        assert!((p - 33.333_333_333_333_336).abs() < 1e-9);
        let s = routine.progress_summary();
        assert_eq!(s.total_active, 3);
        assert_eq!(s.completed_active, 1);
    }

    #[test]
    fn first_action_is_returned_when_present() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Pending, false),
                act("a2", "Minum air", ActivityStatus::Pending, true),
            ],
        )
        .unwrap();
        assert_eq!(routine.first_action().unwrap().id(), "a2");
    }

    #[test]
    fn no_first_action_is_allowed() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![act("a1", "Bangun", ActivityStatus::Pending, false)],
        )
        .unwrap();
        assert!(routine.first_action().is_none());
    }

    #[test]
    fn next_pending_action_skips_done_and_canceled() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Completed, true),
                act("a2", "Minum", ActivityStatus::Skipped, false),
                act("a3", "Mandi", ActivityStatus::Canceled, false),
                act("a4", "Sarapan", ActivityStatus::Pending, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.next_pending_action().unwrap().id(), "a4");
    }

    #[test]
    fn routine_can_update_activity_status_immutably() {
        let routine = Routine::new(
            "r1",
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Pending, true),
                act("a2", "Minum", ActivityStatus::Pending, false),
            ],
        )
        .unwrap();
        let updated = routine
            .clone()
            .with_activity_status("a1", ActivityStatus::Completed)
            .unwrap();
        assert_eq!(updated.activities()[0].status(), ActivityStatus::Completed);
        assert_eq!(routine.activities()[0].status(), ActivityStatus::Pending); // original unchanged
        let err = routine
            .clone()
            .with_activity_status("missing", ActivityStatus::Completed)
            .unwrap_err();
        assert_eq!(err, DomainError::ActivityNotFound("missing".to_string()));
    }

    #[test]
    fn local_time_validation() {
        assert!(LocalTime::new(23, 59).is_ok());
        assert!(LocalTime::new(0, 0).is_ok());
        assert!(matches!(
            LocalTime::new(24, 0),
            Err(DomainError::InvalidTime {
                hour: 24,
                minute: 0
            })
        ));
        assert_eq!(
            LocalTime::from_minutes_since_midnight(0)
                .unwrap()
                .minutes_since_midnight(),
            0
        );
        assert_eq!(
            LocalTime::from_minutes_since_midnight(1439)
                .unwrap()
                .minutes_since_midnight(),
            1439
        );
        assert!(matches!(
            LocalTime::from_minutes_since_midnight(1440),
            Err(DomainError::InvalidMinutes(1440))
        ));
    }

    #[test]
    fn local_date_validation() {
        assert!(LocalDate::new(2026, 12, 8).is_ok());
        assert!(LocalDate::new(2024, 2, 29).is_ok()); // leap year
        assert!(matches!(
            LocalDate::new(2025, 2, 29),
            Err(DomainError::InvalidDate { .. })
        ));
        assert!(matches!(
            LocalDate::new(2026, 13, 1),
            Err(DomainError::InvalidDate { .. })
        ));
    }

    #[test]
    fn date_change_allows_initial_again_when_context_resets() {
        // Idempotency is per local date; caller resets context on new date.
        let policy = default_policy();
        let mut yesterday_ctx = base_ctx(t(7, 0));
        yesterday_ctx.initial_sent_today = true;
        assert_eq!(
            evaluate_initial(&policy, &yesterday_ctx),
            ReminderDecision::DenyAlreadySentInitial
        );

        let today_ctx = base_ctx(t(7, 0)); // initial_sent_today false = new date
        assert_eq!(
            evaluate_initial(&policy, &today_ctx),
            ReminderDecision::AllowInitial
        );
    }

    #[test]
    fn api_evaluate_reminder_allows_and_validates() {
        let input = ReminderEvaluationInput {
            enabled: true,
            wake_window_start_hour: 5,
            wake_window_start_minute: 0,
            wake_window_end_hour: 9,
            wake_window_end_minute: 0,
            snooze_minutes: 10,
            max_follow_ups: 2,
            follow_up_interval_minutes: 15,
            profile: NotificationProfile::Persistent,
            now_hour: 6,
            now_minute: 30,
            routine_completed: false,
            initial_sent_today: false,
            follow_ups_sent: 0,
            minutes_since_last_reminder: None,
            snooze_active: false,
            kind: TriggerKind::Initial,
            trigger_already_emitted: false,
        };
        assert_eq!(
            evaluate_reminder(input).unwrap(),
            ReminderDecision::AllowInitial
        );

        let bad = ReminderEvaluationInput {
            now_hour: 99,
            now_minute: 0,
            ..ReminderEvaluationInput {
                enabled: true,
                wake_window_start_hour: 5,
                wake_window_start_minute: 0,
                wake_window_end_hour: 9,
                wake_window_end_minute: 0,
                snooze_minutes: 10,
                max_follow_ups: 2,
                follow_up_interval_minutes: 15,
                profile: NotificationProfile::Persistent,
                now_hour: 6,
                now_minute: 0,
                routine_completed: false,
                initial_sent_today: false,
                follow_ups_sent: 0,
                minutes_since_last_reminder: None,
                snooze_active: false,
                kind: TriggerKind::Initial,
                trigger_already_emitted: false,
            }
        };
        assert!(matches!(
            evaluate_reminder(bad),
            Err(DomainError::InvalidTime { .. })
        ));
    }

    #[test]
    fn wake_window_normal_bounds_inclusive() {
        let (start, end) = (t(5, 0), t(9, 0));
        assert!(is_within_wake_window(t(5, 0), start, end));
        assert!(is_within_wake_window(t(7, 30), start, end));
        assert!(is_within_wake_window(t(9, 0), start, end));
        assert!(!is_within_wake_window(t(4, 59), start, end));
        assert!(!is_within_wake_window(t(9, 1), start, end));
    }

    #[test]
    fn wake_window_crossing_midnight() {
        let (start, end) = (t(22, 0), t(2, 0));
        assert!(is_within_wake_window(t(22, 0), start, end));
        assert!(is_within_wake_window(t(23, 59), start, end));
        assert!(is_within_wake_window(t(0, 30), start, end));
        assert!(is_within_wake_window(t(2, 0), start, end));
        assert!(!is_within_wake_window(t(21, 59), start, end));
        assert!(!is_within_wake_window(t(2, 1), start, end));

        let policy = ReminderPolicy::new(
            true,
            t(22, 0),
            t(2, 0),
            10,
            1,
            15,
            NotificationProfile::Persistent,
        )
        .unwrap();
        assert_eq!(
            evaluate_initial(&policy, &base_ctx(t(23, 30))),
            ReminderDecision::AllowInitial
        );
        assert_eq!(
            evaluate_initial(&policy, &base_ctx(t(1, 0))),
            ReminderDecision::AllowInitial
        );
        assert_eq!(
            evaluate_initial(&policy, &base_ctx(t(3, 0))),
            ReminderDecision::DenyOutsideWakeWindow
        );
    }

    #[test]
    fn follow_up_respects_midnight_window() {
        let policy = ReminderPolicy::new(
            true,
            t(22, 0),
            t(2, 0),
            10,
            2,
            15,
            NotificationProfile::Persistent,
        )
        .unwrap();
        let mut ctx = base_ctx(t(1, 30));
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = Some(20);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::AllowFollowUp
        );
        ctx.now = t(3, 0);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyOutsideWakeWindow
        );
    }

    #[test]
    fn initial_allowed_inside_window() {
        let policy = default_policy();
        let ctx = base_ctx(t(6, 0));
        assert_eq!(
            evaluate_initial(&policy, &ctx),
            ReminderDecision::AllowInitial
        );
    }

    #[test]
    fn initial_denied_outside_window() {
        let policy = default_policy();
        let ctx = base_ctx(t(10, 0));
        assert_eq!(
            evaluate_initial(&policy, &ctx),
            ReminderDecision::DenyOutsideWakeWindow
        );
    }

    #[test]
    fn initial_denied_when_already_sent_or_completed_or_disabled() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(6, 0));
        ctx.initial_sent_today = true;
        assert_eq!(
            evaluate_initial(&policy, &ctx),
            ReminderDecision::DenyAlreadySentInitial
        );
        let mut ctx2 = base_ctx(t(6, 0));
        ctx2.routine_completed = true;
        assert_eq!(
            evaluate_initial(&policy, &ctx2),
            ReminderDecision::DenyRoutineCompleted
        );
        let disabled = ReminderPolicy::new(
            false,
            t(5, 0),
            t(9, 0),
            10,
            0,
            0,
            NotificationProfile::Gentle,
        )
        .unwrap();
        assert_eq!(
            evaluate_initial(&disabled, &base_ctx(t(6, 0))),
            ReminderDecision::DenyDisabled
        );
    }

    #[test]
    fn initial_deduped_denies_repeated_trigger() {
        let policy = default_policy();
        let ctx = base_ctx(t(6, 0));
        assert_eq!(
            evaluate_initial_deduped(false, &policy, &ctx),
            ReminderDecision::AllowInitial
        );
        assert_eq!(
            evaluate_initial_deduped(true, &policy, &ctx),
            ReminderDecision::DenyDuplicateTrigger
        );
    }

    #[test]
    fn evaluate_trigger_dispatches_by_kind() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(6, 30));
        assert_eq!(
            evaluate_trigger(TriggerKind::Initial, false, &policy, &ctx),
            ReminderDecision::AllowInitial
        );
        assert_eq!(
            evaluate_trigger(TriggerKind::Initial, true, &policy, &ctx),
            ReminderDecision::DenyDuplicateTrigger
        );
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = Some(20);
        assert_eq!(
            evaluate_trigger(TriggerKind::FollowUp, false, &policy, &ctx),
            ReminderDecision::AllowFollowUp
        );
        assert_eq!(
            evaluate_trigger(TriggerKind::FollowUp, true, &policy, &ctx),
            ReminderDecision::DenyDuplicateTrigger
        );
    }

    #[test]
    fn initial_denied_when_snoozed() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(6, 0));
        ctx.snooze_active = true;
        assert_eq!(
            evaluate_initial(&policy, &ctx),
            ReminderDecision::DenySnoozed
        );
    }

    #[test]
    fn follow_up_respects_limit_interval_and_snooze() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(6, 30));
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = Some(15);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::AllowFollowUp
        );
        ctx.minutes_since_last_reminder = Some(5);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyFollowUpTooSoon
        );
        ctx.minutes_since_last_reminder = Some(20);
        ctx.snooze_active = true;
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenySnoozed
        );
        ctx.snooze_active = false;
        ctx.follow_ups_sent = 2;
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyFollowUpLimitReached
        );
    }

    #[test]
    fn follow_up_allows_exact_interval_boundary() {
        let policy = default_policy(); // interval 15
        let mut ctx = base_ctx(t(6, 30));
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = Some(15);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::AllowFollowUp
        );
    }

    #[test]
    fn follow_up_denied_when_no_initial_sent() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(6, 30));
        ctx.initial_sent_today = false;
        ctx.minutes_since_last_reminder = Some(30);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyNoInitialSent
        );
    }

    #[test]
    fn follow_up_denied_when_last_reminder_time_missing() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(6, 30));
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = None;
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyMissingLastReminderTime
        );
    }

    #[test]
    fn decision_allowed_helper() {
        assert!(ReminderDecision::AllowInitial.is_allowed());
        assert!(ReminderDecision::AllowFollowUp.is_allowed());
        assert!(!ReminderDecision::DenySnoozed.is_allowed());
    }

    #[test]
    fn activity_status_transition_rules() {
        let a = Activity::new("a1", "Bangun").unwrap();
        let a = a.transition_to(ActivityStatus::InProgress).unwrap();
        assert_eq!(a.status(), ActivityStatus::InProgress);
        let a = a.transition_to(ActivityStatus::Completed).unwrap();
        assert_eq!(a.status(), ActivityStatus::Completed);
        let a = a.transition_to(ActivityStatus::Pending).unwrap(); // undo
        assert_eq!(a.status(), ActivityStatus::Pending);
        let bad = Activity::new("a2", "X")
            .unwrap()
            .with_status(ActivityStatus::Completed);
        assert!(matches!(
            bad.transition_to(ActivityStatus::Skipped),
            Err(DomainError::InvalidStatusTransition { .. })
        ));
    }

    #[test]
    fn follow_up_denied_outside_window_completed_or_disabled() {
        let policy = default_policy();
        let mut ctx = base_ctx(t(10, 0));
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = Some(30);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyOutsideWakeWindow
        );

        let mut ctx2 = base_ctx(t(6, 30));
        ctx2.initial_sent_today = true;
        ctx2.routine_completed = true;
        ctx2.minutes_since_last_reminder = Some(30);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx2),
            ReminderDecision::DenyRoutineCompleted
        );

        let disabled = ReminderPolicy::new(
            false,
            t(5, 0),
            t(9, 0),
            10,
            2,
            15,
            NotificationProfile::Persistent,
        )
        .unwrap();
        assert_eq!(
            evaluate_follow_up(&disabled, &ctx2),
            ReminderDecision::DenyDisabled
        );
    }

    #[test]
    fn follow_up_denied_for_non_persistent_profile() {
        let policy = ReminderPolicy::new(
            true,
            t(5, 0),
            t(9, 0),
            10,
            0,
            0,
            NotificationProfile::Gentle,
        )
        .unwrap();
        let mut ctx = base_ctx(t(6, 0));
        ctx.initial_sent_today = true;
        ctx.minutes_since_last_reminder = Some(30);
        assert_eq!(
            evaluate_follow_up(&policy, &ctx),
            ReminderDecision::DenyNotPersistentProfile
        );
    }

    #[test]
    fn policy_validation_rejects_bad_persistent_config() {
        let err = ReminderPolicy::new(
            true,
            t(5, 0),
            t(9, 0),
            10,
            0,
            15,
            NotificationProfile::Persistent,
        )
        .unwrap_err();
        assert!(matches!(err, DomainError::InvalidPolicy(_)));

        let bad_snooze =
            ReminderPolicy::new(true, t(5, 0), t(9, 0), 0, 0, 0, NotificationProfile::Gentle)
                .unwrap_err();
        assert!(matches!(bad_snooze, DomainError::InvalidPolicy(_)));
        let bad_interval = ReminderPolicy::new(
            true,
            t(5, 0),
            t(9, 0),
            10,
            1,
            0,
            NotificationProfile::Gentle,
        )
        .unwrap_err();
        assert!(matches!(bad_interval, DomainError::InvalidPolicy(_)));
        assert!(
            ReminderPolicy::new(
                true,
                t(5, 0),
                t(9, 0),
                10,
                0,
                0,
                NotificationProfile::Noticeable
            )
            .is_ok()
        );
    }
}
