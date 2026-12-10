//! Tier 3, the simulation runtime: its clock ([`clock`]) and the schedule ([`schedule`]), which make unattended time
//! a pure function of when the world was last attended and what time it is now; proposals from parallel lanes and
//! the sorted merge that writes them ([`proposal`]); the spread kernel shared by tales, faith and plague
//! ([`spread`]); and levels of detail for people ([`lod`]). The runtime that runs the due slices (from
//! `libs/exile-sim/rules/src/simcore`) joins it at the cut-over.
#![forbid(unsafe_code)]

pub mod clock;
pub mod lod;
pub mod proposal;
pub mod schedule;
pub mod spread;
