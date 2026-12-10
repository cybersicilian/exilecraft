//! U7's check (#3171): the plan builds in five minutes and mines sit on real ore; with it, the plan is the same on
//! any number of threads and round-trips through its pages, regions are the nearest centres, and a chunk's delta
//! puts ore where the raster has a body.

use annal_std_geo::ball::to_ball;
use annal_std_geo::delta::{chunk_delta, ORE};
use annal_std_geo::plan::{Plan, PlanConfig, VOID};
use annal_store::dir::{Dir, MemDir};

fn small(seed: u64) -> PlanConfig {
    PlanConfig { seed, radius: 400, cell: 16, regions: 60, ores_per_region: 3, ore_kinds: 6, caves_per_region: 2 }
}

fn check_mines(plan: &Plan) {
    assert!(!plan.mines.is_empty());
    for mine in &plan.mines {
        let cell = plan.cell(mine.cell.0, mine.cell.1).expect("a mine is on the raster");
        assert_eq!(cell.ore, mine.body, "mine of body {} sits on its ore", mine.body);
        let body = &plan.bodies[usize::from(mine.body) - 1];
        let p = to_ball(mine.cell.0 * plan.cfg.cell + plan.cfg.cell / 2, mine.cell.1 * plan.cfg.cell + plan.cfg.cell / 2, plan.cfg.radius).unwrap();
        assert!(body.centre.chord2(&p) <= body.reach2 && body.bottom < body.top);
    }
}

#[test]
fn a_small_plan_is_pure_round_trips_and_its_mines_sit_on_ore() {
    let one = Plan::build(small(3), 1);
    assert_eq!(one, Plan::build(small(3), 6), "same plan on any number of threads");
    assert_ne!(one.pages, Plan::build(small(4), 2).pages);
    check_mines(&one);

    // Every cell's region is its nearest centre, by a search of all of them.
    let mut checked = 0;
    for z in (-one.half..one.half).step_by(7) {
        for x in (-one.half..one.half).step_by(5) {
            let Some(cell) = one.cell(x, z) else { continue };
            let Some(p) = to_ball(x * 16 + 8, z * 16 + 8, 400) else {
                assert_eq!(cell.region, VOID);
                continue;
            };
            let want = (0..one.centres.len()).min_by_key(|&i| (one.centres[i].chord2(&p), i)).unwrap();
            assert_eq!(usize::from(cell.region), want, "cell ({x}, {z})");
            checked += 1;
        }
    }
    assert!(checked > 500, "{checked} cells checked");
    let used: std::collections::BTreeSet<u16> = one.pages.values().flatten().map(|c| c.region).filter(|r| *r != VOID).collect();
    assert_eq!(used.len(), one.centres.len(), "every region holds cells");
    for (a, list) in one.graph.iter().enumerate() {
        assert!(!list.is_empty(), "region {a} has a neighbour");
        for b in list {
            assert!(one.graph[usize::from(*b)].contains(&(a as u16)), "the graph is symmetric");
        }
    }

    let mut dir = MemDir::default();
    let root = one.write(&mut dir).unwrap();
    assert_eq!(Plan::read(&dir, root).unwrap(), one);
    assert_eq!(one.write(&mut MemDir::default()).unwrap(), root, "the root is a function of the plan");
    let page = dir.list().unwrap().into_iter().find(|n| n.starts_with("plan-page-")).unwrap();
    let mut bytes = dir.read(&page).unwrap().unwrap();
    bytes[3] ^= 1;
    dir.write_atomic(&page, &bytes).unwrap();
    assert!(Plan::read(&dir, root).is_err(), "an altered page is refused");
}

#[test]
fn a_chunks_delta_lays_ore_only_where_the_raster_has_a_body() {
    let plan = Plan::build(small(9), 4);
    let mine = plan.mines[0];
    let (cx, cz) = ((mine.cell.0 * 16).div_euclid(16), (mine.cell.1 * 16).div_euclid(16));
    let delta = chunk_delta(&plan, cx, cz);
    let body = &plan.bodies[usize::from(mine.body) - 1];
    assert!(delta.edits.iter().any(|e| e.material == ORE + body.kind), "the mine's chunk has its ore");
    assert_eq!(delta, chunk_delta(&plan, cx, cz));
    for e in delta.edits.iter().filter(|e| e.material >= ORE) {
        let cell = plan.cell((cx * 16 + i64::from(e.x)).div_euclid(16), (cz * 16 + i64::from(e.z)).div_euclid(16)).unwrap();
        let b = &plan.bodies[usize::from(cell.ore) - 1];
        assert!(cell.ore != 0 && e.material == ORE + b.kind && (b.bottom..=b.top).contains(&e.y));
    }
}

/// The overworld at full size: a ball of 3,189 blocks, plan cells of 16 (2,506 cells across, about 4.9 million on
/// the disc). The paper's mark is five minutes. Run: `cargo test --release -p annal-std-geo -- --ignored --nocapture`.
#[test]
#[ignore]
fn the_overworld_plan_builds_in_five_minutes() {
    let cfg = PlanConfig { seed: 2027, radius: 3_189, cell: 16, regions: 400, ores_per_region: 4, ore_kinds: 8, caves_per_region: 3 };
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let started = std::time::Instant::now();
    let plan = Plan::build(cfg, threads);
    let took = started.elapsed();
    let cells: usize = plan.pages.values().flatten().filter(|c| c.region != VOID).count();
    println!("overworld plan: {} regions, {} bodies, {} mines, {} pages, {cells} cells on the disc, {threads} threads: {took:?}", plan.centres.len(), plan.bodies.len(), plan.mines.len(), plan.pages.len());
    check_mines(&plan);
    assert!(took.as_secs() < 300, "the plan took {took:?}");
}
