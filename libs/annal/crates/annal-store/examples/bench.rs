//! U0's native half: the fixture digest and the time of the append and merge loops.
//! `cargo run --release -p annal-store --example bench [seed] [events] [seal_every]`
use annal_store::fixture;
use std::time::Instant;

fn main() {
    let arg = |i: usize, default: u64| std::env::args().nth(i).and_then(|a| a.parse().ok()).unwrap_or(default);
    let (seed, n, seal_every) = (arg(1, 2026), arg(2, 10_000), arg(3, 512));
    println!("digest {}", fixture::run(seed, n, seal_every).unwrap().hex());
    let best = |f: &dyn Fn() -> u64| {
        (0..7).map(|_| { let t = Instant::now(); std::hint::black_box(f()); t.elapsed().as_secs_f64() * 1e3 }).fold(f64::MAX, f64::min)
    };
    println!("append_ms {:.3}", best(&|| u64::from(fixture::run(seed, 100_000, seal_every).unwrap().0[0])));
    println!("merge_ms {:.3}", best(&|| fixture::merge_checksum(seed, 16, 50_000)));
    println!("merge_checksum {}", fixture::merge_checksum(seed, 16, 50_000));
}
