use crate::errors::DomainError;
use crate::models::activity::{Activity, ActivityStatus};

/// Status keseluruhan routine berdasarkan kondisi activity-nya.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RoutineStatus {
    /// Belum ada activity aktif yang dimulai/selesai.
    NotStarted,
    /// Ada progres, tapi belum semua activity aktif selesai.
    InProgress,
    /// Semua activity aktif sudah selesai.
    Completed,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Routine {
    name: String,
    activities: Vec<Activity>,
}

impl Routine {
    /// Membuat routine baru. Memvalidasi nama, isi, dan aturan dasar.
    pub fn new(name: impl Into<String>, activities: Vec<Activity>) -> Result<Self, DomainError> {
        let name = name.into();
        if name.trim().is_empty() {
            return Err(DomainError::EmptyRoutineName);
        }
        if activities.is_empty() {
            return Err(DomainError::EmptyActivities);
        }

        // Validasi: id unik dan hanya boleh ada 1 first action.
        let mut seen_ids: std::collections::HashSet<&str> = std::collections::HashSet::new();
        let mut first_action_count = 0usize;
        for activity in &activities {
            if !seen_ids.insert(activity.id()) {
                return Err(DomainError::DuplicateActivityId(activity.id().to_string()));
            }
            if activity.is_first_action() {
                first_action_count += 1;
            }
        }
        if first_action_count > 1 {
            return Err(DomainError::MultipleFirstActions);
        }

        Ok(Self { name, activities })
    }

    pub fn name(&self) -> &str {
        &self.name
    }

    pub fn activities(&self) -> &[Activity] {
        &self.activities
    }

    /// Mengembalikan activity yang ditandai sebagai aksi pertama (jika ada).
    pub fn first_action(&self) -> Option<&Activity> {
        self.activities.iter().find(|a| a.is_first_action())
    }

    /// Mengevaluasi status routine dari activity yang aktif (bukan Canceled).
    pub fn status(&self) -> RoutineStatus {
        let active: Vec<&Activity> = self
            .activities
            .iter()
            .filter(|a| a.status().is_active())
            .collect();

        if active.is_empty() {
            // Tidak ada activity aktif: anggap belum dimulai (nothing to complete).
            return RoutineStatus::NotStarted;
        }

        let completed_count = active.iter().filter(|a| a.status().is_completed()).count();
        let in_progress_count = active
            .iter()
            .filter(|a| matches!(a.status(), ActivityStatus::InProgress))
            .count();

        if completed_count == active.len() {
            RoutineStatus::Completed
        } else if completed_count > 0 || in_progress_count > 0 {
            RoutineStatus::InProgress
        } else {
            // Semua aktif tapi masih pending/skipped saja -> belum ada progres nyata.
            // Skipped dianggap "ditangani" tapi bukan completed; kita perlakukan sebagai in-progress
            // hanya jika ada completed/in_progress. Kalau semua skipped, itu bukan completed.
            let has_skipped = active
                .iter()
                .any(|a| matches!(a.status(), ActivityStatus::Skipped));
            if has_skipped {
                RoutineStatus::InProgress
            } else {
                RoutineStatus::NotStarted
            }
        }
    }

    /// Menghitung progres harian (0.0 - 100.0) berdasarkan activity aktif.
    /// - completed aktif / total aktif * 100
    /// - skipped/canceled tidak dihitung sebagai completed
    /// - jika tidak ada activity aktif, hasil 0.0
    pub fn progress_percent(&self) -> f64 {
        let active: Vec<&Activity> = self
            .activities
            .iter()
            .filter(|a| a.status().is_active())
            .collect();
        let total = active.len() as u32;
        if total == 0 {
            return 0.0;
        }
        let completed = active.iter().filter(|a| a.status().is_completed()).count() as u32;
        calculate_progress(completed, total)
    }
}

/// Fungsi murni untuk hitung progres. Dipisah agar mudah dites terpisah.
pub fn calculate_progress(completed: u32, total: u32) -> f64 {
    if total == 0 {
        return 0.0;
    }
    (completed as f64 / total as f64) * 100.0
}
