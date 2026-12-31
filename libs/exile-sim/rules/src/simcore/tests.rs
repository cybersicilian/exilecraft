//! Every system in the core held to the harness: the economy's townsfolk, factory lines and the realm's seasons.

use super::clock::{DAY_TICKS, Move, Pace};
use super::harness::{self, Stepper, rows_agree, splits_agree, repeatable, through_rows};
use crate::econ::Kind;
use crate::econ::life::{self, Person, Place, Portion, Recipe, Route, Task, World};
use crate::econ::trade::{Good, Road, Town};
use crate::factory::{Belt, Body, Drive, Flow, Lane, Line, Stage, Store};
use std::collections::BTreeMap;
use std::path::Path;

impl Stepper for World {
    fn time(&self) -> i64 {
        self.time
    }

    fn run_to(&mut self, to: i64) {
        life::advance(self, to);
    }
}

impl Stepper for Line {
    fn time(&self) -> i64 {
        self.time
    }

    fn run_to(&mut self, to: i64) {
        self.advance(to);
    }
}

/// Numbers with long fractions, as real stores, purses and moods carry: the ones a lossy row would change.
const ODD: f64 = 0.1 + 0.2;

fn good(id: &str, base: i64, kind: Kind, food: bool, spoil: f64) -> Good {
    Good { id: id.into(), base, per_head: 0.0, kind, spoil, food, season_yield: vec![] }
}

fn person(id: &str, trade: &str, purse: i64, mood: f64, offset: i32) -> Person {
    let appetite = [("ale".to_string(), Portion { per_day: 0.37 + ODD, kind: Kind::Want })].into_iter().collect();
    Person {
        id: id.into(), trade: trade.into(), level: 7, child: false, offset, purse, mood, appetite, task: Task::default(),
        phase: None, made: 0.0, wage: 0, needs_met: -1.0, wants_met: -1.0, fed: -1.0,
    }
}

fn town(id: i32, treasury: i64, stock: &[(&str, f64)]) -> Town {
    Town {
        id, people: 3, treasury, stock: stock.iter().map(|(g, u)| (g.to_string(), *u)).collect(), makes: BTreeMap::new(),
        uses: BTreeMap::new(), month: Some(3), swing: 0.83, keeps: BTreeMap::new(), spoil_factors: BTreeMap::new(),
    }
}

/// Two towns a road apart: farmers, a cook and a brewer, food that spoils, and caravans between them.
fn economy() -> World {
    let mut recipes = BTreeMap::new();
    let recipe = |product: &str, output: f64, inputs: &[(&str, f64)]| Recipe {
        product: product.into(), output, inputs: inputs.iter().map(|(g, u)| (g.to_string(), *u)).collect(),
        stroke_ticks: 20, acts: vec![], ..Default::default()
    };
    recipes.insert("farmer".into(), recipe("grain", 3.3, &[]));
    recipes.insert("cook".into(), recipe("meals", 2.7, &[("grain", 0.55)]));
    recipes.insert("brewer".into(), recipe("ale", 1.9, &[("grain", 0.35)]));
    let a = Place {
        town: town(0, 4_000, &[("grain", 12.0 + ODD), ("meals", 3.3)]),
        people: vec![person("a1", "farmer", 40, 61.5, 0), person("a2", "cook", 25, 58.3, 120), person("a3", "brewer", 9, 70.1, -80)],
        spent: 0, alms: 0, wages: 0, tally: Default::default(), room_verbs: Default::default(),
    };
    let b = Place {
        town: town(1, 900, &[("ale", 1.1), ("meals", ODD)]),
        people: vec![person("b1", "farmer", 3, 44.4, 33), person("b2", "", 70, 66.6, -12)],
        spent: 0, alms: 0, wages: 0, tally: Default::default(), room_verbs: Default::default(),
    };
    let road = Road { a: 0, b: 1, cargo_per_day: 6.5, loss: 0.05, open: true, toll_permille: 0 };
    World {
        time: 0, price_level: 1.0 + ODD / 10.0, recipes, places: vec![a, b],
        routes: vec![Route { road, length: 700.0, pace: 0.15, owed: [0, 0], terrain: 1.0, way: Default::default(), pass: false }], caravans: vec![],
        goods: vec![good("grain", 2, Kind::Need, true, 0.02), good("meals", 4, Kind::Need, true, 0.1), good("ale", 3, Kind::Want, false, 0.0)],
    }
}

fn store(id: &str, good: &str, amount: f64, capacity: f64, whole: bool) -> Store {
    Store { id: id.into(), good: good.into(), amount, capacity, whole }
}

