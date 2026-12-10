//! Seeded lines for tests and for the shared vectors: two in three are tangles of stages over a few stores, one in
//! three is a production chain (a node, a miner, machines, buffers, a chest at the end).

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
    Line { time: s.below(5, 100_000), stores, stages }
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
    Line { time: s.below(5, 100_000), stores, stages }
}

/// The line for `seed`: always the same, and always one that passes [`Line::check`].
pub fn line(seed: u64) -> Line {
    let s = Stream::new(0x11FE_5EED, seed);
    if seed % 3 == 0 { chain(&s) } else { tangle(&s) }
}
