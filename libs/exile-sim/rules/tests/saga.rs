//! The world's saga (#1664) and its place in the plan (#1732 V5), on the worlds the story goldens cut: every saga's
//! beats cite ledger events in band order, the same world gives the same saga, and with the saga leading (the game's
//! tuning) no order line that had another telling free leads with the saga's tenor.

use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::RealmEvent;
use exile_sim_rules::realm::model::RealmState;
use exile_sim_rules::realm::world::WorldView;
use exile_sim_rules::story::{self, Archetype, Config, Saga, Seeded, StoryWorld, Tenor};
use flate2::read::GzDecoder;
use serde::Deserialize;
use serde_json::Value;
use std::collections::BTreeSet;
use std::fs::File;
use std::io::{BufRead, BufReader};
use std::path::PathBuf;

fn lines(path: &str) -> impl Iterator<Item = Value> + use<> {
    let path = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("tests/fixtures").join(path);
    let file = File::open(&path).unwrap_or_else(|e| panic!("{}: {e}", path.display()));
    BufReader::new(GzDecoder::new(file))
        .lines()
        .map(|l| serde_json::from_str(&l.expect("a readable golden")).expect("a JSON line"))
}

#[derive(Deserialize)]
struct Start {
    config: TurnConfig,
    world: WorldView,
}

/// What one cut showed: the saga's tenor, and the order lines leading with it without and with the saga leading.
struct Seen {
    told: String,
    without: usize,
    with: usize,
}

/// Runs `f` on the story world at every cut the story golden names.
fn at_cuts(name: &str, mut f: impl FnMut(i32, &StoryWorld, i64)) {
    let cuts: BTreeSet<i32> =
        lines(&format!("story/{name}.jsonl.gz")).map(|v| v["turn"].as_i64().expect("a turn") as i32).collect();
    let mut realm = lines(&format!("{name}.jsonl.gz"));
    let start: Start = serde_json::from_value(realm.next().expect("a start")).expect("a start");
    let lands = start.world.lands.clone();
    let geo = Geo::of(&lands);
    let mut history: Vec<RealmEvent> = vec![];
    for t in realm {
        let turn = t["turn"].as_i64().expect("a turn") as i32;
        history.extend(serde_json::from_value::<Vec<RealmEvent>>(t["events"].clone()).expect("events"));
        if !cuts.contains(&turn) {
            continue;
        }
        let state: RealmState = serde_json::from_value(t["next"].clone()).expect("a state at a cut");
        let after: WorldView = serde_json::from_value(t["after"].clone()).expect("a world at a cut");
        let world = WorldView { lands: lands.clone(), ..after };
        f(turn, &StoryWorld::new(&state, &world, &geo, &start.config, &history), start.config.seed);
    }
}

fn led_with(w: &StoryWorld, cfg: &Config, seed: i64, t: Tenor) -> usize {
    let plan = story::plan(w, cfg, &Seeded(seed));
    plan.questlines.iter().filter(|q| q.archetype == Archetype::OrderLine && q.telling.tenor == t).count()
}

fn sagas(name: &str) -> Vec<Seen> {
    let mut out = vec![];
    at_cuts(name, |turn, w, seed| {
        let cfg = Config::default();
        let Some(s) = Saga::of(w, &cfg) else { return };
        assert_eq!(Some(&s), Saga::of(w, &cfg).as_ref(), "{name} turn {turn}: the same history, the same saga");
        assert!(s.beats.len() >= 3 && s.beats.len() <= cfg.ring_acts.len(), "{name} turn {turn}: {} beats", s.beats.len());
        let mut last = -1;
        for b in &s.beats {
            let e = w.event(b.fact).unwrap_or_else(|| panic!("{name} turn {turn}: {} cites no event", b.key));
            assert!(e.head.turn <= turn);
            assert!(w.resolves(&b.about), "{name} turn {turn}: {} is about something in the ledger", b.key);
            assert!(b.band.low > last, "{name} turn {turn}: beats run in band order");
            last = b.band.low;
        }
        assert!(s.key().starts_with("story.saga."));
        let Some(tenor) = s.tenor(w) else { return };
        let (without, with) = (led_with(w, &cfg, seed, tenor), led_with(w, &Config::in_play(), seed, tenor));
        assert!(with <= without, "{name} turn {turn}: the saga leading never adds an order line in its tenor");
        out.push(Seen { told: format!("{:?}:{}:{:?}", s.kind, s.lead.subject, s.beats.iter().map(|b| b.fact).collect::<Vec<_>>()), without, with });
    });
    out
}

#[test]
fn every_golden_world_has_a_saga_bound_to_its_ledger() {
    let mut told = BTreeSet::new();
    let (mut moved, mut cuts) = (0, 0);
    for name in ["plain_40", "court_40", "featured_40", "featured_90", "heirs_48", "live_48", "live_heirs_40"] {
        let seen = sagas(name);
        assert!(!seen.is_empty(), "{name}: no saga at any cut");
        cuts += seen.len();
        moved += seen.iter().filter(|s| s.with < s.without).count();
        told.extend(seen.into_iter().map(|s| s.told));
    }
    assert!(told.len() >= 3, "the worlds tell different sagas: {told:?}");
    assert!(moved > 0, "at some cut of {cuts} an order line gave the saga's tenor up");
}

#[test]
fn the_defaults_plan_as_before_the_saga_led() {
    assert!(!Config::default().saga_leads, "the golden plans were printed without it");
    assert!(Config::in_play().saga_leads);
    assert_eq!(Config { saga_leads: false, ..Config::in_play() }, Config::default());
}
