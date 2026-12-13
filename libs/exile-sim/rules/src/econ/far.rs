//! Off-screen trade between the realm's far towns (#1920, docs/economy.md § Off-screen): each season the records'
//! towns trade their surplus along the ties between neighbouring towns with [`trade::season`], under the realms' law
//! on the roads ([`law`], the twin of Java `TradeLaw`): free within a realm, between allies and across land no realm
//! holds; tolled by standing; shut by war or an embargo. A far famine then shows in prices and purses: the hungry
//! town's grain goes dear and its purse goes to its neighbours, unless an embargo keeps their grain out.
//!
//! It reads the records and changes nothing in them: the world turn and its golden histories stay as they are, as
//! with `TradeLaw`. Each far town's stores and purse are its own rows, kept from season to season (the module's
//! `realm_far`). The player's towns are not here: they trade in the economy's database (`life`). Pure and seeded.

use super::Kind;
use super::trade::{self, Good, Road, Season, Town};
use crate::dice;
use crate::realm::calc::geo::Geo;
use crate::realm::config::TurnConfig;
use crate::realm::ids::LandId;
use crate::realm::index::Index;
use crate::realm::model::{PactKind, RealmState};
use crate::realm::world::{TieView, TownView, WorldView};
use crate::simcore::calendar::Reckoning;
use serde::{Deserialize, Serialize};
use std::collections::{BTreeMap, BTreeSet};

/// Standing at or above which no toll is taken, at or below which a realm bars the other's goods, and the highest
/// toll in permille of the price (Java `TradeLaw`).
pub const FREE_AT: i32 = 60;
pub const EMBARGO_AT: i32 = -60;
pub const MOST: i64 = 250;

/// Days of trade in a season of the pack's reckoning.
pub const DAYS: u32 = Reckoning::FALL.season_days() as u32;

/// How fed a town is in a good season (`history::towns`): a famine's 450 makes about half the grain.
pub const FED: i32 = 950;

/// Units a road between two far towns carries a day, and the share lost on it per hop between their lands.
pub const CARGO: f64 = 8.0;
pub const LOSS: f64 = 0.03;

/// The dice's step for the far towns' land (distinct from the history's own steps).
const STEP: i32 = 43;

/// The law on one crossing: goods pass freely, for a toll (permille of the price), or not at all.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub enum Passage {
    Open,
    Tolled(i64),
    Closed,
}

/// The toll at a standing, permille of the price: 0 at [`FREE_AT`] and up, 120 at 0, [`MOST`] at most.
pub fn toll(standing: i32) -> i64 {
    (i64::from(FREE_AT - standing) * 2).clamp(0, MOST)
}

/// The law between two realms from how they stand: war shuts the border, an alliance opens it, standing at or below
/// [`EMBARGO_AT`] is an embargo, and otherwise the toll follows standing.
pub fn by_standing(standing: i32, war: bool, allied: bool) -> Passage {
    by_pacts(standing, war, allied, false, false)
}

/// The law with the realms' diplomacy in it (#1916, Java `TradeLaw.of`): after war and alliance, a realm shuts its
/// roads on the enemy of an ally at war (`embargo`), and a trade pact (`trade`) opens them where standing alone
/// would toll.
pub fn by_pacts(standing: i32, war: bool, allied: bool, embargo: bool, trade: bool) -> Passage {
    if war || !allied && (embargo || standing <= EMBARGO_AT) {
        return Passage::Closed;
    }
    match if allied || trade { 0 } else { toll(standing) } {
        0 => Passage::Open,
        t => Passage::Tolled(t),
    }
}

/// The law on goods carried between two lands (Java `TradeLaw.between`): the same both ways, since standing is.
pub fn law(ix: &Index, from: LandId, to: LandId) -> Passage {
    let (Some(a), Some(b)) = (ix.realm_house(from), ix.realm_house(to)) else { return Passage::Open };
    if a == b {
        return Passage::Open;
    }
    let (allied, trade) = (ix.allied(a, b), ix.pact(a, b, PactKind::Trade).is_some());
    by_pacts(ix.tie(a, b), ix.at_war(a, b), allied, ix.embargoed(a, b), trade)
}

