//! #3197's Annal half: every region of a plan gets a seat on its own cells and a fate from its history, the same on
//! any number of threads; roads join only living neighbours; the text round-trips.

use annal_history::{parse, prehistory, render, roads, Fate};
use annal_std_geo::plan::{Plan, PlanConfig};
use std::time::Instant;

fn small() -> Plan {
    Plan::build(PlanConfig { seed: 2027, radius: 400, cell: 16, regions: 60, ores_per_region: 3, ore_kinds: 6, caves_per_region: 2 }, 4)
}

#[test]
fn seats_sit_in_their_regions_and_fates_come_from_history() {
    let plan = small();
    let (world, seats) = prehistory(&plan, 400, 4).unwrap();
    let (_, again) = prehistory(&plan, 400, 1).unwrap();
    assert_eq!(seats, again, "the same seats on any number of threads");
    assert!(seats.len() >= plan.centres.len() * 9 / 10, "nearly every region has a seat: {} of {}", seats.len(), plan.centres.len());
    for s in &seats {
        let cell = plan.cell(s.x.div_euclid(plan.cfg.cell), s.z.div_euclid(plan.cfg.cell)).expect("a seat is on the raster");
        assert_eq!(cell.region, s.region, "seat {s:?} is on its own region's cell");
        let r = &world.regions[usize::from(s.region)];
        assert_eq!(s.fate == Fate::Living, r.living());
        assert_eq!(s.fate == Fate::None, r.people.is_none());
    }
    let count = |f| seats.iter().filter(|s| s.fate == f).count();
    eprintln!("seats: {} living, {} ruin, {} never settled", count(Fate::Living), count(Fate::Ruin), count(Fate::None));
    assert!(count(Fate::Living) > 0 && count(Fate::Ruin) > 0, "a history leaves both towns and ruins");
    let roads = roads(&plan, &seats);
    for &(a, b) in &roads {
        assert!(a < b && plan.graph[usize::from(a)].contains(&b));
        for r in [a, b] {
            assert_eq!(seats.iter().find(|s| s.region == r).unwrap().fate, Fate::Living);
        }
    }
    let text = render(&seats, &roads);
    assert_eq!(parse(&text).unwrap(), (seats, roads));
    assert!(parse("annal-seats 1\nseat 1 2\n").is_err());
}

/// The overworld's pre-history: `cargo test --release -p annal-history -- --ignored --nocapture`.
#[test]
#[ignore]
fn the_overworld_prehistory() {
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let plan = Plan::build(PlanConfig { seed: 2027, radius: 3_189, cell: 16, regions: 400, ores_per_region: 4, ore_kinds: 8, caves_per_region: 3 }, threads);
    let years = std::env::var("ANNAL_YEARS").ok().and_then(|y| y.parse().ok()).unwrap_or(1_000);
    let t = Instant::now();
    let (world, seats) = prehistory(&plan, years, threads).unwrap();
    let count = |f| seats.iter().filter(|s| s.fate == f).count();
    let roads = roads(&plan, &seats);
    eprintln!("overworld: {} regions, {years} years, {} rows in {:?} on {threads} threads: {} living, {} ruin, {} never settled, {} roads", seats.len(), world.log.next_seq(), t.elapsed(), count(Fate::Living), count(Fate::Ruin), count(Fate::None), roads.len());
}
