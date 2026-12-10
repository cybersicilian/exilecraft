//! Writes the seeded fixture to a folder on disk and prints a plain checksum of its rows, for the reference
//! decoder (`tools/annal_decode.py`) to match.
//! `cargo run --release -p annal-store --example fixture -- DIR [seed] [events] [seal_every]`
use annal_store::dir::FsDir;
use annal_store::{fixture, Log, Row};

/// A checksum any reader can compute from decoded rows, with no hash library.
fn plain(rows: &[Row]) -> u64 {
    rows.iter().fold(0u64, |acc, r| {
        let roles: u64 = r.roles.iter().map(|&(role, entity)| u64::from(role).wrapping_add(entity)).fold(0, u64::wrapping_add);
        let causes: u64 = r.causes.iter().fold(0, |a, &c| a.wrapping_add(c));
        let bytes: u64 = r.payload.iter().map(|&b| u64::from(b)).sum();
        acc.wrapping_mul(31)
            .wrapping_add(r.seq)
            .wrapping_add(u64::from(r.kind))
            .wrapping_add(u64::from(r.time))
            .wrapping_add(u64::from(r.precision))
            .wrapping_add(roles)
            .wrapping_add(causes)
            .wrapping_add(bytes)
    })
}

fn main() {
    let mut args = std::env::args().skip(1);
    let dir = args.next().expect("a folder to write");
    let mut num = |default: u64| args.next().and_then(|a| a.parse().ok()).unwrap_or(default);
    let (seed, n, seal_every) = (num(2026), num(10_000), num(512));
    let mem = fixture::build(seed, n, seal_every).unwrap();
    let mut disk = Log::open(FsDir::open(&dir).unwrap()).unwrap();
    assert_eq!(disk.next_seq(), 0, "{dir} already holds a log");
    for row in mem.rows().unwrap() {
        disk.append(row.kind, row.time, row.precision, row.roles, row.causes, row.payload).unwrap();
        if seal_every != 0 && disk.next_seq() % seal_every == 0 {
            disk.seal().unwrap();
        }
    }
    let rows = disk.rows().unwrap();
    println!("rows {} segments {} head {} plain {}", rows.len(), disk.segments().len(), disk.head().hex(), plain(&rows));
}
