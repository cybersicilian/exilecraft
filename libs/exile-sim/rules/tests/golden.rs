//! Holds the rules to the golden histories the Java prints (`GoldenHistoryTest` in libs/exile-rules): the same seed gives
//! the same events, the same states and the same towns. Each file is a start, then a line a turn.

use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::RealmEvent;
use exile_sim_rules::realm::history::genesis::{self, Founder, Quota};
use exile_sim_rules::realm::history::{self, towns};
use exile_sim_rules::realm::model::RealmState;
use exile_sim_rules::realm::turn;
use exile_sim_rules::realm::world::WorldView;
use flate2::read::GzDecoder;
use serde::Deserialize;
use serde::de::DeserializeOwned;
use serde_json::Value;
use std::collections::BTreeSet;
use std::fs::File;
use std::io::{BufRead, BufReader, Lines};
use std::path::PathBuf;

/// The kinds of event there are. Between them the goldens hold every one.
const KINDS: usize = 50;
/// Hops between founding seats, as the Java fixture seats them.
const GAP: i32 = 3;

#[derive(Deserialize)]
struct Start {
    config: TurnConfig,
    state: RealmState,
    world: WorldView,
    /// What a history's genesis was made from; a live golden starts mid-history and has neither.
    #[serde(default)]
    quotas: Vec<Quota>,
    #[serde(default)]
    founders: Vec<Founder>,
}

/// One turn. Worlds come without their lands, which never change.
#[derive(Deserialize)]
struct Turn {
    turn: i32,
    /// The world a live golden ran this turn against; a history runs on the one the last turn left.
    input: Option<WorldView>,
    events: Value,
    next: Option<Value>,
    after: Option<WorldView>,
}

struct Golden {
    name: &'static str,
    lines: Lines<BufReader<GzDecoder<File>>>,
}

impl Golden {
    fn open(name: &'static str) -> Golden {
        let path = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join(format!("tests/fixtures/{name}.jsonl.gz"));
        let file = File::open(&path).unwrap_or_else(|e| panic!("{}: {e}", path.display()));
        Golden { name, lines: BufReader::new(GzDecoder::new(file)).lines() }
    }

    fn line<T: DeserializeOwned>(&mut self) -> Option<T> {
        let text = self.lines.next()?.expect("a readable golden");
        Some(serde_json::from_str(&text).unwrap_or_else(|e| panic!("{}: {e}", self.name)))
    }

    fn start(&mut self) -> Start {
        let raw: Value = self.line().expect("a start");
        let start: Start = serde_json::from_value(raw.clone()).unwrap_or_else(|e| panic!("{}: {e}", self.name));
        start.state.check().expect("this version's state");
        start.world.check().expect("a world the rules can run on");
        start.config.check().expect("a config the rules can run on");
        // What is read is written back as the Java wrote it.
        assert_eq!(raw["config"], serde_json::to_value(&start.config).unwrap(), "{}: config", self.name);
        assert_eq!(raw["state"], serde_json::to_value(&start.state).unwrap(), "{}: state", self.name);
        assert_eq!(raw["world"], serde_json::to_value(&start.world).unwrap(), "{}: world", self.name);
        start
    }
}

/// Runs a golden through and returns the kinds of event in it.
fn holds(name: &'static str) -> BTreeSet<String> {
    let mut golden = Golden::open(name);
    let start = golden.start();
    let c = &start.config;
    let lands = start.world.lands.clone();
    if !start.founders.is_empty() {
        from_genesis(name, &start);
    }
    let geo = Geo::of(&lands);
    let mut state = start.state;
    let mut world = start.world;
    let mut kinds = BTreeSet::new();
    while let Some(t) = golden.line::<Turn>() {
        assert_eq!(t.turn, state.turn, "{name}: the turn");
        if let Some(input) = t.input {
            world = WorldView { lands: lands.clone(), ..input };
        }
        let before = state.clone();
        let events = turn::advance(&mut state, &world, c, &geo);
        same_events(name, t.turn, &events, t.events, &mut kinds);
        assert_eq!(before.fold(&events), state, "{name} turn {}: the fold", t.turn);
        world = towns::advance(&world, t.turn, &events, &state, c, &geo);
        if let Some(next) = t.next {
            assert_eq!(serde_json::to_value(&state).unwrap(), next, "{name} turn {}: the state", t.turn);
        }
        if let Some(after) = t.after {
            assert_eq!(world, WorldView { lands: lands.clone(), ..after }, "{name} turn {}: the world", t.turn);
        }
    }
    kinds
}

