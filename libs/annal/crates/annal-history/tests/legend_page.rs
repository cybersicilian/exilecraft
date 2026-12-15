//! U5's check (#3169): a legends page in 5 ms on a default world. The default world is the overworld's plan at the
//! Standard tier (500 years), written as an archive to a folder and read back from its files as a reader would.
//! The timing run is for a release build:
//!   cargo test --release -p annal-history --test legend_page -- --ignored --nocapture
//! The small run below it holds the same pages to a scan on every build.
//!
//! Result, 2026-12-13, first run (seed 2027, 770,558 rows in 13 segments, 66,137 entities, release, x86_64 Linux):
//! FAILED, ninety-ninth percentile 26.4 ms, because each segment was read whole and stepped from its first row.
//! Second run, after row marks and reads of part of a file (`annal_store::marks`), at db87af4c on arm64 macOS under
//! a load of about 35: PASSED. Median page (2 events) 0.13 ms; ninety-ninth percentile (191 events) 1.41 ms, of it
//! 0.17 ms the index; busiest (3,515 events) 2.35 ms; slowest of 200 pages 3.31 ms. Every page sampled for the
//! scan comparison (four) equals a scan; the 200 are timed only.

use annal_archive::package;
use annal_history::tier::{generate, Tier};
use annal_model::{legend, Index};
use annal_std_geo::plan::{Plan, PlanConfig};
use annal_store::dir::FsDir;
use annal_store::{Log, Row};
use std::collections::BTreeMap;
use std::time::Duration;

/// What the run found: the world's size and the page times. The sizes are only printed.
#[derive(Debug)]
#[allow(dead_code)]
struct Pages {
    rows: usize,
    segments: usize,
    entities: usize,
    /// (events on the page, the best of five reads) for the busiest entity, the ninety-ninth percentile, the median.
    busiest: (usize, Duration),
    p99: (usize, Duration),
    median: (usize, Duration),
    /// The slowest of two hundred pages spread evenly over the entities, busiest last.
    slowest_of_200: Duration,
    /// Of the ninety-ninth percentile page, the index lookup alone (best of five): the rest is reading the rows.
    p99_index: Duration,
}

fn pages(plan: &Plan, years: Option<u32>, tag: &str) -> Pages {
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let (world, _, _) = generate(plan, Tier::Standard, years, threads).unwrap();
    let folder = std::env::temp_dir().join(format!("annal-legend-page-{}-{tag}", std::process::id()));
    let _ = std::fs::remove_dir_all(&folder);
    let mut out = FsDir::open(&folder).unwrap();
    package(&world.log, &world.schema, &mut out, None).unwrap();
    let schema = world.schema.clone();
    drop(world);
    drop(out);

    // The index is built once, beside the archive, as Genesis leaves it.
    let mut log = Log::open(FsDir::open(&folder).unwrap()).unwrap();
    let rows = log.rows().unwrap();
    let index = Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).unwrap();
    let segments = log.segments().len();
    drop(log);
    // Reopened, as a reader finds it.
    let log = Log::open(FsDir::open(&folder).unwrap()).unwrap();

    let mut count: BTreeMap<u64, usize> = BTreeMap::new();
    rows.iter().for_each(|r| {
        let mut seen: Vec<u64> = r.roles.iter().map(|(_, e)| *e).collect();
        seen.dedup();
        seen.into_iter().for_each(|e| *count.entry(e).or_default() += 1);
    });
    let mut by_size: Vec<(usize, u64)> = count.iter().map(|(e, n)| (*n, *e)).collect();
    by_size.sort_unstable();
    let page = |entity: u64| -> (usize, Duration) {
        let mut best = Duration::MAX;
        let mut events = 0;
        for _ in 0..5 {
            let started = std::time::Instant::now();
            let got = legend(&log, &index, &schema, None, entity, u64::MAX).unwrap();
            best = best.min(started.elapsed());
            events = got.events.len();
        }
        (events, best)
    };
    // Each page is what a scan of every row finds.
    let scan = |entity: u64| -> Vec<&Row> { rows.iter().filter(|r| r.roles.iter().any(|(_, e)| *e == entity)).collect() };
    let at = |per_mille: usize| by_size[(by_size.len() - 1) * per_mille / 1_000].1;
    for entity in [at(1_000), at(990), at(500), at(0)] {
        let got = legend(&log, &index, &schema, None, entity, u64::MAX).unwrap();
        assert_eq!(got.events.iter().map(|(r, _)| r).collect::<Vec<_>>(), scan(entity), "entity {entity}");
    }
    let slowest_of_200 = (0..200).map(|i| page(by_size[(by_size.len() - 1) * i / 199].1).1).max().unwrap();
    let p99_index = (0..5)
        .map(|_| {
            let started = std::time::Instant::now();
            index.of_entity(log.dir(), at(990), u64::MAX).unwrap();
            started.elapsed()
        })
        .min()
        .unwrap();
    let found = Pages { rows: rows.len(), segments, entities: by_size.len(), busiest: page(at(1_000)), p99: page(at(990)), median: page(at(500)), slowest_of_200, p99_index };
    std::fs::remove_dir_all(&folder).unwrap();
    found
}

#[test]
fn a_legends_page_from_a_small_archive_is_what_a_scan_finds() {
    let plan = Plan::build(PlanConfig { seed: 2027, radius: 400, cell: 16, regions: 60, ores_per_region: 3, ore_kinds: 6, caves_per_region: 2 }, 4);
    let found = pages(&plan, Some(200), "small");
    eprintln!("small world: {found:?}");
    assert!(found.rows > 10_000 && found.busiest.0 >= found.p99.0 && found.p99.0 >= found.median.0);
}

/// The check itself: the overworld (seed 2027, ball of 3,189, 400 regions asked), Standard tier, from its files.
#[test]
#[ignore]
fn a_legends_page_in_five_milliseconds_on_a_default_world() {
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let started = std::time::Instant::now();
    let plan = Plan::build(PlanConfig { seed: 2027, radius: 3_189, cell: 16, regions: 400, ores_per_region: 4, ore_kinds: 8, caves_per_region: 3 }, threads);
    let found = pages(&plan, None, "default");
    println!("default world in {:?}: {found:?}", started.elapsed());
    let mark = Duration::from_millis(5);
    assert!(found.median.1 < mark, "the median page: {:?}", found.median);
    assert!(found.p99.1 < mark, "the ninety-ninth percentile page: {:?}", found.p99);
    assert!(found.busiest.1 < mark && found.slowest_of_200 < mark, "every page: busiest {:?}, slowest of 200 {:?}", found.busiest, found.slowest_of_200);
}
