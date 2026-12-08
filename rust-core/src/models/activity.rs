use crate::errors::DomainError;

/// Status sebuah activity dalam rutinitas harian.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ActivityStatus {
    Pending,
    InProgress,
    Completed,
    Skipped,
    Canceled,
}

impl ActivityStatus {
    /// Activity yang masih "aktif" (dihitung dalam total progres).
    pub fn is_active(self) -> bool {
        !matches!(self, Self::Canceled)
    }

    /// Activity yang dihitung sebagai selesai.
    pub fn is_completed(self) -> bool {
        matches!(self, Self::Completed)
    }
}

/// Satu langkah/activity di dalam routine.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Activity {
    id: String,
    title: String,
    status: ActivityStatus,
    is_first_action: bool,
}

impl Activity {
    /// Membuat activity baru dengan status Pending.
    pub fn new(id: impl Into<String>, title: impl Into<String>) -> Result<Self, DomainError> {
        let id = id.into();
        let title = title.into();

        if id.trim().is_empty() {
            return Err(DomainError::EmptyActivityId);
        }
        if title.trim().is_empty() {
            return Err(DomainError::EmptyActivityTitle);
        }

        Ok(Self {
            id,
            title,
            status: ActivityStatus::Pending,
            is_first_action: false,
        })
    }

    pub fn with_status(mut self, status: ActivityStatus) -> Self {
        self.status = status;
        self
    }

    pub fn mark_first_action(mut self) -> Self {
        self.is_first_action = true;
        self
    }

    pub fn id(&self) -> &str {
        &self.id
    }

    pub fn title(&self) -> &str {
        &self.title
    }

    pub fn status(&self) -> ActivityStatus {
        self.status
    }

    pub fn is_first_action(&self) -> bool {
        self.is_first_action
    }

    /// Transisi status secara eksplisit (pure). Mengembalikan error untuk transisi yang tidak masuk akal.
    pub fn transition_to(self, next: ActivityStatus) -> Result<Self, DomainError> {
        use ActivityStatus::*;
        let allowed = matches!(
            (self.status, next),
            (Pending, InProgress)
                | (Pending, Completed)
                | (Pending, Skipped)
                | (Pending, Canceled)
                | (InProgress, Completed)
                | (InProgress, Skipped)
                | (InProgress, Pending)
                | (InProgress, Canceled)
                | (Completed, Pending)
                | (Skipped, Pending)
                | (Canceled, Pending)
        );
        if !allowed {
            return Err(DomainError::InvalidStatusTransition {
                from: format!("{:?}", self.status),
                to: format!("{:?}", next),
            });
        }
        Ok(Self {
            status: next,
            ..self
        })
    }
}
