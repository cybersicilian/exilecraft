//! Persistent daily hunger counters and famine transitions (#2239).
//! The caller owns food allocation, movement, deaths and delivery of realm and Chronicle events.

use serde::{Deserialize, Serialize};

#[derive(Clone, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct Hunger {
    pub below_half_days: u32,
    pub below_quarter_days: u32,
}

impl Hunger {
    /// Record a known daily food share. Unknown or non-finite shares do not advance or reset a streak.
    pub fn observe(&mut self, fed: f64) {
        if !fed.is_finite() || fed < 0.0 { return; }
        self.below_half_days = if fed < 0.5 { self.below_half_days.saturating_add(1) } else { 0 };
        self.below_quarter_days = if fed < 0.25 { self.below_quarter_days.saturating_add(1) } else { 0 };
    }

    pub fn may_leave(&self) -> bool { self.below_half_days >= 14 }
    pub fn may_die(&self) -> bool { self.below_quarter_days >= 28 }
}

#[derive(Clone, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct Famine {
    pub active: bool,
    pub recovery_days: u32,
    /// Days since the last famine death; an eligible first death is due immediately.
    pub days_since_death: u32,
    pub has_death: bool,
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq)]
pub struct Transition {
    pub started: bool,
    pub ended: bool,
    pub death_due: bool,
}

impl Famine {
    /// Step once after each resident's observation. `recovered` counts residents strictly over half today.
    /// Unknown food observations must not be counted as recovered.
    pub fn day(&mut self, people: &[Hunger], recovered: usize) -> Transition {
        let mut out = Transition::default();
        if people.is_empty() { return out; }
        let quarter = people.len().div_ceil(4);
        if !self.active && people.iter().filter(|p| p.may_leave()).count() >= quarter {
            self.active = true;
            self.recovery_days = 0;
            self.has_death = false;
            out.started = true;
        }
        if self.active {
            self.recovery_days = if recovered >= quarter { self.recovery_days.saturating_add(1) } else { 0 };
            if self.recovery_days >= 7 {
                self.active = false;
                self.recovery_days = 0;
                out.ended = true;
                return out;
            }
            if self.has_death { self.days_since_death = self.days_since_death.saturating_add(1); }
            out.death_due = people.iter().any(Hunger::may_die)
                && (!self.has_death || self.days_since_death >= 7);
        }
        out
    }

    /// Call only after a death actually occurs, so an unavailable victim does not consume the interval.
    pub fn record_death(&mut self) {
        self.has_death = true;
        self.days_since_death = 0;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn hunger_famine_death_and_recovery_follow_the_calendar() {
        let mut people = vec![Hunger::default(); 4];
        let mut famine = Famine::default();
        for day in 1..=35 {
            for p in &mut people { p.observe(0.0); }
            let t = famine.day(&people, 0);
            assert_eq!(people[0].may_leave(), day >= 14);
            assert_eq!(t.started, day == 14);
            assert_eq!(t.death_due, day == 28 || day == 35);
            if t.death_due { famine.record_death(); }
        }
        for day in 1..=7 {
            people[0].observe(1.0);
            let t = famine.day(&people, 1);
            assert_eq!(t.ended, day == 7);
        }
        assert!(!famine.active);
    }

    #[test]
    fn thresholds_are_strict_and_unknown_food_does_not_erase_history() {
        let mut p = Hunger::default();
        for _ in 0..13 { p.observe(0.49); }
        p.observe(-1.0);
        p.observe(f64::NAN);
        assert_eq!(p.below_half_days, 13);
        p.observe(0.5);
        assert_eq!(p.below_half_days, 0);
        p.observe(0.25);
        assert_eq!(p.below_quarter_days, 0);
        let mut f = Famine::default();
        assert_eq!(f.day(&[], 0), Transition::default());
    }
}
