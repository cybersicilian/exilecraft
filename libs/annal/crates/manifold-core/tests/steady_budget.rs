//! Decision 20's measurement: can F3 solve a 1,000-node group in 50 ms? `cargo test --release -p manifold-core
//! --test steady_budget -- --ignored --nocapture` prints how long chains of growing length take.

use annal_det::Fix;
use manifold_core::steady::steady;
use manifold_core::{Flow, Line, Stage, Store};
use std::time::Instant;

/// A chain of `n` stages, each turning the last good into the next at a rate of its own.
fn chain(n: u32) -> Line {
    let stores = (0..=n).map(|i| Store { good: i, amount: if i == 0 { 50_000 } else { 0 }, capacity: 100_000, matter: true }).collect();
    let rate = |k: u32| Fix::ratio(i64::from(1 + k % 3), i64::from(1 + k % 4)).unwrap();
    let stages = (0..n).map(|k| Stage::new(k, vec![Flow { store: k, per_tick: rate(k) }], vec![Flow { store: k + 1, per_tick: rate(k + 1) }])).collect();
    Line { time: 0, stores, stages, belts: vec![], links: vec![] }
}

#[test]
#[ignore]
fn decision_20_budget() {
    for n in [10u32, 25, 50, 100, 200, 400, 1_000] {
        let line = chain(n);
        let t = Instant::now();
        let got = steady(&line, 24_000, 10_000);
        let ms = t.elapsed().as_secs_f64() * 1e3;
        eprintln!("chain of {n}: {} in {ms:.1} ms", if got.is_ok() { "solved" } else { "refused" });
        if ms > 20_000.0 {
            eprintln!("stopping: past twenty seconds");
            break;
        }
    }
}
