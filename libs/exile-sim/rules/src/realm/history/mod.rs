//! Deep history: the live world turn's own rules, four turns a year, with [`towns`] standing in for the game's towns
//! between turns. Same seed, same history. A world runs it from year −300 to −60 (960 turns), then a Starfall shock, then
//! the Founding Record's last 60 years.

mod de_jure_map;
pub mod genesis;
pub mod shocks;
pub mod towns;

use super::calc::geo::Geo;
use super::config::TurnConfig;
use super::event::RealmEvent;
use super::model::RealmState;
use super::turn;
use super::world::WorldView;

/// One season of the deep past, in place: the turn, then the towns after it.
pub fn season(s: &mut RealmState, w: &mut WorldView, c: &TurnConfig, geo: &Geo) -> Vec<RealmEvent> {
    let turn = s.turn;
    let events = turn::advance(s, w, c, geo);
    *w = towns::advance(w, turn, &events, s, c, geo);
    events
}

/// `years` of it, in place. `sink` sees every season's events and the state and world after it.
pub fn run(
    s: &mut RealmState,
    w: &mut WorldView,
    c: &TurnConfig,
    years: i32,
    mut sink: impl FnMut(&[RealmEvent], &RealmState, &WorldView),
) {
    let geo = Geo::of(&w.lands);
    for _ in 0..years * 4 {
        let events = season(s, w, c, &geo);
        sink(&events, s, w);
    }
}
