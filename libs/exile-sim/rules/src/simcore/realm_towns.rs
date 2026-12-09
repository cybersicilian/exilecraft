//! The realm's towns from the economy's (#1845; docs/spacetime.md § The sim core, migration 1). The database already
//! runs every Commons town person by person (`econ::life`); a realm season used to turn on the history's stand-in
//! towns instead, so nothing that happened in a played town reached the realms. Now the game names which land each
//! of its towns stands in, and the core reads the towns' figures from the economy's own rows: per land, the economy's
//! towns replace the land's seat town (its largest), summed. Lands with no Commons town keep their stand-ins, which
//! go on growing and shrinking by the history's rules.

use crate::realm::history::towns;
use crate::realm::ids::{LandId, TownId};
use crate::realm::world::{TownView, WorldView};
use std::collections::BTreeMap;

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
/// with Commons towns and no realm town gets one. Other towns stay as they were.
pub fn overlay(view: &mut WorldView, held: &[Held]) {
    let mut lands: BTreeMap<LandId, Vec<&Held>> = BTreeMap::new();
    for h in held.iter().filter(|h| h.land != LandId::NONE && h.population > 0) {
        lands.entry(h.land).or_default().push(h);
    }
    let mut next = view.towns.iter().map(|t| t.id.v).max().unwrap_or(0) + 1;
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
    }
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

#[cfg(test)]
mod tests {
    use super::*;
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
}
