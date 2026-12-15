//! U5's check (#3169): a legends page in 5 ms on a default world, from disk.
//!   cargo run --release -p annal-history --example generate -- 2027 standard OUT
//!   cargo run --release -p annal-history --example legends -- OUT
//! Copies the archive's log to `<ARCHIVE>-legends` (the archive is left as it is) and indexes it once, keeping the
//! index's root there for later runs; reopens it as a reader would, and times the first page (100 events) of the
//! legends of the busiest entity, the median one and a spread of others: the best of five runs each. Prints each and
//! the slowest; exits 1 if a page takes 5 ms or more.

use annal_history::tier::schema;
use annal_model::index::Index;
use annal_model::legend::legend_page;
use annal_store::dir::FsDir;
use annal_store::{Dir, Log};
use std::collections::BTreeMap;
use std::time::{Duration, Instant};

fn main() -> std::process::ExitCode {
    let archive = std::env::args().nth(1).expect("usage: legends ARCHIVE_FOLDER");
    let work = std::path::PathBuf::from(format!("{}-legends", archive.trim_end_matches('/')));
    let root_file = work.join("index.root");
    let schema = schema();
    let saved = std::fs::read_to_string(&root_file).ok();
    if saved.is_none() {
        let _ = std::fs::remove_dir_all(&work);
        std::fs::create_dir_all(&work).expect("a scratch folder");
        let source = FsDir::open(&archive).expect("the archive");
        for name in source.list().expect("the archive lists").into_iter().filter(|n| !n.starts_with("ARCHIVE-")) {
            std::fs::write(work.join(&name), source.read(&name).expect("reads").expect("listed")).expect("copied");
        }
    }
    let mut log = Log::open(FsDir::open(&work).expect("the copy")).expect("the log opens");
    let rows = log.rows().expect("rows");
    let index = match saved.as_deref().and_then(|t| t.split_once(' ')) {
        Some((hex, upto)) => Index { root: from_hex(hex), upto: upto.trim().parse().expect("a saved count") },
        None => {
            let started = Instant::now();
            let index = Index::EMPTY.extend_with(log.dir_mut(), &schema, &rows).expect("indexed");
            println!("{} rows indexed in {:?}", rows.len(), started.elapsed());
            std::fs::write(&root_file, format!("{} {}", index.root.hex(), index.upto)).expect("the root saved");
            index
        }
    };
    let mut count: BTreeMap<u64, usize> = BTreeMap::new();
    rows.iter().flat_map(|r| r.roles.iter().map(|(_, e)| *e)).for_each(|e| *count.entry(e).or_default() += 1);
    drop((log, rows));
    let log = Log::open(FsDir::open(&work).expect("the copy")).expect("the log reopens");

    let mut by_events: Vec<(usize, u64)> = count.iter().map(|(e, n)| (*n, *e)).collect();
    by_events.sort_unstable();
    let picks: Vec<(usize, u64)> = (0..=20).map(|k| by_events[(by_events.len() - 1) * k / 20]).collect();
    let mut slowest = (Duration::ZERO, 0usize, 0u64);
    for (events, entity) in picks {
        let mut best = Duration::MAX;
        for _ in 0..5 {
            let t = Instant::now();
            let (page, total) = legend_page(&log, &index, &schema, None, entity, u64::MAX, 0, 100).expect("a legend");
            best = best.min(t.elapsed());
            assert_eq!((page.events.len(), total), (events.min(100), events), "entity {entity}");
        }
        println!("entity {entity:#x}: {events} events, first page {best:?}");
        slowest = slowest.max((best, events, entity));
    }
    println!("{} entities; slowest legend page {:?} ({} events, entity {:#x}); busiest has {} events", count.len(), slowest.0, slowest.1, slowest.2, by_events.last().map_or(0, |b| b.0));
    if slowest.0 < Duration::from_millis(5) { std::process::ExitCode::SUCCESS } else { std::process::ExitCode::FAILURE }
}

fn from_hex(hex: &str) -> annal_det::Hash {
    let mut out = [0u8; 32];
    for (i, b) in out.iter_mut().enumerate() {
        *b = u8::from_str_radix(&hex[2 * i..2 * i + 2], 16).expect("a saved root");
    }
    annal_det::Hash(out)
}
