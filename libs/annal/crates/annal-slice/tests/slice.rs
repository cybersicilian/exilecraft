//! U6's check (#3170): on thirty regions over three centuries, a ruin's strata, its shrine, a wrong ballad about
//! its burning and a chronicle of it all trace to events; no claim of the record rests on a distortion; people are
//! conserved across levels of detail; and the log is the same for any number of threads.

use annal_det::Value;
use annal_model::{ask, trace, why, Answer, Root, Step};
use annal_slice::{Config, World, BURNED_IN, YEAR_DAYS};
use annal_std_artifacts::{self as artifacts, dig, SHRINE};
use annal_std_demography as demography;
use annal_std_faith_tales::{self as tales, BALLAD, CHRONICLE, TALE};
use annal_store::Row;
use std::collections::{BTreeMap, BTreeSet};

fn cfg(seed: u64, threads: usize) -> Config {
    Config::new(seed, 30, 300, threads)
}

fn role(row: &Row, r: u32) -> Option<u64> {
    row.roles.iter().find(|(x, _)| *x == r).map(|(_, e)| *e)
}

fn form(world: &World, row: &Row) -> i64 {
    match world.schema.read(row).unwrap() {
        annal_model::Read::Event { body: Value::List(f), .. } => match f[0] {
            Value::Int(n) => n,
            _ => panic!("a form is a number"),
        },
        _ => panic!("not culled"),
    }
}

/// What the check found for one ruin: its site, strata, shrine, a wrong ballad and a chronicle.
#[derive(Debug)]
struct Found {
    site: u64,
    strata: usize,
    shrine: u64,
    ballad: u64,
    chronicle: u64,
}

fn find(world: &mut World) -> Option<Found> {
    let index = world.index().unwrap();
    let rows = world.log.rows().unwrap();
    let ruins: Vec<&Row> = rows.iter().filter(|r| r.kind == artifacts::RUINED).collect();
    for ruin in ruins {
        let site = role(ruin, artifacts::R_SITE).unwrap();
        let report = dig(&world.log, &index, &world.schema, site, u64::MAX).unwrap();
        let Some(shrine) = report.strata.iter().flat_map(|s| s.artifacts.iter()).find(|a| a.2 == SHRINE).map(|a| a.1) else { continue };
        if report.strata.len() < 2 {
            continue;
        }
        let place = rows.iter().find(|r| r.kind == artifacts::SITE && role(r, artifacts::R_SITE) == Some(site)).and_then(|r| role(r, artifacts::R_PLACE)).unwrap();
        let burnings: BTreeMap<u64, &Row> = rows.iter().filter(|r| r.kind == artifacts::DESTROYED && role(r, artifacts::R_SITE) == Some(site)).map(|r| (role(r, artifacts::R_NAMED).unwrap(), r)).collect();
        let ballad = rows.iter().filter(|r| r.kind == tales::WORK && form(world, r) == BALLAD).find(|work| {
            let sung = &rows[work.causes[0] as usize];
            let subject = role(sung, TALE.subject).unwrap();
            let p = trace(&world.log, &world.schema, &TALE, &BTreeSet::new(), sung.seq).unwrap();
            let claim = &p.chain[0].0;
            burnings.contains_key(&subject) && p.distorted() && claim.value != Value::Int(i64::from(burnings[&subject].time / YEAR_DAYS))
        });
        let chronicle = rows.iter().find(|r| r.kind == tales::WORK && form(world, r) == CHRONICLE && role(r, tales::PLACE) == Some(place) && r.causes.iter().any(|c| rows[*c as usize].kind == artifacts::DESTROYED));
        if let (Some(ballad), Some(chronicle)) = (ballad, chronicle) {
            return Some(Found { site, strata: report.strata.len(), shrine, ballad: ballad.seq, chronicle: chronicle.seq });
        }
    }
    None
}

