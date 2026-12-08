use std::fmt;

/// Kesalahan domain yang bisa terjadi saat memvalidasi atau mengevaluasi data.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum DomainError {
    /// Nama routine kosong.
    EmptyRoutineName,
    /// Ada lebih dari satu activity yang ditandai sebagai aksi pertama.
    MultipleFirstActions,
    /// Ada ID activity yang duplikat.
    DuplicateActivityId(String),
    /// Activity tidak ditemukan.
    ActivityNotFound(String),
    /// ID activity kosong.
    EmptyActivityId,
    /// Judul activity kosong.
    EmptyActivityTitle,
    /// ID routine/kunci konteks kosong.
    EmptyRoutineId,
    /// Jam/menit tidak valid.
    InvalidTime { hour: u8, minute: u8 },
    /// Menit sejak tengah malam tidak valid (> 1439).
    InvalidMinutes(u16),
    /// Tanggal kalender lokal tidak valid.
    InvalidDate { year: i32, month: u8, day: u8 },
    /// Transisi status activity tidak valid.
    InvalidStatusTransition { from: String, to: String },
    /// Kebijakan reminder tidak valid.
    InvalidPolicy(String),
}

impl fmt::Display for DomainError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::EmptyRoutineName => write!(f, "routine name must not be empty"),
            Self::MultipleFirstActions => {
                write!(f, "routine must not have more than one first action")
            }
            Self::DuplicateActivityId(id) => write!(f, "duplicate activity id: {id}"),
            Self::ActivityNotFound(id) => write!(f, "activity not found: {id}"),
            Self::EmptyActivityId => write!(f, "activity id must not be empty"),
            Self::EmptyActivityTitle => write!(f, "activity title must not be empty"),
            Self::EmptyRoutineId => write!(f, "routine id must not be empty"),
            Self::InvalidTime { hour, minute } => {
                write!(f, "invalid time {hour:02}:{minute:02}")
            }
            Self::InvalidMinutes(m) => write!(f, "invalid minutes since midnight: {m}"),
            Self::InvalidDate { year, month, day } => {
                write!(f, "invalid date {year:04}-{month:02}-{day:02}")
            }
            Self::InvalidStatusTransition { from, to } => {
                write!(f, "invalid activity status transition: {from} -> {to}")
            }
            Self::InvalidPolicy(msg) => write!(f, "invalid reminder policy: {msg}"),
        }
    }
}

impl std::error::Error for DomainError {}
