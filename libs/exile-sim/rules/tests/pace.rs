//! Holds the pace to the golden traces the Java prints (`PaceGolden` in libs/exile-rules, #1756): every call the Java
//! made, replayed, gives the same tension and the same answers. Then the Java's own `PacingTest`, ported.

use exile_sim_rules::story::pace::{Blow, NO_DAY, PaceConfig, Pacing, Tension, Tone};
use flate2::read::GzDecoder;
use serde::Deserialize;
use std::fs::File;
use std::io::{BufRead, BufReader};
use std::path::PathBuf;

#[derive(Deserialize, Debug, PartialEq)]
#[serde(rename_all = "camelCase")]
struct Answers {
    rested: bool,
    may: Vec<bool>,
    may_tone: Vec<bool>,
    kindness_first: bool,
    odds: Vec<f64>,
    ease: Vec<f64>,
}

#[derive(Deserialize)]
struct Call {
    seed: i64,
    op: String,
    t: Tension,
    q: Answers,
    day: Option<i64>,
    blow: Option<Blow>,
    id: Option<String>,
    amount: Option<f64>,
}

fn answers(p: &Pacing, t: &Tension) -> Answers {
    Answers {
        rested: p.rested(t),
        may: Blow::ALL.iter().map(|&b| p.may(t, b)).collect(),
        may_tone: Tone::ALL.iter().map(|&x| p.may_tone(t, x)).collect(),
        kindness_first: p.kindness_first(t),
        odds: vec![p.odds(t, 0.3, 1.0), p.odds(t, 0.2, 0.25), p.odds(t, 2.0 / 3.0, 1.0)],
        ease: vec![p.ease(t, 100.0), p.ease(t, 37.5)],
    }
}

#[test]
fn golden_traces() {
    let path = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("tests/fixtures/story/pace.jsonl.gz");
    let file = File::open(&path).unwrap_or_else(|e| panic!("{}: {e}", path.display()));
    let p = Pacing::default();
    let mut t = p.fresh();
    let mut n = 0;
    for (i, line) in BufReader::new(GzDecoder::new(file)).lines().enumerate() {
        let c: Call = serde_json::from_str(&line.expect("a readable golden")).expect("a call");
        t = match c.op.as_str() {
            "fresh" => p.fresh(),
            "seen" => p.seen(&t, c.day.expect("a day")),
            "blow" => p.blow(&t, c.blow.expect("a blow"), c.id.as_deref().expect("an id")),
            "hurt" => p.hurt(&t, c.amount.expect("an amount")),
            "relieved" => p.relieved(&t),
            op => panic!("line {}: no call {op}", i + 1),
        };
        assert_eq!(t, c.t, "seed {} line {}: {} gives another tension", c.seed, i + 1, c.op);
        assert_eq!(answers(&p, &t), c.q, "seed {} line {}: {} gives other answers", c.seed, i + 1, c.op);
        n += 1;
    }
    assert!(n > 1000, "only {n} calls in the golden");
}

const C: PaceConfig = PaceConfig {
    rest: 5,
    long_rest: 10,
    window: 14,
    rise: 0.10,
    rise_cap: 0.5,
    cut: 0.5,
    heal_days: 14,
    relief_rate: 2.0,
};

fn days(p: &Pacing, mut t: Tension, n: i32) -> Tension {
    for _ in 0..n {
        let day = if t.last_day == NO_DAY { 0 } else { t.last_day + 1 };
        t = p.seen(&t, day);
    }
    t
}

fn close(a: f64, b: f64) -> bool {
    (a - b).abs() < 1e-9
}

#[test]
fn defaults_are_the_javas() {
    assert_eq!(PaceConfig::default(), C);
}

#[test]
fn what_always_wants_to_come_rises_peaks_and_rests() {
    let p = Pacing::default();
    let mut t = p.fresh();
    let mut came = vec![];
    for day in 1..=41 {
        t = p.seen(&t, day);
        if !p.may(&t, Blow::Raid) {
            continue;
        }
        t = p.blow(&t, Blow::Raid, &format!("band{day}"));
        came.push(day);
    }
    assert_eq!(came, vec![5, 10, 20, 25, 35, 40], "a rest of 5 after a blow, of 10 after the second");
}

