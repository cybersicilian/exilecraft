use super::super::{Flow, Line, Stage, Store};
use super::*;

fn store(id: &str, good: &str, amount: f64, capacity: f64, whole: bool) -> Store {
    Store { id: id.into(), good: good.into(), amount, capacity, whole }
}

fn lane(from: usize, to: usize, stack: u32) -> Lane {
    Lane { from, to, stack, carried: vec![] }
}

fn shaft(rpm: f64) -> Drive {
    Drive::Shaft { rpm }
}

/// Stores 0 and 1: a chest at the head, a depot at the tail; store 2: the drive's grid.
fn haul(drive: Drive, length: u32, stack: u32, ore: f64, room: f64, energy: f64) -> Line {
    let mut l = Line {
        id: "l".into(), time: 0, stages: vec![],
        stores: vec![store("chest", "raw_iron", ore, 1e9, true), store("depot", "raw_iron", 0.0, room, true), store("grid", "energy", energy, 1e12, false)],
        belts: vec![Belt { id: "b".into(), length, body: Some(Body::SteelMesh), drive, lanes: vec![lane(0, 1, stack)], dark: 0 }],
    };
    l.check().unwrap();
    l
}

fn carried(l: &Line) -> f64 {
    l.stores.iter().filter(|s| s.whole).map(|s| s.amount).sum::<f64>() + l.belts.iter().map(|b| b.load() as f64).sum::<f64>()
}

#[test]
fn grades_follow_the_power_ladder() {
    let acts: Vec<u8> = Grade::ALL.iter().map(|g| g.act()).collect();
    assert_eq!(acts, vec![0, 3, 7, 9]);
    let wire = Drive::Wire { power: 2, draw: 1.0, setpoint: 15 };
    let beam = Drive::Beam { power: 2, draw: 1.0, setpoint: 15 };
    let lens = Drive::Lens { power: 2, draw: 1.0, hops: 0, reversed: false };
    let grades: Vec<Grade> = [shaft(64.0), wire, beam, lens].iter().map(Drive::grade).collect();
    assert_eq!(grades, Grade::ALL.to_vec(), "the part fitted is the grade");
}

#[test]
fn bodies_climb_the_acts_and_cap_the_drive() {
    let acts: Vec<u8> = Body::ALL.iter().map(|b| b.act()).collect();
    assert_eq!(acts, vec![0, 2, 4, 7]);
    let wire = Drive::Wire { power: 2, draw: 4.0, setpoint: 15 };
    assert_eq!(wire.speed(Some(Body::Kelp)), 64.0 / 480.0, "a full drive pulley on kelp runs at kelp's 64 RPM");
    assert_eq!(wire.demand(Some(Body::Kelp)), Some((2, 1.0)), "and draws only for the speed it runs");
    assert_eq!(shaft(200.0).speed(Some(Body::BrassLaced)), 128.0 / 480.0);
    assert_eq!(shaft(200.0).speed(Some(Body::SteelMesh)), 200.0 / 480.0);
    let mut l = haul(shaft(32.0), 10, 1, 0.0, 9.0, 0.0);
    l.belts[0].body = None;
    assert!(l.check().is_err(), "a belt has a body; only a lumen has none");
}

#[test]
fn kelp_carries_one_item_at_a_time_and_a_refit_keeps_the_cargo() {
    let mut l = haul(shaft(256.0), 20, 16, 10_000.0, 1e9, 0.0);
    l.belts[0].body = Some(Body::Kelp);
    l.advance(400);
    assert!(l.belts[0].lanes[0].carried.iter().all(|p| p.count == 1), "one item a slot on kelp");
    let (load, kelp_rate) = (l.belts[0].load(), l.stores[1].amount);
    l.belts[0].body = Some(Body::SteelMesh);
    assert_eq!(l.belts[0].load(), load, "fitted in place: the cargo stays");
    l.advance(800);
    assert!(l.stores[1].amount - kelp_rate > 40.0 * kelp_rate, "steel mesh at 256 RPM with stacks of sixteen: {}", l.stores[1].amount);
    assert_eq!(carried(&l), 10_000.0);
}

