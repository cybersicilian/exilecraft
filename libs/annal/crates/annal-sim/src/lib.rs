//! Tier 3, the simulation runtime. So far its clock ([`clock`]) and the schedule ([`schedule`]): unattended time as
//! a pure function of when the world was last attended and what time it is now. The runtime that runs the due
//! slices (from `libs/exile-sim/rules/src/simcore`) joins it at the cut-over.
#![forbid(unsafe_code)]

pub mod clock;
pub mod schedule;
