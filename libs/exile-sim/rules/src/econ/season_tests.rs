//! The seasonal economy in the clock (docs/seasons.md § N1, N2; #2237, #2238).

use super::*;
use crate::econ::Kind;
use crate::econ::trade::{Good, Town};
use std::collections::BTreeMap;

const GRAIN: [f64; 12] = [0.0, 0.0, 0.0, 0.5, 0.5, 6.0, 3.0, 1.0, 1.0, 0.0, 0.0, 0.0];

fn good(id: &str, food: bool, spoil: f64, yields: &[f64]) -> Good {
    Good { id: id.into(), base: 3, per_head: 0.0, kind: Kind::Need, spoil, food, season_yield: yields.to_vec() }
}

fn person(id: &str, trade: &str) -> Person {
    Person {
        id: id.into(), trade: trade.into(), level: 1, child: false, offset: 0, purse: 0, mood: 60.0,
        appetite: BTreeMap::new(), task: Task::default(), phase: None, made: 0.0, wage: 0,
        needs_met: -1.0, wants_met: -1.0, fed: -1.0,
    }
}

fn town(month: Option<i32>, swing: f64, stock: &[(&str, f64)]) -> Town {
    Town {
        id: 0, people: 1, treasury: 0, stock: stock.iter().map(|(g, u)| (g.to_string(), *u)).collect(),
        makes: BTreeMap::new(), uses: BTreeMap::new(), month, swing, keeps: BTreeMap::new(),
        spoil_factors: BTreeMap::new(),
    }
}

fn world(t: Town, people: Vec<Person>) -> World {
    let mut recipes = BTreeMap::new();
    recipes.insert("farmer".into(), Recipe {
        product: "grain".into(), output: 3.0, stroke_ticks: 20, off_season: Some("timber".into()), ..Default::default()
    });
    recipes.insert("preserver".into(), Recipe {
        product: "stores".into(), output: 2.0, stroke_ticks: 20, surplus: true,
        inputs: BTreeMap::from([("meat".to_string(), 0.5)]), ..Default::default()
    });
    World {
        time: 0, price_level: 1.0, recipes, routes: vec![], caravans: vec![],
        places: vec![Place { town: t, people, spent: 0, alms: 0, wages: 0, tally: Default::default(), room_verbs: Default::default() }],
        goods: vec![good("grain", true, 0.0, &GRAIN), good("timber", false, 0.0, &[]), good("meat", true, 0.0, &[]),
            good("stores", true, 0.0, &[])],
    }
}

fn day_of(month: Option<i32>, swing: f64, trade: &str, stock: &[(&str, f64)]) -> World {
    let mut w = world(town(month, swing, stock), vec![person("a", trade)]);
    advance(&mut w, DAY_TICKS);
    w
}

#[test]
fn grain_comes_in_at_reaping() {
    let made = |month| day_of(month, 1.0, "farmer", &[]).places[0].people[0].made;
    let (reaping, even) = (made(Some(5)), made(None));
    assert!(even > 1.0, "the even year makes a day's output, got {even}");
    assert!((reaping / even - 6.0).abs() < 0.5, "Reaping yields six times: {reaping} against {even}");
}

#[test]
fn farmers_fell_timber_in_winter() {
    let w = day_of(Some(10), 1.0, "farmer", &[]);
    assert_eq!(w.places[0].town.stock("grain"), 0.0);
    assert!(w.places[0].town.stock("timber") > 1.0, "the winter's work is felling");
}

#[test]
fn the_equator_has_an_even_year() {
    let w = day_of(Some(10), 0.0, "farmer", &[]);
    assert!(w.places[0].town.stock("grain") > 1.0, "no winter at the equator");
    assert_eq!(w.places[0].town.stock("timber"), 0.0);
}

#[test]
fn the_preserver_works_only_the_surplus() {
    let mut w = world(town(None, 1.0, &[("meat", 10.0)]), vec![person("a", "preserver")]);
    w.places[0].town.uses.insert("meat".into(), 1.0); // the town goes through a unit a day: it keeps four
    advance(&mut w, DAY_TICKS);
    let t = &w.places[0].town;
    assert!(t.stock("stores") > 0.0, "the surplus is salted");
    assert!(t.stock("meat") >= 4.0 - 1e-9, "the town's own four days are kept, got {}", t.stock("meat"));
}

#[test]
fn stores_are_eaten_last() {
    let mut w = world(town(None, 1.0, &[("grain", 0.5), ("stores", 3.0)]), vec![person("a", "")]);
    advance(&mut w, DAY_TICKS);
    let t = &w.places[0].town;
    assert_eq!(t.stock("grain"), 0.0, "the fresh first");
    assert!((t.stock("stores") - 2.5).abs() < 1e-9, "then half a unit of stores, got {}", t.stock("stores"));
}

#[test]
fn winter_keeps_food_longer() {
    let spoil = |month: Option<i32>| -> f64 {
        let mut t = town(month, 1.0, &[("meat", 100.0)]);
        t.harvest(&[good("meat", true, 0.1, &[])]);
        100.0 - t.stock("meat")
    };
    assert!((spoil(Some(4)) - 10.0).abs() < 1e-9);
    assert!((spoil(Some(10)) - 5.0).abs() < 1e-9);
}
