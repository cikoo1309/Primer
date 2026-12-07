pub mod errors;
pub mod models;
pub mod rules;

pub use errors::DomainError;
pub use models::activity::{Activity, ActivityStatus};
pub use models::reminder::{
    LocalTime, NotificationProfile, ReminderContext, ReminderDecision, ReminderPolicy,
};
pub use models::routine::{Routine, RoutineStatus, calculate_progress};
pub use rules::notification_rules::{evaluate_follow_up, evaluate_initial, is_within_wake_window};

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
        let err = Routine::new("  ", activities).unwrap_err();
        assert_eq!(err, DomainError::EmptyRoutineName);
    }

    #[test]
    fn routine_rejects_empty_activities() {
        let err = Routine::new("Pagi", vec![]).unwrap_err();
        assert_eq!(err, DomainError::EmptyActivities);
    }

    #[test]
    fn routine_rejects_duplicate_ids() {
        let activities = vec![
            act("a1", "Bangun", ActivityStatus::Pending, false),
            act("a1", "Minum air", ActivityStatus::Pending, false),
        ];
        let err = Routine::new("Pagi", activities).unwrap_err();
        assert_eq!(err, DomainError::DuplicateActivityId("a1".to_string()));
    }

    #[test]
    fn routine_rejects_multiple_first_actions() {
        let activities = vec![
            act("a1", "Bangun", ActivityStatus::Pending, true),
            act("a2", "Minum air", ActivityStatus::Pending, true),
        ];
        let err = Routine::new("Pagi", activities).unwrap_err();
        assert_eq!(err, DomainError::MultipleFirstActions);
    }

    #[test]
    fn status_not_started_when_all_pending() {
        let routine = Routine::new(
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
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Completed, true),
                act("a2", "Minum air", ActivityStatus::Completed, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::Completed);
    }

    #[test]
    fn canceled_activities_are_ignored_for_progress_and_completion() {
        let routine = Routine::new(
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
            "Pagi",
            vec![
                act("a1", "Bangun", ActivityStatus::Canceled, true),
                act("a2", "Minum air", ActivityStatus::Canceled, false),
            ],
        )
        .unwrap();
        assert_eq!(routine.status(), RoutineStatus::NotStarted);
        assert_eq!(routine.progress_percent(), 0.0);
    }

    #[test]
    fn progress_ignores_skipped_as_completed() {
        let routine = Routine::new(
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
    }

    #[test]
    fn first_action_is_returned_when_present() {
        let routine = Routine::new(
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
            "Pagi",
            vec![act("a1", "Bangun", ActivityStatus::Pending, false)],
        )
        .unwrap();
        assert!(routine.first_action().is_none());
    }

    #[test]
    fn local_time_validation() {
        assert!(LocalTime::new(23, 59).is_ok());
        assert!(matches!(
            LocalTime::new(24, 0),
            Err(DomainError::InvalidTime {
                hour: 24,
                minute: 0
            })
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
    }
}
