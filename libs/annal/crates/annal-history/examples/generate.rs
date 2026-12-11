//! Generates the overworld's pre-history at a tier and writes its archive (U11, #3176):
//!   /usr/bin/time -l cargo run --release -p annal-history --example generate -- SEED TIER OUT [YEARS]
//! TIER is standard, full or archive. Prints rows, retention and the bytes on disk; `time -l` gives the peak memory.

use annal_archive::{package, size, verify};
use annal_history::tier::{generate, Tier};
use annal_std_geo::plan::{Plan, PlanConfig};
use annal_store::dir::FsDir;

fn main() {
    let args: Vec<String> = std::env::args().collect();
    let usage = "usage: generate SEED standard|full|archive OUT [YEARS]";
    let seed: u64 = args.get(1).and_then(|s| s.parse().ok()).expect(usage);
    let tier = args.get(2).and_then(|w| Tier::from_word(w)).expect(usage);
    let out = args.get(3).expect(usage);
    let years: Option<u32> = args.get(4).and_then(|s| s.parse().ok());
    let threads = std::thread::available_parallelism().map_or(4, |n| n.get());
    let started = std::time::Instant::now();
    let plan = Plan::build(PlanConfig { seed, radius: 3_189, cell: 16, regions: 400, ores_per_region: 4, ore_kinds: 8, caves_per_region: 3 }, threads);
    let (world, seats, kept) = generate(&plan, tier, years, threads).expect("the history runs");
    println!("{} tier, {} regions, {} seats, {} rows in {:?}", tier.word(), plan.graph.len(), seats.len(), world.log.next_seq(), started.elapsed());
    println!("retained: {kept:?}");
    let mut dir = FsDir::open(out).expect("the output folder");
    // The bundled WebAssembly decoder, when it has been built (`jvm/decode.sh` says how).
    let wasm = std::fs::read(concat!(env!("CARGO_MANIFEST_DIR"), "/../../target/wasm32-unknown-unknown/release/annal_wasm.wasm")).ok();
    if wasm.is_none() {
        println!("no WebAssembly decoder built: the archive carries the Python one only");
    }
    let pkg = package(&world.log, &world.schema, &mut dir, wasm.as_deref()).expect("packaged");
    println!("archive: {} files, {} bytes ({} of log); on disk {} bytes; fixity {} files ok", pkg.files, pkg.bytes, pkg.log_bytes, size(&dir).expect("sized"), verify(&dir).expect("verifies"));
}