#[test]
fn a_ruins_strata_shrine_wrong_ballad_and_chronicle_all_trace_to_events() {
    let mut found = None;
    let mut world = None;
    for seed in 2027..2032 {
        let mut w = World::run(cfg(seed, 4)).unwrap();
        if let Some(f) = find(&mut w) {
            found = Some((seed, f));
            world = Some(w);
            break;
        }
    }
    let ((seed, f), mut world) = (found.expect("one of five seeded worlds holds such a ruin"), world.unwrap());
    let index = world.index().unwrap();
    let rows = world.log.rows().unwrap();
    println!("seed {seed}: {} rows; site {:#x} with {} strata, shrine #{}, ballad #{}, chronicle #{}", rows.len(), f.site, f.strata, f.shrine, f.ballad, f.chronicle);

    // The strata: each was laid because of the site's founding or a destruction, and closed by one or by the ruin;
    // every chain goes back to the settling of the place.
    let report = dig(&world.log, &index, &world.schema, f.site, u64::MAX).unwrap();
    assert!(report.ruined.is_some());
    for stratum in &report.strata {
        for seq in [Some(stratum.laid), stratum.closed].into_iter().flatten() {
            let chain = why(&world.log, seq).unwrap();
            assert_eq!(chain[0].kind, demography::SETTLED, "stratum event #{seq} traces to the settling");
            assert!(chain.iter().any(|r| r.kind == artifacts::SITE));
        }
    }
    // The shrine: in a stratum of the ruin, caused by the faith reaching the place, back to its founding by a prophet.
    let shrine = why(&world.log, f.shrine).unwrap();
    assert!(shrine.iter().any(|r| r.kind == tales::FOUNDED) && shrine.iter().any(|r| r.kind == artifacts::LAID));
    assert!(shrine.iter().any(|r| r.kind == demography::PROMOTED), "the founder was promoted from the people");

    // The wrong ballad: the singer's version is distorted, rests on the burning itself, and the record disagrees.
    let ballad = &rows[f.ballad as usize];
    let sung = &rows[ballad.causes[0] as usize];
    let p = trace(&world.log, &world.schema, &TALE, &BTreeSet::new(), sung.seq).unwrap();
    let Root::Fact(fire) = p.root else { panic!("a ballad rests on a fact") };
    assert_eq!(rows[fire as usize].kind, artifacts::DESTROYED);
    assert_eq!(p.chain.last().unwrap().1, Step::Witness);
    let subject = role(sung, TALE.subject).unwrap();
    let about = TALE.about(&world.log, &index, &world.schema, subject, u64::MAX).unwrap();
    let truth = Value::Int(i64::from(rows[fire as usize].time / YEAR_DAYS));
    let singer = role(sung, TALE.holder);
    assert_eq!(ask(&about, None, BURNED_IN, &truth), Answer::Yes);
    assert_eq!(ask(&about, None, BURNED_IN, &p.chain[0].0.value), Answer::No, "the record is not moved by the ballad");
    assert_eq!(ask(&about, singer, BURNED_IN, &p.chain[0].0.value), Answer::Yes);

    // The chronicle: its facts are the site's own events and its claims are witnessed from the fires.
    let chronicle = &rows[f.chronicle as usize];
    for &cause in &chronicle.causes {
        let row = &rows[cause as usize];
        if row.kind == tales::TOLD {
            let p = trace(&world.log, &world.schema, &TALE, &BTreeSet::new(), cause).unwrap();
            assert!(!p.distorted() && p.chain.len() == 1 && matches!(p.root, Root::Fact(s) if rows[s as usize].kind == artifacts::DESTROYED));
        } else {
            assert_eq!(role(row, artifacts::R_SITE), Some(f.site), "chronicle fact #{cause} is of its own site");
        }
    }
}

#[test]
fn no_claim_of_the_record_rests_on_a_distortion_and_every_claim_has_a_source() {
    let world = World::run(cfg(2027, 2)).unwrap();
    let rows = world.log.rows().unwrap();
    let mut record = 0;
    let mut distorted = 0;
    for row in rows.iter().filter(|r| r.kind == tales::TOLD) {
        let p = trace(&world.log, &world.schema, &TALE, &BTreeSet::new(), row.seq).unwrap();
        assert!(matches!(p.root, Root::Fact(_)));
        if role(row, TALE.holder).is_none() {
            record += 1;
            assert!(!p.distorted(), "record claim #{} rests on a distortion", row.seq);
        } else if p.distorted() {
            distorted += 1;
        }
        for pair in p.seqs().windows(2) {
            assert!(pair[1] < pair[0], "references point backward");
        }
    }
    assert!(record > 0 && distorted > 0, "{record} record claims, {distorted} distorted versions");
}

#[test]
fn people_are_conserved_and_every_row_is_of_a_declared_kind() {
    conserved(World::run(cfg(2028, 3)).unwrap());
}

