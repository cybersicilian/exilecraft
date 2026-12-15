//! Holds the story director to the golden plans the Java prints (`StoryGolden` in libs/exile-rules, #1756). Each reads
//! a realm golden, and at the turns the story golden names, builds the story world from the state and world the realm
//! golden holds there and every event up to then, and plans as the Java did: the world's plan, and one player's.

use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::RealmEvent;
use exile_sim_rules::realm::model::RealmState;
use exile_sim_rules::realm::world::WorldView;
use exile_sim_rules::story::{self, Bond, Config, Memory, Plan, Seeded, StoryWorld};
use flate2::read::GzDecoder;
use serde::Deserialize;
use serde_json::Value;
use std::collections::BTreeMap;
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

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct Cut {
    turn: i32,
    plan: Value,
    ties: Vec<Bond>,
    plan_for: Value,
}

/// Plans at every cut the story golden names and compares them with the Java's.
fn holds(name: &str) {
    let mut cuts: BTreeMap<i32, Cut> = lines(&format!("story/{name}.jsonl.gz"))
        .map(|v| serde_json::from_value::<Cut>(v).expect("a cut"))
        .map(|c| (c.turn, c))
        .collect();
    assert!(!cuts.is_empty(), "{name}: no cuts");
    let mut realm = lines(&format!("{name}.jsonl.gz"));
    let start: Start = serde_json::from_value(realm.next().expect("a start")).expect("a start");
    let lands = start.world.lands.clone();
    let geo = Geo::of(&lands);
    let mut history: Vec<RealmEvent> = vec![];
    for t in realm {
        let turn = t["turn"].as_i64().expect("a turn") as i32;
        history.extend(serde_json::from_value::<Vec<RealmEvent>>(t["events"].clone()).expect("events"));
        let Some(cut) = cuts.remove(&turn) else { continue };
        let state: RealmState = serde_json::from_value(t["next"].clone()).expect("a state at a cut");
        let after: WorldView = serde_json::from_value(t["after"].clone()).expect("a world at a cut");
        let world = WorldView { lands: lands.clone(), ..after };
        let w = StoryWorld::new(&state, &world, &geo, &start.config, &history);
        let (cfg, choices) = (Config::default(), Seeded(start.config.seed));
        let plan = story::plan(&w, &cfg, &choices);
        same(name, turn, "plan", &plan, &cut.plan);
        let mut memory = Memory::default();
        for q in plan.questlines.iter().take(2) {
            memory = memory.told(q, &w);
        }
        let mine = story::plan_for(&w, &cfg, &choices, &cut.ties, &memory);
        same(name, turn, "planFor", &mine, &cut.plan_for);
    }
    assert!(cuts.is_empty(), "{name}: cuts past the realm golden's end: {:?}", cuts.keys());
}

/// The same plan, questline by questline, so a failure names the first that differs.
fn same(name: &str, turn: i32, what: &str, got: &Plan, want: &Value) {
    let got = serde_json::to_value(got).expect("a plan as JSON");
    let (g, w) = (&got["questlines"], &want["questlines"]);
    let ids = |v: &Value| v.as_array().expect("questlines").iter().map(|q| q["id"].clone()).collect::<Vec<_>>();
    assert_eq!(ids(g), ids(w), "{name} turn {turn} {what}: the questlines");
    for (i, (a, b)) in g.as_array().unwrap().iter().zip(w.as_array().unwrap()).enumerate() {
        if let Some((path, x, y)) = differs(a, b, String::new()) {
            panic!("{name} turn {turn} {what}: questline {i} ({}) at {path}:\n  rust {x}\n  java {y}", b["id"]);
        }
    }
    assert_eq!(got, *want, "{name} turn {turn} {what}");
}

/// Where two JSON values first differ: the path, and what each side holds there.
fn differs(a: &Value, b: &Value, path: String) -> Option<(String, String, String)> {
    match (a, b) {
        (Value::Object(x), Value::Object(y)) => {
            let keys: std::collections::BTreeSet<&String> = x.keys().chain(y.keys()).collect();
            keys.into_iter().find_map(|k| {
                differs(x.get(k).unwrap_or(&Value::Null), y.get(k).unwrap_or(&Value::Null), format!("{path}.{k}"))
            })
        }
        (Value::Array(x), Value::Array(y)) => {
            let at = x.iter().zip(y).enumerate().find_map(|(i, (p, q))| differs(p, q, format!("{path}[{i}]")));
            at.or_else(|| {
                (x.len() != y.len()).then(|| {
                    let n = x.len().min(y.len());
                    let rest = |v: &Vec<Value>| v.get(n).map_or("nothing".to_string(), |e| e.to_string());
                    (format!("{path}[{n}] (lengths {} and {})", x.len(), y.len()), rest(x), rest(y))
                })
            })
        }
        _ => (a != b).then(|| (path, a.to_string(), b.to_string())),
    }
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
