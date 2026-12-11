//! The records of a line and the measured step (F1).

use crate::belt::Belt;
use crate::link::Link;
use annal_det::Fix;

/// Ticks one measured step covers.
pub const STEP_TICKS: u32 = 20;
const ONE: i128 = 1 << 32;

/// What one place holds of one good, in whole units, and the most it can hold.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Store {
    pub good: u32,
    pub amount: i64,
    pub capacity: i64,
    /// Matter (items, fluid) as against energy: matter never comes from nothing.
    pub matter: bool,
}

/// A stage's edge: the store it takes from or gives to, and how much a tick it was measured moving.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Flow {
    pub store: u32,
    pub per_tick: Fix,
}

/// One component as measured, with the fractions it has taken but not used and made but not given.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Stage {
    pub kind: u32,
    pub takes: Vec<Flow>,
    pub gives: Vec<Flow>,
    /// Per take: taken from the store, not yet used. Always below one unit.
    pub stock: Vec<Fix>,
    /// Per give: made, not yet given to the store. Always below one unit.
    pub credit: Vec<Fix>,
    /// Ticks it ran in the last step: the step's length at full speed, zero when starved or blocked.
    pub ran: Fix,
}

/// A line: its stores, its stages in the game's tick order, and its clock in ticks.
#[derive(Clone, Debug, PartialEq, Eq, Default)]
pub struct Line {
    pub time: u64,
    pub stores: Vec<Store>,
    pub stages: Vec<Stage>,
    /// Conveyors between the stores; they move before the stages run.
    pub belts: Vec<Belt>,
    /// Fluid segments and power networks: stores that level out after the stages run.
    pub links: Vec<Link>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LineError {
    /// A link naming a store twice, a store it lacks, or stores of two goods.
    BadLink,
    /// A flow names a store the line does not have.
    NoSuchStore,
    NegativeRate,
    /// A store below zero or over its capacity.
    StoreOutOfBounds,
    /// A carried fraction missing, negative or a whole unit or more.
    BadFraction,
    /// A stage takes from one store twice, or gives to one twice: the adapter sums such flows into one.
    RepeatedStore,
    /// A belt that does not fit the line: see [`Belt::sound`].
    BadBelt,
}

impl Stage {
    pub fn new(kind: u32, takes: Vec<Flow>, gives: Vec<Flow>) -> Stage {
        let (stock, credit) = (vec![Fix::ZERO; takes.len()], vec![Fix::ZERO; gives.len()]);
        Stage { kind, takes, gives, stock, credit, ran: Fix::ZERO }
    }