/// #3214: with whole-cohort demotion on, people are still conserved; demotions happen only past the fine window,
/// each a digest row citing the promotions it stands for; and after a coarse year only kept figures are figures.
#[test]
fn people_are_conserved_with_cohorts_demoted_past_the_fine_window() {
    let world = World::run(Config { fine_years: Some(100), ..cfg(2028, 3) }).unwrap();
    let rows = world.log.rows().unwrap();
    let demoted: Vec<&Row> = rows.iter().filter(|r| r.kind == demography::DEMOTED).collect();
    assert!(demoted.len() > 50, "{} demotions", demoted.len());
    let mut folded = 0;
    for d in &demoted {
        assert!(d.time / YEAR_DAYS < 200, "no demotion inside the fine window");
        assert!(!d.causes.is_empty() && d.causes.iter().all(|c| rows[*c as usize].kind == demography::PROMOTED), "the digest cites the figures' promotions");
        let annal_model::Read::Event { body: Value::List(f), .. } = world.schema.read(d).unwrap() else { panic!("not culled") };
        let (Value::Int(n), Value::List(by)) = (&f[1], &f[2]) else { panic!("a count and the callings") };
        let callings: i64 = by.iter().map(|c| match c {
            Value::List(p) => match p[1] {
                Value::Int(k) => k,
                _ => 0,
            },
            _ => 0,
        }).sum();
        assert_eq!((*n, callings), (d.causes.len() as i64, d.causes.len() as i64), "counts by calling add up to the figures folded");
        folded += d.causes.len();
    }
    assert!(folded > demoted.len(), "{folded} figures folded");
    let plain = World::run(cfg(2028, 3)).unwrap();
    assert!(!plain.log.rows().unwrap().iter().any(|r| r.kind == demography::DEMOTED), "off unless asked for");
    conserved(world);
}

/// #3214: a figure's relations are the same whenever asked and agree from both ends; a late-promoted figure's past
/// puts them only where the record has a place, at events of their own lifetime.
#[test]
fn relations_agree_whenever_asked_and_pasts_are_consistent_with_the_record() {
    let world = World::run(cfg(2029, 3)).unwrap();
    let rows = world.log.rows().unwrap();
    let figures: Vec<u64> = rows.iter().filter(|r| r.kind == demography::PROMOTED).map(|r| role(r, demography::FIGURE).unwrap()).collect();
    let mut ties = 0;
    for &f in &figures {
        let mine = world.relations(f);
        assert_eq!(mine, world.relations(f), "asked twice");
        for r in &mine {
            assert!(world.relations(r.other).contains(&demography::Relation { tie: r.tie.back(), other: f }), "{f} and {} agree", r.other);
        }
        ties += mine.len();
    }
    assert!(figures.len() > 100 && ties > figures.len(), "{} figures, {ties} ties", figures.len());
    assert!(world.relations(world.regions[0].place).is_empty(), "a place has no kin");

    let settled: BTreeMap<u64, u32> = rows.iter().filter(|r| r.kind == demography::SETTLED).map(|r| (role(r, demography::PLACE).unwrap(), r.time / YEAR_DAYS)).fold(BTreeMap::new(), |mut m, (p, y)| {
        m.entry(p).or_insert(y);
        m
    });
    let home: BTreeMap<u64, u64> = rows.iter().filter(|r| r.kind == demography::SETTLED).map(|r| (role(r, demography::COHORT).unwrap(), role(r, demography::PLACE).unwrap())).collect();
    let (mut present, mut away) = (0, 0);
    for b in rows.iter().filter(|r| r.kind == demography::BACKSTORY) {
        let figure = role(b, demography::FIGURE).unwrap();
        let at = role(b, demography::PLACE).unwrap();
        let made = b.causes.iter().map(|c| &rows[*c as usize]).find(|r| r.kind == demography::PROMOTED).expect("a past cites the promotion");
        let event = b.causes.iter().map(|c| &rows[*c as usize]).find(|r| r.kind == artifacts::DESTROYED).expect("a past cites the event");
        assert_eq!(role(made, demography::FIGURE), Some(figure));
        let annal_model::Read::Event { body: Value::List(f), .. } = world.schema.read(b).unwrap() else { panic!("not culled") };
        let (Value::Int(year), Value::Int(was_there)) = (&f[0], &f[1]) else { panic!("a year and a flag") };
        assert_eq!(*year, i64::from(event.time / YEAR_DAYS), "the past is of the event's year");
        assert!(event.time < made.time && (made.time - event.time) / YEAR_DAYS <= demography::AGE.1, "within the figure's lifetime, before the promotion");
        let own_home = home[&role(made, demography::COHORT).unwrap()];
        assert_eq!(*was_there == 1, at == own_home, "present means at home");
        assert!(settled.get(&at).is_some_and(|y| i64::from(*y) <= *year), "nobody is put where nobody lived yet");
        present += usize::from(*was_there == 1);
        away += usize::from(*was_there == 0);
    }
    assert!(present > 0 && away > 0, "{present} present, {away} away");
}