fn stage(id: &str, takes: &[(usize, f64)], gives: &[(usize, f64)]) -> Stage {
    let flows = |v: &[(usize, f64)]| v.iter().map(|&(store, per_tick)| Flow { store, per_tick }).collect();
    Stage { id: id.into(), kind: "machine".into(), takes: flows(takes), gives: flows(gives), stock: vec![], credit: vec![], craft: None, running: 0.0 }
}

/// A burner, a miner and a smelter at rates with long fractions, so carried remainders are never round.
fn factory() -> Line {
    let mut l = Line {
        id: "l".into(), time: 0,
        stores: vec![
            store("fuel", "leaves", 150.0, 200.0, true),
            store("grid", "energy", ODD, 40_000.0, false),
            store("belt", "raw_iron", 0.0, 8.0, true),
            store("chest", "iron_ingot", 0.0, 1_000.0, true),
        ],
        stages: vec![
            stage("smelter", &[(2, 0.0233), (1, 101.7)], &[(3, 0.0233)]),
            stage("miner", &[(1, 199.3)], &[(2, 0.0471)]),
            stage("burner", &[(0, 0.0109)], &[(1, 403.1)]),
        ],
        belts: vec![],
    };
    l.check().unwrap();
    l
}

/// Uneven cuts: odd slice counts, one across a dawn, one across a market hour.
fn cuts() -> Vec<i64> {
    vec![100, 700, 9_100, 23_900, 24_100, 30_000, 47_900]
}

#[test]
fn rows_keep_every_float_exactly() {
    let mut x: u64 = 0x9E37_79B9_7F4A_7C15;
    for _ in 0..200_000 {
        x ^= x << 13;
        x ^= x >> 7;
        x ^= x << 17;
        let v = (x >> 11) as f64 / (1u64 << 53) as f64 * 10f64.powi((x & 15) as i32 - 6);
        let back: f64 = through_rows(&v);
        assert_eq!(back.to_bits(), v.to_bits(), "{v:e} came back as {back:e}");
    }
}

#[test]
fn the_economy_is_exact_over_any_cut_and_through_rows() {
    let w = economy();
    splits_agree(&w, &cuts(), 3 * DAY_TICKS).unwrap();
    rows_agree(&w, &cuts(), 3 * DAY_TICKS).unwrap();
    repeatable(&w, 3 * DAY_TICKS).unwrap();
}

#[test]
fn the_economy_actually_moves_in_the_test_world() {
    let mut w = economy();
    let before = harness::snapshot(&w);
    w.run_to(3 * DAY_TICKS);
    assert_ne!(before, harness::snapshot(&w));
    assert!(w.places.iter().flat_map(|p| &p.people).any(|p| p.made > 0.0 || p.wage > 0), "somebody worked");
}

#[test]
fn factory_lines_are_the_same_through_rows() {
    let l = factory();
    rows_agree(&l, &[7, 20, 133, 2_000, 2_001], 24_000).unwrap();
    repeatable(&l, 24_000).unwrap();
}

/// A line with graded belts (#2369, docs/plans/belt-power.md): a miner fills a hopper, a drive pulley's belt (Mk1, on
/// the wire at setpoint 11) carries the ore to the smelter, and a Lumen (Mk3, one mirror) carries the ingots to a vault
/// on a beam that runs out on the second day, so its cargo is lost mid-run. Speeds and draws have long fractions.
fn graded_belt_line() -> Line {
    let mut l = Line {
        id: "haul".into(), time: 0,
        stores: vec![
            store("fuel", "leaves", 2_000.0, 2_000.0, true),
            store("grid", "energy", ODD, 40_000.0, false),
            store("hopper", "raw_iron", 0.0, 64.0, true),
            store("smelter input", "raw_iron", 0.0, 8.0, true),
            store("chest", "iron_ingot", 0.0, 10_000.0, true),
            store("vault", "iron_ingot", 0.0, 10_000.0, true),
            store("beam", "laser", 97.3 * 30_011.0 + ODD, 1e9, false),
        ],
        stages: vec![
            stage("smelter", &[(3, 0.0233), (1, 101.7)], &[(4, 0.0233)]),
            stage("miner", &[(1, 199.3)], &[(2, 0.0471)]),
            stage("burner", &[(0, 0.0109)], &[(1, 503.1)]),
        ],
        belts: vec![
            Belt {
                id: "trunk".into(), length: 19, body: Some(Body::BrassLaced), drive: Drive::Wire { power: 1, draw: 37.7, setpoint: 11 },
                lanes: vec![Lane { from: 2, to: 3, stack: 7, carried: vec![] }], dark: 0,
            },
            Belt {
                id: "lens".into(), length: 23, body: None, drive: Drive::Lens { power: 6, draw: 97.3, hops: 1, reversed: false },
                lanes: vec![Lane { from: 4, to: 5, stack: 3, carried: vec![] }], dark: 0,
            },
        ],
    };
    l.check().unwrap();
    l
}

