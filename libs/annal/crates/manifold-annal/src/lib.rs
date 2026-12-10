//! The factory coupling (U9, #3174): what a production line makes over a span reaches a market as a supply. The
//! line's output is its sinks' gain (stores of the good that no stage takes from): found exactly by the steady
//! state (F3, [`manifold_core::steady`]) when the line is small enough for decision 20's budget, else by stepping it
//! by events (F2) over the span. A world's markets take it through the slice's supply hook, so each year's supply is
//! an `economy.supplied` event naming the line and each price it moved cites it.
//!
//! The game side (the hand-over sending a line's sinks and the town it sells to, a Market Hall Post's output) is
//! Java and comes with the Minecraft adapter.
#![forbid(unsafe_code)]

use annal_slice::{Supply, SupplyHook};
use manifold_core::steady::{steady, SteadyError};
use manifold_core::Line;
use num_traits::ToPrimitive;
use std::collections::BTreeMap;

/// The most stages F3 solves for a line before stepping instead: about 40 ms on the 2026-12-10 measurement (25 stages
/// in 41 ms; 50 in 95 ms), under decision 20's 50 ms.
pub const F3_STAGES: usize = 24;

/// Stores of `good` that no stage takes from.
pub fn sinks(line: &Line, good: u32) -> Vec<usize> {
    (0..line.stores.len()).filter(|&i| line.stores[i].good == good && !line.stages.iter().any(|st| st.takes.iter().any(|f| f.store as usize == i))).collect()
}

/// Whole units of `good` the line puts in its sinks over `span` ticks from its present state, and whether F3 found
/// it (else it was stepped).
pub fn output(line: &Line, good: u32, span: u64) -> (u64, bool) {
    let sinks = sinks(line, good);
    match steady(line, span, F3_STAGES) {
        Ok(s) => {
            let gained: i128 = sinks.iter().map(|&i| s.change[i].floor().to_i128().unwrap_or(0)).sum();
            (gained.max(0) as u64, true)
        }
        Err(SteadyError::TooBig | SteadyError::Belts) | Err(SteadyError::Line(_)) => {
            let mut l = line.clone();
            let before: i64 = sinks.iter().map(|&i| l.stores[i].amount).sum();
            l.advance_by_events(l.time + span);
            let after: i64 = sinks.iter().map(|&i| l.stores[i].amount).sum();
            ((after - before).max(0) as u64, false)
        }
    }
}

/// A works: a line in a region, making one good for the region's market.
#[derive(Clone, Debug)]
pub struct Works {
    pub region: u32,
    /// The line's entity: the supply's source.
    pub entity: u64,
    pub good: u32,
    pub line: Line,
}

/// The supply hook for a world: each works sends its line's output over a year of `year_ticks` ticks, restocked
/// to the same state each year (its raw goods come in as they did when it was handed over), so the supply is a pure
/// function of the region and the year. Each line is solved once, here.
pub fn hook(works: Vec<Works>, year_ticks: u64) -> Box<SupplyHook> {
    let mut by_region: BTreeMap<u32, Vec<Supply>> = BTreeMap::new();
    for w in works {
        let (amount, _) = output(&w.line, w.good, year_ticks);
        by_region.entry(w.region).or_default().push(Supply { good: w.good, amount, source: w.entity });
    }
    Box::new(move |region, _year| by_region.get(&region).cloned().unwrap_or_default())
}
