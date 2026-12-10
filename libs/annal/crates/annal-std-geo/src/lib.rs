//! Geo, the first tier-4 standard pack, with no setting: the planet plan ([`plan`]) drawn on a ball ([`ball`]) with
//! integer geometry and noise ([`noise`]), terrain deltas for the game's chunks that never touch a player's block
//! ([`delta`]), and calendars as data ([`calendar`]). The plan's root hash and the world's calendar are written to
//! the log as events of the kinds below, so the record says which plan and which calendar a world was made with.
#![forbid(unsafe_code)]

pub mod ball;
pub mod calendar;
pub mod delta;
pub mod noise;
pub mod plan;

use annal_det::{Hash, Value};
use annal_model::{Kind, Schema, SchemaError};
use annal_sim::proposal::{Cause, Lane, Proposal};

pub const PLANNED: u32 = 1100;
pub const CALENDAR: u32 = 1101;

pub fn kinds() -> Vec<Kind> {
    vec![Kind::new(PLANNED, "geo.planned", &[]), Kind::new(CALENDAR, "geo.calendar", &[])]
}

/// The event that a world's plan was built: its root and the configuration it was built from.
pub fn planned(schema: &Schema, lane: &mut Lane, time: u32, root: Hash, cfg: &plan::PlanConfig) -> Result<Cause, SchemaError> {
    let body = Value::List(vec![Value::Bytes(root.0.to_vec()), Value::Int(cfg.seed as i64), Value::Int(cfg.radius), Value::Int(cfg.cell), Value::Int(i64::from(cfg.regions))]);
    Ok(lane.propose(Proposal::new(PLANNED, time, vec![], vec![], schema.write(PLANNED, body)?)))
}

/// The event that a world keeps this calendar.
pub fn calendar(schema: &Schema, lane: &mut Lane, time: u32, cal: &calendar::Calendar) -> Result<Cause, SchemaError> {
    Ok(lane.propose(Proposal::new(CALENDAR, time, vec![], vec![], schema.write(CALENDAR, cal.to_value())?)))
}

/// The pack's vectors: sines and cosines, projected points, the dates of a calendar and the root of a small plan.
/// Any implementation of the plan's geometry prints the same text.
pub fn vectors() -> String {
    use std::fmt::Write;
    let mut out = String::new();
    for i in 0..=100i64 {
        let (s, c) = ball::sin_cos(ball::PI * i / 100);
        let _ = writeln!(out, "sincos {i} {s} {c}");
    }
    let st = annal_det::Stream::new(0x6E0, 0);
    for i in 0..100u64 {
        let (x, z) = (st.below(2 * i, 20_000) as i64 - 10_000, st.below(2 * i + 1, 20_000) as i64 - 10_000);
        let _ = writeln!(out, "ball {x} {z} {:?}", ball::to_ball(x, z, 3_189).map(|p| p.0));
    }
    let cal = calendar::Calendar::standard();
    for t in [0u64, 1, 23_999, 24_000, 1_008_000, 4_032_000, 99_999_999] {
        let _ = writeln!(out, "date {t} {:?}", cal.date(t));
    }
    let cfg = plan::PlanConfig { seed: 5, radius: 200, cell: 16, regions: 24, ores_per_region: 2, ore_kinds: 4, caves_per_region: 1 };
    let p = plan::Plan::build(cfg, 1);
    let root = p.write(&mut annal_store::dir::MemDir::default()).expect("memory takes it");
    let _ = writeln!(out, "plan {} {} {} {:?}", root.hex(), p.centres.len(), p.mines.len(), p.graph);
    out
}

pub fn vectors_digest() -> Hash {
    Hash::of(vectors().as_bytes())
}

#[cfg(test)]
mod tests {
    /// Rewrite after a deliberate change of rules with `ANNAL_BLESS=1 cargo test -p annal-std-geo`.
    #[test]
    fn the_vectors_hold() {
        let path = concat!(env!("CARGO_MANIFEST_DIR"), "/vectors.txt");
        let now = super::vectors();
        if std::env::var_os("ANNAL_BLESS").is_some() {
            std::fs::write(path, &now).unwrap();
        }
        assert_eq!(std::fs::read_to_string(path).expect("vectors.txt (bless with ANNAL_BLESS=1)"), now);
    }
}
