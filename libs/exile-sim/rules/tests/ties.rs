//! Holds `story::ties` to the golden ties and renown the Java prints (`TiesGolden` in libs/exile-rules, #2433). Over
//! the story goldens' cuts, one player starts with the story golden's three ties and walks each cut's plan: the ties
//! every ending would leave, then the chosen ending's ties carried on and its deeds added to the player's renown.

use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::RealmEvent;
use exile_sim_rules::realm::model::RealmState;
use exile_sim_rules::realm::world::WorldView;
use exile_sim_rules::story::ties::{self, Renown, Rule};
use exile_sim_rules::story::{self, Bond, Config, Seeded, StoryWorld};
use flate2::read::GzDecoder;
use serde::Deserialize;
use serde_json::{Map, Value, json};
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

/// The story golden's player: `StoryGolden.ME`.
const ME: &str = "00000000-0000-0000-0000-000000001756";

fn compact(b: &Bond) -> Value {
    let kind = serde_json::to_value(b.kind).expect("a kind");
    Value::String(format!("{}:{}", b.other.v, kind.as_str().expect("a kind's name")))
}

fn renown(r: &Renown) -> Value {
    let mut m = Map::new();
    m.insert("tally".into(), serde_json::to_value(&r.tally).expect("a tally"));
    if let Some(e) = &r.epithet {
        m.insert("epithet".into(), Value::String(e.key.clone()));
    }
    Value::Object(m)
}

fn holds(name: &str) {
    let mut cuts: BTreeMap<i32, Value> = lines(&format!("story/ties_{name}.jsonl.gz"))
        .map(|v| (v["turn"].as_i64().expect("a turn") as i32, v))
        .collect();
    assert!(!cuts.is_empty(), "{name}: no cuts");
    let mut story_cuts: BTreeMap<i32, Vec<Bond>> = lines(&format!("story/{name}.jsonl.gz"))
        .map(|v| {
            let ties = serde_json::from_value(v["ties"].clone()).expect("the story golden's ties");
            (v["turn"].as_i64().expect("a turn") as i32, ties)
        })
        .collect();
    let mut realm = lines(&format!("{name}.jsonl.gz"));
    let start: Start = serde_json::from_value(realm.next().expect("a start")).expect("a start");
    let lands = start.world.lands.clone();
    let geo = Geo::of(&lands);
    let table = Rule::defaults();
    let mut history: Vec<RealmEvent> = vec![];
    let mut held: Vec<Bond> = vec![];
    let mut known = Renown::none(ME);
    let mut steps = 0;
    for t in realm {
        let turn = t["turn"].as_i64().expect("a turn") as i32;
        history.extend(serde_json::from_value::<Vec<RealmEvent>>(t["events"].clone()).expect("events"));
        let Some(want) = cuts.remove(&turn) else { continue };
        let state: RealmState = serde_json::from_value(t["next"].clone()).expect("a state at a cut");
        let after: WorldView = serde_json::from_value(t["after"].clone()).expect("a world at a cut");
        let world = WorldView { lands: lands.clone(), ..after };
        let w = StoryWorld::new(&state, &world, &geo, &start.config, &history);
        if held.is_empty() {
            held = story_cuts.remove(&turn).unwrap_or_default();
        }
        let plan = story::plan(&w, &Config::default(), &Seeded(start.config.seed)).questlines;
        let mut got = vec![];
        for (i, q) in plan.iter().enumerate() {
            if q.endings.is_empty() {
                continue;
            }
            let each: Vec<Value> = q
                .endings
                .iter()
                .map(|e| {
                    let r = ties::after(ME, &held, &q.id, e, &w);
                    json!({
                        "ending": e.key,
                        "ties": r.ties.iter().map(compact).collect::<Vec<_>>(),
                        "added": serde_json::to_value(&r.deeds[e.deeds.len()..]).expect("deeds"),
                    })
                })
                .collect();
            let chosen = &q.endings[(turn + i as i32).rem_euclid(q.endings.len() as i32) as usize];
            let r = ties::after(ME, &held, &q.id, chosen, &w);
            held = r.ties;
            known = known.after(&r.deeds, &table);
            got.push(json!({"questline": q.id, "endings": each, "chosen": chosen.key}));
        }
        let want_steps = want["steps"].as_array().expect("steps");
        assert_eq!(got.len(), want_steps.len(), "{name} turn {turn}: how many steps");
        for (a, b) in got.iter().zip(want_steps) {
            assert_eq!(a, b, "{name} turn {turn}: {}", b["questline"]);
        }
        steps += got.len();
        let ties_now = serde_json::to_value(&held).expect("ties as JSON");
        assert_eq!(ties_now, want["ties"], "{name} turn {turn}: the ties carried on");
        assert_eq!(renown(&known), want["renown"], "{name} turn {turn}: renown");
    }
    assert!(cuts.is_empty(), "{name}: cuts past the realm golden's end: {:?}", cuts.keys());
    assert!(steps > 0, "{name}: no endings walked");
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

#[test]
fn a_weightier_name_replaces_a_lighter_and_never_the_reverse() {
    use exile_sim_rules::realm::ids::PersonId;
    use exile_sim_rules::story::{Deed, DeedKind, Ref};
    let deed = |k| Deed { kind: k, subject: Ref::person(PersonId::new(1)), object: None };
    let table = Rule::defaults();
    let r = Renown::none(ME).after(&[deed(DeedKind::BeastSlain), deed(DeedKind::BeastSlain)], &table);
    assert_eq!(r.epithet.as_ref().map(|e| e.key.as_str()), Some("epithet.player.beastslayer"));
    let r = r.after(&[deed(DeedKind::OathBroken)], &table);
    assert_eq!(r.epithet.as_ref().map(|e| e.key.as_str()), Some("epithet.player.oathbreaker"));
    let r = r.after(&[deed(DeedKind::BetrayerExposed), deed(DeedKind::ClaimProven)], &table);
    assert_eq!(r.epithet.as_ref().map(|e| e.key.as_str()), Some("epithet.player.oathbreaker"));
}
