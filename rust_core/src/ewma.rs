use serde::Serialize;

/// Exponentially Weighted Moving Average (EWMA) latency tracker with timeout penalties.
#[derive(Debug, Clone, Serialize)]
pub struct EwmaTracker {
    pub alpha: f64,
    pub ewma_ms: f64,
    pub min_ms: f64,
    pub max_ms: f64,
    pub samples: u64,
    pub timeouts: u64,
}

impl EwmaTracker {
    pub fn new(initial_ms: f64, alpha: f64) -> Self {
        Self {
            alpha: alpha.clamp(0.05, 0.9),
            ewma_ms: initial_ms,
            min_ms: initial_ms,
            max_ms: initial_ms,
            samples: 0,
            timeouts: 0,
        }
    }

    pub fn record_latency(&mut self, ms: f64) {
        let clamped = ms.clamp(0.5, 5000.0);
        if self.samples == 0 {
            self.ewma_ms = clamped;
            self.min_ms = clamped;
            self.max_ms = clamped;
        } else {
            self.ewma_ms = self.alpha * clamped + (1.0 - self.alpha) * self.ewma_ms;
            if clamped < self.min_ms {
                self.min_ms = clamped;
            }
            if clamped > self.max_ms {
                self.max_ms = clamped;
            }
        }
        self.samples += 1;
    }

    pub fn record_timeout(&mut self, penalty_ms: f64) {
        self.timeouts += 1;
        self.ewma_ms = (self.ewma_ms * 1.35 + penalty_ms * 0.25).min(2500.0);
    }

    /// Lower score is better for routing selection.
    pub fn rank_score(&self) -> f64 {
        let failure_ratio = if self.samples + self.timeouts == 0 {
            0.0
        } else {
            self.timeouts as f64 / (self.samples + self.timeouts) as f64
        };
        self.ewma_ms * (1.0 + failure_ratio * 3.0)
    }
}
