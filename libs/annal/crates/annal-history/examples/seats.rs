//! Writes a world's seats and roads as `annal-seats 1` text, for the game's adapter (#3194, #3197):
//!   cargo run --release -p annal-history --example seats -- SEED [YEARS] > seats.txt
//! The overworld's plan: a ball of 3,189 blocks, cells of 16, about 400 regions.

use annal_history::{prehistory, render, roads};
use annal_std_geo::plan::{Plan, PlanConfig};

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let seed: u64 = args.get(1).and_then(|s| s.parse().ok()).expect("usage: seats SEED [YEARS]");
    let years: u32 = args.get(2).and_then(|s| s.parse().ok()).unwrap_or(1_000);
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let plan = Plan::build(PlanConfig { seed, radius: 3_189, cell: 16, regions: 400, ores_per_region: 4, ore_kinds: 8, caves_per_region: 3 }, threads);
    let (_, seats) = prehistory(&plan, years, threads).expect("the history runs");
    print!("{}", render(&seats, &roads(&plan, &seats)));
}
