//! Seeded lines for tests and for the shared vectors: two in three are tangles of stages over a few stores, one in
//! three is a production chain (a node, a miner, machines, buffers, a chest at the end).

use crate::belt::{Belt, Draw, Lane};
use crate::link::{Link, Medium};
use crate::line::{Flow, Line, Stage, Store};
use annal_det::{Fix, Stream};

fn rate(s: &Stream, at: u64) -> Fix {
    // From 1/400 of a unit a tick up to 12 units a tick, on denominators that do and do not divide a step.
    let d = [1, 2, 3, 7, 20, 40, 64, 400][s.below(at, 8) as usize];
    Fix::ratio(1 + s.below(at + 1, 12) as i64, d).expect("small numbers")
}

fn chain(s: &Stream) -> Line {
    let machines = 1 + s.below(1, 4) as u32;
    let mut stores = vec![Store { good: 1, amount: 1_000 + s.below(2, 2_000_000) as i64, capacity: 4_000_000, matter: true }];
    let mut stages = Vec::new();
    for m in 0..=machines {
        let last = m == machines;
        let capacity = if last { 64 * (1 + s.below(10 + u64::from(m), 54) as i64) } else { 16 * (1 + s.below(20 + u64::from(m), 40) as i64) };
        stores.push(Store { good: 2 + m, amount: s.below(30 + u64::from(m), 1 + capacity as u64 / 4) as i64, capacity, matter: true });
        let (take, give) = (rate(s, 100 + 10 * u64::from(m)), rate(s, 105 + 10 * u64::from(m)));
        stages.push(Stage::new(m, vec![Flow { store: m, per_tick: take }], vec![Flow { store: m + 1, per_tick: give }]));
    }
    // Some chains burn fuel from a grid that a generator keeps topped up from nothing.
    if s.below(3, 2) == 0 {
        let grid = stores.len() as u32;
        stores.push(Store { good: 99, amount: s.below(4, 5_000) as i64, capacity: 10_000, matter: false });
        stages[0].takes.push(Flow { store: grid, per_tick: rate(s, 200) });
        stages[0].stock.push(Fix::ZERO);
        stages.push(Stage::new(90, vec![], vec![Flow { store: grid, per_tick: rate(s, 210) }]));
    }
    // The game ticks downstream first.
    stages.reverse();
    Line { time: s.below(5, 100_000), stores, stages, belts: vec![], links: vec![] }
}

fn tangle(s: &Stream) -> Line {
    let n = 2 + s.below(1, 6) as u32;
    let stores: Vec<Store> = (0..n)
        .map(|i| {
            let capacity = 1 + s.below(10 + u64::from(i), 3_000) as i64;
            let amount = s.below(20 + u64::from(i), capacity as u64 + 1) as i64;
            Store { good: 1 + s.below(30 + u64::from(i), 4) as u32, amount, capacity, matter: s.below(40 + u64::from(i), 4) != 0 }
        })
        .collect();
    let stages = (0..1 + s.below(2, 6))
        .map(|j| {
            let st = s.child(1000 + j);
            let flows = |at: u64, most: u64| -> Vec<Flow> {
                (0..st.below(at, most + 1))
                    .map(|k| {
                        // One flow in ten is measured at nothing a tick.
                        let per_tick = if st.below(at + 50 + k, 10) == 0 { Fix::ZERO } else { rate(&st, at + 10 * k + 100) };
                        // A stage's second flow on a side never names the first one's store.
                        let first = st.below(at + 1, u64::from(n));
                        let store = if k == 0 { first } else { (first + 1 + st.below(at + 2, u64::from(n) - 1)) % u64::from(n) };
                        Flow { store: store as u32, per_tick }
                    })
                    .collect()
            };
            Stage::new(j as u32, flows(1, 2), flows(500, 2))
        })
        .collect();
    Line { time: s.below(5, 100_000), stores, stages, belts: vec![], links: vec![] }
}

/// The line for `seed`: always the same, and always one that passes [`Line::check`].
pub fn line(seed: u64) -> Line {
    let s = Stream::new(0x11FE_5EED, seed);
    if seed % 3 == 0 { chain(&s) } else { tangle(&s) }
}

