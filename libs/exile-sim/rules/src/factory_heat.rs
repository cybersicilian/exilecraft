//! Thermal work and time paid in a connected factory. The caller supplies
//! the heat profile and the valve state. A charge of air is finite, and
//! residual heat can finish a smelt after the last blower stroke.
use serde::{Deserialize, Serialize};

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Profile {
    pub ambient: i32,
    pub smoulder: i32,
    pub peak: i32,
    pub rise: u32,
    pub cool: u32,
    pub blower_cost: u32,
    pub idle_period: u32,
    pub air_capacity: u32,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Fire {
    pub degrees: i32,
    pub air: u32,
}

impl Fire {
    pub fn pump(&mut self, profile: &Profile, turns: u32) -> u32 {
        let accepted = turns.min(profile.air_capacity.saturating_sub(self.air));
        self.air += accepted;
        accepted
    }

    /// Returns the exact draw from the fuel store, in whole fuel units.
    pub fn tick(&mut self, profile: &Profile, now: i64, fuel: u32, formed: bool) -> u32 {
        let burning = self.air > 0 && fuel > 0 && formed;
        self.air = self.air.saturating_sub(1);
        let draw = if burning {
            profile.blower_cost.min(fuel)
        } else if fuel > 0
            && self.degrees > profile.ambient
            && profile.idle_period > 0
            && now.rem_euclid(i64::from(profile.idle_period)) == 0
        {
            1
        } else {
            0
        };
        if burning {
            self.degrees = self
                .degrees
                .saturating_add_unsigned(profile.rise)
                .min(profile.peak);
        } else {
            let floor = if fuel > draw {
                profile.smoulder
            } else {
                profile.ambient
            };
            if self.degrees > floor {
                self.degrees = self
                    .degrees
                    .saturating_sub_unsigned(profile.cool)
                    .max(floor);
            }
        }
        draw
    }
}

#[derive(Clone, Copy, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
pub struct Work {
    pub units: u32,
}

impl Work {
    /// Time accrues only while the workpiece is present and its machine
    /// can advance. Retain the unfinished part when the drive is interrupted.
    pub fn advance(&mut self, loaded: bool, rate: u32, threshold: u32) -> bool {
        if !loaded {
            self.units = 0;
            return false;
        }
        if threshold == 0 || rate == 0 {
            return false;
        }
        self.units = self.units.saturating_add(rate);
        self.units >= threshold
    }
    /// Call only after the paired recipe has settled its input and output.
    pub fn settle(&mut self, threshold: u32) -> bool {
        if threshold == 0 || threshold > self.units {
            return false;
        }
        self.units -= threshold;
        true
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    const P: Profile = Profile {
        ambient: 20,
        smoulder: 700,
        peak: 1500,
        rise: 2,
        cool: 1,
        blower_cost: 4,
        idle_period: 4,
        air_capacity: 240,
    };
    #[test]
    fn cannot_warm_cold_stock_without_blast() {
        let mut s = Fire {
            degrees: 20,
            air: 0,
        };
        assert_eq!(s.tick(&P, 4, 90, true), 0);
        assert_eq!(s.degrees, 20);
        assert_eq!(s.pump(&P, 250), 240);
        assert_eq!(s.pump(&P, 1), 0);
        assert_eq!(s.tick(&P, 5, 2, true), 2);
        assert_eq!((s.air, s.degrees), (239, 22));
        assert_eq!(s.tick(&P, 6, 0, true), 0);
        assert_eq!(s.degrees, 21);
    }
    #[test]
    fn delayed_recovery_and_settlement() {
        let mut w = Work::default();
        assert!(!w.advance(true, 3, 4));
        assert!(!w.settle(4));
        assert!(!w.advance(true, 0, 4));
        let mut restored: Work = serde_json::from_str(&serde_json::to_string(&w).unwrap()).unwrap();
        assert!(restored.advance(true, 3, 4));
        assert!(restored.settle(4));
        assert_eq!(restored.units, 2);
        assert!(!restored.advance(false, 3, 4));
        assert_eq!(restored.units, 0);
    }
}
