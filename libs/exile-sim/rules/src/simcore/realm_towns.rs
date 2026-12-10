//! The realm's towns from the economy's (#1845; docs/spacetime.md § The sim core, migration 1). The database already
//! runs every Commons town person by person (`econ::life`); a realm season used to turn on the history's stand-in
//! towns instead, so nothing that happened in a played town reached the realms. Now the game names which land each
//! of its towns stands in, and the core reads the towns' figures from the economy's own rows: per land, the economy's
//! towns replace the land's seat town (its largest), summed. Lands with no Commons town keep their stand-ins, which
//! go on growing and shrinking by the history's rules.
//!
//! The other way (#2321; Ian, 2026-12-05: "yes, fully"): what the season did to a seat (its dead in a siege fought
//! off-screen or a beast raid, a flood, coin paid out or taken in, a sack) falls on the economy's towns in that land
//! ([`losses`], [`share`], [`pick`]), so realm losses reach played towns like any other and the next season's overlay
//! carries them.

use crate::dice;
use crate::realm::event::{Event, RealmEvent};
use crate::realm::history::towns::{self, FLOOD_DEAD, FLOOD_LOSS, Toll};
use crate::realm::ids::{LandId, TownId};
use crate::realm::world::{Shock, ShockKind, TownView, WorldView};
use std::collections::{BTreeMap, BTreeSet};

/// One Commons town as the economy has it, and the land it stands in.
#[derive(Clone, Debug, PartialEq)]
pub struct Held {
    pub land: LandId,
    pub population: i32,
    /// Coin in its treasury, in copper.
    pub treasury: i64,
    /// Share of its people fed at their last market hour, 0 to 1; negative while not yet known.
    pub fed: f64,
    /// Its mood, 0 to 100.
    pub mood: f64,
    /// Days its food stores would feed its people.
    pub stock_days: f64,
    /// A player is near: a siege here is fought on-screen.
    pub near_players: bool,
}

/// Days of food past which more makes no difference to a siege (`calc::power` reads up to 8).
const MOST_DAYS: f64 = 60.0;

/// Puts the economy's towns into the realm's world: each land's seat town takes its towns' figures, summed; a land
/// with Commons towns and no realm town gets one. Other towns stay as they were. Returns each such land's seat.
pub fn overlay(view: &mut WorldView, held: &[Held]) -> BTreeMap<LandId, TownId> {
    let mut lands: BTreeMap<LandId, Vec<&Held>> = BTreeMap::new();
    for h in held.iter().filter(|h| h.land != LandId::NONE && h.population > 0) {
        lands.entry(h.land).or_default().push(h);
    }
    let mut next = view.towns.iter().map(|t| t.id.v).max().unwrap_or(0) + 1;
    let mut seats = BTreeMap::new();
    for (land, here) in lands {
        let seat = view.towns.iter().enumerate().filter(|(_, t)| t.land == land)
            .max_by_key(|(_, t)| (t.population, std::cmp::Reverse(t.id.v))).map(|(i, _)| i);
        let was = seat.map(|i| view.towns[i].clone());
        let id = was.as_ref().map_or_else(|| { next += 1; TownId::new(next - 1) }, |t| t.id);
        let town = merged(id, land, &here, was.as_ref());
        match seat {
            Some(i) => view.towns[i] = town,
            None => view.towns.push(town),
        }
        seats.insert(land, id);
    }
    seats
}

/// One realm town from the Commons towns in a land: rank, guards, walls and income follow its people as the history's
/// towns do; treasury, fed, mood and stores are the economy's.
fn merged(id: TownId, land: LandId, here: &[&Held], was: Option<&TownView>) -> TownView {
    let population: i32 = here.iter().map(|h| h.population).sum();
    let weight = |f: &dyn Fn(&Held) -> f64| -> f64 {
        here.iter().map(|h| f(h) * f64::from(h.population)).sum::<f64>() / f64::from(population.max(1))
    };
    let known: Vec<&&Held> = here.iter().filter(|h| h.fed >= 0.0).collect();
    let fed = if known.is_empty() {
        was.map_or(950, |t| t.fed_permille)
    } else {
        let people: i32 = known.iter().map(|h| h.population).sum();
        let share = known.iter().map(|h| h.fed * f64::from(h.population)).sum::<f64>() / f64::from(people.max(1));
        permille(share)
    };
    let base = towns::town(id, land, population, here.iter().map(|h| h.treasury).sum(), fed);
    TownView {
        mood_permille: permille(weight(&|h| h.mood) / 100.0),
        stock_days: weight(&|h| h.stock_days.clamp(0.0, MOST_DAYS)).round() as i32,
        near_players: here.iter().any(|h| h.near_players),
        player: was.is_some_and(|t| t.player),
        ..base
    }
}