/// The belt line for `seed`: one to three belts, each hauling a good (some two) between stores of its own, some on
/// a grid that runs dry or is kept up, some that drop their cargo in the dark, some feeding a machine.
pub fn belt_line(seed: u64) -> Line {
    let s = Stream::new(0xBE17_5EED, seed);
    let mut line = Line { time: s.below(1, 100_000), ..Line::default() };
    for b in 0..1 + s.below(2, 3) {
        let t = s.child(b);
        let pair = |line: &mut Line, at: u64, good: u32| {
            let n = line.stores.len() as u32;
            line.stores.push(Store { good, amount: t.below(at, 5_000) as i64, capacity: 1_000_000, matter: true });
            let capacity = [8, 64, 640, 1_000_000][t.below(at + 1, 4) as usize];
            line.stores.push(Store { good, amount: t.below(at + 2, 1 + capacity as u64 / 2) as i64, capacity, matter: true });
            Lane::new(n, n + 1, [1, 4, 16, 64, 250][t.below(at + 3, 5) as usize])
        };
        let good = 10 + 2 * b as u32;
        let mut lanes = vec![pair(&mut line, 10, good)];
        if t.below(3, 4) == 0 {
            lanes.push(pair(&mut line, 20, good + 1));
        }
        let speed = [Fix::ratio(0, 1), Fix::ratio(24, 480), Fix::ratio(64, 480), Fix::ratio(128, 480), Fix::ratio(256, 480), Fix::ratio(7, 25), Fix::ratio(3, 1)][t.below(4, 7) as usize];
        let mut belt = Belt::new(b as u32, 1 + t.below(5, 32) as u32, speed.expect("small numbers"), lanes.remove(0));
        belt.lanes.extend(lanes);
        belt.gap = [Fix::ONE, Fix::ratio(21, 40).expect("small"), Fix::ratio(1, 3).expect("small")][t.below(6, 3) as usize];
        belt.reversed = t.below(7, 5) == 0;
        if t.below(8, 2) == 0 {
            let grid = line.stores.len() as u32;
            line.stores.push(Store { good: 99, amount: t.below(9, 4_000) as i64, capacity: 10_000, matter: false });
            belt.draw = Some(Draw { store: grid, per_tick: rate(&t, 30), charge: Fix::ZERO });
            belt.drops_after = if t.below(11, 2) == 0 { 40 } else { 0 };
            if t.below(12, 2) == 0 {
                line.stages.push(Stage::new(90, vec![], vec![Flow { store: grid, per_tick: rate(&t, 40) }]));
            }
        }
        // One belt in three feeds a machine from its tail store.
        if t.below(13, 3) == 0 {
            let (from, out) = (if belt.reversed { belt.lanes[0].from } else { belt.lanes[0].to }, line.stores.len() as u32);
            line.stores.push(Store { good: 50 + b as u32, amount: 0, capacity: 640, matter: true });
            line.stages.push(Stage::new(1, vec![Flow { store: from, per_tick: rate(&t, 50) }], vec![Flow { store: out, per_tick: rate(&t, 60) }]));
        }
        line.belts.push(belt);
    }
    line
}

/// The link line for `seed`: a fluid segment of tanks fed by a pump and drained by a machine, and a power network of
/// batteries charged by a generator and drawn on by that machine, some with a throughput cap.
pub fn link_line(seed: u64) -> Line {
    let s = Stream::new(0x11AC_5EED, seed);
    let mut line = Line { time: s.below(1, 100_000), ..Line::default() };
    let group = |line: &mut Line, at: u64, good: u32, matter: bool| -> Vec<u32> {
        (0..2 + s.below(at, 4))
            .map(|k| {
                let n = line.stores.len() as u32;
                let capacity = [1_000, 4_000, 16_000, 100_000][s.below(at + 1 + k, 4) as usize];
                line.stores.push(Store { good, amount: s.below(at + 10 + k, capacity + 1) as i64, capacity: capacity as i64, matter });
                n
            })
            .collect()
    };
    let tanks = group(&mut line, 10, 20, true);
    let grid = group(&mut line, 30, 99, false);
    let (source, out) = (line.stores.len() as u32, line.stores.len() as u32 + 1);
    line.stores.push(Store { good: 1, amount: 1_000_000, capacity: 1_000_000, matter: true });
    line.stores.push(Store { good: 2, amount: 0, capacity: 640, matter: true });
    line.stages.push(Stage::new(1, vec![Flow { store: source, per_tick: rate(&s, 20) }], vec![Flow { store: tanks[0], per_tick: rate(&s, 21) }]));
    line.stages.push(Stage::new(90, vec![], vec![Flow { store: grid[0], per_tick: rate(&s, 22) }]));
    let (tank, battery) = (*tanks.last().expect("two or more"), *grid.last().expect("two or more"));
    line.stages.push(Stage::new(2, vec![Flow { store: tank, per_tick: rate(&s, 23) }, Flow { store: battery, per_tick: rate(&s, 24) }], vec![Flow { store: out, per_tick: rate(&s, 25) }]));
    let cap = |at| (s.below(at, 2) == 0).then(|| 1 + s.below(at + 1, 400) as i64);
    line.links.push(Link::new(Medium::Fluid, tanks, cap(40)));
    line.links.push(Link::new(Medium::Power, grid, cap(42)));
    line
}
