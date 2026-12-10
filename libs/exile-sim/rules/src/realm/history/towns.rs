//! A stand-in for the game's towns between history turns: it applies the turn's town-facing events (tithes, loot,
//! tribute, the dead of sieges and raids, razings, new hamlets, last season's floods), grows towns toward their land's
//! capacity, rolls famines, takes the next season's plagues and floods from [`shocks`], and drifts town ties (kin realms
//! warm, enemies cool). Pure and seeded, like the turn itself.

use super::shocks::{self, STEP};
use crate::dice;
use crate::realm::calc::geo::Geo;
use crate::realm::config::TurnConfig;
use crate::realm::event::{Event, Outcome, RealmEvent};
use crate::realm::ids::{LandId, TownId};
use crate::realm::index::Index;
use crate::realm::model::RealmState;
use crate::realm::world::{ShockKind, TieView, TownRank, TownView, WorldView};
use std::collections::{BTreeMap, BTreeSet};

/// Share of a flooded town's people drowned or gone, and of its stores washed away, percent.
pub(crate) const FLOOD_DEAD: i32 = 10;
pub(crate) const FLOOD_LOSS: i64 = 25;

/// What a season's events did to the towns: here to the stand-ins, and through a seat to the economy's own towns
/// (`simcore::realm_towns::losses`, #2321).
#[derive(Default)]
pub(crate) struct Toll {
    pub(crate) money: BTreeMap<TownId, i64>,
    pub(crate) dead: BTreeMap<TownId, i32>,
    pub(crate) razed: BTreeSet<TownId>,
    founded: Vec<LandId>,
}

impl Toll {
    pub(crate) fn of(events: &[RealmEvent]) -> Toll {
        let mut t = Toll::default();
        for e in events {
            match &e.what {
                Event::TitheMoved { from_town, to_town, copper, .. } => t.pay(*from_town, Some(*to_town), *copper),
                Event::SiegeSettled { town, outcome, loot_copper, loot_to, dead, .. } => {
                    t.pay(*town, *loot_to, *loot_copper);
                    t.fell(*town, *dead, *outcome == Outcome::Razed);
                }
                Event::PeaceMade { tribute_from: Some(from), tribute_to, tribute_copper, .. } => {
                    t.pay(*from, *tribute_to, *tribute_copper);
                }
                Event::HamletFounded { land, .. } => t.founded.push(*land),
                Event::BeastRaided { town, dead, razed, .. } => t.fell(*town, *dead, *razed),
                _ => {}
            }
        }
        t
    }

    fn pay(&mut self, from: TownId, to: Option<TownId>, copper: i64) {
        if let Some(to) = to.filter(|_| copper > 0) {
            *self.money.entry(from).or_default() -= copper;
            *self.money.entry(to).or_default() += copper;
        }
    }

    fn fell(&mut self, town: TownId, dead: i32, razed: bool) {
        *self.dead.entry(town).or_default() += dead;
        if razed {
            self.razed.insert(town);
        }
    }
}