    /// Whether the stage may replay at all: it must give something, and a stage that gives matter must take
    /// something (a miner takes its node, or the ground's energy).
    pub fn adaptable(&self, stores: &[Store]) -> bool {
        let live = |f: &&Flow| f.per_tick > Fix::ZERO;
        let gives = self.gives.iter().any(|f| live(&f));
        let gives_matter = self.gives.iter().filter(live).any(|f| stores[f.store as usize].matter);
        gives && (self.takes.iter().any(|f| live(&f)) || !gives_matter)
    }
}

/// `rate` units a tick over `ticks` whole ticks, as raw fixed point.
pub(crate) fn over(rate: Fix, ticks: u32) -> i128 {
    i128::from(rate.raw()) * i128::from(ticks)
}

/// How far a take can go on what is there: its stock and the store's whole units, raw.
pub(crate) fn take_have(stock: Fix, store: &Store) -> i128 {
    i128::from(stock.raw()) + (i128::from(store.amount.max(0)) << 32)
}

/// How far a give can go: the store's room, and under one unit more made and waiting as credit, raw.
pub(crate) fn give_have(credit: Fix, store: &Store) -> i128 {
    ((i128::from(store.capacity - store.amount) + 1) << 32) - 1 - i128::from(credit.raw())
}

/// Ticks a flow of `rate` can run on `have`, raw, rounded down so nothing is ever overdrawn.
pub(crate) fn ticks_on(have: i128, rate: Fix) -> i128 {
    (have.max(0) << 32) / i128::from(rate.raw())
}

/// The measured step for one stage against the line's stores; returns the ticks it ran, raw. Every flow moves its
/// rate times the ticks run, rounded down the same way, so equal rates move equal amounts.
pub(crate) fn replay(st: &mut Stage, stores: &mut [Store], dt: u32) -> i128 {
    let mut run = i128::from(dt) << 32;
    // A limit only matters when what is there falls short of a full step.
    let mut limit = |have: i128, rate: Fix| {
        if have < over(rate, dt) {
            run = run.min(ticks_on(have, rate));
        }
    };
    for (k, f) in st.takes.iter().enumerate().filter(|(_, f)| f.per_tick > Fix::ZERO) {
        limit(take_have(st.stock[k], &stores[f.store as usize]), f.per_tick);
    }
    for (k, f) in st.gives.iter().enumerate().filter(|(_, f)| f.per_tick > Fix::ZERO) {
        limit(give_have(st.credit[k], &stores[f.store as usize]), f.per_tick);
    }
    if run <= 0 {
        return 0;
    }
    let used = |rate: Fix| (i128::from(rate.raw()) * run) >> 32;
    for (k, f) in st.takes.iter().enumerate().filter(|(_, f)| f.per_tick > Fix::ZERO) {
        let s = &mut stores[f.store as usize];
        let short = used(f.per_tick) - i128::from(st.stock[k].raw());
        // Whole units out of the store: just enough to cover what the stock does not.
        let pull = if short <= 0 { 0 } else { (short + ONE - 1) >> 32 };
        s.amount -= pull as i64;
        st.stock[k] = Fix::from_raw(((pull << 32) - short) as i64);
    }
    for (k, f) in st.gives.iter().enumerate().filter(|(_, f)| f.per_tick > Fix::ZERO) {
        let s = &mut stores[f.store as usize];
        let made = i128::from(st.credit[k].raw()) + used(f.per_tick);
        s.amount += (made >> 32) as i64;
        st.credit[k] = Fix::from_raw((made & (ONE - 1)) as i64);
    }
    run
}

impl Line {
    pub fn check(&self) -> Result<(), LineError> {
        if self.stores.iter().any(|s| s.amount < 0 || s.amount > s.capacity) {
            return Err(LineError::StoreOutOfBounds);
        }
        for st in &self.stages {
            if st.takes.iter().chain(&st.gives).any(|f| f.store as usize >= self.stores.len()) {
                return Err(LineError::NoSuchStore);
            }
            if st.takes.iter().chain(&st.gives).any(|f| f.per_tick < Fix::ZERO) {
                return Err(LineError::NegativeRate);
            }
            let twice = |flows: &[Flow]| flows.iter().enumerate().any(|(i, f)| flows[..i].iter().any(|g| g.store == f.store));
            if twice(&st.takes) || twice(&st.gives) {
                return Err(LineError::RepeatedStore);
            }
            let whole = |x: &Fix| *x < Fix::ZERO || *x >= Fix::ONE;
            if st.stock.len() != st.takes.len() || st.credit.len() != st.gives.len() || st.stock.iter().chain(&st.credit).any(whole) {
                return Err(LineError::BadFraction);
            }
        }
        if self.belts.iter().any(|b| !b.sound(&self.stores)) {
            return Err(LineError::BadBelt);
        }
        if self.links.iter().any(|l| !l.sound(&self.stores)) {
            return Err(LineError::BadLink);
        }
        Ok(())
    }

    /// One measured step of `dt` ticks: every belt moves and hands on its stacks, then every stage runs, in order,
    /// as far as its inputs and room allow.
    pub fn step(&mut self, dt: u32) {
        for belt in &mut self.belts {
            belt.step(&mut self.stores, dt);
        }
        for i in 0..self.stages.len() {
            let ran = if self.stages[i].adaptable(&self.stores) { replay(&mut self.stages[i], &mut self.stores, dt) } else { 0 };
            self.stages[i].ran = Fix::from_raw(ran as i64);
        }
        for link in &self.links {
            link.level(&mut self.stores);
        }
        self.time += u64::from(dt);
    }

    /// F1: runs the line on to tick `to`, a step at a time, the last one short.
    pub fn advance(&mut self, to: u64) {
        while self.time < to {
            self.step((to - self.time).min(u64::from(STEP_TICKS)) as u32);
        }
    }