#[test]
fn the_first_stack_arrives_after_the_haul_and_then_one_a_block() {
    // 48 RPM is a tenth of a block a tick: a 20-block belt takes 200 ticks end to end.
    let mut l = haul(shaft(48.0), 20, 1, 1_000.0, 1e9, 0.0);
    l.advance(180);
    assert_eq!(l.stores[1].amount, 0.0, "nothing has reached the tail yet");
    l.advance(240);
    assert!(l.stores[1].amount >= 1.0, "the first stack is in");
    let before = l.stores[1].amount;
    l.advance(240 + 2_000);
    let got = l.stores[1].amount - before;
    assert!((got - 200.0).abs() <= 2.0, "a tenth of a block a tick, a block apart: one every ten ticks, got {got}");
    assert_eq!(carried(&l), 1_000.0, "no item made or lost");
}

#[test]
fn a_belt_longer_than_create_allows_is_refused_and_a_lumen_bends_shorter() {
    let mut l = haul(shaft(32.0), 20, 1, 0.0, 9.0, 0.0);
    l.belts[0].length = 21;
    assert!(l.check().unwrap_err().contains("reaches 1 to 20"));
    let reach = |hops| Drive::Lens { power: 2, draw: 1.0, hops, reversed: false }.reach();
    assert_eq!([reach(0), reach(1), reach(2), reach(3)], [32, 24, 18, 14], "each mirror costs a quarter of what remains");
}

#[test]
fn each_lane_carries_one_whole_good() {
    let mut l = haul(shaft(32.0), 10, 1, 0.0, 9.0, 0.0);
    l.stores[1].good = "coal".into();
    assert!(l.check().is_err());
    l.stores[1].good = "raw_iron".into();
    l.belts[0].lanes.push(lane(0, 1, 1));
    assert!(l.check().is_err(), "a Create belt has one lane");
}

#[test]
fn stacks_ride_whole_and_the_shaft_sets_the_pace() {
    let mut slow = haul(shaft(24.0), 20, 16, 1e6, 1e9, 0.0);
    let mut fast = haul(shaft(96.0), 20, 16, 1e6, 1e9, 0.0);
    slow.advance(24_000);
    fast.advance(24_000);
    assert_eq!(slow.stores[1].amount % 16.0, 0.0, "whole stacks of sixteen");
    let ratio = fast.stores[1].amount / slow.stores[1].amount;
    assert!((ratio - 4.0).abs() < 0.1, "four times the RPM, four times the items: {ratio}");
}

#[test]
fn a_full_tail_backs_the_belt_up_and_the_head_stops_loading() {
    let mut l = haul(shaft(96.0), 8, 4, 1_000.0, 10.0, 0.0);
    l.advance(24_000);
    assert_eq!(l.stores[1].amount, 10.0, "the depot is full");
    let b = &l.belts[0].lanes[0];
    assert_eq!(b.carried.len(), 9, "eight blocks hold nine stacks a block apart, end to end");
    assert_eq!(b.carried[0].count, 2, "the front stack gave what fitted and waits with the rest");
    assert_eq!(carried(&l), 1_000.0);
    l.stores[1].amount = 0.0;
    l.advance(24_400);
    assert_eq!(l.stores[1].amount, 10.0, "emptied, the depot fills again from the belt");
}

#[test]
fn the_setpoint_scales_speed_and_draw_and_zero_holds_the_items() {
    let drive = |setpoint| Drive::Wire { power: 2, draw: 3.0, setpoint };
    let mut full = haul(drive(15), 20, 1, 1e6, 1e9, 1e9);
    let mut third = haul(drive(5), 20, 1, 1e6, 1e9, 1e9);
    full.advance(24_000);
    third.advance(24_000);
    assert_eq!(1e9 - full.stores[2].amount, 3.0 * 24_000.0, "full speed draws its full measure");
    assert!((1e9 - third.stores[2].amount - 24_000.0).abs() < 1e-3, "a third of the speed, a third of the draw");
    let ratio = full.stores[1].amount / third.stores[1].amount;
    assert!((ratio - 3.0).abs() < 0.1, "a third of the speed, a third of the items: {ratio}");
    let mut stopped = third.clone();
    let (load, energy) = (stopped.belts[0].load(), stopped.stores[2].amount);
    stopped.belts[0].drive = drive(0);
    stopped.advance(48_000);
    assert_eq!((stopped.belts[0].load(), stopped.stores[2].amount), (load, energy), "stopped: items held, nothing drawn");
}

