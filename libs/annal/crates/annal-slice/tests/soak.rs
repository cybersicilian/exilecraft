//! U8's check (#3173): a 3,000-year soak of every standard pack together stays in band, century by century, and
//! every row it writes is of a kind its schema declares.

use annal_slice::{Config, World};
use std::collections::BTreeSet;

/// What one century mark looks like.
#[derive(Debug)]
struct Mark {
    year: u32,
    living: usize,
    people: u64,
    cultures: usize,
    fertility: u32,
    pollution: u64,
    tales: usize,
}

fn mark(w: &World, year: u32) -> Mark {
    let living: Vec<_> = w.regions.iter().filter(|r| r.living()).collect();
    Mark {
        year,
        living: living.len(),
        people: living.iter().filter_map(|r| r.people.as_ref()).map(|p| p.pool.total()).sum(),
        cultures: living.iter().filter_map(|r| r.culture.as_ref()).map(|c| c.id).collect::<BTreeSet<_>>().len(),
        fertility: living.iter().filter_map(|r| r.land).map(|l| l.fertility).sum::<u32>() / living.len().max(1) as u32,
        pollution: living.iter().filter_map(|r| r.land).map(|l| l.pollution).max().unwrap_or(0),
        tales: w.tales.iter().filter(|t| year < t.year + annal_slice::TALE_LIFE).count(),
    }
}

#[test]
fn a_three_thousand_year_soak_stays_in_band() {
    let cfg = Config { seal_every: 50, ..Config::new(3_000, 30, 3_000, 4) };
    let mut w = World::new(cfg).unwrap();
    let started = std::time::Instant::now();
    let mut marks = Vec::new();
    for year in 0..cfg.years {
        w.year(year).unwrap();
        if year % 100 == 99 {
            marks.push(mark(&w, year));
        }
    }
    w.log.seal().unwrap();
    let rows = w.log.rows().unwrap();
    println!("soak: {} rows in {:?}", rows.len(), started.elapsed());
    for m in &marks {
        println!("{m:?}");
    }
    for m in marks.iter().filter(|m| m.year >= 300) {
        assert!((3..=30).contains(&m.living), "{m:?}: living places in band");
        assert!(m.people >= 10 * m.living as u64 && m.people <= 2_500 * m.living as u64, "{m:?}: people in band");
        assert!((1..=30).contains(&m.cultures), "{m:?}: cultures in band");
        assert!(m.fertility >= 100, "{m:?}: the soil not exhausted");
        assert!(m.pollution <= 1_000, "{m:?}: pollution bounded");
        assert!(m.tales <= 600, "{m:?}: tales bounded");
    }
    for row in &rows {
        w.schema.admit(row.kind, &row.roles).unwrap();
    }
    let kinds: BTreeSet<u32> = rows.iter().map(|r| r.kind).collect();
    for k in [annal_std_ecology::LAND, annal_std_culture::SPLIT, annal_std_demography::MIGRATED, annal_std_demography::EPIDEMIC, annal_std_artifacts::RUINED] {
        assert!(kinds.contains(&k), "kind {k} happens in three thousand years");
    }
}