fn same_events(name: &str, turn: i32, got: &[RealmEvent], raw: Value, kinds: &mut BTreeSet<String>) {
    let want: Vec<RealmEvent> = serde_json::from_value(raw.clone()).unwrap_or_else(|e| panic!("{name} {turn}: {e}"));
    for (i, (g, w)) in got.iter().zip(&want).enumerate() {
        assert_eq!(g, w, "{name} turn {turn}, event {i}");
    }
    assert_eq!(got.len(), want.len(), "{name} turn {turn}: events; more: {:?}", got.get(want.len()));
    assert_eq!(serde_json::to_value(got).unwrap(), raw, "{name} turn {turn}: the events as they travel");
    let kind = |e: &Value| e["@type"].as_str().expect("a kind").to_string();
    kinds.extend(raw.as_array().expect("events").iter().map(kind));
}

/// The start is the genesis the rules make of the same founders, seated by the same quotas.
fn from_genesis(name: &str, start: &Start) {
    let (c, lands) = (&start.config, &start.world.lands);
    if !start.quotas.is_empty() {
        assert_eq!(genesis::seats(lands, &start.quotas, c, GAP), start.founders, "{name}: the seats");
    }
    let state = genesis::build(lands, &start.founders, c);
    assert_eq!(state, start.state, "{name}: genesis");
    assert_eq!(genesis::world(lands, &state, c), start.world, "{name}: the world at genesis");
}

#[test]
fn featured_40() {
    holds("featured_40");
}

#[test]
fn featured_90() {
    holds("featured_90");
}

#[test]
fn plain_40() {
    holds("plain_40");
}

#[test]
fn heirs_48() {
    holds("heirs_48");
}

#[test]
fn live_48() {
    holds("live_48");
}

#[test]
fn live_heirs_40() {
    holds("live_heirs_40");
}

#[test]
fn court_40() {
    holds("court_40");
}

/// Between them the goldens hold every kind of event, so none is ported unseen.
#[test]
fn every_kind_of_event_is_held() {
    let mut kinds = BTreeSet::new();
    for name in ["featured_40", "featured_90", "plain_40", "heirs_48", "live_48", "live_heirs_40", "court_40"] {
        let mut golden = Golden::open(name);
        golden.start();
        while let Some(t) = golden.line::<Turn>() {
            let events = t.events.as_array().expect("events").clone();
            kinds.extend(events.iter().map(|e| e["@type"].as_str().expect("a kind").to_string()));
        }
    }
    assert_eq!(kinds.len(), KINDS, "{kinds:?}");
}

/// A season as a pure function and a history in one call are the same rules.
#[test]
fn the_pure_turn_and_the_history_agree_with_the_turn_in_place() {
    let start = Golden::open("plain_40").start();
    let c = &start.config;
    let geo = Geo::of(&start.world.lands);
    let (mut s, mut w) = (start.state.clone(), start.world.clone());
    let mut seen = vec![];
    history::run(&mut s, &mut w, c, 2, |events, state, _| seen.push((events.to_vec(), state.clone())));
    let (mut state, mut world) = (start.state, start.world);
    for (events, after) in seen {
        let r = turn::run(&state, &world, c);
        assert_eq!((&r.events, &r.next, r.base_turn), (&events, &after, state.turn));
        world = towns::advance(&world, state.turn, &events, &r.next, c, &geo);
        state = r.next;
    }
    assert_eq!((s, w), (state, world));
}
