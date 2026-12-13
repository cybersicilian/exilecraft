//! The boundary between the game and the database, as data (docs/spacetime.md § The contract). The module publishes it
//! as the `sim_contract` row; the game reads it when it links and stands down a system whose contract it does not
//! speak, instead of failing call by call. Change [`CONTRACT`] whenever a reducer's arguments, a JSON shape the game
//! sends or reads, or a row the game reads changes in a way an older game cannot follow; adding a system, a table or
//! an optional field does not.

use super::calendar::Reckoning;
use super::clock::DAY_TICKS;
use serde::Serialize;

/// The contract's version. 1: the first module (#1755, #2127). 2: the sim core: one clock model, rows exact for
/// floating point, this registry. 3: the realm's seasons turn on the economy's clock (`realm_clock`, #2322): a game
/// that sets a clock reads its seasons back instead of sending `turn`, and a reopened save goes on, not back; a game
/// that sends its census (`inflation`) reads the price level back, stepped at the economy's dawn (#2323).
pub const CONTRACT: u32 = 3;
/// The oldest contract a game may still speak and be served.
pub const OLDEST: u32 = 1;

/// Who drives a system forward.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Serialize)]
#[serde(rename_all = "snake_case")]
pub enum Driver {
    /// The game calls a reducer for each step (the realm's seasons on the game's own towns).
    Game,
    /// The database's own schedule, on the world's clock ([`super::clock::Pace`]).
    Clock,
    /// Once, when the world is made, in scheduled slices.
    Genesis,
}

/// One system the database runs: what it is, who drives it, how often, and the rows and calls of its edge.
#[derive(Clone, Debug, Serialize)]
pub struct System {
    pub name: &'static str,
    pub driver: Driver,
    /// Its cadence in game ticks (0: each call).
    pub every: i64,
    /// The reducers the game calls.
    pub calls: &'static [&'static str],
    /// The tables or views the game reads back.
    pub reads: &'static [&'static str],
    /// The rules crate module that holds its rules.
    pub rules: &'static str,
}

/// Every system in the module, in the order the clock runs them.
pub const SYSTEMS: &[System] = &[
    System {
        name: "history", driver: Driver::Genesis, every: 0, calls: &["admit", "create_world"],
        reads: &["my_worlds", "my_ledgers", "my_seasons"], rules: "realm::history",
    },
    System {
        name: "realm", driver: Driver::Game, every: 0, calls: &["turn", "do_deed", "open", "look"],
        reads: &["my_ledgers", "my_seasons"], rules: "realm::turn",
    },
    System {
        name: "seasons", driver: Driver::Clock, every: Reckoning::FALL.season_days() * DAY_TICKS,
        calls: &["realm_clock"],
        reads: &["my_worlds", "my_seasons", "my_ledgers"], rules: "simcore::calendar",
    },
    System {
        name: "economy", driver: Driver::Clock, every: 100, calls: &["econ_push", "econ_beat", "econ_sync", "econ_forget", "econ_rekey"],
        reads: &["econ_world", "econ_town", "econ_market", "econ_person", "econ_caravan", "econ_price", "econ_gone", "econ_move"],
        rules: "econ::life",
    },
    System {
        name: "factory", driver: Driver::Clock, every: 100, calls: &["factory_hand", "factory_take"],
        reads: &["factory_line", "factory_store", "factory_stage", "factory_belt"], rules: "factory",
    },
    System {
        name: "story", driver: Driver::Game, every: 0,
        calls: &["story_plan", "story_told", "story_end", "story_reply", "story_pace"],
        reads: &["my_story_plans", "my_story_ties", "my_story_tensions"], rules: "story",
    },
];

/// The contract as the module publishes it.
#[derive(Serialize)]
pub struct Published {
    pub contract: u32,
    pub oldest: u32,
    pub systems: &'static [System],
}

pub fn published() -> Published {
    Published { contract: CONTRACT, oldest: OLDEST, systems: SYSTEMS }
}

/// Whether a game speaking contract `game` is served by this module, and why not.
pub fn serves(game: u32) -> Result<(), String> {
    if game < OLDEST {
        Err(format!("the game speaks contract {game}; this database serves {OLDEST} to {CONTRACT}: update the game"))
    } else if game > CONTRACT {
        Err(format!("the game speaks contract {game}; this database serves up to {CONTRACT}: update the database"))
    } else {
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_contract_serves_its_own_range_only() {
        assert!(serves(CONTRACT).is_ok());
        assert!(serves(OLDEST).is_ok());
        assert!(serves(CONTRACT + 1).unwrap_err().contains("update the database"));
        assert!(serves(0).unwrap_err().contains("update the game"));
    }

    #[test]
    fn every_system_is_named_once_and_says_where_its_rules_are() {
        let mut names: Vec<&str> = SYSTEMS.iter().map(|s| s.name).collect();
        names.sort();
        names.dedup();
        assert_eq!(names.len(), SYSTEMS.len());
        assert!(SYSTEMS.iter().all(|s| !s.rules.is_empty() && !s.calls.is_empty()));
        let json = serde_json::to_string(&published()).unwrap();
        assert!(json.contains("\"driver\":\"clock\""), "{json}");
    }
}
