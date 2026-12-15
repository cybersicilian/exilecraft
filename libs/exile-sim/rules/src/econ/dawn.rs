//! The town day on the economy's dawn (#2324): what the game says of a town and its people for the day
//! ([`Census`], [`Home`]), the day itself for every town of a world with no body loaded ([`run`]: needs, safety, coming
//! of age, the migrant pick, the tier, then the moves), and the moves the game has still to read ([`note`],
//! [`bedrooms`]). The database keeps the rows and calls these; the game keeps the bodies, and who arrives (it knows
//! the specialists' conditions and spawns the newcomer), so a database day brings nobody new.
//!
//! Who owns what once the database has seen a person ([`keep`]): their five needs and whether the bedroom is their
//! own are the database's, settled here each dawn; the rest of a [`Home`] and the whole [`Census`] are the game's,
//! which counts the rooms, the guards and what other mods add to a mood.

use super::town::{self, Meal, Move, Needs, Resident, Tier, Town};
use serde::{Deserialize, Serialize};
use std::collections::BTreeSet;

/// What the game says of a town for its day (Commons `EconomyView`, a town's `census`).
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Census {
    /// Days the town has stepped.
    pub day: i64,
    pub free_bedrooms: i32,
    pub safety: f64,
    pub guards: i32,
    pub posts_manned: i32,
    pub community: f64,
    /// What the rooms add to safety and community (Commons `RoomVerbs`).
    pub room_safety: f64,
    pub room_community: f64,
    /// A day's tools in the market, or a tool shed that lends them.
    pub tools: bool,
    /// How many foods the town's last meal had, and the share of it that was cooked meals; how fed is the database's.
    pub variety: i32,
    pub meal_share: f64,
}

impl Default for Census {
    fn default() -> Self {
        Census {
            day: 0,
            free_bedrooms: 0,
            safety: town::SAFETY_BASE,
            guards: 0,
            posts_manned: 0,
            community: 50.0,
            room_safety: 0.0,
            room_community: 0.0,
            tools: true,
            variety: 0,
            meal_share: 0.0,
        }
    }
}

/// What the game says of a person for the town's day (Commons `EconomyView`, a person's `home`).
#[derive(Clone, Debug, PartialEq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Home {
    pub needs: Needs,
    pub housed: bool,
    pub home_value: f64,
    /// The town day they are grown.
    pub grown_on: i64,
    pub owns_bedroom: bool,
    /// A trade or a specialist's calling, whether or not the database works it (#2467).
    pub working: bool,
    /// A specialist or a founder: they stay.
    pub keeps_role: bool,
    /// Someone answers for them: the clock does not move them on, and neither does the database. The game sends it
    /// false for everyone now (Ian, 2026-12-13: the database may move people Legends knows too); it is kept for a
    /// mod that must hold someone.
    pub stays: bool,
}

impl Default for Home {
    fn default() -> Self {
        Home {
            needs: Needs::default(),
            housed: true,
            home_value: 50.0,
            grown_on: 0,
            owns_bedroom: true,
            working: false,
            keeps_role: false,
            stays: false,
        }
    }
}

impl Home {
    pub fn resident(&self, id: &str) -> Resident {
        Resident {
            id: id.to_string(),
            needs: self.needs.clone(),
            housed: self.housed,
            home_value: self.home_value,
            grown_on: self.grown_on,
            owns_bedroom: self.owns_bedroom,
            working: self.working,
            trade: None,
            keeps_role: self.keeps_role,
        }
    }

    /// The home after a day: what the day changed of the resident, the rest as it was.
    pub fn after(&self, r: &Resident) -> Home {
        Home { needs: r.needs.clone(), housed: r.housed, home_value: r.home_value, owns_bedroom: r.owns_bedroom, ..self.clone() }
    }
}

/// A push for someone the database knows: their five needs and their bedroom stay the database's; the modifier, the
/// weights and everything else are the game's.
pub fn keep(known: &Home, pushed: &Home) -> Home {
    let needs = Needs { modifier: pushed.needs.modifier, weights: pushed.needs.weights, ..known.needs.clone() };
    Home { needs, owns_bedroom: known.owns_bedroom, ..pushed.clone() }
}