#[test]
fn a_pulley_without_power_stops_and_holds_until_the_grid_is_fed() {
    let mut l = haul(Drive::Beam { power: 2, draw: 100.0, setpoint: 15 }, 20, 1, 1_000.0, 1e9, 100.0 * 600.0);
    l.advance(4_000);
    let (held, got) = (l.belts[0].load(), l.stores[1].amount);
    assert!(held > 0 && got > 0.0, "it ran on what the grid held, then stopped with items on it");
    assert_eq!(l.stores[2].amount, 0.0);
    l.advance(8_000);
    assert_eq!((l.belts[0].load(), l.stores[1].amount), (held, got), "no power: nothing moves, nothing is lost");
    l.stores[2].amount = 1e9;
    l.advance(30_000);
    assert_eq!(l.stores[1].amount, 1_000.0, "fed again, it delivers everything");
}

/// A lens carrying ore and water together: stores 0-1 ore, 2-3 water (mB), 4 the beam's grid.
fn lumen(beam: f64, reversed: bool) -> Line {
    let mut l = Line {
        id: "lumen".into(), time: 0, stages: vec![],
        stores: vec![
            store("hopper", "raw_iron", 500.0, 1e9, true), store("chest", "raw_iron", 0.0, 1e9, true),
            store("tank", "water", 50_000.0, 1e9, true), store("cistern", "water", 0.0, 1e9, true),
            store("beam", "laser", beam, 1e12, false),
        ],
        belts: vec![Belt {
            id: "lens".into(), length: 24, body: None, drive: Drive::Lens { power: 4, draw: 100.0, hops: 1, reversed },
            lanes: vec![lane(0, 1, 8), lane(2, 3, 250)], dark: 0,
        }],
    };
    l.check().unwrap();
    l
}

#[test]
fn a_lumen_carries_items_and_fluids_at_once_through_a_mirror() {
    let mut l = lumen(1e9, false);
    l.advance(24_000);
    assert_eq!(l.stores[1].amount, 500.0);
    assert_eq!(l.stores[3].amount, 50_000.0);
    assert_eq!(l.belts[0].dark, 0);
    let mut back = lumen(1e9, true);
    back.stores.swap(0, 1);
    back.stores.swap(2, 3);
    back.advance(24_000);
    assert_eq!(back.stores[0].amount, 500.0, "reversed, it flows back toward the lens");
}

#[test]
fn a_lumen_whose_beam_goes_out_drops_its_cargo_after_the_flicker() {
    // Enough beam for 300 ticks: cargo is in transit when it goes out.
    let mut l = lumen(100.0 * 300.0, false);
    l.advance(300);
    let before = carried(&l);
    assert!(l.belts[0].load() > 0, "cargo in transit");
    l.advance(320);
    assert!(l.belts[0].load() > 0, "flickering: still held");
    l.advance(400);
    assert_eq!(l.belts[0].load(), 0, "out: what it carried is lost");
    assert!(carried(&l) < before);
    l.advance(4_000);
    assert_eq!(l.belts[0].load(), 0, "dark, it takes nothing on");
}

#[test]
fn a_belt_feeds_a_stage_in_the_same_line() {
    let mut l = haul(shaft(64.0), 12, 1, 500.0, 8.0, 0.0);
    l.stores.push(store("out", "iron_ingot", 0.0, 1e9, true));
    let flow = |store, per_tick| Flow { store, per_tick };
    l.stages.push(Stage {
        id: "furnace".into(), kind: "machine".into(), takes: vec![flow(1, 0.05)], gives: vec![flow(3, 0.05)],
        stock: vec![], credit: vec![], craft: None, running: 0.0,
    });
    l.check().unwrap();
    l.advance(24_000);
    assert!((l.stores[3].amount - 500.0).abs() <= 1.0, "every ore hauled and smelted: {}", l.stores[3].amount);
}
