//! The seasonal world turn: one pure function, snapshot in, events out. Steps run in fixed order, each reading the
//! state as the previous steps left it, frozen, so folding a season's events rebuilds its outcome by construction.

use super::calc::geo::Geo;
use super::config::TurnConfig;
use super::event::RealmEvent;
use super::index::Index;
use super::model::RealmState;
use super::step::{Ctx, Purses, Step, telling};
use super::world::WorldView;
use serde::{Deserialize, Serialize};

/// One season's outcome. `base.fold(events) == next` always holds.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TurnResult {
    pub base_turn: i32,
    pub config_hash: i64,
    pub next: RealmState,
    pub events: Vec<RealmEvent>,
}

/// One season, from a snapshot.
pub fn run(s: &RealmState, w: &WorldView, c: &TurnConfig) -> TurnResult {
    let mut next = s.clone();
    let events = advance(&mut next, w, c, &Geo::of(&w.lands));
    TurnResult { base_turn: s.turn, config_hash: c.hash(), next, events }
}

/// One season, in place, reusing a hop table built for this world's lands (the land never changes). The events are
/// what changed.
pub fn advance(s: &mut RealmState, w: &WorldView, c: &TurnConfig, geo: &Geo) -> Vec<RealmEvent> {
    let mut all: Vec<RealmEvent> = Vec::new();
    let mut purses = Purses::default();
    let mut next = i64::from(s.next_id);
    for step in Step::ALL {
        let ix = Index::new(s, w, geo, c);
        let mut x = Ctx::new(&ix, step, &all, next, &mut purses);
        step.run(&mut x);
        let (events, unused) = x.finish();
        next = unused;
        for e in &events {
            s.apply(e);
        }
        all.extend(events);
    }
    telling::budget(&Index::new(s, w, geo, c), &mut all);
    s.finish();
    all
}