fn conserved(world: World) {
    let rows = world.log.rows().unwrap();
    for row in &rows {
        world.schema.admit(row.kind, &row.roles).unwrap();
    }
    // Replay each cohort from its rows: settled count, censuses, promotions out, culls back in, figure deaths.
    let mut counts: BTreeMap<u64, i64> = BTreeMap::new();
    let mut figures: BTreeMap<u64, BTreeSet<u64>> = BTreeMap::new();
    let mut owner: BTreeMap<u64, u64> = BTreeMap::new();
    for row in &rows {
        let body = match world.schema.read(row).unwrap() {
            annal_model::Read::Event { body: Value::List(f), .. } => f,
            _ => Vec::new(),
        };
        let int = |i: usize| match body.get(i) {
            Some(Value::Int(n)) => *n,
            _ => 0,
        };
        match row.kind {
            demography::SETTLED => {
                counts.insert(role(row, demography::COHORT).unwrap(), int(0));
            }
            demography::CENSUS => {
                let c = role(row, demography::COHORT).unwrap();
                let was = counts[&c];
                assert_eq!(was + int(1) - int(2), int(0), "census #{} follows from the count before it", row.seq);
                counts.insert(c, int(0));
            }
            demography::PROMOTED => {
                let (c, f) = (role(row, demography::COHORT).unwrap(), role(row, demography::FIGURE).unwrap());
                *counts.get_mut(&c).unwrap() -= 1;
                figures.entry(c).or_default().insert(f);
                owner.insert(f, c);
            }
            demography::CULLED_BACK => {
                let (c, f) = (role(row, demography::COHORT).unwrap(), role(row, demography::FIGURE).unwrap());
                assert!(figures.get_mut(&c).unwrap().remove(&f));
                *counts.get_mut(&c).unwrap() += 1;
            }
            demography::DEMOTED => {
                let c = role(row, demography::COHORT).unwrap();
                for cause in &row.causes {
                    let f = role(&rows[*cause as usize], demography::FIGURE).unwrap();
                    assert!(figures.get_mut(&c).unwrap().remove(&f), "a demotion folds only living figures of its cohort");
                    *counts.get_mut(&c).unwrap() += 1;
                }
                assert_eq!(counts[&c], int(0), "the digest's count is the count after the fold");
            }
            demography::MIGRATED => {
                let (to, from) = (role(row, demography::COHORT).unwrap(), role(row, demography::FROM).unwrap());
                *counts.get_mut(&from).unwrap() -= int(0);
                *counts.get_mut(&to).unwrap() += int(0);
            }
            demography::EPIDEMIC => {
                *counts.get_mut(&role(row, demography::COHORT).unwrap()).unwrap() -= int(0);
            }
            demography::DIED => {
                let f = role(row, demography::FIGURE).unwrap();
                assert!(figures.get_mut(&owner[&f]).unwrap().remove(&f));
            }
            _ => {}
        }
        // A culled figure is never one something refers to.
        if row.kind == demography::CULLED_BACK {
            let f = role(row, demography::FIGURE).unwrap();
            assert!(!rows.iter().any(|r| r.kind != demography::PROMOTED && r.kind != demography::CULLED_BACK && r.roles.iter().any(|(_, e)| *e == f)));
        }
    }
    for r in &world.regions {
        if let Some(p) = &r.people {
            assert_eq!(counts[&p.cohort], p.pool.count as i64);
            assert_eq!(figures.get(&p.cohort).cloned().unwrap_or_default(), p.pool.figures);
        }
    }
}

#[test]
fn the_world_is_the_same_on_one_thread_or_many() {
    let small = |threads| Config::new(7, 30, 120, threads);
    let one = World::run(small(1)).unwrap();
    for threads in [3, 8, 30] {
        let many = World::run(small(threads)).unwrap();
        assert_eq!(one.log.head(), many.log.head(), "{threads} threads");
    }
    assert_ne!(one.log.head(), World::run(Config { seed: 8, ..small(1) }).unwrap().log.head());
}