/// A town for its day, from its row and its census.
pub fn town(id: &str, x: f64, z: f64, tier: Tier, features: Vec<String>, c: &Census, people: Vec<Resident>) -> Town {
    Town {
        id: id.to_string(),
        x,
        z,
        day: c.day,
        tier,
        features,
        people,
        free_bedrooms: c.free_bedrooms,
        safety: c.safety,
        guards: c.guards,
        posts_manned: c.posts_manned,
        community: c.community,
        room_safety: c.room_safety,
        room_community: c.room_community,
        tools: c.tools,
        fed: false,
        work_sites: vec![],
    }
}

/// The census after a day: the day count, the bedrooms and the safety are what the day left; the rest as it was.
pub fn census(c: &Census, t: &Town) -> Census {
    Census { day: t.day, free_bedrooms: t.free_bedrooms, safety: t.safety, ..c.clone() }
}

/// A tier by the name the game sends ("hamlet"), any case; a hamlet when it is none of them.
pub fn tier(name: &str) -> Tier {
    match name.to_ascii_lowercase().as_str() {
        "village" => Tier::Village,
        "town" => Tier::Town,
        "city" => Tier::City,
        _ => Tier::Hamlet,
    }
}

pub fn tier_name(t: Tier) -> &'static str {
    match t {
        Tier::Hamlet => "hamlet",
        Tier::Village => "village",
        Tier::Town => "town",
        Tier::City => "city",
    }
}

/// One town's day with nobody arriving ([`town::day`] without its arrival): the migrant it picked, if any.
pub fn settle(t: &mut Town, meal: Meal, stays: &BTreeSet<String>) -> Option<String> {
    t.day += 1;
    town::update_needs(t, meal);
    t.safety = town::settle_safety(t.safety);
    town::come_of_age(t);
    let migrant = town::pick_migrant(t, |p| stays.contains(&p.id)).map(str::to_string);
    let features: Vec<&str> = t.features.iter().map(String::as_str).collect();
    t.tier = Tier::of(t.people.len(), &features);
    migrant
}

/// Someone the day moved, and whether a bedroom of their own came free behind them.
#[derive(Clone, Debug, PartialEq, Eq, Serialize, Deserialize)]
pub struct Moved {
    pub person: String,
    pub from: String,
    pub to: String,
    pub freed: bool,
}

/// One dawn for the towns of one dimension: each town's day ([`settle`]), then the day's migrants move
/// ([`town::migrate_all`]) and both towns' tiers are read again. `meals` goes by town, as `towns`; `stays` names the
/// people someone answers for; `rail` pairs the ids of towns a working rail line joins station to station.
pub fn run(towns: &mut [Town], meals: &[Meal], stays: &BTreeSet<String>, rail: &[(String, String)]) -> Vec<Moved> {
    let mut migrants = Vec::new();
    for (i, t) in towns.iter_mut().enumerate() {
        let meal = meals.get(i).copied().unwrap_or(Meal { fed: 1.0, variety: 0, meal_share: 0.0 });
        if let Some(m) = settle(t, meal, stays) {
            migrants.push((i, m));
        }
    }
    let owned: BTreeSet<String> =
        towns.iter().flat_map(|t| t.people.iter().filter(|p| p.owns_bedroom).map(|p| p.id.clone())).collect();
    let moves: Vec<Move> = town::migrate_all(towns, &migrants, rail, |_, _| 0);
    if !moves.is_empty() {
        for t in towns.iter_mut() {
            let features: Vec<&str> = t.features.iter().map(String::as_str).collect();
            t.tier = Tier::of(t.people.len(), &features);
        }
    }
    moves.into_iter().map(|m| Moved { freed: owned.contains(&m.person), person: m.person, from: m.from, to: m.to }).collect()
}

/// Adds a day's move to the moves the game has not read yet. Someone who moves twice before the game looks is one
/// move from where the game last had them (the bedroom freed there stays freed); one who came back has not moved.
pub fn note(pending: &mut Vec<Moved>, m: Moved) {
    match pending.iter().position(|p| p.person == m.person) {
        Some(i) if pending[i].from == m.to => {
            pending.remove(i);
        }
        Some(i) => pending[i].to = m.to,
        None => pending.push(m),
    }
}

/// A town's free bedrooms as the game pushed them, with the moves it has not read yet: a mover's own room is free
/// where they left, and one is taken where they went.
pub fn bedrooms(pushed: i32, town: &str, pending: &[Moved]) -> i32 {
    let freed = pending.iter().filter(|m| m.from == town && m.freed).count() as i32;
    let taken = pending.iter().filter(|m| m.to == town).count() as i32;
    (pushed + freed - taken).max(0)
}

#[cfg(test)]
#[path = "dawn_tests.rs"]
mod tests;
