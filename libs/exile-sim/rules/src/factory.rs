//! Factory lines nobody is near (docs/simulation-engine.md, docs/spacetime.md § Automation's edge, #1757). A connected
//! Manifold line (a Satiscraftory miner and its belts, machines, containers and burners) with no piece in a loaded
//! chunk is handed here as stores and stages: each store is what one place holds of one good (a container's slot, a
//! belt lane's contents, a grid's buffer of energy), and each stage is one component as it was measured running,
//! taking so much a tick from some stores and giving so much to others. A stage replays by Manifold's `LineReplay`
//! rules: per step it runs only as many ticks as its scarcest input or fullest output allows; whole goods (items, mB)
//! carry their fractions between steps, so 0.05 a tick is one a second at any step size; energy moves exactly.
//! Create belts (the one belt at every act, #2369) run in the line too, graded up the power ladder ([`belt`]).
//! Loading any piece hands the line back with its stores and belts as they stand. Pure and deterministic.

use serde::{Deserialize, Serialize};

#[path = "factory_batch.rs"]
pub mod batch;

#[path = "factory_craft.rs"]
pub mod craft;

#[path = "factory_cycle.rs"]
pub mod cycle;

#[path = "factory_heat.rs"]
pub mod heat;

#[path = "factory_frame.rs"]
pub mod frame;

#[path = "factory_control.rs"]
pub mod control;

#[path = "factory_belt.rs"]
pub mod belt;
pub use belt::{Belt, Body, Drive, Grade, Lane, Parcel};

/// Ticks a step covers, as Manifold's measured clock.
pub const STEP_TICKS: i64 = 20;
const EPSILON: f64 = 1e-9;

/// What one place holds of one good: its amount and the most it can hold.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Store {
    pub id: String,
    pub good: String,
    pub amount: f64,
    pub capacity: f64,
    /// Matter moves in whole units (items, mB); energy does not.
    pub whole: bool,
}

/// A stage's edge: the store it takes from or gives to, and how much a tick it was measured moving.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Flow {
    pub store: usize,
    pub per_tick: f64,
}

/// One component as it was measured, with the fractions it has taken but not used and made but not given.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Stage {
    pub id: String,
    pub kind: String,
    /// A scheduled recipe owns an integral in-flight batch. Older lines retain measured replay.
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub craft: Option<craft::Craft>,
    pub takes: Vec<Flow>,
    pub gives: Vec<Flow>,
    #[serde(default)]
    pub stock: Vec<f64>,
    #[serde(default)]
    pub credit: Vec<f64>,
    /// Ticks it ran in the last step, out of the step's ticks: 1 is full speed, 0 is starved or blocked.
    #[serde(default)]
    pub running: f64,
}

/// A line: its stages in Manifold's tick order (downstream first), its stores, its Create belts, and its clock.
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
pub struct Line {
    pub id: String,
    pub time: i64,
    pub stages: Vec<Stage>,
    pub stores: Vec<Store>,
    /// Absent in a line handed over before belts were modelled: none.
    #[serde(default)]
    pub belts: Vec<Belt>,
}

/// Whether a measured stage may replay at all (`LineReplay.adaptable`): it must give something, and matter never comes
/// from nothing: a stage giving whole goods must take something (a miner takes the ground's energy or its node).
pub fn adaptable(stage: &Stage, stores: &[Store]) -> bool {
    let gives = stage.gives.iter().any(|f| f.per_tick > 0.0);
    let gives_whole = stage.gives.iter().any(|f| f.per_tick > 0.0 && stores.get(f.store).is_some_and(|s| s.whole));
    let takes = stage.takes.iter().any(|f| f.per_tick > 0.0);
    gives && (takes || !gives_whole)
}

impl Line {
    /// Checks every flow names a store, sizes each stage's fractions, and keeps only stages that may replay.
    pub fn check(&mut self) -> Result<(), String> {
        let n = self.stores.len();
        for st in &mut self.stages {
            if st.takes.iter().chain(&st.gives).any(|f| f.store >= n || !f.per_tick.is_finite() || f.per_tick < 0.0) {
                return Err(format!("stage {} names a store the line doesn't have", st.id));
            }
            if let Some(craft) = &st.craft {
                craft.check(st, &self.stores)?;
            }
            st.stock.resize(st.takes.len(), 0.0);
            st.credit.resize(st.gives.len(), 0.0);
        }
        self.belts.iter().try_for_each(|b| b.check(&self.stores))
    }

    /// One step of `dt` ticks: every belt moves and hands on its stacks, then every stage runs, in order.
    pub fn step(&mut self, dt: i64) {
        if dt <= 0 { return; }
        // Within a discrete line, a boundary may coincide with a belt arrival,
        // power outage or the release of a blocked slot. Retain this order in
        // a partial step. Pure rate lines keep their original measured clock.
        let ticks = if self.stages.iter().any(|s| s.craft.is_some()) { 1 } else { dt };
        for st in &mut self.stages { st.running = 0.0; }
        for _ in 0..dt / ticks {
            for belt in &mut self.belts { belt.step(&mut self.stores, ticks); }
            for st in &mut self.stages {
                st.running += if let Some(c) = &mut st.craft {
                    let power = st.takes.get(c.bill.consumes.len());
                    i32::from(c.tick(power, &mut self.stores)) as f64
                } else if adaptable(st, &self.stores) {
                    replay(st, &mut self.stores, ticks)
                } else { 0.0 };
            }
        }
        for st in &mut self.stages { st.running /= dt as f64; }
        self.time += dt;
    }

    /// Runs the line on to `to`, a step at a time, the last one short.
    pub fn advance(&mut self, to: i64) {
        while self.time < to {
            self.step((to - self.time).min(STEP_TICKS));
        }
    }
}

/// `LineReplay.step` against the line's stores; returns the ticks the stage ran.
fn replay(st: &mut Stage, stores: &mut [Store], dt: i64) -> f64 {
    let mut run = dt.max(0) as f64;
    for (k, f) in st.takes.iter().enumerate() {
        if f.per_tick > 0.0 {
            run = run.min((st.stock[k] + stores[f.store].amount.max(0.0)) / f.per_tick);
        }
    }
    for (k, f) in st.gives.iter().enumerate() {
        if f.per_tick > 0.0 {
            let s = &stores[f.store];
            run = run.min((s.capacity - s.amount - st.credit[k]).max(0.0) / f.per_tick);
        }
    }
    if run <= 0.0 {
        return 0.0;
    }
    for (k, f) in st.takes.iter().enumerate() {
        if f.per_tick <= 0.0 {
            continue;
        }
        let s = &mut stores[f.store];
        let need = f.per_tick * run;
        let pull = if s.whole { (need - st.stock[k] - EPSILON).ceil() } else { need };
        let pull = pull.clamp(0.0, s.amount.max(0.0));
        s.amount -= pull;
        st.stock[k] = if s.whole { (st.stock[k] + pull - need).max(0.0) } else { 0.0 };
    }
    for (k, f) in st.gives.iter().enumerate() {
        if f.per_tick <= 0.0 {
            continue;
        }
        let s = &mut stores[f.store];
        let made = st.credit[k] + f.per_tick * run;
        let out = if s.whole { (made + EPSILON).floor() } else { made };
        s.amount += out;
        st.credit[k] = if s.whole { (made - out).max(0.0) } else { 0.0 };
    }
    run
}

#[cfg(test)]
#[path = "factory_tests.rs"]
mod tests;
