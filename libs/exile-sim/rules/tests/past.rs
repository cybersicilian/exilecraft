//! Integration check for townsfolk pasts (#1721) over the featured_40 golden realm history.

use exile_sim_rules::realm::calc::geo::Geo;
use exile_sim_rules::realm::config::TurnConfig;
use exile_sim_rules::realm::event::{Event, RealmEvent};
use exile_sim_rules::realm::model::RealmState;
use exile_sim_rules::realm::world::WorldView;
use exile_sim_rules::story::past::{self, PastTie};
use exile_sim_rules::story::world::TURNS_A_YEAR;
use exile_sim_rules::story::StoryWorld;
use flate2::read::GzDecoder;
use serde::Deserialize;
use serde_json::Value;
use std::fs::File;
use std::io::{BufRead, BufReader};
use std::path::PathBuf;

#[derive(Deserialize)]
struct Start {
    config: TurnConfig,
    world: WorldView,
}

#[test]
fn featured_40_supplies_hundred_newcomer_pasts() {
    let path = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("tests/fixtures/featured_40.jsonl.gz");
    let file = File::open(&path).unwrap_or_else(|e| panic!("{}: {e}", path.display()));
    let mut lines = BufReader::new(GzDecoder::new(file))
        .lines()
        .map(|l| serde_json::from_str::<Value>(&l.expect("readable line")).expect("json line"));

    let start: Start = serde_json::from_value(lines.next().expect("start")).expect("start struct");
    let lands = start.world.lands.clone();
    let geo = Geo::of(&lands);
    let mut history: Vec<RealmEvent> = vec![];
    let mut last_state: Option<RealmState> = None;
    let mut last_after: Option<WorldView> = None;
    let mut last_history_len = 0usize;
    for t in lines {
        history.extend(serde_json::from_value::<Vec<RealmEvent>>(t["events"].clone()).expect("events"));
        if !t["next"].is_null() && !t["after"].is_null() {
            last_state = Some(serde_json::from_value(t["next"].clone()).expect("next"));
            last_after = Some(serde_json::from_value(t["after"].clone()).expect("after"));
            last_history_len = history.len();
        }
    }
    history.truncate(last_history_len);
    let state = last_state.expect("final state");
    let after = last_after.expect("final world");
    let world_view = WorldView { lands: lands.clone(), ..after };
    let w = StoryWorld::new(&state, &world_view, &geo, &start.config, &history);

    let mut found = 0;
    for site in w.s.sites.values() {
        if !site.settlement() {
            continue;
        }
        for i in 0..100 {
            let age = 20 + (i % 60);
            let Some(fact) = past::pick(&w, site.land, &site.builder, age, i as u64 + 1) else {
                continue;
            };
            found += 1;
            let origin = w.site(fact.origin).expect("origin exists");
            let event = w.event(fact.experience_event).expect("experience event exists");
            let birth = w.turn() - age * TURNS_A_YEAR;
            assert_eq!(origin.builder, site.builder);
            assert!(origin.made.turn <= birth);
            assert!(event.head.turn >= birth);
            assert!(event.head.site == Some(origin.id)
                || matches!(event.what, Event::SiteFell { site: f, .. } if f == origin.id));
            assert!(origin.fell.as_ref().is_none_or(|f| event.head.turn <= f.by.turn));
            assert!(w.event(fact.origin_event).is_some());
            match fact.tie {
                PastTie::WrongedByHouse(h) => assert!(w.house(h).is_some()),
                PastTie::KinInTown(s) | PastTie::SiteToTell(s) => assert_eq!(s, fact.origin),
            }
        }
    }
    assert!(found >= 100, "featured_40 should supply at least 100 newcomer pasts, got {found}");
}
