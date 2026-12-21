//! F2, next-event stepping: the line jumps over stretches where every stage either runs at full speed or stands
//! still, and lands on exactly the state the measured step (F1) reaches. A stretch ends at the next event: a store
//! running out or filling up. Where neither kind of stretch can be shown (a stage running at part speed), it takes
//! one measured step and looks again; a step that changes nothing is repeated to the end at once.

use crate::line::{give_have, over, take_have, ticks_on, Flow, Line, Store, STEP_TICKS};
use annal_det::Fix;

const ONE: i128 = 1 << 32;

#[derive(Clone, Copy, PartialEq, Eq)]
enum Plan {
    /// Runs every tick of every step of the stretch.
    Full,
    /// Does not run at all in the stretch.
    Still,
}

fn live(f: &Flow) -> bool {
    f.per_tick > Fix::ZERO
}

fn room(s: &Store) -> i64 {
    s.capacity - s.amount
}

/// Whole units a take pulls from its store over `k` full-speed steps, starting with `stock` in hand.
fn pulled(rate: Fix, stock: Fix, k: u64) -> i128 {
    let short = over(rate, STEP_TICKS) * i128::from(k) - i128::from(stock.raw());
    if short <= 0 { 0 } else { (short + ONE - 1) >> 32 }
}

/// Whole units a give puts into its store over `k` full-speed steps, starting with `credit` made.
fn put(rate: Fix, credit: Fix, k: u64) -> i128 {
    (i128::from(credit.raw()) + over(rate, STEP_TICKS) * i128::from(k)) >> 32
}

impl Line {
    /// Sorts the stages into those that would run flat out and those that cannot move, or `None` when a stage
    /// that cannot move now might be freed during the stretch.
    fn plan(&self) -> Option<Vec<Plan>> {
        let store = |f: &Flow| &self.stores[f.store as usize];
        // Exactly the measured step's test for running no ticks at all on this flow.
        let starved = |f: &Flow, stock: &Fix| live(f) && store(f).amount <= 0 && ticks_on(take_have(*stock, store(f)), f.per_tick) == 0;
        let blocked = |f: &Flow, credit: &Fix| live(f) && room(store(f)) <= 0 && ticks_on(give_have(*credit, store(f)), f.per_tick) == 0;
        let plans: Vec<Plan> = self
            .stages
            .iter()
            .map(|st| {
                let still = !st.adaptable(&self.stores)
                    || st.takes.iter().zip(&st.stock).any(|(f, stock)| starved(f, stock))
                    || st.gives.iter().zip(&st.credit).any(|(f, credit)| blocked(f, credit));
                if still { Plan::Still } else { Plan::Full }
            })
            .collect();
        let (mut fed, mut drained) = (vec![false; self.stores.len()], vec![false; self.stores.len()]);
        for (st, _) in self.stages.iter().zip(&plans).filter(|(_, p)| **p == Plan::Full) {
            st.gives.iter().filter(|f| live(f)).for_each(|f| fed[f.store as usize] = true);
            st.takes.iter().filter(|f| live(f)).for_each(|f| drained[f.store as usize] = true);
        }
        // A stage that cannot move stays so only while one thing holding it cannot change.
        let held = self.stages.iter().zip(&plans).filter(|(st, p)| **p == Plan::Still && st.adaptable(&self.stores)).all(|(st, _)| {
            st.takes.iter().zip(&st.stock).any(|(f, stock)| starved(f, stock) && !fed[f.store as usize])
                || st.gives.iter().zip(&st.credit).any(|(f, credit)| blocked(f, credit) && !drained[f.store as usize])
        });
        held.then_some(plans)
    }

    /// Whether `k` steps can pass with no full-speed stage ever short of input or room. It counts each store's
    /// takers without its givers, and its givers without its takers, so it errs towards a shorter stretch.
    fn holds(&self, plans: &[Plan], k: u64) -> bool {
        let n = self.stores.len();
        let (mut out, mut inn) = (vec![0i128; n], vec![0i128; n]);
        for (st, _) in self.stages.iter().zip(plans).filter(|(_, p)| **p == Plan::Full) {
            for (f, stock) in st.takes.iter().zip(&st.stock).filter(|(f, _)| live(f)) {
                out[f.store as usize] += pulled(f.per_tick, *stock, k);
            }
            for (f, credit) in st.gives.iter().zip(&st.credit).filter(|(f, _)| live(f)) {
                inn[f.store as usize] += put(f.per_tick, *credit, k);
            }
        }
        self.stores.iter().enumerate().all(|(i, s)| i128::from(s.amount) >= out[i] && i128::from(room(s)) >= inn[i])
    }

