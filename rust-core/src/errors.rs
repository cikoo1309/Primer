use std::fmt;

/// Kesalahan domain yang bisa terjadi saat memvalidasi atau mengevaluasi data.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum DomainError {
    /// Nama routine kosong.
    EmptyRoutineName,
    /// Routine tidak memiliki activity sama sekali.
    EmptyActivities,
    /// Ada lebih dari satu activity yang ditandai sebagai aksi pertama.
    MultipleFirstActions,
    /// Ada ID activity yang duplikat.
    DuplicateActivityId(String),
    /// ID activity kosong.
    EmptyActivityId,
    /// Judul activity kosong.
    EmptyActivityTitle,
    /// Jam/menit tidak valid.
    InvalidTime { hour: u8, minute: u8 },
    /// Menit sejak tengah malam tidak valid (> 1439).
    InvalidMinutes(u16),
    /// Kebijakan reminder tidak valid.
    InvalidPolicy(String),
}

impl fmt::Display for DomainError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::EmptyRoutineName => write!(f, "routine name must not be empty"),
            Self::EmptyActivities => write!(f, "routine must contain at least one activity"),
            Self::MultipleFirstActions => {
                write!(f, "routine must not have more than one first action")
            }
            Self::DuplicateActivityId(id) => write!(f, "duplicate activity id: {id}"),
            Self::EmptyActivityId => write!(f, "activity id must not be empty"),
            Self::EmptyActivityTitle => write!(f, "activity title must not be empty"),
            Self::InvalidTime { hour, minute } => {
                write!(f, "invalid time {hour:02}:{minute:02}")
            }
            Self::InvalidMinutes(m) => write!(f, "invalid minutes since midnight: {m}"),
            Self::InvalidPolicy(msg) => write!(f, "invalid reminder policy: {msg}"),
        }
    }
}

impl std::error::Error for DomainError {}
