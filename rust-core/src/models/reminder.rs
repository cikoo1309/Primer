use crate::errors::DomainError;
pub use crate::models::time::LocalDate;

/// Waktu lokal (jam:menit) tanpa tanggal/timezone. Dipakai agar evaluasi murni & deterministik.
#[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord)]
pub struct LocalTime {
    minutes_since_midnight: u16,
}

impl LocalTime {
    pub fn new(hour: u8, minute: u8) -> Result<Self, DomainError> {
        if hour > 23 || minute > 59 {
            return Err(DomainError::InvalidTime { hour, minute });
        }
        Ok(Self {
            minutes_since_midnight: u16::from(hour) * 60 + u16::from(minute),
        })
    }

    pub fn from_minutes_since_midnight(minutes: u16) -> Result<Self, DomainError> {
        if minutes > 1439 {
            return Err(DomainError::InvalidMinutes(minutes));
        }
        Ok(Self {
            minutes_since_midnight: minutes,
        })
    }

    pub fn minutes_since_midnight(self) -> u16 {
        self.minutes_since_midnight
    }
}

/// Profil notifikasi yang dipilih user (perilaku aktual tetap dikontrol Android/OS).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum NotificationProfile {
    Gentle,
    Noticeable,
    Persistent,
}

/// Jenis trigger reminder yang dievaluasi.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum TriggerKind {
    Initial,
    FollowUp,
}

/// Kebijakan reminder yang dikonfigurasi user.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ReminderPolicy {
    enabled: bool,
    wake_window_start: LocalTime,
    wake_window_end: LocalTime,
    snooze_minutes: u16,
    max_follow_ups: u8,
    follow_up_interval_minutes: u16,
    profile: NotificationProfile,
}

impl ReminderPolicy {
    pub fn new(
        enabled: bool,
        wake_window_start: LocalTime,
        wake_window_end: LocalTime,
        snooze_minutes: u16,
        max_follow_ups: u8,
        follow_up_interval_minutes: u16,
        profile: NotificationProfile,
    ) -> Result<Self, DomainError> {
        if snooze_minutes == 0 {
            return Err(DomainError::InvalidPolicy(
                "snooze_minutes must be greater than 0".to_string(),
            ));
        }
        if matches!(profile, NotificationProfile::Persistent) {
            if max_follow_ups == 0 {
                return Err(DomainError::InvalidPolicy(
                    "persistent profile requires max_follow_ups > 0".to_string(),
                ));
            }
            if follow_up_interval_minutes == 0 {
                return Err(DomainError::InvalidPolicy(
                    "persistent profile requires follow_up_interval_minutes > 0".to_string(),
                ));
            }
        } else if max_follow_ups > 0 && follow_up_interval_minutes == 0 {
            return Err(DomainError::InvalidPolicy(
                "follow_up_interval_minutes must be greater than 0 when follow-ups are enabled"
                    .to_string(),
            ));
        }

        Ok(Self {
            enabled,
            wake_window_start,
            wake_window_end,
            snooze_minutes,
            max_follow_ups,
            follow_up_interval_minutes,
            profile,
        })
    }

    pub fn enabled(&self) -> bool {
        self.enabled
    }
    pub fn wake_window_start(&self) -> LocalTime {
        self.wake_window_start
    }
    pub fn wake_window_end(&self) -> LocalTime {
        self.wake_window_end
    }
    pub fn snooze_minutes(&self) -> u16 {
        self.snooze_minutes
    }
    pub fn max_follow_ups(&self) -> u8 {
        self.max_follow_ups
    }
    pub fn follow_up_interval_minutes(&self) -> u16 {
        self.follow_up_interval_minutes
    }
    pub fn profile(&self) -> NotificationProfile {
        self.profile
    }
}

/// Konteks evaluasi reminder. Semua data diberikan dari luar (Kotlin) agar deterministik.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ReminderContext {
    pub now: LocalTime,
    pub routine_completed: bool,
    pub initial_sent_today: bool,
    pub follow_ups_sent: u8,
    /// Menit sejak reminder terakhir dikirim (untuk batas interval follow-up).
    pub minutes_since_last_reminder: Option<u16>,
    /// Apakah user sedang menunda (snooze) sampai waktu tertentu sudah lewat.
    pub snooze_active: bool,
}

/// Hasil keputusan evaluasi reminder.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ReminderDecision {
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

impl ReminderDecision {
    pub fn is_allowed(self) -> bool {
        matches!(self, Self::AllowInitial | Self::AllowFollowUp)
    }
}