    /// Passes `k` steps of a stretch at once.
    fn pass(&mut self, plans: &[Plan], k: u64) {
        let full = Fix::from_raw(i64::from(STEP_TICKS) << 32);
        for (st, plan) in self.stages.iter_mut().zip(plans) {
            if *plan == Plan::Still {
                st.ran = Fix::ZERO;
                continue;
            }
            st.ran = full;
            for (f, stock) in st.takes.iter().zip(&mut st.stock).filter(|(f, _)| live(f)) {
                let pull = pulled(f.per_tick, *stock, k);
                self.stores[f.store as usize].amount -= pull as i64;
                *stock = Fix::from_raw((i128::from(stock.raw()) + (pull << 32) - over(f.per_tick, STEP_TICKS) * i128::from(k)) as i64);
            }
            for (f, credit) in st.gives.iter().zip(&mut st.credit).filter(|(f, _)| live(f)) {
                let made = i128::from(credit.raw()) + over(f.per_tick, STEP_TICKS) * i128::from(k);
                self.stores[f.store as usize].amount += (made >> 32) as i64;
                *credit = Fix::from_raw((made & (ONE - 1)) as i64);
            }
        }
        self.time += k * u64::from(STEP_TICKS);
    }

    /// The longest stretch, up to `most` steps, that can be passed at once.
    fn stretch(&self, most: u64) -> Option<(Vec<Plan>, u64)> {
        let plans = self.plan()?;
        if !self.holds(&plans, 1) {
            return None;
        }
        let (mut lo, mut hi) = (1u64, most);
        while lo < hi {
            let mid = lo + (hi - lo).div_ceil(2);
            if self.holds(&plans, mid) { lo = mid } else { hi = mid - 1 }
        }
        Some((plans, lo))
    }

    /// F2: runs the line on to tick `to`, reaching the state [`Line::advance`] reaches, and returns how many
    /// measured steps it did not have to take one by one.
    pub fn advance_by_events(&mut self, to: u64) -> u64 {
        // A belt's stacks move every step: a line with belts is run by measured steps, with nothing skipped.
        if !self.belts.is_empty() || !self.links.is_empty() {
            self.advance(to);
            return 0;
        }
        let step = u64::from(STEP_TICKS);
        let mut skipped = 0;
        while self.time < to {
            let whole = (to - self.time) / step;
            if whole == 0 {
                self.step((to - self.time) as u32);
                break;
            }
            if let Some((plans, k)) = self.stretch(whole) {
                self.pass(&plans, k);
                skipped += k - 1;
                continue;
            }
            let before = (self.stores.clone(), self.stages.clone());
            self.step(STEP_TICKS);
            if whole > 1 && before.0 == self.stores && before.1 == self.stages {
                self.time += (whole - 1) * step;
                skipped += whole - 1;
            }
        }
        skipped
    }
}

#[cfg(test)]
mod tests {
    use crate::line::{Flow, Line, Stage, Store};
    use crate::sample;
    use annal_det::{Fix, Stream};

    #[test]
    fn events_land_where_measured_steps_do() {
        let (mut steps, mut skipped) = (0u64, 0u64);
        for seed in 0..600u64 {
            let mut measured = sample::line(seed);
            let duration = 1 + Stream::new(0xE7E7, seed).below(0, 30_000);
            let to = measured.time + duration;
            measured.check().unwrap();
            let mut jumped = measured.clone();
            measured.advance(to);
            skipped += jumped.advance_by_events(to);
            steps += duration / 20;
            assert_eq!(jumped, measured, "seed {seed}, to tick {to}");
            measured.check().unwrap();
        }
        println!("skipped {skipped} of {steps} measured steps");
        assert!(skipped > steps / 2, "skipped {skipped} of {steps} measured steps");
    }

    /// What the fine window costs a line: seven real days are 604,800 measured steps.
    #[test]
    fn seven_real_days_of_a_line_by_measured_steps() {
        let mut line = sample::line(3);
        let end = line.time + 7 * 24 * 60 * 60 * 20;
        let started = std::time::Instant::now();
        line.advance(end);
        println!("seven real days of one {}-stage line by measured steps: {:?}", line.stages.len(), started.elapsed());
        line.check().unwrap();
        assert!(started.elapsed().as_secs() < 30);
    }

    /// A year of game time for a mine that fills its chest in the first hour is a handful of steps.
    #[test]
    fn a_year_of_a_blocked_line_is_a_few_steps() {
        let rate = |n, d| Fix::ratio(n, d).unwrap();
        let stores = vec![
            Store { good: 1, amount: 4_000_000_000, capacity: 4_000_000_000, matter: true },
            Store { good: 2, amount: 0, capacity: 640, matter: true },
            Store { good: 3, amount: 0, capacity: 1728, matter: true },
        ];
        let smelter = Stage::new(2, vec![Flow { store: 1, per_tick: rate(1, 40) }], vec![Flow { store: 2, per_tick: rate(1, 40) }]);
        let miner = Stage::new(1, vec![Flow { store: 0, per_tick: rate(1, 30) }], vec![Flow { store: 1, per_tick: rate(1, 30) }]);
        let mut line = Line { time: 0, stores, stages: vec![smelter, miner], belts: vec![], links: vec![] };
        let year = 20 * 60 * 60 * 24 * 365u64;
        let mut measured = line.clone();
        measured.advance(2_000_000);
        let mut part = line.clone();
        part.advance_by_events(2_000_000);
        assert_eq!(part, measured);
        let skipped = line.advance_by_events(year);
        assert_eq!((line.stores[1].amount, line.stores[2].amount), (640, 1728));
        assert!(year / 20 - skipped < 20_000, "took {} steps one by one", year / 20 - skipped);
    }
}
