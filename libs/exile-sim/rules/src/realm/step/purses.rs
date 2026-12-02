//! Each town's purse over one season: its frozen treasury less every draw made on it so far. Credits are not spendable
//! until the next season: coins only move, and never twice.

use crate::realm::event::Event;
use crate::realm::ids::TownId;
use crate::realm::world::TownView;
use std::collections::BTreeMap;

#[derive(Default)]
pub struct Purses {
    drawn: BTreeMap<TownId, i64>,
}

impl Purses {
    /// What the town can still pay this season.
    pub fn left(&self, t: &TownView) -> i64 {
        (t.treasury_copper - self.drawn.get(&t.id).copied().unwrap_or(0)).max(0)
    }

    /// Records the draw an event makes, if it moves coin out of a town.
    pub fn record(&mut self, e: &Event) {
        let (from, copper) = match e {
            Event::TitheMoved { from_town, copper, .. } => (Some(from_town), *copper),
            Event::SiegeSettled { town, loot_to: Some(_), loot_copper, .. } => (Some(town), *loot_copper),
            Event::PeaceMade { tribute_from, tribute_copper, .. } => (tribute_from.as_ref(), *tribute_copper),
            _ => (None, 0),
        };
        if let Some(town) = from.filter(|_| copper > 0) {
            *self.drawn.entry(*town).or_default() += copper;
        }
    }
}