    /// All of one good the line holds, raw: its stores, what its belts carry, plus what stages have taken and not
    /// used or made and not given. A line whose stages only move a good keeps this number through any step.
    pub fn held(&self, good: u32) -> i128 {
        let of = |f: &Flow| self.stores[f.store as usize].good == good;
        let in_stores: i128 = self.stores.iter().filter(|s| s.good == good).map(|s| i128::from(s.amount) << 32).sum();
        let in_stages: i128 = self
            .stages
            .iter()
            .flat_map(|st| st.takes.iter().zip(&st.stock).chain(st.gives.iter().zip(&st.credit)))
            .filter(|(f, _)| of(f))
            .map(|(_, x)| i128::from(x.raw()))
            .sum();
        let on_belts: i128 = self
            .belts
            .iter()
            .flat_map(|b| &b.lanes)
            .filter(|l| self.stores[l.from as usize].good == good)
            .flat_map(|l| &l.carried)
            .map(|p| i128::from(p.count) << 32)
            .sum();
        in_stores + in_stages + on_belts
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::sample;

    fn rate(n: i64, d: i64) -> Fix {
        Fix::ratio(n, d).unwrap()
    }

    fn store(good: u32, amount: i64, capacity: i64) -> Store {
        Store { good, amount, capacity, matter: true }
    }

    fn mover(per_tick: Fix) -> Stage {
        Stage::new(0, vec![Flow { store: 0, per_tick }], vec![Flow { store: 1, per_tick }])
    }

    #[test]
    fn a_rate_gives_the_same_count_at_any_step() {
        for dt in [1u32, 3, 7, 20] {
            // A sixteenth a tick is exact in binary: 125 in 2,000 ticks. A twentieth is not: it is stored a hair
            // low, so the hundredth unit is a hair from done (4 units short over a real year).
            for (per, want) in [(16, 125), (20, 99)] {
                let mut line = Line { time: 0, stores: vec![store(1, 1000, 1000), store(1, 0, 1000)], stages: vec![mover(rate(1, per))], belts: vec![], links: vec![] };
                while line.time < 2000 {
                    line.step(dt.min((2000 - line.time) as u32));
                }
                assert_eq!(line.stores[1].amount, want, "1/{per} a tick, step of {dt}");
                assert_eq!(line.held(1), 1000 << 32);
            }
        }
    }

    #[test]
    fn a_stage_stops_when_starved_or_blocked() {
        let mut line = Line { time: 0, stores: vec![store(1, 5, 100), store(1, 0, 3)], stages: vec![mover(rate(1, 1))], belts: vec![], links: vec![] };
        line.advance(200);
        // The fourth unit is made, all but a hair, and waits in the stage for room.
        assert_eq!((line.stores[0].amount, line.stores[1].amount), (1, 3), "blocked by a full store");
        assert_eq!(line.stages[0].ran, Fix::ZERO);
        line.stores[1].capacity = 100;
        line.advance(400);
        assert_eq!((line.stores[0].amount, line.stores[1].amount), (0, 5), "then starved");
        assert_eq!(line.held(1), 5 << 32);
    }

    #[test]
    fn matter_never_comes_from_nothing() {
        let free = Stage::new(0, vec![], vec![Flow { store: 0, per_tick: rate(1, 1) }]);
        let mut line = Line { time: 0, stores: vec![store(1, 0, 100)], stages: vec![free], belts: vec![], links: vec![] };
        line.advance(100);
        assert_eq!(line.stores[0].amount, 0);
        line.stores[0].matter = false;
        line.advance(140);
        assert_eq!(line.stores[0].amount, 40, "energy may");
    }

    /// Every sample line, stepped a long way: stores stay within bounds, fractions stay below one unit, and a good
    /// that is only ever moved keeps its total.
    #[test]
    fn no_step_breaks_a_line_or_mints_a_moved_good() {
        for seed in 0..400u64 {
            let mut line = sample::line(seed);
            // Make the first stage a pure mover of good 77 between two new stores, at the stage's own first rate.
            let n = line.stores.len() as u32;
            line.stores.push(store(77, 500, 500));
            line.stores.push(store(77, 0, 300));
            line.stages.insert(0, mover(rate(1 + (seed % 9) as i64, 1 + (seed % 7) as i64)));
            line.stages[0].takes[0].store = n;
            line.stages[0].gives[0].store = n + 1;
            let before = line.held(77);
            for _ in 0..300 {
                line.step(1 + (seed % 20) as u32);
                line.check().unwrap_or_else(|e| panic!("seed {seed}: {e:?}"));
                assert_eq!(line.held(77), before, "seed {seed}");
            }
        }
    }
}