#[test]
fn a_long_quiet_ends_by_itself() {
    let p = Pacing::default();
    let t = days(&p, p.fresh(), C.rest);
    assert!(close(p.odds(&t, 0.2, 1.0), 0.2), "the rest is over, the rise begins");
    assert!(close(p.odds(&days(&p, t.clone(), 1), 0.2, 1.0), 0.22));
    assert!(close(p.odds(&days(&p, t.clone(), 5), 0.2, 1.0), 0.3), "half again");
    assert!(close(p.odds(&days(&p, t.clone(), 60), 0.2, 1.0), 0.3), "and no more");
    assert!(close(p.odds(&days(&p, t.clone(), 60), 0.2, 0.25), 0.25), "never past its own cap");
    assert!(close(p.odds(&days(&p, t.clone(), 5), 2.0 / 3.0, 1.0), 1.0));
    assert!(close(p.odds(&days(&p, t, 60), 0.0, 1.0), 0.0), "the pace adds nothing of its own");
}

#[test]
fn a_herald_is_kept_and_counts_once() {
    let p = Pacing::default();
    let t = days(&p, p.fresh(), 8);
    let heralded = p.blow(&t, Blow::Invasion, "hollowed_muster");
    let night = p.blow(&days(&p, heralded.clone(), 1), Blow::Invasion, "hollowed_muster");
    let over = p.blow(&days(&p, night, 2), Blow::Invasion, "hollowed_muster");
    assert_eq!(over.first, 8, "one trouble, from its herald");
    assert_eq!(over.rest_until, 11 + C.rest, "the rest starts when it ends");
    assert!(!p.may(&days(&p, heralded, 1), Blow::Raid), "nothing else joins it");
    let again = p.blow(&days(&p, over, C.rest), Blow::Invasion, "hollowed_muster");
    assert_eq!(again.rest_until, again.seen + C.long_rest);
}

#[test]
fn the_world_counts_though_nothing_holds_it() {
    let p = Pacing::default();
    let t = p.blow(&days(&p, p.fresh(), 8), Blow::Raid, "a");
    assert!(p.may(&t, Blow::Disaster) && p.may(&t, Blow::Beast));
    let flooded = p.blow(&days(&p, t, 2), Blow::Disaster, "flood");
    assert_eq!(flooded.rest_until, 10 + C.long_rest, "a storm on the heels of a raid is a peak");
    assert!(!p.may(&days(&p, flooded.clone(), 9), Blow::Raid));
    assert!(p.may(&days(&p, flooded, 10), Blow::Raid));
}

#[test]
fn in_a_rest_only_kindness_and_news_come() {
    let p = Pacing::default();
    let t = p.blow(&days(&p, p.fresh(), 8), Blow::Raid, "a");
    assert!(p.may_tone(&t, Tone::Kindness) && p.may_tone(&t, Tone::News));
    assert!(!(p.may_tone(&t, Tone::Trouble) || p.may_tone(&t, Tone::Threat)));
    let rested = days(&p, t, C.rest);
    assert!(Tone::ALL.iter().all(|&x| p.may_tone(&rested, x)));
    assert!(!p.kindness_first(&rested));
    assert!(p.kindness_first(&p.hurt(&rested, 0.2)));
}

#[test]
fn hurt_eases_and_heals() {
    let p = Pacing::default();
    let t = p.hurt(&days(&p, p.fresh(), 8), 1.0);
    assert!(close(p.ease(&t, 100.0), 50.0), "a sacked town draws half");
    assert!(close(p.ease(&days(&p, t.clone(), C.heal_days / 2), 100.0), 75.0));
    assert!(close(p.ease(&days(&p, t.clone(), C.heal_days), 100.0), 100.0));
    let helped = p.relieved(&t);
    assert!(close(p.ease(&days(&p, helped.clone(), C.heal_days / 2), 100.0), 100.0), "relief heals it twice as fast");
    assert!(!days(&p, helped.clone(), C.heal_days).relieved);
    assert!(close(p.hurt(&t, 1.0).hurt, 1.0));
    assert!(!p.hurt(&helped, 0.1).relieved, "a new hurt waits for its own relief");
}

#[test]
fn only_seen_days_count() {
    let p = Pacing::default();
    let t = p.seen(&p.fresh(), 3);
    assert_eq!(p.seen(&p.seen(&t, 3), 3).seen, 1, "a day counts once");
    let away = p.seen(&t, 400);
    assert_eq!(away.seen, 2, "a year away is one day");
    assert!(!p.may(&away, Blow::Raid), "nobody comes home to a world wound up");
}