/// The belt spike's test (#2369): graded belts in a line nobody is near end the same over any cut on the clock's
/// slices, through rows at any cut, run twice, and as the module runs them: the game hands the line over and is off
/// for two real hours while the unattended clock runs it a move at a time, written to rows and read back each run.
#[test]
fn graded_belts_run_unattended_over_any_slice_cut_and_through_rows() {
    let pace = Pace::ECONOMY;
    let l = graded_belt_line();
    let slices: Vec<i64> = cuts().into_iter().map(|t| pace.align(t)).collect();
    splits_agree(&l, &slices, 3 * DAY_TICKS).unwrap();
    rows_agree(&l, &[7, 20, 133, 2_000, 2_001, 30_017], 3 * DAY_TICKS).unwrap();
    repeatable(&l, 3 * DAY_TICKS).unwrap();

    let mut stored = through_rows(&l);
    let mut at = 0;
    for minute in 1..=120 {
        if let Move::Run(to) = pace.next(at, pace.now(0, minute * 60_000)) {
            stored.run_to(to);
            stored = through_rows(&stored);
            at = to;
        }
    }
    assert_eq!(at, 120 * 60 * 20, "the clock kept time with nobody playing");
    let mut kept = l.clone();
    kept.run_to(at);
    assert_eq!(harness::snapshot(&kept), harness::snapshot(&stored));
    assert!(stored.belts[0].load() > 0, "the drive pulley's belt still carries ore");
    assert!(stored.stores[5].amount > 100.0, "the Lumen carried ingots while its beam lasted: {}", stored.stores[5].amount);
    assert_eq!(stored.stores[6].amount, 0.0, "its beam ran out");
    assert!(stored.belts[1].dark >= 40 && stored.belts[1].load() == 0, "and it went out, dropping what it carried");
    assert!(stored.stores[4].amount > 0.0, "the chest fills behind the dark lens");
}

/// A re-fit over a cut (#2392): on the second day the trunk's brass-laced body is re-fitted to steel mesh and its
/// pulley turned up to full, in memory and on a line read back from rows. The cargo stays, and from the re-fit on the
/// line is exact over any slice cut and through rows again.
#[test]
fn a_refit_belt_keeps_its_cargo_over_a_cut_and_through_rows() {
    let refit = |l: &mut Line| {
        l.belts[0].body = Some(Body::SteelMesh);
        l.belts[0].drive = Drive::Wire { power: 1, draw: 37.7, setpoint: 15 };
        l.check().unwrap();
    };
    let mut kept = graded_belt_line();
    kept.run_to(30_000);
    let mut stored = through_rows(&kept);
    let load = kept.belts[0].load();
    refit(&mut kept);
    refit(&mut stored);
    assert_eq!(kept.belts[0].load(), load, "fitted in place: the cargo stays");
    let slices: Vec<i64> = [30_100, 33_300, 47_900, 48_000, 60_000].into();
    splits_agree(&kept, &slices, 3 * DAY_TICKS).unwrap();
    rows_agree(&stored, &[30_007, 30_020, 41_133, 50_001], 3 * DAY_TICKS).unwrap();
    let mut slow = graded_belt_line();
    slow.run_to(3 * DAY_TICKS);
    kept.run_to(3 * DAY_TICKS);
    stored.run_to(3 * DAY_TICKS);
    assert_eq!(harness::snapshot(&kept), harness::snapshot(&stored));
    assert_ne!(harness::snapshot(&kept), harness::snapshot(&slow), "the re-fit changed how the line runs");
}

/// The realm's seasons as the module runs them: the records and towns written to rows after every season and read
/// back before the next, against a history kept in memory.
#[test]
fn realm_seasons_are_the_same_through_rows() {
    use crate::realm::calc::geo::Geo;
    use crate::realm::history;
    use crate::realm::world::WorldView;
    use std::sync::Arc;

    let (state, world, config) = plain_start();
    let (c, lands) = (&config, world.lands.clone());
    let geo = Geo::of(&lands);
    let (mut kept_s, mut kept_w) = (state.clone(), world.clone());
    let (mut row_s, mut row_w) = (state, world);
    for season in 0..24 {
        let a = history::season(&mut kept_s, &mut kept_w, c, &geo);
        let b = history::season(&mut row_s, &mut row_w, c, &geo);
        assert_eq!(harness::snapshot(&a), harness::snapshot(&b), "season {season}: events");
        row_s = through_rows(&row_s);
        let bare: WorldView = through_rows(&WorldView { lands: Arc::default(), ..row_w.clone() });
        row_w = WorldView { lands: lands.clone(), ..bare };
    }
    assert_eq!(harness::snapshot(&kept_s), harness::snapshot(&row_s));
    assert_eq!(kept_w, row_w);
}

