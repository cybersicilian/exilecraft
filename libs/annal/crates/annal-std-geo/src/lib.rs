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
