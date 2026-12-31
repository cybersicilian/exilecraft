//! A paid recipe can lose work during a blackout, while its animated body
//! has independent start, coast and stop intervals. Keep both clocks so
//! resuming during shutdown cannot refund energy or delay the receipt.
use serde::{Deserialize, Serialize};

#[derive(Default, Clone, Copy, Debug, Eq, PartialEq, Serialize, Deserialize)]
pub enum Motion {
    #[default]
    Rest,
    Starting,
    Running,
    Stopping,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Demand {
    Empty,
    OutOfPower,
    Full,
    Paid,
}

#[derive(Clone, Copy)]
pub struct Timing {
    pub start: u32,
    pub coast: u32,
    pub stop: u32,
    pub duration: u32,
    /// Subdivisions of a paid tick and the loss per tick without power.
    pub units: u32,
    pub decay: u32,
}

#[derive(Default, Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Cycle {
    pub motion: Motion,
    age: u32,
    quiet: u32,
    pub work: u64,
    pub lost: u64,
}

impl Cycle {
    /// Advance only after measuring blockers and committing the indicated
    /// payment. The return value means the recipe should be settled once.
    pub fn tick(&mut self, t: Timing, demand: Demand) -> bool {
        use Demand::*;
        use Motion::*;
        assert!(t.units > 0 && t.duration > 0);
        let threshold = u64::from(t.duration) * u64::from(t.units);
        let mut complete = false;
        if demand == Paid {
            self.quiet = 0;
            self.work += u64::from(t.units);
            if self.work >= threshold {
                self.lost += self.work - threshold;
                self.work = 0;
                complete = true;
            }
        } else {
            self.quiet = self.quiet.saturating_add(1);
            let loss = match demand {
                Empty => self.work,
                OutOfPower => self.work.min(u64::from(t.decay)),
                _ => 0,
            };
            self.lost += loss;
            self.work -= loss;
        }
        self.age = self.age.saturating_add(1);
        let hot = demand == Paid || self.quiet < t.coast;
        let next = match self.motion {
            Rest if demand == Paid => Starting,
            Starting if self.age >= t.start => {
                if hot {
                    Running
                } else {
                    Stopping
                }
            }
            Running if !hot => Stopping,
            Stopping if self.age >= t.stop => Rest,
            _ => self.motion,
        };
        if next != self.motion {
            self.motion = next;
            self.age = 0;
        }
        complete
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    const T: Timing = Timing {
        start: 4,
        coast: 3,
        stop: 4,
        duration: 8,
        units: 2,
        decay: 1,
    };
    #[test]
    fn blackout_discards_only_paid_work() {
        let mut cycle = Cycle::default();
        for _ in 0..4 {
            assert!(!cycle.tick(T, Demand::Paid));
        }
        for _ in 0..3 {
            assert!(!cycle.tick(T, Demand::OutOfPower));
        }
        assert_eq!((cycle.work, cycle.lost), (5, 3));
        let saved = serde_json::to_vec(&cycle).unwrap();
        let mut copy: Cycle = serde_json::from_slice(&saved).unwrap();
        for _ in 0..5 {
            assert!(!copy.tick(T, Demand::Paid));
        }
        assert!(copy.tick(T, Demand::Paid));
        assert_eq!((copy.work, copy.lost), (0, 4));
    }
    #[test]
    fn full_holds_and_recovery_can_pay_during_shutdown() {
        let mut cycle = Cycle::default();
        for _ in 0..5 {
            cycle.tick(T, Demand::Paid);
        }
        for _ in 0..3 {
            cycle.tick(T, Demand::Full);
        }
        assert_eq!((cycle.motion, cycle.work), (Motion::Stopping, 10));
        assert!(!cycle.tick(T, Demand::Paid));
        assert_eq!((cycle.motion, cycle.work), (Motion::Stopping, 12));
        cycle.tick(T, Demand::Empty);
        assert_eq!((cycle.work, cycle.lost), (0, 12));
    }
}