/// The far towns' goods: grain, the staple their land grows and their people need, which keeps a while in store.
pub fn goods() -> Vec<Good> {
    vec![Good { id: "grain".into(), base: 4, per_head: 0.5, kind: Kind::Need, spoil: 0.02, food: false, season_yield: vec![] }]
}

/// How much more than its people eat a land grows in a good season, 0.85 to 1.35: some lands feed their neighbours.
pub fn fertility(seed: i64, land: LandId) -> f64 {
    0.85 + 0.5 * dice::roll(seed, 0, STEP, land.l(), 1)
}

/// The far towns' rows this season: each town's people from the records, its land's grain cut by a famine
/// (`fed_permille`), and last season's stores and purse when it stood then; a new town starts with its target in store
/// and its treasury as its purse. Razed towns drop out; the player's towns are the economy's.
pub fn rows(towns: &[TownView], kept: &[Town], seed: i64) -> Vec<Town> {
    let old: BTreeMap<i32, &Town> = kept.iter().map(|t| (t.id, t)).collect();
    let goods = goods();
    towns.iter().filter(|t| !t.player).map(|t| {
        let people = t.population.max(1);
        let makes: BTreeMap<String, f64> = goods.iter().map(|g| {
            let fed = f64::from(t.fed_permille.clamp(0, FED)) / f64::from(FED);
            (g.id.clone(), g.per_head * f64::from(people) * fertility(seed, t.land) * fed)
        }).collect();
        match old.get(&t.id.v) {
            Some(o) => Town { people, makes, ..(*o).clone() },
            None => {
                let fresh = Town {
                    id: t.id.v, people, treasury: t.treasury_copper.max(0), stock: BTreeMap::new(), makes,
                    uses: BTreeMap::new(), month: None, swing: 1.0, keeps: BTreeMap::new(), spoil_factors: BTreeMap::new(),
                };
                let stock = goods.iter().map(|g| (g.id.clone(), fresh.target(g))).collect();
                Town { stock, ..fresh }
            }
        }
    }).collect()
}

/// The road along one tie between two far towns, under the law between their lands.
pub fn road(a: &TownView, b: &TownView, law: Passage, hops: i32) -> Road {
    let toll_permille = match law {
        Passage::Tolled(t) => t,
        _ => 0,
    };
    Road {
        a: a.id.v, b: b.id.v, cargo_per_day: CARGO, loss: (LOSS * f64::from(hops.max(1))).min(1.0),
        open: law != Passage::Closed, toll_permille,
    }
}

/// The roads between far towns: one along each tie whose two towns both trade here.
pub fn roads(ties: &[TieView], towns: &[TownView], rows: &[Town], law: impl Fn(LandId, LandId) -> Passage,
             hops: impl Fn(LandId, LandId) -> i32) -> Vec<Road> {
    let trading: BTreeSet<i32> = rows.iter().map(|t| t.id).collect();
    let at: BTreeMap<i32, &TownView> = towns.iter().filter(|t| trading.contains(&t.id.v)).map(|t| (t.id.v, t)).collect();
    ties.iter().filter_map(|tie| {
        let (a, b) = (*at.get(&tie.a.v)?, *at.get(&tie.b.v)?);
        Some(road(a, b, law(a.land, b.land), hops(a.land, b.land)))
    }).collect()
}

/// One season of the far towns' trade on the records as they stand after the season's turn: `kept` is last season's
/// rows (none the first time). The rows a season later, and what went along the roads.
pub fn season(s: &RealmState, w: &WorldView, geo: &Geo, c: &TurnConfig, kept: &[Town]) -> (Vec<Town>, Season) {
    let ix = Index::new(s, w, geo, c);
    let mut towns = rows(&w.towns, kept, c.seed);
    let roads = roads(&w.ties, &w.towns, &towns, |a, b| law(&ix, a, b), |a, b| geo.hops(a, b));
    let traded = trade::season(&mut towns, &roads, &goods(), DAYS);
    (towns, traded)
}

/// Each far town's price of each good today, in copper: what a rumour of a far famine reports.
pub fn prices(towns: &[Town]) -> BTreeMap<i32, BTreeMap<String, i64>> {
    let goods = goods();
    towns.iter().map(|t| (t.id, goods.iter().map(|g| (g.id.clone(), t.price(g))).collect())).collect()
}

#[cfg(test)]
#[path = "far_tests.rs"]
mod tests;
