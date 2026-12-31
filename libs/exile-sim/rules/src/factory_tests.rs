use super::*;

fn store(id: &str, good: &str, amount: f64, capacity: f64, whole: bool) -> Store {
    Store { id: id.into(), good: good.into(), amount, capacity, whole }
}

fn stage(id: &str, takes: &[(usize, f64)], gives: &[(usize, f64)]) -> Stage {
    let flows = |v: &[(usize, f64)]| v.iter().map(|&(store, per_tick)| Flow { store, per_tick }).collect();
    Stage { id: id.into(), kind: "machine".into(), takes: flows(takes), gives: flows(gives), stock: vec![], credit: vec![], craft: None, running: 0.0 }
}

/// A miner on ore (taking power) onto a belt, a smelter from the belt into a chest, a burner powering both.
fn line(fuel: f64) -> Line {
    let mut l = Line {
        id: "l".into(), time: 0,
        stores: vec![
            store("burner fuel", "leaves", fuel, 200.0, true),
            store("grid", "energy", 0.0, 40_000.0, false),
            store("belt", "raw_iron", 0.0, 8.0, true),
            store("chest", "iron_ingot", 0.0, 1_000.0, true),
        ],
        // downstream first, as Manifold orders them
        stages: vec![
            stage("smelter", &[(2, 0.025), (1, 100.0)], &[(3, 0.025)]),
            stage("miner", &[(1, 200.0)], &[(2, 0.05)]),
            stage("burner", &[(0, 0.01)], &[(1, 400.0)]),
        ],
        belts: vec![],
    };
    l.check().unwrap();
    l
}

#[test]
fn fractions_carry_so_a_slow_rate_is_exact_at_any_step() {
    let mut a = Line { id: "a".into(), time: 0, stores: vec![store("in", "ore", 1e9, 1e9, true), store("out", "ore", 0.0, 1e9, true)], stages: vec![stage("s", &[(0, 0.05)], &[(1, 0.05)])], belts: vec![] };
    a.check().unwrap();
    let mut b = a.clone();
    a.advance(2_000);
    for t in (7..=2_000).step_by(7) {
        b.advance(t);
    }
    b.advance(2_000);
    assert_eq!(a.stores[1].amount, 100.0, "0.05 a tick is one a second");
    assert_eq!(b.stores[1].amount, 100.0);
}

#[test]
fn a_stage_runs_only_as_far_as_its_scarcest_input() {
    let mut l = Line { id: "l".into(), time: 0, stores: vec![store("a", "ore", 10.0, 100.0, true), store("b", "fuel", 1_000.0, 1e9, true), store("out", "ingot", 0.0, 1e9, true)], stages: vec![stage("s", &[(0, 1.0), (1, 1.0)], &[(2, 1.0)])], belts: vec![] };
    l.check().unwrap();
    l.advance(20);
    assert_eq!(l.stores[2].amount, 10.0, "ten ore make ten ingots, not twenty");
    assert_eq!(l.stores[1].amount, 990.0);
    assert!((l.stages[0].running - 0.5).abs() < 1e-9);
}

#[test]
fn a_full_output_stops_the_stage() {
    let mut l = Line { id: "l".into(), time: 0, stores: vec![store("in", "ore", 100.0, 100.0, true), store("belt", "ore", 0.0, 4.0, true)], stages: vec![stage("s", &[(0, 1.0)], &[(1, 1.0)])], belts: vec![] };
    l.check().unwrap();
    l.advance(200);
    assert_eq!(l.stores[1].amount, 4.0);
    assert_eq!(l.stores[0].amount, 96.0, "nothing taken that couldn't be put down");
}

#[test]
fn matter_never_comes_from_nothing() {
    let mut l = Line { id: "l".into(), time: 0, stores: vec![store("chest", "iron", 0.0, 1e9, true)], stages: vec![stage("leak", &[], &[(0, 1.0)])], belts: vec![] };
    l.check().unwrap();
    l.advance(200);
    assert_eq!(l.stores[0].amount, 0.0);
}

#[test]
fn a_line_runs_until_its_fuel_is_gone() {
    let mut l = line(3.0);
    l.advance(20 * 60 * 20); // twenty minutes
    let ingots = l.stores[3].amount;
    assert!(ingots > 0.0, "the line made something");
    assert_eq!(l.stores[0].amount, 0.0, "it burned all its fuel");
    let before = ingots;
    l.advance(l.time + 20 * 60 * 20);
    assert!(l.stores[3].amount - before <= 8.0 + 1.0, "with the fuel gone, only what was on the belt and in the grid is left to finish");
}

#[test]
fn one_long_call_or_many_short_ones_agree_within_a_step() {
    let (mut a, mut b) = (line(50.0), line(50.0));
    a.advance(24_000);
    let mut t = 0;
    while t < 24_000 {
        t = (t + 20).min(24_000);
        b.advance(t);
    }
    assert_eq!(a.stores, b.stores);
}

#[test]
fn a_flow_to_a_missing_store_is_refused() {
    let mut l = Line { id: "l".into(), time: 0, stores: vec![], stages: vec![stage("s", &[(3, 1.0)], &[])], belts: vec![] };
    assert!(l.check().is_err());
}