/// A season turned as the module turns one on the economy's towns (#1845): a land's seat takes the economy's people,
/// the season runs, and the towns after it still hold them (give or take the season's growth and losses).
#[test]
fn a_realm_season_turns_on_the_economys_towns() {
    use super::realm_towns::{Held, overlay};
    use crate::realm::history;
    let (start_s, start_w, c) = plain_start();
    let geo = crate::realm::calc::geo::Geo::of(&start_w.lands);
    let land = start_w.towns[0].land;
    let (mut s, mut w) = (start_s, start_w);
    let held = [Held { land, population: 37, treasury: 123_456, fed: 0.4, mood: 31.0, stock_days: 2.0, near_players: false }];
    overlay(&mut w, &held);
    let events = history::season(&mut s, &mut w, &c, &geo);
    let seat = w.towns.iter().filter(|t| t.land == land).max_by_key(|t| t.population).unwrap();
    assert!((28..=40).contains(&seat.population), "the economy's 37 people, after the season: {}", seat.population);
    assert!(seat.treasury_copper > 100_000, "the economy's treasury, after the season: {}", seat.treasury_copper);
    assert!(!events.is_empty());
}

fn plain_start() -> (crate::realm::model::RealmState, crate::realm::world::WorldView, crate::realm::config::TurnConfig) {
    use std::io::{BufRead, BufReader};
    #[derive(serde::Deserialize)]
    struct Start {
        config: crate::realm::config::TurnConfig,
        state: crate::realm::model::RealmState,
        world: crate::realm::world::WorldView,
    }
    let path = Path::new(env!("CARGO_MANIFEST_DIR")).join("tests/fixtures/plain_40.jsonl.gz");
    let file = std::fs::File::open(path).unwrap();
    let first = BufReader::new(flate2::read::GzDecoder::new(file)).lines().next().unwrap().unwrap();
    let start: Start = serde_json::from_str(&first).unwrap();
    (start.state, start.world, start.config)
}

/// No rule calls maths whose bits differ between the host and Wasm, or anything that hides state.
#[test]
fn the_rules_use_only_portable_maths() {
    let mut found = vec![];
    let mut stack = vec![Path::new(env!("CARGO_MANIFEST_DIR")).join("src")];
    while let Some(dir) = stack.pop() {
        for entry in std::fs::read_dir(&dir).unwrap() {
            let path = entry.unwrap().path();
            if path.is_dir() {
                stack.push(path);
            } else if path.extension().is_some_and(|e| e == "rs") && !path.ends_with("simcore/harness.rs")
                && !path.to_string_lossy().ends_with("tests.rs")
            {
                let text = std::fs::read_to_string(&path).unwrap();
                found.extend(harness::unportable(&text).into_iter().map(|l| format!("{}: {l}", path.display())));
            }
        }
    }
    assert!(found.is_empty(), "unportable: {found:#?}");
}

#[test]
fn the_guard_sees_what_it_guards() {
    assert_eq!(harness::unportable("let y = x.exp();\n// x.ln() in a comment\nlet m: HashMap<_, _>;").len(), 2);
}

/// What one run of the economy's clock costs (one slice, every person): 40 towns of 25 people, a day of slices.
/// The database runs a slice every five seconds and every other world waits behind it, so it must stay small.
#[test]
fn a_slice_of_a_big_economy_is_cheap() {
    let base = economy();
    let mut w = World { places: vec![], routes: vec![], ..base.clone() };
    for t in 0..40 {
        let mut p = base.places[(t % 2) as usize].clone();
        p.town.id = t;
        p.people = (0..25).map(|i| {
            let q = &base.places[0].people[i % 3];
            Person { id: format!("{t}-{i}"), offset: (i as i32 * 37) % 400 - 200, ..q.clone() }
        }).collect();
        w.places.push(p);
        if t > 0 {
            let road = Road { a: t - 1, b: t, ..base.routes[0].road.clone() };
            w.routes.push(Route { road, ..base.routes[0].clone() });
        }
    }
    let started = std::time::Instant::now();
    w.run_to(DAY_TICKS);
    let per_slice = started.elapsed().as_secs_f64() * 1000.0 / (DAY_TICKS / super::clock::Pace::ECONOMY.slice) as f64;
    println!("1,000 people: {per_slice:.3} ms a slice natively");
    assert!(per_slice < 25.0, "{per_slice:.3} ms a slice: the clock would hold up every other world");
}
