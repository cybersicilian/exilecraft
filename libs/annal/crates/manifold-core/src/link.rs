//! Links: stores of one good joined so their contents level out, the record behind a fluid segment (tanks and pipes
//! of one fluid) and a power network (batteries and cables of one grid). At the end of every step, after the belts
//! and stages, each link moves its good from fuller stores toward emptier ones until each holds its share of the
//! whole, by capacity, or until the link's throughput for the step is used. Nothing is made or lost: a link only
//! moves whole units between its own stores.
//!
//! What a game calls these (pipes, cables, tanks, accumulators, their speeds and losses) is the adapter's to turn
//! into stores and a throughput. A game with lossy cables records the loss as a stage that takes from the network.

use crate::line::Store;

/// What a link carries, for the adapter and for reading a line back; the rules are the same for both.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Medium {
    Fluid,
    Power,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Link {
    pub medium: Medium,
    /// The stores joined, in the order remainders go to.
    pub stores: Vec<u32>,
    /// The most units any one store may give or take in a step; `None` for no limit.
    pub per_step: Option<i64>,
}

impl Link {
    pub fn new(medium: Medium, stores: Vec<u32>, per_step: Option<i64>) -> Link {
        Link { medium, stores, per_step }
    }

    /// Each store's share of what the link holds: by capacity, rounded down, the units left over one each to the
    /// stores in order that have room.
    pub fn shares(&self, stores: &[Store]) -> Vec<i64> {
        let (total, room): (i128, i128) = self.stores.iter().map(|&i| &stores[i as usize]).fold((0, 0), |(t, r), s| (t + i128::from(s.amount), r + i128::from(s.capacity)));
        if room == 0 {
            return self.stores.iter().map(|_| 0).collect();
        }
        let mut shares: Vec<i64> = self.stores.iter().map(|&i| (total * i128::from(stores[i as usize].capacity) / room) as i64).collect();
        let mut left = total as i64 - shares.iter().sum::<i64>();
        while left > 0 {
            for (k, &i) in self.stores.iter().enumerate() {
                if left > 0 && shares[k] < stores[i as usize].capacity {
                    shares[k] += 1;
                    left -= 1;
                }
            }
        }
        shares
    }

    /// Levels the link's stores for one step.
    pub fn level(&self, stores: &mut [Store]) {
        let shares = self.shares(stores);
        let cap = self.per_step.unwrap_or(i64::MAX).max(0);
        let diff: Vec<i64> = self.stores.iter().zip(&shares).map(|(&i, &sh)| stores[i as usize].amount - sh).collect();
        let out: i64 = diff.iter().filter(|d| **d > 0).map(|d| (*d).min(cap)).sum();
        let inn: i64 = diff.iter().filter(|d| **d < 0).map(|d| (-*d).min(cap)).sum();
        let (mut give, mut take) = (out.min(inn), out.min(inn));
        for (k, &i) in self.stores.iter().enumerate() {
            let d = diff[k];
            if d > 0 && give > 0 {
                let m = d.min(cap).min(give);
                stores[i as usize].amount -= m;
                give -= m;
            } else if d < 0 && take > 0 {
                let m = (-d).min(cap).min(take);
                stores[i as usize].amount += m;
                take -= m;
            }
        }
    }

    /// Whether every store named exists, appears once, and holds one good.
    pub fn sound(&self, stores: &[Store]) -> bool {
        let good = self.stores.first().and_then(|&i| stores.get(i as usize)).map(|s| s.good);
        let twice = self.stores.iter().enumerate().any(|(k, i)| self.stores[..k].contains(i));
        !twice && self.per_step.is_none_or(|c| c >= 0) && self.stores.iter().all(|&i| stores.get(i as usize).is_some_and(|s| Some(s.good) == good))
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::line::{Flow, Line, Stage};
    use annal_det::{Fix, Stream};

    fn store(good: u32, amount: i64, capacity: i64) -> Store {
        Store { good, amount, capacity, matter: good != 9 }
    }

    #[test]
    fn a_link_levels_by_capacity_and_conserves() {
        for seed in 0..500u64 {
            let s = Stream::new(0x1111, seed);
            let n = 2 + s.below(0, 5) as usize;
            let mut stores: Vec<Store> = (0..n).map(|k| {
                let cap = 1 + s.below(10 + k as u64, 16_000) as i64;
                store(4, s.below(20 + k as u64, cap as u64 + 1) as i64, cap)
            }).collect();
            let per_step = (s.below(1, 3) == 0).then(|| s.below(2, 500) as i64);
            let link = Link::new(Medium::Fluid, (0..n as u32).rev().collect(), per_step);
            assert!(link.sound(&stores));
            let total: i64 = stores.iter().map(|x| x.amount).sum();
            for _ in 0..40_000 {
                link.level(&mut stores);
                assert_eq!(stores.iter().map(|x| x.amount).sum::<i64>(), total, "seed {seed}: conserved");
                assert!(stores.iter().all(|x| (0..=x.capacity).contains(&x.amount)));
            }
            if per_step == Some(0) {
                continue;
            }
            assert_eq!(stores.iter().map(|x| x.amount).collect::<Vec<_>>(), {
                let shares = link.shares(&stores);
                let mut by_store = vec![0; n];
                link.stores.iter().zip(shares).for_each(|(&i, sh)| by_store[i as usize] = sh);
                by_store
            }, "seed {seed}: settled on the shares");
        }
    }

    #[test]
    fn a_power_network_feeds_a_machine_from_a_far_battery() {
        // A generator charges battery 0; the machine draws from battery 2; cable network links all three.
        let rate = |n, d| Fix::ratio(n, d).unwrap();
        let stores = vec![store(9, 0, 10_000), store(9, 0, 10_000), store(9, 0, 10_000), store(1, 0, 100_000), store(1, 1_000_000, 1_000_000)];
        let generator = Stage::new(1, vec![Flow { store: 4, per_tick: rate(1, 1) }], vec![Flow { store: 0, per_tick: rate(40, 1) }]);
        let machine = Stage::new(2, vec![Flow { store: 2, per_tick: rate(30, 1) }], vec![Flow { store: 3, per_tick: rate(1, 10) }]);
        let mut line = Line { time: 0, stores, stages: vec![generator, machine], belts: vec![], links: vec![Link::new(Medium::Power, vec![0, 1, 2], Some(2_000))] };
        line.check().unwrap();
        let energy = |l: &Line| l.stores[..3].iter().map(|s| s.amount).sum::<i64>();
        line.advance(20 * 100);
        assert!(line.stores[3].amount > 0, "the machine ran on power carried by the network");
        // Energy made = energy spent + energy held: 40 a tick made, 30 a tick used while running.
        let made = 1_000_000 - line.stores[4].amount;
        let used_ticks = line.stores[3].amount * 10;
        assert!(energy(&line) <= 40 * made && energy(&line) + 30 * used_ticks - 30 * 10 <= 40 * made);
        line.check().unwrap();
    }
}