fn permille(share: f64) -> i32 {
    (share.clamp(0.0, 1.0) * 1000.0).round() as i32
}

/// The dice's step for who of a town dies ([`pick`]).
const STEP: i32 = 41;

/// What a season did to one land's economy towns, through its seat: the history's toll on any town
/// (`history::towns`).
#[derive(Clone, Debug, PartialEq)]
pub struct Loss {
    pub land: LandId,
    /// Killed in a siege fought off-screen or a beast raid; a siege fought on-screen lost its dead in play.
    pub dead: i32,
    /// Coin moved by tithes, loot and tribute: out (negative) or in.
    pub copper: i64,
    /// A flood covered the land this season.
    pub flooded: bool,
    /// Sacked to the ground. A played town still stands, but its treasury and stores are taken.
    pub razed: bool,
    /// How its dead died, as a census says it.
    pub how: &'static str,
}

/// The season's losses on the lands whose seats are economy towns ([`overlay`]'s `seats`): `events` are the season's,
/// `shocks` the ones that fell on it (the view's before the season), `fought` the towns whose sieges were fought
/// on-screen. Lands the season left alone are left out.
pub fn losses(
    seats: &BTreeMap<LandId, TownId>,
    events: &[RealmEvent],
    shocks: &[Shock],
    fought: &BTreeSet<TownId>,
) -> Vec<Loss> {
    let toll = Toll::of(events);
    let mut out = vec![];
    for (&land, &seat) in seats {
        let on_screen: i32 = events.iter().map(|e| match &e.what {
            Event::SiegeSettled { town, dead, .. } if *town == seat && fought.contains(town) => *dead,
            _ => 0,
        }).sum();
        let loss = Loss {
            land,
            dead: (toll.dead.get(&seat).copied().unwrap_or(0) - on_screen).max(0),
            copper: toll.money.get(&seat).copied().unwrap_or(0),
            flooded: shocks.iter().any(|s| s.kind == ShockKind::Flood && s.covers(land)),
            razed: toll.razed.contains(&seat),
            how: how(events, seat),
        };
        if loss.dead > 0 || loss.copper != 0 || loss.flooded || loss.razed {
            out.push(loss);
        }
    }
    out
}

fn how(events: &[RealmEvent], seat: TownId) -> &'static str {
    let mut how = "drowned";
    for e in events {
        match &e.what {
            Event::SiegeSettled { town, .. } if *town == seat => return "in a siege",
            Event::BeastRaided { town, .. } if *town == seat => how = "in a beast raid",
            _ => {}
        }
    }
    how
}

/// One economy town as its rows stand, in a land that took a loss.
#[derive(Clone, Debug, PartialEq)]
pub struct Standing {
    pub town: String,
    pub people: i32,
    pub treasury: i64,
}

/// One economy town's part of its land's loss.
#[derive(Clone, Debug, PartialEq)]
pub struct Hit {
    pub town: String,
    /// How many of its people die ([`pick`] says who).
    pub dead: i32,
    /// Its treasury's change; never past empty.
    pub copper: i64,
    /// Share of its stores left: 1 untouched, less after a flood, none after a sack.
    pub stores_kept: f64,
}

/// Shares a land's loss over its economy towns as the history takes it from a town (`history::towns::advance`): the
/// dead by head, one left in each town at least; a flood then takes `FLOOD_DEAD`% of who is left and `FLOOD_LOSS`% of
/// each treasury and its stores; the coin moves by head, no treasury paying past empty; a sack takes all the coin
/// and stores left. One hit for each town, in `towns`' order.
pub fn share(loss: &Loss, towns: &[Standing]) -> Vec<Hit> {
    let heads: Vec<i64> = towns.iter().map(|t| i64::from(t.people.max(0))).collect();
    let dead = by_head(i64::from(loss.dead), &heads);
    let coin = by_head(loss.copper, &heads);
    let kept = if loss.razed { 0.0 } else if loss.flooded { 1.0 - FLOOD_LOSS as f64 / 100.0 } else { 1.0 };
    towns.iter().enumerate().map(|(i, t)| {
        let alive = t.people.max(0);
        let mut died = (dead[i] as i32).min((alive - 1).max(0));
        let mut treasury = t.treasury.max(0);
        if loss.flooded {
            died += (alive - died) * FLOOD_DEAD / 100;
            treasury -= treasury * FLOOD_LOSS / 100;
        }
        treasury = if loss.razed { 0 } else { (treasury + coin[i]).max(0) };
        Hit { town: t.town.clone(), dead: died, copper: treasury - t.treasury, stores_kept: kept }
    }).collect()
}