/// The towns a season later: `events` are what `turn` did, `next` the state after it.
pub fn advance(
    w: &WorldView,
    turn: i32,
    events: &[RealmEvent],
    next: &RealmState,
    c: &TurnConfig,
    geo: &Geo,
) -> WorldView {
    let toll = Toll::of(events);
    let mut people: BTreeMap<LandId, i32> = BTreeMap::new();
    for t in &w.towns {
        *people.entry(t.land).or_default() += t.population;
    }
    let mut towns = vec![];
    for t in w.towns.iter().filter(|t| !toll.razed.contains(&t.id)) {
        let mut pop = (t.population - toll.dead.get(&t.id).copied().unwrap_or(0)).max(1);
        let mut treasury = t.treasury_copper;
        if w.shocks.iter().any(|s| s.kind == ShockKind::Flood && s.covers(t.land)) {
            pop = (pop - pop * FLOOD_DEAD / 100).max(1);
            treasury -= treasury * FLOOD_LOSS / 100;
        }
        let room = geo.land(t.land).capacity - people[&t.land];
        let roll = dice::roll(c.seed, turn, STEP, t.id.l(), 1);
        if room > 0 && roll < 0.35 {
            pop += if pop > 12 && roll < 0.1 { 2 } else { 1 };
        } else if room < 0 || roll > 0.985 {
            pop = (pop - 1).max(1);
        }
        treasury += toll.money.get(&t.id).copied().unwrap_or(0) + t.income_copper / 2;
        let fed = fed(c.seed, turn, t.land);
        towns.push(TownView { player: t.player, near_players: t.near_players, ..town(t.id, t.land, pop, treasury, fed) });
    }
    let first = w.towns.iter().map(|t| t.id.v).max().unwrap_or(0) + 1;
    let hamlet = |(id, land): (i32, &LandId)| town(TownId::new(id), *land, 4, 0, 950);
    towns.extend((first..).zip(&toll.founded).map(hamlet));
    let mut out = w.with_towns(towns, vec![]);
    out.ties = ties(&w.ties, &out, next, c, geo, turn);
    out.shocks = shocks::season(c.seed, turn, &w.lands);
    out
}

/// A town's ledger from its people: income, guards, walls and rank all follow population.
pub fn town(id: TownId, land: LandId, population: i32, treasury_copper: i64, fed_permille: i32) -> TownView {
    let rank = match population {
        30.. => TownRank::City,
        15.. => TownRank::Town,
        6.. => TownRank::Village,
        _ => TownRank::Hamlet,
    };
    TownView {
        id,
        land,
        rank,
        population,
        treasury_copper,
        income_copper: i64::from(population) * 40,
        fed_permille,
        mood_permille: (600 + (fed_permille - 800) / 2).clamp(200, 1000),
        guards: population / 6,
        walls: rank as i32,
        stock_days: if fed_permille >= 800 { 10 } else { 3 },
        player: false,
        near_players: false,
    }
}

fn fed(seed: i64, turn: i32, land: LandId) -> i32 {
    match dice::roll(seed, turn / 4, STEP, land.l(), 2) < 0.03 {
        true => 450,
        false => 950,
    }
}

/// Ties between towns on the same or neighbouring land drift toward kinship, enmity or a mild default.
pub(super) fn ties(
    old: &[TieView],
    w: &WorldView,
    s: &RealmState,
    c: &TurnConfig,
    geo: &Geo,
    turn: i32,
) -> Vec<TieView> {
    let ix = Index::new(s, w, geo, c);
    let old: BTreeMap<_, _> = old.iter().map(|t| ((t.a, t.b), t.standing)).collect();
    let mut out = BTreeMap::new();
    for a in &w.towns {
        for b in &w.towns {
            if a.id >= b.id || geo.hops(a.land, b.land) > 1 {
                continue;
            }
            let k = a.id.l() << 32 | b.id.l();
            let roll = |salt, spread: f64| (dice::roll(c.seed, turn, STEP, k, salt) * spread) as i32;
            let standing = old.get(&(a.id, b.id)).copied().unwrap_or_else(|| roll(4, 40.0) - 10);
            let target = match (ix.realm_house(a.land), ix.realm_house(b.land)) {
                (Some(ha), Some(hb)) if ha == hb => 50,
                (Some(ha), Some(hb)) if ix.at_war(ha, hb) => -60,
                (Some(ha), Some(hb)) if ix.culture_of(ha).hostile_to(ix.culture_of(hb)) => -45,
                (Some(ha), Some(hb)) if ix.allied(ha, hb) => 45,
                _ => 10,
            };
            let standing = (standing + (target - standing) / 10 + roll(5, 7.0) - 3).clamp(-100, 100);
            out.insert((a.id, b.id), TieView { a: a.id, b: b.id, standing });
        }
    }
    out.into_values().collect()
}