/// `total` split over `weights` in proportion, in whole units that sum to it (largest remainder, earlier first on a
/// tie); all of it on the first when nothing weighs.
fn by_head(total: i64, weights: &[i64]) -> Vec<i64> {
    let sum: i64 = weights.iter().sum();
    let mut parts = vec![0; weights.len()];
    if parts.is_empty() {
        return parts;
    }
    if sum <= 0 {
        parts[0] = total;
        return parts;
    }
    let n = total.abs();
    for (p, w) in parts.iter_mut().zip(weights) {
        *p = n * w / sum;
    }
    let mut order: Vec<usize> = (0..weights.len()).collect();
    order.sort_by_key(|&i| (std::cmp::Reverse(n * weights[i] % sum), i));
    let short = (n - parts.iter().sum::<i64>()) as usize;
    for &i in order.iter().take(short) {
        parts[i] += 1;
    }
    parts.into_iter().map(|p| p * total.signum()).collect()
}

/// Who of a town's people die: `n` of them by the dice, the same for the same people, season and `salt` (the town).
pub fn pick(people: &[String], n: usize, seed: i64, turn: i32, salt: i32) -> Vec<String> {
    let mut sorted: Vec<&String> = people.iter().collect();
    sorted.sort();
    let mut rolled: Vec<(u64, &String)> = sorted.into_iter().enumerate()
        .map(|(i, p)| (dice::roll(seed, turn, STEP, i as i64, salt).to_bits(), p))
        .collect();
    rolled.sort();
    rolled.into_iter().take(n).map(|(_, p)| p.clone()).collect()
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::realm::event::{Head, Outcome};
    use crate::realm::ids::WarId;
    use crate::realm::world::TownRank;

    fn view() -> WorldView {
        let empty = serde_json::json!({"lands": [], "towns": [], "ties": [], "fought": [], "shocks": [], "orders": []});
        let mut v: WorldView = serde_json::from_value(empty).unwrap();
        v.towns = vec![
            towns::town(TownId::new(1), LandId::new(7), 10, 20_000, 950),
            towns::town(TownId::new(2), LandId::new(7), 4, 0, 950),
            towns::town(TownId::new(3), LandId::new(9), 23, 46_000, 950),
        ];
        v
    }

    fn held(land: i32, population: i32, treasury: i64, fed: f64, mood: f64) -> Held {
        Held { land: LandId::new(land), population, treasury, fed, mood, stock_days: 12.4, near_players: false }
    }

    #[test]
    fn a_lands_seat_takes_its_commons_towns_summed() {
        let mut v = view();
        overlay(&mut v, &[held(7, 12, 5_000, 0.5, 40.0), held(7, 24, 1_000, 1.0, 70.0)]);
        let seat = &v.towns[0];
        assert_eq!((seat.id, seat.population, seat.treasury_copper), (TownId::new(1), 36, 6_000));
        assert_eq!(seat.rank, TownRank::City);
        assert_eq!(seat.fed_permille, 833, "fed by head: (12 x 0.5 + 24 x 1) / 36");
        assert_eq!(seat.mood_permille, 600, "mood by head: (12 x 40 + 24 x 70) / 36 = 60");
        assert_eq!(seat.stock_days, 12);
        assert_eq!(v.towns[1], view().towns[1], "the land's lesser town is left alone");
        assert_eq!(v.towns[2], view().towns[2], "a land without Commons towns keeps its stand-in");
    }

    #[test]
    fn a_land_without_a_realm_town_gets_one_and_unknown_figures_keep_the_old() {
        let mut v = view();
        overlay(&mut v, &[held(11, 5, 300, -1.0, 55.0), held(9, 30, 0, -1.0, 50.0)]);
        let new = v.towns.last().unwrap();
        assert_eq!((new.id, new.land, new.population, new.fed_permille), (TownId::new(4), LandId::new(11), 5, 950));
        assert_eq!(v.towns[2].fed_permille, 950, "not yet known: the seat's own");
        assert_eq!(v.towns[2].population, 30);
    }

    #[test]
    fn towns_in_no_land_are_left_out() {
        let mut v = view();
        overlay(&mut v, &[held(-1, 5, 300, 1.0, 55.0), held(7, 0, 0, 1.0, 50.0)]);
        assert_eq!(v, view());
    }

    fn ev(what: Event) -> RealmEvent {
        let head = Head {
            id: 1, turn: 5, causes: vec![], at: LandId::new(7), figures: vec![], salience: 0, feature: None, site: None,
        };
        RealmEvent { what, head }
    }

    fn siege(town: i32, dead: i32, loot: i64) -> Event {
        Event::SiegeSettled {
            war: WarId::new(1), town: TownId::new(town), outcome: Outcome::Sacked, loot_copper: loot,
            loot_to: Some(TownId::new(3)), dead, score: 0, victor: None,
        }
    }

    fn standing(town: &str, people: i32, treasury: i64) -> Standing {
        Standing { town: town.into(), people, treasury }
    }

    #[test]
    fn a_sieged_economy_town_loses_people_and_coin_and_the_next_overlay_carries_it() {
        let before = [held(7, 12, 5_000, 1.0, 50.0), held(7, 24, 1_000, 1.0, 50.0)];
        let mut v = view();
        let seats = overlay(&mut v, &before);
        assert_eq!(seats, BTreeMap::from([(LandId::new(7), TownId::new(1))]));
        let lost = losses(&seats, &[ev(siege(1, 9, 1_200))], &[], &BTreeSet::new());
        let siege_loss = Loss { land: LandId::new(7), dead: 9, copper: -1_200, flooded: false, razed: false, how: "in a siege" };
        assert_eq!(lost, vec![siege_loss]);
        let hits = share(&lost[0], &[standing("a", 12, 5_000), standing("b", 24, 1_000)]);
        assert_eq!(hits.iter().map(|h| h.dead).collect::<Vec<_>>(), vec![3, 6], "the dead by head");
        assert_eq!(hits.iter().map(|h| h.copper).collect::<Vec<_>>(), vec![-400, -800], "the loot by head");
        assert!(hits.iter().all(|h| h.stores_kept == 1.0));
        let after: Vec<Held> = before.iter().zip(&hits)
            .map(|(h, x)| Held { population: h.population - x.dead, treasury: h.treasury + x.copper, ..h.clone() })
            .collect();
        let mut next = view();
        overlay(&mut next, &after);
        assert_eq!((next.towns[0].population, next.towns[0].treasury_copper), (27, 4_800), "the next season starts poorer");
    }

    #[test]
    fn a_siege_fought_on_screen_leaves_its_dead_to_play_and_floods_and_sacks_take_stores() {
        let seats = BTreeMap::from([(LandId::new(7), TownId::new(1))]);
        let flood = Shock { kind: ShockKind::Flood, lands: vec![LandId::new(7)], severity: 0 };
        let lost = losses(&seats, &[ev(siege(1, 9, 0))], &[flood], &BTreeSet::from([TownId::new(1)]));
        assert_eq!((lost[0].dead, lost[0].copper, lost[0].flooded), (0, 0, true));
        let hit = &share(&lost[0], &[standing("a", 30, 1_000)])[0];
        assert_eq!((hit.dead, hit.copper, hit.stores_kept), (3, -250, 0.75), "a tenth drowned, a quarter washed away");
        let sacked = Loss { razed: true, ..lost[0].clone() };
        let hit = &share(&sacked, &[standing("a", 30, 1_000)])[0];
        assert_eq!((hit.copper, hit.stores_kept), (-1_000, 0.0), "a sack takes it all; the town stands");
        assert!(losses(&seats, &[], &[], &BTreeSet::new()).is_empty(), "a quiet season takes nothing");
    }

    #[test]
    fn shares_are_whole_and_sum_to_the_loss_and_never_empty_a_town() {
        assert_eq!(by_head(10, &[1, 1, 1]), vec![4, 3, 3]);
        assert_eq!(by_head(-10, &[1, 1, 1]), vec![-4, -3, -3]);
        assert_eq!(by_head(5, &[0, 0]), vec![5, 0]);
        let raid = Loss { land: LandId::new(7), dead: 50, copper: -9_000, flooded: false, razed: false, how: "in a beast raid" };
        let hit = &share(&raid, &[standing("a", 4, 100)])[0];
        assert_eq!((hit.dead, hit.copper), (3, -100), "one left standing; no treasury below empty");
    }

    #[test]
    fn who_dies_is_the_dice_s_whatever_order_the_rows_come_in() {
        let people: Vec<String> = (0..10).map(|i| format!("p{i}")).collect();
        let mut reversed = people.clone();
        reversed.reverse();
        let dead = pick(&people, 3, 42, 5, 7);
        assert_eq!(dead.len(), 3);
        assert_eq!(dead, pick(&reversed, 3, 42, 5, 7));
        assert!(dead.iter().all(|d| people.contains(d)));
        assert_eq!(pick(&people, 20, 42, 5, 7).len(), 10);
    }
}
